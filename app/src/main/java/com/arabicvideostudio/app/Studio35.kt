package com.arabicvideostudio.app

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray

// ---------------------------------------------------------------------------
// 3.5 references + style lock: character/scene reference images, a locked
// visual style injected into every prompt, and seed/platform/model recorded
// per generation. Pure logic first (unit-tested), then UI. Fully local:
// references are user-picked images, uploaded by the user to their chosen
// external platform; the app never sends anything.
// ---------------------------------------------------------------------------

val referenceRoles: List<Pair<String, String>> = listOf(
    "character" to "شخصية",
    "place" to "مكان",
    "style" to "أسلوب"
)

fun referenceRoleLabel(role: String): String =
    referenceRoles.firstOrNull { it.first == role }?.second ?: role

const val MAX_CHARACTER_REFERENCES = 4

/** Character reference image URIs (max 4), stored as a JSON array string
 *  so old saves without the field load as empty. Never throws. */
fun characterReferenceUris(project: VideoProject): List<String> =
    parseUriListJson(project.characterRefUrisJson)
        .take(MAX_CHARACTER_REFERENCES)

fun parseUriListJson(json: String): List<String> = try {
    val arr = JSONArray(json.ifBlank { "[]" })
    (0 until arr.length()).map { arr.optString(it) }
        .filter { it.isNotBlank() }
} catch (_: Exception) {
    emptyList()
}

fun uriListToJson(uris: List<String>): String =
    JSONArray(uris.filter { it.isNotBlank() }).toString()

/** Add a character reference; null when already at the 4-image cap. */
fun projectWithCharacterReference(
    project: VideoProject, uri: String
): VideoProject? {
    val current = characterReferenceUris(project)
    if (uri.isBlank() || uri in current ||
        current.size >= MAX_CHARACTER_REFERENCES) return null
    return project.copy(
        characterRefUrisJson = uriListToJson(current + uri))
}

fun projectWithoutCharacterReference(
    project: VideoProject, uri: String
): VideoProject = project.copy(characterRefUrisJson =
    uriListToJson(characterReferenceUris(project) - uri))

fun sceneReferenceUri(scene: Scene, role: String): String = when (role) {
    "character" -> scene.refCharacterUri
    "place" -> scene.refPlaceUri
    else -> scene.refStyleUri
}

fun sceneWithReference(scene: Scene, role: String, uri: String): Scene =
    when (role) {
        "character" -> scene.copy(refCharacterUri = uri)
        "place" -> scene.copy(refPlaceUri = uri)
        else -> scene.copy(refStyleUri = uri)
    }

/** A scene counts as reference-ready when it needs no character, or a
 *  character reference exists on the scene or the project sheet. */
fun sceneReferenceReady(project: VideoProject, scene: Scene): Boolean =
    !scene.needsCharacter || scene.refCharacterUri.isNotBlank() ||
        characterReferenceUris(project).isNotEmpty()

fun scenesMissingCharacterReference(
    project: VideoProject
): List<Int> = project.scenes.indices.filter {
    !sceneReferenceReady(project, project.scenes[it]) }

fun referenceReadinessLabel(project: VideoProject): String {
    val needing = project.scenes.count { it.needsCharacter }
    val refs = characterReferenceUris(project).size +
        project.scenes.sumOf { scene ->
            referenceRoles.count {
                sceneReferenceUri(scene, it.first).isNotBlank() } }
    return when {
        needing == 0 -> "لا مشاهد شخصية معلّمة ($refs مرجع محفوظ)"
        scenesMissingCharacterReference(project).isEmpty() ->
            "مراجع جاهزة لكل مشاهد الشخصية ($refs مرجع)"
        else -> "مراجع ناقصة: " +
            "${scenesMissingCharacterReference(project).size} من " +
            "$needing مشهد شخصية بلا مرجع"
    }
}

