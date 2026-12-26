package com.arabicvideostudio.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.Effect
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// 3.8 richer local motion synthesis. All motion is rendered on-device with
// documented Media3 effects: MatrixTransformation for the camera path and
// OverlayEffect/BitmapOverlay for simulated parallax foreground and
// atmosphere. Parallax from one still is an honest simulation (a cropped,
// translucent foreground copy moving against the background), not depth
// estimation or AI layer separation.
// ---------------------------------------------------------------------------

val MOTION_OPTIONS_38: List<Pair<String, String>> = listOf(
    "none" to "ثابت",
    "zoom_in" to "زوم دخول",
    "zoom_out" to "زوم خروج",
    "pan_left" to "بان يسار",
    "pan_right" to "بان يمين",
    "ken_burns" to "Ken Burns",
    "arc_left" to "قوس يسار",
    "arc_right" to "قوس يمين",
    "diagonal_up" to "قطري صاعد",
    "diagonal_down" to "قطري هابط",
    "zoom_pan_left" to "زوم+بان يسار",
    "zoom_pan_right" to "زوم+بان يمين",
    "parallax" to "بارالاكس عمقي",
    "handheld" to "يدوي حي"
)

val MOTION_EASING_OPTIONS: List<Pair<String, String>> = listOf(
    "linear" to "خطي",
    "ease_in" to "تسارع ناعم",
    "ease_out" to "تباطؤ ناعم",
    "ease_in_out" to "ناعم الطرفين",
    "cinematic" to "سينمائي"
)

val MOTION_ATMOSPHERE_OPTIONS: List<Pair<String, String>> = listOf(
    "none" to "بلا أجواء",
    "light_sweep" to "مسح ضوئي",
    "golden_glow" to "توهج ذهبي",
    "vignette" to "تظليل حواف"
)

fun normalizeMotion38(value: String): String =
    if (MOTION_OPTIONS_38.any { it.first == value }) value else "none"

fun normalizeMotionEasing(value: String): String =
    if (MOTION_EASING_OPTIONS.any { it.first == value }) value else "linear"

fun normalizeMotionAtmosphere(value: String): String =
    if (MOTION_ATMOSPHERE_OPTIONS.any { it.first == value }) value else "none"

fun motionLabel38(motion: String): String =
    MOTION_OPTIONS_38.firstOrNull { it.first == motion }?.second ?: "ثابت"

fun motionEasingLabel(easing: String): String =
    MOTION_EASING_OPTIONS.firstOrNull { it.first == easing }?.second ?: "خطي"

fun motionAtmosphereLabel(atmosphere: String): String =
    MOTION_ATMOSPHERE_OPTIONS.firstOrNull { it.first == atmosphere }?.second
        ?: "بلا أجواء"

/** Easing curves over normalized scene progress. Endpoints stay 0 and 1. */
fun easeMotionProgress(t: Float, easing: String): Float {
    val x = t.coerceIn(0f, 1f)
    return when (normalizeMotionEasing(easing)) {
        "ease_in" -> x * x
        "ease_out" -> 1f - (1f - x) * (1f - x)
        "ease_in_out" -> x * x * (3f - 2f * x)
        // Cinematic: gentle ends with a slightly longer, calmer middle.
        "cinematic" -> {
            val smooth = x * x * (3f - 2f * x)
            (0.22f * x + 0.78f * smooth).coerceIn(0f, 1f)
        }
        else -> x
    }
}

data class MotionTransform38(
    val scale: Float,
    val translateX: Float,
    val translateY: Float,
    val rotationDeg: Float = 0f
)

/**
 * Pure camera-path math in Media3 normalized device coordinates.
 * [rawT] is scene progress before speed/easing. Intensity scales the
 * movement amplitude around neutral; speed remaps progress within the
 * scene (below 1 ends part-way, above 1 reaches the end and holds).
 */
