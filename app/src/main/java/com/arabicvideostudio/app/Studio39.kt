package com.arabicvideostudio.app

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.UUID

// ---------------------------------------------------------------------------
// 3.9 template generation recipes + storyboard preview. A recipe is not a
// label: it creates a full project (scene structure, image/video prompts,
// generation states, style lock, character sheet, voice/subtitle/export
// defaults, narration + timed subtitles) from one title, can be applied
// to an existing project, and the storyboard plays the project back
// scene-by-scene before the full render. Fully local; generation itself
// stays external via the prompt pack, exactly as in 3.4-3.8.
// ---------------------------------------------------------------------------

data class RecipeDef(
    val kind: String, val label: String, val description: String,
    val platform: String
)

// 4.1 global: generic recipes first; Yemeni recipes optional after.
val recipeKinds: List<RecipeDef> = listOf(
    RecipeDef("recipe_documentary", "وصفة: وثائقي عام",
        "وثائقي لأي موضوع أو بلد: هوك، سياق، تحول، أثر، خاتمة، برومبتات وحالات توليد وقفل أسلوب محايد وصوت وثائقي وترجمة موقوتة.",
        "YouTube 16:9"),
    RecipeDef("recipe_travel30", "وصفة: مدينة/سفر 30ث",
        "١٢ مشهدًا عموديًا بمجموع ٣٠ ثانية لأي مدينة في العالم، هوك وحلقة فضول وترجمة محروقة.",
        "Shorts 9:16"),
    RecipeDef("recipe_muluk", "وصفة: وثائقي ملوك اليمن",
        "هوك منارة ثم منارات متسلسلة وخاتمة، برومبتات وحالات توليد وقفل أسلوب يمني وصوت وثائقي وترجمة موقوتة.",
        "YouTube 16:9"),
    RecipeDef("recipe_city30", "وصفة: مدينة يمنية 30ث",
        "١٢ مشهدًا عموديًا بمجموع ٣٠ ثانية على نمط فيديوهات المدن، هوك وحلقة فضول وترجمة محروقة.",
        "Shorts 9:16"),
    RecipeDef("recipe_curiosity", "وصفة: حلقة فضول",
        "هوكات متسلسلة تفتح حلقات فضول وتغلقها، صوت حماسي وترجمة هورموزي عمودية.",
        "Shorts 9:16"),
    RecipeDef("recipe_story", "وصفة: قصصي",
        "بنية قصة كاملة: بداية وشخصية وصراع وذروة وحل، صوت قصصي دافئ وقفل أسلوب قصصي.",
        "YouTube 16:9")
)

fun isRecipeKind(kind: String): Boolean = recipeKinds.any { it.kind == kind }

fun recipeLabel(kind: String): String =
    recipeKinds.firstOrNull { it.kind == kind }?.label ?: ""

private data class RecipeSceneSpec(
    val title: String, val duration: Int, val voiceText: String,
    val imagePrompt: String, val videoPrompt: String,
    val motion: String, val transition: String = "cut",
    val needsCharacter: Boolean = false,
    val easing: String = "cinematic", val parallax: Float = 0.35f,
    val atmosphere: String = "golden_glow", val notes: String = ""
)

