package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// 5.1 — Reference home (محمد's screenshots), bottom taskbar, very prominent
// 3D buttons/tiles, reduced manual fields, and SPEED first.
//
// Layout follows محمد's reference: greeting + «يلا نعمل فيديو يبهر», a big
// «مونتاج بنفسك» card with a huge raised start button, a «مونتاج كامل
// بالكلام» card with chat input + quick chips, feature cards, an «أدوات
// سريعة» grid of raised 3D tiles, and a bottom taskbar (الرئيسية | مشاريعي
// | big circular AI | المحادثات | حسابي). Branding is OURS (Arabic Video
// Studio): no foreign brand name, no credits, nothing paid. Every tile/chip maps
// to a REAL existing feature/section — no dead tiles, no chroma tile
// (the app has no chroma removal; replaced by real tools).
//
// Speed (محمد: «اهم بسرعة تنفيذ التطبيق للمشروع وسرعة للتصدير»): fast
// render preset is the new default (720p/24fps/4Mbps, hardware H.264
// preferred and shown), neutral effects are skipped in the export chain,
// media caches warm in parallel when the editor opens and before export,
// unchanged inputs reuse the render cache automatically in the export
// service (no re-encode), and progress ETA is smoothed from real elapsed
// time. Home/editor lists stay lazy and inputs stay isolated (5.0).
// ---------------------------------------------------------------------------

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// --- Pure navigation/tool logic (unit-tested) --------------------------------

enum class HomeTab51 { HOME, PROJECTS, CHAT, SETTINGS }

/** A quick tool: always a real feature. [section] null = assistant chat. */
data class QuickTool51(
    val id: String, val labelAr: String, val labelEn: String,
    val section: EditorSection?
)

val quickChips51: List<QuickTool51> = listOf(
    QuickTool51("cut", "قص", "Cut", EditorSection.SCENES),
    QuickTool51("caption", "كابشن", "Caption", EditorSection.SUBTITLES),
    QuickTool51("motion", "موشن", "Motion", EditorSection.SCENES),
    QuickTool51("zoom", "زوم", "Zoom", EditorSection.SCENES),
    QuickTool51("voice", "صوت", "Voice", EditorSection.AUDIO),
    QuickTool51("colors", "ألوان", "Colors", EditorSection.SCENES))

val featureCards51: List<QuickTool51> = listOf(
    QuickTool51("silence", "قص السكتات", "Trim silences",
        EditorSection.AUDIO),
    QuickTool51("flash", "فلاش وتأثيرات", "Flash & effects",
        EditorSection.SCENES),
    QuickTool51("caption", "كابشن تلقائي", "Auto captions",
        EditorSection.SUBTITLES),
    QuickTool51("voiceover", "فويس أوفر", "Voice over",
        EditorSection.AUDIO))

/** «أدوات سريعة» — real features only (no chroma: app has none). */
val quickTools51: List<QuickTool51> = listOf(
    QuickTool51("auto", "مونتاج تلقائي", "Auto edit", null),
    QuickTool51("caption", "تعديل الكابشن", "Edit captions",
        EditorSection.SUBTITLES),
    QuickTool51("split", "تقسيم الشاشة", "Split scene",
        EditorSection.SCENES),
    QuickTool51("motion3d", "مشاهد 3D", "3D motion",
        EditorSection.SCENES),
    QuickTool51("flash", "فلاش", "Flash", EditorSection.SCENES),
    QuickTool51("wave", "موجة الصوت", "Waveform", EditorSection.AUDIO),
    QuickTool51("looks", "لوكات سينمائية", "Cinematic looks",
        EditorSection.SCENES),
    QuickTool51("logo", "نص ولوجو", "Text & logo", EditorSection.AUDIO),
    QuickTool51("voiceover", "فويس أوفر", "Voice over",
        EditorSection.AUDIO),
    QuickTool51("music", "أضف صوت", "Add audio", EditorSection.AUDIO),
    QuickTool51("import", "استيراد مقاطع", "Import clips",
        EditorSection.SCENES),
    QuickTool51("export", "تصدير سريع", "Fast export",
        EditorSection.EXPORT))

