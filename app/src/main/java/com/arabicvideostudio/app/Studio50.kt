package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// 5.0 — Conversational assistant-first redesign.
//
// محمد's complaints: too many interfaces/options, screens not 3D, buttons
// not prominent, and severe lag even while typing. 5.0 makes ONE primary
// interface: a local assistant chat. The "brain" is an honest local Arabic
// rule/NLU engine (intent parsing + guided conversation state machine) —
// NOT an LLM and NOT cloud: no INTERNET permission, nothing leaves the
// phone. It understands common Arabic/English requests, proposes a plan
// card with tappable options inside the chat, asks for the missing pieces
// step by step (narration -> media/prompts -> voice -> export), and creates
// a real project through the existing recipes/templates. The full advanced
// editor remains one tap away («المحرر المتقدم») so no feature is lost.
//
// Performance: the chat input owns its text state in an isolated composable
// so typing never recomposes the message list or the app shell; messages
// persist only on send (never per keystroke); the list is lazy with stable
// keys. Editor typing is isolated the same way in MainActivity (local
// project state + debounced upward sync).
// ---------------------------------------------------------------------------

import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// --- Local Arabic NLU (pure logic, unit-tested) -----------------------------

fun normalizeAssistantText(raw: String): String {
    val sb = StringBuilder(raw.length)
    for (c in raw.lowercase()) {
        when {
            c in 'ً'..'ٟ' || c == 'ٰ' || c == 'ـ' -> Unit
            c in '٠'..'٩' -> sb.append('0' + (c - '٠'))
            c in '۰'..'۹' -> sb.append('0' + (c - '۰'))
            c == 'إ' || c == 'أ' || c == 'آ' -> sb.append('ا')
            c == 'ة' -> sb.append('ه')
            c == 'ى' -> sb.append('ي')
            c == 'ؤ' -> sb.append('و')
            c == 'ئ' -> sb.append('ي')
            else -> sb.append(c)
        }
    }
    return sb.toString().replace(Regex("\\s+"), " ").trim()
}

enum class AssistantIntent {
    CREATE, OPEN, EXPORT, PROMPTS, VOICE, SUBTITLES, IMPORT,
    NARRATION, HELP, GREETING, CONFIRM, UNKNOWN
}

data class AssistantPlan(
    val templateKind: String = "recipe_documentary",
    val label: String = "وثائقي",
    val topic: String = "",
    val durationSec: Int = 60,
    val sceneCount: Int = 0, // 0 = recipe default
    val platform: String = "", // "" = template default
    val voicePreset: String = "documentary",
    val subtitles: Boolean = true
)

data class ParsedRequest(
    val intent: AssistantIntent,
    val plan: AssistantPlan = AssistantPlan(),
    val openTitleQuery: String = ""
)

private fun containsAny(t: String, vararg keys: String): Boolean =
    keys.any { t.contains(it) }

