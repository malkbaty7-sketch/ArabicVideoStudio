package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// Studio Taif (طيف) — optional local-only creative studio module inside
// Arabic Video Studio. Brings Taif v2.2.0's highest-value offline workflows
// natively to Kotlin/Compose with zero new permissions and zero network calls:
//
//  1) Locked Narrator Master Profile (CHAR-MAIN-BLUE-01): exact palette,
//     golden-hour courtyard architecture, and 5-beat 3D hand-gesture flow.
//  2) Live AI 3D Prompt Builder: ready-to-copy prompts for external video
//     tools (Google Flow / Veo) plus 1-tap injection into VideoProject locks.
//  3) Open-Loop Episode Generator: 6-scene retention structure (Hook ->
//     Open Loop -> Visual Proof -> Climax -> Reveal -> CTA) with dual-track
//     vocalized Arabic for voiceover and clean unvocalized captions.
//  4) Yemeni Dialects & Multi-Voice Roles: 5 dialects + 4 character presets
//     mapped onto the app's existing TTS pitch/rate controls.
//  5) RTL Visual Timeline Preview (Canvas) + Publishing Packager.
// ---------------------------------------------------------------------------

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// --- Pure Taif constants & models (unit-tested) ------------------------------

const val TAIF_NARRATOR_ID = "CHAR-MAIN-BLUE-01"

const val TAIF_STYLE_LOCK =
    "3D animated feature-film style (Pixar-grade proportions), sunlit historic " +
    "Yemeni mud-brick courtyard with rounded Islamic arches, carved white-trimmed " +
    "windows, stone pavement, terracotta jars, golden-hour directional rim light on " +
    "blue hair, shallow depth of field, 9:16 vertical composition"

const val TAIF_COLOR_PALETTE =
    "Hair #39678B (shadow #223C52), Royal Vest #241F2E, Warm White Thobe #CEC3B9, " +
    "Turquoise Jambiya #577D6F, Antique Gold Embroidery #B08D64, Skin #C49271, " +
    "Yemeni Sandstone #C59B6D (shadow #6A4A34), Sky Haze #FAF7EC"

const val TAIF_FORBIDDEN_ELEMENTS =
    "flat 2D cutout, cartoon outline, modern cars, neon signs, watermarks, " +
    "random text overlays, western architecture, distorted hands, extra fingers"

data class TaifDialect(
    val id: String,
    val labelAr: String,
    val promptHint: String,
    val introLineVocalized: String,
    val outroLineVocalized: String,
    val labelEn: String = ""
)

data class TaifVoiceRole(
    val id: String,
    val labelAr: String,
    val presetId: String,
    val pitch: Float,
    val rate: Float,
    val toneDescription: String,
    val labelEn: String = ""
)

data class TaifGestureBeat(
    val index: Int,
    val labelAr: String,
    val choreographyEn: String,
    val sfxCue: String
)

data class TaifPublishingPack(
    val titles: List<String>,
    val description: String,
    val hashtags: String,
    val pinnedComment: String
)

