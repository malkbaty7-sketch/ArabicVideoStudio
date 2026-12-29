package com.arabicvideostudio.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------
// StudioBentoUI — Cosmic Liquid Glass Bento Design System
// Preserves 100% of ArabicVideoStudio identity, Taif 3D, local-only services
// and zero extra Gradle dependencies.
// ---------------------------------------------------------------------------

object CosmicBentoPalette {
    val DeepNavy = Color(0xFF0E1B3A)
    val DeepIndigo = Color(0xFF1D1B4B)
    val RoyalViolet = Color(0xFF3E1D6D)
    val CosmicBlue = Color(0xFF1D3F8F)

    val LightTop = Color(0xFFF3F6FF)
    val LightMid = Color(0xFFE6EEFF)
    val LightBottom = Color(0xFFEDE9FE)

    val GlassSurfaceDark = Color(0xFF282666).copy(alpha = 0.62f)
    val GlassBorderDark = Color.White.copy(alpha = 0.16f)
    val GlassSurfaceLight = Color.White.copy(alpha = 0.78f)
    val GlassBorderLight = Color.White.copy(alpha = 0.95f)

    // Signature Bento Tile Colors (matching attached reference screens)
    val ActiveChipLime = Color(0xFFF1F58F)
    val ActiveChipText = Color(0xFF1A1730)
    val TileBlue = Color(0xFF2C7BE5)
    val TileTeal = Color(0xFF137A6C)
    val TileViolet = Color(0xFF635BFF)
    val TileGold = Color(0xFF9F7E24)
    val SkyButton = Color(0xFF2196F3)
    val SwitchTeal = Color(0xFF00BFA5)
}

/**
 * Full-screen Cosmic Liquid Glass backdrop (supports dark, light, and auto).
 */
@Composable
fun CosmicBentoBackdrop(
    dark: Boolean = true,
    reducedTransparency: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = if (dark) {
        listOf(
            CosmicBentoPalette.DeepNavy,
            CosmicBentoPalette.DeepIndigo,
            CosmicBentoPalette.RoyalViolet,
            CosmicBentoPalette.CosmicBlue
        )
    } else {
        listOf(
            CosmicBentoPalette.LightTop,
            CosmicBentoPalette.LightMid,
            CosmicBentoPalette.LightBottom
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.linearGradient(colors))
    ) {
        if (!reducedTransparency) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            (if (dark) Color(0xFF7C3AED) else Color(0xFF818CF8))
                                .copy(alpha = if (dark) 0.28f else 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.12f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.85f, size.height * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            (if (dark) Color(0xFF2563EB) else Color(0xFF38BDF8))
                                .copy(alpha = if (dark) 0.26f else 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.78f),
                        radius = size.width * 0.78f
                    ),
                    radius = size.width * 0.78f,
                    center = Offset(size.width * 0.12f, size.height * 0.78f)
                )
            }
        }
    }
}

/**
 * Top bar with circular frosted menu button + clean Arabic brand title
 * + translucent dropdown menu sheet.
 */
@Composable
fun BentoTopBar(
    title: String,
    dark: Boolean = true,
    onMenuAction: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val textColor = if (dark) Color.White else Color(0xFF1A1730)
    val circleBg = if (dark) Color(0xFF2A235A).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.88f)
    val borderCol = if (dark) Color.White.copy(alpha = 0.18f) else Color.White

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "استوديو الفيديو العربي",
                    color = textColor.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = title,
                    color = textColor,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(circleBg)
                    .border(1.dp, borderCol, CircleShape)
                    .clickable { menuExpanded = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = "القائمة",
                    tint = textColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            modifier = Modifier
                .width(220.dp)
                .background(
                    if (dark) Color(0xFF1F164D).copy(alpha = 0.94f)
                    else Color.White.copy(alpha = 0.96f),
                    RoundedCornerShape(22.dp)
                )
        ) {
            val items = listOf(
                Triple("home", "الرئيسية", Icons.Default.WbSunny),
                Triple("idea", "فكرة اليوم", Icons.Default.AutoAwesome),
                Triple("projects", "المشاريع", Icons.Default.Folder),
                Triple("taif", "استوديو طيف 3D", Icons.Default.AccountBalance),
                Triple("audio", "استيراد صوت", Icons.Default.Mic),
                Triple("settings", "الإعدادات", Icons.Default.Settings)
            )
            items.forEach { (id, label, icon) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            label,
                            color = textColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(icon, contentDescription = null, tint = textColor.copy(alpha = 0.9f))
                    },
                    onClick = {
                        menuExpanded = false
                        onMenuAction(id)
                    }
                )
            }
        }
    }
}

/**
 * Scrollable pill filter chips with signature lime-yellow active pill.
 */