fun parseAssistantRequest(raw: String): ParsedRequest {
    val t = normalizeAssistantText(raw)
    if (t.isBlank()) return ParsedRequest(AssistantIntent.UNKNOWN)
    // Duration: "30 ثانيه" / "دقيقتين" / "2 دقيقه" / "90s" / "1 min"
    var duration = 0
    Regex("(\\d+)\\s*(ثانيه|ثواني|ث|sec|seconds|s\\b)").find(t)?.let {
        duration = it.groupValues[1].toIntOrNull() ?: 0 }
    Regex("(\\d+)\\s*(دقيقه|دقايق|min|minutes)").find(t)?.let {
        duration = (it.groupValues[1].toIntOrNull() ?: 0) * 60 }
    if (duration == 0 && containsAny(t, "دقيقتين")) duration = 120
    if (duration == 0 && containsAny(t, "نصف دقيقه")) duration = 30
    val scenes = Regex("(\\d+)\\s*(مشهد|مشاهد|لقطه|لقطات|scenes?)")
        .find(t)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    val kind: Pair<String, String> = when {
        containsAny(t, "مدينه", "سفر", "سياحه", "city", "travel") ->
            "recipe_travel30" to "مدينة/سفر"
        containsAny(t, "فضول", "هل تعلم", "curiosity", "facts") ->
            "recipe_curiosity" to "حلقة فضول"
        containsAny(t, "قصه", "قصصي", "حكايه", "story") ->
            "recipe_story" to "قصصي"
        containsAny(t, "تعليمي", "درس", "شرح", "education", "tutorial") ->
            "education" to "تعليمي"
        containsAny(t, "اعلان", "منتج", "ad ", "product") ->
            "product_ad" to "إعلان منتج"
        containsAny(t, "شورتس", "ريلز", "تيك توك", "shorts", "reels") ->
            "shorts" to "شورتس"
        containsAny(t, "ملوك اليمن", "يمني", "يمنيه") ->
            "recipe_muluk" to "وثائقي يمني"
        else -> "recipe_documentary" to "وثائقي"
    }
    val platform = when {
        containsAny(t, "9:16", "عمودي", "طولي", "vertical") -> "Shorts 9:16"
        containsAny(t, "16:9", "افقي", "عرضي", "يوتيوب", "youtube",
            "horizontal") -> "YouTube 16:9"
        else -> ""
    }
    val voice = when {
        containsAny(t, "صوت امراه", "صوت نسائي", "راويه") -> "woman"
        containsAny(t, "صوت طفل") -> "child"
        containsAny(t, "صوت شيخ", "صوت حكيم") -> "elder"
        containsAny(t, "صوت مذيع", "اخباري") -> "news"
        containsAny(t, "صوت هادي", "هادي") -> "calm"
        containsAny(t, "صوت حماسي", "حماسي") -> "epic"
        containsAny(t, "قصصي دافي", "حكواتي") -> "storyteller"
        else -> "documentary"
    }
    val subtitles = !containsAny(t, "بدون ترجمه", "بلا ترجمه",
        "no subtitles")
    // Topic: after عن/حول/about, else strip command words.
    var topic = ""
    for (marker in listOf(" عن ", " حول ", " about ")) {
        val i = t.indexOf(marker)
        if (i >= 0) { topic = t.substring(i + marker.length).trim(); break }
    }
    if (topic.isBlank()) {
        topic = t
        for (w in listOf("اريد", "ابغى", "عايز", "اصنع", "انشي", "اعمل",
            "فيديو", "حلقه", "وثايقي", "قصير", "جديد", "لي", "من فضلك",
            "make", "create", "video", "please", "a ", "an ")) {
            topic = topic.replace(w, " ")
        }
        topic = topic.replace(Regex("\\d+\\s*(ثانيه|ثواني|دقيقه|دقايق|مشهد|مشاهد)?"), " ")
            .replace(Regex("\\s+"), " ").trim()
            .trim(' ', '،', '.', '؟', '?')
    }
    topic = topic
        .replace(Regex("\\d+\\s*(ثانيه|ثواني|دقيقه|دقايق|مشهد|مشاهد|لقطه|لقطات)?"), " ")
        .replace("عمودي", " ").replace("افقي", " ")
        .replace("9:16", " ").replace("16:9", " ")
        .replace(Regex("\\s+"), " ").trim().trim(' ', '،', '.', '؟', '?')
    if (topic.length > 60) topic = topic.take(60).trim()
    val plan = AssistantPlan(
        templateKind = kind.first, label = kind.second, topic = topic,
        durationSec = if (duration > 0) duration.coerceIn(5, 3600)
            else if (kind.first == "recipe_travel30") 30 else 60,
        sceneCount = scenes.coerceIn(0, 200),
        platform = platform, voicePreset = voice, subtitles = subtitles)
    val intent = when {
        containsAny(t, "افتح مشروع", "افتح المشروع", "open project") ->
            AssistantIntent.OPEN
        containsAny(t, "صدر", "انتج الفيديو", "اخرج الفيديو", "export",
            "render") -> AssistantIntent.EXPORT
        containsAny(t, "برومبت", "prompt") -> AssistantIntent.PROMPTS
        containsAny(t, "استورد", "ارفع مقاطع", "import") ->
            AssistantIntent.IMPORT
        containsAny(t, "ترجمه", "subtitles") &&
            !containsAny(t, "فيديو", "حلقه") -> AssistantIntent.SUBTITLES
        containsAny(t, "صوت", "تعليق صوتي", "voice") &&
            !containsAny(t, "فيديو", "حلقه", "اصنع", "انشي") ->
            AssistantIntent.VOICE
        containsAny(t, "مساعده", "كيف", "help", "ماذا تستطيع") ->
            AssistantIntent.HELP
        t in listOf("مرحبا", "السلام عليكم", "هلا", "hi", "hello") ->
            AssistantIntent.GREETING
        containsAny(t, "نعم", "تمام", "موافق", "انشي المشروع", "ابدأ",
            "ابدا", "yes", "ok") && topic.length < 25 ->
            AssistantIntent.CONFIRM
        containsAny(t, "فيديو", "حلقه", "وثايقي", "قصه", "مدينه",
            "شورتس", "اعلان", "درس", "video", "make", "create") ->
            AssistantIntent.CREATE
        else -> AssistantIntent.UNKNOWN
    }
    val openQuery = if (intent == AssistantIntent.OPEN)
        t.replace("افتح مشروع", "").replace("افتح المشروع", "")
            .replace("open project", "").trim() else ""
    return ParsedRequest(intent, plan, openQuery)
}