val taifDialects: List<TaifDialect> = listOf(
    TaifDialect(
        id = "sanaani",
        labelAr = "صنعاني",
        labelEn = "Sanaani",
        promptHint = "Natural warm Sanaani Yemeni Arabic accent, clear unhurried pacing",
        introLineVocalized = "يَا جَمَاعَة، تَدْرُوا وِش الْقِصَّة الْعَجِيبَة وَرَاءَ",
        outroLineVocalized = "وِاِذَا عَجَبَتْكُم الْحِكَايَة، اشْتَرِكُوا وَخَلُّونَا نُكَمِّل الْقِصَّة الْجَايَة!"
    ),
    TaifDialect(
        id = "hadhrami",
        labelAr = "حضرمي",
        labelEn = "Hadhrami",
        promptHint = "Authentic calm Hadhrami Yemeni Arabic accent, warm storytelling cadence",
        introLineVocalized = "حَيَّاكُمُ الله، عَارِفِين إِيش السِّرّ اللِّي وَرَاءَ",
        outroLineVocalized = "وِخَلُّوكُم مَعَنَا فِي الْحَلْقَة الْجَايَة عَشَان نَكْشِف بَاقِي الْحِكَايَة!"
    ),
    TaifDialect(
        id = "taizi",
        labelAr = "تعزي",
        labelEn = "Taizi",
        promptHint = "Friendly expressive Taizi Yemeni Arabic accent, crisp diction",
        introLineVocalized = "أَهْلًا بِكُم، تَعْرِفُوا إِيش اللِّي حَصَلَ بِالضَّبْط فِي",
        outroLineVocalized = "لَا تَنْسَوُا الْمُتَابَعَة وَشَارِكُوا رَأْيَكُم فِي التَّعْلِيقَات!"
    ),
    TaifDialect(
        id = "adeni",
        labelAr = "عدني",
        labelEn = "Adeni",
        promptHint = "Warm cheerful Adeni Yemeni Arabic accent, lively rhythmic flow",
        introLineVocalized = "يَا هَلَا، سَمِعْتُوا عَنِ الْحِكَايَة الْمُذْهِلَة عَنْ",
        outroLineVocalized = "سَوُّوا لايْك وِاشْتِرَاك عَشَان تَوْصَلَكُم الْحَلْقَة اللِّي بَعْدَهَا!"
    ),
    TaifDialect(
        id = "fusha_warm",
        labelAr = "فصحى دافئة",
        labelEn = "Warm MSA",
        promptHint = "Warm modern standard Arabic (Fusha), crystal-clear documentary articulation",
        introLineVocalized = "هَلْ تَعْلَمُ مَا السِّرُّ الَّذِي تَخْفِيهِ حِكَايَةُ",
        outroLineVocalized = "إِنْ أَعْجَبَتْكَ الْقِصَّةُ، اشْتَرِكْ فِي الْقَنَاةِ لِنَكْشِفَ الْمَزِيدَ!"
    )
)

val taifVoiceRoles: List<TaifVoiceRole> = listOf(
    TaifVoiceRole(
        id = "narrator_boy14",
        labelAr = "راوي شاب (14 سنة)",
        labelEn = "Young narrator (14)",
        presetId = "youth",
        pitch = 1.04f,
        rate = 0.94f,
        toneDescription = "ثقيل ومرح، صوت فتى يمني واثق ودافئ بإيقاع غير متعجّل"
    ),
    TaifVoiceRole(
        id = "elder_historian",
        labelAr = "مؤرخ حكيم",
        labelEn = "Wise historian",
        presetId = "wise_elder",
        pitch = 0.78f,
        rate = 0.84f,
        toneDescription = "نبرة وقورة وهادئة تناسب سرد التاريخ والأساطير"
    ),
    TaifVoiceRole(
        id = "king_character",
        labelAr = "ملك تاريخي",
        labelEn = "Historic king",
        presetId = "documentary",
        pitch = 0.82f,
        rate = 0.88f,
        toneDescription = "صوت مهيب وواثق لحوارات الملوك والقرارات الكبرى"
    ),
    TaifVoiceRole(
        id = "merchant_traveler",
        labelAr = "تاجر رحّالة",
        labelEn = "Traveling merchant",
        presetId = "warm_story",
        pitch = 0.96f,
        rate = 0.98f,
        toneDescription = "نبرة مشوّقة وحماسية لوصف طرق التجارة والمدن"
    )
)

val taifGestureBeats: List<TaifGestureBeat> = listOf(
    TaifGestureBeat(1, "ابتسامة هادئة", "calm composed smile looking straight at camera, slow subtle push-in", "oud_intro"),
    TaifGestureBeat(2, "شرح بالكف اليسرى", "open-palm left hand explanation gesture, warm expressive eyes", "scroll_unroll"),
    TaifGestureBeat(3, "توازن عند الجنبية", "poised hands brought gently together near the belt and turquoise jambiya", "wind_canyon"),
    TaifGestureBeat(4, "دعوة باليد اليمنى", "welcoming right-hand invite gesture toward the historic archway", "crowd_distant"),
    TaifGestureBeat(5, "ثبات واثق", "confident grounded posture with one hand resting lightly on the jambiya handle", "chime_reveal")
)

fun taifDialectById(id: String): TaifDialect =
    taifDialects.firstOrNull { it.id == id } ?: taifDialects.last()

