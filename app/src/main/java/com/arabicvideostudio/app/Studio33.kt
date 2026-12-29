package com.arabicvideostudio.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

// ---------------------------------------------------------------------------
// 3.3 world-class audio: voice library (device TTS voices + character
// presets), local TTS narration synthesis, recorded-voice takes, on-device
// DSP improvement/change, and multi-segment voice merging into the video.
// Honest scope: NO bundled AI voices/models. Voices are the TextToSpeech
// voices actually installed on the user's phone; presets transform pitch,
// rate and effects. Everything is local; no network, no cloud TTS.
// ---------------------------------------------------------------------------

data class VoicePreset(
    val id: String, val label: String, val description: String,
    val pitch: Float, val rate: Float,
    val eq: String, val echo: Float, val reverb: Float,
    val gate: Boolean, val compress: Boolean
)

val voicePresets: List<VoicePreset> = listOf(
    VoicePreset("documentary", "راوي وثائقي مهيب",
        "طبقة منخفضة وسرعة وقورة للوثائقيات التاريخية",
        0.82f, 0.92f, "cinematic", 0f, 0.18f, true, true),
    VoicePreset("man", "رجل", "صوت رجالي طبيعي متوازن",
        0.95f, 1f, "clarity", 0f, 0.05f, true, true),
    VoicePreset("woman", "امرأة", "طبقة أعلى ناعمة وواضحة",
        1.18f, 1f, "clarity", 0f, 0.06f, true, true),
    VoicePreset("youth", "شاب", "حيوي سريع للشورتس والمحتوى الشبابي",
        1.08f, 1.12f, "clarity", 0f, 0f, true, true),
    VoicePreset("child", "طفل", "طبقة عالية مرحة لقصص الأطفال",
        1.45f, 1.05f, "warm", 0f, 0.04f, true, false),
    VoicePreset("elder", "شيخ حكيم", "بطيء عميق دافئ للحكم والقصص",
        0.78f, 0.85f, "warm", 0f, 0.12f, true, true),
    VoicePreset("news", "مذيع أخبار", "واضح حاد بلا صدى",
        1f, 1.05f, "radio", 0f, 0f, true, true),
    VoicePreset("story", "قصصي دافئ", "قريب وحميم لرواية القصص",
        0.92f, 0.95f, "warm", 0f, 0.1f, true, true),
    VoicePreset("epic", "حماسي ملحمي", "قوي مع صدى قاعة للملاحم",
        0.88f, 1.02f, "cinematic", 0.12f, 0.3f, true, true),
    VoicePreset("calm", "هادئ", "ناعم بطيء للتأمل والتعليم",
        0.98f, 0.88f, "warm", 0f, 0.08f, true, false)
)

fun voicePresetById(id: String): VoicePreset =
    voicePresets.firstOrNull { it.id == id } ?: voicePresets[0]

/** Split long narration into TTS-safe chunks at sentence boundaries. */
fun chunkTextForTts(text: String, maxChars: Int = 800): List<String> {
    val clean = text.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) return emptyList()
    val limit = maxChars.coerceIn(100, 4000)
    if (clean.length <= limit) return listOf(clean)
    val chunks = mutableListOf<String>()
    var rest = clean
    while (rest.length > limit) {
        val window = rest.substring(0, limit)
        var cut = maxOf(window.lastIndexOf('۔'), window.lastIndexOf('.'),
            window.lastIndexOf('؟'), window.lastIndexOf('!'),
            window.lastIndexOf('،'), window.lastIndexOf(' '))
        if (cut < limit / 3) cut = limit - 1
        chunks += rest.substring(0, cut + 1).trim()
        rest = rest.substring(cut + 1).trim()
    }
    if (rest.isNotEmpty()) chunks += rest
    return chunks.filter { it.isNotEmpty() }
}

/** Rough TTS duration estimate: ~13 Arabic chars/sec at rate 1.0. */
fun estimateTtsSeconds(text: String, rate: Float): Int {
    val chars = text.trim().length
    if (chars == 0) return 0
    return max(1, (chars / (13.0 * rate.coerceIn(0.5f, 2f))).toInt())
}

/** Pitch factor for a semitone shift (resample-based DSP). */
fun pitchFactorForSemitones(semitones: Float): Float =
    2.0.pow(semitones.coerceIn(-12f, 12f) / 12.0).toFloat()

// --- DSP pure logic (unit-tested) -------------------------------------------

data class BiquadCoeffs(val b0: Double, val b1: Double, val b2: Double,
                        val a1: Double, val a2: Double)

/** RBJ peaking EQ coefficients. Gain 0 dB => identity-ish filter. */
fun peakingBiquad(sampleRate: Int, freqHz: Double, q: Double,
                  gainDb: Double): BiquadCoeffs {
    val sr = sampleRate.coerceAtLeast(8000).toDouble()
    val f = freqHz.coerceIn(40.0, sr / 2 - 100)
    val a = 10.0.pow(gainDb / 40.0)
    val w = 2 * PI * f / sr
    val alpha = sin(w) / (2 * q.coerceIn(0.3, 8.0))
    val cosW = cos(w)
    val a0 = 1 + alpha / a
    return BiquadCoeffs(
        (1 + alpha * a) / a0, (-2 * cosW) / a0, (1 - alpha * a) / a0,
        (-2 * cosW) / a0, (1 - alpha / a) / a0)
}