private fun recipeSceneSpecs(kind: String, title: String): List<RecipeSceneSpec> =
    when (kind) {
        "recipe_travel30" -> (1..12).map { i ->
            RecipeSceneSpec("لقطة مدينة $i", if (i % 2 == 1) 3 else 2,
                if (i == 1) "مدينةٌ تخطف القلب من أول نظرة… فما سرها؟"
                else "لقطة $i من $title",
                "beautiful city travel scene $i, golden light, vertical 9:16, cinematic",
                "smooth camera move through city scene $i, vertical 9:16",
                listOf("zoom_in", "ken_burns", "pan_right", "pan_left",
                    "zoom_out")[(i - 1) % 5],
                transition = if (i % 4 == 0) "fade" else "cut")
        }
        "recipe_documentary" -> listOf(
            RecipeSceneSpec("الهوك الافتتاحي", 8,
                "قصةٌ لم تُروَ كما يجب… حتى اليوم.",
                "cinematic documentary opening, dramatic landscape, wide 16:9",
                "slow aerial push-in, documentary mood, wide 16:9",
                "ken_burns", notes = "سؤال يفتح حلقة فضول"),
            RecipeSceneSpec("الموضوع وسياقه", 15,
                "هذا $title، وحكايته تبدأ من هنا.",
                "documentary subject in context, natural light, wide 16:9",
                "subject walks through scene, documentary, wide 16:9",
                "zoom_in", transition = "fade", needsCharacter = true),
            RecipeSceneSpec("المكان والحياة", 15,
                "المكان هنا ليس خلفية، بل بطلٌ صامت.",
                "place and daily life, rich detail, wide 16:9",
                "sweeping view of place and life, wide 16:9", "pan_right"),
            RecipeSceneSpec("التحول أو الإنجاز", 15,
                "ثم جاءت اللحظة التي غيّرت كل شيء.",
                "turning point moment, dramatic light, wide 16:9",
                "dramatic turning point, epic scale, wide 16:9",
                "arc_left", transition = "fade", needsCharacter = true),
            RecipeSceneSpec("الأثر والمعنى", 12,
                "وبقي الأثر شاهدًا على ما حدث.",
                "lasting legacy and traces today, wide 16:9",
                "slow pan across legacy traces, wide 16:9", "pan_left"),
            RecipeSceneSpec("الخاتمة", 8,
                "قصةٌ تنتهي، وأخرى تبدأ… تابعنا.",
                "documentary closing panorama at dusk, wide 16:9",
                "camera retreats over panorama, wide 16:9",
                "zoom_out", transition = "fade",
                notes = "هوك الحلقة التالية")
        )
        "recipe_city30" -> listOf(
            RecipeSceneSpec("هوك: مدينة فوق السحاب؟", 3,
                "مدينةٌ يمنيةٌ تعانق السحاب… فكيف بقيت شامخةً ألف عام؟",
                "Yemeni mountain city above clouds at dawn, stone tower houses, vertical 9:16, cinematic",
                "slow push-in over Yemeni mountain city above clouds, mist drifting, vertical 9:16",
                "zoom_in", notes = "سؤال صادم يفتح حلقة فضول"),
            RecipeSceneSpec("المدينة من بعيد", 2,
                "هذه $title، جوهرةٌ حجريةٌ في قلب الجبال.",
                "wide aerial view of historic Yemeni city, golden light, vertical 9:16",
                "aerial glide toward historic Yemeni city, golden hour, vertical 9:16",
                "ken_burns"),
            RecipeSceneSpec("الأبراج والبيوت الحجرية", 3,
                "بيوتُها أبراجٌ حجرية، نوافذُها قمرياتٌ تلمع كالنجوم.",
                "Yemeni stone tower houses with qamariya stained-glass windows, vertical 9:16",
                "pan across Yemeni tower houses, qamariya windows glowing, vertical 9:16",
                "pan_right"),
            RecipeSceneSpec("السوق القديم", 2,
                "في سوقها القديم، عبقُ البهارات وحكاياتُ التجار.",
                "old Yemeni souk, spices and textiles, warm light, vertical 9:16",
                "walk through old Yemeni souk, merchants and spices, vertical 9:16",
                "zoom_in"),
            RecipeSceneSpec("المسجد والمئذنة", 3,
                "ومئذنتُها شاهدةٌ على قرونٍ من الإيمان والعلم.",
                "historic Yemeni mosque minaret against dramatic sky, vertical 9:16",
                "tilt up historic Yemeni minaret, clouds moving, vertical 9:16",
                "ken_burns", transition = "fade"),
            RecipeSceneSpec("الحرفيون والصناعة", 2,
                "أيدي حرفييها تصنع الجمال كما صنعه الأجداد.",
                "Yemeni craftsman hands working silver and wood, vertical 9:16",
                "close-up craftsman hands shaping silver, sparks of light, vertical 9:16",
                "pan_left"),
            RecipeSceneSpec("الأسوار والبوابات", 3,
                "أسوارُها وبواباتُها تحرس ذاكرةَ مدينةٍ لا تنام.",
                "ancient Yemeni city walls and gate, dramatic scale, vertical 9:16",
                "dolly through ancient Yemeni city gate, dust in light, vertical 9:16",
                "zoom_out"),
            RecipeSceneSpec("الماء والسدود", 2,
                "والماءُ سرُّ حياتها، من سدودٍ عمرُها آلاف السنين.",
                "ancient Yemeni dam and terraced water channels, vertical 9:16",
                "water flowing through ancient Yemeni terraces, vertical 9:16",
                "zoom_in"),
            RecipeSceneSpec("الحياة اليومية", 3,
                "أهلُها كرمٌ وشهامة، ووجوهُهم مرآةُ الأصالة.",
                "Yemeni people daily life in old city alley, dignified, vertical 9:16",
                "people walking old Yemeni alley, warm greetings, vertical 9:16",
                "ken_burns", needsCharacter = true),
            RecipeSceneSpec("الغروب على المدينة", 2,
                "وحين تغرب الشمس، تلبس المدينةُ ثوبَ الذهب.",
                "Yemeni city at sunset, golden rooftops, vertical 9:16",
                "sunset timelapse over Yemeni rooftops, vertical 9:16",
                "pan_right", transition = "fade"),
            RecipeSceneSpec("لماذا بقيت شامخة؟", 3,
                "بقيت شامخةً لأن أهلَها بنوها بالحب قبل الحجر.",
                "proud Yemeni elder overlooking his city, vertical 9:16",
                "elder smiling over city panorama, wind in scarf, vertical 9:16",
                "zoom_in", needsCharacter = true,
                notes = "إغلاق حلقة الفضول"),
            RecipeSceneSpec("الخاتمة والدعوة", 2,
                "تابعنا… فالمدينة القادمة أجمل.",
                "Yemeni city night lights, stars, vertical 9:16",
                "night lights twinkling over Yemeni city, vertical 9:16",
                "zoom_out", transition = "fade",
                notes = "دعوة للمتابعة ومدينة الحلقة التالية")
        )
        "recipe_curiosity" -> listOf(
            RecipeSceneSpec("هوك: لن تصدق ما حدث", 3,
                "لن تصدق ما حدث هنا قبل ألف عام…",
                "mysterious ancient Yemeni inscription glowing in darkness, vertical 9:16",
                "camera pushes toward glowing ancient inscription, dust particles, vertical 9:16",
                "zoom_in", notes = "حلقة فضول مفتوحة فورًا"),
            RecipeSceneSpec("لكن انتظر…", 5,
                "لكن انتظر، فالقصة أغرب مما تظن.",
                "surprised Yemeni man pointing at ancient artifact, vertical 9:16",
                "man reacts with amazement to artifact discovery, vertical 9:16",
                "ken_burns", needsCharacter = true,
                notes = "تعميق السؤال دون إجابة"),
            RecipeSceneSpec("الدليل الأول", 6,
                "الدليل الأول مكتوبٌ على الحجر نفسه.",
                "ancient South Arabian musnad inscription close-up, vertical 9:16",
                "light raking across musnad inscription letters, vertical 9:16",
                "pan_right"),
            RecipeSceneSpec("المفاجأة", 6,
                "والمفاجأة؟ ما وُجد تحت الأرض قلب كل شيء.",
                "hidden underground chamber revealed in Yemen, torch light, vertical 9:16",
                "torch reveals hidden chamber treasure of knowledge, vertical 9:16",
                "zoom_in", transition = "fade", notes = "قلب التوقع"),
            RecipeSceneSpec("الإجابة أخيرًا", 6,
                "الإجابة أن أجدادنا سبقوا العالم بخطوات.",
                "ancient Yemeni astronomers and engineers at work, vertical 9:16",
                "ancient engineers building dam, epic scale, vertical 9:16",
                "ken_burns", needsCharacter = true),
            RecipeSceneSpec("هوك الحلقة التالية", 4,
                "لكن السؤال الأكبر لم يُجَب بعد… تابعنا.",
                "sealed ancient door with mysterious light behind it, vertical 9:16",
                "light leaking from sealed ancient door, camera retreats, vertical 9:16",
                "zoom_out", transition = "fade",
                notes = "سؤال جديد يبقي المشاهد")
        )
        "recipe_story" -> listOf(
            RecipeSceneSpec("البداية: عالم القصة", 10,
                "في قريةٍ يمنيةٍ بين الجبال، بدأت حكايتنا.",
                "Yemeni mountain village morning, terraced fields, wide 16:9 cinematic",
                "slow aerial over Yemeni village terraces at dawn, wide 16:9",
                "ken_burns"),
            RecipeSceneSpec("الشخصية والحلم", 12,
                "كان بطلُنا يحمل حلمًا أكبر من قريته الصغيرة.",
                "young Yemeni hero looking at horizon, traditional clothing, wide 16:9",
                "hero gazes at horizon, wind moving his scarf, wide 16:9",
                "zoom_in", needsCharacter = true),
            RecipeSceneSpec("الصراع", 14,
                "لكن الطريق لم يكن سهلًا، فالجبال لا ترحم الضعفاء.",
                "hero crossing rugged Yemeni mountain pass in storm, wide 16:9",
                "hero struggles through mountain storm, dramatic, wide 16:9",
                "handheld", needsCharacter = true, easing = "ease_in_out",
                parallax = 0.2f, atmosphere = "vignette"),
            RecipeSceneSpec("نقطة التحول", 12,
                "وفي لحظةٍ واحدة، تغيّر كل شيء.",
                "hero discovers ancient spring in cave, light beam, wide 16:9",
                "light beam reveals spring, hero kneels in awe, wide 16:9",
                "zoom_in", transition = "fade", needsCharacter = true),
            RecipeSceneSpec("الذروة", 14,
                "عاد إلى قريته بالماء والحياة، فاستقبله أهلُه بالأهازيج.",
                "Yemeni village celebration, water flowing, joy, wide 16:9",
                "villagers celebrating water arrival, dancing, wide 16:9",
                "arc_right", needsCharacter = true),
            RecipeSceneSpec("الحل والخاتمة", 10,
                "وهكذا صار الحلم حقيقة، وبقيت الحكاية تُروى.",
                "village at golden sunset, peaceful, wide 16:9",
                "sunset over peaceful village, birds flying, wide 16:9",
                "zoom_out", transition = "fade")
        )
        else -> listOf( // recipe_muluk
            RecipeSceneSpec("هوك المنارة الأولى", 8,
                "من بنى هذه المنارة؟ ولماذا ما زال اسمُه يرعب المؤرخين؟",
                "ancient Yemeni lighthouse tower on coast at dawn, epic wide 16:9",
                "aerial orbit around ancient Yemeni lighthouse, waves below, wide 16:9",
                "ken_burns", notes = "سؤال يفتح حلقة فضول"),
            RecipeSceneSpec("الملك وعصره", 15,
                "هذا $title، ملكٌ وحّد الأرض وبنى المجد حجرًا فوق حجر.",
                "majestic ancient Yemeni king in royal court, era-accurate clothing, wide 16:9",
                "king walks through palace hall, courtiers bowing, wide 16:9",
                "zoom_in", transition = "fade", needsCharacter = true),
            RecipeSceneSpec("المدينة والحضارة", 15,
                "مدينتُه كانت عاصمةَ التجارة والعلم، تقصدها القوافل من كل فج.",
                "ancient Yemeni capital city, markets, temples, dams, wide 16:9",
                "sweeping aerial over ancient Yemeni capital, caravans arriving, wide 16:9",
                "pan_right"),
            RecipeSceneSpec("المعركة أو الإنجاز", 15,
                "وفي يومٍ مشهود، كتب جيشُه صفحةً لا تُنسى في التاريخ.",
                "ancient Yemeni army banners before battle, dust and dawn, wide 16:9",
                "army advancing with banners at dawn, epic wide 16:9",
                "arc_left", transition = "fade", needsCharacter = true,
                atmosphere = "light_sweep"),
            RecipeSceneSpec("الأثر الباقي", 12,
                "رحل الملك، وبقي أثرُه شاهدًا على حضارةٍ سبقت عصرها.",
                "ruins of ancient Yemeni palace and inscriptions today, wide 16:9",
                "slow pan across palace ruins and musnad inscriptions, wide 16:9",
                "pan_left"),
            RecipeSceneSpec("منارة بعد منارة: الخاتمة", 8,
                "منارةٌ بعد منارة… فمن الملك القادم في حكايتنا؟",
                "row of ancient Yemeni towers receding to horizon at dusk, wide 16:9",
                "camera retreats revealing tower after tower at dusk, wide 16:9",
                "zoom_out", transition = "fade",
                notes = "هوك الحلقة التالية")
        )
    }