fun taifVoiceRoleById(id: String): TaifVoiceRole =
    taifVoiceRoles.firstOrNull { it.id == id } ?: taifVoiceRoles.first()

/** Strip Arabic diacritics (tashkeel) so captions remain clean and readable. */
fun stripArabicDiacritics(text: String): String =
    text.replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "").trim()

/** Build a ready-to-paste Live AI 3D presenter prompt locked to CHAR-MAIN-BLUE-01. */
fun buildTaif3DPrompt(
    topic: String,
    beatIndex: Int,
    dialectId: String,
    roleId: String,
    cameraNote: String = "medium-full 9:16 shot, grounded feet, syllable-accurate lip-sync"
): String {
    val cleanTopic = topic.trim().ifBlank { "تاريخ اليمن العريق" }
    val beat = taifGestureBeats.getOrNull((beatIndex - 1).coerceIn(0, taifGestureBeats.lastIndex))
        ?: taifGestureBeats.first()
    val dialect = taifDialectById(dialectId)
    val role = taifVoiceRoleById(roleId)
    return buildString {
        appendLine("[$TAIF_NARRATOR_ID | Taif Live AI 3D Presenter]")
        appendLine("Subject: 14-year-old Yemeni boy narrator, spiky vibrant blue hair (#39678B), royal navy-purple vest (#241F2E) over warm white thobe (#CEC3B9), antique gold embroidery (#B08D64), turquoise jambiya (#577D6F), warm peach skin (#C49271).")
        appendLine("Setting: $TAIF_STYLE_LOCK.")
        appendLine("Action (Beat ${beat.index}/5 - ${beat.labelAr}): ${beat.choreographyEn}, presenting topic \"$cleanTopic\".")
        appendLine("Camera: $cameraNote.")
        appendLine("Voice Direction (${role.labelAr} / ${dialect.labelAr}): ${dialect.promptHint}. Soft Yemeni oud underscore, SFX hint: ${beat.sfxCue}.")
        appendLine("Palette Lock: $TAIF_COLOR_PALETTE.")
        append("Avoid: $TAIF_FORBIDDEN_ELEMENTS.")
    }
}

/** Inject the Taif CHAR-MAIN-BLUE-01 visual & voice lock into a VideoProject. */
fun applyTaifLockToProject(
    project: VideoProject,
    dialectId: String,
    roleId: String
): VideoProject {
    val role = taifVoiceRoleById(roleId)
    val dialect = taifDialectById(dialectId)
    return project.copy(
        style = "استوديو طيف 3D ($TAIF_NARRATOR_ID)",
        characterName = "راوي طيف ($TAIF_NARRATOR_ID)",
        characterAppearance = "فتى يمني 14 سنة، شعر أزرق شائك #39678B، بشرة دافئة #C49271، أبعاد 3D سينمائية",
        characterClothing = "صدرية كحلي-بنفسجي #241F2E، ثوب أبيض دافئ #CEC3B9، تطريز ذهبي #B08D64، جنبية فيروزية #577D6F",
        characterVoiceNotes = "${role.toneDescription} — لهجة: ${dialect.labelAr}",
        styleLock = TAIF_STYLE_LOCK,
        colorPalette = TAIF_COLOR_PALETTE,
        eraEnvironment = "فناء يمني تاريخي من الطين والحجر بأقواس إسلامية وإضاءة ساعة ذهبية",
        forbiddenElements = TAIF_FORBIDDEN_ELEMENTS,
        voicePreset = role.presetId,
        voicePitch = role.pitch,
        voiceRate = role.rate,
        updatedAt = System.currentTimeMillis()
    )
}