/** EQ preset -> (freqHz, gainDb) bands. */
fun eqBandsFor(preset: String): List<Pair<Double, Double>> = when (preset) {
    "clarity" -> listOf(300.0 to -2.0, 3000.0 to 3.0, 7000.0 to 2.0)
    "warm" -> listOf(200.0 to 3.0, 4000.0 to -1.5)
    "radio" -> listOf(150.0 to -6.0, 1200.0 to 4.0, 6000.0 to -3.0)
    "cinematic" -> listOf(120.0 to 4.0, 2500.0 to 1.5, 8000.0 to 2.5)
    else -> emptyList()
}

class BiquadState(private val c: BiquadCoeffs) {
    private var x1 = 0.0; private var x2 = 0.0
    private var y1 = 0.0; private var y2 = 0.0
    fun process(x: Double): Double {
        val y = c.b0 * x + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
        x2 = x1; x1 = x; y2 = y1; y1 = y
        return y
    }
    fun reset() { x1 = 0.0; x2 = 0.0; y1 = 0.0; y2 = 0.0 }
}

data class VoiceDspSettings(
    val eq: String = "none", val echo: Float = 0f, val reverb: Float = 0f,
    val gate: Boolean = false, val compress: Boolean = false,
    val deEss: Boolean = false
) {
    val isIdentity: Boolean get() =
        eqBandsFor(eq).isEmpty() && echo <= 0.001f && reverb <= 0.001f &&
            !gate && !compress && !deEss
}

fun voiceDspForProject(project: VideoProject): VoiceDspSettings =
    VoiceDspSettings(eq = project.voiceEq, echo = project.voiceEcho,
        reverb = project.voiceReverb, gate = project.voiceGate,
        compress = project.voiceCompress, deEss = project.voiceDeEss)

/** Stateful single-channel DSP chain: gate -> EQ -> de-ess -> compressor
 *  -> echo -> reverb-lite (feedback combs + allpass). Pure math. */
class VoiceDspChain(private val sampleRate: Int,
                    private val settings: VoiceDspSettings) {
    private val bands = eqBandsFor(settings.eq)
        .map { (f, g) -> BiquadState(peakingBiquad(sampleRate, f, 0.9, g)) }
    private val deEssBand = BiquadState(
        peakingBiquad(sampleRate, 6500.0, 1.2, -6.0))
    private var gateGain = 1.0
    private var compEnv = 0.0
    private val echoDelay = max(1, sampleRate * 28 / 100) // 280 ms
    private val echoBuffer = FloatArray(echoDelay)
    private var echoPos = 0
    private val combDelays = intArrayOf(1557, 1617, 1491, 1422)
        .map { max(1, it * sampleRate / 44100) }
    private val combs = combDelays.map { FloatArray(it) }
    private val combPos = IntArray(combDelays.size)
    private val allpassDelay = max(1, 225 * sampleRate / 44100)
    private val allpass = FloatArray(allpassDelay)
    private var allpassPos = 0

    fun reset() {
        bands.forEach { it.reset() }; deEssBand.reset()
        gateGain = 1.0; compEnv = 0.0
        echoBuffer.fill(0f); combs.forEach { it.fill(0f) }
        allpass.fill(0f)
    }

    fun process(input: Float): Float {
        var x = input.toDouble()
        if (settings.gate) {
            val target = if (abs(x) > 0.012) 1.0 else 0.12
            gateGain += (target - gateGain) * 0.02
            x *= gateGain
        }
        for (band in bands) x = band.process(x)
        if (settings.deEss) {
            val reduced = deEssBand.process(x)
            x = if (abs(x) > 0.35) reduced else x * 0.7 + reduced * 0.3
        }
        if (settings.compress) {
            compEnv = max(abs(x), compEnv * 0.9995)
            val threshold = 0.35
            if (compEnv > threshold) {
                val gain = threshold + (compEnv - threshold) * 0.4
                x *= gain / compEnv
            }
            x = tanh(x * 1.15)
        }
        var y = x
        if (settings.echo > 0.001f) {
            val delayed = echoBuffer[echoPos]
            y = x + delayed * settings.echo.coerceIn(0f, 0.7f)
            echoBuffer[echoPos] = (x + delayed * 0.35).toFloat()
            echoPos = (echoPos + 1) % echoDelay
        }
        if (settings.reverb > 0.001f) {
            var wet = 0.0
            for (i in combs.indices) {
                val buf = combs[i]; val pos = combPos[i]
                val out = buf[pos]
                buf[pos] = (y + out * 0.72).toFloat()
                combPos[i] = (pos + 1) % buf.size
                wet += out
            }
            wet /= combs.size
            val apOut = -wet + allpass[allpassPos]
            allpass[allpassPos] = (wet + apOut * 0.5).toFloat()
            allpassPos = (allpassPos + 1) % allpassDelay
            y += apOut * settings.reverb.coerceIn(0f, 0.8f)
        }
        return y.toFloat().coerceIn(-1f, 1f)
    }
}

/** Offline pitch/speed change by linear resampling (honest quality:
 *  simple and fast; large shifts sound artificial). */
fun resamplePitch(samples: FloatArray, factor: Float): FloatArray {
    if (samples.isEmpty() || factor <= 0f || abs(factor - 1f) < 0.001f)
        return samples.copyOf()
    val outSize = max(1, (samples.size / factor).toInt())
    val out = FloatArray(outSize)
    for (i in out.indices) {
        val pos = i * factor
        val idx = pos.toInt().coerceIn(0, samples.size - 1)
        val next = min(idx + 1, samples.size - 1)
        val frac = pos - idx
        out[i] = samples[idx] * (1 - frac) + samples[next] * frac
    }
    return out
}

