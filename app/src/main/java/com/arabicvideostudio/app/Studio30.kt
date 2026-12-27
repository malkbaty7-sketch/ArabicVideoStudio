package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// 3.0 — "Yemeni cinematic luxury studio" design system.
//
// Deep charcoal ink, antique gold, sand/ivory text. Yemeni-inspired
// geometric lattice (mashrabiya diamonds), Sanaa tower-house skyline with
// arched windows, film-strip sprockets and a cinema arch frame — all drawn
// with Compose Canvas, so the app stays fully local with zero bitmap
// assets and zero new dependencies. Pure layout math below is unit-tested;
// the composables are presentation only and never own state or actions.
// ---------------------------------------------------------------------------

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

// --- 3.0 design tokens -----------------------------------------------------
// 3.1: live tokens over StudioPalette (theme/accent chosen by the user).
val StudioInk: Color get() = StudioPalette.tokens.ink
val StudioIvory: Color get() = StudioPalette.tokens.ivory
val StudioSand: Color get() = StudioPalette.tokens.sand
val StudioGoldPale: Color get() = StudioPalette.tokens.accentPale
val StudioBronze: Color get() = StudioPalette.tokens.bronze

/** Arch shape echoing Sanaa tower-house windows: fully rounded top. */
val StudioArchShape = RoundedCornerShape(
    topStart = CornerSize(percent = 50), topEnd = CornerSize(percent = 50),
    bottomStart = CornerSize(18.dp), bottomEnd = CornerSize(18.dp))

/** Floating navigation pill corner (pure token, unit-tested). */
fun navPillCornerDp(): Int = 32

/** Lattice cell size shrinks on narrow screens so the motif stays fine. */
fun latticeCellDp(widthDp: Int): Int = when {
    widthDp < 360 -> 18
    widthDp > 840 -> 30
    else -> 24
}

/** Sprocket holes that fit a film strip of the given width. */
fun sprocketCountForWidth(widthDp: Int): Int =
    max(4, min(40, widthDp / 22))

/** Radiant premiere gradient: pale gold heart to antique bronze edge. */
fun premiereBrush(): Brush = if (StudioPalette.tokens.isBrand)
    Brush.linearGradient(listOf(StudioGradientStart, StudioGradientEnd))
    else Brush.linearGradient(
        listOf(StudioGoldPale, StudioGoldBright, StudioGold, StudioGoldDeep))

/** Cinematic backdrop gradient for hero / cinema surfaces. */
fun cinemaBrush(): Brush = Brush.verticalGradient(
    // Hero/cinema surfaces stay deep in both modes (ivory text on them),
    // tinted by the chosen theme's bronze/accent family.
    if (StudioPalette.tokens.isBrand)
        listOf(StudioGradientStart.copy(alpha = 0.55f), StudioCharcoal,
            StudioCharcoal)
    else listOf(StudioBronze.copy(alpha = 0.75f), StudioCharcoal,
        StudioCharcoal))

// --- Yemeni lattice (mashrabiya diamonds) ----------------------------------

/**
 * Diamond lattice drawn with Canvas: diagonal threads crossing into
 * diamonds with a gold dot at every crossing — the geometric rhythm of
 * Yemeni mashrabiya screens, kept subtle behind content.
 */
@Composable
fun YemeniLattice(modifier: Modifier = Modifier,
                  color: Color = StudioGold, alpha: Float = 0.16f,
                  cellDp: Int = 24) {
    Canvas(modifier) {
        val cell = cellDp.dp.toPx()
        if (cell <= 0f) return@Canvas
        val thread = color.copy(alpha = alpha)
        val dot = color.copy(alpha = min(1f, alpha * 2.2f))
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(thread, Offset(x, 0f),
                Offset(x + size.height, size.height), strokeWidth = 1.2f)
            drawLine(thread, Offset(x + size.height, 0f),
                Offset(x, size.height), strokeWidth = 1.2f)
            x += cell
        }
        var row = 0
        var cy = cell / 2f
        while (cy < size.height) {
            var cx = if (row % 2 == 0) cell / 2f else cell
            while (cx < size.width) {
                drawCircle(dot, radius = 2.2f, center = Offset(cx, cy))
                cx += cell
            }
            cy += cell / 2f
            row++
        }
    }
}