/** Build a real project from a plan via existing recipes/templates. */
fun projectFromAssistantPlan(plan: AssistantPlan): VideoProject {
    val title = plan.topic.ifBlank { "فيديو ${plan.label} جديد" }
    var p = templateProject(plan.templateKind, title)
    if (plan.platform.isNotBlank()) p = p.copy(platform = plan.platform)
    var scenes = p.scenes
    if (plan.sceneCount > 0 && scenes.isNotEmpty()) {
        scenes = when {
            plan.sceneCount < scenes.size -> scenes.take(plan.sceneCount)
            plan.sceneCount > scenes.size -> scenes + (scenes.size until
                plan.sceneCount).map { i ->
                Scene(title = "مشهد ${i + 1}", duration = 5,
                    motion = "ken_burns",
                    imagePrompt = "مشهد ${i + 1} من «$title» — ${p.style}",
                    videoPrompt = "حركة كاميرا سينمائية بطيئة — $title",
                    genState = "prompt_ready") }
            else -> scenes
        }
    }
    // Distribute the requested total duration exactly across scenes.
    if (scenes.isNotEmpty() && plan.durationSec > 0) {
        val base = plan.durationSec / scenes.size
        var rest = plan.durationSec - base * scenes.size
        scenes = scenes.map { s ->
            val extra = if (rest > 0) { rest--; 1 } else 0
            s.copy(duration = maxOf(1, base + extra)) }
    }
    // Fill missing prompts so the generation board is ready immediately.
    scenes = scenes.mapIndexed { i, s ->
        s.copy(
            imagePrompt = s.imagePrompt.ifBlank {
                "لقطة سينمائية ${i + 1} من «$title»: ${s.title} — ${p.style}" },
            videoPrompt = s.videoPrompt.ifBlank {
                "حركة كاميرا سينمائية ناعمة — ${s.title} — $title" },
            genState = s.genState.ifBlank { "prompt_ready" })
    }
    return p.copy(scenes = scenes, voicePreset = plan.voicePreset,
        subtitleBurnIn = plan.subtitles,
        narration = p.narration.ifBlank {
            "أهلًا بكم في «$title». في هذا الفيديو نأخذكم في رحلة " +
            "قصيرة وممتعة، فتابعونا حتى النهاية." })
}

// --- Guided conversation state machine (pure, unit-tested) ------------------

enum class AssistantStage {
    IDLE, PLAN_PROPOSED, ASK_NARRATION, ASK_MEDIA, ASK_VOICE, READY
}

enum class AssistantAction {
    NONE, CREATE_PROJECT, OPEN_EDITOR, OPEN_EXPORT, OPEN_PROMPTS,
    OPEN_AUDIO, OPEN_SUBTITLES, OPEN_SCENES, SHOW_HELP
}

data class AssistantDraft(
    val stage: AssistantStage = AssistantStage.IDLE,
    val plan: AssistantPlan = AssistantPlan(),
    val projectId: String = ""
)

data class AssistantTurn(
    val reply: String,
    val chips: List<String> = emptyList(),
    val draft: AssistantDraft = AssistantDraft(),
    val action: AssistantAction = AssistantAction.NONE
)

fun planSummary(plan: AssistantPlan): String {
    val ratio = when {
        plan.platform.contains("9:16") -> "عمودي 9:16"
        plan.platform.contains("16:9") -> "أفقي 16:9"
        plan.templateKind in listOf("recipe_travel30", "recipe_curiosity",
            "shorts", "product_ad") -> "عمودي 9:16"
        else -> "أفقي 16:9"
    }
    return "📋 خطتي لك:\n• النوع: ${plan.label}\n" +
        "• الموضوع: ${plan.topic.ifBlank { "—" }}\n" +
        "• المدة: ${plan.durationSec} ثانية" +
        (if (plan.sceneCount > 0) " • ${plan.sceneCount} مشهد" else "") +
        "\n• المقاس: $ratio\n• الترجمة: " +
        (if (plan.subtitles) "مفعّلة" else "بدون") +
        "\n\nأُنشئ المشروع الآن بمشاهده وبرومبتاته، ثم نكمل معًا خطوة خطوة؟"
}

val assistantQuickStarts = listOf(
    "وثائقي عن مدينة تاريخية 60 ثانية",
    "فيديو مدينة 30 ثانية عمودي",
    "حلقة فضول عن البحر",
    "قصة قصيرة للأطفال",
    "إعلان منتج 20 ثانية",
    "ما حالة مشروعي؟",
    "ماذا تستطيع أن تفعل؟")

