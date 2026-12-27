package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// Modern Liquid Glass 3D layer (light-first identity pass): frosted
// translucent surfaces over a luminous theme-tinted gradient mesh with
// ambient pastel colour orbs, specular top sheen, dual-layer 3D shadow
// depth, and tactile press-sink interaction.
//
// No real-time backdrop blur is used (it is expensive and API-gated);
// the Liquid Glass look comes from layered translucency + multi-stop
// specular gradient borders + soft ambient orbs + top refraction sheen,
// so even budget devices stay smooth. Colours derive from the live theme
// tokens, so every theme/accent keeps its identity. Fully local, zero deps.
// ---------------------------------------------------------------------------

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// --- Pure Liquid Glass tokens (unit-tested) ---------------------------------

/** Alpha of a primary glass surface over the backdrop. */
fun glassSurfaceAlpha(dark: Boolean, enabled: Boolean): Float =
    if (!enabled) 1f else if (dark) 0.72f else 0.78f

/** Alpha of a secondary (variant) glass surface — deeper translucency. */
fun glassVariantAlpha(dark: Boolean, enabled: Boolean): Float =
    if (!enabled) 1f else if (dark) 0.58f else 0.64f

/** Alpha of the frosted top app bar. */
fun glassTopBarAlpha(enabled: Boolean): Float =
    if (enabled) 0.58f else 1f

/** Straight-alpha blend of [foreground] over [background]. */
fun glassBlendOver(foreground: Color, background: Color, alpha: Float): Color =
    lerp(background, foreground, alpha.coerceIn(0f, 1f))

/**
 * Backdrop gradient stops for the current tokens. When glass is off the
 * backdrop collapses to the plain theme background (previous look).
 * Light mode uses a luminous pearl-lavender → sky-mist → soft-peach mesh.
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
        glassBlendOver(Color(0xFFE0F2FE), tokens.ink, 0.62f),
        glassBlendOver(tokens.accentPale, tokens.ink, 0.52f)
    )
}

/** Ambient colour orbs drawn over the backdrop gradient (pastel light mesh). */
fun glassOrbColors(tokens: StudioTokens): List<Color> = listOf(
    tokens.accentBright.copy(alpha = 0.28f),
    Color(0xFF38BDF8).copy(alpha = 0.24f),
    tokens.gradientEnd.copy(alpha = 0.22f)
)

// --- Backdrop ---------------------------------------------------------------

/**
 * Full-screen Liquid Glass backdrop: luminous vertical theme mesh + soft
 * radial pastel orbs + diagonal specular sheen. Static (no per-frame work),
 * so scrolling 3D lists above it stay at full frame rate.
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
            val topStart = Offset(size.width * 0.12f, size.height * 0.06f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbs[0], Color.Transparent),
                    center = topStart, radius = size.width * 0.85f),
                radius = size.width * 0.85f, center = topStart)
            val midCyan = Offset(size.width * 0.88f, size.height * 0.34f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbs[1], Color.Transparent),
                    center = midCyan, radius = size.width * 0.72f),
                radius = size.width * 0.72f, center = midCyan)
            val bottomEnd = Offset(size.width * 0.85f, size.height * 0.90f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbs[2], Color.Transparent),
                    center = bottomEnd, radius = size.width * 0.82f),
                radius = size.width * 0.82f, center = bottomEnd)
            val lowerLeft = Offset(size.width * 0.10f, size.height * 0.70f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        (if (dark) tokens.accentDeep else Color(0xFFFDE68A))
                            .copy(alpha = if (dark) 0.18f else 0.22f),
                        Color.Transparent),
                    center = lowerLeft, radius = size.width * 0.65f),
                radius = size.width * 0.65f, center = lowerLeft)
            // Soft diagonal specular sheen mimicking light passing through glass.
            drawRect(brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (dark) 0.07f else 0.38f),
                    Color.Transparent,
                    Color.White.copy(alpha = if (dark) 0.03f else 0.16f)),
                start = Offset.Zero,
                end = Offset(size.width, size.height * 0.55f)))
        }
    }
}

// --- 3D Liquid Glass modifiers & components ---------------------------------

/**
 * 3D Liquid Glass panel: layered soft shadow, translucent frosted fill with
 * inner light sheen, and a specular gradient bevel border (bright white rim
 * fading into a subtle accent reflection). Falls back to flat opaque fills
 * when the user turns the glass effect off in settings.
 */