/** Timed subtitle cues aligned to scene boundaries from scene voice text. */
fun recipeSubtitleCues(scenes: List<Scene>): List<SubtitleCue> {
    var cursorMs = 0L
    return scenes.mapNotNull { scene ->
        val start = cursorMs
        cursorMs += scene.duration * 1000L
        val text = scene.voiceText.ifBlank { scene.notes }
        if (text.isBlank()) null else SubtitleCue(start, cursorMs, text)
    }
}

/** Full recipe project: scenes with prompts/states, style lock, character
 *  sheet, voice/subtitle/export defaults, narration + timed subtitles. */
fun recipeProject(kind: String, title: String): VideoProject {
    val def = recipeKinds.firstOrNull { it.kind == kind }
        ?: recipeKinds.first()
    val cleanTitle = title.ifBlank {
        when (def.kind) {
            "recipe_city30" -> "مدينة يمنية"
            "recipe_travel30" -> "مدينة تستحق الزيارة"
            "recipe_documentary" -> "فيلم وثائقي"
            "recipe_curiosity" -> "حلقة فضول"
            "recipe_story" -> "حكاية"
            else -> "حلقة ملوك اليمن"
        }
    }
    val vertical = def.platform.contains("9:16")
    val scenes = recipeSceneSpecs(def.kind, cleanTitle).map { spec ->
        Scene(
            title = spec.title, duration = spec.duration,
            imagePrompt = spec.imagePrompt, videoPrompt = spec.videoPrompt,
            notes = spec.notes, motion = spec.motion,
            transition = spec.transition,
            motionEasing = spec.easing, motionParallax = spec.parallax,
            motionAtmosphere = spec.atmosphere,
            voiceText = spec.voiceText,
            voicePreset = when (def.kind) {
                "recipe_curiosity" -> "excited"
                "recipe_story" -> "story"
                else -> "documentary"
            },
            genState = "prompt_ready", status = genStateLabel("prompt_ready"),
            needsCharacter = spec.needsCharacter,
            genAspect = if (vertical) "9:16" else "16:9",
            genDurationSec = spec.duration)
    }
    val base = VideoProject(
        title = cleanTitle, platform = def.platform,
        style = when (def.kind) {
            "recipe_travel30" -> "عمودي سينمائي، مدينة وسفر، ألوان طبيعية"
            "recipe_documentary" -> "وثائقي سينمائي عام، إضاءة طبيعية، هوية محايدة"
            "recipe_city30" -> "عمودي سينمائي، مدينة يمنية تاريخية، هوية يمنية أصيلة"
            "recipe_curiosity" -> "عمودي سريع، هوكات متسلسلة، إثارة فضول مستمرة"
            "recipe_story" -> "قصصي سينمائي دافئ، بيئة طبيعية وضوء ذهبي"
            else -> "وثائقي تاريخي يمني فخم، هوية يمنية أصيلة، إضاءة سينمائية"
        },
        narration = scenes.joinToString("\n") { it.voiceText },
        scenes = scenes,
        tags = when (def.kind) {
            "recipe_travel30" -> "سفر, مدينة, سياحة"
            "recipe_documentary" -> "وثائقي, ثقافة, تاريخ"
            "recipe_city30" -> "مدينة يمنية, تاريخ اليمن, اليمن"
            "recipe_curiosity" -> "فضول, حقائق, هل تعلم"
            "recipe_story" -> "قصة, حكاية"
            else -> "ملوك اليمن, تاريخ اليمن, وثائقي"
        },
        ducking = true, musicVolume = 0.35f,
        musicFadeOutSec = if (vertical) 1f else 2f,
        subtitleBurnIn = vertical,
        resolution = "1080", fps = 30,
        bitrateMbps = if (vertical) 8 else 16,
        renderMode = "balanced",
        voicePreset = when (def.kind) {
            "recipe_curiosity" -> "excited"
            "recipe_story" -> "story"
            else -> "documentary"
        },
        voicePitch = when (def.kind) {
            "recipe_curiosity" -> 1.05f
            "recipe_story" -> 0.95f
            else -> 0.82f
        },
        voiceRate = when (def.kind) {
            "recipe_curiosity" -> 1.08f
            "recipe_city30" -> 1.05f
            else -> 0.92f
        },
        voiceEq = "cinematic", voiceReverb = 0.18f,
        characterName = if (def.kind == "recipe_muluk") cleanTitle else "",
        characterAppearance = when (def.kind) {
            "recipe_muluk" -> "ملك يمني قديم مهيب، لحية مشذبة، ملامح عربية أصيلة"
            "recipe_story" -> "بطل شاب، ملامح طبيعية، عزيمة في عينيه"
            else -> ""
        },
        characterClothing = when (def.kind) {
            "recipe_muluk" -> "زي ملكي يمني قديم فخم، عباءة مطرزة، تاج أو عمامة ملكية"
            "recipe_story" -> "ملابس بسيطة مناسبة للبيئة والعصر"
            else -> ""
        },
        characterVoiceNotes = when (def.kind) {
            "recipe_story" -> "صوت قصصي دافئ قريب"
            "recipe_curiosity" -> "صوت حماسي سريع يشد الانتباه"
            else -> "راوٍ وثائقي عميق مهيب"
        },
        styleLock = when (def.kind) {
            "recipe_travel30" ->
                "beautiful city travel film, golden cinematic light, natural colors, vertical composition"
            "recipe_documentary" ->
                "general cinematic documentary, natural light, neutral visual identity, majestic scale"
            "recipe_city30" ->
                "historic Yemeni city, stone tower houses, qamariya windows, golden cinematic light, purely Yemeni identity"
            "recipe_curiosity" ->
                "mysterious dramatic subject, strong contrast, fast vertical cinematic hooks"
            "recipe_story" ->
                "warm human story, natural environment, golden hour, emotional cinematic"
            else ->
                "ancient Yemeni kingdom documentary, era-accurate Yemeni identity, majestic cinematic light"
        },
        colorPalette = when (def.kind) {
            "recipe_travel30" -> "ألوان طبيعية زاهية، سماوي، أخضر"
            "recipe_documentary" -> "ألوان طبيعية محايدة، تباين هادئ"
            "recipe_curiosity" -> "تباين درامي، بنفسجي وبرتقالي"
            else -> "ذهبي دافئ، حجري، سماوي عميق"
        },
        eraEnvironment = when (def.kind) {
            "recipe_muluk" -> "اليمن القديم قبل الإسلام، قصور وسدود ومعابد وقوافل"
            "recipe_story" -> "بيئة طبيعية دافئة وقت الغروب"
            "recipe_travel30", "recipe_documentary" -> "مكان حقيقي بإضاءة طبيعية"
            "recipe_curiosity" -> "بيئة الموضوع الحقيقية بإضاءة درامية"
            else -> "مدينة يمنية تاريخية حية"
        },
        forbiddenElements = when (def.kind) {
            "recipe_muluk", "recipe_city30" ->
                "عناصر غربية حديثة، نصوص داخل الصورة، علامات مائية، وجوه مشوهة، ملابس عصرية"
            else -> "نصوص داخل الصورة، علامات مائية، وجوه مشوهة، أيدٍ مشوهة"
        },
        recipeKind = def.kind)
    val withSubtitles = base.copy(
        subtitlesSrt = formatSrt(recipeSubtitleCues(scenes)))
    return applySubtitleStylePreset(withSubtitles, when (def.kind) {
        "recipe_curiosity", "recipe_city30" -> "hormozi"
        "recipe_story" -> "cinematic"
        else -> "documentary"
    }).copy(subtitleBurnIn = vertical)
}