fun assistantTurn(input: String, draft: AssistantDraft,
                  projectTitles: List<Pair<String, String>>): AssistantTurn {
    val t = normalizeAssistantText(input)
    if (containsAny(t, "فيديو جديد", "new video") &&
        draft.stage != AssistantStage.PLAN_PROPOSED)
        return AssistantTurn("بكل سرور! أخبرني بفكرة الفيديو الجديد: " +
            "نوعه وموضوعه ومدته.", assistantQuickStarts, AssistantDraft())
    if (containsAny(t, "المحرر المتقدم", "advanced editor") &&
        draft.projectId.isNotBlank())
        return AssistantTurn("فتحت مشروعك في المحرر المتقدم بكل خياراته. " +
            "عد إليّ متى شئت بزر الرجوع.", listOf("فيديو جديد"), draft,
            AssistantAction.OPEN_EDITOR)
    // Stage-driven answers first (chips / short replies).
    when (draft.stage) {
        AssistantStage.PLAN_PROPOSED -> {
            when {
                containsAny(t, "انشي", "نعم", "تمام", "ابدأ", "ابدا",
                    "موافق", "yes", "create") -> return AssistantTurn(
                    "تم! أنشأت مشروع «${draft.plan.topic.ifBlank {
                        draft.plan.label }}» بمشاهده وبرومبتاته. 🎬\n\n" +
                    "الخطوة التالية: التعليق الصوتي. اكتب لي نص التعليق " +
                    "هنا، أو اختر من الأسفل.",
                    listOf("ولّد مسودة تعليق", "سأكتب التعليق لاحقًا",
                        "افتح المحرر المتقدم"),
                    draft.copy(stage = AssistantStage.ASK_NARRATION),
                    AssistantAction.CREATE_PROJECT)
                containsAny(t, "عمودي") -> {
                    val p = draft.plan.copy(platform = "Shorts 9:16")
                    return AssistantTurn(planSummary(p),
                        listOf("أنشئ المشروع", "اجعله أفقيًا"),
                        draft.copy(plan = p)) }
                containsAny(t, "افقي") -> {
                    val p = draft.plan.copy(platform = "YouTube 16:9")
                    return AssistantTurn(planSummary(p),
                        listOf("أنشئ المشروع", "اجعله عموديًا"),
                        draft.copy(plan = p)) }
                containsAny(t, "الغي", "لا", "cancel") -> return AssistantTurn(
                    "حسنًا، ألغيت الخطة. أخبرني بفكرة أخرى متى شئت.",
                    assistantQuickStarts, AssistantDraft())
            }
        }
        AssistantStage.ASK_NARRATION -> {
            if (containsAny(t, "مسوده", "ولد", "اكتب انت", "لاحقا",
                "تخطي", "تخط")) return AssistantTurn(
                "حسنًا، التعليق جاهز كمسودة داخل المشروع وتستطيع تعديله " +
                "أي وقت. 🎙️\n\nالخطوة التالية: المشاهد. هل لديك مقاطع " +
                "أو صور جاهزة أستوردها، أم أعطيك البرومبتات لتولّدها؟",
                listOf("أعطني البرومبتات", "سأستورد مقاطع", "تخطَّ الآن"),
                draft.copy(stage = AssistantStage.ASK_MEDIA))
            if (input.trim().length >= 20) return AssistantTurn(
                "استلمت نص التعليق وحفظته في المشروع. ✅\n\nالخطوة " +
                "التالية: المشاهد. مقاطع جاهزة أم برومبتات توليد؟",
                listOf("أعطني البرومبتات", "سأستورد مقاطع", "تخطَّ الآن"),
                draft.copy(stage = AssistantStage.ASK_MEDIA))
        }
        AssistantStage.ASK_MEDIA -> {
            when {
                containsAny(t, "برومبت") -> return AssistantTurn(
                    "فتحت لك قسم المشاهد وفيه برومبت كل مشهد جاهز للنسخ " +
                    "إلى منصة التوليد، ولوحة التوليد تتابع حالة كل مشهد. " +
                    "بعد توليد المقاطع استوردها من هناك وستُطابَق تلقائيًا.",
                    listOf("اختر الصوت", "افتح المحرر المتقدم"),
                    draft.copy(stage = AssistantStage.ASK_VOICE),
                    AssistantAction.OPEN_PROMPTS)
                containsAny(t, "استورد", "مقاطع") -> return AssistantTurn(
                    "فتحت قسم المشاهد: زر الاستيراد الذكي يطابق مقاطعك " +
                    "بالمشاهد المنتظرة برقم اسم الملف والمدة، مع معاينة " +
                    "قبل التطبيق.",
                    listOf("اختر الصوت", "افتح المحرر المتقدم"),
                    draft.copy(stage = AssistantStage.ASK_VOICE),
                    AssistantAction.OPEN_SCENES)
                containsAny(t, "تخطي", "تخط", "لاحقا") -> return AssistantTurn(
                    "لا بأس، المشاهد والبرومبتات محفوظة في المشروع.\n\n" +
                    "الخطوة التالية: صوت الراوي. أي شخصية صوت تفضّل؟",
                    listOf("راوٍ وثائقي مهيب", "صوت حماسي", "صوت هادئ",
                        "سأسجل صوتي"),
                    draft.copy(stage = AssistantStage.ASK_VOICE))
            }
        }
        AssistantStage.ASK_VOICE -> {
            if (containsAny(t, "صوت", "راو", "حماسي", "هادي", "اسجل",
                "اختر")) return AssistantTurn(
                "ممتاز! مشروعك صار جاهزًا تقريبًا. ✅\n\n" +
                "قائمة الإنجاز:\n✓ المشاهد والبرومبتات\n✓ التعليق\n" +
                "✓ الصوت\n\nهل أفتح لك قسم الإنتاج لتصدير الفيديو، " +
                "أم تراجع المشروع في المحرر المتقدم أولًا؟",
                listOf("أنتج الفيديو الآن", "افتح المحرر المتقدم",
                    "فيديو جديد"),
                draft.copy(stage = AssistantStage.READY),
                AssistantAction.OPEN_AUDIO)
        }
        AssistantStage.READY -> {
            when {
                containsAny(t, "انتج", "صدر", "تصدير", "export") ->
                    return AssistantTurn(
                        "فتحت قسم الإنتاج: راجع فحص الجودة ثم اضغط زر " +
                        "الإنتاج الكبير، وسيُحفظ الفيديو في معرض هاتفك.",
                        listOf("فيديو جديد"), draft,
                        AssistantAction.OPEN_EXPORT)
                containsAny(t, "جديد", "اخر") -> return AssistantTurn(
                    "بكل سرور! أخبرني بفكرة الفيديو الجديد.",
                    assistantQuickStarts, AssistantDraft())
            }
        }
        AssistantStage.IDLE -> Unit
    }
    // Fresh intent parsing.
    val parsed = parseAssistantRequest(input)
    return when (parsed.intent) {
        AssistantIntent.GREETING -> AssistantTurn(
            "أهلًا بك! أنا مساعدك داخل الاستوديو. أخبرني بفكرة الفيديو " +
            "الذي تريده — نوعه وموضوعه ومدته — وسأجهّز كل شيء معك " +
            "خطوة خطوة، دون عشرات الخيارات.",
            assistantQuickStarts, draft)
        AssistantIntent.HELP -> AssistantTurn(
            "أستطيع مساعدتك محليًا داخل هاتفك دون إنترنت:\n" +
            "• إنشاء فيديو: «وثائقي عن صنعاء 60 ثانية»\n" +
            "• فتح مشروع: «افتح مشروع المدينة»\n" +
            "• البرومبتات والصوت والترجمة والإنتاج بأوامر بسيطة\n" +
            "والمحرر المتقدم موجود دائمًا بزر واحد إن أردت كل الخيارات.",
            assistantQuickStarts, draft, AssistantAction.SHOW_HELP)
        AssistantIntent.OPEN -> {
            val hit = projectTitles.firstOrNull {
                normalizeAssistantText(it.second)
                    .contains(parsed.openTitleQuery) &&
                    parsed.openTitleQuery.isNotBlank() }
                ?: projectTitles.firstOrNull()
            if (hit == null) AssistantTurn(
                "لا توجد مشاريع بعد. أخبرني بفكرة أول فيديو وسأنشئه لك.",
                assistantQuickStarts, draft)
            else AssistantTurn("فتحت مشروع «${hit.second}» في المحرر.",
                listOf("فيديو جديد"),
                draft.copy(projectId = hit.first),
                AssistantAction.OPEN_EDITOR)
        }
        AssistantIntent.EXPORT -> AssistantTurn(
            if (draft.projectId.isNotBlank())
                "فتحت قسم الإنتاج لمشروعك الحالي."
            else "أخبرني أولًا بفكرة الفيديو أو افتح مشروعًا، ثم أنتجه لك.",
            assistantQuickStarts, draft,
            if (draft.projectId.isNotBlank())
                AssistantAction.OPEN_EXPORT else AssistantAction.NONE)
        AssistantIntent.PROMPTS -> AssistantTurn(
            "برومبتات كل مشهد جاهزة في قسم المشاهد ولوحة التوليد، " +
            "مع قفل الأسلوب والمراجع. افتح مشروعًا أو أنشئ فيديو جديدًا.",
            assistantQuickStarts, draft,
            if (draft.projectId.isNotBlank())
                AssistantAction.OPEN_PROMPTS else AssistantAction.NONE)
        AssistantIntent.VOICE -> AssistantTurn(
            "أصوات الراوي من محرك هاتفك المحلي، مع شخصيات: وثائقي، " +
            "حماسي، هادئ، قصصي… وتستطيع تسجيل صوتك وتحسينه. " +
            "افتح مشروعًا وسأرافقك في قسم الصوت.",
            assistantQuickStarts, draft,
            if (draft.projectId.isNotBlank())
                AssistantAction.OPEN_AUDIO else AssistantAction.NONE)
        AssistantIntent.SUBTITLES -> AssistantTurn(
            "الترجمة تُولَّد من نص التعليق وتُحرق على الفيديو بأسلوب " +
            "احترافي. افتح مشروعًا وسأرافقك في قسم الترجمة.",
            assistantQuickStarts, draft,
            if (draft.projectId.isNotBlank())
                AssistantAction.OPEN_SUBTITLES else AssistantAction.NONE)
        AssistantIntent.IMPORT -> AssistantTurn(
            "الاستيراد الذكي يطابق مقاطعك بالمشاهد المنتظرة. افتح " +
            "مشروعًا من الأسفل أو أنشئ فيديو جديدًا أولًا.",
            assistantQuickStarts, draft,
            if (draft.projectId.isNotBlank())
                AssistantAction.OPEN_SCENES else AssistantAction.NONE)
        AssistantIntent.CREATE, AssistantIntent.CONFIRM,
        AssistantIntent.NARRATION, AssistantIntent.UNKNOWN -> {
            if (parsed.plan.topic.length < 3 &&
                parsed.intent == AssistantIntent.UNKNOWN)
                AssistantTurn(
                    "لم أفهم تمامًا، لكني أتعلم منك. جرّب أن تقول: " +
                    "«وثائقي عن مدينة تاريخية 60 ثانية» أو اختر من الأسفل.",
                    assistantQuickStarts, draft)
            else AssistantTurn(planSummary(parsed.plan),
                listOf("أنشئ المشروع", "اجعله عموديًا", "اجعله أفقيًا",
                    "إلغاء"),
                AssistantDraft(AssistantStage.PLAN_PROPOSED, parsed.plan))
        }
    }
}

