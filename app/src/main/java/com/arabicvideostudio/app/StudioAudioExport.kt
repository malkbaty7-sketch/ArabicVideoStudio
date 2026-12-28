package com.arabicvideostudio.app

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import java.io.File
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------------------
// StudioAudioExport — podcast / audio-only export.
//
// The video engine already mixes narration, per-scene voices, music and the
// procedural SFX. For a podcast you only need that mix, so this builds an
// audio-only Composition (no video sequences at all) and lets Transformer
// produce an .m4a. Nothing is re-encoded twice: the same volumes, fades,
// ducking map and SFX levels from the project are used.
//
// The function is defensive on purpose: with no readable audio track it fails
// fast with a clear message instead of producing an empty file.
// ---------------------------------------------------------------------------

/** Total timeline the audio export should cover (seconds). */
fun audioExportDurationSec(project: VideoProject): Int {
    val scenesSec = project.scenes.sumOf { it.duration.coerceIn(1, 600) }
    val plan = runCatching { buildSlatePlan(project) }.getOrNull()
    val slateSec = (plan?.extraMs ?: 0L) / 1000L
    return max(1, scenesSec + slateSec.toInt())
}

/** Output file name for the audio export. */
fun audioExportFileName(project: VideoProject): String {
    val safe = project.title
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .replace(" ", "_")
        .ifBlank { "episode" }
        .take(48)
    return "$safe-podcast.m4a"
}

/** Number of audio tracks that will actually be mixed. */
fun audioTrackCount(context: Context, project: VideoProject): Int {
    var count = 0
    if (uriReadable(context, project.narrationAudioUri)) count++
    count += runCatching {
        parseVoiceSegments(project.voiceSegmentsJson)
            .count { uriReadable(context, it.uri) }
    }.getOrDefault(0)
    if (uriReadable(context, project.musicAudioUri)) count++
    if (sfxSpecById(project.sfxStyle).durationMs > 0) count++
    return count
}

/**
 * Starts an audio-only export into [outputFile].
 * Returns the running Transformer, or null when the export could not start.
 */