fun processVoicePcm(samples: FloatArray, sampleRate: Int,
                    settings: VoiceDspSettings): FloatArray {
    if (settings.isIdentity) return samples.copyOf()
    val chain = VoiceDspChain(sampleRate, settings)
    return FloatArray(samples.size) { chain.process(samples[it]) }
}

// --- Voice segments (merge chosen voices into the video) --------------------

data class VoiceSegment(
    val id: String = UUID.randomUUID().toString(),
    val sceneId: String = "",
    val title: String = "",
    val uri: String = "",
    val offsetSec: Float = 0f,
    val volume: Float = 1f,
    val presetId: String = "documentary"
)

fun serializeVoiceSegments(segments: List<VoiceSegment>): String {
    val arr = JSONArray()
    segments.forEach { s ->
        arr.put(JSONObject().put("id", s.id).put("sceneId", s.sceneId)
            .put("title", s.title).put("uri", s.uri)
            .put("offsetSec", s.offsetSec.toDouble())
            .put("volume", s.volume.toDouble())
            .put("presetId", s.presetId))
    }
    return arr.toString()
}

fun parseVoiceSegments(json: String?): List<VoiceSegment> {
    if (json.isNullOrBlank()) return emptyList()
    val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        VoiceSegment(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            sceneId = o.optString("sceneId"), title = o.optString("title"),
            uri = o.optString("uri"),
            offsetSec = o.optDouble("offsetSec", 0.0).toFloat()
                .coerceIn(0f, 7200f),
            volume = o.optDouble("volume", 1.0).toFloat().coerceIn(0f, 1.5f),
            presetId = o.optString("presetId", "documentary"))
    }
}

/** Start offset (seconds) of a scene inside the project timeline. */
fun sceneStartOffsetSec(project: VideoProject, sceneId: String): Float {
    var acc = 0f
    for (scene in project.scenes) {
        if (scene.id == sceneId) return acc
        acc += scene.duration.coerceIn(1, 600)
    }
    return acc
}

// --- Device TTS engine wrapper (local, documented APIs) ---------------------

class DeviceTts(context: Context, onReady: (Boolean) -> Unit) {
    @Volatile var ready = false
        private set
    // 4.1: some phones have no TTS engine; construction must not crash.
    private val tts: TextToSpeech? = runCatching {
        TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            runCatching { onReady(ready) }
        }
    }.getOrNull()

    /** Voices actually installed on this phone, Arabic first. */
    fun voices(): List<Voice> = if (!ready) emptyList() else
        runCatching { tts?.voices?.toList() ?: emptyList() }
            .getOrDefault(emptyList())
            // 4.3: local-only promise — hide network voices entirely.
            .filter { !it.isNetworkConnectionRequired }
            .sortedWith(compareByDescending<Voice> {
                it.locale?.language == "ar" }
                .thenBy { it.locale?.displayLanguage ?: "" }
                .thenBy { it.name })

    fun applyPreset(preset: VoicePreset, voiceName: String,
                    pitchOverride: Float, rateOverride: Float) {
        if (!ready) return
        val voice = voices().firstOrNull { it.name == voiceName }
            ?: voices().firstOrNull { it.locale?.language == "ar" }
        if (voice != null) runCatching { tts?.voice = voice }
        else runCatching { tts?.language = Locale("ar") }
        runCatching { tts?.setPitch(pitchOverride.coerceIn(0.5f, 2f)) }
        runCatching { tts?.setSpeechRate(rateOverride.coerceIn(0.5f, 2f)) }
    }

    fun speakPreview(text: String) {
        if (!ready) return
        runCatching { tts?.speak(text.take(2000),
            TextToSpeech.QUEUE_FLUSH, null, "preview33") }
    }

    fun stop() { runCatching { tts?.stop() } }
    fun shutdown() { runCatching { tts?.stop() }
        runCatching { tts?.shutdown() } }

    /**
     * Synthesize [chunks] to WAV files then merge into one WAV.
     * Runs callbacks on TTS binder threads; caller marshals to UI.
     */
    fun synthesizeToWav(chunks: List<String>, outDir: File,
                        isCancelled: () -> Boolean,
                        onProgress: (Int, Int) -> Unit,
                        onDone: (File?) -> Unit) {
        if (!ready || chunks.isEmpty()) { onDone(null); return }
        outDir.mkdirs()
        val parts = mutableListOf<File>()
        var index = 0
        // 4.3 watchdog: a TTS engine that never calls back must not
        // leave the UI generating forever. finish() fires exactly once.
        val handler = android.os.Handler(
            android.os.Looper.getMainLooper())
        var finished = false
        var watchdog: Runnable? = null
        fun finish(file: File?) {
            synchronized(this) {
                if (finished) return
                finished = true
            }
            watchdog?.let { handler.removeCallbacks(it) }
            onDone(file)
        }
        fun armWatchdog() {
            watchdog?.let { handler.removeCallbacks(it) }
            val r = Runnable {
                runCatching { tts?.stop() }
                finish(null)
            }
            watchdog = r
            handler.postDelayed(r, 120_000L)
        }
        fun next() {
            if (finished) return
            if (isCancelled()) { finish(null); return }
            if (index >= chunks.size) {
                val merged = File(outDir,
                    "tts_${System.currentTimeMillis()}.wav")
                finish(if (mergeWavFiles(parts, merged)) merged else null)
                return
            }
            armWatchdog()
            val part = File(outDir, "tts_part_$index.wav")
            parts += part
            val utteranceId = "tts33_$index"
            runCatching { tts?.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id != utteranceId || finished) return
                        index++
                        onProgress(index, chunks.size)
                        next()
                    }
                    @Deprecated("deprecated")
                    override fun onError(id: String?) {
                        if (id == utteranceId) finish(null)
                    }
                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId) finish(null)
                    }
                }) }
            val params = Bundle()
            val result = runCatching {
                tts?.synthesizeToFile(chunks[index], params,
                    part, utteranceId)
            }.getOrNull()
            if (result != TextToSpeech.SUCCESS) finish(null)
        }
        next()
    }
}

