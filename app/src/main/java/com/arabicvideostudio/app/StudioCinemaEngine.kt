package com.arabicvideostudio.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaExtractor
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

// ---------------------------------------------------------------------------
// StudioCinemaEngine — the on-device half of the cinematic stage.
//
//  • effectiveGrade(): what the exporter actually applies per scene (project
//    grade wins over stale scene values, unless the grade is "none").
//  • renderSlateJpeg(): draws a real intro/outro card (gradient background,
//    gold rule, StaticLayout title with proper Arabic shaping, brand line)
//    into the cache directory so the export can use it as an image item.
//  • writeSfxWav(): materialises a procedural effect as a real WAV file.
//  • measureTrack()/buildProjectLoudnessPlan(): decode a track and produce
//    the measured balancing plan.
//
// Every function is defensive: a failure returns null and the exporter simply
// continues without that extra, so no cinematic option can break an export.
// ---------------------------------------------------------------------------

/** Scene channel values after the project-level grade is applied. */
data class EffectiveGrade(
    val brightness: Float,
    val contrast: Float,
    val saturation: Float
) {
    val isNeutral: Boolean
        get() = brightness == 0f && contrast == 1f && saturation == 1f
}

/**
 * The grade that must be rendered. An explicit project grade always wins
 * (that is what the "apply to all scenes" button previews); "none" keeps the
 * per-scene manual values so users can still tune scenes one by one.
 */
fun effectiveGrade(scene: Scene, project: VideoProject): EffectiveGrade {
    val preset = colorGradeById(project.colorGrade)
    return if (!preset.isIdentity) {
        EffectiveGrade(preset.brightness, preset.contrast, preset.saturation)
    } else {
        EffectiveGrade(
            scene.brightness.coerceIn(-1f, 1f),
            scene.contrast.coerceIn(0f, 2f),
            scene.saturation.coerceIn(0f, 2f)
        )
    }
}

/** Cache directory used for slates and generated SFX. */
fun cinemaCacheDir(context: Context): File {
    val dir = File(context.cacheDir, "cinema")
    if (!dir.exists()) dir.mkdirs()
    return dir
}

/**
 * Renders an intro or outro card as a JPEG. [kind] is "intro" or "outro".
 * Returns null on any failure (no writable cache, bad dimensions, ...).
 */
fun renderSlateJpeg(
    context: Context,
    project: VideoProject,
    kind: String,
    width: Int,
    height: Int
): File? = runCatching {
    val plan = buildSlatePlan(project)
    val safeWidth = width.coerceIn(240, 2160)
    val safeHeight = height.coerceIn(240, 3840)
    val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val portrait = safeHeight >= safeWidth

    // Warm charcoal → deep bronze gradient background.
    val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, 0f, safeHeight.toFloat(),
            Color.rgb(24, 20, 16), Color.rgb(48, 36, 22), Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, safeWidth.toFloat(), safeHeight.toFloat(), background)

    val gold = Color.rgb(230, 179, 74)
    val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        strokeWidth = max(2f, safeWidth / 240f)
    }
    val margin = safeWidth * 0.09f
    val ruleY = safeHeight * 0.34f
    canvas.drawLine(margin, ruleY, safeWidth - margin, ruleY, rule)

    val titleText = if (kind == "intro") plan.titleText else plan.ctaText
    val titleSize = if (portrait) safeWidth * 0.085f else safeHeight * 0.10f
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = titleSize.coerceAtLeast(24f)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    val layoutWidth = (safeWidth - margin * 2).toInt().coerceAtLeast(64)
    runCatching {
        val layout = StaticLayout.Builder
            .obtain(titleText, 0, titleText.length, titlePaint, layoutWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(margin, ruleY + safeHeight * 0.05f)
        layout.draw(canvas)
        canvas.restore()
    }.onFailure {
        // Fallback: a single centred line, still readable.
        canvas.drawText(titleText.take(40), margin,
            ruleY + titleSize, titlePaint)
    }

    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(214, 199, 176)
        textSize = titleSize * 0.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
    }
    val subtitle = if (kind == "intro") plan.subtitleText else plan.brandText
    canvas.drawText(subtitle.take(80), safeWidth - margin,
        ruleY + titleSize * 2.6f, subPaint)

    // Little brand plate at the bottom.
    val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = titleSize * 0.38f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    canvas.drawText(plan.brandText.take(40), safeWidth - margin,
        safeHeight - margin, brandPaint)
    val plate = RectF(margin, safeHeight - margin * 1.6f,
        margin + safeWidth * 0.22f, safeHeight - margin * 1.45f)
    canvas.drawRect(plate, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold })

    val file = File(cinemaCacheDir(context), "slate_${kind}_${project.id}.jpg")
    file.outputStream().use { stream ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
    }
    bitmap.recycle()
    if (file.length() > 0L) file else null
}.getOrNull()

