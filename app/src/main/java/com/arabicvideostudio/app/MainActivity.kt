package com.arabicvideostudio.app

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.net.Uri
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class Scene(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "مشهد جديد",
    val duration: Int = 8,
    val imagePrompt: String = "",
    val videoPrompt: String = "",
    val notes: String = "",
    val imageUri: String = "",
    val videoUri: String = "",
    val preferredMedia: String = "video",
    val status: String = "قيد التخطيط"
)

data class VideoProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val platform: String = "YouTube 16:9",
    val style: String = "سينمائي واقعي",
    val narration: String = "",
    val narrationAudioUri: String = "",
    val musicAudioUri: String = "",
    val narrationVolume: Float = 1f,
    val musicVolume: Float = 1f,
    val subtitlesSrt: String = "",
    val scenes: List<Scene> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

class ProjectStore(context: Context) {
    private val prefs = context.getSharedPreferences("studio_projects", Context.MODE_PRIVATE)
    fun load(): List<VideoProject> {
        // Primary copy first; on any parse failure fall back to the backup
        // copy instead of returning empty (which the next save would persist).
        return try {
            parse(prefs.getString("projects", "[]"))
        } catch (_: Exception) {
            try {
                parse(prefs.getString("projects_backup", "[]"))
            } catch (_: Exception) { emptyList() }
        }
    }
    private fun parse(json: String?): List<VideoProject> {
        // Throws on corrupt JSON so load() can fall back to the backup copy.
        val arr = JSONArray(json ?: "[]")
        return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val s = o.getJSONArray("scenes")
                val scenes = (0 until s.length()).map { j ->
                    val x = s.getJSONObject(j)
                    Scene(
                        id = x.optString("id"), title = x.optString("title"),
                        duration = x.optInt("duration", 8), imagePrompt = x.optString("imagePrompt"),
                        videoPrompt = x.optString("videoPrompt"), notes = x.optString("notes"),
                        imageUri = x.optString("imageUri"), videoUri = x.optString("videoUri"),
                        preferredMedia = x.optString("preferredMedia", "video"),
                        status = x.optString("status", "قيد التخطيط")
                    )
                }
                VideoProject(
                    id = o.optString("id"), title = o.optString("title"),
                    platform = o.optString("platform"), style = o.optString("style"),
                    narration = o.optString("narration"),
                    narrationAudioUri = o.optString("narrationAudioUri"),
                    musicAudioUri = o.optString("musicAudioUri"),
                    narrationVolume = o.optDouble("narrationVolume", 1.0).toFloat().coerceIn(0f, 1f),
                    musicVolume = o.optDouble("musicVolume", 1.0).toFloat().coerceIn(0f, 1f),
                    subtitlesSrt = o.optString("subtitlesSrt"),
                    scenes = scenes, updatedAt = o.optLong("updatedAt")
                )
        }
    }
    fun save(projects: List<VideoProject>) {
        val arr = JSONArray()
        projects.forEach { p ->
            val scenes = JSONArray()
            p.scenes.forEach { s ->
                scenes.put(JSONObject().put("id", s.id).put("title", s.title)
                    .put("duration", s.duration).put("imagePrompt", s.imagePrompt)
                    .put("videoPrompt", s.videoPrompt).put("notes", s.notes)
                    .put("imageUri", s.imageUri).put("videoUri", s.videoUri)
                    .put("preferredMedia", s.preferredMedia)
                    .put("status", s.status))
            }
            arr.put(JSONObject().put("id", p.id).put("title", p.title)
                .put("platform", p.platform).put("style", p.style)
                .put("narration", p.narration)
                .put("narrationAudioUri", p.narrationAudioUri)
                .put("musicAudioUri", p.musicAudioUri)
                .put("narrationVolume", p.narrationVolume.toDouble())
                .put("musicVolume", p.musicVolume.toDouble())
                .put("subtitlesSrt", p.subtitlesSrt).put("scenes", scenes)
                .put("updatedAt", p.updatedAt))
        }
        val json = arr.toString()
        val editor = prefs.edit()
        val previous = prefs.getString("projects", null)
        if (!previous.isNullOrBlank() && previous != json) {
            editor.putString("projects_backup", previous)
        }
        editor.putString("projects", json).apply()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudioApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioApp() {
    val context = LocalContext.current
    val store = remember { ProjectStore(context) }
    var projects by remember { mutableStateOf(store.load()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var snackbar by remember { mutableStateOf("") }
    val selected = projects.firstOrNull { it.id == selectedId }

    fun persist(next: List<VideoProject>) {
        projects = next
        store.save(next)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val p = projects.firstOrNull { it.id == selectedId }
            if (p != null) {
                val json = projectToJson(p)
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                snackbar = "تم تصدير المشروع"
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF80CBC4),
        secondary = androidx.compose.ui.graphics.Color(0xFFFFCC80),
        background = androidx.compose.ui.graphics.Color(0xFF101820),
        surface = androidx.compose.ui.graphics.Color(0xFF1B2730)
    )) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (selected == null) "استوديو الفيديو العربي" else selected.title) },
                    navigationIcon = {
                        if (selected != null) IconButton(onClick = { selectedId = null }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "رجوع")
                        } else Icon(Icons.Default.Movie, contentDescription = null,
                            modifier = Modifier.padding(start = 16.dp))
                    },
                    actions = {
                        if (selected != null) IconButton(onClick = {
                            exportLauncher.launch("${selected.title.replace(" ", "_")}.json")
                        }) { Icon(Icons.Default.Download, contentDescription = "تصدير") }
                    }
                )
            },
            floatingActionButton = {
                if (selected == null) FloatingActionButton(onClick = { showNew = true }) {
                    Icon(Icons.Default.Add, contentDescription = "مشروع جديد")
                }
            },
            snackbarHost = { SnackbarHost(remember { SnackbarHostState() }) }
        ) { padding ->
            if (selected == null) {
                Dashboard(projects, padding,
                    onOpen = { selectedId = it },
                    onDelete = { id -> persist(projects.filterNot { it.id == id }) })
            } else {
                ProjectEditor(
                    project = selected,
                    modifier = Modifier.padding(padding),
                    onChange = { changed -> persist(projects.map { if (it.id == changed.id) changed.copy(updatedAt = System.currentTimeMillis()) else it }) },
                    onAddScene = {
                        val updated = selected.copy(scenes = selected.scenes + Scene(title = "مشهد ${selected.scenes.size + 1}"))
                        persist(projects.map { if (it.id == selected.id) updated else it })
                    },
                    onDeleteScene = { sceneId ->
                        val updated = selected.copy(scenes = selected.scenes.filterNot { it.id == sceneId })
                        persist(projects.map { if (it.id == selected.id) updated else it })
                    },
                    onMoveScene = { sceneId, direction ->
                        val current = selected.scenes.toMutableList()
                        val from = current.indexOfFirst { it.id == sceneId }
                        val to = from + direction
                        if (from >= 0 && to in current.indices) {
                            val item = current.removeAt(from)
                            current.add(to, item)
                            val updated = selected.copy(scenes = current)
                            persist(projects.map { if (it.id == selected.id) updated else it })
                        }
                    }
                )
            }
        }

        if (showNew) NewProjectDialog(
            onDismiss = { showNew = false },
            onCreate = { title, platform, style ->
                val p = VideoProject(title = title, platform = platform, style = style)
                persist(listOf(p) + projects)
                selectedId = p.id
                showNew = false
            }
        )
    }
}