@Composable
fun Modifier.glassPanel(
    shape: Shape = RoundedCornerShape(24.dp),
    highlighted: Boolean = false
): Modifier {
    val tokens = StudioPalette.tokens
    val enabled = StudioPalette.glassEnabled
    val scheme = MaterialTheme.colorScheme
    val elevation = if (highlighted) 18.dp else 12.dp
    val shadowTint = if (enabled)
        tokens.accentDeep.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.18f)
    val fill = if (enabled) {
        Brush.verticalGradient(listOf(
            glassBlendOver(Color.White, scheme.surface.copy(alpha = 1f), 0.28f)
                .copy(alpha = (scheme.surface.alpha + 0.08f).coerceIn(0f, 1f)),
            glassBlendOver(
                tokens.accent,
                scheme.surface.copy(alpha = 1f),
                0.08f)
                .copy(alpha = scheme.surface.alpha)))
    } else {
        Brush.verticalGradient(listOf(scheme.surface, scheme.surface))
    }
    val borderBrush = if (enabled) Brush.linearGradient(listOf(
        Color.White.copy(alpha = if (highlighted) 0.88f else 0.72f),
        tokens.accent.copy(alpha = if (highlighted) 0.65f else 0.38f),
        Color.White.copy(alpha = 0.32f)))
        else {
            val solid = tokens.accent.copy(alpha = if (highlighted) 0.70f else 0.35f)
            Brush.linearGradient(listOf(solid, solid))
        }
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = shadowTint,
            spotColor = shadowTint)
        .clip(shape)
        .background(fill)
        .border(if (highlighted) 1.5.dp else 1.2.dp, borderBrush, shape)
}

/**
 * Shared 3D Liquid Glass card: translucent frosted surface, specular bevel
 * border, layered 3D shadow, and tactile press sink when clickable.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = StudioPalette.tokens
    val borderColor = tokens.accent.copy(
        alpha = ((if (StudioPalette.glassEnabled) 0.45f else 0.35f) *
            if (highlighted) 1.3f else 1f).coerceIn(0f, 1f))
    val border = BorderStroke(if (highlighted) 1.5.dp else 1.2.dp, borderColor)
    if (onClick != null) {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            modifier = modifier.graphicsLayer {
                translationY = if (pressed) 4f else 0f
                scaleX = if (pressed) 0.985f else 1f
                scaleY = if (pressed) 0.985f else 1f
            },
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
            border = border,
            shadowElevation = if (pressed) 4.dp else if (highlighted) 18.dp else 12.dp) {
            Column { content() }
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
            border = border,
            shadowElevation = if (highlighted) 18.dp else 12.dp) {
            Column { content() }
        }
    }
}

/**
 * Tactile 3D Liquid Glass icon button: turns any icon into a prominent,
 * press-sinking 3D frosted button with specular rim and accessibility label.
 */
@Composable
fun GlassIconButton3D(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val tokens = StudioPalette.tokens
    val shadowTint = tokens.accentDeep.copy(alpha = 0.25f)
    val shape = CircleShape
    Box(
        modifier
            .size(size)
            .shadow(
                elevation = if (pressed) 2.dp else 10.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowTint,
                spotColor = shadowTint)
            .graphicsLayer {
                translationY = if (pressed) 3f else 0f
                scaleX = if (pressed) 0.93f else 1f
                scaleY = if (pressed) 0.93f else 1f
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(
                Color.White.copy(alpha = if (StudioPalette.glassEnabled) 0.85f else 0.95f),
                MaterialTheme.colorScheme.surfaceVariant.copy(
                    alpha = if (StudioPalette.glassEnabled) 0.78f else 1f))))
            .border(
                1.2.dp,
                Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = 0.92f),
                    tokens.accent.copy(alpha = 0.42f))),
                shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.50f))
    }
}