/** Slim lattice divider strip used under app bars and section headers. */
@Composable
fun LatticeStrip(modifier: Modifier = Modifier, heightDp: Int = 14) {
    Box(modifier.fillMaxWidth().height(heightDp.dp)) {
        YemeniLattice(Modifier.fillMaxSize(), alpha = 0.28f, cellDp = 18)
        Box(Modifier.fillMaxWidth().height(1.dp)
            .background(StudioGold.copy(alpha = 0.45f))
            .align(Alignment.BottomCenter))
    }
}

// --- Sanaa skyline ----------------------------------------------------------

/**
 * Tower-house skyline silhouette with arched golden windows and a crescent
 * of light — drawn, not loaded, so home/onboarding art is fully local.
 */
@Composable
fun SanaaSkyline(modifier: Modifier = Modifier,
                 silhouette: Color = StudioBronze.copy(alpha = 0.72f),
                 window: Color = StudioGoldBright) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        // Moon disc behind the towers.
        drawCircle(StudioGoldPale.copy(alpha = 0.85f),
            radius = h * 0.16f, center = Offset(w * 0.82f, h * 0.24f))
        drawCircle(silhouette.copy(alpha = 0.55f),
            radius = h * 0.145f, center = Offset(w * 0.845f, h * 0.21f))
        // Towers: (xFraction, widthFraction, heightFraction).
        val towers = listOf(
            Triple(0.00f, 0.13f, 0.58f), Triple(0.11f, 0.11f, 0.82f),
            Triple(0.20f, 0.14f, 0.66f), Triple(0.32f, 0.10f, 0.94f),
            Triple(0.40f, 0.15f, 0.72f), Triple(0.53f, 0.11f, 0.88f),
            Triple(0.62f, 0.14f, 0.62f), Triple(0.74f, 0.10f, 0.78f),
            Triple(0.82f, 0.13f, 0.68f), Triple(0.93f, 0.10f, 0.52f))
        towers.forEachIndexed { index, (xf, wf, hf) ->
            val left = w * xf
            val tw = w * wf
            val top = h * (1f - hf)
            drawRect(silhouette, Offset(left, top), Size(tw, h - top))
            // Decorative white-gold band near the crown of each tower.
            drawRect(window.copy(alpha = 0.75f),
                Offset(left, top + h * 0.045f), Size(tw, h * 0.022f))
            // Arched windows in staggered columns.
            val safeH = max(1f, h)
            val cols = max(1, (tw / (safeH * 0.16f)).toInt())
            val rows = max(1, ((safeH - top) / (safeH * 0.20f)).toInt())
            for (c in 0 until cols) for (r in 0 until rows) {
                if ((c + r + index) % 3 == 2) continue // some windows dark
                val wx = left + tw * (c + 0.5f) / cols
                val wy = top + (h - top) * (r + 0.62f) / (rows + 0.4f)
                val ww = min(tw / cols * 0.42f, h * 0.055f)
                val wh = ww * 1.9f
                val path = Path().apply {
                    moveTo(wx - ww / 2f, wy + wh / 2f)
                    lineTo(wx - ww / 2f, wy - wh / 4f)
                    quadraticBezierTo(wx, wy - wh * 0.85f,
                        wx + ww / 2f, wy - wh / 4f)
                    lineTo(wx + ww / 2f, wy + wh / 2f)
                    close()
                }
                drawPath(path, window.copy(alpha = 0.92f))
            }
        }
        // Ground line of light.
        drawLine(StudioGold.copy(alpha = 0.8f), Offset(0f, h - 1f),
            Offset(w, h - 1f), strokeWidth = 2f, cap = StrokeCap.Round)
    }
}

// --- Gold medallion ---------------------------------------------------------

/** Icon in a radiant gold medallion with a fine bronze ring. */
@Composable
fun GoldMedallion(icon: ImageVector, contentDescription: String,
                  size: Dp = 46.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(percent = 34))
        .background(premiereBrush())
        .border(1.dp, StudioBronze.copy(alpha = 0.65f),
            RoundedCornerShape(percent = 34)),
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = contentDescription,
            tint = StudioCharcoal, modifier = Modifier.size(size * 0.54f))
    }
}

// --- Film strip -------------------------------------------------------------