@Composable
fun BentoChipRow(
    chips: List<Pair<String, String>>,
    selectedId: String,
    dark: Boolean = true,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        chips.forEach { (id, label) ->
            val selected = id == selectedId
            val bg = when {
                selected -> CosmicBentoPalette.ActiveChipLime
                dark -> Color(0xFF392382).copy(alpha = 0.68f)
                else -> Color.White.copy(alpha = 0.82f)
            }
            val fg = when {
                selected -> CosmicBentoPalette.ActiveChipText
                dark -> Color.White.copy(alpha = 0.92f)
                else -> Color(0xFF282058)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(
                        width = 1.dp,
                        color = if (selected) Color.White.copy(alpha = 0.6f)
                        else Color.White.copy(alpha = if (dark) 0.14f else 0.9f),
                        shape = RoundedCornerShape(50)
                    )
                    .clickable { onSelect(id) }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * 2-column Bento Dashboard Grid keeping all ArabicVideoStudio features alive.
 */
@Composable
fun BentoHomeGrid(
    projects: List<VideoProject>,
    onOpenLatest: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenTaif: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExport: () -> Unit
) {
    val latest = projects.firstOrNull()
    val count = projects.size
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Row 1: Blue Recent Tile + Teal Quick-Start Checklist Tile
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Recent Projects Tile (Blue)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(235.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF398AF5), Color(0xFF1F5EC4))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(28.dp))
                    .clickable { onOpenLatest() }
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "الأخيرة",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = latest?.title ?: "لا مشاريع بعد",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Stacked tilted mini preview cards
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 76.dp, height = 84.dp)
                            .rotate(-10f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFAF7EC))
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 76.dp, height = 84.dp)
                            .rotate(6f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Movie,
                            contentDescription = null,
                            tint = Color(0xFF2C7BE5),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniBadgePill("MP4", Color(0xFF1557B0))
                    MiniBadgePill("${count.coerceAtLeast(1)}+", Color(0xFF1E4FA8))
                }
            }

            // Quick-Start Checklist Tile (Teal)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(235.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF219684), Color(0xFF0E685C))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(28.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "البدء",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TealActionPill("اختر سمة", onClick = onOpenSettings)
                    TealActionPill("استوديو طيف", onClick = onOpenTaif)
                    TealActionPill("تصدير سريع", onClick = onOpenExport)
                }
            }
        }

        // Row 2: Violet Idea Tile + Gold Projects Tile
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Taif / Idea of the Day Tile (Violet)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(190.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF756CF7), Color(0xFF4F46E5))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(28.dp))
                    .clickable { onOpenTaif() }
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "طيف 3D",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "فكرة اليوم",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1D1B4B).copy(alpha = 0.55f))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "حلقة 6 مشاهد مقفلة الهوية بلهجة عربية",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 10.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Projects / Files Tile (Gold)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(190.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFB4922B), Color(0xFF8C6E19))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(28.dp))
                    .clickable { onOpenProjects() }
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.FolderCopy,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = "المشاريع",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "$count محفوظة محليًا",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@Composable
private fun MiniBadgePill(text: String, bg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TealActionPill(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF0A5F53).copy(alpha = 0.65f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .size(18.dp)
                .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
        )
    }
}

/**
 * Signature floating glass pill: Mic button + White "+" FAB that expands into
 * a vertical stack of colorful frosted action pills.
 */