/** Recipe summary line for board/QC/settings cohesion. */
fun recipeSummaryLabel(project: VideoProject): String =
    if (project.recipeKind.isBlank()) tr("بلا وصفة توليد", "No generation recipe")
    else "وصفة: ${recipeLabel(project.recipeKind)} — " +
        "${project.scenes.size} مشهدًا، " +
        generationProgressLabel(project.scenes)

/**
 * Apply a recipe to an existing project.
 * mode: replace (recipe scenes+defaults, keep id/title/tags/archived),
 * append (recipe scenes after current, narration/subtitles extended),
 * defaults (style lock/voice/subtitle/export defaults only).
 */
fun applyRecipeToProject(project: VideoProject, kind: String,
                         mode: String): VideoProject {
    val recipe = recipeProject(kind, project.title)
    return when (mode) {
        "append" -> {
            val scenes = project.scenes + recipe.scenes.map {
                it.copy(id = UUID.randomUUID().toString()) }
            project.copy(
                scenes = scenes,
                narration = listOf(project.narration, recipe.narration)
                    .filter { it.isNotBlank() }.joinToString("\n"),
                // 4.3: keep the user's edited cues; recipe cues are
                // appended after the existing scenes' duration.
                subtitlesSrt = formatSrt(
                    parseSrt(project.subtitlesSrt).first +
                        recipeSubtitleCues(recipe.scenes).map { cue ->
                            val offset = project.scenes
                                .sumOf { it.duration } * 1000L
                            cue.copy(startMs = cue.startMs + offset,
                                endMs = cue.endMs + offset) }),
                styleLock = project.styleLock.ifBlank { recipe.styleLock },
                forbiddenElements = project.forbiddenElements
                    .ifBlank { recipe.forbiddenElements },
                recipeKind = kind, updatedAt = System.currentTimeMillis())
        }
        "defaults" -> project.copy(
            platform = recipe.platform,
            scenes = project.scenes.map { it.copy(genAspect =
                if (recipe.platform.contains("9:16")) "9:16" else "16:9") },
            style = recipe.style, styleLock = recipe.styleLock,
            colorPalette = recipe.colorPalette,
            eraEnvironment = recipe.eraEnvironment,
            forbiddenElements = recipe.forbiddenElements,
            voicePreset = recipe.voicePreset, voicePitch = recipe.voicePitch,
            voiceRate = recipe.voiceRate, voiceEq = recipe.voiceEq,
            subtitleBurnIn = recipe.subtitleBurnIn,
            subtitleColor = recipe.subtitleColor,
            subtitleScale = recipe.subtitleScale,
            subtitleBackground = recipe.subtitleBackground,
            resolution = recipe.resolution, fps = recipe.fps,
            bitrateMbps = recipe.bitrateMbps,
            renderMode = recipe.renderMode,
            ducking = recipe.ducking, musicVolume = recipe.musicVolume,
            recipeKind = kind, updatedAt = System.currentTimeMillis())
        else -> recipe.copy(
            id = project.id, title = project.title,
            tags = listOf(project.tags, recipe.tags)
                .filter { it.isNotBlank() }.joinToString(", "),
            archived = project.archived,
            narrationAudioUri = project.narrationAudioUri,
            musicAudioUri = project.musicAudioUri,
            watermarkUri = project.watermarkUri,
            watermarkPosition = project.watermarkPosition,
            watermarkOpacity = project.watermarkOpacity,
            watermarkScale = project.watermarkScale,
            characterName = project.characterName
                .ifBlank { recipe.characterName },
            characterAppearance = project.characterAppearance
                .ifBlank { recipe.characterAppearance },
            characterClothing = project.characterClothing
                .ifBlank { recipe.characterClothing },
            characterVoiceNotes = project.characterVoiceNotes
                .ifBlank { recipe.characterVoiceNotes },
            characterRefUrisJson = project.characterRefUrisJson,
            projectSeed = project.projectSeed,
            genModelDefault = project.genModelDefault
                .ifBlank { recipe.genModelDefault },
            genHistoryJson = project.genHistoryJson,
            genCostPerAttempt = project.genCostPerAttempt,
            genCostCurrency = project.genCostCurrency,
            genPlatformCostsJson = project.genPlatformCostsJson,
            filenameTemplate = project.filenameTemplate,
            updatedAt = System.currentTimeMillis())
    }
}