/** Build a 6-scene Open-Loop retention episode (dual-track vocalized + clean captions). */
fun buildTaifOpenLoopScenes(
    topic: String,
    dialectId: String,
    roleId: String
): List<Scene> {
    val cleanTopic = topic.trim().ifBlank { "سر الحضارة اليمنية" }
    val dialect = taifDialectById(dialectId)
    val templates = listOf(
        Triple("1) خطّاف البداية (Hook)", 6, "${dialect.introLineVocalized} $cleanTopic؟"),
        Triple("2) الحلقة المفتوحة (Open Loop)", 8, "لَكِنْ قَبْلَ أَنْ نَعْرِفَ الْجَوَابَ، هُنَاكَ تَفْصِيلٌ صَغِيرٌ يَقْلِبُ الصُّورَةَ كُلَّهَا."),
        Triple("3) الدليل البصري (Visual Proof)", 10, "تَأَمَّلْ مَعِي هٰذَا الْمَشْهَدَ وَتَتَبَّعِ الْآثَارَ الَّتِي تَرَكَهَا الأَجْدَادُ فِي كُلِّ حَجَرٍ."),
        Triple("4) ذروة القصة (Climax)", 10, "وَفِي هٰذِهِ اللَّحْظَةِ بِالتَّحْدِيدِ، تَغَيَّرَ مَجْرَى الْحِكَايَةِ إِلَى الأَبَدِ!"),
        Triple("5) الكشف والإجابة (Reveal)", 8, "وَالْحَقِيقَةُ هِيَ أَنَّ $cleanTopic لَمْ يَكُنْ مُصَادَفَةً، بَلْ نِتَاجَ ذَكَاءٍ وَإِتْقَانٍ."),
        Triple("6) خاتمة ودعوة للتفاعل (CTA)", 6, dialect.outroLineVocalized)
    )
    return templates.mapIndexed { idx, (title, duration, vocalizedLine) ->
        val beat = taifGestureBeats[idx % taifGestureBeats.size]
        Scene(
            title = title,
            duration = duration,
            imagePrompt = "3D feature-film still, $TAIF_STYLE_LOCK, illustrating $cleanTopic — ${beat.labelAr}",
            videoPrompt = buildTaif3DPrompt(cleanTopic, beat.index, dialectId, roleId),
            notes = "SFX: ${beat.sfxCue} | إيماءة: ${beat.labelAr}",
            voiceText = vocalizedLine,
            voicePreset = taifVoiceRoleById(roleId).presetId,
            needsCharacter = true,
            motion = if (idx % 2 == 0) "zoom_in" else "ken_burns",
            transition = if (idx == 0) "cut" else "fade"
        )
    }
}

/** Apply a complete Taif Open-Loop episode (lock + 6 scenes + clean SRT + narration). */
fun applyTaifEpisodeToProject(
    project: VideoProject,
    topic: String,
    dialectId: String,
    roleId: String
): VideoProject {
    val locked = applyTaifLockToProject(project, dialectId, roleId)
    val scenes = buildTaifOpenLoopScenes(topic, dialectId, roleId)
    val vocalizedNarration = scenes.joinToString("\n\n") { it.voiceText }
    val cleanCaptionText = stripArabicDiacritics(vocalizedNarration)
    val totalSec = scenes.sumOf { it.duration }
    val cues = narrationToCues(cleanCaptionText, totalSec)
    return locked.copy(
        scenes = scenes,
        narration = vocalizedNarration,
        subtitlesSrt = formatSrt(cues),
        subtitleBurnIn = true,
        updatedAt = System.currentTimeMillis()
    )
}

/** Generate ready-to-publish Arabic titles, description, hashtags, and pinned comment. */
fun buildTaifPublishingPack(
    project: VideoProject,
    dialectId: String
): TaifPublishingPack {
    val topic = project.title.trim().ifBlank { "حكاية من تاريخ اليمن" }
    val dialect = taifDialectById(dialectId)
    val titles = listOf(
        "السر المخفي وراء $topic 🤯",
        "لن تصدق ما الذي حدث في $topic!",
        "القصة الكاملة: كيف تغيّر كل شيء في $topic؟",
        "3 حقائق مذهلة لا يعرفها أغلب الناس عن $topic",
        "$topic — حكاية من القلب بلهجة ${dialect.labelAr} ✨"
    )
    val description = buildString {
        appendLine("في هذه الحلقة من استوديو طيف ($TAIF_NARRATOR_ID) نستعرض قصة «$topic» بأسلوب مشوّق ومبسط بلهجة ${dialect.labelAr}.")
        appendLine()
        appendLine("شاهد الحلقة حتى النهاية لمعرفة التفصيل الذي غيّر مجرى القصة، واكتب لنا رأيك أو الموضوع الذي تريد استكشافه في الحلقة القادمة.")
    }.trim()
    val hashtags = "#طيف #اليمن #تاريخ_اليمن #قصص_عربية #محتوى_هادف #Shorts #ArabicVideoStudio"
    val pinnedComment = "أي جزء في حكاية «$topic» فاجأك أكثر؟ 👇 اكتب لنا رأيك واقتراحك للحلقة الجاية!"
    return TaifPublishingPack(titles, description, hashtags, pinnedComment)
}