/** One row of film sprocket holes. */
@Composable
fun SprocketRow(modifier: Modifier = Modifier,
                holeColor: Color = Color(0xFFF7EEDC).copy(alpha = 0.75f)) {
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val count = sprocketCountForWidth((size.width / density).toInt())
        val step = size.width / count
        val holeW = step * 0.42f
        val holeH = size.height * 0.62f
        for (i in 0 until count) {
            drawRoundRect(holeColor,
                topLeft = Offset(step * i + (step - holeW) / 2f,
                    (size.height - holeH) / 2f),
                size = Size(holeW, holeH),
                cornerRadius = CornerRadius(holeH * 0.35f))
        }
    }
}

/**
 * Film-strip frame: ink band, sprocket holes top and bottom, gold hairline.
 * Wraps the timeline ruler + scene blocks so editing feels like handling
 * real film. Content keeps its own scrolling and gestures.
 */
@Composable
fun FilmStripFrame(modifier: Modifier = Modifier,
                   content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(cinemaBrush())
        .border(1.dp, StudioGold.copy(alpha = 0.45f),
            RoundedCornerShape(18.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SprocketRow()
        content()
        SprocketRow()
    }
}

// --- Cinema arch frame ------------------------------------------------------

/**
 * Cinema screen inside a Sanaa arch: arched top, fine gold border, side
 * curtains and a lattice valance. Used for preview and subtitle style
 * preview; the player/content inside is untouched.
 */
@Composable
fun CinemaArchFrame(modifier: Modifier = Modifier,
                    content: @Composable BoxScope.() -> Unit) {
    Box(modifier.clip(StudioArchShape)
        .background(Color.Black)
        .border(1.5.dp, StudioGold.copy(alpha = 0.75f), StudioArchShape)) {
        content()
        // Curtains: deep bronze-gold gradients at both edges.
        Box(Modifier.align(Alignment.CenterStart).fillMaxHeight()
            .width(14.dp).background(Brush.horizontalGradient(
                listOf(StudioBronze.copy(alpha = 0.9f),
                    Color.Transparent))))
        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight()
            .width(14.dp).background(Brush.horizontalGradient(
                listOf(Color.Transparent,
                    StudioBronze.copy(alpha = 0.9f)))))
        // Lattice valance across the arch crown.
        YemeniLattice(Modifier.align(Alignment.TopCenter)
            .fillMaxWidth().height(34.dp), alpha = 0.30f, cellDp = 16)
    }
}

// --- Premiere button --------------------------------------------------------

/**
 * The radiant export button: gold gradient, press-scale micro-interaction,
 * spinner while rendering. Same click contract as the old Button.
 */
@Composable
fun PremiereButton(label: String, icon: ImageVector, enabled: Boolean,
                   busy: Boolean, onClick: () -> Unit,
                   modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled && StudioPalette.animationsEnabled)
            0.97f else 1f,
        animationSpec = tween(
            if (StudioPalette.animationsEnabled) 120 else 0),
        label = "premierePress")
    val shape = RoundedCornerShape(20.dp)
    Box(modifier.fillMaxWidth().heightIn(min = if (StudioPalette.largerTouch) 70.dp else 62.dp)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .background(if (enabled) premiereBrush()
            else Brush.linearGradient(listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surfaceVariant)))
        .border(1.dp, if (enabled) StudioBronze.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), shape)
        .clickable(interactionSource = interaction, indication = null,
            enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }
        .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (busy) CircularProgressIndicator(
                Modifier.size(20.dp), strokeWidth = 2.5.dp,
                color = StudioOnGradient)
            else Icon(icon, contentDescription = null,
                tint = if (enabled) StudioOnGradient
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp))
            Text(label, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) StudioOnGradient
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// --- Floating pill navigation ----------------------------------------------

/**
 * Floating pill bottom navigation: glassy ink bar, animated gold selection
 * pill, icon + label, 56dp targets, tab semantics for accessibility.
 * Replaces the stock NavigationBar; routing callbacks are identical.
 */