// ---------------------------------------------------------------------------
// Storyboard preview logic (pure, unit-tested)
// ---------------------------------------------------------------------------

data class StoryboardFrame(
    val sceneIndex: Int, val startMs: Long, val endMs: Long
)

fun storyboardFrames(scenes: List<Scene>): List<StoryboardFrame> {
    var cursor = 0L
    return scenes.mapIndexed { index, scene ->
        val start = cursor
        cursor += scene.duration.coerceAtLeast(1) * 1000L
        StoryboardFrame(index, start, cursor)
    }
}

fun storyboardTotalMs(scenes: List<Scene>): Long =
    scenes.sumOf { it.duration.coerceAtLeast(1) } * 1000L

/** Scene index at storyboard time; clamps, null when no scenes. */
fun storyboardSceneAt(scenes: List<Scene>, timeMs: Long): Int? {
    if (scenes.isEmpty()) return null
    var cursor = 0L
    scenes.forEachIndexed { index, scene ->
        cursor += scene.duration.coerceAtLeast(1) * 1000L
        if (timeMs < cursor) return index
    }
    return scenes.lastIndex
}

fun storyboardProgress(scenes: List<Scene>, timeMs: Long): Float {
    val total = storyboardTotalMs(scenes)
    if (total <= 0L) return 0f
    return (timeMs.toFloat() / total).coerceIn(0f, 1f)
}