/** Read a WAV file's PCM payload + format (finds the data chunk). */
fun readWavPcm(file: File): Triple<Int, Int, ByteArray>? {
    val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
    if (bytes.size < 44) return null
    fun leInt(off: Int): Int = (bytes[off].toInt() and 0xFF) or
        ((bytes[off + 1].toInt() and 0xFF) shl 8) or
        ((bytes[off + 2].toInt() and 0xFF) shl 16) or
        ((bytes[off + 3].toInt() and 0xFF) shl 24)
    fun leShort(off: Int): Int = (bytes[off].toInt() and 0xFF) or
        ((bytes[off + 1].toInt() and 0xFF) shl 8)
    var channels = 1; var sampleRate = 22050; var bits = 16
    var pos = 12
    while (pos + 8 <= bytes.size) {
        val id = String(bytes, pos, 4, Charsets.US_ASCII)
        val size = leInt(pos + 4)
        when (id) {
            "fmt " -> {
                channels = leShort(pos + 10)
                sampleRate = leInt(pos + 12)
                bits = leShort(pos + 22)
            }
            "data" -> {
                val end = min(bytes.size, pos + 8 + size)
                return Triple(sampleRate, channels,
                    bytes.copyOfRange(pos + 8, end))
            }
        }
        if (size < 0) break
        pos += 8 + size + (size % 2)
    }
    return null
}

fun writeWavFile(file: File, sampleRate: Int, channels: Int,
                 pcm: ByteArray): Boolean = runCatching {
    FileOutputStream(file).use { out ->
        val byteRate = sampleRate * channels * 2
        fun writeInt(v: Int) { for (i in 0..3) out.write(v shr (8 * i)) }
        fun writeShort(v: Int) { for (i in 0..1) out.write(v shr (8 * i)) }
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        writeInt(36 + pcm.size)
        out.write("WAVEfmt ".toByteArray(Charsets.US_ASCII))
        writeInt(16); writeShort(1); writeShort(channels)
        writeInt(sampleRate); writeInt(byteRate)
        writeShort(channels * 2); writeShort(16)
        out.write("data".toByteArray(Charsets.US_ASCII))
        writeInt(pcm.size)
        out.write(pcm)
    }
    true
}.getOrDefault(false)

fun mergeWavFiles(parts: List<File>, out: File): Boolean {
    val payloads = parts.mapNotNull { readWavPcm(it) }
    // 4.3: a missing chunk must fail loudly, never drop a sentence.
    if (payloads.isEmpty() || payloads.size != parts.size) return false
    val (rate, channels) = payloads.first().let { it.first to it.second }
    val total = payloads.sumOf { it.third.size }
    val merged = ByteArray(total)
    var offset = 0
    payloads.forEach { p ->
        p.third.copyInto(merged, offset); offset += p.third.size }
    val ok = writeWavFile(out, rate, channels, merged)
    parts.forEach { runCatching { it.delete() } }
    return ok
}

// --- Export DSP processor (bakes voice improvement into the video) ----------

@OptIn(UnstableApi::class)
class VoiceDspProcessor(private val settings: VoiceDspSettings) :
    BaseAudioProcessor() {
    private var chains: Array<VoiceDspChain> = emptyArray()

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        chains = Array(max(1, inputAudioFormat.channelCount)) {
            VoiceDspChain(inputAudioFormat.sampleRate, settings) }
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        chains.forEach { it.reset() }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val format = inputAudioFormat
        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (format.encoding != C.ENCODING_PCM_16BIT ||
            format.channelCount <= 0 || chains.isEmpty()) {
            output.put(inputBuffer); output.flip(); return
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        output.order(ByteOrder.nativeOrder())
        val frameSize = 2 * format.channelCount
        var offset = inputBuffer.position()
        val end = inputBuffer.limit()
        while (offset + frameSize <= end) {
            for (channel in 0 until format.channelCount) {
                val sample = inputBuffer.getShort(offset + channel * 2)
                val processed = chains[min(channel, chains.size - 1)]
                    .process(sample / 32768f)
                output.putShort((processed * 32767f).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(),
                        Short.MAX_VALUE.toInt()).toShort())
            }
            offset += frameSize
        }
        output.flip()
    }
}

@OptIn(UnstableApi::class)
fun voiceDspProcessors(project: VideoProject): List<AudioProcessor> {
    val settings = voiceDspForProject(project)
    return if (settings.isIdentity) emptyList()
        else listOf(VoiceDspProcessor(settings))
}

// --- Voice studio UI ---------------------------------------------------------

private val voiceExecutor = Executors.newSingleThreadExecutor()