/** Locked style lines for the prompt pack (empty when nothing locked). */
fun styleLockText(project: VideoProject): String {
    val lines = mutableListOf<String>()
    if (project.styleLock.isNotBlank())
        lines += "الأسلوب المقفل: ${project.styleLock}"
    if (project.colorPalette.isNotBlank())
        lines += "لوحة الألوان: ${project.colorPalette}"
    if (project.eraEnvironment.isNotBlank())
        lines += "العصر والبيئة: ${project.eraEnvironment}"
    if (project.forbiddenElements.isNotBlank())
        lines += "ممنوعات: ${project.forbiddenElements}"
    if (project.projectSeed.isNotBlank())
        lines += "بذرة المشروع: ${project.projectSeed}"
    if (project.genModelDefault.isNotBlank())
        lines += "النموذج الافتراضي: ${project.genModelDefault}"
    return lines.joinToString("\n")
}

/** Suffix injected into every generated prompt so the locked style,
 *  palette and era ride along without retyping. */
fun styleLockSuffix(project: VideoProject): String {
    val parts = listOf(project.styleLock, project.colorPalette,
        project.eraEnvironment).filter { it.isNotBlank() }
    return if (parts.isEmpty()) ""
    else ", locked style: " + parts.joinToString(", ")
}

/** 4.3: inject the locked style into a saved prompt at pack time (the
 *  lock may have changed after prompts were filled), de-duplicated. */
fun withStyleLock(prompt: String, project: VideoProject): String {
    val suffix = styleLockSuffix(project)
    if (suffix.isBlank() || prompt.contains("locked style:")) return prompt
    return prompt.trimEnd().trimEnd(',') + suffix
}

/** Negative prompt: base quality terms + the project's forbidden list. */
fun negativePromptText(project: VideoProject): String {
    val base = "blurry, deformed hands, extra fingers, modern clothing, " +
        "western elements, text, watermark, logo, low quality"
    return if (project.forbiddenElements.isBlank()) base
    else base + ", " + project.forbiddenElements
}

/** Effective seed/model/aspect/duration for a scene: scene value wins,
 *  then project default, then platform-derived aspect/duration. */
fun effectiveSeed(project: VideoProject, scene: Scene): String =
    scene.genSeed.ifBlank { project.projectSeed }

fun effectiveGenModel(project: VideoProject, scene: Scene): String =
    scene.genModel.ifBlank { project.genModelDefault }

fun effectiveGenAspect(project: VideoProject, scene: Scene): String =
    scene.genAspect.ifBlank {
        if (project.platform.contains("9:16")) "9:16" else "16:9" }

fun effectiveGenDurationSec(scene: Scene): Int =
    if (scene.genDurationSec > 0) scene.genDurationSec else scene.duration

fun generationSettingsText(project: VideoProject, scene: Scene): String {
    val parts = mutableListOf<String>()
    if (scene.genPlatform.isNotBlank())
        parts += "المنصة: ${scene.genPlatform}"
    effectiveGenModel(project, scene).takeIf { it.isNotBlank() }
        ?.let { parts += "النموذج: $it" }
    effectiveSeed(project, scene).takeIf { it.isNotBlank() }
        ?.let { parts += "البذرة seed: $it" }
    parts += "النسبة: ${effectiveGenAspect(project, scene)}"
    parts += "المدة المقصودة: ${effectiveGenDurationSec(scene)}ث"
    return parts.joinToString(" — ")
}

/** Reference file list for the pack: clear names to upload per scene. */
fun referenceListText(project: VideoProject): String {
    val lines = mutableListOf<String>()
    characterReferenceUris(project).forEachIndexed { i, _ ->
        lines += "- character-reference-${i + 1}.jpg " +
            "(شخصية${if (project.characterName.isNotBlank())
                ": ${project.characterName}" else ""})"
    }
    project.scenes.forEachIndexed { index, scene ->
        referenceRoles.forEach { (role, label) ->
            if (sceneReferenceUri(scene, role).isNotBlank())
                lines += "- scene-${index + 1}-$role-reference.jpg " +
                    "(مشهد ${index + 1} — $label)"
        }
    }
    return lines.joinToString("\n")
}