fun motionTransformAt(scene: Scene, rawT: Float): MotionTransform38 {
    val speed = scene.motionSpeed.coerceIn(0.25f, 2.5f)
    val t = easeMotionProgress(
        (rawT.coerceIn(0f, 1f) * speed).coerceIn(0f, 1f),
        scene.motionEasing)
    val intensity = scene.motionIntensity.coerceIn(0f, 2.5f)
    var scale = 1f
    var tx = 0f
    var ty = 0f
    when (normalizeMotion38(scene.motion)) {
        "zoom_in" -> scale = 1f + 0.25f * t
        "zoom_out" -> scale = 1.25f - 0.25f * t
        "pan_left" -> {
            scale = 1.2f
            tx = 0.12f - 0.24f * t
        }
        "pan_right" -> {
            scale = 1.2f
            tx = -0.12f + 0.24f * t
        }
        "ken_burns" -> {
            scale = 1f + 0.3f * t
            tx = 0.08f - 0.16f * t
            ty = 0.05f - 0.1f * t
        }
        "arc_right" -> {
            scale = 1.22f + 0.08f * t
            tx = -0.12f + 0.24f * t
            ty = -0.085f * sin(PI * t).toFloat()
        }
        "arc_left" -> {
            scale = 1.22f + 0.08f * t
            tx = 0.12f - 0.24f * t
            ty = -0.085f * sin(PI * t).toFloat()
        }
        "diagonal_up" -> {
            scale = 1.24f + 0.08f * t
            tx = -0.1f + 0.2f * t
            ty = 0.09f - 0.18f * t
        }
        "diagonal_down" -> {
            scale = 1.24f + 0.08f * t
            tx = 0.1f - 0.2f * t
            ty = -0.09f + 0.18f * t
        }
        "zoom_pan_right" -> {
            scale = 1.08f + 0.3f * t
            tx = -0.1f + 0.2f * t
            ty = 0.04f - 0.08f * t
        }
        "zoom_pan_left" -> {
            scale = 1.08f + 0.3f * t
            tx = 0.1f - 0.2f * t
            ty = 0.04f - 0.08f * t
        }
        "parallax" -> {
            scale = 1.14f + 0.22f * t
            tx = -0.07f + 0.14f * t
            ty = 0.035f - 0.07f * t
        }
        "handheld" -> {
            scale = 1.14f + 0.1f * t
            tx = -0.025f + 0.05f * t
            ty = 0.018f - 0.036f * t
        }
        else -> Unit
    }
    val parallax = scene.motionParallax.coerceIn(0f, 1f)
    if (parallax > 0f) {
        // Background layer travels a little farther and sits deeper.
        scale += 0.1f * parallax
        tx += (-0.035f + 0.07f * t) * parallax
        ty += (0.018f - 0.036f * t) * parallax
    }
    var rotation = 0f
    val handheld = scene.motionHandheld.coerceIn(0f, 1f) +
        if (scene.motion == "handheld") 0.55f else 0f
    if (handheld > 0f) {
        // Deterministic multi-sine drift: subtle, repeatable, no jitter RNG.
        val phase = rawT.coerceIn(0f, 1f) * PI.toFloat() * 2f
        tx += (sin(phase * 1.7f) * 0.006f +
            sin(phase * 3.1f + 1.3f) * 0.0035f) * handheld
        ty += (cos(phase * 1.3f + 0.4f) * 0.005f +
            sin(phase * 2.7f) * 0.003f) * handheld
        rotation = sin(phase * 1.1f + 0.8f) * 0.45f * handheld
        if (scale <= 1.01f) scale = 1.04f
    }
    return MotionTransform38(
        scale = 1f + (scale - 1f) * intensity,
        translateX = tx * intensity,
        translateY = ty * intensity,
        rotationDeg = rotation * intensity)
}

