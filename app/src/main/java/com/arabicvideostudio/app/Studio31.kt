package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// 3.1 — themes, colours and a settings control centre.
//
// Seven complete themes (dark + light each; 4.2 brand default), accent picker
// (swatches + custom hue), and one AppSettings model that the user fully
// owns: every value is persisted locally, applied instantly app-wide via
// the live StudioPalette tokens, exportable/importable as JSON, and wired
// to real behaviour (new-project defaults, scene defaults, backup
// interval, history limit, haptics, density, animations...).
// Fully local: no network, no new dependencies, no project-format change.
// ---------------------------------------------------------------------------

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

const val APP_VERSION = "5.7.0"

/** 4.2: approved brand identity (DESIGN.md) — purple-to-orange play
 *  ribbon from the official 4.1.5 icon; default theme, others kept. */
const val BRAND_THEME_ID = "studio_ribbon"
val BrandGradientStart = Color(0xFF7C3AED)
val BrandGradientEnd = Color(0xFFFF8A3D)

// --- Themes -----------------------------------------------------------------

/** One complete theme: accent family + dark/light surfaces. */
data class StudioThemeDef(
    val id: String, val label: String, val description: String,
    val accent: Color, val accentBright: Color, val accentDeep: Color,
    val ink: Color, val surfaceDark: Color, val surfaceVariantDark: Color,
    val ivory: Color, val sand: Color, val bronze: Color,
    val lightBackground: Color, val lightSurface: Color,
    val lightSurfaceVariant: Color, val tertiary: Color
)

val studioThemes: List<StudioThemeDef> = listOf(
    // 4.2 default identity, exact DESIGN.md tokens: accent is the
    // readable dark-mode primary, bright is the orange ribbon end,
    // deep is the purple ribbon start; surfaces/text per DESIGN.md.
    StudioThemeDef(
        BRAND_THEME_ID, "شريط الاستوديو",
        "الهوية الرسمية: شريط تشغيل بنفسجي إلى برتقالي على داكن سينمائي",
        Color(0xFFA78BFA), Color(0xFFFF8A3D), Color(0xFF7C3AED),
        Color(0xFF12101F), Color(0xFF1D1930), Color(0xFF2A2444),
        Color(0xFFEDEAF6), Color(0xFFC9C2DE), Color(0xFF8E87A8),
        Color(0xFFFAF8FF), Color(0xFFFFFFFF), Color(0xFFEDE9FE),
        Color(0xFFFF8A3D)),
    StudioThemeDef(
        "yemeni_gold", "سينمائي يمني ذهبي", "هوية الاستوديو الأصلية: فحمي وذهبي عتيق",
        Color(0xFFD9A441), Color(0xFFF2C14E), Color(0xFF8A5A12),
        Color(0xFF0D0B08), Color(0xFF1E1A13), Color(0xFF2A251D),
        Color(0xFFF7EEDC), Color(0xFFE8DCC3), Color(0xFF6B4A16),
        Color(0xFFFAF3E3), Color(0xFFFFFDF6), Color(0xFFEEE2CB),
        Color(0xFFB7A6E8)),
    StudioThemeDef(
        "night_blue", "ليلي أزرق", "أزرق ليلي عميق بلمسة سماوية هادئة",
        Color(0xFF4A90D9), Color(0xFF7AB8F5), Color(0xFF1D4E7E),
        Color(0xFF070D16), Color(0xFF101A28), Color(0xFF1A2838),
        Color(0xFFEAF2FC), Color(0xFFC9DCEF), Color(0xFF274B6B),
        Color(0xFFEEF4FB), Color(0xFFF8FBFF), Color(0xFFDCE9F5),
        Color(0xFF8FE3D4)),
    StudioThemeDef(
        "emerald", "زمردي", "أخضر زمردي غني يليق بالطبيعة والوثائقي",
        Color(0xFF1FA37A), Color(0xFF3ED6A4), Color(0xFF0B5C43),
        Color(0xFF06120D), Color(0xFF0F2018), Color(0xFF183024),
        Color(0xFFEAF7F0), Color(0xFFCDE8D8), Color(0xFF14503A),
        Color(0xFFEDF7F1), Color(0xFFF8FFFB), Color(0xFFD8EEE1),
        Color(0xFFF2C14E)),
    StudioThemeDef(
        "warm_amber", "عنبري دافئ", "عنبر وبرتقالي دافئ لأجواء حماسية",
        Color(0xFFE07B2A), Color(0xFFF5A54E), Color(0xFF8A4210),
        Color(0xFF140B05), Color(0xFF241610), Color(0xFF332016),
        Color(0xFFFBF0E4), Color(0xFFF0DCC4), Color(0xFF6B3410),
        Color(0xFFFBF2E7), Color(0xFFFFFCF7), Color(0xFFF3E2CC),
        Color(0xFFE86A8A)),
    StudioThemeDef(
        "soft_rose", "وردي ناعم", "وردي رقيق أنيق للمحتوى الخفيف",
        Color(0xFFD96A92), Color(0xFFF29BBB), Color(0xFF8A2F52),
        Color(0xFF140A10), Color(0xFF24141C), Color(0xFF33202A),
        Color(0xFFFBEEF3), Color(0xFFF0D4DE), Color(0xFF6B2440),
        Color(0xFFFBF0F4), Color(0xFFFFF9FB), Color(0xFFF5DEE7),
        Color(0xFFB7A6E8)),
    StudioThemeDef(
        "silver_mono", "أحادي فضي", "فضي ورمادي هادئ بتركيز كامل على المحتوى",
        Color(0xFF9AA3AD), Color(0xFFC9D1D9), Color(0xFF525A63),
        Color(0xFF0B0C0E), Color(0xFF191B1E), Color(0xFF24272B),
        Color(0xFFF2F4F6), Color(0xFFD8DDE2), Color(0xFF3E454D),
        Color(0xFFF2F3F5), Color(0xFFFFFFFF), Color(0xFFE3E6EA),
        Color(0xFF7AB8F5))
)

fun themeById(id: String): StudioThemeDef =
    studioThemes.firstOrNull { it.id == id } ?: studioThemes.first()

/** Pure HSV -> RGB (0..255), unit-tested; hue wraps 0..360. */
fun hueToRgb255(hue: Float, saturation: Float, value: Float): Triple<Int, Int, Int> {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)
    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r, g, b) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Triple(((r + m) * 255f).roundToInt().coerceIn(0, 255),
        ((g + m) * 255f).roundToInt().coerceIn(0, 255),
        ((b + m) * 255f).roundToInt().coerceIn(0, 255))
}

fun hueToColor(hue: Float, saturation: Float, value: Float): Color {
    val (r, g, b) = hueToRgb255(hue, saturation, value)
    return Color(r, g, b)
}

/** Accent family for a custom hue (accent/bright/deep/pale). */
fun accentFamilyForHue(hue: Float): List<Color> = listOf(
    hueToColor(hue, 0.72f, 0.85f),   // accent
    hueToColor(hue, 0.62f, 0.97f),   // bright
    hueToColor(hue, 0.80f, 0.52f),   // deep
    hueToColor(hue, 0.35f, 1.00f))   // pale

/** Live design tokens read by every screen through the StudioGold*
 *  getters; changing them recomposes the whole app instantly. */
data class StudioTokens(
    val accent: Color, val accentBright: Color, val accentDeep: Color,
    val accentPale: Color, val ink: Color, val ivory: Color,
    val sand: Color, val bronze: Color, val charcoal: Color,
    // 4.2 brand gradient (purple -> orange) + readable text on it.
    val gradientStart: Color, val gradientEnd: Color,
    val onGradient: Color, val isBrand: Boolean)

fun tokensFor(theme: StudioThemeDef, dark: Boolean, accentHue: Float): StudioTokens {
    val family = if (accentHue >= 0f) accentFamilyForHue(accentHue)
        else listOf(theme.accent, theme.accentBright, theme.accentDeep,
            hueToColor(42f, 0.35f, 1f).let {
                if (theme.id == "yemeni_gold") Color(0xFFFFE3A3)
                else theme.accentBright.copy(alpha = 0.85f) })
    val brand = theme.id == BRAND_THEME_ID && accentHue < 0f
    return StudioTokens(
        accent = family[0], accentBright = family[1],
        accentDeep = family[2],
        accentPale = if (brand) Color(0xFFEDE9FE) else family[3],
        ink = if (dark) theme.ink else theme.lightBackground,
        ivory = if (dark) theme.ivory
            else if (brand) Color(0xFF17122B) else Color(0xFF211A10),
        sand = theme.sand, bronze = theme.bronze,
        charcoal = if (brand) Color(0xFF1A1025) else Color(0xFF12100D),
        gradientStart = if (brand) BrandGradientStart else family[2],
        gradientEnd = if (brand) BrandGradientEnd else family[1],
        onGradient = if (brand) Color.White else Color(0xFF12100D),
        isBrand = brand)
}