fun sceneReferenceText(project: VideoProject, scene: Scene): String {
    val parts = mutableListOf<String>()
    if (scene.needsCharacter &&
        characterReferenceUris(project).isNotEmpty())
        parts += "مراجع شخصية المشروع " +
            "(${characterReferenceUris(project).size})"
    referenceRoles.forEach { (role, label) ->
        if (sceneReferenceUri(scene, role).isNotBlank())
            parts += "مرجع $label للمشهد"
    }
    return parts.joinToString("، ")
}

// ---------------------------------------------------------------------------
// 3.5 UI: character references, style-lock card, per-scene references.
// ---------------------------------------------------------------------------

@Composable
private fun ReferenceThumb(uriString: String, description: String) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(
        ThumbnailCache.get(uriString, 112), uriString) {
        if (value == null) value = kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.IO) {
            decodeDownsampled(context, uriString, 112)
        }?.also { ThumbnailCache.put(uriString, 112, it) }
    }
    val bmp = bitmap
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
        .background(Brush.linearGradient(
            listOf(StudioGradientStart.copy(alpha = 0.55f), StudioCharcoal)))
        .border(1.dp, StudioGold.copy(alpha = 0.45f),
            RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp.asImageBitmap(),
            contentDescription = description,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop)
        else Icon(Icons.Default.Person, contentDescription = description,
            tint = StudioGoldBright, modifier = Modifier.size(26.dp))
    }
}

/** Up to 4 character reference images inside the consistency sheet. */
@Composable
fun CharacterReferencesRow(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val refs = characterReferenceUris(project)
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver
                .takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val updated = projectWithCharacterReference(
                project, uri.toString())
            if (updated == null) onMessage(
                "بلغت حد $MAX_CHARACTER_REFERENCES صور مرجعية للشخصية")
            else {
                onChange(updated)
                onMessage("أُرفقت صورة مرجعية للشخصية")
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("صور مرجعية للشخصية (${refs.size}/" +
            "$MAX_CHARACTER_REFERENCES) — وجه/ملابس/وضعية، " +
            "تُرفع للمنصة مع البرومبتات لثبات المظهر",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            refs.forEachIndexed { index, uri ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ReferenceThumb(uri, "مرجع شخصية ${index + 1}")
                    IconButton(onClick = {
                        onChange(projectWithoutCharacterReference(
                            project, uri))
                        onMessage("حُذف مرجع الشخصية ${index + 1}")
                    }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete,
                            contentDescription =
                                "حذف مرجع الشخصية ${index + 1}")
                    }
                }
            }
            if (refs.size < MAX_CHARACTER_REFERENCES) {
                OutlinedButton(onClick = {
                        picker.safeLaunch(arrayOf("image/*")) },
                    modifier = Modifier.heightIn(min = 52.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate,
                        contentDescription = "إرفاق مرجع شخصية")
                    Spacer(Modifier.width(6.dp))
                    Text("إرفاق مرجع")
                }
            }
        }
    }
}