fun sceneHasAdvancedMotion(scene: Scene): Boolean =
    normalizeMotion38(scene.motion) != "none" ||
        scene.motionParallax > 0.01f || scene.motionHandheld > 0.01f ||
        normalizeMotionAtmosphere(scene.motionAtmosphere) != "none"

fun motionDescription38(scene: Scene): String {
    if (!sceneHasAdvancedMotion(scene)) return "مشهد ثابت بلا حركة محلية."
    val parts = mutableListOf(
        motionLabel38(scene.motion),
        "تسارع ${motionEasingLabel(scene.motionEasing)}",
        "شدة ${(scene.motionIntensity * 100).toInt()}٪",
        "سرعة ${"%.2f".format(scene.motionSpeed)}×")
    if (scene.motionParallax > 0.01f)
        parts += "بارالاكس ${(scene.motionParallax * 100).toInt()}٪"
    if (scene.motionHandheld > 0.01f || scene.motion == "handheld")
        parts += "انجراف يدوي خفيف"
    if (normalizeMotionAtmosphere(scene.motionAtmosphere) != "none")
        parts += motionAtmosphereLabel(scene.motionAtmosphere)
    return parts.joinToString(" • ") +
        ". تُنتج محليًا عند التصدير؛ البارالاكس محاكاة عمق من صورة واحدة."
}

fun motionPromptText38(scene: Scene): String {
    val base = when (normalizeMotion38(scene.motion)) {
        "zoom_in" -> "slow zoom in"
        "zoom_out" -> "slow zoom out"
        "pan_left" -> "slow pan left"
        "pan_right" -> "slow pan right"
        "ken_burns" -> "ken burns zoom and pan"
        "arc_left" -> "curved arc camera move to the left"
        "arc_right" -> "curved arc camera move to the right"
        "diagonal_up" -> "diagonal rising camera move"
        "diagonal_down" -> "diagonal descending camera move"
        "zoom_pan_left" -> "combined zoom in and pan left"
        "zoom_pan_right" -> "combined zoom in and pan right"
        "parallax" -> "parallax depth camera move, foreground and background at different speeds"
        "handheld" -> "subtle handheld documentary drift"
        else -> "gentle camera movement"
    }
    val easing = when (normalizeMotionEasing(scene.motionEasing)) {
        "ease_in" -> "ease-in"
        "ease_out" -> "ease-out"
        "ease_in_out" -> "ease-in-out"
        "cinematic" -> "cinematic easing"
        else -> "linear"
    }
    val extras = mutableListOf<String>()
    if (scene.motionParallax > 0.01f) extras += "layered parallax depth"
    if (scene.motionHandheld > 0.01f) extras += "very subtle handheld sway"
    when (normalizeMotionAtmosphere(scene.motionAtmosphere)) {
        "light_sweep" -> extras += "soft light sweep"
        "golden_glow" -> extras += "warm golden glow"
        "vignette" -> extras += "gentle vignette"
    }
    return (listOf(base, easing) + extras).joinToString(", ")
}

/** Copy only the motion recipe (not media/title/duration) to [target]. */
fun applyMotionRecipe(source: Scene, target: Scene): Scene = target.copy(
    motion = normalizeMotion38(source.motion),
    motionEasing = normalizeMotionEasing(source.motionEasing),
    motionIntensity = source.motionIntensity.coerceIn(0f, 2.5f),
    motionSpeed = source.motionSpeed.coerceIn(0.25f, 2.5f),
    motionParallax = source.motionParallax.coerceIn(0f, 1f),
    motionHandheld = source.motionHandheld.coerceIn(0f, 1f),
    motionAtmosphere = normalizeMotionAtmosphere(source.motionAtmosphere))

fun applyMotionRecipeToAll(scenes: List<Scene>, source: Scene): List<Scene> =
    scenes.map { if (it.id == source.id) it else applyMotionRecipe(source, it) }

/** Apply the recipe to scenes after [index] (the selected scene onward
 *  keeps its own recipe; following scenes inherit it). */
