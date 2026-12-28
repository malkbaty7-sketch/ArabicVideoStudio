package com.arabicvideostudio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------
// StudioBentoScreens2 — Batch 2 of the Cosmic Liquid Glass Bento UI:
// Projects Screen, Export & Preview Screen, AI Chat Screen, and Editor Chrome.
// Zero extra Gradle dependencies; 100% compatible with existing models.
// ---------------------------------------------------------------------------

/**
 * 1) Cosmic Bento Projects & Search Screen.
 */
@Composable
fun BentoProjectsScreen(
    projects: List<VideoProject>,
    dark: Boolean = true,
    onOpenProject: (VideoProject) -> Unit,
    onExportProject: (VideoProject) -> Unit,
    onCreateNew: () -> Unit,
    onMenuAction: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }

    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.70f) else Color(0xFF4C456E)
    val cardBg = if (dark) CosmicBentoPalette.GlassSurfaceDark else CosmicBentoPalette.GlassSurfaceLight
    val cardBorder = if (dark) CosmicBentoPalette.GlassBorderDark else CosmicBentoPalette.GlassBorderLight

    val filtered = remember(projects, query, filter) {
        projects.filter { p ->
            val matchesQuery = query.isBlank() ||
                p.title.contains(query, ignoreCase = true) ||
                p.style.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                "taif" -> p.style.contains("طيف") || p.characterName.contains("CHAR-MAIN-BLUE-01")
                "ready" -> p.scenes.isNotEmpty() && p.narration.isNotBlank()
                "draft" -> p.scenes.isEmpty() || p.narration.isBlank()
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 86.dp)
    ) {
        BentoTopBar(
            title = "المشاريع",
            dark = dark,
            onMenuAction = onMenuAction
        )

        // Frosted Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = sub)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("ابحث عن مشروع أو أسلوب...", color = sub, fontSize = 13.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = fg,
                    unfocusedTextColor = fg
                ),
                modifier = Modifier.weight(1f)
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                    Icon(Icons.Default.Close, contentDescription = "مسح", tint = fg)
                }
            }
        }

        // Scrollable Lime-Active Filter Chips
        BentoChipRow(
            chips = listOf(
                "all" to "الكل (${projects.size})",
                "taif" to "طيف 3D",
                "ready" to "جاهز",
                "draft" to "مسودة"
            ),
            selectedId = filter,
            dark = dark,
            onSelect = { filter = it }
        )

        if (filtered.isEmpty()) {
            BentoEmptyState(
                icon = Icons.Default.MovieCreation,
                title = if (query.isBlank()) "لا توجد مشاريع بعد" else "لا توجد نتائج مطابقة",
                subtitle = if (query.isBlank()) "أنشئ أول فيديو لك الآن محليًا وبسرعة." else "جرّب كلمة بحث أو فلترًا آخر.",
                ctaLabel = "مشروع جديد",
                dark = dark,
                onCtaClick = onCreateNew
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { proj ->
                    val isTaif = proj.style.contains("طيف") || proj.characterName.contains("CHAR-MAIN-BLUE-01")
                    val badgeColor = if (isTaif) Color(0xFF00BFA5) else CosmicBentoPalette.TileBlue
                    val totalSec = proj.scenes.sumOf { it.duration.coerceAtLeast(1) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                            .clickable { onOpenProject(proj) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        if (isTaif) listOf(Color(0xFF39678B), Color(0xFF241F2E))
                                        else listOf(Color(0xFF398AF5), Color(0xFF635BFF))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isTaif) Icons.Default.AccountBalance else Icons.Default.Movie,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = proj.title.ifBlank { "مشروع بدون عنوان" },
                                    color = fg,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(badgeColor.copy(alpha = 0.22f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isTaif) "طيف 3D" else "${proj.scenes.size} مشاهد",
                                        color = if (dark) Color.White else badgeColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "${proj.scenes.size} مشاهد • ${totalSec} ثانية • ${proj.fps}fps",
                                color = sub,
                                fontSize = 11.5.sp
                            )
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(CosmicBentoPalette.SkyButton)
                                        .clickable { onOpenProject(proj) }
                                        .padding(horizontal = 14.dp, vertical = 5.dp)
                                ) {
                                    Text("تحرير", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(fg.copy(alpha = 0.12f))
                                        .clickable { onExportProject(proj) }
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text("تصدير", color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 2) Cosmic Bento Fast Export & Preview Screen.
 */
@Composable
fun BentoExportScreen(
    project: VideoProject,
    isRunning: Boolean,
    progress: Int?,
    statusText: String,
    history: List<ExportRecord>,
    dark: Boolean = true,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onShareRecord: (ExportRecord) -> Unit
) {
    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.72f) else Color(0xFF4C456E)
    val cardBg = if (dark) CosmicBentoPalette.GlassSurfaceDark else CosmicBentoPalette.GlassSurfaceLight
    val cardBorder = if (dark) CosmicBentoPalette.GlassBorderDark else CosmicBentoPalette.GlassBorderLight

    val hasAudio = project.narration.isNotBlank() ||
        project.narrationAudioUri.isNotBlank() ||
        project.musicAudioUri.isNotBlank()
    val hasSubs = project.subtitlesSrt.isNotBlank()
    val safeProgress = (progress ?: 0).coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Main Export Glass Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(28.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Preview Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF39678B), Color(0xFF1D1B4B), Color(0xFFB08D64))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("${project.fps}fps • H.264", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Readiness Checklist
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(fg.copy(alpha = 0.06f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExportStatusRow("المشاهد الجاهزة", "${project.scenes.size} مشهد", project.scenes.isNotEmpty(), fg)
                ExportStatusRow("مسار الصوت", if (hasAudio) "جاهز" else "اختياري", hasAudio, fg)
                ExportStatusRow("الترجمة النظيفة (SRT)", if (hasSubs) "جاهزة" else "غير مضافة", hasSubs, fg)
                ExportStatusRow("تسريع التصدير (GOP + 8 أنوية)", "مفعّل ⚡", true, fg)
            }

            // Progress Bar
            if (isRunning || safeProgress > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(statusText.ifBlank { "جارٍ التصدير..." }, color = sub, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$safeProgress%", color = CosmicBentoPalette.ActiveChipLime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { safeProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = CosmicBentoPalette.SwitchTeal,
                        trackColor = fg.copy(alpha = 0.14f)
                    )
                }
            }

            // Action Buttons
            if (isRunning) {
                Button(
                    onClick = onCancelExport,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("إلغاء التصدير", color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onStartExport,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = CosmicBentoPalette.SkyButton)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("تصدير الفيديو السريع الآن", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }

        // Export History
        if (history.isNotEmpty()) {
            Text("سجل التصدير", color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            history.take(6).forEach { rec ->
                val sizeMb = String.format("%.1f", rec.sizeBytes / (1024f * 1024f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.projectTitle, color = fg, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${rec.width}×${rec.height} • ${rec.durationSec}ث • $sizeMb MB", color = sub, fontSize = 11.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CosmicBentoPalette.ActiveChipLime)
                            .clickable { onShareRecord(rec) }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("مشاركة", color = CosmicBentoPalette.ActiveChipText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(92.dp))
    }
}

@Composable
private fun ExportStatusRow(label: String, value: String, ok: Boolean, fg: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = fg.copy(alpha = 0.86f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(
            value,
            color = if (ok) CosmicBentoPalette.SwitchTeal else fg.copy(alpha = 0.6f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * 3) Cosmic Bento AI Assistant Chat Screen.
 */
@Composable
fun BentoChatScreen(
    messages: List<ChatMessage>,
    dark: Boolean = true,
    onSend: (String) -> Unit,
    onChipClick: (String) -> Unit,
    onMenuAction: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.7f) else Color(0xFF4C456E)
    val cardBg = if (dark) CosmicBentoPalette.GlassSurfaceDark else CosmicBentoPalette.GlassSurfaceLight
    val cardBorder = if (dark) CosmicBentoPalette.GlassBorderDark else CosmicBentoPalette.GlassBorderLight

    Column(modifier = Modifier.fillMaxSize()) {
        BentoTopBar(
            title = "المساعد",
            dark = dark,
            onMenuAction = onMenuAction
        )

        if (messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BentoEmptyState(
                    icon = Icons.Default.AutoAwesome,
                    title = "اسأل أو اصنع فيديو",
                    subtitle = "أعطني فكرة الحلقة وسأساعدك ببناء المشاهد والسيناريو محليًا.",
                    ctaLabel = "اقترح فكرة طيف 3D",
                    dark = dark,
                    onCtaClick = { onSend("اقترح لي فكرة حلقة تاريخية قصيرة لراوي طيف") }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val bubbleBg = if (msg.fromUser) CosmicBentoPalette.SkyButton else cardBg
                    val bubbleFg = if (msg.fromUser) Color.White else fg
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.fromUser) Alignment.Start else Alignment.End
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 290.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(bubbleBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(msg.text, color = bubbleFg, fontSize = 13.5.sp, lineHeight = 20.sp)
                        }
                        if (msg.chips.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                msg.chips.forEach { chip ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(CosmicBentoPalette.ActiveChipLime.copy(alpha = 0.9f))
                                            .clickable { onChipClick(chip) }
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(chip, color = CosmicBentoPalette.ActiveChipText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Glass Input Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .shadow(10.dp, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(50))
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("اكتب طلبك هنا...", color = sub, fontSize = 13.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = fg,
                    unfocusedTextColor = fg
                ),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(CosmicBentoPalette.SkyButton)
                    .clickable {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onSend(trimmed)
                            draft = ""
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * 4) Unified Cosmic Bento Editor Header & Floating Bottom Section Nav.
 */
@Composable
fun BentoEditorHeader(
    projectTitle: String,
    sceneCount: Int,
    dark: Boolean = true,
    onBack: () -> Unit,
    onQuickExport: () -> Unit
) {
    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.7f) else Color(0xFF4C456E)
    val cardBg = if (dark) CosmicBentoPalette.GlassSurfaceDark else CosmicBentoPalette.GlassSurfaceLight
    val cardBorder = if (dark) CosmicBentoPalette.GlassBorderDark else CosmicBentoPalette.GlassBorderLight

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = 0.12f))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = fg, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(projectTitle.ifBlank { "مشروع فيديو" }, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$sceneCount مشاهد • حفظ تلقائي", color = sub, fontSize = 10.5.sp)
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(CosmicBentoPalette.ActiveChipLime)
                .clickable { onQuickExport() }
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text("تصدير", color = CosmicBentoPalette.ActiveChipText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun BentoEditorNavBar(
    current: EditorSection,
    dark: Boolean = true,
    onSelect: (EditorSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (dark) Color(0xFF201D52).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.92f)
    val borderCol = if (dark) Color.White.copy(alpha = 0.2f) else Color.White

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .shadow(14.dp, RoundedCornerShape(30.dp))
            .clip(RoundedCornerShape(30.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(30.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorSection.entries.forEach { sec ->
            val selected = sec == current
            val fg = when {
                selected -> CosmicBentoPalette.ActiveChipText
                dark -> Color.White.copy(alpha = 0.82f)
                else -> Color(0xFF3E3866)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (selected) CosmicBentoPalette.ActiveChipLime else Color.Transparent)
                    .clickable { onSelect(sec) }
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(sec.label, color = fg, fontSize = 11.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold)
            }
        }
    }
}