/**
 * Writes a procedural effect to a real WAV file, normalised and scaled by the
 * project's SFX level. Returns null when the effect is disabled or fails.
 */
fun writeSfxWav(
    context: Context,
    project: VideoProject,
    sampleRate: Int = 44100
): File? = runCatching {
    val spec = sfxSpecById(project.sfxStyle)
    if (spec.durationMs <= 0) return@runCatching null
    val pcm = normalizeSfx(generateSfx(spec.id, sampleRate), 0.7f)
    if (pcm.isEmpty()) return@runCatching null
    val level = (project.sfxVolumePercent.coerceIn(0, 100) / 100f)
    if (level <= 0f) return@runCatching null
    val shaped = ShortArray(pcm.size) { index ->
        (pcm[index] * level).toInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    val file = File(cinemaCacheDir(context), "sfx_${spec.id}.wav")
    file.writeBytes(pcmToWav(shaped, sampleRate))
    if (file.length() > 44L) file else null
}.getOrNull()

/** Decodes [uriString] and measures its level; null when unreadable. */
fun measureTrackLevel(
    context: Context,
    uriString: String,
    maxSeconds: Int = 240
): MixAdvice? = runCatching {
    if (uriString.isBlank()) return@runCatching null
    val pcm = decodeMonoPcmSafe(context, uriString, maxSeconds)
        ?: return@runCatching null
    if (pcm.samples.isEmpty()) return@runCatching null
    analyzeNarrationMix(pcm.samples, pcm.sampleRate)
}.getOrNull()

/**
 * Builds the automatic loudness plan for a project from the real tracks it
 * actually has attached. Null advice means "no measurable track".
 */
fun buildProjectLoudnessPlan(
    context: Context,
    project: VideoProject
): AutoLoudnessPlan {
    val narration = runCatching {
        measureTrackLevel(context, project.narrationAudioUri)
    }.getOrNull()
    val music = runCatching {
        measureTrackLevel(context, project.musicAudioUri)
    }.getOrNull()
    return planAutoLoudness(narration, music,
        project.loudnessTargetLufs.coerceIn(-23f, -9f))
}

/**
 * MediaExtractor probe used for the pre-flight report: detects whether an
 * audio source actually has a decodable track (cheap, no decoding).
 */
fun audioTrackProbe(context: Context, uriString: String): Pair<Int, Int>? =
    runCatching {
        if (uriString.isBlank()) return@runCatching null
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, Uri.parse(uriString), null)
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(android.media.MediaFormat.KEY_MIME)
                    ?: continue
                if (mime.startsWith("audio/")) {
                    val rate = runCatching {
                        format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
                    }.getOrDefault(0)
                    val channels = runCatching {
                        format.getInteger(
                            android.media.MediaFormat.KEY_CHANNEL_COUNT)
                    }.getOrDefault(0)
                    return@runCatching rate to channels
                }
            }
            null
        } finally {
            runCatching { extractor.release() }
        }
    }.getOrNull()

/** Buffer helper kept private: mono 16-bit peek used by QA tooling. */
private fun peekFirstSamples(
    context: Context,
    uriString: String,
    count: Int
): ShortArray = runCatching {
    val pcm = decodeMonoPcmSafe(context, uriString,
        maxSeconds = 1, maxSamples = count) ?: return@runCatching ShortArray(0)
    pcm.samples
}.getOrElse { ShortArray(0) }

/** True when the first second of a track is essentially silent. */
fun trackStartsSilent(context: Context, uriString: String): Boolean {
    val samples = peekFirstSamples(context, uriString, 44100)
    if (samples.isEmpty()) return false
    val bytes = ByteBuffer.allocate(samples.size * 2)
        .order(ByteOrder.nativeOrder())
    samples.forEach { bytes.putShort(it) }
    return computeRmsEnvelope(samples, 44100, hopMs = 100, channels = 1)
        .rms.all { it < 0.004f }
}