fun applyMotionRecipeToFollowing(
    scenes: List<Scene>, index: Int, source: Scene
): List<Scene> = scenes.mapIndexed { i, scene ->
    if (i > index) applyMotionRecipe(source, scene) else scene
}

fun motionRecipePreset(scene: Scene, preset: String): Scene = when (preset) {
    "deep_documentary" -> scene.copy(
        motion = "parallax", motionEasing = "cinematic",
        motionIntensity = 0.85f, motionSpeed = 0.9f,
        motionParallax = 0.75f, motionHandheld = 0f,
        motionAtmosphere = "vignette")
    "living_city" -> scene.copy(
        motion = "arc_right", motionEasing = "ease_in_out",
        motionIntensity = 1.05f, motionSpeed = 1f,
        motionParallax = 0.45f, motionHandheld = 0.12f,
        motionAtmosphere = "light_sweep")
    "energetic" -> scene.copy(
        motion = "zoom_pan_right", motionEasing = "ease_out",
        motionIntensity = 1.35f, motionSpeed = 1.25f,
        motionParallax = 0.25f, motionHandheld = 0.2f,
        motionAtmosphere = "golden_glow")
    "calm" -> scene.copy(
        motion = "ken_burns", motionEasing = "cinematic",
        motionIntensity = 0.65f, motionSpeed = 0.8f,
        motionParallax = 0.2f, motionHandheld = 0f,
        motionAtmosphere = "none")
    "handheld_doc" -> scene.copy(
        motion = "handheld", motionEasing = "ease_in_out",
        motionIntensity = 0.9f, motionSpeed = 1f,
        motionParallax = 0.15f, motionHandheld = 0.65f,
        motionAtmosphere = "none")
    else -> scene
}

fun motionSummaryLabel38(project: VideoProject): String {
    val moving = project.scenes.count { sceneHasAdvancedMotion(it) }
    val parallax = project.scenes.count {
        it.motionParallax > 0.01f || it.motion == "parallax" }
    val atmosphere = project.scenes.count {
        normalizeMotionAtmosphere(it.motionAtmosphere) != "none" }
    return "حركة محلية: $moving/${project.scenes.size} مشهد متحرك، " +
        "بارالاكس $parallax، أجواء ضوئية $atmosphere"
}

// --- Media3 effects ---------------------------------------------------------

@OptIn(UnstableApi::class)
fun motionEffect38(scene: Scene, durationMs: Long): MatrixTransformation? {
    if (durationMs <= 0 || !sceneHasAdvancedMotion(scene)) return null
    return MatrixTransformation { presentationTimeUs ->
        val rawT = (presentationTimeUs / 1000f / durationMs)
            .coerceIn(0f, 1f)
        val transform = motionTransformAt(scene, rawT)
        Matrix().apply {
            postScale(transform.scale, transform.scale)
            if (transform.rotationDeg != 0f)
                postRotate(transform.rotationDeg)
            postTranslate(transform.translateX, transform.translateY)
        }
    }
}

