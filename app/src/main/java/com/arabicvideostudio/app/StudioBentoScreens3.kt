package com.arabicvideostudio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

// ---------------------------------------------------------------------------
// StudioBentoScreens3 — Batch 3 of the Cosmic Liquid Glass Bento UI:
// Scenes Cards, Audio/Voiceover Panel, Clean Subtitles Panel, and New Project
// Dialog. Zero extra Gradle dependencies; preserves all app models & services.
// ---------------------------------------------------------------------------

/**
 * 1) Cosmic Bento Scenes List with quick edit/delete and optional Taif slot.
 */
@Composable
fun BentoScenesSection(
    project: VideoProject,
    selectedSceneId: String?,
    dark: Boolean = true,
    onSelectScene: (Scene) -> Unit,
    onAddScene: () -> Unit,
    onDeleteScene: (Scene) -> Unit,
    taifContent: (@Composable () -> Unit)? = null
) {
    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.7f) else Color(0xFF4C456E)
    val cardBg = if (dark) CosmicBentoPalette.GlassSurfaceDark else CosmicBentoPalette.GlassSurfaceLight
    val cardBorder = if (dark) CosmicBentoPalette.GlassBorderDark else CosmicBentoPalette.GlassBorderLight

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "المشاهد (${project.scenes.size})",
                    color = fg,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CosmicBentoPalette.SkyButton)
                        .clickable { onAddScene() }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("+ مشهد جديد", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (taifContent != null) {
            item { taifContent() }
        }

        if (project.scenes.isEmpty()) {
            item {
                BentoEmptyState(
                    icon = Icons.Default.ViewCarousel,
                    title = "لا توجد مشاهد بعد",
                    subtitle = "أضف أول مشهد أو ولّد حلقة كاملة من استوديو طيف 3D.",
                    ctaLabel = "إضافة مشهد",
                    dark = dark,
                    onCtaClick = onAddScene
                )
            }
        } else {
            itemsIndexed(project.scenes, key = { idx, s -> "${idx}_${s.id}" }) { index, scene ->
                val isSelected = scene.id == selectedSceneId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isSelected) Color(0xFF392382).copy(alpha = if (dark) 0.85f else 0.16f) else cardBg)
                        .border(
                            width = if (isSelected) 1.6.dp else 1.dp,
                            color = if (isSelected) CosmicBentoPalette.ActiveChipLime else cardBorder,
                            shape = RoundedCornerShape(22.dp)
                        )
                        .clickable { onSelectScene(scene) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) CosmicBentoPalette.ActiveChipLime
                                else CosmicBentoPalette.TileBlue
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = if (isSelected) CosmicBentoPalette.ActiveChipText else Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = scene.title.ifBlank { "مشهد ${index + 1}" },
                            color = fg,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${scene.duration} ثانية • ${scene.transition.ifBlank { "cut" }}",
                            color = sub,
                            fontSize = 11.sp
                        )
                    }

                    IconButton(onClick = { onDeleteScene(scene) }) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "حذف المشهد",
                            tint = fg.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 2) Cosmic Bento Audio & Voiceover Panel.
 */
