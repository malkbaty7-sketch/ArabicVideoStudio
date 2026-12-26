package com.arabicvideostudio.app

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioGlassTest {

    @Test
    fun glassAlphas_disabledAreFullyOpaque() {
        assertEquals(1f, glassSurfaceAlpha(dark = true, enabled = false), 0f)
        assertEquals(1f, glassSurfaceAlpha(dark = false, enabled = false), 0f)
        assertEquals(1f, glassVariantAlpha(dark = true, enabled = false), 0f)
        assertEquals(1f, glassVariantAlpha(dark = false, enabled = false), 0f)
        assertEquals(1f, glassTopBarAlpha(enabled = false), 0f)
    }

    @Test
    fun glassAlphas_enabledAreTranslucentAndOrdered() {
        val darkSurface = glassSurfaceAlpha(dark = true, enabled = true)
        val lightSurface = glassSurfaceAlpha(dark = false, enabled = true)
        val darkVariant = glassVariantAlpha(dark = true, enabled = true)
        assertTrue(darkSurface in 0.60f..0.85f)
        assertTrue(lightSurface in 0.70f..0.90f)
        assertTrue(darkVariant < darkSurface)
        assertTrue(glassTopBarAlpha(enabled = true) < 1f)
    }

    @Test
    fun backdropColors_disabledPlainEnabledGradient() {
        val theme = themeById(BRAND_THEME_ID)
        val darkTokens = tokensFor(theme, dark = true, accentHue = -1f)
        val plain = glassBackdropColors(darkTokens, dark = true, enabled = false)
        assertTrue(plain.all { it == darkTokens.ink })

        val gradient = glassBackdropColors(darkTokens, dark = true, enabled = true)
        assertEquals(3, gradient.size)
        assertEquals(darkTokens.ink, gradient.first())

        val lightTokens = tokensFor(theme, dark = false, accentHue = -1f)
        val light = glassBackdropColors(lightTokens, dark = false, enabled = true)
        assertEquals(3, light.size)
        assertEquals(lightTokens.ink, light.first())

        assertEquals(3, glassOrbColors(darkTokens).size)
    }

    @Test
    fun blendOver_endpointsMatchInputs() {
        val atZero = glassBlendOver(Color.Red, Color.Blue, 0f)
        assertEquals(Color.Blue.red, atZero.red, 0.001f)
        assertEquals(Color.Blue.blue, atZero.blue, 0.001f)
        val atOne = glassBlendOver(Color.Red, Color.Blue, 1f)
        assertEquals(Color.Red.red, atOne.red, 0.001f)
        assertEquals(Color.Red.green, atOne.green, 0.001f)
        // Out-of-range alpha is clamped, never extrapolated.
        val clamped = glassBlendOver(Color.Red, Color.Blue, 5f)
        assertEquals(Color.Red.red, clamped.red, 0.001f)
    }

    @Test
    fun glassSurfaceContrast_brandReadableInBothModes() {
        val theme = themeById(BRAND_THEME_ID)
        val darkTokens = tokensFor(theme, dark = true, accentHue = -1f)
        val darkGlass = glassBlendOver(
            theme.surfaceDark, darkTokens.ink,
            glassSurfaceAlpha(dark = true, enabled = true))
        assertTrue(contrastRatio42(darkTokens.ivory, darkGlass) >= 4.5)

        val lightTokens = tokensFor(theme, dark = false, accentHue = -1f)
        val lightGlass = glassBlendOver(
            theme.lightSurface, lightTokens.ink,
            glassSurfaceAlpha(dark = false, enabled = true))
        assertTrue(contrastRatio42(lightTokens.ivory, lightGlass) >= 4.5)
    }

    @Test
    fun colorScheme_glassAlphasAppliedOnlyWhenEnabled() {
        val enabled = studioColorScheme(
            AppSettings(glassEffect = true), dark = true)
        assertTrue(enabled.surface.alpha < 1f)
        assertTrue(enabled.surfaceVariant.alpha < enabled.surface.alpha)
        assertTrue(enabled.surfaceContainerHigh.alpha < 1f)

        val disabled = studioColorScheme(
            AppSettings(glassEffect = false), dark = true)
        assertEquals(1f, disabled.surface.alpha, 0f)
        assertEquals(1f, disabled.surfaceVariant.alpha, 0f)
        assertEquals(1f, disabled.surfaceContainerHigh.alpha, 0f)

        val lightEnabled = studioColorScheme(
            AppSettings(glassEffect = true), dark = false)
        assertTrue(lightEnabled.surface.alpha < 1f)
        assertTrue(lightEnabled.surface.alpha > 0.7f)
    }

    @Test
    fun settings_glassEffectRoundTripsAndDefaultsOn() {
        val off = parseSettings(
            serializeSettings(AppSettings(glassEffect = false)))!!
        assertEquals(false, off.glassEffect)
        val on = parseSettings(
            serializeSettings(AppSettings(glassEffect = true)))!!
        assertEquals(true, on.glassEffect)
        // Settings saved before the glass pass default to glass on.
        val legacy = parseSettings(
            "{\"version\":43,\"themeId\":\"night_blue\"}")!!
        assertEquals(true, legacy.glassEffect)
        assertEquals("night_blue", legacy.themeId)
    }

    @Test
    fun settings_resetAppearanceRestoresGlass() {
        val reset = resetSettingsSection(
            AppSettings(
                glassEffect = false, themeId = "night_blue",
                animations = false),
            "appearance")
        assertEquals(true, reset.glassEffect)
        assertEquals(BRAND_THEME_ID, reset.themeId)
        assertEquals(true, reset.animations)
    }
}