private fun atmosphereBitmap(kind: String): Bitmap {
    val size = 256
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    when (kind) {
        "light_sweep" -> {
            paint.shader = LinearGradient(
                0f, 0f, size.toFloat(), 0f,
                intArrayOf(
                    AndroidColor.TRANSPARENT,
                    AndroidColor.argb(150, 255, 236, 190),
                    AndroidColor.argb(210, 255, 255, 255),
                    AndroidColor.argb(150, 255, 236, 190),
                    AndroidColor.TRANSPARENT),
                floatArrayOf(0f, 0.38f, 0.5f, 0.62f, 1f),
                Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        }
        "golden_glow" -> {
            paint.shader = RadialGradient(
                size / 2f, size / 2f, size * 0.72f,
                intArrayOf(
                    AndroidColor.argb(165, 255, 205, 105),
                    AndroidColor.argb(70, 255, 170, 60),
                    AndroidColor.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        }
        else -> { // vignette
            paint.shader = RadialGradient(
                size / 2f, size / 2f, size * 0.72f,
                intArrayOf(
                    AndroidColor.TRANSPARENT,
                    AndroidColor.TRANSPARENT,
                    AndroidColor.argb(185, 0, 0, 0)),
                floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        }
    }
    return bitmap
}

@OptIn(UnstableApi::class)
private class AtmosphereOverlay38(
    private val kind: String,
    private val durationMs: Long,
    private val intensity: Float
) : BitmapOverlay() {
    private val bitmap: Bitmap = atmosphereBitmap(kind)

    override fun getBitmap(presentationTimeUs: Long): Bitmap = bitmap

    override fun getOverlaySettings(
        presentationTimeUs: Long
    ): OverlaySettings {
        val t = if (durationMs > 0)
            (presentationTimeUs / 1000f / durationMs).coerceIn(0f, 1f)
        else 0f
        val strength = intensity.coerceIn(0f, 2.5f)
        return when (kind) {
            "light_sweep" -> StaticOverlaySettings.Builder()
                .setBackgroundFrameAnchor(-1.3f + 2.6f * t, 0f)
                .setOverlayFrameAnchor(0f, 0f)
                .setScale(0.62f, 2.4f)
                .setAlphaScale((0.42f * strength).coerceIn(0f, 0.85f))
                .build()
            "golden_glow" -> StaticOverlaySettings.Builder()
                .setBackgroundFrameAnchor(0f, 0f)
                .setOverlayFrameAnchor(0f, 0f)
                .setScale(2f, 2f)
                .setAlphaScale(
                    ((0.34f + 0.14f * sin(PI * t).toFloat()) * strength)
                        .coerceIn(0f, 0.9f))
                .build()
            else -> StaticOverlaySettings.Builder()
                .setBackgroundFrameAnchor(0f, 0f)
                .setOverlayFrameAnchor(0f, 0f)
                .setScale(2f, 2f)
                .setAlphaScale((0.62f * strength).coerceIn(0f, 1f))
                .build()
        }
    }
}

@OptIn(UnstableApi::class)
private class ParallaxForegroundOverlay38(
    private val bitmap: Bitmap,
    private val scene: Scene,
    private val durationMs: Long
) : BitmapOverlay() {
    override fun getBitmap(presentationTimeUs: Long): Bitmap = bitmap

    override fun getOverlaySettings(
        presentationTimeUs: Long
    ): OverlaySettings {
        val rawT = if (durationMs > 0)
            (presentationTimeUs / 1000f / durationMs).coerceIn(0f, 1f)
        else 0f
        val transform = motionTransformAt(scene, rawT)
        val depth = maxOf(scene.motionParallax.coerceIn(0f, 1f),
            if (scene.motion == "parallax") 0.65f else 0f)
        // Foreground copy moves against the background camera path.
        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(
                (-transform.translateX * 1.7f).coerceIn(-0.45f, 0.45f),
                (-transform.translateY * 1.7f).coerceIn(-0.45f, 0.45f))
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(1.58f + 0.1f * rawT, 1.58f + 0.1f * rawT)
            .setAlphaScale((0.1f + 0.3f * depth).coerceIn(0f, 0.45f))
            .build()
    }
}

private fun centerCropBitmap(source: Bitmap, fraction: Float): Bitmap {
    val f = fraction.coerceIn(0.4f, 1f)
    val width = (source.width * f).toInt().coerceAtLeast(1)
    val height = (source.height * f).toInt().coerceAtLeast(1)
    val left = ((source.width - width) / 2).coerceAtLeast(0)
    val top = ((source.height - height) / 2).coerceAtLeast(0)
    return Bitmap.createBitmap(source, left, top, width, height)
}

// Export-start speedup: decoded+cropped parallax foregrounds are
// reused across scenes/exports instead of re-decoding per scene.
object ParallaxBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.byteCount
    }
    fun get(uri: String): Bitmap? = cache.get(uri)
    fun put(uri: String, bitmap: Bitmap) { cache.put(uri, bitmap) }
}

/**
 * All 3.8 video effects for an image scene, in pipeline order:
 * camera matrix, simulated parallax foreground, atmosphere. Returns an
 * empty list for a still scene so identity scenes stay effect-free.
 */
@OptIn(UnstableApi::class)
fun motionEffectsForScene38(
    context: Context, scene: Scene, durationMs: Long
): List<Effect> {
    if (!sceneHasAdvancedMotion(scene) || durationMs <= 0) return emptyList()
    val effects = mutableListOf<Effect>()
    motionEffect38(scene, durationMs)?.let { effects += it }
    val overlays = mutableListOf<TextureOverlay>()
    val wantsParallax = scene.motionParallax > 0.01f ||
        scene.motion == "parallax"
    if (wantsParallax && scene.imageUri.isNotBlank()) {
        val foreground = ParallaxBitmapCache.get(scene.imageUri)
            ?: runCatching {
                val decoded = decodeDownsampled(
                    context, scene.imageUri, 720)
                    ?: return@runCatching null
                centerCropBitmap(decoded, 0.72f)
            }.getOrNull()?.also {
                ParallaxBitmapCache.put(scene.imageUri, it) }
        if (foreground != null) {
            overlays += ParallaxForegroundOverlay38(
                foreground, scene, durationMs)
        }
    }
    val atmosphere = normalizeMotionAtmosphere(scene.motionAtmosphere)
    if (atmosphere != "none") {
        overlays += AtmosphereOverlay38(
            atmosphere, durationMs, scene.motionIntensity)
    }
    if (overlays.isNotEmpty()) effects += OverlayEffect(overlays)
    return effects
}

// --- UI ---------------------------------------------------------------------

@Composable
private fun MotionPathPreview38(scene: Scene) {
    val gold = StudioGoldBright
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier.fillMaxWidth().height(96.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surface)))
            .padding(8.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            // Frame guide.
            drawRect(
                color = muted.copy(alpha = 0.45f),
                topLeft = Offset(size.width * 0.18f, size.height * 0.14f),
                size = androidx.compose.ui.geometry.Size(
                    size.width * 0.64f, size.height * 0.72f),
                style = Stroke(width = 2f))
            val points = (0..24).map { step ->
                val transform = motionTransformAt(scene, step / 24f)
                Offset(
                    center.x + transform.translateX * size.width * 0.9f,
                    center.y - transform.translateY * size.height * 0.9f)
            }
            val path = Path().apply {
                if (points.isNotEmpty()) {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
            }
            drawPath(path, color = gold, style = Stroke(width = 4f))
            points.firstOrNull()?.let {
                drawCircle(muted, radius = 6f, center = it) }
            points.lastOrNull()?.let {
                drawCircle(gold, radius = 8f, center = it) }
            // Focus point marker.
            drawCircle(
                color = gold.copy(alpha = 0.9f), radius = 5f,
                center = Offset(
                    size.width * scene.focusX.coerceIn(0f, 1f),
                    size.height * scene.focusY.coerceIn(0f, 1f)))
        }
    }
    Text(
        "معاينة مسار الكاميرا: النقطة الرمادية البداية والذهبية النهاية، " +
            "والإطار يوضح اتجاه الحركة قبل الإنتاج.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun MotionRecipePanel38(
    scene: Scene,
    onChange: (Scene) -> Unit,
    onApplyToAll: () -> Unit,
    onApplyToFollowing: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // 4.3: motion effects apply to stills at export; say so when
        // the chosen medium is a video clip, with a one-tap switch.
        if (scene.preferredMedia == "video" &&
            scene.videoUri.isNotBlank() &&
            normalizeMotion38(scene.motion) != "none") {
            Text("⚠ الوسيط المختار فيديو: حركة الصورة المحلية لن " +
                "تُطبَّق عند التصدير. بدّل الوسيط إلى الصورة إن " +
                "أردت الحركة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
            if (scene.imageUri.isNotBlank()) OutlinedButton(
                onClick = { onChange(scene.copy(
                    preferredMedia = "image")) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text("استخدم الصورة مع الحركة") }
        }
        ChoiceRow("حركة المشهد المحلية (للصور)", MOTION_OPTIONS_38,
            normalizeMotion38(scene.motion)) {
            onChange(scene.copy(motion = it)) }
        ChoiceRow("منحنى التسارع", MOTION_EASING_OPTIONS,
            normalizeMotionEasing(scene.motionEasing)) {
            onChange(scene.copy(motionEasing = it)) }
        Text("شدة الحركة ${(scene.motionIntensity * 100).toInt()}٪",
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = scene.motionIntensity,
            onValueChange = { onChange(scene.copy(motionIntensity = it)) },
            valueRange = 0f..2f, modifier = Modifier.fillMaxWidth())
        Text("سرعة الحركة ${"%.2f".format(scene.motionSpeed)}×",
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = scene.motionSpeed,
            onValueChange = { onChange(scene.copy(motionSpeed = it)) },
            valueRange = 0.4f..2f, modifier = Modifier.fillMaxWidth())
        Text("بارالاكس عمقي ${(scene.motionParallax * 100).toInt()}٪ " +
            "(محاكاة طبقة أمامية من الصورة نفسها)",
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = scene.motionParallax,
            onValueChange = { onChange(scene.copy(motionParallax = it)) },
            valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
        Text("انجراف يدوي خفيف ${(scene.motionHandheld * 100).toInt()}٪",
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = scene.motionHandheld,
            onValueChange = { onChange(scene.copy(motionHandheld = it)) },
            valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
        ChoiceRow("أجواء ضوئية", MOTION_ATMOSPHERE_OPTIONS,
            normalizeMotionAtmosphere(scene.motionAtmosphere)) {
            onChange(scene.copy(motionAtmosphere = it)) }
        MotionPathPreview38(scene)
        Text(motionDescription38(scene),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold)
        Text("وصفات حركة جاهزة",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "deep_documentary" to "وثائقي عميق",
                "living_city" to "مدينة حية",
                "energetic" to "حماسي",
                "calm" to "هادئ",
                "handheld_doc" to "يدوي وثائقي"
            ).forEach { (preset, label) ->
                OutlinedButton(
                    onClick = { onChange(motionRecipePreset(scene, preset)) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.AutoAwesome,
                        contentDescription = "وصفة $label",
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(label)
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onApplyToAll,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.DoneAll,
                    contentDescription = "تطبيق وصفة الحركة على الكل")
                Spacer(Modifier.width(4.dp))
                Text("وصفة الحركة على الكل")
            }
            OutlinedButton(onClick = onApplyToFollowing,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.PlayArrow,
                    contentDescription = "تطبيق وصفة الحركة على المشاهد التالية")
                Spacer(Modifier.width(4.dp))
                Text("على المشاهد التالية")
            }
            OutlinedButton(
                onClick = {
                    onChange(scene.copy(
                        motion = "none", motionEasing = "linear",
                        motionIntensity = 1f, motionSpeed = 1f,
                        motionParallax = 0f, motionHandheld = 0f,
                        motionAtmosphere = "none"))
                },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.Timeline,
                    contentDescription = "إعادة الحركة للوضع الثابت")
                Spacer(Modifier.width(4.dp))
                Text("إعادة الحركة")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MetaChip(motionLabel38(scene.motion), Icons.Default.Timeline)
            MetaChip(motionEasingLabel(scene.motionEasing),
                Icons.Default.Tune)
            if (scene.motionParallax > 0.01f)
                MetaChip("بارالاكس", Icons.Default.AutoAwesome)
        }
    }
}