fun quickTool51(id: String): QuickTool51? =
    (quickChips51 + featureCards51 + quickTools51)
        .firstOrNull { it.id == id }

/** Fast-export defaults (5.1): speed first, quality one tap away. */
fun fastExportProject51(project: VideoProject): VideoProject =
    applyRenderMode(project, "fast")

// --- Very prominent 3D primitives ---------------------------------------------

/** Huge raised 3D button: deep shadow, bevel highlight, light shading,
 *  press sink. محمد asked: بارزة جدا جدا جدا مع تظليل خفيف. */
@Composable
fun Deep3DButton51(label: String, icon: ImageVector,
                   modifier: Modifier = Modifier,
                   gradient: List<Color>? = null,
                   onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(22.dp)
    val tokens = StudioPalette.tokens
    val face = Brush.verticalGradient(gradient ?: if (tokens.isBrand)
        listOf(tokens.gradientStart, tokens.accent, tokens.gradientEnd)
        else listOf(StudioGoldBright, StudioGold, StudioGoldDeep))
    val fg = if (gradient != null) Color.White else tokens.onGradient
    val shadowTint = tokens.accentDeep.copy(alpha = 0.30f)
    Box(modifier
        .shadow(if (pressed) 4.dp else 18.dp, shape, clip = false,
            ambientColor = shadowTint, spotColor = shadowTint)
        .graphicsLayer {
            translationY = if (pressed) 5f else 0f
            scaleX = if (pressed) 0.98f else 1f
            scaleY = if (pressed) 0.98f else 1f }
        .clip(shape).background(face)
        .border(1.5.dp, Brush.verticalGradient(listOf(
            Color.White.copy(alpha = 0.80f),
            Color.Black.copy(alpha = 0.14f))), shape)
        .clickable(interactionSource = interaction, indication = null,
            onClick = onClick)
        .heightIn(min = 62.dp)
        .padding(horizontal = 22.dp, vertical = 14.dp)
        .semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        // Light top specular sheen for the 3D Liquid Glass bevel.
        Box(Modifier.fillMaxWidth().height(28.dp)
            .align(Alignment.TopCenter)
            .background(Brush.verticalGradient(listOf(
                Color.White.copy(alpha = 0.42f), Color.Transparent))))
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = fg,
                modifier = Modifier.size(27.dp))
            Spacer(Modifier.width(9.dp))
            Text(label, color = fg,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val tileGradients51 = listOf(
    listOf(Color(0xFF7C3AED), Color(0xFFEC4899)),
    listOf(Color(0xFF0EA5E9), Color(0xFF22D3EE)),
    listOf(Color(0xFFF59E0B), Color(0xFFEF4444)),
    listOf(Color(0xFF10B981), Color(0xFF84CC16)),
    listOf(Color(0xFFEC4899), Color(0xFFF97316)),
    listOf(Color(0xFF6366F1), Color(0xFF06B6D4)))

fun toolIcon51(id: String): ImageVector = when (id) {
    "cut", "silence" -> Icons.Default.ContentCut
    "caption" -> Icons.Default.Subtitles
    "motion", "motion3d" -> Icons.Default.Animation
    "zoom" -> Icons.Default.ZoomIn
    "voice", "voiceover" -> Icons.Default.RecordVoiceOver
    "colors", "looks" -> Icons.Default.ColorLens
    "flash" -> Icons.Default.FlashOn
    "wave" -> Icons.Default.GraphicEq
    "split" -> Icons.Default.CallSplit
    "logo" -> Icons.Default.BrandingWatermark
    "music" -> Icons.Default.MusicNote
    "import" -> Icons.Default.FileUpload
    "export" -> Icons.Default.Speed
    "auto" -> Icons.Default.AutoAwesome
    else -> Icons.Default.Movie
}

/** Raised 3D icon tile (أدوات سريعة / editor tool bar). */
@Composable
fun ToolTile51(tool: QuickTool51, index: Int,
               modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(24.dp)
    val colors = tileGradients51[index % tileGradients51.size]
    Column(modifier
            .clickable(interactionSource = interaction, indication = null,
                onClick = onClick)
            .semantics {
                contentDescription = tr(tool.labelAr, tool.labelEn) },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp)
            .shadow(if (pressed) 4.dp else 16.dp, shape, clip = false,
                ambientColor = colors[0].copy(alpha = 0.28f),
                spotColor = colors[0].copy(alpha = 0.30f))
            .graphicsLayer {
                translationY = if (pressed) 4f else 0f
                scaleX = if (pressed) 0.95f else 1f
                scaleY = if (pressed) 0.95f else 1f }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(
                Color.White.copy(alpha = 0.85f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))))
            .border(1.5.dp, Brush.verticalGradient(listOf(
                Color.White.copy(alpha = 0.90f),
                colors[0].copy(alpha = 0.65f),
                colors[1].copy(alpha = 0.40f))), shape),
            contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(32.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.Transparent))))
            Icon(toolIcon51(tool.id), contentDescription = null,
                tint = colors[0], modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(7.dp))
        Text(tr(tool.labelAr, tool.labelEn),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Chip51(tool: QuickTool51, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(Modifier
        .shadow(if (pressed) 3.dp else 12.dp, shape, clip = false,
            ambientColor = StudioPalette.tokens.accentDeep.copy(alpha = 0.22f),
            spotColor = StudioPalette.tokens.accentDeep.copy(alpha = 0.22f))
        .graphicsLayer {
            translationY = if (pressed) 3f else 0f
            scaleX = if (pressed) 0.96f else 1f
            scaleY = if (pressed) 0.96f else 1f }
        .clip(shape)
        .background(Brush.verticalGradient(listOf(
            Color.White.copy(alpha = 0.82f),
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.70f))))
        .border(1.2.dp, Brush.verticalGradient(listOf(
            Color.White.copy(alpha = 0.90f),
            StudioGold.copy(alpha = 0.60f))), shape)
        .clickable(interactionSource = interaction, indication = null,
            onClick = onClick)
        .heightIn(min = 52.dp)
        .padding(horizontal = 18.dp, vertical = 11.dp)
        .semantics { contentDescription = tr(tool.labelAr, tool.labelEn) },
        contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(toolIcon51(tool.id), contentDescription = null,
                tint = StudioGoldBright, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(7.dp))
            Text(tr(tool.labelAr, tool.labelEn),
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** Isolated chat input (typing never recomposes the home list). */
@Composable
private fun HomeChatInput51(onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    fun send() {
        val value = text.trim()
        if (value.isNotEmpty()) { text = ""; onSend(value) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text(tr("قولّي عايز تعمل إيه...",
                "Tell me what to make...")) },
            leadingIcon = { Icon(Icons.Default.AutoAwesome,
                contentDescription = null, tint = StudioGoldBright) },
            shape = RoundedCornerShape(24.dp), maxLines = 2,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }))
        Spacer(Modifier.width(10.dp))
        val shape = RoundedCornerShape(20.dp)
        Box(Modifier.size(60.dp).shadow(16.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(
                Color(0xFF22D3EE), Color(0xFFEC4899))))
            .border(1.5.dp, Color.White.copy(alpha = 0.5f), shape)
            .clickable { send() }
            .semantics { contentDescription = tr("إرسال", "Send") },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayArrow, contentDescription = null,
                tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}

// --- Reference home -------------------------------------------------------------

@Composable
fun ReferenceHome51(
    projects: List<VideoProject>,
    padding: PaddingValues,
    onManualStart: () -> Unit,
    onAssistantText: (String) -> Unit,
    onTool: (QuickTool51) -> Unit,
    onOpenProject: (String) -> Unit
) {
    LazyColumn(Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(key = "greeting") {
            Column {
                Text(tr("مساء الفل 👋", "Hello 👋"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("يلا نعمل فيديو يبهر", "Let's make a stunning video"),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold)
                Text(tr("استوديو الفيديو العربي — محلي وسريع، بلا أرصدة",
                        "Arabic Video Studio — local & fast, no credits"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "manual") {
            RaisedCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        GlassIconButton3D(
                            icon = Icons.Default.ContentCut,
                            contentDescription = tr("مونتاج بنفسك", "Edit it yourself"),
                            size = 68.dp,
                            tint = StudioPalette.tokens.accentDeep,
                            onClick = onManualStart)
                        Box(Modifier
                            .shadow(6.dp, RoundedCornerShape(50), clip = false)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFDCFCE7).copy(alpha = 0.90f))
                            .border(1.dp, Color(0xFF86EFAC), RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 7.dp)) {
                            Text(tr("مجاني 100%", "100% Free"), color = Color(0xFF166534),
                                fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Text(tr("مونتاج بنفسك", "Edit it yourself"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold)
                    Text(tr("كل أدوات المونتاج في إيدك — مشاهد وصوت " +
                            "وكابشن وتصدير سريع",
                            "Every editing tool in your hands"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Deep3DButton51(tr("ابدأ", "Start"),
                        Icons.Default.PlayArrow, Modifier.fillMaxWidth(),
                        onClick = onManualStart)
                }
            }
        }
        item(key = "talk") {
            RaisedCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFEC4899),
                            modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("مونتاج كامل بالكلام", "Full edit by talking"),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold)
                    }
                    HomeChatInput51(onAssistantText)
                    LazyRow(horizontalArrangement =
                        Arrangement.spacedBy(9.dp)) {
                        items(quickChips51, key = { it.id }) { chip ->
                            Chip51(chip) { onTool(chip) }
                        }
                    }
                }
            }
        }
        item(key = "features-title") {
            Column {
                Text(tr("مميزات ببلاش في التطبيق", "Free features"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold)
                Text(tr("دوس على أي ميزة لفتحها على مشروعك",
                        "Tap a feature to open it on your project"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "features") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(featureCards51, key = { it.id }) { feature ->
                    val shape = RoundedCornerShape(26.dp)
                    val cardInteraction = remember { MutableInteractionSource() }
                    val cardPressed by cardInteraction.collectIsPressedAsState()
                    Box(Modifier.width(210.dp).height(190.dp)
                        .graphicsLayer {
                            translationY = if (cardPressed) 4f else 0f
                            scaleX = if (cardPressed) 0.97f else 1f
                            scaleY = if (cardPressed) 0.97f else 1f }
                        .glassPanel(shape = shape, highlighted = true)
                        .clickable(interactionSource = cardInteraction,
                            indication = null) { onTool(feature) }
                        .padding(16.dp)
                        .semantics { contentDescription =
                            tr(feature.labelAr, feature.labelEn) }) {
                        Column(Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween) {
                            Icon(toolIcon51(feature.id),
                                contentDescription = null,
                                tint = StudioGoldBright,
                                modifier = Modifier.size(54.dp))
                            Column {
                                Text(tr(feature.labelAr, feature.labelEn),
                                    style = MaterialTheme.typography
                                        .titleLarge,
                                    fontWeight = FontWeight.ExtraBold)
                                Text(tr("افتح الآن", "Open now"),
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        if (projects.isNotEmpty()) {
            item(key = "recent-title") {
                Text(tr("أحدث مشاريعك", "Your latest projects"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold)
            }
            item(key = "recent") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(projects.take(8), key = { it.id }) { p ->
                        RaisedCard(Modifier.width(200.dp)
                            .clickable { onOpenProject(p.id) }) {
                            Column {
                                Text(p.title, fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text("${p.scenes.size} " +
                                    tr("مشهد", "scenes") + " • " +
                                    formatDuration(p.scenes.sumOf {
                                        it.duration }),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                                Spacer(Modifier.height(9.dp))
                                Deep3DButton51(tr("فتح", "Open"),
                                    Icons.Default.PlayArrow,
                                    Modifier.fillMaxWidth()) {
                                    onOpenProject(p.id) }
                            }
                        }
                    }
                }
            }
        }
        item(key = "tools-title") {
            Text(tr("أدوات سريعة", "Quick tools"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold)
        }
        // 4-column raised-tile grid, chunked inside the lazy list.
        items(quickTools51.chunked(4),
            key = { row -> row.joinToString("-") { it.id } }) { row ->
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { tool ->
                    ToolTile51(tool, quickTools51.indexOf(tool),
                        Modifier.width(82.dp)) { onTool(tool) }
                }
                repeat(4 - row.size) { Spacer(Modifier.width(82.dp)) }
            }
        }
        item(key = "speed-note") {
            val exportTool = quickTool51("export")
                ?: QuickTool51("export", "تصدير سريع", "Fast export", EditorSection.EXPORT)
            RaisedCard(Modifier.fillMaxWidth()
                .clickable { onTool(exportTool) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton3D(
                        icon = Icons.Default.Speed,
                        contentDescription = tr("فتح التصدير السريع", "Open fast export"),
                        size = 48.dp,
                        onClick = { onTool(exportTool) })
                    Spacer(Modifier.width(12.dp))
                    Text(tr("سرعة أولًا: تصدير سريع 720p بمرمّز عتادي، " +
                            "وإعادة إنتاج بلا ترميز إن لم يتغير شيء",
                            "Speed first: fast 720p hardware export"),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- Bottom taskbar --------------------------------------------------------------

@Composable
private fun TaskbarItem51(label: String, icon: ImageVector,
                          selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(68.dp).heightIn(min = 56.dp)
        .clickable(onClick = onClick)
        .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = null,
            tint = if (selected) StudioGoldBright
                else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(27.dp))
        Text(label, style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.ExtraBold
                else FontWeight.Normal,
            color = if (selected) StudioGoldBright
                else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1)
        if (selected) Box(Modifier.width(30.dp).height(4.dp)
            .clip(RoundedCornerShape(50)).background(StudioGoldBright))
    }
}

@Composable
fun Taskbar51(tab: HomeTab51, onSelect: (HomeTab51) -> Unit) {
    Box(Modifier.fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .glassPanel(shape = RoundedCornerShape(30.dp), highlighted = true)
        .padding(horizontal = 10.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            TaskbarItem51(tr("الرئيسية", "Home"), Icons.Default.Home,
                tab == HomeTab51.HOME) { onSelect(HomeTab51.HOME) }
            TaskbarItem51(tr("مشاريعي", "Projects"),
                Icons.Default.FolderOpen, tab == HomeTab51.PROJECTS) {
                onSelect(HomeTab51.PROJECTS) }
            // Big circular raised AI button, centre (reference layout).
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val shape = CircleShape
                Box(Modifier.size(72.dp).offset(y = (-16).dp)
                    .shadow(20.dp, shape, clip = false).clip(shape)
                    .background(Brush.verticalGradient(listOf(
                        Color(0xFF22D3EE), Color(0xFF7C3AED),
                        Color(0xFFEC4899))))
                    .border(2.5.dp, Color.White.copy(alpha = 0.55f), shape)
                    .clickable { onSelect(HomeTab51.CHAT) }
                    .semantics { contentDescription =
                        tr("مساعد الذكاء", "AI assistant") },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.AutoAwesome,
                        contentDescription = null, tint = Color.White,
                        modifier = Modifier.size(36.dp))
                }
                Text(tr("مساعد AI", "AI Assistant"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFEC4899),
                    modifier = Modifier.offset(y = (-12).dp))
            }
            TaskbarItem51(tr("المحادثات", "Chats"),
                Icons.Default.ChatBubble, tab == HomeTab51.CHAT) {
                onSelect(HomeTab51.CHAT) }
            TaskbarItem51(tr("حسابي", "Account"), Icons.Default.Person,
                tab == HomeTab51.SETTINGS) { onSelect(HomeTab51.SETTINGS) }
        }
    }
}

// --- Editor reference header + tool bar -------------------------------------------

val editorTools51: List<QuickTool51> = listOf(
    QuickTool51("auto", "مساعد AI", "AI assistant", null),
    QuickTool51("music", "أضف صوت", "Add audio", EditorSection.AUDIO),
    QuickTool51("voiceover", "فويس أوفر", "Voice over",
        EditorSection.AUDIO),
    QuickTool51("caption", "كابشن", "Caption", EditorSection.SUBTITLES),
    QuickTool51("motion", "موشن", "Motion", EditorSection.SCENES),
    QuickTool51("flash", "تأثيرات", "Effects", EditorSection.SCENES),
    QuickTool51("preview", "معاينة", "Preview", EditorSection.PREVIEW))

/** Preview strip + timeline thumbnails + audio bar + tool tiles.
 *  Play opens the real preview section; export is prominent on top. */
@Composable
fun EditorHeader51(
    project: VideoProject,
    onNavigate: (EditorSection) -> Unit,
    onAssistant: () -> Unit,
    onSceneTap: (Int) -> Unit
) {
    val totalSec = project.scenes.sumOf { it.duration }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(project.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text("${formatDuration(totalSec)} • ${project.platform} • " +
                    renderModeLabel(project.renderMode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Deep3DButton51(tr("تصدير", "Export"), Icons.Default.FileUpload) {
                onNavigate(EditorSection.EXPORT) }
        }
        // Preview frame with huge raised play button.
        val frameShape = RoundedCornerShape(28.dp)
        Box(Modifier.fillMaxWidth().height(220.dp)
            .shadow(18.dp, frameShape, clip = false).clip(frameShape)
            .background(Brush.verticalGradient(listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surface)))
            .border(1.5.dp, StudioGold.copy(alpha = 0.55f), frameShape)
            .clickable { onNavigate(EditorSection.PREVIEW) }
            .semantics { contentDescription =
                tr("معاينة الفيديو", "Video preview") },
            contentAlignment = Alignment.Center) {
            val firstScene = project.scenes.firstOrNull()
            if (firstScene != null) SceneThumbnail(firstScene)
            Box(Modifier.size(84.dp).shadow(20.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(
                    Color.White, Color(0xFFE5E7EB))))
                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PlayArrow, contentDescription = null,
                    tint = StudioCharcoal, modifier = Modifier.size(46.dp))
            }
            Text("0:00 / ${formatDuration(totalSec)}",
                Modifier.align(Alignment.BottomEnd).padding(14.dp),
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium)
        }
        // Timeline strip: scene thumbnails + playhead.
        Box {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(project.scenes.indices.toList(),
                    key = { "${it}_${project.scenes[it].id}" }) { index ->
                    val scene = project.scenes[index]
                    Column(Modifier.width(76.dp)
                        .clickable { onSceneTap(index) }
                        .semantics { contentDescription =
                            "المشهد ${index + 1}: ${scene.title}" },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        SceneThumbnail(scene)
                        Text("${index + 1} • ${scene.duration}ث",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
            Box(Modifier.width(4.dp).height(86.dp)
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(50))
                .background(StudioGoldBright))
        }
        // Audio track bar (narration/music presence, opens audio section).
        val audioShape = RoundedCornerShape(18.dp)
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .shadow(12.dp, audioShape, clip = false).clip(audioShape)
            .background(Brush.horizontalGradient(listOf(
                Color(0xFFEC4899).copy(alpha = 0.85f),
                Color(0xFF7C3AED).copy(alpha = 0.85f))))
            .clickable { onNavigate(EditorSection.AUDIO) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { contentDescription =
                tr("مسار الصوت", "Audio track") },
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.GraphicEq, contentDescription = null,
                tint = Color.White, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text(when {
                    project.narrationAudioUri.isNotBlank() ->
                        tr("تعليق صوتي جاهز", "Narration ready")
                    project.musicAudioUri.isNotBlank() ->
                        tr("موسيقى جاهزة", "Music ready")
                    else -> tr("أضف صوتًا أو فويس أوفر",
                        "Add audio or voice over") },
                color = Color.White, fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium)
        }
        // Bottom tool tiles.
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(editorTools51, key = { it.id }) { tool ->
                ToolTile51(tool, editorTools51.indexOf(tool),
                    Modifier.width(82.dp)) {
                    val target = tool.section
                    if (target == null) onAssistant()
                    else onNavigate(target)
                }
            }
        }
    }
}