@Composable
fun BentoAudioSection(
    project: VideoProject,
    dark: Boolean = true,
    onNarrationChange: (String) -> Unit,
    onGenerateDraft: () -> Unit,
    onPickAudio: () -> Unit
) {
    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.7f) else Color(0xFF4C456E)
    val cardBg = if (dark) CosmicBentoPalette.GlassSurfaceDark else CosmicBentoPalette.GlassSurfaceLight
    val cardBorder = if (dark) CosmicBentoPalette.GlassBorderDark else CosmicBentoPalette.GlassBorderLight

    val words = remember(project.narration) {
        project.narration.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val estSec = remember(words) { (words / 2.2f).toInt().coerceAtLeast(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(28.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("الصوت والتعليق", color = fg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CosmicBentoPalette.ActiveChipLime)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("$words كلمة • ~$estSec ث", color = CosmicBentoPalette.ActiveChipText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedTextField(
                value = project.narration,
                onValueChange = onNarrationChange,
                placeholder = { Text("اكتب أو ألصق نص التعليق الصوتي المشكّل هنا...", color = sub) },
                minLines = 5,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CosmicBentoPalette.SkyButton,
                    unfocusedBorderColor = cardBorder,
                    focusedTextColor = fg,
                    unfocusedTextColor = fg
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onGenerateDraft,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = CosmicBentoPalette.TileTeal)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مسودة محلية", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Button(
                    onClick = onPickAudio,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = CosmicBentoPalette.SkyButton)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("استيراد صوت", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * 3) Cosmic Bento Clean Subtitles (SRT) Panel.
 */
@Composable
fun BentoSubtitlesSection(
    project: VideoProject,
    dark: Boolean = true,
    onSrtChange: (String) -> Unit,
    onBuildCleanSrt: () -> Unit,
    onToggleBurnIn: (Boolean) -> Unit
) {
    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.7f) else Color(0xFF4C456E)
    val cardBg = if (dark) CosmicBentoPalette.GlassSurfaceDark else CosmicBentoPalette.GlassSurfaceLight
    val cardBorder = if (dark) CosmicBentoPalette.GlassBorderDark else CosmicBentoPalette.GlassBorderLight

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(28.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("الترجمة النظيفة (SRT)", color = fg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("حرق الترجمة داخل الفيديو", color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("تُزال الحركات تلقائيًا لمظهر أنيق عند العرض", color = sub, fontSize = 11.sp)
                }
                Switch(
                    checked = project.subtitleBurnIn,
                    onCheckedChange = onToggleBurnIn,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = CosmicBentoPalette.SwitchTeal,
                        checkedThumbColor = Color.White
                    )
                )
            }

            OutlinedTextField(
                value = project.subtitlesSrt,
                onValueChange = onSrtChange,
                placeholder = { Text("1\n00:00:00,000 --> 00:00:04,000\nمرحبا بكم في الحلقة...", color = sub) },
                minLines = 6,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CosmicBentoPalette.SkyButton,
                    unfocusedBorderColor = cardBorder,
                    focusedTextColor = fg,
                    unfocusedTextColor = fg
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onBuildCleanSrt,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = CosmicBentoPalette.ActiveChipLime)
            ) {
                Icon(Icons.Default.Subtitles, contentDescription = null, tint = CosmicBentoPalette.ActiveChipText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "توليد ترجمة نظيفة من التعليق",
                    color = CosmicBentoPalette.ActiveChipText,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

/**
 * 4) Frosted Cosmic Bento New Project Dialog.
 */
@Composable
fun BentoNewProjectDialog(
    dark: Boolean = true,
    onDismiss: () -> Unit,
    onCreate: (title: String, preset: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf("short_9_16") }

    val fg = if (dark) Color.White else Color(0xFF1A1730)
    val sub = if (dark) Color.White.copy(alpha = 0.72f) else Color(0xFF4C456E)
    val bg = if (dark) Color(0xFF1E1A4E) else Color.White

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        if (dark) listOf(Color(0xFF2B2468), bg)
                        else listOf(Color.White, Color(0xFFF1F5FF))
                    )
                )
                .border(1.2.dp, Color.White.copy(alpha = if (dark) 0.22f else 0.95f), RoundedCornerShape(30.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("مشروع فيديو جديد", color = fg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("مثال: أسرار سد مأرب العظيم", color = sub) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CosmicBentoPalette.SkyButton,
                    unfocusedBorderColor = fg.copy(alpha = 0.2f),
                    focusedTextColor = fg,
                    unfocusedTextColor = fg
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Text("اختر القالب", color = sub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "short_9_16" to "شورت 9:16",
                    "taif_3d" to "طيف 3D",
                    "youtube_16_9" to "يوتيوب 16:9"
                ).forEach { (id, lbl) ->
                    val sel = id == preset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (sel) CosmicBentoPalette.ActiveChipLime else fg.copy(alpha = 0.1f))
                            .clickable { preset = id }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            lbl,
                            color = if (sel) CosmicBentoPalette.ActiveChipText else fg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("إلغاء", color = fg)
                }
                Button(
                    onClick = {
                        onCreate(title.trim().ifBlank { "مشروع جديد" }, preset)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = CosmicBentoPalette.SkyButton)
                ) {
                    Text("إنشاء الآن", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}