/** Style lock card: locked style/palette/era/forbidden/seed/model. */
@Composable
fun StyleLockCard(
    project: VideoProject,
    onChange: (VideoProject) -> Unit
) {
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Lock,
                contentDescription = "قفل الأسلوب",
                tint = MaterialTheme.colorScheme.primary)
            Text("قفل الأسلوب والبذرة",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f))
            MetaChip(referenceReadinessLabel(project),
                if (scenesMissingCharacterReference(project).isEmpty())
                    Icons.Default.CheckCircle else Icons.Default.Warning)
        }
        Text("يُحقن الأسلوب المقفل في كل برومبت، والممنوعات في " +
            "البرومبت السلبي، فلا إعادة كتابة يدوية لكل مشهد.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(project.styleLock,
            { onChange(project.copy(styleLock = it)) },
            label = { Text("الأسلوب البصري المقفل") },
            placeholder = { Text("سينمائي واقعي، إضاءة ذهبية، يمني قديم") },
            modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedTextField(project.colorPalette,
            { onChange(project.copy(colorPalette = it)) },
            label = { Text("لوحة الألوان") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(project.eraEnvironment,
            { onChange(project.copy(eraEnvironment = it)) },
            label = { Text("العصر والبيئة") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(project.forbiddenElements,
            { onChange(project.copy(forbiddenElements = it)) },
            label = { Text("ممنوعات تُدمج في البرومبت السلبي") },
            placeholder = { Text("عناصر غربية، سيارات، نصوص، علامات") },
            modifier = Modifier.fillMaxWidth(), minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(project.projectSeed,
                { onChange(project.copy(projectSeed = it)) },
                label = { Text("بذرة المشروع seed") },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(project.genModelDefault,
                { onChange(project.copy(genModelDefault = it)) },
                label = { Text("نموذج التوليد الافتراضي") },
                modifier = Modifier.weight(1f), singleLine = true)
        }
    }
}

/** Per-scene references + generation settings inside the scene card. */
@Composable
fun SceneReferencesPanel(
    scene: Scene,
    onChange: (Scene) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingRole by remember(scene.id) {
        mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && pendingRole.isNotBlank()) {
            runCatching { context.contentResolver
                .takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(sceneWithReference(scene, pendingRole,
                uri.toString()))
            onMessage("أُرفق مرجع " +
                "${referenceRoleLabel(pendingRole)} للمشهد")
        }
        pendingRole = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable {
                    onChange(scene.copy(
                        needsCharacter = !scene.needsCharacter)) }) {
            Checkbox(checked = scene.needsCharacter,
                onCheckedChange = {
                    onChange(scene.copy(needsCharacter = it)) })
            Text("مشهد شخصية — يحتاج صورة مرجعية لثبات المظهر",
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            referenceRoles.forEach { (role, label) ->
                val uri = sceneReferenceUri(scene, role)
                Column(horizontalAlignment =
                    Alignment.CenterHorizontally) {
                    if (uri.isNotBlank()) {
                        ReferenceThumb(uri, "مرجع $label للمشهد")
                        IconButton(onClick = {
                            onChange(sceneWithReference(scene, role, ""))
                            onMessage("حُذف مرجع $label للمشهد")
                        }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete,
                                contentDescription = "حذف مرجع $label")
                        }
                    } else {
                        OutlinedButton(onClick = {
                                pendingRole = role
                                picker.safeLaunch(arrayOf("image/*")) },
                            modifier = Modifier.heightIn(min = 52.dp)) {
                            Icon(Icons.Default.AddPhotoAlternate,
                                contentDescription = "إرفاق مرجع $label")
                            Spacer(Modifier.width(4.dp))
                            Text(label)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(scene.genSeed,
                { onChange(scene.copy(genSeed = it)) },
                label = { Text("بذرة المشهد seed") },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(scene.genModel,
                { onChange(scene.copy(genModel = it)) },
                label = { Text("نموذج التوليد") },
                modifier = Modifier.weight(1f), singleLine = true)
        }
        ChoiceRow("نسبة التوليد المقصودة", listOf(
            "" to "حسب المنصة", "16:9" to "16:9", "9:16" to "9:16",
            "1:1" to "1:1", "4:5" to "4:5"),
            scene.genAspect) { onChange(scene.copy(genAspect = it)) }
        OutlinedTextField(
            if (scene.genDurationSec > 0)
                scene.genDurationSec.toString() else "",
            { onChange(scene.copy(genDurationSec =
                it.filter { c -> c.isDigit() }.toIntOrNull()
                    ?.coerceIn(0, 600) ?: 0)) },
            label = { Text("مدة التوليد المقصودة بالثواني " +
                "(فارغ = مدة المشهد)") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
    }
}