@Composable
fun BentoFloatingActionPill(
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onVoiceClick: () -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = listOf(
        Triple("new_project", "مشروع فيديو جديد", Pair(Icons.Default.VideoCall, Color(0xFF2196F3))),
        Triple("taif_episode", "حلقة طيف 3D", Pair(Icons.Default.AccountBalance, Color(0xFF00BFA5))),
        Triple("voiceover", "تعليق صوتي محلي", Pair(Icons.Default.Mic, Color(0xFF7C4DFF))),
        Triple("import_media", "استيراد صور / فيديو", Pair(Icons.Default.PhotoLibrary, Color(0xFF4CAF50))),
        Triple("subtitles", "ترجمة SRT نظيفة", Pair(Icons.Default.Subtitles, Color(0xFFFF9800))),
        Triple("fast_export", "تصدير سريع MP4", Pair(Icons.Default.FileUpload, Color(0xFFFF5252))),
        Triple("health", "فحص استقرار التطبيق", Pair(Icons.Default.Shield, Color(0xFFE91E63)))
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                actions.forEach { (id, label, iconAndColor) ->
                    val (icon, badgeColor) = iconAndColor
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF2A266A).copy(alpha = 0.88f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                            .clickable {
                                onToggleExpand()
                                onAction(id)
                            }
                            .padding(start = 18.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(badgeColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Main capsule pill (Mic + White '+'/'X')
        Row(
            modifier = Modifier
                .shadow(16.dp, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF25245F).copy(alpha = 0.78f))
                .border(1.2.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4C4AD6).copy(alpha = 0.88f))
                    .clickable { onVoiceClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "صوت ومساعد",
                    tint = Color(0xFF0E1330),
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { onToggleExpand() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Default.Close else Icons.Default.Add,
                    contentDescription = if (expanded) "إغلاق" else "إضافة",
                    tint = Color(0xFF1A1730),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

/**
 * Full Cosmic Glass Settings Screen matching the attached reference layout:
 * 3 visual theme miniature cards + Liquid Glass radio + colored squircle rows.
 */
@Composable
fun BentoSettingsScreen(
    themeMode: String,
    glassEnabled: Boolean,
    reducedTransparency: Boolean,
    onThemeModeChange: (String) -> Unit,
    onGlassEnabledChange: (Boolean) -> Unit,
    onReducedTransparencyChange: (Boolean) -> Unit,
    onStabilityMessage: (String) -> Unit
) {
    val isDark = themeMode != "light"
    val fg = if (isDark) Color.White else Color(0xFF1A1730)
    val sub = if (isDark) Color.White.copy(alpha = 0.7f) else Color(0xFF4C456E)
    val cardBg = if (isDark) CosmicBentoPalette.GlassSurfaceDark else CosmicBentoPalette.GlassSurfaceLight
    val cardBorder = if (isDark) CosmicBentoPalette.GlassBorderDark else CosmicBentoPalette.GlassBorderLight

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "الإعدادات",
            color = fg,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(30.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("المظهر والإحساس", color = sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

            // 3 Miniature Phone Theme Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ThemePreviewCard(
                    label = "تلقائي",
                    mode = "system",
                    selected = themeMode == "system",
                    textColor = fg,
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeModeChange("system") }
                )
                ThemePreviewCard(
                    label = "فاتح",
                    mode = "light",
                    selected = themeMode == "light",
                    textColor = fg,
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeModeChange("light") }
                )
                ThemePreviewCard(
                    label = "داكن",
                    mode = "dark",
                    selected = themeMode == "dark",
                    textColor = fg,
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeModeChange("dark") }
                )
            }

            Text("مظهر التطبيق", color = sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

            // Radio Options: Liquid Glass vs Simple
            SettingsRadioRow(
                title = "الزجاج السائل",
                subtitle = "الافتراضي • أسطح شبه شفافة",
                selected = glassEnabled,
                fg = fg,
                sub = sub,
                onClick = { onGlassEnabledChange(true) }
            )
            SettingsRadioRow(
                title = "بسيط",
                subtitle = "أسطح معتمة وأداء أسرع",
                selected = !glassEnabled,
                fg = fg,
                sub = sub,
                onClick = { onGlassEnabledChange(false) }
            )

            HorizontalDivider(color = fg.copy(alpha = 0.1f))

            // Colored squircle settings rows
            SettingsSwitchRow(
                title = "تقليل الشفافية",
                subtitle = "يصبح الزجاج والأشرطة العائمة معتمة لثبات أعلى",
                icon = Icons.Default.Contrast,
                iconBg = Color(0xFF2196F3),
                checked = reducedTransparency,
                fg = fg,
                sub = sub,
                onCheckedChange = onReducedTransparencyChange
            )

            // Embedded Resilience & Update Shield Card
            StudioHealthCard(onMessage = onStabilityMessage)
        }
        Spacer(modifier = Modifier.height(90.dp))
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    mode: String,
    selected: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) Color(0xFF2196F3) else Color.White.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (mode) {
                    "light" -> drawRect(Color(0xFFEDE9FE))
                    "dark" -> drawRect(Color(0xFF14122B))
                    else -> {
                        drawRect(Color(0xFFEDE9FE))
                        val path = Path().apply {
                            moveTo(size.width, 0f)
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(path, Color(0xFF14122B))
                    }
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2196F3)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        Text(label, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    fg: Color,
    sub: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = sub, fontSize = 12.sp)
        }
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = Color(0xFF2196F3),
                unselectedColor = sub
            )
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    checked: Boolean,
    fg: Color,
    sub: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = sub, fontSize = 11.5.sp, maxLines = 2)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = CosmicBentoPalette.SwitchTeal,
                checkedThumbColor = Color.White
            )
        )
    }
}

/**
 * Clean centered Empty State matching the attached reference screens.
 */
@Composable
fun BentoEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ctaLabel: String,
    dark: Boolean = true,
    onCtaClick: () -> Unit
) {
    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.72f) else Color(0xFF4C456E)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF93C5FD).copy(alpha = 0.9f), Color(0xFFA78BFA).copy(alpha = 0.9f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFF1E1B4B), modifier = Modifier.size(44.dp))
        }
        Text(title, color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = sub, fontSize = 13.5.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = onCtaClick,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = CosmicBentoPalette.SkyButton),
            contentPadding = PaddingValues(horizontal = 26.dp, vertical = 12.dp)
        ) {
            Text(ctaLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}