@Composable
fun FloatingSectionNav(section: EditorSection,
                       onNavigate: (EditorSection) -> Unit) {
    Box(Modifier.fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp)) {
        Box(Modifier.fillMaxWidth()
            .glassPanel(shape = RoundedCornerShape(navPillCornerDp().dp),
                highlighted = true)) {
            Row(Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                editorSections.forEach { item ->
                    val isSelected = section == item
                    val tokens = StudioPalette.tokens
                    val activePill = if (tokens.isBrand) tokens.accentDeep
                        else StudioGoldBright
                    val activeFg = if (tokens.isBrand) Color.White
                        else StudioCharcoal
                    val pillColor by animateColorAsState(
                        if (isSelected) activePill
                        else Color.Transparent,
                        animationSpec = tween(if (StudioPalette.animationsEnabled) 220 else 0), label = "navPill")
                    val contentColor by animateColorAsState(
                        if (isSelected) activeFg
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(if (StudioPalette.animationsEnabled) 220 else 0), label = "navContent")
                    Column(Modifier.weight(1f).heightIn(min = if (StudioPalette.largerTouch) 64.dp else 56.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillColor)
                        .clickable(role = Role.Tab) { onNavigate(item) }
                        .semantics {
                            selected = isSelected
                            role = Role.Tab
                            contentDescription = sectionLabel41(item)
                        }
                        .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Icon(sectionIcon(item),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(23.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(sectionLabel41(item),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold
                                else FontWeight.Normal,
                            color = contentColor, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// --- Onboarding art ---------------------------------------------------------

/** Artistic onboarding illustration per slide, drawn with Canvas. */
@Composable
fun OnboardingArt(kind: String, modifier: Modifier = Modifier) {
    Box(modifier.clip(StudioArchShape).background(cinemaBrush())
        .border(1.5.dp, StudioGold.copy(alpha = 0.7f), StudioArchShape)) {
        YemeniLattice(Modifier.fillMaxSize(), alpha = 0.14f, cellDp = 20)
        when (kind) {
            "scenes" -> Column(Modifier.fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.Center) {
                SprocketRow()
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { i ->
                        Box(Modifier.weight(1f).height(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (i == 1) premiereBrush()
                                else Brush.linearGradient(listOf(
                                    StudioGradientStart.copy(alpha = 0.45f),
                                    StudioCharcoal)))
                            .border(1.dp,
                                StudioGold.copy(alpha = 0.55f),
                                RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center) {
                            Text("${i + 1}", fontWeight = FontWeight.Bold,
                                color = if (i == 1) StudioOnGradient
                                    else StudioGoldBright)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SprocketRow()
            }
            "export" -> Box(Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(110.dp)) {
                    // Radiant premiere sun behind a play triangle.
                    drawCircle(StudioGold.copy(alpha = 0.22f),
                        radius = size.minDimension * 0.48f)
                    drawCircle(StudioGold.copy(alpha = 0.30f),
                        radius = size.minDimension * 0.36f)
                    drawCircle(StudioGoldBright,
                        radius = size.minDimension * 0.26f)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension * 0.13f
                    val path = Path().apply {
                        moveTo(cx - r * 0.7f, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx - r * 0.7f, cy + r)
                        close()
                    }
                    drawPath(path, StudioCharcoal)
                }
            }
            else -> SanaaSkyline(Modifier.fillMaxSize()
                .padding(top = 26.dp))
        }
        Box(Modifier.align(Alignment.Center)
            .padding(bottom = 6.dp)) {
            if (kind != "export") GoldMedallion(Icons.Default.Movie,
                contentDescription = "استوديو الفيديو العربي",
                size = 44.dp)
        }
    }
}

// --- Golden waveform accent -------------------------------------------------

/** Decorative golden bars (duration accent) with a centre thread. */
@Composable
fun GoldenBars(heights: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (heights.isEmpty()) return@Canvas
        val step = size.width / heights.size
        val barW = max(2f, step * 0.55f)
        drawLine(StudioGold.copy(alpha = 0.35f),
            Offset(0f, size.height / 2f),
            Offset(size.width, size.height / 2f), strokeWidth = 1.5f)
        heights.forEachIndexed { index, fraction ->
            val h = size.height * fraction.coerceIn(0.06f, 1f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(StudioGoldPale, StudioGold, StudioGoldDeep)),
                topLeft = Offset(step * index + (step - barW) / 2f,
                    (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f))
        }
    }
}

/** Deterministic decorative bar heights for a duration (pure, tested). */
fun goldenBarHeights(durationSec: Int, bars: Int = 28): List<Float> {
    if (durationSec <= 0 || bars <= 0) return emptyList()
    return (0 until bars).map { i ->
        val wave = ((i * 37 + durationSec * 11) % 17) / 17f
        0.22f + wave * 0.72f
    }
}