private fun taifCopy(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

// --- Liquid Glass 3D Compose UI ----------------------------------------------

/** On-device RTL visual timeline preview drawn with Compose Canvas (no FFmpeg). */
@Composable
private fun TaifTimelineCanvas(scenes: List<Scene>) {
    val tokens = StudioPalette.tokens
    val displayCount = scenes.size.coerceIn(1, 6)
    Canvas(
        Modifier.fillMaxWidth().height(92.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFAF7EC).copy(alpha = 0.85f),
                        Color(0xFFE0F2FE).copy(alpha = 0.72f),
                        tokens.accentPale.copy(alpha = 0.75f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        val startX = size.width * 0.08f
        val endX = size.width * 0.92f
        val midY = size.height * 0.50f
        val path = Path().apply {
            moveTo(endX, midY)
            for (i in 1 until displayCount) {
                val t = i.toFloat() / (displayCount - 1).coerceAtLeast(1)
                val x = endX - (endX - startX) * t
                val waveY = midY + if (i % 2 == 0) -14f else 14f
                lineTo(x, waveY)
            }
        }
        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                listOf(Color(0xFF39678B), Color(0xFFB08D64), Color(0xFF577D6F))
            ),
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )
        for (i in 0 until displayCount) {
            val t = if (displayCount == 1) 0.5f else i.toFloat() / (displayCount - 1)
            val x = endX - (endX - startX) * t
            val y = midY + if (i == 0 || i == displayCount - 1) 0f else if (i % 2 == 0) -14f else 14f
            drawCircle(
                color = Color(0xFF39678B).copy(alpha = 0.22f),
                radius = 16f,
                center = Offset(x, y)
            )
            drawCircle(
                color = if (i == 0) Color(0xFFB08D64) else Color(0xFF39678B),
                radius = 9f,
                center = Offset(x, y)
            )
            drawCircle(
                color = Color.White,
                radius = 3.5f,
                center = Offset(x, y)
            )
        }
    }
}