@Composable
fun Dashboard(
    projects: List<VideoProject>, padding: PaddingValues,
    onOpen: (String) -> Unit, onDelete: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
        Text("مساحة إنتاجك", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("خطّط، اكتب، قسّم المشاهد، ثم صدّر ملفات الإنتاج.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        if (projects.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("لا توجد مشاريع بعد")
                    Text("اضغط + لإنشاء أول مشروع فيديو.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(projects, key = { it.id }) { p ->
                    Card(onClick = { onOpen(p.id) }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.title, fontWeight = FontWeight.Bold)
                                Text("${p.platform} • ${p.scenes.size} مشاهد • ${p.style}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDelete(p.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("YouTube 16:9") }
    var style by remember { mutableStateOf("سينمائي واقعي") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء مشروع فيديو") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("عنوان المشروع") }, singleLine = true)
                Text("المنصة")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = platform == "YouTube 16:9", onClick = { platform = "YouTube 16:9" }, label = { Text("YouTube 16:9") })
                    FilterChip(selected = platform == "Shorts 9:16", onClick = { platform = "Shorts 9:16" }, label = { Text("Shorts 9:16") })
                }
                OutlinedTextField(style, { style = it }, label = { Text("الأسلوب البصري") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { if (title.isNotBlank()) onCreate(title.trim(), platform, style) }) { Text("إنشاء") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@OptIn(UnstableApi::class)
@Composable
fun ProjectEditor(
    project: VideoProject, modifier: Modifier = Modifier,
    onChange: (VideoProject) -> Unit, onAddScene: () -> Unit,
    onDeleteScene: (String) -> Unit, onMoveScene: (String, Int) -> Unit
) {
    val context = LocalContext.current
    val narrationPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(project.copy(narrationAudioUri = uri.toString()))
        }
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(project.copy(musicAudioUri = uri.toString()))
        }
    }
    val srtExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        if (uri != null) context.contentResolver.openOutputStream(uri)?.use {
            it.write(project.subtitlesSrt.toByteArray(Charsets.UTF_8))
        }
    }
    var exportMessage by remember { mutableStateOf("") }
    var completedExportPath by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf<Int?>(null) }
    var activeTransformer by remember { mutableStateOf<Transformer?>(null) }
    var cancelRequested by remember { mutableStateOf(false) }
    var pendingValidation by remember { mutableStateOf<ExportValidation?>(null) }
    val mp4Exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri ->
        val sourcePath = completedExportPath
        if (uri != null && sourcePath != null) {
            runCatching {
                File(sourcePath).inputStream().use { input ->
                    context.contentResolver.openOutputStream(uri)?.use { output -> input.copyTo(output) }
                        ?: error("تعذر فتح ملف الحفظ")
                }
                File(sourcePath).delete()
            }.onSuccess { exportMessage = "تم حفظ الفيديو MP4 على الهاتف" }
             .onFailure { exportMessage = "فشل نسخ الفيديو: ${it.localizedMessage}" }
        }
        completedExportPath = null
    }
    fun beginExport() {
        exporting = true
        cancelRequested = false
        exportProgress = null
        exportMessage = "جارٍ تجهيز الفيديو..."
        activeTransformer = startLocalMp4Export(context, project,
            onStatus = { exportMessage = it },
            onProgress = { exportProgress = it },
            onComplete = { path ->
                exporting = false
                activeTransformer = null
                exportProgress = null
                completedExportPath = path
                mp4Exporter.launch("${project.title.replace(" ", "_")}.mp4")
            },
            onFailure = { message ->
                exporting = false
                activeTransformer = null
                exportProgress = null
                exportMessage = if (cancelRequested) "أُلغي إنتاج الفيديو" else "تعذر إنتاج الفيديو: $message"
            }
        )
        if (activeTransformer == null) exporting = false
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("إعدادات المشروع", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(project.title, { onChange(project.copy(title = it)) },
            label = { Text("اسم المشروع") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(project.style, { onChange(project.copy(style = it)) },
            label = { Text("الأسلوب البصري") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(project.narration, { onChange(project.copy(narration = it)) },
            label = { Text("نص التعليق الصوتي") }, modifier = Modifier.fillMaxWidth(),
            minLines = 4)
        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("إنتاج الفيديو محلياً", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val (outW, outH) = outputSizeForPlatform(project.platform)
                Text("سيتم دمج المشاهد بترتيبها، كل مشهد بمدته المحددة، بأبعاد إخراج ثابتة $outW×$outH، مع قصّ الصوت على مدة الفيديو وتكرار الموسيقى إن كانت أقصر، ثم إخراج MP4.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = {
                        val validation = validateExport(context, project)
                        when {
                            validation.blockers.isNotEmpty() ->
                                exportMessage = validation.blockers.joinToString("\n")
                            validation.warnings.isNotEmpty() -> pendingValidation = validation
                            else -> beginExport()
                        }
                    },
                    enabled = !exporting && project.scenes.any { it.imageUri.isNotBlank() || it.videoUri.isNotBlank() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (exporting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Default.Movie, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (exporting) "جارٍ الإنتاج..." else "إنتاج وتصدير MP4")
                }
                if (exporting) {
                    val progress = exportProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("تقدم الترميز: $progress٪", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedButton(
                        onClick = {
                            cancelRequested = true
                            exportMessage = "جارٍ إلغاء الإنتاج..."
                            activeTransformer?.cancel()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("إلغاء الإنتاج") }
                }
                if (exportMessage.isNotBlank()) Text(exportMessage, style = MaterialTheme.typography.bodySmall)
                Text("ملاحظة: لا توجد بعد حركة Ken Burns أو انتقالات أو حرق ترجمة؛ ستضاف في تحديثات لاحقة.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        pendingValidation?.let { validation ->
            AlertDialog(
                onDismissRequest = { pendingValidation = null },
                title = { Text("فحص ما قبل التصدير") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        validation.warnings.forEach { warning -> Text("• $warning") }
                        Text("يمكن المتابعة، وسيُتخطى ما لا يمكن قراءته.")
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        pendingValidation = null
                        beginExport()
                    }) { Text("متابعة التصدير") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingValidation = null }) { Text("إلغاء") }
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("ملفات الصوت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { narrationPicker.launch(arrayOf("audio/*")) }) {
                Text(if (project.narrationAudioUri.isBlank()) "اختيار التعليق الصوتي" else "تغيير التعليق الصوتي")
            }
            OutlinedButton(onClick = { musicPicker.launch(arrayOf("audio/*")) }) {
                Text(if (project.musicAudioUri.isBlank()) "اختيار الموسيقى" else "تغيير الموسيقى")
            }
        }
        if (project.narrationAudioUri.isNotBlank()) Text("تم إرفاق ملف التعليق الصوتي", color = MaterialTheme.colorScheme.primary)
        if (project.musicAudioUri.isNotBlank()) Text("تم إرفاق ملف الموسيقى", color = MaterialTheme.colorScheme.primary)
        Text("مستوى صوت الراوي: ${(project.narrationVolume * 100).toInt()}٪",
            style = MaterialTheme.typography.bodySmall)
        Slider(
            value = project.narrationVolume,
            onValueChange = { onChange(project.copy(narrationVolume = it)) },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth()
        )
        Text("مستوى صوت الموسيقى: ${(project.musicVolume * 100).toInt()}٪",
            style = MaterialTheme.typography.bodySmall)
        Slider(
            value = project.musicVolume,
            onValueChange = { onChange(project.copy(musicVolume = it)) },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        Text("الترجمة العربية بصيغة SRT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(project.subtitlesSrt, { onChange(project.copy(subtitlesSrt = it)) },
            label = { Text("الصق محتوى ملف الترجمة هنا") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
        OutlinedButton(
            onClick = { srtExporter.launch("${project.title.replace(" ", "_")}.srt") },
            enabled = project.subtitlesSrt.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("تصدير ملف الترجمة SRT") }
        Spacer(Modifier.height(18.dp))
        val totalSeconds = project.scenes.sumOf { it.duration }
        val readyCount = project.scenes.count { it.imageUri.isNotBlank() || it.videoUri.isNotBlank() }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الخط الزمني", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column {
                        Text("المدة الإجمالية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatDuration(totalSeconds), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("المشاهد", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${project.scenes.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("وسائط مرفقة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$readyCount / ${project.scenes.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                if (project.scenes.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { readyCount.toFloat() / project.scenes.size.toFloat() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("رتّب المشاهد من الأسفل، ثم صدّر ملف المشروع لاستخدامه في مرحلة التجميع.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("المشاهد (${project.scenes.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            FilledTonalButton(onClick = onAddScene) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("إضافة مشهد")
            }
        }
        Spacer(Modifier.height(10.dp))
        project.scenes.forEachIndexed { index, scene ->
            SceneCard(index + 1, scene,
                canMoveUp = index > 0,
                canMoveDown = index < project.scenes.lastIndex,
                onMoveUp = { onMoveScene(scene.id, -1) },
                onMoveDown = { onMoveScene(scene.id, 1) },
                onChange = { changed ->
                    onChange(project.copy(scenes = project.scenes.map { if (it.id == changed.id) changed else it }))
                },
                onDelete = { onDeleteScene(scene.id) })
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun SceneCard(
    index: Int, scene: Scene,
    canMoveUp: Boolean, canMoveDown: Boolean,
    onMoveUp: () -> Unit, onMoveDown: () -> Unit,
    onChange: (Scene) -> Unit, onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(scene.copy(imageUri = uri.toString()))
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(scene.copy(videoUri = uri.toString()))
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("المشهد $index", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "تحريك للأعلى")
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "تحريك للأسفل")
                }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "طيّ" else "فتح") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "حذف المشهد") }
            }
            if (expanded) {
                OutlinedTextField(scene.title, { onChange(scene.copy(title = it)) },
                    label = { Text("عنوان المشهد") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(scene.duration.toString(), {
                    onChange(scene.copy(duration = it.toIntOrNull()?.coerceIn(1, 600) ?: scene.duration))
                }, label = { Text("المدة بالثواني") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(scene.imagePrompt, { onChange(scene.copy(imagePrompt = it)) },
                    label = { Text("برومبت الصورة") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(scene.videoPrompt, { onChange(scene.copy(videoPrompt = it)) },
                    label = { Text("برومبت تحريك المشهد") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(scene.notes, { onChange(scene.copy(notes = it)) },
                    label = { Text("ملاحظات الإنتاج") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Text("الوسائط المرتبطة", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) {
                        Text(if (scene.imageUri.isBlank()) "إرفاق صورة" else "تغيير الصورة")
                    }
                    OutlinedButton(onClick = { videoPicker.launch(arrayOf("video/*")) }) {
                        Text(if (scene.videoUri.isBlank()) "إرفاق فيديو" else "تغيير الفيديو")
                    }
                }
                if (scene.imageUri.isNotBlank()) Text("الصورة مرفقة", color = MaterialTheme.colorScheme.primary)
                if (scene.videoUri.isNotBlank()) Text("الفيديو مرفق", color = MaterialTheme.colorScheme.primary)
                if (scene.imageUri.isNotBlank() && scene.videoUri.isNotBlank()) {
                    Text("المشهد فيه صورة وفيديو؛ اختر ما يُستخدم في التصدير:",
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = scene.preferredMedia == "video",
                            onClick = { onChange(scene.copy(preferredMedia = "video")) },
                            label = { Text("استخدام الفيديو") }
                        )
                        FilterChip(
                            selected = scene.preferredMedia == "image",
                            onClick = { onChange(scene.copy(preferredMedia = "image")) },
                            label = { Text("استخدام الصورة") }
                        )
                    }
                }
                OutlinedTextField(scene.status, { onChange(scene.copy(status = it)) },
                    label = { Text("حالة المشهد (مثلاً: جاهز / قيد التنفيذ / مكتمل)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    }
}

fun outputSizeForPlatform(platform: String): Pair<Int, Int> =
    if (platform.contains("9:16")) 1080 to 1920 else 1920 to 1080

fun uriReadable(context: Context, uriString: String): Boolean {
    if (uriString.isBlank()) return false
    return try {
        context.contentResolver.openInputStream(Uri.parse(uriString))?.use { true } ?: false
    } catch (_: Exception) { false }
}

/** Which attached medium export will use for this scene: "video", "image", or null. */
fun sceneMediaChoice(context: Context, scene: Scene): String? {
    val preferred = if (scene.preferredMedia == "image") "image" else "video"
    val other = if (preferred == "video") "image" else "video"
    fun uriOf(kind: String) = if (kind == "video") scene.videoUri else scene.imageUri
    return when {
        uriReadable(context, uriOf(preferred)) -> preferred
        uriReadable(context, uriOf(other)) -> other
        else -> null
    }
}

data class ExportValidation(val blockers: List<String>, val warnings: List<String>)

fun validateExport(context: Context, project: VideoProject): ExportValidation {
    val blockers = mutableListOf<String>()
    val warnings = mutableListOf<String>()
    if (project.scenes.isEmpty()) {
        blockers += "لا توجد مشاهد في المشروع؛ أضف مشهدًا واحدًا على الأقل."
        return ExportValidation(blockers, warnings)
    }
    var usable = 0
    project.scenes.forEachIndexed { index, scene ->
        val label = "المشهد ${index + 1} (${scene.title})"
        if (scene.imageUri.isBlank() && scene.videoUri.isBlank()) {
            warnings += "$label بلا صورة أو فيديو، وسيُتخطى في التصدير."
        } else {
            val choice = sceneMediaChoice(context, scene)
            if (choice == null) {
                warnings += "$label: تعذّرت قراءة الوسائط المرفقة (ملف مفقود أو صلاحية منتهية)، وسيُتخطى."
            } else {
                usable++
                val preferred = if (scene.preferredMedia == "image") "image" else "video"
                if (choice != preferred) {
                    warnings += "$label: تعذّرت قراءة الوسيط المختار، وسيُستخدم البديل المرفق بدلًا منه."
                }
            }
        }
    }
    if (usable == 0) {
        blockers += "لا يوجد أي مشهد بوسائط قابلة للقراءة؛ أرفق صورة أو فيديو صالحًا واحدًا على الأقل."
    }
    if (project.narrationAudioUri.isNotBlank() && !uriReadable(context, project.narrationAudioUri)) {
        warnings += "تعذّرت قراءة ملف التعليق الصوتي، وسيُتخطى في التصدير."
    }
    if (project.musicAudioUri.isNotBlank() && !uriReadable(context, project.musicAudioUri)) {
        warnings += "تعذّرت قراءة ملف الموسيقى، وسيُتخطى في التصدير."
    }
    if (project.narrationAudioUri.isBlank() && project.musicAudioUri.isBlank()) {
        warnings += "لا يوجد تعليق صوتي ولا موسيقى؛ سيخرج الفيديو صامتًا."
    }
    return ExportValidation(blockers, warnings)
}

@OptIn(UnstableApi::class)
private fun volumeEffects(volume: Float): Effects {
    if (volume >= 0.999f) return Effects(emptyList(), emptyList())
    val processor = ChannelMixingAudioProcessor()
    processor.putChannelMixingMatrix(
        ChannelMixingMatrix.createForConstantGain(1, 1).scaleBy(volume)
    )
    processor.putChannelMixingMatrix(
        ChannelMixingMatrix.createForConstantGain(2, 2).scaleBy(volume)
    )
    return Effects(listOf(processor), emptyList())
}

@OptIn(UnstableApi::class)
fun startLocalMp4Export(
    context: Context,
    project: VideoProject,
    onStatus: (String) -> Unit,
    onProgress: (Int) -> Unit,
    onComplete: (String) -> Unit,
    onFailure: (String) -> Unit
): Transformer? {
    return try {
        val usableScenes = project.scenes.mapNotNull { scene ->
            sceneMediaChoice(context, scene)?.let { choice -> scene to choice }
        }
        if (usableScenes.isEmpty()) {
            onFailure("أرفق صورة أو فيديو قابلًا للقراءة واحدًا على الأقل.")
            return null
        }
        val totalDurationMs = usableScenes.sumOf { (scene, _) ->
            scene.duration.coerceIn(1, 600) * 1000L
        }

        val videoItems = usableScenes.map { (scene, choice) ->
            val durationMs = scene.duration.coerceIn(1, 600) * 1000L
            if (choice == "video") {
                val item = MediaItem.Builder()
                    .setUri(Uri.parse(scene.videoUri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setEndPositionMs(durationMs)
                            .build()
                    )
                    .build()
                EditedMediaItem.Builder(item).setFrameRate(30).build()
            } else {
                val item = MediaItem.Builder()
                    .setUri(Uri.parse(scene.imageUri))
                    .setImageDurationMs(durationMs)
                    .build()
                EditedMediaItem.Builder(item).setFrameRate(30).build()
            }
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences += EditedMediaItemSequence.withVideoFrom(videoItems)

        fun audioItem(uriString: String, volume: Float): EditedMediaItem {
            val item = MediaItem.Builder()
                .setUri(Uri.parse(uriString))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setEndPositionMs(totalDurationMs)
                        .build()
                )
                .build()
            return EditedMediaItem.Builder(item)
                .setEffects(volumeEffects(volume))
                .build()
        }

        if (uriReadable(context, project.narrationAudioUri)) {
            sequences += EditedMediaItemSequence.withAudioFrom(
                listOf(audioItem(project.narrationAudioUri, project.narrationVolume))
            )
        }
        if (uriReadable(context, project.musicAudioUri)) {
            // Looping: repeats until the longest non-looping sequence (the
            // video) ends; clipping caps a longer track at the video length.
            sequences += EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                .addItem(audioItem(project.musicAudioUri, project.musicVolume))
                .setIsLooping(true)
                .build()
        }

        val (outWidth, outHeight) = outputSizeForPlatform(project.platform)
        val composition = Composition.Builder(sequences)
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(
                        Presentation.createForWidthAndHeight(
                            outWidth, outHeight,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    )
                )
            )
            .build()
        val output = File(context.cacheDir, "arabic_video_${System.currentTimeMillis()}.mp4")
        onStatus("بدأ ترميز الفيديو على الهاتف بأبعاد $outWidth×$outHeight...")
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    finished = true
                    onProgress(100)
                    onStatus("اكتمل الترميز، جارٍ تجهيز ملف الحفظ...")
                    onComplete(output.absolutePath)
                }
                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    finished = true
                    output.delete()
                    onFailure(exportException.localizedMessage ?: "خطأ غير معروف أثناء الترميز")
                }
            })
            .build()
        transformer.start(composition, output.absolutePath)
        val progressHolder = ProgressHolder()
        val poll = object : Runnable {
            override fun run() {
                if (finished) return
                try {
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress)
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        handler.postDelayed(this, 500)
                    }
                } catch (_: Exception) {
                    // Progress is best-effort; completion arrives via listener.
                }
            }
        }
        handler.postDelayed(poll, 500)
        transformer
    } catch (e: Exception) {
        onFailure(e.localizedMessage ?: "حدث خطأ أثناء إعداد التصدير")
        null
    }
}

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return if (hours > 0) String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, secs)
    else String.format(Locale.US, "%02d:%02d", minutes, secs)
}

fun projectToJson(p: VideoProject): String {
    val scenes = JSONArray()
    p.scenes.forEach { s ->
        scenes.put(JSONObject().put("title", s.title).put("duration_seconds", s.duration)
            .put("image_prompt", s.imagePrompt).put("video_prompt", s.videoPrompt).put("notes", s.notes)
            .put("image_uri", s.imageUri).put("video_uri", s.videoUri)
            .put("preferred_media", s.preferredMedia).put("status", s.status))
    }
    return JSONObject().put("title", p.title).put("platform", p.platform)
        .put("visual_style", p.style).put("narration", p.narration)
        .put("narration_audio_uri", p.narrationAudioUri)
        .put("music_audio_uri", p.musicAudioUri)
        .put("narration_volume", p.narrationVolume.toDouble())
        .put("music_volume", p.musicVolume.toDouble())
        .put("subtitles_srt", p.subtitlesSrt)
        .put("scenes", scenes).toString(2)
}