@Composable
fun VoiceStudio33Card(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var ttsReady by remember { mutableStateOf<Boolean?>(null) }
    var deviceVoices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    val tts = remember {
        lateinit var engine: DeviceTts
        engine = DeviceTts(context) { ok ->
            ttsReady = ok
            if (ok) deviceVoices = engine.voices()
        }
        engine
    }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }
    var generating by remember { mutableStateOf(false) }
    var genProgress by remember { mutableStateOf("") }
    var cancelled by remember { mutableStateOf(false) }
    val preset = voicePresetById(project.voicePreset)
    val segments = remember(project.voiceSegmentsJson) {
        parseVoiceSegments(project.voiceSegmentsJson) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) {
        onDispose { runCatching { player?.release() } } }
    fun playUri(uriString: String) {
        runCatching { player?.release() }
        player = runCatching {
            MediaPlayer().apply {
                setDataSource(context, Uri.parse(uriString))
                prepare(); start()
            }
        }.getOrNull()
        if (player == null) onMessage(tr("تعذّر تشغيل الملف الصوتي", "The audio file could not play"))
    }
    fun generateNarration(text: String, attach: (String) -> Unit) {
        val chunks = chunkTextForTts(text,
            min(800, TextToSpeech.getMaxSpeechInputLength()
                .coerceAtLeast(100)))
        if (chunks.isEmpty()) {
            onMessage(tr("اكتب نص التعليق أولًا", "Write the narration text first")); return }
        if (ttsReady != true) {
            onMessage(tr("محرك تحويل النص إلى كلام غير جاهز على هذا الهاتف", "The text-to-speech engine is not ready on this phone"))
            return
        }
        tts.applyPreset(preset, project.voiceName,
            project.voicePitch, project.voiceRate)
        generating = true; cancelled = false
        genProgress = tr("توليد الصوت محليًا: 0/${chunks.size}", "Generating audio locally: 0/${chunks.size}")
        val dir = File(context.filesDir, "tts_voices")
        runCatching { voiceExecutor.execute { runCatching {
            tts.synthesizeToWav(chunks, dir, { cancelled },
                onProgress = { done, total ->
                    genProgress = tr("توليد الصوت محليًا: $done/$total", "Generating audio locally: $done/$total") },
                onDone = { file ->
                    generating = false
                    if (file != null) {
                        attach(Uri.fromFile(file).toString())
                        onMessage(tr("وُلّد التعليق الصوتي محليًا وأُرفق", "The narration was generated locally and attached"))
                    } else if (!cancelled) {
                        onMessage(tr("تعذّر توليد الصوت؛ جرّب صوتًا آخر ", "Audio generation failed; try another voice ") +
                            "أو تحقق من محرك TTS في إعدادات الهاتف")
                    } else onMessage(tr("أُلغي توليد الصوت", "Audio generation was cancelled"))
                })
        }.onFailure { generating = false
            onMessage(tr("تعذّر توليد الصوت على هذا الهاتف", "Audio could not be generated on this phone")) } } }
            .onFailure { generating = false
                onMessage(tr("تعذّر بدء توليد الصوت", "Audio generation could not start")) }
    }

    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.RecordVoiceOver,
                contentDescription = tr("مكتبة الأصوات", "Voice library"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("مكتبة الأصوات وتوليد التعليق", "Voice library and narration generation"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("أصوات محرك تحويل النص إلى كلام المثبتة فعليًا على ", "The text-to-speech voices actually installed on your ") +
            "هاتفك، مع شخصيات صوتية لكل فئات المجتمع. كل شيء " +
            "محلي بلا إنترنت وبلا أصوات سحابية.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        when (ttsReady) {
            null -> Text(tr("جارٍ فحص محرك الأصوات على الهاتف…", "Checking the phone's speech engine…"),
                style = MaterialTheme.typography.bodySmall)
            false -> Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Warning,
                    contentDescription = tr("لا محرك أصوات", "No speech engine"),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp))
                Text(tr("لا محرك تحويل نص إلى كلام جاهز على هذا ", "No text-to-speech engine is ready on this ") +
                    "الهاتف؛ ثبّت صوتًا عربيًا من إعدادات الهاتف " +
                    "أو سجّل بصوتك بالأسفل.",
                    style = MaterialTheme.typography.bodySmall)
            }
            true -> {
                val arabicCount = deviceVoices.count {
                    it.locale?.language == "ar" }
                Text(tr("أصوات الجهاز: ${deviceVoices.size} ", "Device voices: ${deviceVoices.size} ") +
                    "(عربية: $arabicCount)" +
                    if (arabicCount == 0)
                        tr(" — لا صوت عربي مثبت؛ قد لا يُنطق النص ", " - no Arabic voice installed; the text may not be spoken ") +
                        "العربي صحيحًا حتى تثبّت صوتًا عربيًا"
                    else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (arabicCount == 0)
                        MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                if (deviceVoices.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        deviceVoices.take(24).forEach { voice ->
                            FilterChip(
                                selected = project.voiceName == voice.name,
                                onClick = {
                                    onChange(project.copy(
                                        voiceName = voice.name)) },
                                label = { Text(
                                    "${voice.locale?.displayLanguage ?: ""}" +
                                    " · ${voice.name.take(18)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
            }
        }
        Text(tr("الشخصية الصوتية", "Voice"), fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            voicePresets.forEach { p ->
                FilterChip(selected = project.voicePreset == p.id,
                    onClick = { onChange(project.copy(
                        voicePreset = p.id, voicePitch = p.pitch,
                        voiceRate = p.rate, voiceEq = p.eq,
                        voiceEcho = p.echo, voiceReverb = p.reverb,
                        voiceGate = p.gate,
                        voiceCompress = p.compress)) },
                    label = { Text(p.label) },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Text(preset.description,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tr("طبقة الصوت: ", "Pitch: ") +
            "${"%.2f".format(project.voicePitch)}" +
            tr(" • السرعة: ", " • Speed: ") +
            "${"%.2f".format(project.voiceRate)}",
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldSlider(value = project.voicePitch,
                onValueChange = { onChange(project.copy(voicePitch = it)) },
                valueRange = 0.5f..2f, modifier = Modifier.weight(1f))
            GoldSlider(value = project.voiceRate,
                onValueChange = { onChange(project.copy(voiceRate = it)) },
                valueRange = 0.5f..2f, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                    tts.applyPreset(preset, project.voiceName,
                        project.voicePitch, project.voiceRate)
                    tts.speakPreview(
                        tr("السَّلَامُ عَلَيْكُمْ، أَنَا صَوْتُ هٰذَا الْفِيدْيُو.", "Hello, I am the voice of this video."))
                }, enabled = ttsReady == true,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Icon(Icons.Default.PlayArrow,
                    contentDescription = tr("سماع عينة الصوت", "Play the voice sample"))
                Spacer(Modifier.width(6.dp)); Text(tr("سماع العينة", "Play the sample"))
            }
            OutlinedButton(onClick = { tts.stop() },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Icon(Icons.Default.Stop,
                    contentDescription = tr("إيقاف العينة", "Stop the sample"))
                Spacer(Modifier.width(6.dp)); Text(tr("إيقاف", "Stop"))
            }
        }
        // Voice improvement / change (DSP baked into export)
        Text(tr("تحسين الصوت وتغييره (يُدمج في الفيديو عند التصدير)", "Improve and alter the voice (mixed into the video on export)"),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("none" to "بدون معادل", "clarity" to "وضوح",
                "warm" to "دفء", "radio" to "راديو",
                "cinematic" to "سينمائي").forEach { (id, label) ->
                FilterChip(selected = project.voiceEq == id,
                    onClick = { onChange(project.copy(voiceEq = id)) },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Text(tr("صدى: ${(project.voiceEcho * 100).toInt()}٪ • ", "Echo: ${(project.voiceEcho * 100).toInt()}% • ") +
            "تردد قاعة: ${(project.voiceReverb * 100).toInt()}٪",
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldSlider(value = project.voiceEcho,
                onValueChange = { onChange(project.copy(voiceEcho = it)) },
                valueRange = 0f..0.7f, modifier = Modifier.weight(1f))
            GoldSlider(value = project.voiceReverb,
                onValueChange = {
                    onChange(project.copy(voiceReverb = it)) },
                valueRange = 0f..0.8f, modifier = Modifier.weight(1f))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = project.voiceGate,
                onClick = { onChange(project.copy(
                    voiceGate = !project.voiceGate)) },
                label = { Text(tr("بوابة ضوضاء", "Noise gate")) },
                modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = project.voiceCompress,
                onClick = { onChange(project.copy(
                    voiceCompress = !project.voiceCompress)) },
                label = { Text(tr("ضاغط مستوى", "Level compressor")) },
                modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = project.voiceDeEss,
                onClick = { onChange(project.copy(
                    voiceDeEss = !project.voiceDeEss)) },
                label = { Text(tr("تخفيف صفير", "De-esser")) },
                modifier = Modifier.heightIn(min = 48.dp))
        }
        // Generate full narration
        Text(tr("نص التعليق: ${project.narration.trim().length} حرفًا • ", "Narration: ${project.narration.trim().length} characters • ") +
            "المدة التقديرية " +
            "${estimateTtsSeconds(project.narration, project.voiceRate)}ث" +
            " (التشكيل الكامل يحسّن النطق)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (generating) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(genProgress, style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                    generateNarration(project.narration) { uri ->
                        onChange(project.copy(narrationAudioUri = uri)) }
                }, enabled = !generating && ttsReady == true &&
                    project.narration.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Default.GraphicEq,
                    contentDescription = tr("توليد التعليق الصوتي", "Generate the narration audio"))
                Spacer(Modifier.width(6.dp))
                Text(tr("توليد التعليق بصوت ${preset.label}", "Generate the narration with ${preset.label}"))
            }
            if (generating) OutlinedButton(onClick = {
                    cancelled = true; tts.stop() },
                modifier = Modifier.heightIn(min = 52.dp)) {
                Text(tr("إلغاء", "Cancel"))
            }
        }
        // Per-scene voice segments merged into the video
        Text(tr("مقاطع صوتية لكل مشهد (تُدمج في الفيديو عند موضعها)", "Audio clips per scene (mixed into the video at their position)"),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodySmall)
        if (project.scenes.isEmpty()) Text(
            tr("أضف مشاهد أولًا لتوليد مقطع صوتي لكل مشهد.", "Add scenes first to generate an audio clip for each one."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        project.scenes.forEachIndexed { index, scene ->
            val segment = segments.firstOrNull { it.sceneId == scene.id }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)) {
                    Text("${index + 1}. ${scene.title}",
                        Modifier.weight(1f), maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold)
                    if (segment != null) {
                        Icon(Icons.Default.CheckCircle,
                            contentDescription = tr("مقطع جاهز", "Clip ready"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp))
                        TextButton(onClick = { playUri(segment.uri) },
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("تشغيل", "Play")) }
                        TextButton(onClick = {
                                onChange(project.copy(
                                    voiceSegmentsJson =
                                        serializeVoiceSegments(
                                            segments.filter {
                                                it.id != segment.id }))) },
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("حذف", "Delete")) }
                    }
                }
                OutlinedTextField(scene.voiceText,
                    { value -> onChange(project.copy(scenes =
                        project.scenes.map {
                            if (it.id == scene.id)
                                it.copy(voiceText = value) else it })) },
                    label = { Text(tr("نص صوت المشهد (مشكّلًا إن أمكن)", "Scene voice text (with diacritics when possible)")) },
                    modifier = Modifier.fillMaxWidth(), maxLines = 3)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(
                        rememberScrollState())) {
                    voicePresets.forEach { p ->
                        FilterChip(
                            selected = (scene.voicePreset.ifBlank {
                                project.voicePreset }) == p.id,
                            onClick = { onChange(project.copy(scenes =
                                project.scenes.map {
                                    if (it.id == scene.id)
                                        it.copy(voicePreset = p.id)
                                    else it })) },
                            label = { Text(p.label) },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                OutlinedButton(onClick = {
                        val scenePreset = voicePresetById(
                            scene.voicePreset.ifBlank {
                                project.voicePreset })
                        tts.applyPreset(scenePreset, project.voiceName,
                            scenePreset.pitch, scenePreset.rate)
                        generateNarration(scene.voiceText) { uri ->
                            val next = segments.filter {
                                it.sceneId != scene.id } + VoiceSegment(
                                sceneId = scene.id, title = scene.title,
                                uri = uri,
                                offsetSec = sceneStartOffsetSec(
                                    project, scene.id),
                                volume = 1f, presetId = scenePreset.id)
                            onChange(project.copy(
                                voiceSegmentsJson =
                                    serializeVoiceSegments(next)))
                        }
                    }, enabled = !generating && ttsReady == true &&
                        scene.voiceText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Mic,
                        contentDescription = tr("توليد صوت المشهد", "Generate the scene audio"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("توليد صوت هذا المشهد ودمجه عند ", "Generate this scene's audio and mix it at ") +
                        "${formatDuration(sceneStartOffsetSec(project, scene.id).toInt())}")
                }
                if (segment != null) {
                    Text(tr("مستوى المقطع: ", "Clip level: ") +
                        tr("${(segment.volume * 100).toInt()}٪",
                            "${(segment.volume * 100).toInt()}%") +
                        tr(" • يبدأ عند ", " • starts at ") +
                        "${formatDuration(segment.offsetSec.toInt())}",
                        style = MaterialTheme.typography.labelSmall)
                    GoldSlider(value = segment.volume,
                        onValueChange = { value ->
                            onChange(project.copy(voiceSegmentsJson =
                                serializeVoiceSegments(segments.map {
                                    if (it.id == segment.id)
                                        it.copy(volume = value) else it }))) },
                        valueRange = 0f..1.5f,
                        modifier = Modifier.fillMaxWidth())
                }
            }
        }
        if (segments.isNotEmpty()) Text(
            tr("عند التصدير تُدمج المقاطع (${segments.size}) مع " +
                "التعليق والموسيقى وصوت المشاهد، مع خفض الموسيقى " +
                "أثناء الأصوات إن فعّلت الخفض.",
                "On export the ${segments.size} clip(s) are mixed with the " +
                    "narration, the music and the scene audio, ducking the " +
                    "music under the voices when ducking is enabled."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(10.dp))
    VoiceTakes33Card(project, onChange, onMessage, playUri = { playUri(it) })
}

// --- Recorded takes: record own voice, keep takes, choose best --------------

@Composable
private fun VoiceTakes33Card(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit,
    playUri: (String) -> Unit
) {
    val context = LocalContext.current
    val takesDir = remember {
        File(context.filesDir, "recordings").apply { mkdirs() } }
    var refresh by remember { mutableStateOf(0) }
    val takes = remember(refresh) {
        takesDir.listFiles()?.filter {
            it.isFile && it.length() > 0 &&
                (it.extension == "m4a" || it.extension == "wav")
        }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var recording by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(0) }
    var level by remember { mutableStateOf(0f) }
    var elapsedSec by remember { mutableStateOf(0) }
    val prompterScroll = rememberScrollState()
    DisposableEffect(Unit) {
        onDispose { runCatching { recorder?.release() } } }
    LaunchedEffect(recording) {
        while (recording) {
            level = runCatching {
                (recorder?.maxAmplitude ?: 0) / 32767f
            }.getOrDefault(0f).coerceIn(0f, 1f)
            delay(120)
        }
        level = 0f
    }
    LaunchedEffect(recording) {
        while (recording) {
            delay(1000); elapsedSec++
            val maxScroll = prompterScroll.maxValue
            if (maxScroll > 0) runCatching {
                prompterScroll.animateScrollTo(min(maxScroll,
                    prompterScroll.value + maxScroll / 60 + 1)) }
        }
    }
    fun startNow() {
        val file = File(takesDir, "take_${System.currentTimeMillis()}.m4a")
        val created = runCatching {
            @Suppress("DEPRECATION")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                MediaRecorder(context) else MediaRecorder()
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(192_000)
            rec.setAudioSamplingRate(44_100)
            rec.setAudioChannels(1)
            rec.setOutputFile(file.absolutePath)
            try { rec.prepare(); rec.start() } catch (e: Exception) {
                runCatching { rec.release() }; throw e }
            rec
        }.getOrNull()
        if (created == null) {
            onMessage(tr("تعذّر بدء التسجيل؛ تحقق من إذن الميكروفون", "Recording could not start; check the microphone permission"))
            return
        }
        recorder = created; recordingFile = file
        recording = true; elapsedSec = 0
        onMessage(tr("بدأ التسجيل؛ اقرأ من الملقّن", "Recording started; read from the teleprompter"))
    }
    var pendingCountdown by remember { mutableStateOf(false) }
    LaunchedEffect(pendingCountdown) {
        if (!pendingCountdown) return@LaunchedEffect
        for (n in 3 downTo 1) { countdown = n; delay(700) }
        countdown = 0; pendingCountdown = false
        startNow()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingCountdown = true
        else onMessage(tr("لم يُمنح إذن الميكروفون؛ التسجيل يحتاجه", "The microphone permission was not granted; recording needs it"))
    }
    fun stopTake() {
        val file = recordingFile
        val ok = runCatching { recorder?.stop() }.isSuccess
        runCatching { recorder?.release() }
        recorder = null; recording = false
        if (ok && file != null && file.exists() && file.length() > 0) {
            refresh++
            onMessage(tr("حُفظت اللقطة؛ اختر الأفضل من القائمة بالأسفل", "The take was saved; pick the best one from the list below"))
        } else {
            file?.delete()
            onMessage(tr("التسجيل قصير جدًا؛ جرّب مجددًا", "The recording is too short; try again"))
        }
    }
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Mic,
                contentDescription = tr("تسجيل صوتك", "Record your voice"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("سجّل بصوتك وحسّنه وغيّره", "Record your voice, improve it and alter it"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("لقطات متعددة مع عدّ تنازلي وملقّن ومقياس مستوى، ", "Multiple takes with a countdown, a teleprompter and a level meter, ") +
            "ثم اختر الأفضل؛ وتحسين الصوت بالأعلى يُدمج عند التصدير.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (project.narration.isNotBlank()) {
            Box(Modifier.fillMaxWidth().heightIn(max = 150.dp)
                .verticalScroll(prompterScroll).padding(8.dp)) {
                Text(project.narration,
                    style = MaterialTheme.typography.titleMedium)
            }
        }
        if (countdown > 0) Text(tr("يبدأ التسجيل بعد $countdown…", "Recording starts in $countdown…"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        if (recording) {
            Text(tr("● جارٍ التسجيل ${formatDuration(elapsedSec)}", "● Recording ${formatDuration(elapsedSec)}"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error)
            LinearProgressIndicator(progress = { level },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = MaterialTheme.colorScheme.primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!recording) Button(onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) pendingCountdown = true
                    else permissionLauncher.safeLaunch(
                        Manifest.permission.RECORD_AUDIO)
                }, enabled = countdown == 0,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Default.Mic,
                    contentDescription = tr("تسجيل لقطة جديدة", "Record a new take"))
                Spacer(Modifier.width(6.dp)); Text(tr("تسجيل لقطة", "Record a take"))
            } else Button(onClick = { stopTake() },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Default.Stop,
                    contentDescription = tr("إنهاء اللقطة", "Finish the take"))
                Spacer(Modifier.width(6.dp)); Text(tr("إنهاء اللقطة", "Finish the take"))
            }
        }
        if (takes.isEmpty()) Text(
            tr("لا لقطات مسجلة بعد على هذا الهاتف.", "No recorded takes on this phone yet."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        takes.forEach { take ->
            var name by remember(take.absolutePath) {
                mutableStateOf(take.nameWithoutExtension) }
            val isChosen = project.narrationAudioUri ==
                Uri.fromFile(take).toString()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)) {
                    if (isChosen) Icon(Icons.Default.CheckCircle,
                        contentDescription = tr("اللقطة المختارة", "Selected take"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp))
                    Text("${take.name} • ${formatBytes(take.length())}",
                        Modifier.weight(1f), maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = {
                            playUri(Uri.fromFile(take).toString()) },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.PlayArrow,
                            contentDescription = tr("تشغيل اللقطة", "Play the take"),
                            modifier = Modifier.size(18.dp))
                        Text(tr("تشغيل", "Play")) }
                    TextButton(onClick = {
                            onChange(project.copy(narrationAudioUri =
                                Uri.fromFile(take).toString()))
                            onMessage(tr("اختيرت هذه اللقطة تعليقًا للمشروع", "This take was chosen as the project narration"))
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("اختيار", "Choose")) }
                    TextButton(onClick = {
                            runCatching { take.delete() }; refresh++
                            if (isChosen) onChange(project.copy(
                                narrationAudioUri = ""))
                            onMessage(if (isChosen)
                                tr("حُذفت اللقطة المختارة وأُلغي اختيارها", "The selected take was deleted and unselected")
                                else "حُذفت اللقطة") },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Delete,
                            contentDescription = tr("حذف اللقطة", "Delete the take"),
                            modifier = Modifier.size(18.dp)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(name, { name = it },
                        label = { Text(tr("اسم اللقطة", "Take name")) },
                        modifier = Modifier.weight(1f), singleLine = true)
                    TextButton(onClick = {
                            val clean = name.trim().replace(
                                Regex("[^\\p{L}\\p{N}_-]+"), "_")
                            if (clean.isNotBlank()) {
                                val target = File(takesDir,
                                    "$clean.${take.extension}")
                                if (take.renameTo(target)) {
                                    if (isChosen) onChange(project.copy(
                                        narrationAudioUri =
                                            Uri.fromFile(target)
                                                .toString()))
                                    refresh++
                                    onMessage(tr("أُعيدت تسمية اللقطة", "The take was renamed"))
                                } else onMessage(tr("تعذّرت إعادة التسمية", "Renaming failed"))
                            }
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("حفظ الاسم", "Save the name")) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.LibraryMusic,
                contentDescription = tr("جودة التسجيل", "Recording quality"),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp))
            Text(tr("تسجيل AAC ‏192 kbps • ‏44.1 kHz • يبقى على هاتفك", "AAC 192 kbps • 44.1 kHz recording • stays on your phone"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (recording) Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Warning,
                contentDescription = tr("تنبيه التسجيل", "Recording notice"),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp))
            Text(tr("ابقَ داخل التطبيق أثناء التسجيل", "Stay inside the app while recording"),
                style = MaterialTheme.typography.labelSmall)
        }
    }
}