@OptIn(UnstableApi::class)
fun startLocalAudioExport(
    context: Context,
    project: VideoProject,
    outputFile: File,
    onStatus: (String) -> Unit,
    onProgress: (Int) -> Unit,
    onComplete: (String) -> Unit,
    onFailure: (String) -> Unit
): Transformer? {
    // Callbacks are always delivered on the main looper: preparation decodes
    // audio (slow), so callers are expected to start this off the main thread.
    val mainHandler = Handler(Looper.getMainLooper())
    fun reportStatus(message: String) {
        mainHandler.post { runCatching { onStatus(message) } }
    }
    fun reportFailure(message: String) {
        mainHandler.post { runCatching { onFailure(message) } }
    }
    return try {
        if (audioTrackCount(context, project) == 0) {
            reportFailure(tr("لا يوجد صوت مقروء: أرفق تعليقًا أو موسيقى أولًا", "No readable audio: attach a narration or music first"))
            return null
        }
        val totalSec = audioExportDurationSec(project)
        val totalMs = totalSec * 1000L
        val plan = runCatching { buildSlatePlan(project) }
            .getOrDefault(SlatePlan(0L, 0L, project.title, "", "", ""))
        val introShiftSec = if (plan.hasIntro) (plan.introMs / 1000L).toInt() else 0

        fun track(
            uriString: String,
            volume: Float,
            offsetSec: Int,
            loop: Boolean,
            fadeInSec: Float = 0f,
            fadeOutSec: Float = 0f,
            trimStartSec: Float = 0f,
            trimEndSec: Float = 0f,
            extraProcessors: List<androidx.media3.common.audio.AudioProcessor> =
                emptyList()
        ): EditedMediaItemSequence {
            val neededMs = max(1000L, totalMs - offsetSec * 1000L)
            val trimStartMs = (trimStartSec.coerceAtLeast(0f) * 1000).toLong()
            val trimWindowMs = if (trimEndSec > trimStartSec)
                ((trimEndSec - trimStartSec) * 1000).toLong() else neededMs
            val clipLengthMs = min(neededMs, max(1000L, trimWindowMs))
            val item = MediaItem.Builder()
                .setUri(Uri.parse(uriString))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(trimStartMs)
                        .setEndPositionMs(trimStartMs + clipLengthMs)
                        .build())
                .build()
            val builder = EditedMediaItem.Builder(item)
            val processors = audioProcessorsFor(volume, clipLengthMs,
                fadeInSec, fadeOutSec, 1f, 1f, project.fadeCurve) +
                extraProcessors
            if (processors.isNotEmpty()) {
                builder.setEffects(androidx.media3.transformer.Effects(
                    processors, emptyList()))
            }
            val sequenceBuilder =
                EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
            if (offsetSec > 0) sequenceBuilder.addGap(offsetSec * 1_000_000L)
            sequenceBuilder.addItem(builder.build())
            if (loop) sequenceBuilder.setIsLooping(true)
            return sequenceBuilder.build()
        }

        val loudProject = if (project.autoLoudness) {
            val loudnessPlan = runCatching {
                buildProjectLoudnessPlan(context, project)
            }.getOrNull()
            if (loudnessPlan != null && !loudnessPlan.isEmpty)
                applyAutoLoudness(project, loudnessPlan) else project
        } else project

        val voiceSegments = parseVoiceSegments(project.voiceSegmentsJson)
            .filter { uriReadable(context, it.uri) }
        val hasNarration = uriReadable(context, project.narrationAudioUri) ||
            voiceSegments.isNotEmpty()
        val sequences = mutableListOf<EditedMediaItemSequence>()
        if (uriReadable(context, project.narrationAudioUri)) {
            sequences += track(project.narrationAudioUri,
                loudProject.narrationVolume,
                project.narrationOffsetSec + introShiftSec, loop = false,
                fadeInSec = project.narrationFadeInSec,
                fadeOutSec = project.narrationFadeOutSec,
                trimStartSec = project.narrationTrimStartSec,
                trimEndSec = project.narrationTrimEndSec,
                extraProcessors = voiceDspProcessors(project))
        }
        voiceSegments.forEach { segment ->
            sequences += track(segment.uri, segment.volume,
                segment.offsetSec.toInt() + introShiftSec, loop = false,
                extraProcessors = voiceDspProcessors(project))
        }
        if (uriReadable(context, project.musicAudioUri)) {
            val duckPlan = if (project.ducking && hasNarration) {
                reportStatus(tr("تحليل الصوت لخفض الموسيقى", "Analysing the audio for music ducking"))
                runCatching {
                    buildProjectDuckPlan(context, project, totalMs)
                }.getOrNull()
            } else null
            val musicVolume =
                if (project.ducking && hasNarration && duckPlan == null)
                    loudProject.musicVolume *
                        duckingGain(project.duckingLevelPercent)
                else loudProject.musicVolume
            sequences += track(project.musicAudioUri, musicVolume,
                project.musicOffsetSec + introShiftSec, loop = true,
                fadeInSec = project.musicFadeInSec,
                fadeOutSec = project.musicFadeOutSec,
                trimStartSec = project.musicTrimStartSec.toFloat(),
                trimEndSec = project.musicTrimEndSec.toFloat(),
                extraProcessors = duckPlan?.let {
                    listOf<androidx.media3.common.audio.AudioProcessor>(
                        DuckAudioProcessor(it))
                } ?: emptyList())
        }
        val sfxFile = if (sfxSpecById(project.sfxStyle).durationMs > 0)
            runCatching { writeSfxWav(context, project) }.getOrNull() else null
        if (sfxFile != null) {
            sfxCuesFor(project.scenes, project.sfxStyle).forEach { cue ->
                sequences += track(Uri.fromFile(sfxFile).toString(), 1f,
                    (cue.atMs / 1000L).toInt() + introShiftSec, loop = false)
            }
        }
        if (sequences.isEmpty()) {
            reportFailure(tr("لا يوجد صوت مقروء: أرفق تعليقًا أو موسيقى أولًا", "No readable audio: attach a narration or music first"))
            return null
        }

        reportStatus(
            tr("تحضير تصدير صوتي (${totalSec}ث، ${sequences.size} مسارًا)", "Preparing the audio export (${totalSec}s, ${sequences.size} tracks)"))
        val composition = Composition.Builder(sequences).build()

        var finished = false
        val handler = mainHandler
        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(
                    composition: Composition,
                    exportResult: ExportResult
                ) {
                    finished = true
                    val length = outputFile.length()
                    if (length <= 0L) {
                        outputFile.delete()
                        onFailure(tr("انتهى الترميز لكن الملف الصوتي فارغ", "Encoding finished but the audio file is empty"))
                        return
                    }
                    onProgress(100)
                    onStatus(tr("تم التصدير الصوتي: ${formatBytes(length)}", "Audio export done: ${formatBytes(length)}"))
                    onComplete(outputFile.absolutePath)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    finished = true
                    outputFile.delete()
                    onFailure(exportException.localizedMessage
                        ?: tr("خطأ غير معروف في التصدير الصوتي", "Unknown error in the audio export"))
                }
            })
            .build()
        transformer.start(composition, outputFile.absolutePath)
        val holder = ProgressHolder()
        var last = -1
        val poll = object : Runnable {
            override fun run() {
                if (finished) return
                var delay = 500L
                runCatching {
                    val state = transformer.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE &&
                        holder.progress != last) {
                        last = holder.progress
                        onProgress(encodingToOverallProgress(holder.progress))
                        delay = 250L
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        handler.postDelayed(this, delay)
                    }
                }
            }
        }
        handler.postDelayed(poll, 250)
        transformer
    } catch (e: Exception) {
        runCatching { outputFile.delete() }
        reportFailure(e.localizedMessage ?: tr("تعذر بدء التصدير الصوتي", "The audio export could not start"))
        null
    }
}