/** WCAG relative luminance (pure, unit-tested in 4.2). */
fun relativeLuminance42(color: Color): Double {
    fun channel(c: Float): Double {
        val v = c.toDouble()
        return if (v <= 0.03928) v / 12.92
            else Math.pow((v + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) +
        0.0722 * channel(color.blue)
}

/** WCAG contrast ratio 1..21 (pure, unit-tested in 4.2). */
fun contrastRatio42(foreground: Color, background: Color): Double {
    val a = relativeLuminance42(foreground)
    val b = relativeLuminance42(background)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}

/** Global live palette + UX switches read during composition. */
object StudioPalette {
    var tokens by mutableStateOf(tokensFor(studioThemes.first(), false, -1f))
    var animationsEnabled by mutableStateOf(true)
    var glassEnabled by mutableStateOf(true)
    var largerTouch by mutableStateOf(false)
    var density by mutableStateOf("comfortable") // compact|comfortable|large
    fun apply(settings: AppSettings, dark: Boolean) {
        tokens = tokensFor(themeById(settings.themeId), dark, settings.accentHue)
        animationsEnabled = settings.animations && !settings.reduceMotion
        glassEnabled = settings.glassEffect
        largerTouch = settings.largerTouch
        density = settings.density
    }
}

/** Minimum touch target honouring the user's larger-touch setting. */
fun studioTouchDp(): Int = if (StudioPalette.largerTouch) 56 else 48

fun HapticFeedback.performIf(enabled: Boolean, type: HapticFeedbackType) {
    if (enabled) performHapticFeedback(type)
}

fun studioColorScheme(settings: AppSettings, dark: Boolean): ColorScheme {
    val theme = themeById(settings.themeId)
    val t = tokensFor(theme, dark, settings.accentHue)
    // Glassmorphism: surfaces turn translucent over the gradient
    // backdrop (StudioGlass.kt); disabling glass restores opaque fills.
    val surfaceAlpha = glassSurfaceAlpha(dark, settings.glassEffect)
    val variantAlpha = glassVariantAlpha(dark, settings.glassEffect)
    val highAlpha = (variantAlpha + 0.10f).coerceAtMost(1f)
    val highestAlpha = (variantAlpha + 0.16f).coerceAtMost(1f)
    // 4.2: exact DESIGN.md schemes for the approved brand identity.
    if (t.isBrand) return if (dark) darkColorScheme(
        primary = Color(0xFFA78BFA), onPrimary = Color(0xFF1A1025),
        primaryContainer = Color(0xFF7C3AED), onPrimaryContainer = Color.White,
        secondary = Color(0xFFFF8A3D), onSecondary = Color(0xFF1A1025),
        secondaryContainer = Color(0xFF2A2444),
        onSecondaryContainer = Color(0xFFEDEAF6),
        tertiary = Color(0xFFFF8A3D), onTertiary = Color(0xFF1A1025),
        background = Color(0xFF12101F), onBackground = Color(0xFFEDEAF6),
        surface = Color(0xFF1D1930).copy(alpha = surfaceAlpha),
        onSurface = Color(0xFFEDEAF6),
        surfaceVariant = Color(0xFF2A2444).copy(alpha = variantAlpha),
        surfaceContainerLow = Color(0xFF1D1930).copy(alpha = surfaceAlpha),
        surfaceContainer = Color(0xFF1D1930).copy(alpha = surfaceAlpha),
        surfaceContainerHigh = Color(0xFF2A2444).copy(alpha = highAlpha),
        surfaceContainerHighest = Color(0xFF2A2444)
            .copy(alpha = highestAlpha),
        onSurfaceVariant = Color(0xFFC9C2DE),
        outline = Color(0xFF8E87A8),
        error = Color(0xFFFFB4AB), errorContainer = Color(0xFF5C2018),
        onErrorContainer = Color(0xFFFFDAD2)
    ) else lightColorScheme(
        primary = Color(0xFF6D28D9), onPrimary = Color.White,
        primaryContainer = Color(0xFFEDE9FE),
        onPrimaryContainer = Color(0xFF17122B),
        secondary = Color(0xFF9A3412), onSecondary = Color.White,
        secondaryContainer = Color(0xFFEDE9FE),
        onSecondaryContainer = Color(0xFF17122B),
        tertiary = Color(0xFF9A3412), onTertiary = Color.White,
        background = Color(0xFFFAF8FF), onBackground = Color(0xFF17122B),
        surface = Color(0xFFFFFFFF).copy(alpha = surfaceAlpha),
        onSurface = Color(0xFF17122B),
        surfaceVariant = Color(0xFFEDE9FE).copy(alpha = variantAlpha),
        surfaceContainerLow = Color(0xFFFFFFFF).copy(alpha = surfaceAlpha),
        surfaceContainer = Color(0xFFFFFFFF).copy(alpha = surfaceAlpha),
        surfaceContainerHigh = Color(0xFFEDE9FE).copy(alpha = highAlpha),
        surfaceContainerHighest = Color(0xFFEDE9FE)
            .copy(alpha = highestAlpha),
        onSurfaceVariant = Color(0xFF4B4560),
        outline = Color(0xFF7A7392),
        error = Color(0xFFBA1A1A), errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B))
    return if (dark) darkColorScheme(
        primary = t.accentBright, onPrimary = t.charcoal,
        primaryContainer = t.accentDeep.copy(alpha = 0.55f),
        onPrimaryContainer = t.accentPale,
        secondary = theme.sand, onSecondary = t.charcoal,
        secondaryContainer = theme.surfaceVariantDark,
        onSecondaryContainer = theme.ivory,
        tertiary = theme.tertiary, onTertiary = t.charcoal,
        background = theme.ink, onBackground = theme.ivory,
        surface = theme.surfaceDark.copy(alpha = surfaceAlpha),
        onSurface = theme.ivory,
        surfaceVariant = theme.surfaceVariantDark.copy(alpha = variantAlpha),
        surfaceContainerLow = theme.surfaceDark.copy(alpha = surfaceAlpha),
        surfaceContainer = theme.surfaceDark.copy(alpha = surfaceAlpha),
        surfaceContainerHigh = theme.surfaceVariantDark
            .copy(alpha = highAlpha),
        surfaceContainerHighest = theme.surfaceVariantDark
            .copy(alpha = highestAlpha),
        onSurfaceVariant = theme.sand.copy(alpha = 0.88f),
        outline = theme.bronze.copy(alpha = 0.9f),
        error = Color(0xFFFFB4A2), errorContainer = Color(0xFF5C2018),
        onErrorContainer = Color(0xFFFFDAD2)
    ) else lightColorScheme(
        primary = t.accentDeep, onPrimary = Color.White,
        primaryContainer = t.accentBright.copy(alpha = 0.45f),
        onPrimaryContainer = t.charcoal,
        secondary = theme.bronze, onSecondary = Color.White,
        secondaryContainer = theme.lightSurfaceVariant,
        onSecondaryContainer = t.charcoal,
        tertiary = theme.accentDeep, onTertiary = Color.White,
        background = theme.lightBackground, onBackground = Color(0xFF211A10),
        surface = theme.lightSurface.copy(alpha = surfaceAlpha),
        onSurface = Color(0xFF211A10),
        surfaceVariant = theme.lightSurfaceVariant.copy(alpha = variantAlpha),
        surfaceContainerLow = theme.lightSurface.copy(alpha = surfaceAlpha),
        surfaceContainer = theme.lightSurface.copy(alpha = surfaceAlpha),
        surfaceContainerHigh = theme.lightSurfaceVariant
            .copy(alpha = highAlpha),
        surfaceContainerHighest = theme.lightSurfaceVariant
            .copy(alpha = highestAlpha),
        onSurfaceVariant = Color(0xFF55483A),
        outline = theme.accentDeep.copy(alpha = 0.65f),
        error = Color(0xFFB3261E), errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B))
}

/** Typography scaled by the user's font-size setting.
 *  4.2: DESIGN.md Arabic scale (generous line heights); system sans
 *  fallback — no font is downloaded, the app stays fully local. */