/** Narration line shown for a scene in storyboard review. */
fun storyboardNarration(scene: Scene): String =
    scene.voiceText.ifBlank { scene.notes }
        .ifBlank { scene.title }

/** Subtitle cue active at storyboard time (parsed once by caller). */
fun storyboardCueAt(cues: List<SubtitleCue>, timeMs: Long): SubtitleCue? =
    cueAt(cues, timeMs)

/** Next storyboard time when jumping one scene forward/back. */
fun storyboardJumpMs(scenes: List<Scene>, timeMs: Long,
                     deltaScenes: Int): Long {
    val frames = storyboardFrames(scenes)
    if (frames.isEmpty()) return 0L
    val current = storyboardSceneAt(scenes, timeMs) ?: 0
    val target = (current + deltaScenes).coerceIn(0, frames.lastIndex)
    return frames[target].startMs
}

// ---------------------------------------------------------------------------
// 3.9 UI: recipe apply card (scenes section) + storyboard preview
// (preview section). Every control is wired: recipes mutate the project
// through onChange, storyboard taps seek/edit through callbacks.
// ---------------------------------------------------------------------------

@Composable
fun RecipeApplyCard(project: VideoProject,
                    onChange: (VideoProject) -> Unit,
                    onMessage: (String) -> Unit) {
    var selected by remember(project.recipeKind) {
        mutableStateOf(recipeKinds.firstOrNull {
            it.kind == project.recipeKind }?.kind ?: recipeKinds.first().kind)
    }
    var pendingMode by remember { mutableStateOf<String?>(null) }
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AutoAwesome,
                contentDescription = tr("وصفات توليد جاهزة", "Ready generation recipes"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("وصفات التوليد الجاهزة", "Ready generation recipes"), fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Text(recipeSummaryLabel(project) +
            ". الوصفة تبني مشاهد وبرومبتات وحالات توليد وقفل أسلوب " +
            "وصوتًا وترجمة وافتراضيات تصدير مترابطة.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            recipeKinds.forEach { def ->
                FilterChip(selected = selected == def.kind,
                    onClick = { selected = def.kind },
                    label = { Text(def.label.removePrefix(tr("وصفة: ", "Recipe: "))) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioGoldBright,
                        selectedLabelColor = StudioCharcoal))
            }
        }
        Text(recipeKinds.firstOrNull { it.kind == selected }?.description ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pendingMode = "replace" },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("استبدال المشاهد بالوصفة", "Replace the scenes with the recipe")) }
            OutlinedButton(onClick = { pendingMode = "append" },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("إضافة مشاهد الوصفة", "Append the recipe scenes")) }
            OutlinedButton(onClick = { pendingMode = "defaults" },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("افتراضيات الوصفة فقط", "Recipe defaults only")) }
        }
    }
    val mode = pendingMode
    if (mode != null) {
        AlertDialog(
            onDismissRequest = { pendingMode = null },
            title = { Text(tr("تطبيق ${recipeLabel(selected)}", "Apply ${recipeLabel(selected)}")) },
            text = { Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when (mode) {
                "replace" -> tr("ستُستبدل مشاهد المشروع الحالية بمشاهد " +
                    "الوصفة وبرومبتاتها وحالاتها، مع بقاء العنوان " +
                    "والصوت المرفق وسجل التوليد. لا يمكن التراجع " +
                    "إلا بزر تراجع المشاهد.",
                    "The project's current scenes will be replaced with the " +
                        "recipe's scenes, prompts and states; the title, the " +
                        "attached audio and the generation log stay. Only the " +
                        "scene undo button can revert it.")
                "append" -> tr("ستُضاف مشاهد الوصفة بعد مشاهدك الحالية، " +
                    "ويُمدَّد التعليق والترجمة الموقوتة لتشملها.",
                    "The recipe's scenes will be appended after your current " +
                        "scenes, and the narration and timed captions are " +
                        "extended to cover them.")
                else -> tr("ستُطبَّق افتراضيات الوصفة (قفل أسلوب وصوت " +
                    "وترجمة وتصدير) دون مس المشاهد.",
                    "The recipe defaults (style lock, audio, captions and " +
                        "export) will be applied without touching the scenes.")
                })
                // 5.6 DeepCore recipe preview before applying.
                remember(project, selected, mode) {
                    runCatching { deepenCoreRecipePreview(
                        project, selected, mode).lines }
                        .getOrDefault(emptyList()) }
                    .forEach { line ->
                        Text(line, style =
                            MaterialTheme.typography.bodySmall) }
            } },
            confirmButton = {
                Button(onClick = {
                    onChange(applyRecipeToProject(project, selected, mode))
                    pendingMode = null
                    onMessage(tr("طُبّقت ${recipeLabel(selected)} على المشروع", "${recipeLabel(selected)} was applied to the project"))
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("تطبيق", "Apply")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingMode = null },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إلغاء", "Cancel")) }
            })
    }
}