// --- Chat persistence (local only, capped) -----------------------------------

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val fromUser: Boolean,
    val text: String,
    val chips: List<String> = emptyList(),
    val projectId: String = ""
)

fun serializeChat(messages: List<ChatMessage>): String {
    val arr = JSONArray()
    messages.takeLast(100).forEach { m ->
        arr.put(JSONObject().put("id", m.id).put("u", m.fromUser)
            .put("t", m.text).put("c", JSONArray(m.chips))
            .put("p", m.projectId)) }
    return arr.toString()
}

fun parseChat(json: String?): List<ChatMessage> = try {
    if (json.isNullOrBlank()) emptyList() else {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val chipsArr = o.optJSONArray("c") ?: JSONArray()
            ChatMessage(
                id = o.optString("id", UUID.randomUUID().toString()),
                fromUser = o.optBoolean("u"),
                text = o.optString("t"),
                chips = (0 until chipsArr.length())
                    .map { chipsArr.optString(it) },
                projectId = o.optString("p")) }
    }
} catch (_: Throwable) { emptyList() }

// --- 3D prominent design primitives ------------------------------------------

/** Layered raised card: deep shadow, gradient face, bright top bevel. */
@Composable
fun RaisedCard(modifier: Modifier = Modifier,
               content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.shadow(14.dp, shape, clip = false)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.surface)))
        .border(1.dp, Brush.verticalGradient(listOf(
            Color.White.copy(alpha = 0.35f),
            MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))), shape)
        .padding(16.dp)) { content() }
}

