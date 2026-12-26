package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// Modern glassmorphism layer (5.0 UI pass): frosted translucent surfaces
// over a soft theme-tinted gradient backdrop with ambient colour orbs.
//
// No real-time backdrop blur is used (it is expensive and API-gated);
// the frosted look comes from layered translucency + gradient borders +
// a top sheen over the animated-free gradient backdrop, so weak devices
// stay smooth. Colours always derive from the live theme tokens, so
// every theme/accent keeps its identity. Fully local, no dependencies.
// ---------------------------------------------------------------------------

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

// --- Pure glass tokens (unit-tested) ----------------------------------------

/** Alpha of a primary glass surface over the backdrop. */
fun glassSurfaceAlpha(dark: Boolean, enabled: Boolean): Float =
    if (!enabled) 1f else if (dark) 0.72f else 0.80f

/** Alpha of a secondary (variant) glass surface — deeper translucency. */
fun glassVariantAlpha(dark: Boolean, enabled: Boolean): Float =
    if (!enabled) 1f else if (dark) 0.58f else 0.66f

/** Alpha of the frosted top app bar. */
fun glassTopBarAlpha(enabled: Boolean): Float =
    if (enabled) 0.55f else 1f

/** Straight-alpha blend of [foreground] over [background]. */
fun glassBlendOver(foreground: Color, background: Color, alpha: Float): Color =
    lerp(background, foreground, alpha.coerceIn(0f, 1f))

/**
 * Backdrop gradient stops for the current tokens. When glass is off the
 * backdrop collapses to the plain theme background (previous look).
 */
fun glassBackdropColors(
    tokens: StudioTokens, dark: Boolean, enabled: Boolean
): List<Color> {
    if (!enabled) return listOf(tokens.ink, tokens.ink)
    return if (dark) listOf(
        tokens.ink,
        glassBlendOver(tokens.accentDeep, tokens.ink, 0.45f),
        glassBlendOver(tokens.charcoal, tokens.ink, 0.65f)
    ) else listOf(
        tokens.ink,
        glassBlendOver(tokens.accentPale, tokens.ink, 0.55f),
        glassBlendOver(tokens.accentBright, tokens.ink, 0.16f)
    )
}

/** Ambient colour orbs drawn over the backdrop gradient. */
fun glassOrbColors(tokens: StudioTokens): List<Color> = listOf(
    tokens.accentBright.copy(alpha = 0.30f),
    tokens.gradientEnd.copy(alpha = 0.24f),
    tokens.accentDeep.copy(alpha = 0.20f)
)

// --- Backdrop ---------------------------------------------------------------

/**
 * Full-screen modern backdrop: vertical theme gradient + three soft
 * radial colour orbs + a faint top sheen. Static (no per-frame work),
 * so scrolling lists above it stay at full speed.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, dark: Boolean) {
    val tokens = StudioPalette.tokens
    val enabled = StudioPalette.glassEnabled
    Canvas(modifier.fillMaxSize()) {
        drawRect(brush = Brush.verticalGradient(
            glassBackdropColors(tokens, dark, enabled)))
        if (enabled) {
            val orbs = glassOrbColors(tokens)
            val topStart = Offset(size.width * 0.10f, size.height * 0.04f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbs[0], Color.Transparent),
                    center = topStart, radius = size.width * 0.80f),
                radius = size.width * 0.80f, center = topStart)
            val bottomEnd = Offset(size.width * 0.95f, size.height * 0.96f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbs[1], Color.Transparent),
                    center = bottomEnd, radius = size.width * 0.85f),
                radius = size.width * 0.85f, center = bottomEnd)
            val midSide = Offset(size.width * 0.88f, size.height * 0.38f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbs[2], Color.Transparent),
                    center = midSide, radius = size.width * 0.55f),
                radius = size.width * 0.55f, center = midSide)
            // Top sheen: the light-catching edge of frosted glass.
            drawRect(brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.07f), Color.Transparent),
                endY = size.height * 0.35f))
        }
    }
}

// --- Glass panel modifier + card ---------------------------------------------

/**
 * Frosted panel background: soft shadow, translucent theme-tinted
 * gradient fill, and a gradient hairline border (bright top edge to
 * accent-tinted sides). Falls back to flat opaque surfaces when the
 * user turns the glass effect off in settings.
 */
@Composable
fun Modifier.glassPanel(
    shape: Shape = RoundedCornerShape(22.dp),
    highlighted: Boolean = false
): Modifier {
    val tokens = StudioPalette.tokens
    val enabled = StudioPalette.glassEnabled
    val scheme = MaterialTheme.colorScheme
    val fill = Brush.linearGradient(listOf(
        scheme.surface,
        glassBlendOver(
            tokens.accent,
            scheme.surface.copy(alpha = 1f),
            if (enabled) 0.14f else 0f)
            .copy(alpha = scheme.surface.alpha)))
    val borderBrush = if (enabled) Brush.linearGradient(listOf(
        Color.White.copy(alpha = if (highlighted) 0.50f else 0.32f),
        tokens.accent.copy(alpha = if (highlighted) 0.75f else 0.45f),
        Color.White.copy(alpha = 0.10f)))
        else Brush.linearGradient(listOf(
            tokens.accent.copy(alpha = if (highlighted) 0.70f else 0.35f)))
    return this
        .shadow(if (highlighted) 14.dp else 8.dp, shape)
        .clip(shape)
        .background(fill)
        .border(1.dp, borderBrush, shape)
}

/**
 * Shared glass card: translucent surface (from the colour scheme's
 * glass alphas), gradient-feel accent border, soft shadow. Content
 * owns its own padding, matching existing card call sites.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = StudioPalette.tokens
    val borderColor = tokens.accent.copy(
        alpha = (if (StudioPalette.glassEnabled) 0.55f else 0.35f) *
            if (highlighted) 1.3f else 1f)
    val border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, borderColor)
    val shadow = if (highlighted) 14.dp else 8.dp
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape,
            color = MaterialTheme.colorScheme.surface, border = border,
            shadowElevation = shadow) {
            Column { content() }
        }
    } else {
        Surface(modifier = modifier, shape = shape,
            color = MaterialTheme.colorScheme.surface, border = border,
            shadowElevation = shadow) {
            Column { content() }
        }
    }
}

/** Clickable frosted chip row surface used by quick-action bars. */
@Composable
fun Modifier.glassClickablePanel(
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: () -> Unit
): Modifier = this.glassPanel(shape).clickable { onClick() }

@Composable
fun GlassPaddedCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(modifier = modifier, highlighted = highlighted, onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}