fun studioTypography(fontScale: Float): Typography {
    val s = fontScale.coerceIn(0.85f, 1.3f)
    return Typography(
        headlineSmall = TextStyle(fontSize = (28f * s).sp,
            lineHeight = (38f * s).sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = (22f * s).sp,
            lineHeight = (32f * s).sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = (17f * s).sp,
            lineHeight = (26f * s).sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = TextStyle(fontSize = (15f * s).sp,
            lineHeight = (25f * s).sp),
        bodySmall = TextStyle(fontSize = (13f * s).sp,
            lineHeight = (20f * s).sp),
        labelMedium = TextStyle(fontSize = (13f * s).sp,
            lineHeight = (20f * s).sp, fontWeight = FontWeight.SemiBold),
        labelSmall = TextStyle(fontSize = (12f * s).sp,
            lineHeight = (19f * s).sp, fontWeight = FontWeight.SemiBold))
}

// --- App settings model -----------------------------------------------------

/**
 * Every user-owned setting. Defaults reproduce the pre-3.1 behaviour, so
 * upgrading changes nothing until the user chooses. Persisted as JSON in
 * UxPrefs; exportable/importable; each field is wired to real behaviour.
 */
data class AppSettings(
    // 4.1 global UI language: ar (RTL) | en (LTR)
    val language: String = "ar",
    // Appearance
    val themeId: String = BRAND_THEME_ID, // 4.2 approved identity default
    val accentHue: Float = -1f,          // -1 = theme accent
    val fontScale: Float = 1f,
    val density: String = "comfortable", // compact|comfortable|large
    val animations: Boolean = true,
    // Modern glassmorphism: translucent frosted surfaces over a soft
    // gradient backdrop on every display screen (StudioGlass.kt).
    val glassEffect: Boolean = true,
    // Production defaults (new projects)
    val defaultPlatform: String = "YouTube 16:9",
    val defaultResolution: String = "720",
    val defaultFps: Int = 24,
    val defaultBitrateMbps: Int = 4,
    val defaultRenderMode: String = "fast",
    // Audio defaults (new projects)
    val defaultNarrationVolume: Float = 1f,
    val defaultMusicVolume: Float = 1f,
    val defaultMusicFadeOutSec: Float = 2f,
    val defaultDucking: Boolean = false,
    val defaultDuckingLevelPercent: Int = 35,
    val defaultAudioBitrateKbps: Int = 128,
    // 3.3 voice defaults (new projects)
    val defaultVoicePreset: String = "documentary",
    val defaultVoicePitch: Float = 0.82f,
    val defaultVoiceRate: Float = 0.92f,
    val defaultVoiceEq: String = "cinematic",
    // Subtitle defaults (new projects)
    val defaultSubtitleStyle: String = "custom", // custom|hormozi|documentary|cinematic
    val defaultSubtitlePosition: String = "bottom",
    val defaultSubtitleScale: Float = 1f,
    val defaultSubtitleColor: String = "white",
    val defaultSubtitleBurnIn: Boolean = false,
    // Scene defaults (new scenes)
    val defaultSceneDurationSec: Int = 8,
    val defaultSceneMotion: String = "none",
    val defaultSceneTransition: String = "cut",
    // Storage & backup
    val backupReminder: Boolean = true,
    val backupIntervalDays: Int = 7,
    val exportHistoryLimit: Int = 50,
    // Accessibility
    val haptics: Boolean = true,
    val largerTouch: Boolean = false,
    val reduceMotion: Boolean = false,
    // 3.5 generation defaults (new projects)
    val defaultGenPlatform: String = "",
    val defaultGenModel: String = "",
    val defaultStyleLock: String = "",
    val defaultForbiddenElements: String = "",
    // 3.7 generation cost estimates (user-entered; app never pays)
    val defaultGenCostPerAttempt: Double = 0.0,
    val defaultGenCurrency: String = "USD",
    val genPlatformCostsJson: String = ""
)

fun normalizeSettings(s: AppSettings): AppSettings = s.copy(
    language = if (s.language == "en") "en" else "ar",
    themeId = themeById(s.themeId).id,
    accentHue = if (s.accentHue < 0f) -1f else s.accentHue % 360f,
    fontScale = s.fontScale.coerceIn(0.85f, 1.3f),
    density = if (s.density in listOf("compact", "comfortable", "large"))
        s.density else "comfortable",
    defaultResolution = if (s.defaultResolution == "720") "720" else "1080",
    defaultFps = if (s.defaultFps == 24) 24 else 30,
    defaultBitrateMbps = s.defaultBitrateMbps.coerceIn(0, 50),
    defaultRenderMode = if (s.defaultRenderMode in
        listOf("fast", "balanced", "max")) s.defaultRenderMode else "balanced",
    defaultNarrationVolume = s.defaultNarrationVolume.coerceIn(0f, 1.5f),
    defaultMusicVolume = s.defaultMusicVolume.coerceIn(0f, 1.5f),
    defaultMusicFadeOutSec = s.defaultMusicFadeOutSec.coerceIn(0f, 10f),
    defaultDuckingLevelPercent = s.defaultDuckingLevelPercent.coerceIn(0, 100),
    defaultAudioBitrateKbps = listOf(96, 128, 192, 256)
        .minByOrNull { abs(it - s.defaultAudioBitrateKbps) } ?: 128,
    defaultVoicePreset = voicePresetById(s.defaultVoicePreset).id,
    defaultVoicePitch = s.defaultVoicePitch.coerceIn(0.5f, 2f),
    defaultVoiceRate = s.defaultVoiceRate.coerceIn(0.5f, 2f),
    defaultVoiceEq = if (s.defaultVoiceEq in
        listOf("none", "clarity", "warm", "radio", "cinematic"))
        s.defaultVoiceEq else "cinematic",
    defaultSubtitleStyle = if (s.defaultSubtitleStyle in
        listOf("custom", "hormozi", "documentary", "cinematic"))
        s.defaultSubtitleStyle else "custom",
    defaultSubtitlePosition = if (s.defaultSubtitlePosition in
        listOf("bottom", "center", "top")) s.defaultSubtitlePosition else "bottom",
    defaultSubtitleScale = s.defaultSubtitleScale.coerceIn(0.5f, 2f),
    defaultSubtitleColor = if (s.defaultSubtitleColor in
        listOf("white", "yellow", "cyan")) s.defaultSubtitleColor else "white",
    defaultSceneDurationSec = s.defaultSceneDurationSec.coerceIn(1, 60),
    defaultSceneMotion = normalizeMotion38(s.defaultSceneMotion),
    defaultSceneTransition = if (s.defaultSceneTransition == "fade")
        "fade" else "cut",
    backupIntervalDays = s.backupIntervalDays.coerceIn(1, 90),
    exportHistoryLimit = s.exportHistoryLimit.coerceIn(5, 200),
    defaultGenCostPerAttempt = s.defaultGenCostPerAttempt
        .coerceIn(0.0, 1_000_000.0),
    defaultGenCurrency = s.defaultGenCurrency.ifBlank { "USD" },
    genPlatformCostsJson = platformCostsToJson(
        parsePlatformCosts(s.genPlatformCostsJson)))

fun serializeSettings(s: AppSettings): String {
    val n = normalizeSettings(s)
    return JSONObject()
        .put("app", "arabic-video-studio-settings").put("version", 44)
        .put("language", n.language)
        .put("themeId", n.themeId).put("accentHue", n.accentHue.toDouble())
        .put("fontScale", n.fontScale.toDouble()).put("density", n.density)
        .put("animations", n.animations)
        .put("glassEffect", n.glassEffect)
        .put("defaultPlatform", n.defaultPlatform)
        .put("defaultResolution", n.defaultResolution)
        .put("defaultFps", n.defaultFps)
        .put("defaultBitrateMbps", n.defaultBitrateMbps)
        .put("defaultRenderMode", n.defaultRenderMode)
        .put("defaultNarrationVolume", n.defaultNarrationVolume.toDouble())
        .put("defaultMusicVolume", n.defaultMusicVolume.toDouble())
        .put("defaultMusicFadeOutSec", n.defaultMusicFadeOutSec.toDouble())
        .put("defaultDucking", n.defaultDucking)
        .put("defaultDuckingLevelPercent", n.defaultDuckingLevelPercent)
        .put("defaultAudioBitrateKbps", n.defaultAudioBitrateKbps)
        .put("defaultVoicePreset", n.defaultVoicePreset)
        .put("defaultVoicePitch", n.defaultVoicePitch.toDouble())
        .put("defaultVoiceRate", n.defaultVoiceRate.toDouble())
        .put("defaultVoiceEq", n.defaultVoiceEq)
        .put("defaultSubtitleStyle", n.defaultSubtitleStyle)
        .put("defaultSubtitlePosition", n.defaultSubtitlePosition)
        .put("defaultSubtitleScale", n.defaultSubtitleScale.toDouble())
        .put("defaultSubtitleColor", n.defaultSubtitleColor)
        .put("defaultSubtitleBurnIn", n.defaultSubtitleBurnIn)
        .put("defaultSceneDurationSec", n.defaultSceneDurationSec)
        .put("defaultSceneMotion", n.defaultSceneMotion)
        .put("defaultSceneTransition", n.defaultSceneTransition)
        .put("backupReminder", n.backupReminder)
        .put("backupIntervalDays", n.backupIntervalDays)
        .put("exportHistoryLimit", n.exportHistoryLimit)
        .put("haptics", n.haptics).put("largerTouch", n.largerTouch)
        .put("reduceMotion", n.reduceMotion)
        .put("defaultGenPlatform", n.defaultGenPlatform)
        .put("defaultGenModel", n.defaultGenModel)
        .put("defaultStyleLock", n.defaultStyleLock)
        .put("defaultForbiddenElements", n.defaultForbiddenElements)
        .put("defaultGenCostPerAttempt", n.defaultGenCostPerAttempt)
        .put("defaultGenCurrency", n.defaultGenCurrency)
        .put("genPlatformCostsJson", n.genPlatformCostsJson)
        .toString()
}

/** Parse settings JSON; unknown/missing fields fall back to defaults.
 *  Returns null only when the text is not a JSON object at all. */
fun parseSettings(json: String?): AppSettings? {
    if (json.isNullOrBlank()) return null
    val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
    // 4.3: reject foreign/empty JSON instead of silently resetting.
    val marker = o.optString("app", "")
    if (marker.isNotBlank() &&
        marker != "arabic-video-studio-settings") return null
    val knownKeys = listOf("language", "themeId", "defaultPlatform",
        "defaultResolution", "backupReminder", "defaultVoicePreset")
    if (marker.isBlank() && !o.has("version") &&
        knownKeys.count { o.has(it) } < 3) return null
    val d = AppSettings()
    return normalizeSettings(AppSettings(
        language = o.optString("language", d.language),
        // 4.2 visual migration only: pre-4.2 settings on the old gold
        // default move to the approved identity; gold stays selectable.
        themeId = o.optString("themeId", d.themeId).let { saved ->
            if (o.optInt("version", 0) < 42 && saved == "yemeni_gold")
                BRAND_THEME_ID else saved },
        accentHue = o.optDouble("accentHue", -1.0).toFloat(),
        fontScale = o.optDouble("fontScale", 1.0).toFloat(),
        density = o.optString("density", d.density),
        animations = o.optBoolean("animations", d.animations),
        glassEffect = o.optBoolean("glassEffect", d.glassEffect),
        defaultPlatform = o.optString("defaultPlatform", d.defaultPlatform),
        defaultResolution = o.optString("defaultResolution", d.defaultResolution),
        defaultFps = o.optInt("defaultFps", d.defaultFps),
        defaultBitrateMbps = o.optInt("defaultBitrateMbps", d.defaultBitrateMbps),
        defaultRenderMode = o.optString("defaultRenderMode", d.defaultRenderMode),
        defaultNarrationVolume = o.optDouble(
            "defaultNarrationVolume", 1.0).toFloat(),
        defaultMusicVolume = o.optDouble("defaultMusicVolume", 1.0).toFloat(),
        defaultMusicFadeOutSec = o.optDouble(
            "defaultMusicFadeOutSec", 2.0).toFloat(),
        defaultDucking = o.optBoolean("defaultDucking", d.defaultDucking),
        defaultDuckingLevelPercent = o.optInt(
            "defaultDuckingLevelPercent", d.defaultDuckingLevelPercent),
        defaultAudioBitrateKbps = o.optInt(
            "defaultAudioBitrateKbps", d.defaultAudioBitrateKbps),
        defaultVoicePreset = o.optString(
            "defaultVoicePreset", d.defaultVoicePreset),
        defaultVoicePitch = o.optDouble(
            "defaultVoicePitch", 0.82).toFloat(),
        defaultVoiceRate = o.optDouble(
            "defaultVoiceRate", 0.92).toFloat(),
        defaultVoiceEq = o.optString("defaultVoiceEq", d.defaultVoiceEq),
        defaultSubtitleStyle = o.optString(
            "defaultSubtitleStyle", d.defaultSubtitleStyle),
        defaultSubtitlePosition = o.optString(
            "defaultSubtitlePosition", d.defaultSubtitlePosition),
        defaultSubtitleScale = o.optDouble(
            "defaultSubtitleScale", 1.0).toFloat(),
        defaultSubtitleColor = o.optString(
            "defaultSubtitleColor", d.defaultSubtitleColor),
        defaultSubtitleBurnIn = o.optBoolean(
            "defaultSubtitleBurnIn", d.defaultSubtitleBurnIn),
        defaultSceneDurationSec = o.optInt(
            "defaultSceneDurationSec", d.defaultSceneDurationSec),
        defaultSceneMotion = o.optString(
            "defaultSceneMotion", d.defaultSceneMotion),
        defaultSceneTransition = o.optString(
            "defaultSceneTransition", d.defaultSceneTransition),
        backupReminder = o.optBoolean("backupReminder", d.backupReminder),
        backupIntervalDays = o.optInt(
            "backupIntervalDays", d.backupIntervalDays),
        exportHistoryLimit = o.optInt(
            "exportHistoryLimit", d.exportHistoryLimit),
        haptics = o.optBoolean("haptics", d.haptics),
        largerTouch = o.optBoolean("largerTouch", d.largerTouch),
        reduceMotion = o.optBoolean("reduceMotion", d.reduceMotion),
        defaultGenPlatform = o.optString(
            "defaultGenPlatform", d.defaultGenPlatform),
        defaultGenModel = o.optString(
            "defaultGenModel", d.defaultGenModel),
        defaultStyleLock = o.optString(
            "defaultStyleLock", d.defaultStyleLock),
        defaultForbiddenElements = o.optString(
            "defaultForbiddenElements", d.defaultForbiddenElements),
        defaultGenCostPerAttempt = o.optDouble(
            "defaultGenCostPerAttempt", d.defaultGenCostPerAttempt),
        defaultGenCurrency = o.optString(
            "defaultGenCurrency", d.defaultGenCurrency),
        genPlatformCostsJson = o.optString(
            "genPlatformCostsJson", d.genPlatformCostsJson)))
}

/** Settings sections for the control centre + search + per-section reset. */
val settingsSections: List<Pair<String, String>> = listOf(
    "appearance" to "المظهر والثيمات والألوان",
    "production" to "الإنتاج الافتراضي",
    "audio" to "الصوت الافتراضي",
    "subtitles" to "الترجمة الافتراضية",
    "scenes" to "المشاهد الافتراضية",
    "generation" to "التوليد والمراجع وقفل الأسلوب",
    "storage" to "التخزين والنسخ الاحتياطي",
    "accessibility" to "إمكانية الوصول",
    "about" to "حول ودليل ونقل الإعدادات")

private val settingsKeywords: Map<String, String> = mapOf(
    "appearance" to "ثيم لون ألوان خط كثافة حركة مظهر داكن فاتح زجاجي شفاف شفافة ضبابي زجاج عصري",
    "production" to "منصة دقة إطارات معدل بت وضع إنتاج يوتيوب شورتس",
    "audio" to "صوت راوٍ موسيقى تلاشي خفض aac مستوى صوت شخصية طبقة سرعة معادل",
    "subtitles" to "ترجمة حرق موضع حجم لون أسلوب هورموزي",
    "scenes" to "مشهد مدة حركة انتقال زوم تلاشي",
    "generation" to "توليد مرجع مراجع شخصية أسلوب قفل بذرة seed منصة نموذج ممنوعات كلفة سعر عملة سجل محاولات",
    "storage" to "نسخ احتياطي تذكير سجل تصدير ذاكرة تنظيف تخزين",
    "accessibility" to "اهتزاز لمس حركة خط وصول",
    "about" to "حول دليل إصدار تصدير استيراد إعدادات إعادة ضبط")

fun settingsSectionMatches(sectionId: String, query: String): Boolean {
    val q = query.trim()
    if (q.isBlank()) return true
    val label = settingsSections.firstOrNull { it.first == sectionId }
        ?.second ?: ""
    val keywords = settingsKeywords[sectionId] ?: ""
    return q.split(Regex("\\s+")).all { word ->
        label.contains(word) || keywords.contains(word) }
}

/** Reset one section (or "all") to defaults, keeping the rest. */
fun resetSettingsSection(s: AppSettings, sectionId: String): AppSettings {
    val d = AppSettings()
    return when (sectionId) {
        "appearance" -> s.copy(themeId = d.themeId, accentHue = d.accentHue,
            fontScale = d.fontScale, density = d.density,
            animations = d.animations, glassEffect = d.glassEffect)
        "production" -> s.copy(defaultPlatform = d.defaultPlatform,
            defaultResolution = d.defaultResolution, defaultFps = d.defaultFps,
            defaultBitrateMbps = d.defaultBitrateMbps,
            defaultRenderMode = d.defaultRenderMode)
        "audio" -> s.copy(defaultNarrationVolume = d.defaultNarrationVolume,
            defaultMusicVolume = d.defaultMusicVolume,
            defaultMusicFadeOutSec = d.defaultMusicFadeOutSec,
            defaultDucking = d.defaultDucking,
            defaultDuckingLevelPercent = d.defaultDuckingLevelPercent,
            defaultAudioBitrateKbps = d.defaultAudioBitrateKbps,
            defaultVoicePreset = d.defaultVoicePreset,
            defaultVoicePitch = d.defaultVoicePitch,
            defaultVoiceRate = d.defaultVoiceRate,
            defaultVoiceEq = d.defaultVoiceEq)
        "subtitles" -> s.copy(defaultSubtitleStyle = d.defaultSubtitleStyle,
            defaultSubtitlePosition = d.defaultSubtitlePosition,
            defaultSubtitleScale = d.defaultSubtitleScale,
            defaultSubtitleColor = d.defaultSubtitleColor,
            defaultSubtitleBurnIn = d.defaultSubtitleBurnIn)
        "scenes" -> s.copy(
            defaultSceneDurationSec = d.defaultSceneDurationSec,
            defaultSceneMotion = d.defaultSceneMotion,
            defaultSceneTransition = d.defaultSceneTransition)
        "generation" -> s.copy(
            defaultGenPlatform = d.defaultGenPlatform,
            defaultGenModel = d.defaultGenModel,
            defaultStyleLock = d.defaultStyleLock,
            defaultForbiddenElements = d.defaultForbiddenElements,
            defaultGenCostPerAttempt = d.defaultGenCostPerAttempt,
            defaultGenCurrency = d.defaultGenCurrency,
            genPlatformCostsJson = d.genPlatformCostsJson)
        "storage" -> s.copy(backupReminder = d.backupReminder,
            backupIntervalDays = d.backupIntervalDays,
            exportHistoryLimit = d.exportHistoryLimit)
        "accessibility" -> s.copy(haptics = d.haptics,
            largerTouch = d.largerTouch, reduceMotion = d.reduceMotion)
        "all" -> d
        else -> s
    }
}

/** Apply the user's defaults to a newly created project. Template scenes
 *  keep their designed motion/durations; production/audio/subtitle
 *  defaults apply to every new project. */
fun applyAppSettingsToProject(project: VideoProject,
                              s: AppSettings): VideoProject {
    // 3.9: a generation recipe carries its own linked defaults (style
    // lock, voice, subtitles, export); user settings still supply the
    // generation platform/cost defaults, but must not flatten the recipe.
    if (project.recipeKind.isNotBlank()) {
        return project.copy(
            genCostPerAttempt = s.defaultGenCostPerAttempt,
            genCostCurrency = s.defaultGenCurrency,
            genPlatformCostsJson = s.genPlatformCostsJson,
            scenes = project.scenes.map { scene ->
                if (scene.genPlatform.isBlank() &&
                    s.defaultGenPlatform.isNotBlank())
                    scene.copy(genPlatform = s.defaultGenPlatform)
                else scene })
    }
    var p = project.copy(
        resolution = s.defaultResolution, fps = s.defaultFps,
        bitrateMbps = s.defaultBitrateMbps,
        renderMode = s.defaultRenderMode,
        narrationVolume = s.defaultNarrationVolume,
        musicVolume = s.defaultMusicVolume,
        musicFadeOutSec = s.defaultMusicFadeOutSec,
        ducking = s.defaultDucking,
        duckingLevelPercent = s.defaultDuckingLevelPercent,
        audioBitrateKbps = s.defaultAudioBitrateKbps,
        voicePreset = s.defaultVoicePreset,
        voicePitch = s.defaultVoicePitch,
        voiceRate = s.defaultVoiceRate,
        voiceEq = s.defaultVoiceEq,
        styleLock = s.defaultStyleLock,
        forbiddenElements = s.defaultForbiddenElements,
        genModelDefault = s.defaultGenModel,
        genCostPerAttempt = s.defaultGenCostPerAttempt,
        genCostCurrency = s.defaultGenCurrency,
        genPlatformCostsJson = s.genPlatformCostsJson,
        scenes = project.scenes.map { scene ->
            if (scene.genPlatform.isBlank() &&
                s.defaultGenPlatform.isNotBlank())
                scene.copy(genPlatform = s.defaultGenPlatform)
            else scene })
    if (s.defaultSubtitleStyle != "custom")
        p = applySubtitleStylePreset(p, s.defaultSubtitleStyle)
    // The user's explicit subtitle choices sit on top of the preset base.
    return p.copy(
        subtitlePosition = s.defaultSubtitlePosition,
        subtitleScale = s.defaultSubtitleScale,
        subtitleColor = s.defaultSubtitleColor,
        subtitleBurnIn = s.defaultSubtitleBurnIn)
}

/** A fresh scene honouring the user's scene defaults. */
fun defaultScene(s: AppSettings, title: String): Scene = Scene(
    title = title, duration = s.defaultSceneDurationSec,
    motion = s.defaultSceneMotion,
    transition = s.defaultSceneTransition)

// --- Settings control centre UI ---------------------------------------------

@Composable
private fun SettingsSectionCard(
    id: String, icon: ImageVector, title: String,
    expanded: Boolean, onToggle: () -> Unit, onReset: () -> Unit,
    content: @Composable () -> Unit
) {
    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        highlighted = expanded) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = studioTouchDp().dp)
                    .clickable { onToggle() }) {
                GoldMedallion(icon, title, size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Text(title, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onReset,
                    modifier = Modifier.size(studioTouchDp().dp)) {
                    Icon(Icons.Default.RestartAlt,
                        contentDescription = tr("إعادة ضبط قسم $title", "Reset the $title section"))
                }
                Icon(if (expanded) Icons.Default.ExpandLess
                    else Icons.Default.ExpandMore,
                    contentDescription = if (expanded)
                        tr("طي قسم $title", "Collapse the $title section") else "فتح قسم $title")
            }
            if (expanded) {
                content()
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(label: String, description: String,
                              checked: Boolean,
                              onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = studioTouchDp().dp)
            .clickable { onCheckedChange(!checked) }) {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodySmall)
            Text(description, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsSliderRow(label: String, valueText: String,
                              value: Float,
                              range: ClosedFloatingPointRange<Float>,
                              onValueChange: (Float) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(valueText, style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
        }
        GoldSlider(value = value, onValueChange = onValueChange,
            valueRange = range, modifier = Modifier.fillMaxWidth())
    }
}

/** Live preview: a miniature studio screen in the chosen theme/accent. */
@Composable
private fun ThemePreviewCard(settings: AppSettings, dark: Boolean) {
    val theme = themeById(settings.themeId)
    val t = tokensFor(theme, dark, settings.accentHue)
    val bg = if (dark) theme.ink else theme.lightBackground
    val surface = (if (dark) theme.surfaceDark else theme.lightSurface)
        .copy(alpha = glassSurfaceAlpha(dark, settings.glassEffect))
    val onBg = if (dark) theme.ivory
        else if (t.isBrand) Color(0xFF17122B) else Color(0xFF211A10)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.verticalGradient(listOf(bg,
            glassBlendOver(t.accentDeep, bg,
                if (settings.glassEffect) 0.35f else 0f))))
        .border(1.5.dp, t.accent.copy(alpha = 0.7f),
            RoundedCornerShape(24.dp))
        .padding(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(
                        listOf(t.gradientStart, t.gradientEnd))),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Movie,
                        contentDescription = tr("معاينة الثيم", "Theme preview"),
                        tint = t.onGradient, modifier = Modifier.size(24.dp))
                }
                Column {
                    Text(theme.label, color = onBg,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Text(if (dark) tr("الوضع الداكن", "Dark mode") else "الوضع الفاتح",
                        color = t.accentBright,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(tr("مشهد ١", "Scene 1"), "صوت", "ترجمة").forEach { label ->
                    Surface(shape = RoundedCornerShape(50), color = surface,
                        border = BorderStroke(1.dp,
                            t.accent.copy(alpha = 0.55f))) {
                        Text(label, color = onBg,
                            modifier = Modifier.padding(
                                horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(
                    listOf(t.gradientStart, t.gradientEnd))),
                contentAlignment = Alignment.Center) {
                Text(tr("⬆ إنتاج MP4", "⬆ Produce MP4"), color = t.onGradient,
                    fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(surface)
                .border(1.dp, t.accent.copy(alpha = 0.5f),
                    RoundedCornerShape(26.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround) {
                listOf(tr("المشاهد", "Scenes"), "الصوت", "الترجمة", "التصدير", "المعاينة")
                    .forEachIndexed { i, label ->
                        Text(label, maxLines = 1,
                            color = if (i == 3) t.charcoal else onBg,
                            fontWeight = if (i == 3) FontWeight.Bold
                                else FontWeight.Normal,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (i == 3) t.accentBright
                                    else Color.Transparent)
                                .padding(horizontal = 7.dp, vertical = 4.dp))
                    }
            }
        }
    }
}

/**
 * The 3.1 settings control centre: search, collapsible sections, themes
 * with live preview, accent picker, every default wired to behaviour,
 * per-section/all reset with confirmation, settings JSON export/import.
 */
@Composable
fun SettingsControlCenter(
    ux: UxPrefs, settings: AppSettings, dark: Boolean,
    themeMode: String,
    onSettingsChange: (AppSettings) -> Unit,
    onThemeMode: (String) -> Unit,
    onResetHints: () -> Unit, onDismiss: () -> Unit,
    onOpenGuide: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var expanded by remember {
        mutableStateOf(setOf("appearance")) }
    var pendingReset by remember { mutableStateOf<String?>(null) }
    // 5.6 DeepCore: imported settings wait for diff preview + approval.
    var pendingImported by remember { mutableStateOf<AppSettings?>(null) }
    var pendingCacheClear by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var cacheBytes by remember {
        mutableStateOf(runCatching {
            directorySizeBytes(context.cacheDir) }.getOrDefault(0L)) }
    var historyCount by remember {
        mutableStateOf(runCatching {
            ExportHistoryStore(context).load().size }.getOrDefault(0)) }
    fun update(next: AppSettings) =
        onSettingsChange(normalizeSettings(next))
    val exportSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(serializeSettings(settings)
                        .toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
            }.isSuccess
            message = if (ok) tr("حُفظت إعداداتك في ملف JSON", "Your settings were saved to a JSON file")
                else "تعذر حفظ ملف الإعدادات"
        }
    }
    val importSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    readTextCapped(it) ?: error("too large")
                }
            }.getOrNull()
            val imported = parseSettings(text)
            if (imported != null) {
                pendingImported = normalizeSettings(imported)
                message = tr("راجع فروق الإعدادات المستوردة ثم اعتمدها", "Review the imported settings differences, then apply them")
            } else message = tr("تعذر الاستيراد: الملف غير صالح", "Import failed: the file is not valid")
        }
    }
    fun sectionVisible(id: String) = settingsSectionMatches(id, query)
    fun isOpen(id: String) = query.isNotBlank() || id in expanded

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Settings,
            contentDescription = tr("مركز الإعدادات", "Settings centre")) },
        title = { StudioDialogTitle(Icons.Default.Tune,
            tr("مركز التحكم والإعدادات", "Settings & control center")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("أنت صاحب القرار: المظهر واللغة والوصول تُطبَّق ", "You decide: appearance, language and accessibility apply ") +
                    "فورًا، وافتراضيات الإنتاج والصوت والترجمة والتوليد " +
                    "تظهر في مشاريعك ومشاهدك الجديدة دون مس القائمة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(query, { query = it },
                    label = { Text(tr("ابحث في الإعدادات", "Search the settings")) },
                    leadingIcon = { Icon(Icons.Default.Search,
                        contentDescription = tr("بحث الإعدادات", "Settings search")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                if (message.isNotBlank()) Text(message,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary)

                if (sectionVisible("appearance")) SettingsSectionCard(
                    "appearance", Icons.Default.Palette,
                    "المظهر والثيمات والألوان",
                    isOpen("appearance"),
                    onToggle = { expanded = if ("appearance" in expanded)
                        expanded - "appearance" else expanded + "appearance" },
                    onReset = { pendingReset = "appearance" }) {
                    ChoiceRow(tr("لغة الواجهة", "Interface language"),
                        listOf("ar" to "العربية (RTL)",
                            "en" to "English (LTR)"),
                        settings.language) {
                        UiLang.apply(it)
                        update(settings.copy(language = it)) }
                    ThemePreviewCard(settings, dark)
                    // 5.6 DeepCore: WCAG contrast audit of chosen theme.
                    remember(settings.themeId, dark, settings.accentHue) {
                        runCatching { deepenCoreContrastAudit(
                            settings.themeId, dark, settings.accentHue) }
                            .getOrNull() }
                        ?.let { DeepCoreThemeCard(it) }
                    Text(tr("اختر ثيمك", "Choose your theme"), fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall)
                    studioThemes.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { theme ->
                                val selected = settings.themeId == theme.id
                                Card(onClick = {
                                    update(settings.copy(
                                        themeId = theme.id,
                                        // 4.3: choosing the brand theme
                                        // restores the approved identity.
                                        accentHue = if (theme.id ==
                                            BRAND_THEME_ID) -1f
                                            else settings.accentHue)) },
                                    modifier = Modifier.weight(1f)
                                        .heightIn(min = 76.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) theme.accentBright
                                        else theme.accent.copy(alpha = 0.4f)),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (dark)
                                            theme.surfaceDark
                                        else theme.lightSurface)) {
                                    Column(Modifier.padding(10.dp),
                                        verticalArrangement =
                                            Arrangement.spacedBy(5.dp)) {
                                        Row(horizontalArrangement =
                                            Arrangement.spacedBy(4.dp)) {
                                            listOf(theme.accentBright,
                                                theme.accent,
                                                theme.accentDeep).forEach { c ->
                                                Box(Modifier.size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(c))
                                            }
                                            if (selected) Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription =
                                                    tr("الثيم المختار", "Selected theme"),
                                                tint = theme.accentBright,
                                                modifier = Modifier.size(18.dp))
                                        }
                                        Text(theme.label,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme
                                                .typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                        Text(theme.description,
                                            style = MaterialTheme
                                                .typography.labelSmall,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    ChoiceRow(tr("الوضع", "Mode"), listOf("system" to "حسب النظام",
                        "dark" to tr("داكن", "Dark"), "light" to "فاتح"), themeMode) {
                        onThemeMode(it) }
                    Text(tr("لون التمييز", "Accent colour"), fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = settings.accentHue < 0f,
                            onClick = { update(settings.copy(
                                accentHue = -1f)) },
                            label = { Text(tr("لون الثيم", "Theme colour")) },
                            modifier = Modifier.heightIn(
                                min = studioTouchDp().dp))
                        listOf(42f, 210f, 160f, 24f, 335f, 265f, 0f, 120f)
                            .forEach { hue ->
                                val c = hueToColor(hue, 0.72f, 0.88f)
                                Box(Modifier.size(studioTouchDp().dp)
                                    .clip(CircleShape).background(c)
                                    .border(
                                        if (settings.accentHue == hue)
                                            3.dp else 1.dp,
                                        if (settings.accentHue == hue)
                                            MaterialTheme.colorScheme.onSurface
                                        else c.copy(alpha = 0.5f),
                                        CircleShape)
                                    .clickable { update(settings.copy(
                                        accentHue = hue)) })
                            }
                    }
                    SettingsSliderRow(tr("درجة لون مخصصة", "Custom colour shade"),
                        if (settings.accentHue < 0f) tr("لون الثيم", "Theme colour")
                        else "${settings.accentHue.roundToInt()}°",
                        if (settings.accentHue < 0f) 42f
                        else settings.accentHue, 0f..360f) {
                        update(settings.copy(accentHue = it)) }
                    SettingsSliderRow(tr("حجم الخط", "Font size"),
                        "${(settings.fontScale * 100).roundToInt()}٪",
                        settings.fontScale, 0.85f..1.3f) {
                        update(settings.copy(fontScale = it)) }
                    ChoiceRow(tr("كثافة العرض", "Display density"), listOf(
                        "compact" to "مدمجة", "comfortable" to "مريحة",
                        "large" to "واسعة"), settings.density) {
                        update(settings.copy(density = it)) }
                    SettingsSwitchRow(tr("الحركات والانتقالات", "Motion and transitions"),
                        "حركات التنقل والضغط في الواجهة",
                        settings.animations) {
                        update(settings.copy(animations = it)) }
                    SettingsSwitchRow(tr("المظهر الزجاجي العصري", "Modern glass look"),
                        "أسطح شفافة متدرجة فوق خلفية ملوّنة ناعمة في كل الشاشات: " +
                            "الرئيسية والمحرر والمساعد والإعدادات",
                        settings.glassEffect) {
                        update(settings.copy(glassEffect = it)) }
                }

                if (sectionVisible("production")) SettingsSectionCard(
                    "production", Icons.Default.Movie,
                    "الإنتاج الافتراضي",
                    isOpen("production"),
                    onToggle = { expanded = if ("production" in expanded)
                        expanded - "production" else expanded + "production" },
                    onReset = { pendingReset = "production" }) {
                    Text(tr("تُطبَّق على كل مشروع جديد تنشئه.", "Applied to every new project you create."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoiceRow(tr("المنصة الافتراضية", "Default platform"), listOf(
                        "YouTube 16:9" to "YouTube 16:9",
                        "Shorts 9:16" to "Shorts 9:16"),
                        settings.defaultPlatform) {
                        update(settings.copy(defaultPlatform = it)) }
                    ChoiceRow(tr("الدقة الافتراضية", "Default resolution"), listOf(
                        "1080" to "1080p", "720" to "720p"),
                        settings.defaultResolution) {
                        update(settings.copy(defaultResolution = it)) }
                    ChoiceRow(tr("الإطارات الافتراضية", "Default frame rate"), listOf(
                        "24" to "24", "30" to "30"),
                        settings.defaultFps.toString()) {
                        update(settings.copy(
                            defaultFps = it.toIntOrNull() ?: 30)) }
                    ChoiceRow(tr("معدل البت الافتراضي", "Default bitrate"), listOf(
                        "0" to "تلقائي", "4" to "4Mbps",
                        "8" to "8Mbps", "16" to "16Mbps"),
                        settings.defaultBitrateMbps.toString()) {
                        update(settings.copy(
                            defaultBitrateMbps = it.toIntOrNull() ?: 0)) }
                    ChoiceRow(tr("وضع الإنتاج الافتراضي", "Default production mode"), listOf(
                        "fast" to "سريع", "balanced" to "متوازن",
                        "max" to "أقصى جودة"),
                        settings.defaultRenderMode) {
                        update(settings.copy(defaultRenderMode = it)) }
                }

                if (sectionVisible("audio")) SettingsSectionCard(
                    "audio", Icons.Default.GraphicEq,
                    "الصوت الافتراضي",
                    isOpen("audio"),
                    onToggle = { expanded = if ("audio" in expanded)
                        expanded - "audio" else expanded + "audio" },
                    onReset = { pendingReset = "audio" }) {
                    SettingsSliderRow(tr("مستوى الراوي", "Narration level"),
                        "${(settings.defaultNarrationVolume * 100).roundToInt()}٪",
                        settings.defaultNarrationVolume, 0f..1.5f) {
                        update(settings.copy(defaultNarrationVolume = it)) }
                    SettingsSliderRow(tr("مستوى الموسيقى", "Music level"),
                        "${(settings.defaultMusicVolume * 100).roundToInt()}٪",
                        settings.defaultMusicVolume, 0f..1.5f) {
                        update(settings.copy(defaultMusicVolume = it)) }
                    SettingsSliderRow(tr("تلاشي خروج الموسيقى", "Music fade-out"),
                        "${"%.1f".format(settings.defaultMusicFadeOutSec)} ث",
                        settings.defaultMusicFadeOutSec, 0f..5f) {
                        update(settings.copy(defaultMusicFadeOutSec = it)) }
                    SettingsSwitchRow(tr("خفض الموسيقى عند كلام الراوي", "Duck the music while the narrator speaks"),
                        "Ducking تلقائي في المشاريع الجديدة",
                        settings.defaultDucking) {
                        update(settings.copy(defaultDucking = it)) }
                    SettingsSliderRow(tr("مستوى الخفض", "Ducking depth"),
                        "${settings.defaultDuckingLevelPercent}٪",
                        settings.defaultDuckingLevelPercent.toFloat(),
                        0f..100f) {
                        update(settings.copy(
                            defaultDuckingLevelPercent = it.roundToInt())) }
                    ChoiceRow(tr("معدل بت الصوت AAC", "AAC audio bitrate"), listOf(
                        "96" to "96k", "128" to "128k",
                        "192" to "192k", "256" to "256k"),
                        settings.defaultAudioBitrateKbps.toString()) {
                        update(settings.copy(defaultAudioBitrateKbps =
                            it.toIntOrNull() ?: 128)) }
                    ChoiceRow(tr("الشخصية الصوتية الافتراضية", "Default voice"),
                        voicePresets.map { it.id to it.label },
                        settings.defaultVoicePreset) {
                        val preset = voicePresetById(it)
                        update(settings.copy(defaultVoicePreset = it,
                            defaultVoicePitch = preset.pitch,
                            defaultVoiceRate = preset.rate,
                            defaultVoiceEq = preset.eq)) }
                    SettingsSliderRow(tr("طبقة الصوت الافتراضية", "Default pitch"),
                        "%.2f".format(settings.defaultVoicePitch),
                        settings.defaultVoicePitch, 0.5f..2f) {
                        update(settings.copy(defaultVoicePitch = it)) }
                    SettingsSliderRow(tr("سرعة الصوت الافتراضية", "Default speed"),
                        "%.2f".format(settings.defaultVoiceRate),
                        settings.defaultVoiceRate, 0.5f..2f) {
                        update(settings.copy(defaultVoiceRate = it)) }
                    ChoiceRow(tr("معادل الصوت الافتراضي", "Default EQ"), listOf(
                        "none" to "بدون", "clarity" to "وضوح",
                        "warm" to "دفء", "radio" to "راديو",
                        "cinematic" to "سينمائي"),
                        settings.defaultVoiceEq) {
                        update(settings.copy(defaultVoiceEq = it)) }
                }

                if (sectionVisible("subtitles")) SettingsSectionCard(
                    "subtitles", Icons.Default.Subtitles,
                    "الترجمة الافتراضية",
                    isOpen("subtitles"),
                    onToggle = { expanded = if ("subtitles" in expanded)
                        expanded - "subtitles" else expanded + "subtitles" },
                    onReset = { pendingReset = "subtitles" }) {
                    ChoiceRow(tr("أسلوب الترجمة الأساسي", "Base caption style"), listOf(
                        "custom" to "مخصص", "hormozi" to "هورموزي",
                        "documentary" to "وثائقي",
                        "cinematic" to "سينمائي"),
                        settings.defaultSubtitleStyle) {
                        update(settings.copy(defaultSubtitleStyle = it)) }
                    Text(tr("الأسلوب أساس، وخياراتك التالية تُبنى فوقه.", "The style is the base; your next choices build on top of it."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoiceRow(tr("الموضع", "Position"), listOf("bottom" to "أسفل",
                        "center" to "وسط", "top" to "أعلى"),
                        settings.defaultSubtitlePosition) {
                        update(settings.copy(defaultSubtitlePosition = it)) }
                    SettingsSliderRow(tr("حجم الترجمة", "Caption size"),
                        "${(settings.defaultSubtitleScale * 100).roundToInt()}٪",
                        settings.defaultSubtitleScale, 0.5f..2f) {
                        update(settings.copy(defaultSubtitleScale = it)) }
                    ChoiceRow(tr("اللون", "Colour"), listOf("white" to "أبيض",
                        "yellow" to "أصفر", "cyan" to "سماوي"),
                        settings.defaultSubtitleColor) {
                        update(settings.copy(defaultSubtitleColor = it)) }
                    SettingsSwitchRow(tr("حرق الترجمة داخل الفيديو", "Burn the captions into the video"),
                        "تظهر الترجمة مدمجة في MP4 افتراضيًا",
                        settings.defaultSubtitleBurnIn) {
                        update(settings.copy(defaultSubtitleBurnIn = it)) }
                }

                if (sectionVisible("scenes")) SettingsSectionCard(
                    "scenes", Icons.Default.Timeline,
                    "المشاهد الافتراضية",
                    isOpen("scenes"),
                    onToggle = { expanded = if ("scenes" in expanded)
                        expanded - "scenes" else expanded + "scenes" },
                    onReset = { pendingReset = "scenes" }) {
                    Text(tr("تُطبَّق على كل مشهد جديد تضيفه.", "Applied to every new scene you add."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SettingsSliderRow(tr("مدة المشهد الافتراضية", "Default scene duration"),
                        "${settings.defaultSceneDurationSec} ثوانٍ",
                        settings.defaultSceneDurationSec.toFloat(),
                        1f..30f) {
                        update(settings.copy(
                            defaultSceneDurationSec = it.roundToInt())) }
                    ChoiceRow(tr("حركة المشهد الافتراضية", "Default scene motion"),
                        MOTION_OPTIONS_38,
                        settings.defaultSceneMotion) {
                        update(settings.copy(defaultSceneMotion = it)) }
                    ChoiceRow(tr("انتقال المشهد الافتراضي", "Default scene transition"), listOf(
                        "cut" to "قطع", "fade" to "تلاشٍ للأسود"),
                        settings.defaultSceneTransition) {
                        update(settings.copy(defaultSceneTransition = it)) }
                }

                if (sectionVisible("generation")) SettingsSectionCard(
                    "generation", Icons.Default.AutoAwesome,
                    "التوليد والمراجع وقفل الأسلوب",
                    isOpen("generation"),
                    onToggle = { expanded = if ("generation" in expanded)
                        expanded - "generation" else expanded + "generation" },
                    onReset = { pendingReset = "generation" }) {
                    Text(tr("تُطبَّق على كل مشروع جديد؛ المراجع والبذرة ", "Applied to every new project; the references and seed ") +
                        "لكل مشروع من بطاقة قفل الأسلوب في المشاهد.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(settings.defaultGenPlatform,
                        { update(settings.copy(defaultGenPlatform = it)) },
                        label = { Text(tr("منصة التوليد الافتراضية", "Default generation platform")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true)
                    OutlinedTextField(settings.defaultGenModel,
                        { update(settings.copy(defaultGenModel = it)) },
                        label = { Text(tr("نموذج التوليد الافتراضي", "Default generation model")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true)
                    OutlinedTextField(settings.defaultStyleLock,
                        { update(settings.copy(defaultStyleLock = it)) },
                        label = { Text(tr("قفل الأسلوب الافتراضي", "Default style lock")) },
                        modifier = Modifier.fillMaxWidth(), minLines = 2)
                    OutlinedTextField(settings.defaultForbiddenElements,
                        { update(settings.copy(
                            defaultForbiddenElements = it)) },
                        label = { Text(tr("الممنوعات الافتراضية", "Default negative prompt")) },
                        modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Text(tr("كلفة التوليد التقديرية (تُطبَّق على المشاريع ", "Estimated generation cost (applied to new ") +
                        "الجديدة؛ التطبيق لا يدفع ولا يتصل بأي منصة)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoiceRow(tr("عملة الكلفة", "Cost currency"), listOf(
                        "USD" to "USD", "EUR" to "EUR", "SAR" to "SAR",
                        "AED" to "AED", "YER" to "YER", "EGP" to "EGP",
                        "نقاط" to "نقاط"),
                        settings.defaultGenCurrency) {
                        update(settings.copy(defaultGenCurrency = it)) }
                    var genCostText by remember(
                        settings.defaultGenCostPerAttempt) {
                        mutableStateOf(
                            if (settings.defaultGenCostPerAttempt > 0)
                                settings.defaultGenCostPerAttempt.toString()
                            else "") }
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(genCostText,
                            { genCostText = it },
                            label = { Text(tr("كلفة المحاولة الافتراضية", "Default attempt cost")) },
                            modifier = Modifier.weight(1f),
                            singleLine = true)
                        OutlinedButton(onClick = {
                                val value = genCostText.trim()
                                    .replace(',', '.').toDoubleOrNull()
                                if (value != null && value >= 0) update(
                                    settings.copy(
                                        defaultGenCostPerAttempt = value))
                            }, modifier = Modifier.heightIn(min = 52.dp)) {
                            Text(tr("حفظ", "Save")) }
                    }
                    val settingsPlatformCosts =
                        parsePlatformCosts(settings.genPlatformCostsJson)
                    settingsPlatformCosts.entries.sortedBy { it.key }
                        .forEach { (name, cost) ->
                            Row(verticalAlignment =
                                    Alignment.CenterVertically,
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                                    .heightIn(min = 48.dp)) {
                                Text("$name: " + formatCost(cost,
                                    settings.defaultGenCurrency) +
                                    " / محاولة",
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = { update(
                                        settings.copy(
                                            genPlatformCostsJson =
                                                platformCostsToJson(
                                                    settingsPlatformCosts -
                                                        name))) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)) {
                                    Text(tr("حذف", "Delete")) }
                            }
                        }
                    var costPlatformName by remember {
                        mutableStateOf("") }
                    var costPlatformValue by remember {
                        mutableStateOf("") }
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(costPlatformName,
                            { costPlatformName = it },
                            label = { Text(tr("منصة بكلفة خاصة", "Platform with a specific cost")) },
                            modifier = Modifier.weight(1f),
                            singleLine = true)
                        OutlinedTextField(costPlatformValue,
                            { costPlatformValue = it },
                            label = { Text(tr("الكلفة", "Cost")) },
                            modifier = Modifier.width(110.dp),
                            singleLine = true)
                        OutlinedButton(onClick = {
                                val name = costPlatformName.trim()
                                val value = costPlatformValue.trim()
                                    .replace(',', '.').toDoubleOrNull()
                                if (name.isNotBlank() && value != null &&
                                    value >= 0) {
                                    update(settings.copy(
                                        genPlatformCostsJson =
                                            platformCostsToJson(
                                                settingsPlatformCosts +
                                                    (name to value))))
                                    costPlatformName = ""
                                    costPlatformValue = ""
                                }
                            }, modifier = Modifier.heightIn(min = 52.dp)) {
                            Text(tr("إضافة", "Add")) }
                    }
                }

                if (sectionVisible("storage")) SettingsSectionCard(
                    "storage", Icons.Default.Storage,
                    "التخزين والنسخ الاحتياطي",
                    isOpen("storage"),
                    onToggle = { expanded = if ("storage" in expanded)
                        expanded - "storage" else expanded + "storage" },
                    onReset = { pendingReset = "storage" }) {
                    SettingsSwitchRow(tr("تذكير النسخ الاحتياطي", "Backup reminder"),
                        "آخر نسخة: " + if (ux.lastBackupMs > 0)
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                                .format(Date(ux.lastBackupMs))
                        else "لا توجد بعد",
                        settings.backupReminder) {
                        update(settings.copy(backupReminder = it)) }
                    ChoiceRow(tr("فترة التذكير", "Reminder period"), listOf("1" to "يوم",
                        "3" to "3 أيام", "7" to "أسبوع",
                        "14" to "أسبوعان", "30" to "شهر"),
                        settings.backupIntervalDays.toString()) {
                        update(settings.copy(backupIntervalDays =
                            it.toIntOrNull() ?: 7)) }
                    ChoiceRow(tr("حد سجل التصدير", "Export history limit"), listOf("10" to "10",
                        "25" to "25", "50" to "50", "100" to "100"),
                        settings.exportHistoryLimit.toString()) {
                        update(settings.copy(exportHistoryLimit =
                            it.toIntOrNull() ?: 50)) }
                    HorizontalDivider()
                    Text(tr("الذاكرة المؤقتة: ${formatBytes(cacheBytes)} ", "Cache: ${formatBytes(cacheBytes)} ") +
                        "(نسخ المعرض لا تُمس)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            if (ExportState.running)
                                message = tr("يوجد إنتاج جارٍ الآن؛ ", "A production is running right now; ") +
                                    "نظّف المؤقتة بعد اكتماله"
                            else pendingCacheClear = true
                        }, modifier = Modifier.weight(1f)
                            .heightIn(min = studioTouchDp().dp)) {
                            Icon(Icons.Default.Delete,
                                contentDescription = tr("تنظيف المؤقتة", "Clean the cache"))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("تنظيف المؤقتة", "Clean the cache"))
                        }
                        OutlinedButton(onClick = {
                            ExportHistoryStore(context).clear()
                            historyCount = 0
                            message = tr("مُسح سجل التصدير ", "The export history was cleared ") +
                                "(الملفات نفسها لم تُحذف)"
                        }, enabled = historyCount > 0,
                            modifier = Modifier.weight(1f)
                                .heightIn(min = studioTouchDp().dp)) {
                            Icon(Icons.Default.History,
                                contentDescription = tr("مسح سجل التصدير", "Clear the export history"))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("مسح السجل ($historyCount)", "Clear the history ($historyCount)"))
                        }
                    }
                }

                if (sectionVisible("accessibility")) SettingsSectionCard(
                    "accessibility", Icons.Default.Accessibility,
                    "إمكانية الوصول",
                    isOpen("accessibility"),
                    onToggle = { expanded =
                        if ("accessibility" in expanded)
                            expanded - "accessibility"
                        else expanded + "accessibility" },
                    onReset = { pendingReset = "accessibility" }) {
                    SettingsSwitchRow(tr("الاهتزاز اللمسي", "Haptic feedback"),
                        "اهتزاز خفيف عند الترتيب والحذف والإنجاز",
                        settings.haptics) {
                        update(settings.copy(haptics = it)) }
                    SettingsSwitchRow(tr("أهداف لمس أكبر", "Larger touch targets"),
                        "أزرار وصفوف أطول لراحة الإصبع",
                        settings.largerTouch) {
                        update(settings.copy(largerTouch = it)) }
                    SettingsSwitchRow(tr("تقليل الحركة", "Reduce motion"),
                        "إيقاف حركات الواجهة والانتقالات",
                        settings.reduceMotion) {
                        update(settings.copy(reduceMotion = it)) }
                    Text(tr("حجم الخط في قسم المظهر يكبّر كل نصوص التطبيق.", "The font size in the appearance section scales every text in the app."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (sectionVisible("about")) SettingsSectionCard(
                    "about", Icons.Default.Info,
                    "حول ودليل ونقل الإعدادات",
                    isOpen("about"),
                    onToggle = { expanded = if ("about" in expanded)
                        expanded - "about" else expanded + "about" },
                    onReset = { pendingReset = "all" }) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CloudOff,
                            contentDescription = tr("محلي بالكامل", "Fully local"),
                            tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(tr("استوديو الفيديو العربي $APP_VERSION — محلي ١٠٠٪", "Arabic Video Studio $APP_VERSION - 100% local"),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall)
                            Text(tr("لا إنترنت ولا خوادم ولا حسابات؛ ", "No internet, no servers, no accounts; ") +
                                "إعداداتك ومشاريعك على هاتفك فقط.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                        }
                    }
                    // 5.2 DeepPlus integrity summary (loaded off UI thread).
                    val integrityCtx =
                        androidx.compose.ui.platform.LocalContext.current
                    val integrity by androidx.compose.runtime.produceState(
                        "", integrityCtx) {
                        value = kotlinx.coroutines.withContext(
                            kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                val loaded = ProjectStore(integrityCtx).load()
                                deepPlusIntegritySummary(loaded) + "\n" +
                                    deep3BackupAudit(loaded)
                            }.getOrDefault("") } }
                    if (integrity.isNotBlank()) Text(
                        tr("سلامة البيانات: $integrity", "Data integrity: $integrity"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(runCatching {
                        deep3SettingsAudit(serializeSettings(settings)) +
                            "\n" + deep3ThemeSummary(settings.themeId)
                    }.getOrDefault(""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // 5.6 DeepCore: settings diff preview before apply.
                    pendingImported?.let { imported ->
                        DeepCoreSettingsDiffCard(
                            remember(settings, imported) {
                                runCatching { deepenCoreSettingsPreview(
                                    settings, imported) }
                                    .getOrDefault(emptyList()) })
                        Row(horizontalArrangement =
                            Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                update(imported)
                                pendingImported = null
                                message = tr("طُبّقت الإعدادات المستوردة", "The imported settings were applied")
                            }, modifier = Modifier.weight(1f)
                                .heightIn(min = studioTouchDp().dp)) {
                                Text(tr("اعتماد المستوردة", "Apply the imported ones")) }
                            OutlinedButton(onClick = {
                                pendingImported = null
                                message = tr("أُلغي استيراد الإعدادات", "The settings import was cancelled")
                            }, modifier = Modifier.weight(1f)
                                .heightIn(min = studioTouchDp().dp)) {
                                Text(tr("إلغاء الاستيراد", "Cancel the import")) }
                        }
                    }
                    // 5.6 DeepCore: read-only recovery-chain status
                    // (main -> backup -> prefs mirrors; never writes).
                    val recovery by androidx.compose.runtime.produceState(
                        null as DeepCoreRecoveryPick?, integrityCtx) {
                        value = kotlinx.coroutines.withContext(
                            kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                fun readCapped(name: String): String? {
                                    val f = java.io.File(
                                        integrityCtx.filesDir, name)
                                    return if (f.exists() &&
                                        f.length() in 1..33_554_432L)
                                        f.readText(Charsets.UTF_8)
                                    else null
                                }
                                val prefs = integrityCtx
                                    .getSharedPreferences(
                                        "studio_projects",
                                        android.content.Context.MODE_PRIVATE)
                                deepenCorePickRecovery(listOf(
                                    tr("الملف الرئيسي", "Main file") to
                                        readCapped("projects.json"),
                                    "النسخة الاحتياطية" to
                                        readCapped("projects.json.bak"),
                                    "مرآة التفضيلات" to
                                        prefs.getString("projects", null),
                                    "مرآة احتياطية" to prefs.getString(
                                        "projects_backup", null)))
                            }.getOrNull() } }
                    recovery?.let { DeepCoreRecoveryCard(it) }
                    PerformanceSettingsCard()
                    CrossLinkButton(Icons.Default.Help,
                        "دليل الاستخدام (التعريف من جديد)",
                        onClick = onOpenGuide,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = {
                        onResetHints()
                        message = tr("ستظهر النصائح الإرشادية من جديد", "The guidance tips will show again")
                    }, modifier = Modifier.fillMaxWidth()
                        .heightIn(min = studioTouchDp().dp)) {
                        Icon(Icons.Default.Lightbulb,
                            contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(tr("إعادة إظهار النصائح الإرشادية", "Show the guidance tips again"))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            exportSettingsLauncher.safeLaunch(
                                "arabic-video-studio-settings.json")
                        }, modifier = Modifier.weight(1f)
                            .heightIn(min = studioTouchDp().dp)) {
                            Icon(Icons.Default.FileDownload,
                                contentDescription = tr("تصدير الإعدادات", "Export the settings"))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("تصدير إعداداتي", "Export my settings"))
                        }
                        OutlinedButton(onClick = {
                            importSettingsLauncher.safeLaunch(
                                arrayOf("application/json", "text/*"))
                        }, modifier = Modifier.weight(1f)
                            .heightIn(min = studioTouchDp().dp)) {
                            Icon(Icons.Default.FileUpload,
                                contentDescription = tr("استيراد الإعدادات", "Import the settings"))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("استيراد إعدادات", "Import settings"))
                        }
                    }
                    OutlinedButton(onClick = { pendingReset = "all" },
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = studioTouchDp().dp)) {
                        Icon(Icons.Default.RestartAlt,
                            contentDescription = tr("إعادة ضبط كل الإعدادات", "Reset all the settings"))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("إعادة ضبط كل الإعدادات للافتراضي", "Reset all settings to their defaults"))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (dark) Icons.Default.DarkMode
                            else Icons.Default.LightMode,
                            contentDescription = tr("الوضع الحالي", "Current mode"),
                            tint = MaterialTheme.colorScheme.primary)
                        Text(tr("الوضع الحالي: ", "Current mode: ") +
                            if (dark) tr("داكن", "Dark") else "فاتح",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (settingsSections.none { sectionVisible(it.first) })
                    Text(tr("لا إعدادات تطابق بحثك؛ جرّب كلمة أخرى.", "No setting matches your search; try another word."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { Button(onClick = onDismiss,
            modifier = Modifier.heightIn(min = studioTouchDp().dp)) {
            Text(tr("تم", "Done")) } })

    if (pendingCacheClear) AlertDialog(
        onDismissRequest = { pendingCacheClear = false },
        title = { Text(tr("تنظيف الذاكرة المؤقتة؟", "Clean the cache?")) },
        text = { Text(tr("ستُحذف الملفات المؤقتة فقط. فيديوهاتك ", "Only temporary files are deleted. Your videos ") +
            "المُنتجة ونسخ المعرض ومشاريعك لا تُمس.") },
        confirmButton = {
            Button(onClick = {
                pendingCacheClear = false
                val removed = clearCacheContents(context.cacheDir)
                cacheBytes = directorySizeBytes(context.cacheDir)
                message = tr("نُظّفت الذاكرة المؤقتة ($removed عنصرًا)", "The cache was cleaned ($removed item(s))")
            }, modifier = Modifier.heightIn(
                min = studioTouchDp().dp)) { Text(tr("تنظيف", "Clean")) } },
        dismissButton = {
            TextButton(onClick = { pendingCacheClear = false },
                modifier = Modifier.heightIn(
                    min = studioTouchDp().dp)) { Text(tr("إلغاء", "Cancel")) } })
    val resetId = pendingReset
    if (resetId != null) {
        val label = if (resetId == "all") tr("كل الإعدادات", "All settings")
            else settingsSections.firstOrNull { it.first == resetId }
                ?.second ?: resetId
        AlertDialog(
            onDismissRequest = { pendingReset = null },
            icon = { Icon(Icons.Default.RestartAlt,
                contentDescription = tr("إعادة الضبط", "Reset")) },
            title = { Text(tr("إعادة ضبط $label؟", "Reset $label?")) },
            text = { Text(tr("ستعود قيم هذا القسم إلى الافتراضية فورًا. ", "This section's values return to their defaults immediately. ") +
                "مشاريعك وفيديوهاتك لا تُمس.") },
            confirmButton = {
                Button(onClick = {
                    update(resetSettingsSection(settings, resetId))
                    pendingReset = null
                    message = tr("أُعيد ضبط $label للافتراضي", "$label was reset to its defaults")
                }, modifier = Modifier.heightIn(
                    min = studioTouchDp().dp)) { Text(tr("إعادة الضبط", "Reset")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingReset = null },
                    modifier = Modifier.heightIn(
                        min = studioTouchDp().dp)) { Text(tr("إلغاء", "Cancel")) }
            })
    }
}