/** Big raised 3D button with depth shadow and pressed sink. */
@Composable
fun RaisedButton(label: String, icon: ImageVector,
                 modifier: Modifier = Modifier,
                 primary: Boolean = true,
                 onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(20.dp)
    val face = if (primary) Brush.verticalGradient(listOf(
        StudioGoldBright, StudioGold, StudioGoldDeep))
    else Brush.verticalGradient(listOf(
        MaterialTheme.colorScheme.surfaceVariant,
        MaterialTheme.colorScheme.surface))
    val fg = if (primary) StudioCharcoal
        else MaterialTheme.colorScheme.onSurface
    Box(modifier
        .shadow(if (pressed) 3.dp else 12.dp, shape, clip = false)
        .graphicsLayer {
            translationY = if (pressed) 4f else 0f
            scaleX = if (pressed) 0.98f else 1f
            scaleY = if (pressed) 0.98f else 1f }
        .clip(shape).background(face)
        .border(1.dp, Color.White.copy(alpha = 0.4f), shape)
        .clickable(interactionSource = interaction, indication = null,
            onClick = onClick)
        .heightIn(min = 56.dp)
        .padding(horizontal = 18.dp, vertical = 12.dp)
        .semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = fg,
                modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, color = fg, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage, onChip: (String) -> Unit) {
    val shape = RoundedCornerShape(
        topStart = 22.dp, topEnd = 22.dp,
        bottomStart = if (message.fromUser) 22.dp else 6.dp,
        bottomEnd = if (message.fromUser) 6.dp else 22.dp)
    Row(Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser)
            Arrangement.Start else Arrangement.End) {
        if (!message.fromUser) {
            Box(Modifier.size(38.dp).shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(
                    StudioGoldBright, StudioGoldDeep))),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AutoAwesome,
                    contentDescription = tr("المساعد", "Assistant"),
                    tint = StudioCharcoal, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.widthIn(max = 320.dp)) {
            Box(Modifier.shadow(8.dp, shape, clip = false).clip(shape)
                .background(if (message.fromUser)
                    Brush.verticalGradient(listOf(
                        StudioGoldBright, StudioGold))
                else Brush.verticalGradient(listOf(
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.surface)))
                .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
                .padding(14.dp)) {
                Text(message.text,
                    color = if (message.fromUser) StudioCharcoal
                        else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge)
            }
            if (message.chips.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement =
                    Arrangement.spacedBy(8.dp)) {
                    items(message.chips) { chip ->
                        val chipShape = RoundedCornerShape(50)
                        Box(Modifier.shadow(6.dp, chipShape, clip = false)
                            .clip(chipShape)
                            .background(Brush.verticalGradient(listOf(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.surface)))
                            .border(1.5.dp, StudioGold.copy(alpha = 0.8f),
                                chipShape)
                            .clickable { onChip(chip) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .semantics { contentDescription = chip },
                            contentAlignment = Alignment.Center) {
                            Text(chip, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

/** Isolated input: typing recomposes ONLY this bar, never the chat/app. */
@Composable
private fun AssistantInputBar(onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    fun send() {
        val value = text.trim()
        if (value.isNotEmpty()) { text = ""; onSend(value) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text(tr(
                "اشرح فكرة الفيديو… مثال: وثائقي عن صنعاء 60 ثانية",
                "Describe your video idea…")) },
            shape = RoundedCornerShape(24.dp),
            maxLines = 3,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }))
        Spacer(Modifier.width(8.dp))
        val shape = CircleShape
        Box(Modifier.size(58.dp).shadow(12.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(
                StudioGoldBright, StudioGoldDeep)))
            .border(1.dp, Color.White.copy(alpha = 0.45f), shape)
            .clickable { send() }
            .semantics { contentDescription = tr("إرسال", "Send") },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Send, contentDescription = null,
                tint = StudioCharcoal, modifier = Modifier.size(26.dp))
        }
    }
}

// --- Assistant-first home -----------------------------------------------------

@Composable
fun AssistantHome(
    projects: List<VideoProject>,
    padding: PaddingValues,
    onCreateProject: (VideoProject) -> Unit,
    onUpdateProject: (VideoProject) -> Unit,
    onOpenProject: (String, EditorSection) -> Unit,
    onAdvancedHome: () -> Unit,
    initialInput: String = "",
    onInitialInputConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(
        "assistant50", Context.MODE_PRIVATE) }
    var messages by remember { mutableStateOf(
        parseChat(runCatching { prefs.getString("chat", null) }
            .getOrNull()).ifEmpty {
            listOf(ChatMessage(fromUser = false,
                text = "أهلًا بك في استوديوك 🎬 أنا مساعدك هنا. " +
                    "اشرح لي فكرة الفيديو الذي تريده، وسأجهّز المشاهد " +
                    "والبرومبتات والصوت والإنتاج معك خطوة خطوة — " +
                    "واجهة واحدة فقط، بلا عشرات الخيارات.",
                chips = assistantQuickStarts)) } ) }
    var draft by remember { mutableStateOf(AssistantDraft()) }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty())
            runCatching { listState.animateScrollToItem(
                messages.size) } }
    fun persistChat(next: List<ChatMessage>) {
        // Persist on send only — never per keystroke.
        runCatching { prefs.edit()
            .putString("chat", serializeChat(next)).apply() }
    }
    fun handle(input: String) {
        // 5.2 deepening pack: project health brief + next steps in chat.
        val norm = normalizeAssistantText(input)
        if (containsAny(norm, "دليل", "مساعده", "ماذا تستطيع",
                "help", "guide")) {
            val next = messages + ChatMessage(fromUser = true,
                text = input) + ChatMessage(fromUser = false,
                text = deep3AssistantGuide(),
                chips = assistantQuickStarts)
            messages = next.takeLast(100)
            persistChat(messages)
            return
        }
        if (containsAny(norm, "حاله المشروع", "صحه المشروع",
                "الخطوه التاليه", "ما الناقص", "جاهزيه", "status")) {
            val target = projects.firstOrNull { it.id == draft.projectId }
                ?: projects.maxByOrNull { it.updatedAt }
            val reply = if (target == null)
                "لا يوجد مشروع بعد. اشرح لي فكرة فيديو وسأبدأ معك."
            else runCatching {
                deepenAssistantBrief(target) + "\n\nالخطوات التالية:\n" +
                    deepenNextSteps(target).take(3)
                        .joinToString("\n") { "- ${it.title}" }
            }.getOrDefault("تعذر تحليل المشروع الآن.")
            val next = messages + ChatMessage(fromUser = true,
                text = input) + ChatMessage(fromUser = false,
                text = reply,
                chips = listOf("أنتج الفيديو الآن", "افتح المحرر المتقدم",
                    "فيديو جديد"),
                projectId = target?.id ?: draft.projectId)
            messages = next.takeLast(100)
            persistChat(messages)
            return
        }
        val turn = assistantTurn(input, draft,
            projects.map { it.id to it.title })
        var nextDraft = turn.draft
        var replyProjectId = nextDraft.projectId
        when (turn.action) {
            AssistantAction.CREATE_PROJECT -> {
                val project = projectFromAssistantPlan(nextDraft.plan)
                onCreateProject(project)
                nextDraft = nextDraft.copy(projectId = project.id)
                replyProjectId = project.id
            }
            AssistantAction.OPEN_EDITOR ->
                if (replyProjectId.isNotBlank())
                    onOpenProject(replyProjectId, EditorSection.SCENES)
            AssistantAction.OPEN_EXPORT ->
                if (replyProjectId.isNotBlank())
                    onOpenProject(replyProjectId, EditorSection.EXPORT)
            AssistantAction.OPEN_PROMPTS,
            AssistantAction.OPEN_SCENES ->
                if (replyProjectId.isNotBlank())
                    onOpenProject(replyProjectId, EditorSection.SCENES)
            AssistantAction.OPEN_AUDIO ->
                if (replyProjectId.isNotBlank())
                    onOpenProject(replyProjectId, EditorSection.AUDIO)
            AssistantAction.OPEN_SUBTITLES ->
                if (replyProjectId.isNotBlank())
                    onOpenProject(replyProjectId, EditorSection.SUBTITLES)
            else -> Unit
        }
        // Long narration text typed in chat lands in the project.
        if (draft.stage == AssistantStage.ASK_NARRATION &&
            input.trim().length >= 20 && draft.projectId.isNotBlank()) {
            projects.firstOrNull { it.id == draft.projectId }?.let { p ->
                onUpdateProject(p.copy(narration = input.trim(),
                    subtitlesSrt = formatSrt(narrationToCues(
                        input.trim(),
                        p.scenes.sumOf { it.duration }.coerceAtLeast(1))))) }
        }
        draft = nextDraft
        val next = messages + ChatMessage(fromUser = true, text = input) +
            ChatMessage(fromUser = false, text = turn.reply,
                chips = turn.chips, projectId = replyProjectId)
        messages = next.takeLast(100)
        persistChat(messages)
    }
    // 5.1: text typed on the reference home lands in this chat once.
    LaunchedEffect(initialInput) {
        if (initialInput.isNotBlank()) {
            handle(initialInput); onInitialInputConsumed() } }
    Column(Modifier.fillMaxSize().padding(padding)) {
        // Compact 3D header + the single advanced door.
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp,
            vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).shadow(12.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(
                    StudioGoldBright, StudioGoldDeep))),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Movie, contentDescription = null,
                    tint = StudioCharcoal, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("مساعد الاستوديو", "Studio Assistant"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                Text(tr("اشرح فكرتك… وأنا أجهّز الفيديو معك",
                        "Describe your idea — I build it with you"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RaisedButton(tr("المحرر المتقدم", "Advanced"), Icons.Default.Tune,
                primary = false, onClick = onAdvancedHome)
        }
        if (projects.isNotEmpty()) {
            LazyRow(Modifier.fillMaxWidth()
                .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(projects.take(8), key = { it.id }) { p ->
                    RaisedCard(Modifier.width(190.dp)) {
                        Column {
                            Row(verticalAlignment =
                                Alignment.CenterVertically) {
                                Icon(Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = StudioGold)
                                Spacer(Modifier.width(6.dp))
                                Text(p.title, fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                            Text("${p.scenes.size} " +
                                tr("مشهد", "scenes") + " • " +
                                formatDuration(p.scenes.sumOf {
                                    it.duration }),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            RaisedButton(tr("فتح", "Open"),
                                Icons.Default.PlayArrow,
                                Modifier.fillMaxWidth()) {
                                onOpenProject(p.id, EditorSection.SCENES) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        LazyColumn(state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(messages, key = { it.id }) { message ->
                ChatBubble(message) { chip -> handle(chip) }
            }
            item(key = "new-idea") {
                RaisedButton(tr("فيديو جديد", "New video"),
                    Icons.Default.Add, Modifier.fillMaxWidth()) {
                    handle("فيديو جديد") }
            }
        }
        AssistantInputBar { input -> handle(input) }
    }
}