/** First-frame thumbnail for a storyboard scene (image or video clip). */
@Composable
fun StoryboardSceneImage(scene: Scene, modifier: Modifier) {
    val context = LocalContext.current
    val imageUri = scene.imageUri
    val videoUri = scene.videoUri
    val preferred = scene.preferredMedia
    // 4.3: respect preferredMedia; distinguish loading from failure.
    val state by produceState<Pair<Bitmap?, Boolean>>(
        null to false, imageUri, videoUri, preferred) {
        val bmp = kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.IO) {
            val order = if (preferred == "video")
                listOf("video", "image") else listOf("image", "video")
            var result: Bitmap? = null
            for (kind in order) {
                result = when (kind) {
                    "image" -> if (imageUri.isNotBlank())
                        decodeDownsampled(context, imageUri, 720) else null
                    else -> if (videoUri.isNotBlank())
                        storyboardVideoFrame(context, videoUri) else null
                }
                if (result != null) break
            }
            result
        }
        value = bmp to true
    }
    val bmp = state.first
    Box(modifier.background(StudioCharcoal),
        contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp.asImageBitmap(),
            contentDescription = tr("صورة مشهد ${scene.title}", "Scene image: ${scene.title}"),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop)
        else Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(if (videoUri.isNotBlank()) Icons.Default.Movie
                else Icons.Default.Visibility,
                contentDescription = tr("مشهد بلا صورة بعد", "No image for the scene yet"),
                tint = StudioGoldBright, modifier = Modifier.size(44.dp))
            Text(when {
                    !state.second &&
                        (videoUri.isNotBlank() || imageUri.isNotBlank()) ->
                        tr("جارٍ جلب إطار المشهد…", "Fetching the scene frame…")
                    state.second &&
                        (videoUri.isNotBlank() || imageUri.isNotBlank()) ->
                        tr("تعذّرت قراءة وسائط المشهد؛ أعد ربطها من ", "The scene media could not be read; re-link it from ") +
                            "مكتبة الوسائط"
                    else -> tr("لا صورة بعد — برومبت جاهز للتوليد", "No image yet - the prompt is ready to generate")
                },
                color = StudioSand,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Downsampled first frame of a clip; call off the main thread. */
fun storyboardVideoFrame(context: Context, uriString: String): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, Uri.parse(uriString))
        val frame = retriever.getFrameAtTime(500_000L,
            MediaMetadataRetriever.OPTION_CLOSEST) ?: return null
        val scaledW = 720
        val scaledH = (720.0 * frame.height / frame.width.coerceAtLeast(1))
            .toInt().coerceIn(120, 1280)
        if (frame.width <= scaledW) frame
        else Bitmap.createScaledBitmap(frame, scaledW, scaledH, true)
            .also { if (it !== frame) frame.recycle() }
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

/**
 * Storyboard preview: plays scenes sequentially at review speed with
 * image/clip frame, narration line, active subtitle cue, motion
 * description and timing progress. Tap a scene chip to seek, edit
 * button jumps to that scene in the editor.
 */