/** Expandable Liquid Glass 3D card adding Taif Studio workflows natively. */
@Composable
fun TaifStudioCard(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var expanded by remember(project.id) { mutableStateOf(false) }
    var dialectId by remember(project.id) { mutableStateOf("sanaani") }
    var roleId by remember(project.id) { mutableStateOf("narrator_boy14") }
    var selectedBeat by remember(project.id) { mutableIntStateOf(1) }
    var topicText by remember(project.id) { mutableStateOf(project.title) }

    val activeChipBg = if (StudioPalette.tokens.isBrand)
        StudioPalette.tokens.accentDeep else StudioGoldBright
    val activeChipFg = if (StudioPalette.tokens.isBrand)
        Color.White else StudioCharcoal

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        highlighted = expanded
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(44.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF39678B), Color(0xFF577D6F))
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = "استوديو طيف",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("استوديو طيف ($TAIF_NARRATOR_ID)", "Taif Studio ($TAIF_NARRATOR_ID)"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        tr(
                            "حلقات Open-Loop • قفل الراوي 3D • لهجات • خط زمني • نشر",
                            "Open-Loop episodes • 3D narrator lock • dialects • publishing"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GlassIconButton3D(
                    icon = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "طي استوديو طيف" else "فتح استوديو طيف",
                    size = 40.dp,
                    onClick = { expanded = !expanded }
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Palette preview strip (exact CHAR-MAIN-BLUE-01 hex lock)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Color(0xFF39678B), Color(0xFF241F2E), Color(0xFFCEC3B9),
                            Color(0xFF577D6F), Color(0xFFB08D64), Color(0xFFC59B6D)
                        ).forEach { swatch ->
                            Box(
                                Modifier.size(22.dp).clip(CircleShape)
                                    .background(swatch)
                                    .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            tr("لوحة ألوان الراوي المقفولة", "Locked narrator palette"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = topicText,
                        onValueChange = { topicText = it },
                        label = { Text(tr("موضوع الحلقة", "Episode topic")) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        tr("اللهجة", "Dialect"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        taifDialects.forEach { d ->
                            FilterChip(
                                selected = dialectId == d.id,
                                onClick = { dialectId = d.id },
                                label = { Text(d.labelAr) },
                                modifier = Modifier.heightIn(min = 44.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = activeChipBg,
                                    selectedLabelColor = activeChipFg
                                )
                            )
                        }
                    }

                    Text(
                        tr("الدور الصوتي", "Voice role"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        taifVoiceRoles.forEach { role ->
                            FilterChip(
                                selected = roleId == role.id,
                                onClick = { roleId = role.id },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.RecordVoiceOver,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(role.labelAr) },
                                modifier = Modifier.heightIn(min = 44.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = activeChipBg,
                                    selectedLabelColor = activeChipFg,
                                    selectedLeadingIconColor = activeChipFg
                                )
                            )
                        }
                    }

                    Text(
                        tr("إيماءة الراوي (5 حركات)", "Narrator gesture (5 beats)"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        taifGestureBeats.forEach { beat ->
                            FilterChip(
                                selected = selectedBeat == beat.index,
                                onClick = { selectedBeat = beat.index },
                                label = { Text("${beat.index}. ${beat.labelAr}") },
                                modifier = Modifier.heightIn(min = 44.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = activeChipBg,
                                    selectedLabelColor = activeChipFg
                                )
                            )
                        }
                    }

                    // Live RTL Visual Timeline Preview (on-device Canvas)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Timeline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            tr("معاينة المسار الزمني للحلقة (RTL)", "Episode timeline preview (RTL)"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TaifTimelineCanvas(project.scenes)

                    // Action buttons
                    Deep3DButton51(
                        label = tr("توليد حلقة Open-Loop كاملة (6 مشاهد)", "Generate Open-Loop Episode"),
                        icon = Icons.Default.Movie,
                        modifier = Modifier.fillMaxWidth(),
                        gradient = listOf(Color(0xFF39678B), Color(0xFF577D6F))
                    ) {
                        onChange(applyTaifEpisodeToProject(project, topicText, dialectId, roleId))
                        onMessage("تم توليد حلقة طيف (6 مشاهد + ترجمة منظّفة + قفل الراوي 3D)")
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val prompt = buildTaif3DPrompt(
                                    topicText, selectedBeat, dialectId, roleId
                                )
                                taifCopy(context, "برومبت طيف 3D", prompt)
                                onMessage("نُسخ برومبت الراوي 3D المقفول إلى الحافظة")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("نسخ برومبت 3D", "Copy 3D prompt"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                onChange(applyTaifLockToProject(project, dialectId, roleId))
                                onMessage("طُبّق قفل طيف (الألوان + الصوت + الأسلوب) على المشروع")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("تطبيق القفل", "Apply lock"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val pack = buildTaifPublishingPack(
                                project.copy(title = topicText.ifBlank { project.title }),
                                dialectId
                            )
                            val fullText = buildString {
                                appendLine("=== عناوين مقترحة ===")
                                pack.titles.forEachIndexed { i, t -> appendLine("${i + 1}. $t") }
                                appendLine()
                                appendLine("=== الوصف ===")
                                appendLine(pack.description)
                                appendLine()
                                appendLine("=== الهاشتاقات ===")
                                appendLine(pack.hashtags)
                                appendLine()
                                appendLine("=== التعليق المثبّت ===")
                                appendLine(pack.pinnedComment)
                            }
                            taifCopy(context, "حزمة نشر طيف", fullText)
                            onMessage("نُسخت حزمة النشر (5 عناوين + وصف + هاشتاقات)")
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("نسخ حزمة النشر (5 عناوين + وصف + هاشتاقات)", "Copy publishing pack"))
                    }
                }
            }
        }
    }
}