@Composable
fun StoryboardPreview(project: VideoProject,
                      onEditScene: (Int) -> Unit,
                      onNavigate: (EditorSection) -> Unit) {
    if (project.scenes.isEmpty()) {
        EmptyState(Icons.Default.Movie, "لا مشاهد للمعاينة القصصية",
            "أضف مشاهد أو طبّق وصفة توليد ثم راجعها هنا قبل الإنتاج.",
            actionLabel = tr("إلى المشاهد", "To the scenes"),
            onAction = { onNavigate(EditorSection.SCENES) })
        return
    }
    var playing by remember(project.id) { mutableStateOf(false) }
    var speed by remember(project.id) { mutableIntStateOf(1) }
    var timeMs by remember(project.id) { mutableLongStateOf(0L) }
    val totalMs = storyboardTotalMs(project.scenes)
    val cues = remember(project.subtitlesSrt) {
        parseSrt(project.subtitlesSrt).first }
    LaunchedEffect(playing, speed, project.id) {
        while (playing) {
            delay(100)
            timeMs += 100L * speed
            if (timeMs >= totalMs) {
                timeMs = totalMs
                playing = false
            }
        }
    }
    val sceneIndex = storyboardSceneAt(project.scenes, timeMs) ?: 0
    val scene = project.scenes[sceneIndex]
    val cue = storyboardCueAt(cues, timeMs)
    val vertical = project.platform.contains("9:16")
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Movie,
                contentDescription = tr("معاينة لوحة قصصية", "Storyboard preview"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("المعاينة القصصية قبل الإنتاج", "The storyboard before production"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("راجع المشاهد بمددها مع التعليق والترجمة والحركة، " +
            "واكتشف خلل التوقيت قبل الإنتاج الكامل. ",
            "Review the scenes with their durations alongside the narration, " +
                "captions and motion, and catch timing problems before the " +
                "full production. ") +
            recipeSummaryLabel(project) + ".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth(if (vertical) 0.62f else 1f)
                .aspectRatio(if (vertical) 9f / 16f else 16f / 9f)
                .clip(RoundedCornerShape(18.dp))) {
                StoryboardSceneImage(scene, Modifier.fillMaxSize())
                if (cue != null) Box(
                    Modifier.fillMaxSize().padding(12.dp),
                    contentAlignment = Alignment.BottomCenter) {
                    Text(cue.text, color = Color(0xFFFFE14E),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.65f),
                                RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("المشهد ${sceneIndex + 1}/${project.scenes.size}: ", "Scene ${sceneIndex + 1}/${project.scenes.size}: ") +
                scene.title, Modifier.weight(1f),
                fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            MetaChip(genStateLabel(effectiveGenState(scene)),
                if (effectiveGenState(scene) == "approved")
                    Icons.Default.CheckCircle else Icons.Default.Warning)
            MetaChip(tr("${scene.duration}ث", "${scene.duration}s"), Icons.Default.Timeline)
        }
        Text(tr("التعليق: ", "Narration: ") + storyboardNarration(scene),
            style = MaterialTheme.typography.bodyMedium)
        Text(tr("الحركة: ", "Motion: ") + motionDescription38(scene),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator(
            progress = { storyboardProgress(project.scenes, timeMs) },
            modifier = Modifier.fillMaxWidth().height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = {
                timeMs = storyboardJumpMs(project.scenes, timeMs, -1)
            }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.SkipPrevious,
                    contentDescription = tr("المشهد السابق", "Previous scene")) }
            IconButton(onClick = {
                if (!playing && timeMs >= totalMs) timeMs = 0L
                playing = !playing
            }, modifier = Modifier.size(56.dp)) {
                Icon(if (playing) Icons.Default.Pause
                    else Icons.Default.PlayArrow,
                    contentDescription = if (playing) tr("إيقاف المعاينة", "Stop the preview")
                        else "تشغيل المعاينة القصصية",
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.primary) }
            IconButton(onClick = {
                timeMs = storyboardJumpMs(project.scenes, timeMs, 1)
            }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.SkipNext,
                    contentDescription = tr("المشهد التالي", "Next scene"),
                    modifier = Modifier.size(28.dp)) }
            Text(formatDuration((timeMs / 1000).toInt()) + " / " +
                formatDuration((totalMs / 1000).toInt()),
                style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(4.dp))
            listOf(1, 2, 4).forEach { option ->
                FilterChip(selected = speed == option,
                    onClick = { speed = option },
                    label = { Text("${option}×") },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioGoldBright,
                        selectedLabelColor = StudioCharcoal))
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            project.scenes.forEachIndexed { index, item ->
                FilterChip(selected = index == sceneIndex,
                    onClick = {
                        timeMs = storyboardFrames(project.scenes)[index].startMs
                    },
                    label = { Text("${index + 1}. ${item.title}",
                        maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioGoldBright,
                        selectedLabelColor = StudioCharcoal))
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onEditScene(sceneIndex) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.Edit,
                    contentDescription = tr("تعديل هذا المشهد", "Edit this scene"))
                Spacer(Modifier.width(6.dp))
                Text(tr("تعديل هذا المشهد", "Edit this scene")) }
            CrossLinkButton(Icons.Default.Timeline, "لوحة التوليد",
                onClick = { onNavigate(EditorSection.SCENES) })
            CrossLinkButton(Icons.Default.Subtitles, "الترجمة",
                onClick = { onNavigate(EditorSection.SUBTITLES) })
            CrossLinkButton(Icons.Default.LibraryMusic, "الصوت",
                onClick = { onNavigate(EditorSection.AUDIO) })
        }
    }
    // 5.5 DeepPreview: timeline with real seek + storyboard audit.
    Spacer(Modifier.height(12.dp))
    DeepPreviewTimelineCard(
        frames = remember(project) { runCatching {
            deepenPreviewTimeline(project) }.getOrDefault(emptyList()) }
    ) { index ->
        timeMs = deepenPreviewJumpToScene(project, index)
    }
    Spacer(Modifier.height(12.dp))
    val deepAudit = remember(project) {
        runCatching { deepenPreviewAudit(project) }.getOrNull() }
    if (deepAudit != null) {
        DeepPreviewAuditCard(deepAudit) { index -> onEditScene(index) }
    }
}
