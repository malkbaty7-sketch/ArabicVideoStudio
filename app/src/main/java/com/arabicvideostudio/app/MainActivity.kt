package com.arabicvideostudio.app

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaPlayer
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.text.Spannable
import android.text.SpannableString
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.widget.MediaController
import android.widget.VideoView
import android.view.WindowManager
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.OverlaySettings
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------------------
// Data model. New fields always have defaults so projects saved by older
// versions keep loading (opt* parsing below).
// ---------------------------------------------------------------------------

fun serializeProjects(projects: List<VideoProject>): String {
    val arr = JSONArray()
    projects.forEach { p ->
        val scenes = JSONArray()
        p.scenes.forEach { s ->
            scenes.put(JSONObject().put("id", s.id).put("title", s.title)
                .put("duration", s.duration).put("imagePrompt", s.imagePrompt)
                .put("videoPrompt", s.videoPrompt).put("notes", s.notes)
                .put("imageUri", s.imageUri).put("videoUri", s.videoUri)
                .put("preferredMedia", s.preferredMedia)
                .put("motion", s.motion).put("transition", s.transition)
                .put("brightness", s.brightness.toDouble())
                .put("contrast", s.contrast.toDouble())
                .put("saturation", s.saturation.toDouble())
                .put("trimStartSec", s.trimStartSec.toDouble())
                .put("videoVolume", s.videoVolume.toDouble())
                .put("muteVideoAudio", s.muteVideoAudio)
                .put("focusX", s.focusX.toDouble())
                .put("focusY", s.focusY.toDouble())
                .put("status", s.status).put("colorLabel", s.colorLabel)
                .put("locked", s.locked)
                .put("voiceText", s.voiceText)
                .put("voicePreset", s.voicePreset)
                .put("genState", s.genState)
                .put("genPlatform", s.genPlatform)
                .put("genSentAt", s.genSentAt)
                .put("needsCharacter", s.needsCharacter)
                .put("refCharacterUri", s.refCharacterUri)
                .put("refPlaceUri", s.refPlaceUri)
                .put("refStyleUri", s.refStyleUri)
                .put("genSeed", s.genSeed).put("genModel", s.genModel)
                .put("genAspect", s.genAspect)
                .put("genDurationSec", s.genDurationSec)
                .put("clipQualityJson", s.clipQualityJson)
                .put("clipHistoryJson", s.clipHistoryJson)
                .put("regenReasonKind", s.regenReasonKind)
                .put("regenReason", s.regenReason)
                .put("motionEasing", s.motionEasing)
                .put("motionIntensity", s.motionIntensity.toDouble())
                .put("motionSpeed", s.motionSpeed.toDouble())
                .put("motionParallax", s.motionParallax.toDouble())
                .put("motionHandheld", s.motionHandheld.toDouble())
                .put("motionAtmosphere", s.motionAtmosphere))
        }
        arr.put(JSONObject().put("id", p.id).put("title", p.title)
            .put("platform", p.platform).put("style", p.style)
            .put("narration", p.narration)
            .put("narrationAudioUri", p.narrationAudioUri)
            .put("musicAudioUri", p.musicAudioUri)
            .put("narrationVolume", p.narrationVolume.toDouble())
            .put("musicVolume", p.musicVolume.toDouble())
            .put("narrationOffsetSec", p.narrationOffsetSec)
            .put("musicOffsetSec", p.musicOffsetSec)
            .put("ducking", p.ducking)
            .put("subtitlesSrt", p.subtitlesSrt)
            .put("subtitleBurnIn", p.subtitleBurnIn)
            .put("karaokeHighlight", p.karaokeHighlight)
            .put("subtitleScale", p.subtitleScale.toDouble())
            .put("subtitleColor", p.subtitleColor)
            .put("subtitleBackground", p.subtitleBackground)
            .put("resolution", p.resolution).put("fps", p.fps)
            .put("bitrateMbps", p.bitrateMbps).put("frameLayout", p.frameLayout)
            .put("narrationFadeInSec", p.narrationFadeInSec.toDouble())
            .put("narrationFadeOutSec", p.narrationFadeOutSec.toDouble())
            .put("musicFadeInSec", p.musicFadeInSec.toDouble())
            .put("musicFadeOutSec", p.musicFadeOutSec.toDouble())
            .put("watermarkUri", p.watermarkUri)
            .put("watermarkPosition", p.watermarkPosition)
            .put("watermarkOpacity", p.watermarkOpacity.toDouble())
            .put("watermarkScale", p.watermarkScale.toDouble())
            .put("aiEndpoint", p.aiEndpoint).put("aiModel", p.aiModel)
            .put("aiKey", "") // 4.3: never export keys
            .put("scenes", scenes).put("updatedAt", p.updatedAt)
            .put("tags", p.tags).put("archived", p.archived)
            .put("transitionDurationSec", p.transitionDurationSec.toDouble())
            .put("musicTrimStartSec", p.musicTrimStartSec)
            .put("musicTrimEndSec", p.musicTrimEndSec)
            .put("musicIntroLevelPercent", p.musicIntroLevelPercent)
            .put("musicOutroLevelPercent", p.musicOutroLevelPercent)
            .put("subtitlePosition", p.subtitlePosition)
            .put("filenameTemplate", p.filenameTemplate)
            .put("characterName", p.characterName)
            .put("characterAppearance", p.characterAppearance)
            .put("characterClothing", p.characterClothing)
            .put("characterVoiceNotes", p.characterVoiceNotes)
            .put("renderMode", p.renderMode)
            .put("audioBitrateKbps", p.audioBitrateKbps)
            .put("fadeCurve", p.fadeCurve)
            .put("duckingLevelPercent", p.duckingLevelPercent)
            .put("narrationTrimStartSec", p.narrationTrimStartSec.toDouble())
            .put("narrationTrimEndSec", p.narrationTrimEndSec.toDouble())
            .put("voicePreset", p.voicePreset).put("voiceName", p.voiceName)
            .put("voicePitch", p.voicePitch.toDouble())
            .put("voiceRate", p.voiceRate.toDouble())
            .put("voiceEq", p.voiceEq)
            .put("voiceEcho", p.voiceEcho.toDouble())
            .put("voiceReverb", p.voiceReverb.toDouble())
            .put("voiceGate", p.voiceGate)
            .put("voiceCompress", p.voiceCompress)
            .put("voiceDeEss", p.voiceDeEss)
            .put("voiceSegmentsJson", p.voiceSegmentsJson)
            .put("characterRefUrisJson", p.characterRefUrisJson)
            .put("styleLock", p.styleLock)
            .put("colorPalette", p.colorPalette)
            .put("eraEnvironment", p.eraEnvironment)
            .put("forbiddenElements", p.forbiddenElements)
            .put("projectSeed", p.projectSeed)
            .put("genModelDefault", p.genModelDefault)
            .put("genHistoryJson", p.genHistoryJson)
            .put("genCostPerAttempt", p.genCostPerAttempt)
            .put("genCostCurrency", p.genCostCurrency)
            .put("genPlatformCostsJson", p.genPlatformCostsJson)
            .put("recipeKind", p.recipeKind)
            .put("introCardEnabled", p.introCardEnabled)
            .put("introCardSeconds", p.introCardSeconds.toDouble())
            .put("outroCardEnabled", p.outroCardEnabled)
            .put("outroCardSeconds", p.outroCardSeconds.toDouble())
            .put("outroCtaText", p.outroCtaText)
            .put("brandText", p.brandText)
            .put("colorGrade", p.colorGrade)
            .put("sfxStyle", p.sfxStyle)
            .put("sfxVolumePercent", p.sfxVolumePercent)
            .put("autoLoudness", p.autoLoudness)
            .put("loudnessTargetLufs", p.loudnessTargetLufs.toDouble()))
    }
    return arr.toString()
}

fun parseProjects(json: String?): List<VideoProject> {
    // Throws on corrupt JSON so callers can fall back to a backup copy.
    val arr = JSONArray(json ?: "[]")
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val s = o.optJSONArray("scenes") ?: JSONArray()
        val scenes = (0 until s.length()).map { j ->
            val x = s.getJSONObject(j)
            Scene(
                id = x.optString("id").ifBlank { UUID.randomUUID().toString() },
                title = x.optString("title"),
                duration = x.optInt("duration", 8),
                imagePrompt = x.optString("imagePrompt"),
                videoPrompt = x.optString("videoPrompt"),
                notes = x.optString("notes"),
                imageUri = x.optString("imageUri"),
                videoUri = x.optString("videoUri"),
                preferredMedia = x.optString("preferredMedia", "video"),
                motion = x.optString("motion", "none"),
                transition = x.optString("transition", "cut"),
                brightness = x.optDouble("brightness", 0.0).toFloat().coerceIn(-1f, 1f),
                contrast = x.optDouble("contrast", 1.0).toFloat().coerceIn(0f, 2f),
                saturation = x.optDouble("saturation", 1.0).toFloat().coerceIn(0f, 2f),
                trimStartSec = x.optDouble("trimStartSec", 0.0).toFloat().coerceIn(0f, 3600f),
                videoVolume = x.optDouble("videoVolume", 1.0).toFloat().coerceIn(0f, 1f),
                muteVideoAudio = x.optBoolean("muteVideoAudio", false),
                focusX = x.optDouble("focusX", 0.5).toFloat().coerceIn(0f, 1f),
                focusY = x.optDouble("focusY", 0.5).toFloat().coerceIn(0f, 1f),
                status = x.optString("status", "قيد التخطيط"),
                colorLabel = x.optString("colorLabel", "none"),
                locked = x.optBoolean("locked", false),
                voiceText = x.optString("voiceText"),
                voicePreset = x.optString("voicePreset"),
                genState = x.optString("genState"),
                genPlatform = x.optString("genPlatform"),
                genSentAt = x.optLong("genSentAt", 0L),
                needsCharacter = x.optBoolean("needsCharacter", false),
                refCharacterUri = x.optString("refCharacterUri"),
                refPlaceUri = x.optString("refPlaceUri"),
                refStyleUri = x.optString("refStyleUri"),
                genSeed = x.optString("genSeed"),
                genModel = x.optString("genModel"),
                genAspect = x.optString("genAspect"),
                genDurationSec = x.optInt("genDurationSec", 0).coerceIn(0, 600),
                clipQualityJson = x.optString("clipQualityJson"),
                clipHistoryJson = x.optString("clipHistoryJson"),
                regenReasonKind = x.optString("regenReasonKind"),
                regenReason = x.optString("regenReason"),
                motionEasing = normalizeMotionEasing(
                    x.optString("motionEasing", "linear")),
                motionIntensity = x.optDouble("motionIntensity", 1.0)
                    .toFloat().coerceIn(0f, 2.5f),
                motionSpeed = x.optDouble("motionSpeed", 1.0)
                    .toFloat().coerceIn(0.25f, 2.5f),
                motionParallax = x.optDouble("motionParallax", 0.0)
                    .toFloat().coerceIn(0f, 1f),
                motionHandheld = x.optDouble("motionHandheld", 0.0)
                    .toFloat().coerceIn(0f, 1f),
                motionAtmosphere = normalizeMotionAtmosphere(
                    x.optString("motionAtmosphere", "none"))
            )
        }
        VideoProject(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            title = o.optString("title"),
            platform = o.optString("platform", "YouTube 16:9"),
            style = o.optString("style", "سينمائي واقعي"),
            narration = o.optString("narration"),
            narrationAudioUri = o.optString("narrationAudioUri"),
            musicAudioUri = o.optString("musicAudioUri"),
            narrationVolume = o.optDouble("narrationVolume", 1.0).toFloat().coerceIn(0f, 1.5f),
            musicVolume = o.optDouble("musicVolume", 1.0).toFloat().coerceIn(0f, 1.5f),
            narrationOffsetSec = o.optInt("narrationOffsetSec", 0).coerceIn(0, 600),
            musicOffsetSec = o.optInt("musicOffsetSec", 0).coerceIn(0, 600),
            ducking = o.optBoolean("ducking", false),
            subtitlesSrt = o.optString("subtitlesSrt"),
            subtitleBurnIn = o.optBoolean("subtitleBurnIn", false),
            karaokeHighlight = o.optBoolean("karaokeHighlight", false),
            subtitleScale = o.optDouble("subtitleScale", 1.0).toFloat().coerceIn(0.5f, 2f),
            subtitleColor = o.optString("subtitleColor", "white"),
            subtitleBackground = o.optBoolean("subtitleBackground", true),
            resolution = o.optString("resolution", "1080"),
            fps = o.optInt("fps", 30).coerceIn(1, 60),
            bitrateMbps = o.optInt("bitrateMbps", 0).coerceIn(0, 50),
            frameLayout = o.optString("frameLayout", "crop"),
            narrationFadeInSec = o.optDouble("narrationFadeInSec", 0.0).toFloat().coerceIn(0f, 10f),
            narrationFadeOutSec = o.optDouble("narrationFadeOutSec", 0.0).toFloat().coerceIn(0f, 10f),
            musicFadeInSec = o.optDouble("musicFadeInSec", 0.0).toFloat().coerceIn(0f, 10f),
            musicFadeOutSec = o.optDouble("musicFadeOutSec", 2.0).toFloat().coerceIn(0f, 10f),
            watermarkUri = o.optString("watermarkUri"),
            watermarkPosition = o.optString("watermarkPosition", "bottom_end"),
            watermarkOpacity = o.optDouble("watermarkOpacity", 0.85).toFloat().coerceIn(0f, 1f),
            watermarkScale = o.optDouble("watermarkScale", 0.22).toFloat().coerceIn(0.05f, 0.8f),
            aiEndpoint = o.optString("aiEndpoint"),
            aiModel = o.optString("aiModel"),
            aiKey = o.optString("aiKey"),
            scenes = scenes,
            updatedAt = o.optLong("updatedAt"),
            tags = o.optString("tags"),
            archived = o.optBoolean("archived", false),
            transitionDurationSec = o.optDouble("transitionDurationSec", 0.6)
                .toFloat().coerceIn(0.2f, 1.5f),
            musicTrimStartSec = o.optInt("musicTrimStartSec", 0)
                .coerceIn(0, 3600),
            musicTrimEndSec = o.optInt("musicTrimEndSec", 0)
                .coerceIn(0, 3600),
            musicIntroLevelPercent = o.optInt("musicIntroLevelPercent", 100)
                .coerceIn(0, 100),
            musicOutroLevelPercent = o.optInt("musicOutroLevelPercent", 100)
                .coerceIn(0, 100),
            subtitlePosition = o.optString("subtitlePosition", "bottom"),
            filenameTemplate = o.optString("filenameTemplate", "project_date"),
            characterName = o.optString("characterName"),
            characterAppearance = o.optString("characterAppearance"),
            characterClothing = o.optString("characterClothing"),
            characterVoiceNotes = o.optString("characterVoiceNotes"),
            renderMode = o.optString("renderMode", "balanced"),
            audioBitrateKbps = o.optInt("audioBitrateKbps", 128)
                .coerceIn(32, 320),
            fadeCurve = o.optString("fadeCurve", "smooth"),
            duckingLevelPercent = o.optInt("duckingLevelPercent", 35)
                .coerceIn(0, 100),
            narrationTrimStartSec = o.optDouble(
                "narrationTrimStartSec", 0.0).toFloat().coerceIn(0f, 3600f),
            narrationTrimEndSec = o.optDouble(
                "narrationTrimEndSec", 0.0).toFloat().coerceIn(0f, 3600f),
            voicePreset = o.optString("voicePreset", "documentary"),
            voiceName = o.optString("voiceName"),
            voicePitch = o.optDouble("voicePitch", 0.82).toFloat()
                .coerceIn(0.5f, 2f),
            voiceRate = o.optDouble("voiceRate", 0.92).toFloat()
                .coerceIn(0.5f, 2f),
            voiceEq = o.optString("voiceEq", "cinematic"),
            voiceEcho = o.optDouble("voiceEcho", 0.0).toFloat()
                .coerceIn(0f, 0.7f),
            voiceReverb = o.optDouble("voiceReverb", 0.18).toFloat()
                .coerceIn(0f, 0.8f),
            voiceGate = o.optBoolean("voiceGate", true),
            voiceCompress = o.optBoolean("voiceCompress", true),
            voiceDeEss = o.optBoolean("voiceDeEss", false),
            voiceSegmentsJson = o.optString("voiceSegmentsJson"),
            characterRefUrisJson = o.optString("characterRefUrisJson"),
            styleLock = o.optString("styleLock"),
            colorPalette = o.optString("colorPalette"),
            eraEnvironment = o.optString("eraEnvironment"),
            forbiddenElements = o.optString("forbiddenElements"),
            projectSeed = o.optString("projectSeed"),
            genModelDefault = o.optString("genModelDefault"),
            genHistoryJson = o.optString("genHistoryJson"),
            genCostPerAttempt = o.optDouble("genCostPerAttempt", 0.0)
                .coerceIn(0.0, 1_000_000.0),
            genCostCurrency = o.optString("genCostCurrency", "USD")
                .ifBlank { "USD" },
            genPlatformCostsJson = o.optString("genPlatformCostsJson"),
            recipeKind = o.optString("recipeKind"),
            introCardEnabled = o.optBoolean("introCardEnabled", false),
            introCardSeconds = o.optDouble("introCardSeconds", 2.0)
                .toFloat().coerceIn(1f, 8f),
            outroCardEnabled = o.optBoolean("outroCardEnabled", false),
            outroCardSeconds = o.optDouble("outroCardSeconds", 3.0)
                .toFloat().coerceIn(1f, 10f),
            outroCtaText = o.optString("outroCtaText", ""),
            brandText = o.optString("brandText", ""),
            colorGrade = o.optString("colorGrade", "none"),
            sfxStyle = o.optString("sfxStyle", "none"),
            sfxVolumePercent = o.optInt("sfxVolumePercent", 55)
                .coerceIn(0, 100),
            autoLoudness = o.optBoolean("autoLoudness", false),
            loudnessTargetLufs = o.optDouble("loudnessTargetLufs", -14.0)
                .toFloat().coerceIn(-23f, -9f)
        )
    }
}

/**
 * 2.0 atomic write: write to a temp file in the same directory, fsync-ish
 * close, keep the previous file as .bak, then rename over the target.
 * A crash mid-write can never leave a half-written main file.
 */
fun atomicWriteText(target: File, text: String): Boolean {
    val dir = target.parentFile ?: return false
    if (!dir.exists()) dir.mkdirs()
    val tmp = File(dir, target.name + ".tmp")
    return try {
        tmp.writeText(text, Charsets.UTF_8)
        if (target.exists()) {
            val bak = File(dir, target.name + ".bak")
            runCatching { target.copyTo(bak, overwrite = true) }
        }
        if (!tmp.renameTo(target)) {
            // Some filesystems refuse rename-over; fall back to copy+delete.
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        true
    } catch (_: Exception) {
        runCatching { tmp.delete() }
        false
    }
}

/** Integrity check for a serialized projects payload (pure, unit-tested):
 *  parses, project ids unique/non-blank, scene ids unique per project,
 *  durations sane. Returns Arabic problems; empty = healthy. */
fun projectsIntegrityProblems(json: String?): List<String> {
    val problems = mutableListOf<String>()
    val projects = try {
        parseProjects(json)
    } catch (_: Exception) {
        return listOf(tr("ملف المشاريع تالف ولا يمكن قراءته", "The projects file is corrupt and cannot be read"))
    }
    val ids = projects.map { it.id }
    if (ids.any { it.isBlank() }) problems += tr("مشروع بلا معرّف", "A project without an id")
    if (ids.distinct().size != ids.size) problems += tr("معرّفات مشاريع مكررة", "Duplicate project ids")
    projects.forEach { project ->
        val sceneIds = project.scenes.map { it.id }
        if (sceneIds.distinct().size != sceneIds.size)
            problems += tr("مشاهد مكررة المعرّف في «${project.title}»", "Duplicate scene ids in '${project.title}'")
        if (project.scenes.any { it.duration !in 1..600 })
            problems += tr("مدة مشهد غير صالحة في «${project.title}»", "Invalid scene duration in '${project.title}'")
    }
    return problems
}

class ProjectStore(context: Context) {
    private val prefs = context.getSharedPreferences("studio_projects", Context.MODE_PRIVATE)
    private val mainFile = File(context.filesDir, "projects.json")
    private val backupFile = File(context.filesDir, "projects.json.bak")
    // Single background thread serializes + writes (1.2), now atomically (2.0).
    private val writer = Executors.newSingleThreadExecutor()
    @Volatile private var lastSavedJson: String? = null

    var restoredFromBackup: Boolean = false
        private set

    fun load(): List<VideoProject> = runCatching { loadInternal() }
        .getOrDefault(emptyList())

    private fun loadInternal(): List<VideoProject> {
        // 2.0: file first (atomic), then .bak, then legacy SharedPreferences
        // copies from <=1.5 so existing installs migrate without data loss.
        // 4.3: one parse per candidate (was two) + a size cap so a
        // corrupt/huge file can never ANR/OOM the first composition.
        fun readCapped(file: File): String? = runCatching {
            if (file.exists() && file.length() in 1..33_554_432L)
                file.readText(Charsets.UTF_8) else null }.getOrNull()
        val candidates = listOf(
            readCapped(mainFile), readCapped(backupFile),
            prefs.getString("projects", null),
            prefs.getString("projects_backup", null))
        candidates.forEachIndexed { index, json ->
            if (json.isNullOrBlank() || json.length > 33_554_432)
                return@forEachIndexed
            val parsed = runCatching { parseProjects(json) }
                .getOrNull() ?: return@forEachIndexed
            val ids = parsed.map { it.id }
            val sound = ids.none { it.isBlank() } &&
                ids.distinct().size == ids.size &&
                parsed.all { p ->
                    p.scenes.map { it.id }.distinct().size ==
                        p.scenes.size &&
                    p.scenes.all { it.duration in 1..600 } }
            if (sound) {
                lastSavedJson = json
                if (index > 0 && parsed.isNotEmpty())
                    restoredFromBackup = true
                return parsed
            }
        }
        return emptyList()
    }

    fun save(projects: List<VideoProject>) {
        val snapshot = projects
        // 4.1: a background write failure must never kill the process.
        runCatching { writer.execute { runCatching { saveInternal(snapshot) } } }
    }

    private fun saveInternal(snapshot: List<VideoProject>) {
            val json = timed("حفظ المشاريع") { serializeProjects(snapshot) }
            if (!shouldSaveProjects(lastSavedJson, json)) return
            if (projectsIntegrityProblems(json).isNotEmpty()) return
            val ok = atomicWriteText(mainFile, json)
            // Mirror into SharedPreferences too: extra recovery copy and
            // downgrade compatibility with <=1.5 builds.
            val editor = prefs.edit()
            val previous = prefs.getString("projects", null)
            if (!previous.isNullOrBlank() && previous != json) {
                editor.putString("projects_backup", previous)
            }
            editor.putString("projects", json).apply()
            if (ok) lastSavedJson = json
    }
}

// ---------------------------------------------------------------------------
// Pure logic (unit-tested)
// ---------------------------------------------------------------------------

fun splitScene(scene: Scene): Pair<Scene, Scene> {
    val first = max(1, scene.duration / 2)
    val second = max(1, scene.duration - first)
    return scene.copy(duration = first) to
        scene.copy(id = UUID.randomUUID().toString(), duration = second,
            title = scene.title + " (٢)")
}

// Stage 11: offline, template-based prompt assistant. No network calls.
fun buildImagePrompt(project: VideoProject, scene: Scene): String {
    val orientation = if (project.platform.contains("9:16")) "vertical 9:16" else "wide 16:9"
    return "${scene.title}, ${project.style}, $orientation, cinematic lighting, " +
        "rich detail, historical accuracy, no text, no watermark" +
        styleLockSuffix(project) +
        if (scene.notes.isNotBlank()) ", ${scene.notes}" else ""
}

fun buildVideoPrompt(project: VideoProject, scene: Scene): String {
    val motionText = motionPromptText38(scene)
    return "${scene.title}, ${project.style}, $motionText, ${scene.duration} seconds, " +
        "smooth motion, consistent characters and setting, no text, no watermark" +
        styleLockSuffix(project)
}

fun buildNarrationDraft(project: VideoProject): String {
    if (project.scenes.isEmpty()) return ""
    return project.scenes.joinToString("\n") { scene ->
        "${scene.title}: " + scene.notes.ifBlank { "…" }
    }
}

fun projectToJson(p: VideoProject): String {
    val scenes = JSONArray()
    p.scenes.forEach { s ->
        scenes.put(JSONObject().put("title", s.title).put("duration_seconds", s.duration)
            .put("image_prompt", s.imagePrompt).put("video_prompt", s.videoPrompt)
            .put("notes", s.notes)
            .put("image_uri", s.imageUri).put("video_uri", s.videoUri)
            .put("preferred_media", s.preferredMedia)
            .put("motion", s.motion).put("transition", s.transition)
            .put("motion_easing", s.motionEasing)
            .put("motion_intensity", s.motionIntensity.toDouble())
            .put("motion_speed", s.motionSpeed.toDouble())
            .put("motion_parallax", s.motionParallax.toDouble())
            .put("motion_handheld", s.motionHandheld.toDouble())
            .put("motion_atmosphere", s.motionAtmosphere)
            .put("motion_description", motionDescription38(s))
            .put("status", s.status)
            .put("gen_state", effectiveGenState(s))
            .put("gen_platform", s.genPlatform)
            .put("gen_sent_at", s.genSentAt)
            .put("clip_quality", sceneQualityVerdict(s))
            .put("regen_reason", regenReasonText(s))
            .put("clip_history_count", sceneClipHistory(s).size))
    }
    return JSONObject().put("title", p.title).put("platform", p.platform)
        .put("visual_style", p.style).put("narration", p.narration)
        .put("narration_audio_uri", p.narrationAudioUri)
        .put("music_audio_uri", p.musicAudioUri)
        .put("subtitles_srt", p.subtitlesSrt)
        .put("scenes", scenes).toString(2)
}




// ---------------------------------------------------------------------------
// 2.0 real-app pure logic (unit-tested)
// ---------------------------------------------------------------------------

/** Estimated MP4 size. Explicit bitrate wins; otherwise a conservative
 *  H.264 estimate from pixels*fps (~0.12 bits/pixel/frame) + 128kbps audio. */
fun estimateExportBytes(durationSec: Int, bitrateMbps: Int,
                        width: Int, height: Int, fps: Int): Long {
    val seconds = durationSec.coerceAtLeast(1).toLong()
    val videoBps = if (bitrateMbps > 0) bitrateMbps * 1_000_000L
        else (width.toLong() * height * fps.coerceIn(1, 60) * 12L / 100L)
    val audioBps = 128_000L
    return (videoBps + audioBps) * seconds / 8L
}

fun countWords(text: String): Int = countWordsFast(text)

/** Arabic documentary narration runs ~120-150 words/minute; 135 default. */
fun estimateSpeakingSeconds(text: String, wordsPerMinute: Int = 135): Int {
    val words = countWords(text)
    if (words == 0) return 0
    return max(1, (words * 60 + wordsPerMinute - 1) / wordsPerMinute)
}

/** Shift every cue by [deltaMs], clamped at zero, durations preserved. */
fun nudgeCues(cues: List<SubtitleCue>, deltaMs: Long): List<SubtitleCue> =
    cues.map { cue ->
        val start = max(0L, cue.startMs + deltaMs)
        val length = max(100L, cue.endMs - cue.startMs)
        cue.copy(startMs = start, endMs = start + length)
    }

/** Find/replace returning new text + replacement count (0 = not found). */
fun replaceTextCounted(text: String, find: String, replace: String): Pair<String, Int> {
    if (find.isEmpty() || !text.contains(find)) return text to 0
    val count = text.split(find).size - 1
    return text.replace(find, replace) to count
}

fun replaceInCues(cues: List<SubtitleCue>, find: String,
                  replace: String): Pair<List<SubtitleCue>, Int> {
    var total = 0
    val updated = cues.map { cue ->
        val (newText, count) = replaceTextCounted(cue.text, find, replace)
        total += count
        cue.copy(text = newText)
    }
    return updated to total
}

/** All copyable prompts for a project (image + video per scene). */
fun buildPromptPack(project: VideoProject): String {
    val sb = StringBuilder()
    sb.appendLine(tr("حزمة برومبتات: ${project.title}", "Prompt pack: ${project.title}"))
    sb.appendLine(tr("المنصة: ${project.platform} — الأسلوب: ${project.style}", "Platform: ${project.platform} - style: ${project.style}"))
    sb.appendLine(tr("وُلّدت محليًا داخل التطبيق دون أي اتصال.", "Generated locally inside the app with no network."))
    if (project.tags.isNotBlank())
        sb.appendLine(tr("الوسوم: ${project.tags}", "Tags: ${project.tags}"))
    val sheet = characterSheetText(project)
    if (sheet.isNotBlank()) {
        sb.appendLine()
        sb.appendLine(tr("== ورقة ثبات الشخصية (تُستخدم في كل مشهد) ==", "== Character consistency sheet (used in every scene) =="))
        sb.appendLine(sheet)
    }
    val lockText = styleLockText(project)
    if (lockText.isNotBlank()) {
        sb.appendLine()
        sb.appendLine(tr("== قفل الأسلوب (يُحقن في كل برومبت) ==", "== Style lock (injected into every prompt) =="))
        sb.appendLine(lockText)
    }
    val refList = referenceListText(project)
    if (refList.isNotBlank()) {
        sb.appendLine()
        sb.appendLine(tr("== الصور المرجعية (ارفعها للمنصة مع كل مشهد معني) ==", "== Reference images (upload them with each relevant scene) =="))
        sb.appendLine(refList)
    }
    project.scenes.forEachIndexed { index, scene ->
        sb.appendLine()
        sb.appendLine(tr("== المشهد ${index + 1}: ${scene.title} (${scene.duration}ث) ==", "== Scene ${index + 1}: ${scene.title} (${scene.duration}s) =="))
        sb.appendLine(tr("حالة التوليد: ", "Generation state: ") +
            genStateLabel(effectiveGenState(scene)) +
            if (scene.genPlatform.isNotBlank())
                tr(" — المنصة: ${scene.genPlatform}", " - platform: ${scene.genPlatform}") else "")
        sb.appendLine(tr("الأبعاد: ", "Dimensions: ") +
            if (project.platform.contains("9:16")) tr("9:16 عمودي", "9:16 vertical") else tr("16:9 أفقي", "16:9 horizontal") +
            tr(" — المدة: ${scene.duration} ثوانٍ — الحركة: ${scene.motion}", " - duration: ${scene.duration} seconds - motion: ${scene.motion}"))
        sb.appendLine(tr("برومبت الصورة:", "Image prompt:"))
        sb.appendLine(withStyleLock(
            scene.imagePrompt.ifBlank { buildImagePrompt(project, scene) },
            project))
        sb.appendLine(tr("برومبت الفيديو:", "Video prompt:"))
        sb.appendLine(withStyleLock(
            scene.videoPrompt.ifBlank { buildVideoPrompt(project, scene) },
            project))
        sb.appendLine(tr("إعدادات التوليد: ", "Generation settings: ") + generationSettingsText(project, scene))
        val sceneRefs = sceneReferenceText(project, scene)
        if (sceneRefs.isNotBlank())
            sb.appendLine(tr("مراجع هذا المشهد: $sceneRefs", "References for this scene: $sceneRefs"))
        sb.appendLine(tr("البرومبت السلبي: ", "Negative prompt: ") + negativePromptText(project))
        sceneClipQuality(scene)?.let {
            sb.appendLine(tr("جودة المقطع الحالي: ", "Current clip quality: ") + clipQualitySummary(it)) }
        if (regenReasonText(scene).isNotBlank())
            sb.appendLine(tr("سبب إعادة التوليد: ", "Regeneration reason: ") + regenReasonText(scene))
        if (scene.notes.isNotBlank()) sb.appendLine(tr("ملاحظات: ${scene.notes}", "Notes: ${scene.notes}"))
    }
    if (project.narration.isNotBlank()) {
        sb.appendLine()
        sb.appendLine(tr("== نص التعليق ==", "== Narration text =="))
        sb.appendLine(project.narration)
    }
    return sb.toString()
}

data class ExportRecord(
    val projectTitle: String, val filePath: String, val mediaUri: String,
    val sizeBytes: Long, val durationSec: Int, val width: Int, val height: Int,
    val timestampMs: Long
)

fun serializeExportHistory(records: List<ExportRecord>): String {
    val arr = JSONArray()
    records.forEach { r ->
        arr.put(JSONObject().put("projectTitle", r.projectTitle)
            .put("filePath", r.filePath).put("mediaUri", r.mediaUri)
            .put("sizeBytes", r.sizeBytes).put("durationSec", r.durationSec)
            .put("width", r.width).put("height", r.height)
            .put("timestampMs", r.timestampMs))
    }
    return arr.toString()
}

fun parseExportHistory(json: String?): List<ExportRecord> = try {
    val arr = JSONArray(json ?: "[]")
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        ExportRecord(o.optString("projectTitle"), o.optString("filePath"),
            o.optString("mediaUri"), o.optLong("sizeBytes"),
            o.optInt("durationSec"), o.optInt("width"), o.optInt("height"),
            o.optLong("timestampMs"))
    }
} catch (_: Exception) { emptyList() }

/** Pass/fail lines comparing an actual exported file to expectations. */
fun probeVerdict(expectedDurationSec: Int, expectedWidth: Int, expectedHeight: Int,
                 actualDurationMs: Long?, actualWidth: Int?, actualHeight: Int?,
                 actualBitrate: Int?): List<String> {
    val lines = mutableListOf<String>()
    if (actualDurationMs == null) lines += tr("✗ المدة: تعذّرت قراءتها من الملف", "✗ Duration: could not be read from the file")
    else {
        val actualSec = actualDurationMs / 1000.0
        val ok = kotlin.math.abs(actualSec - expectedDurationSec) <= 1.5
        lines += (if (ok) "✓" else "✗") +
            tr(" المدة: ${String.format(Locale.US, "%.1f", actualSec)}ث",
                " Duration: ${String.format(Locale.US, "%.1f", actualSec)}s") +
            tr(" (المتوقع ${expectedDurationSec}ث)",
                " (expected ${expectedDurationSec}s)")
    }
    if (actualWidth == null || actualHeight == null)
        lines += tr("✗ الأبعاد: تعذّرت قراءتها من الملف", "✗ Dimensions: could not be read from the file")
    else {
        val ok = actualWidth == expectedWidth && actualHeight == expectedHeight
        lines += (if (ok) "✓" else "✗") +
            tr(" الأبعاد: $actualWidth×$actualHeight", " Dimensions: $actualWidth×$actualHeight") +
            tr(" (المتوقع $expectedWidth×$expectedHeight)", " (expected $expectedWidth×$expectedHeight)")
    }
    if (actualBitrate == null || actualBitrate <= 0)
        lines += tr("✗ معدل البت: غير موجود/غير مقروء", "✗ Bitrate: missing/unreadable")
    else lines += tr("✓ معدل البت: ${actualBitrate / 1000} kbps", "✓ Bitrate: ${actualBitrate / 1000} kbps")
    return lines
}

// ---------------------------------------------------------------------------
// 1.1 pure logic (unit-tested)
// ---------------------------------------------------------------------------

fun moveScene(scenes: List<Scene>, from: Int, to: Int): List<Scene> {
    if (from !in scenes.indices || to !in scenes.indices || from == to) return scenes
    val list = scenes.toMutableList()
    val item = list.removeAt(from)
    list.add(to, item)
    return list
}

/** Built-in templates: pre-filled scenes/styles, media attached by user. */
fun templateProject(kind: String, title: String): VideoProject =
    if (isRecipeKind(kind)) recipeProject(kind, title) else when (kind) {
    "shorts" -> VideoProject(
        title = title.ifBlank { "شورتس جديد" }, platform = "Shorts 9:16",
        style = "عمودي سينمائي سريع، هوك قوي في أول ثانيتين",
        subtitleBurnIn = true, musicFadeOutSec = 1f,
        scenes = listOf(
            Scene(title = "الهوك الافتتاحي", duration = 3, motion = "zoom_in",
                notes = "جملة صادمة تفتح حلقة فضول"),
            Scene(title = "المشهد الثاني", duration = 6, motion = "ken_burns",
                transition = "fade"),
            Scene(title = "المشهد الثالث", duration = 6, motion = "pan_right"),
            Scene(title = "الخاتمة والدعوة", duration = 5, motion = "zoom_out",
                transition = "fade", notes = "دعوة للمتابعة والحلقة التالية")
        ))
    "education" -> VideoProject(
        title = title.ifBlank { "درس تعليمي" }, platform = "YouTube 16:9",
        style = "تعليمي واضح، إضاءة نظيفة، مساحة للنص",
        subtitleBurnIn = true,
        scenes = listOf(
            Scene(title = "المقدمة وهدف الدرس", duration = 10, motion = "zoom_in"),
            Scene(title = "المفهوم الأول", duration = 20, transition = "fade"),
            Scene(title = "مثال تطبيقي", duration = 20, motion = "pan_left"),
            Scene(title = "الخلاصة", duration = 10, motion = "zoom_out",
                transition = "fade")
        ))
    "city_yemen" -> VideoProject(
        title = title.ifBlank { "مدينة يمنية" }, platform = "Shorts 9:16",
        style = "عمودي سينمائي، مدينة يمنية تاريخية، هوية يمنية أصيلة",
        subtitleBurnIn = true, ducking = true, musicVolume = 0.35f,
        tags = "مدينة يمنية, تاريخ اليمن, اليمن",
        scenes = listOf(
            Scene(title = "هوك: مدينة فوق السحاب؟", duration = 3,
                motion = "zoom_in", notes = "سؤال صادم يفتح حلقة فضول"),
            Scene(title = "المدينة من بعيد", duration = 2,
                motion = "ken_burns"),
            Scene(title = "الأبراج والبيوت الحجرية", duration = 3,
                motion = "pan_right"),
            Scene(title = "السوق القديم", duration = 2, motion = "zoom_in"),
            Scene(title = "المسجد والمئذنة", duration = 3,
                motion = "ken_burns", transition = "fade"),
            Scene(title = "الحرفيون والصناعة", duration = 2,
                motion = "pan_left"),
            Scene(title = "الأسوار والبوابات", duration = 3,
                motion = "zoom_out"),
            Scene(title = "الماء والسدود", duration = 2, motion = "zoom_in"),
            Scene(title = "الحياة اليومية", duration = 3,
                motion = "ken_burns"),
            Scene(title = "الغروب على المدينة", duration = 2,
                motion = "pan_right", transition = "fade"),
            Scene(title = "لماذا بقيت شامخة؟", duration = 3,
                motion = "zoom_in", notes = "إغلاق حلقة الفضول"),
            Scene(title = "الخاتمة والدعوة", duration = 2,
                motion = "zoom_out", transition = "fade",
                notes = "دعوة للمتابعة ومدينة الحلقة التالية")
        ))
    "curiosity" -> VideoProject(
        title = title.ifBlank { "حلقة فضول" }, platform = "Shorts 9:16",
        style = "عمودي سريع، هوكات متسلسلة، إثارة فضول مستمرة",
        subtitleBurnIn = true, musicFadeOutSec = 1f,
        tags = "فضول, حقائق, هل تعلم",
        scenes = listOf(
            Scene(title = "هوك: لن تصدق ما حدث", duration = 3,
                motion = "zoom_in", notes = "حلقة فضول مفتوحة فورًا"),
            Scene(title = "لكن انتظر…", duration = 5, motion = "ken_burns",
                notes = "تعميق السؤال دون إجابة"),
            Scene(title = "الدليل الأول", duration = 6, motion = "pan_right"),
            Scene(title = "المفاجأة", duration = 6, motion = "zoom_in",
                transition = "fade", notes = "قلب التوقع"),
            Scene(title = "الإجابة أخيرًا", duration = 6,
                motion = "ken_burns"),
            Scene(title = "هوك الحلقة التالية", duration = 4,
                motion = "zoom_out", transition = "fade",
                notes = "سؤال جديد يبقي المشاهد")
        ))
    "product_ad" -> VideoProject(
        title = title.ifBlank { "إعلان منتج" }, platform = "Shorts 9:16",
        style = "إعلاني نظيف، إضاءة منتج فاخرة، خلفية بسيطة",
        subtitleBurnIn = true, musicFadeOutSec = 1f,
        tags = "منتج, إعلان",
        scenes = listOf(
            Scene(title = "المشكلة", duration = 3, motion = "zoom_in",
                notes = "ألم العميل في جملة واحدة"),
            Scene(title = "المنتج يظهر", duration = 4, motion = "ken_burns",
                transition = "fade"),
            Scene(title = "الميزة الأقوى", duration = 5, motion = "pan_right"),
            Scene(title = "إثبات/نتيجة", duration = 5, motion = "zoom_in"),
            Scene(title = "الدعوة للطلب", duration = 3, motion = "zoom_out",
                transition = "fade", notes = "سعر/رابط/تواصل في الوصف")
        ))
    "documentary" -> VideoProject(
        title = title.ifBlank { "فيلم وثائقي" }, platform = "YouTube 16:9",
        style = "وثائقي سينمائي عام، إضاءة طبيعية، هوية بصرية محايدة",
        subtitleBurnIn = false, ducking = true, musicVolume = 0.35f,
        tags = "وثائقي, تاريخ, ثقافة",
        scenes = listOf(
            Scene(title = "الهوك الافتتاحي", duration = 8, motion = "ken_burns",
                notes = "سؤال يفتح حلقة فضول"),
            Scene(title = "الموضوع وسياقه", duration = 15, motion = "zoom_in",
                transition = "fade"),
            Scene(title = "المكان والحياة", duration = 15, motion = "pan_right"),
            Scene(title = "التحول أو الإنجاز", duration = 15, motion = "ken_burns",
                transition = "fade"),
            Scene(title = "الأثر والمعنى", duration = 12, motion = "pan_left"),
            Scene(title = "الخاتمة", duration = 8, motion = "zoom_out",
                transition = "fade", notes = "هوك الحلقة التالية")
        ))
    "travel30" -> VideoProject(
        title = title.ifBlank { "مدينة تستحق الزيارة" },
        platform = "Shorts 9:16",
        style = "عمودي سينمائي، مدينة وسفر، ألوان طبيعية زاهية",
        subtitleBurnIn = true, ducking = true, musicVolume = 0.35f,
        tags = "سفر, مدينة, سياحة",
        scenes = (1..12).map { i ->
            Scene(title = "لقطة مدينة $i",
                duration = if (i % 2 == 1) 3 else 2,
                motion = listOf("zoom_in", "ken_burns", "pan_right",
                    "pan_left", "zoom_out")[(i - 1) % 5],
                transition = if (i % 4 == 0) "fade" else "cut")
        })
    else -> VideoProject( // muluk: historical documentary 16:9
        title = title.ifBlank { "حلقة ملوك اليمن" }, platform = "YouTube 16:9",
        style = "وثائقي تاريخي يمني فخم، هوية يمنية أصيلة، إضاءة سينمائية",
        subtitleBurnIn = false, ducking = true, musicVolume = 0.35f,
        scenes = listOf(
            Scene(title = "هوك المنارة الأولى", duration = 8, motion = "ken_burns",
                notes = "سؤال يفتح حلقة فضول: من بنى هذه المنارة؟"),
            Scene(title = "الملك وعصره", duration = 15, motion = "zoom_in",
                transition = "fade"),
            Scene(title = "المدينة والحضارة", duration = 15, motion = "pan_right"),
            Scene(title = "المعركة أو الإنجاز", duration = 15, motion = "ken_burns",
                transition = "fade"),
            Scene(title = "الأثر الباقي", duration = 12, motion = "pan_left"),
            Scene(title = "منارة بعد منارة: الخاتمة", duration = 8,
                motion = "zoom_out", transition = "fade",
                notes = "هوك الحلقة التالية")
        ))
}

// 4.1 global: generic templates first for any creator worldwide;
// Yemeni templates remain as an optional section at the end.
val templateKinds = listOf(
    "recipe_documentary" to "وصفة: وثائقي عام (حزمة برومبتات كاملة)",
    "recipe_travel30" to "وصفة: مدينة/سفر 30ث (حزمة برومبتات كاملة)",
    "recipe_curiosity" to "وصفة: حلقة فضول (حزمة برومبتات كاملة)",
    "recipe_story" to "وصفة: قصصي (حزمة برومبتات كاملة)",
    "documentary" to "وثائقي عام 16:9",
    "travel30" to "مدينة/سفر 30ث (12 مشهدًا عموديًا)",
    "education" to "تعليمي 16:9",
    "curiosity" to "حلقة فضول (هوكات عمودية)",
    "shorts" to "شورتس عمودي 9:16",
    "product_ad" to "إعلان منتج عمودي",
    "blank" to "مشروع فارغ",
    "recipe_muluk" to "قوالب يمنية: وثائقي ملوك اليمن (حزمة برومبتات كاملة)",
    "recipe_city30" to "قوالب يمنية: مدينة يمنية 30ث (حزمة برومبتات كاملة)",
    "muluk" to "قوالب يمنية: ملوك اليمن وثائقي 16:9",
    "city_yemen" to "قوالب يمنية: مدينة يمنية 30ث (12 مشهدًا)"
)

/**
 * Split narration text into subtitle cues by sentence, timing estimated
 * proportionally to sentence length over [totalSeconds].
 */
fun narrationToCues(text: String, totalSeconds: Int): List<SubtitleCue> {
    // 3.2: capped + single-pass split so huge narration never hangs UI.
    val clean = capText(text).text.trim()
    if (clean.isBlank() || totalSeconds <= 0) return emptyList()
    val sentences = splitSentencesFast(clean)
    if (sentences.isEmpty()) return emptyList()
    val totalChars = sentences.sumOf { it.length }.coerceAtLeast(1)
    val totalMs = totalSeconds * 1000L
    var cursor = 0L
    return sentences.mapIndexed { index, sentence ->
        val share = if (index == sentences.lastIndex) totalMs - cursor
            else (totalMs * sentence.length / totalChars).coerceAtLeast(800L)
        val cue = SubtitleCue(cursor, min(totalMs, cursor + share), sentence)
        cursor = cue.endMs
        cue
    }.filter { it.endMs > it.startMs }
}

/** Fade gain 0..1 at [positionMs] within [totalMs]; 0 fade = no fade. */
fun fadeGain(positionMs: Long, totalMs: Long, fadeInMs: Long, fadeOutMs: Long,
             curve: String = "smooth"): Float {
    if (totalMs <= 0) return 1f
    var gain = 1f
    if (fadeInMs > 0 && positionMs < fadeInMs) {
        gain = min(gain, positionMs.toFloat() / fadeInMs)
    }
    if (fadeOutMs > 0 && positionMs > totalMs - fadeOutMs) {
        gain = min(gain, (totalMs - positionMs).toFloat() / fadeOutMs)
    }
    return fadeCurveGain(gain.coerceIn(0f, 1f), curve)
}

fun sceneHasFilter(scene: Scene): Boolean =
    scene.brightness != 0f || scene.contrast != 1f || scene.saturation != 1f

// ---------------------------------------------------------------------------
// 1.2 efficiency pure logic (unit-tested)
// ---------------------------------------------------------------------------

/** Dirty check: write only when serialized content actually changed. */
fun shouldSaveProjects(previousJson: String?, newJson: String): Boolean =
    previousJson != newJson

/** Debounce gate: a coalesced save is due once edits stop for [delayMs]. */
fun isDebounceDue(lastEditMs: Long, nowMs: Long, delayMs: Long): Boolean =
    nowMs - lastEditMs >= delayMs

/** Power-of-two sample size (documented BitmapFactory pattern) so the
 *  decoded bitmap stays at least [reqWidth]x[reqHeight] when possible. */
fun calculateInSampleSize(srcWidth: Int, srcHeight: Int,
                          reqWidth: Int, reqHeight: Int): Int {
    if (srcWidth <= 0 || srcHeight <= 0 || reqWidth <= 0 || reqHeight <= 0) return 1
    var sample = 1
    while (srcWidth / (sample * 2) >= reqWidth &&
        srcHeight / (sample * 2) >= reqHeight) {
        sample *= 2
    }
    return sample
}

fun thumbnailCacheKey(uriString: String, maxPx: Int): String =
    "$maxPx|$uriString"

/** True when a scene needs any video effect in export; identity scenes
 *  (no filter/motion/fade) skip effect construction entirely. */
fun sceneNeedsVideoEffects(scene: Scene, choice: String,
                           fadeIn: Boolean, fadeOut: Boolean): Boolean =
    sceneHasFilter(scene) || fadeIn || fadeOut ||
        (choice == "image" && sceneHasAdvancedMotion(scene))

/** True when audio needs processors; 100% volume with no fade adds none. */
fun audioNeedsProcessors(volume: Float, fadeInSec: Float, fadeOutSec: Float): Boolean =
    volume < 0.999f || volume > 1.001f || fadeInSec > 0f || fadeOutSec > 0f

/** One-tap battery/thermal-friendly preset: 720p, 24fps, 4 Mbps. */
fun quickExportPreset(project: VideoProject): VideoProject =
    project.copy(resolution = "720", fps = 24, bitrateMbps = 4)

/** 4.3: production readiness 0..100 (media, narration, subtitles). */
fun projectReadinessPercent(project: VideoProject): Int {
    if (project.scenes.isEmpty()) return 0
    val media = project.scenes.count {
        it.imageUri.isNotBlank() || it.videoUri.isNotBlank() }
        .toFloat() / project.scenes.size
    val narration = if (project.narrationAudioUri.isNotBlank() ||
        project.voiceSegmentsJson.isNotBlank()) 1f
        else if (project.narration.isNotBlank()) 0.5f else 0f
    val subtitles = if (project.subtitlesSrt.isNotBlank()) 1f else 0f
    return ((media * 0.6f + narration * 0.25f +
        subtitles * 0.15f) * 100).toInt().coerceIn(0, 100)
}

fun filterAndSortProjects(projects: List<VideoProject>, query: String,
                          sortMode: String): List<VideoProject> {
    val filtered = if (query.isBlank()) projects else projects.filter {
        it.title.contains(query, ignoreCase = true) ||
            it.style.contains(query, ignoreCase = true) ||
            it.tags.contains(query, ignoreCase = true) ||
            it.characterName.contains(query, ignoreCase = true) ||
            it.narration.contains(query, ignoreCase = true) ||
            it.scenes.any { scene ->
                scene.title.contains(query, ignoreCase = true) }
    }
    return when (sortMode) {
        "title" -> filtered.sortedBy { it.title }
        "scenes" -> filtered.sortedByDescending { it.scenes.size }
        "ready" -> filtered.sortedByDescending {
            projectReadinessPercent(it) }
        // 5.2 DeepPlus: relevance ranking when searching.
        else -> if (query.isBlank())
            filtered.sortedByDescending { it.updatedAt }
            else deepPlusSearchRank(filtered, query)
                .ifEmpty { filtered }
    }
}

/** Timeline block width in dp for a scene at the current zoom. */
fun timelineBlockWidthDp(durationSec: Int, zoom: Float): Float =
    max(48f, durationSec * 14f * zoom)

/** Notification updates are throttled to at most one per second. */
fun shouldUpdateNotification(lastUpdateMs: Long, nowMs: Long,
                             progress: Int?): Boolean =
    progress == 100 || nowMs - lastUpdateMs >= 1000L

/** Small LRU cache of downsampled thumbnails (~8 MB of pixels max), so
 *  scrolling the dashboard does not re-decode the same image repeatedly. */
object ThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    fun get(uriString: String, maxPx: Int): Bitmap? =
        cache.get(thumbnailCacheKey(uriString, maxPx))
    fun put(uriString: String, maxPx: Int, bitmap: Bitmap) {
        cache.put(thumbnailCacheKey(uriString, maxPx), bitmap)
    }
}

/** Decode an image downsampled to about [maxPx] on its smaller side using
 *  the documented two-pass inJustDecodeBounds + inSampleSize pattern;
 *  never decodes a full-size photo for a thumbnail/watermark. */
fun decodeDownsampled(context: Context, uriString: String, maxPx: Int): Bitmap? {
    if (uriString.isBlank()) return null
    // 4.1: catch Throwable (incl. OutOfMemoryError) so a huge/corrupt
    // image can never crash the app; cap requested size too.
    return try {
        val uri = Uri.parse(uriString)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                bounds.outWidth, bounds.outHeight,
                maxPx.coerceIn(16, 2048), maxPx.coerceIn(16, 2048))
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null
        else context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        }
    } catch (_: Throwable) { null }
}


// ---------------------------------------------------------------------------
// 1.4 UX pure logic (unit-tested) + persisted UX preferences
// ---------------------------------------------------------------------------

/** Estimated seconds remaining from elapsed time and percent progress. */
fun exportEtaSeconds(elapsedMs: Long, progress: Int?): Int? {
    if (progress == null || progress <= 0 || progress >= 100 || elapsedMs <= 0)
        return null
    val totalMs = elapsedMs * 100L / progress
    return ((totalMs - elapsedMs) / 1000L).toInt().coerceAtLeast(0)
}

fun shouldShowOnboarding(done: Boolean, reopened: Boolean): Boolean =
    reopened || !done

val onboardingSlides = listOf(
    Triple(tr("أنشئ مشروعك", "Create your project"), tr("اختر قالبًا عامًا (وثائقي، سفر، تعليمي، قصصي) أو ابدأ فارغًا، ", "Pick a general template (documentary, travel, educational, story) or start empty, ") +
        tr("وحدد المنصة: يوتيوب 16:9 أو شورتس 9:16.", "then choose the platform: YouTube 16:9 or Shorts 9:16."), "project"),
    Triple(tr("أضف المشاهد والوسائط", "Add scenes and media"), tr("قسّم الفيديو مشاهد، أرفق صورة أو فيديو لكل مشهد ", "Split the video into scenes, attach an image or a video per scene ") +
        tr("أو أضف صورًا دفعة واحدة، ثم أضف الراوي والموسيقى والترجمة.", "or add images in bulk, then add narration, music and captions."), "scenes"),
    Triple(tr("البرومبتات والتوليد الخارجي", "Prompts and external generation"), tr("انسخ حزمة البرومبتات مع قفل الأسلوب ", "Copy the prompt pack with the style lock ") +
        tr("والمراجع، ولّد المقاطع بأداتك الخارجية، ثم استوردها بالاستيراد الذكي ", "and references, generate the clips with your own tool, then import them with smart import ") +
        tr("وافحص جودتها واعتمدها من لوحة التوليد. التطبيق لا يتصل بأي خدمة.", "and check their quality and approve them from the generation panel. The app talks to no service."), "scenes"),
    Triple(tr("الصوت والترجمة", "Audio and captions"), tr("ولّد التعليق بصوت هاتفك أو سجّله بنفسك، أضف ", "Generate the voice-over with your phone voice or record it yourself, add ") +
        tr("الموسيقى مع خفضها أثناء الراوي، وولّد الترجمة من نص التعليق وفعّل حرقها.", "music with ducking under the narrator, generate the captions from the script and enable burn-in."), "scenes"),
    Triple(tr("صدّر وشارك", "Export and share"), tr("راجع تقرير الجودة واضغط أي نقص ليقودك لمكان إصلاحه، ", "Review the quality report and tap any gap to jump to where it is fixed, ") +
        tr("ثم صدّر MP4 محليًا من هاتفك دون خادم وعاين النتيجة قبل النشر.", "then export an MP4 locally from your phone with no server and preview it before publishing."), "export")
)

val sectionHints = mapOf(
    EditorSection.SCENES to tr("نصيحة: اضغط مطولًا على كتلة في الخط الزمني واسحبها لإعادة الترتيب، أو أضف صورًا دفعة واحدة لملء المشاهد بسرعة.", "Tip: press and hold a block on the timeline and drag it to reorder, or add images in bulk to fill the scenes fast."),
    EditorSection.AUDIO to tr("نصيحة: فعّل خفض الموسيقى أثناء الراوي، وجرّب معاينة الصوت قبل التصدير.", "Tip: enable music ducking under the narrator, and try the audio preview before exporting."),
    EditorSection.SUBTITLES to tr("نصيحة: ولّد الترجمة من نص التعليق ثم عدّل التوقيت، وفعّل الحرق لتظهر داخل الفيديو.", "Tip: generate the captions from the script, adjust the timing, then enable burn-in so they appear in the video."),
    EditorSection.EXPORT to tr("نصيحة: راجع تقرير الجودة أولًا؛ التصدير السريع 720p أخف على البطارية والحرارة.", "Tip: review the quality report first; the fast 720p export is easier on the battery and heat."),
    EditorSection.PREVIEW to tr("نصيحة: عاين آخر فيديو مُنتج هنا، وإن لاحظت عطلًا عدّل المشهد ثم أعد التصدير.", "Tip: preview the latest produced video here, and if something is off fix the scene and export again.")
)

/** Bulk add: one scene per picked image, numbered after existing scenes. */
fun scenesFromImageUris(uris: List<String>, startIndex: Int,
                        durationSec: Int = 8,
                        motion: String = "ken_burns",
                        transition: String = "cut"): List<Scene> =
    uris.filter { it.isNotBlank() }.mapIndexed { i, uri ->
        Scene(title = tr("مشهد ${startIndex + i + 1}", "Scene ${startIndex + i + 1}"), duration = durationSec,
            imageUri = uri, preferredMedia = "image", motion = motion,
            transition = transition)
    }

fun applyMotionToAll(scenes: List<Scene>, motion: String): List<Scene> =
    scenes.map { it.copy(motion = motion) }

fun applyFilterToAll(scenes: List<Scene>, source: Scene): List<Scene> =
    scenes.map { it.copy(brightness = source.brightness,
        contrast = source.contrast, saturation = source.saturation) }

/** Copy production settings (not media/title) from one scene to another. */
fun copySceneSettings(source: Scene, target: Scene): Scene =
    applyMotionRecipe(source, target.copy(
    duration = source.duration, motion = source.motion,
    transition = source.transition, brightness = source.brightness,
    contrast = source.contrast, saturation = source.saturation,
    preferredMedia = source.preferredMedia, trimStartSec = source.trimStartSec,
    videoVolume = source.videoVolume, muteVideoAudio = source.muteVideoAudio,
    focusX = source.focusX, focusY = source.focusY))

fun recentProjects(projects: List<VideoProject>, limit: Int = 5): List<VideoProject> =
    projects.sortedByDescending { it.updatedAt }.take(limit.coerceAtLeast(0))

/** Persisted UX preferences: onboarding, hints, theme, export defaults. */
class UxPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("studio_ux", Context.MODE_PRIVATE)
    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) { prefs.edit().putBoolean("onboarding_done", value).apply() }
    var themeMode: String // system | dark | light
        get() = prefs.getString("theme_mode", "dark") ?: "dark"
        set(value) { prefs.edit().putString("theme_mode", value).apply() }
    var defaultPlatform: String
        get() = prefs.getString("default_platform", "YouTube 16:9") ?: "YouTube 16:9"
        set(value) { prefs.edit().putString("default_platform", value).apply() }
    var defaultResolution: String
        get() = prefs.getString("default_resolution", "1080") ?: "1080"
        set(value) { prefs.edit().putString("default_resolution", value).apply() }
    var defaultFps: Int
        get() = prefs.getInt("default_fps", 30)
        set(value) { prefs.edit().putInt("default_fps", value).apply() }
    fun dismissedHints(): Set<String> =
        prefs.getStringSet("dismissed_hints", emptySet()) ?: emptySet()
    fun dismissHint(section: EditorSection) {
        prefs.edit().putStringSet("dismissed_hints",
            dismissedHints() + section.name).apply()
    }
    fun resetHints() { prefs.edit().remove("dismissed_hints").apply() }
    var autoBackupReminder: Boolean
        get() = prefs.getBoolean("auto_backup_reminder", true)
        set(value) { prefs.edit()
            .putBoolean("auto_backup_reminder", value).apply() }
    var lastBackupMs: Long
        get() = prefs.getLong("last_backup_ms", 0L)
        set(value) { prefs.edit().putLong("last_backup_ms", value).apply() }
    var lastProjectId: String
        get() = prefs.getString("last_project_id", "") ?: ""
        set(value) { prefs.edit().putString("last_project_id", value).apply() }
    // 3.1: full user settings JSON; first read migrates pre-3.1 keys.
    var appSettings: AppSettings
        get() = parseSettings(prefs.getString("app_settings_v31", null))
            ?: AppSettings(
                defaultPlatform = defaultPlatform,
                defaultResolution = defaultResolution,
                defaultFps = defaultFps,
                backupReminder = autoBackupReminder)
        set(value) {
            val n = normalizeSettings(value)
            prefs.edit()
                .putString("app_settings_v31", serializeSettings(n))
                .putString("default_platform", n.defaultPlatform)
                .putString("default_resolution", n.defaultResolution)
                .putInt("default_fps", n.defaultFps)
                .putBoolean("auto_backup_reminder", n.backupReminder)
                .apply()
        }
}


// ---------------------------------------------------------------------------
// 1.5 visual identity: premium cinematic Arabic studio. Deep charcoal
// surfaces, warm Yemeni gold accent, generous rounded cards. Pure Compose
// Material3, no new dependencies; functionality and buttons unchanged.
// ---------------------------------------------------------------------------
// 3.1: live tokens — getters over StudioPalette so a theme/accent
// change in settings recolours every screen instantly.
val StudioGold: Color get() = StudioPalette.tokens.accent
val StudioGoldBright: Color get() = StudioPalette.tokens.accentBright
val StudioGoldDeep: Color get() = StudioPalette.tokens.accentDeep
val StudioCharcoal: Color get() = StudioPalette.tokens.charcoal
// 4.2 approved brand gradient tokens (purple -> orange by default).
val StudioGradientStart: Color get() = StudioPalette.tokens.gradientStart
val StudioGradientEnd: Color get() = StudioPalette.tokens.gradientEnd
val StudioOnGradient: Color get() = StudioPalette.tokens.onGradient

@Composable
fun goldBrush(): Brush = if (StudioPalette.tokens.isBrand)
    Brush.linearGradient(listOf(StudioGradientStart, StudioGradientEnd))
    else Brush.linearGradient(
        listOf(StudioGoldBright, StudioGold, StudioGoldDeep))

/** Small metadata pill used on project/scene cards. */
@Composable
fun MetaChip(label: String, icon: ImageVector? = null) {
    Surface(shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.38f)),
        shadowElevation = 1.dp) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (icon != null) Icon(icon, contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}


/** 2.1 responsive density: tighter padding on small phones, roomier on
 *  large screens/landscape. Layout only. */
@Composable
fun adaptiveScreenPadding(): Dp {
    val widthDp = LocalConfiguration.current.screenWidthDp
    val base = when {
        widthDp < 360 -> 12
        widthDp > 840 -> 32
        else -> 16
    }
    // 3.1 user density setting scales screen padding app-wide.
    val scaled = when (StudioPalette.density) {
        "compact" -> (base * 0.7f).toInt()
        "large" -> (base * 1.4f).toInt()
        else -> base
    }
    return scaled.coerceAtLeast(8).dp
}

/** 2.1 grouped-editor subheader with divider. */
@Composable
fun SubHeader(icon: ImageVector, title: String) {
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GoldMedallion(icon, title, size = 30.dp)
        Text(title, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        HorizontalDivider(Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
}

/** 2.1 decorative duration bars: bar count scales with the real track
 *  duration. Explicitly NOT a waveform (no samples are analysed). */
@Composable
fun DurationBars(durationSec: Int?) {
    if (durationSec == null || durationSec <= 0) {
        Text(tr("شريط المدة: لا ملف مرفق أو مدته غير معروفة بعد", "Duration bar: no file attached yet or its length is unknown"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        GoldenBars(goldenBarHeights(durationSec),
            Modifier.fillMaxWidth().height(34.dp))
        Text(tr("شريط مدة توضيحي: ${formatDuration(durationSec)}", "Illustrative duration bar: ${formatDuration(durationSec)}") +
            tr(" (عدد الأعمدة يعبّر عن المدة، وليس موجة صوت حقيقية)", " (the bar count shows the duration, it is not a real waveform)"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 2.1 label/value row for summary cards. */
@Composable
fun SummaryRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/** 2.1 QC checklist line with pass/fail icon (probe lines start ✓/✗). */
@Composable
fun QcLineRow(line: String) {
    val passed = line.startsWith("✓")
    val failed = line.startsWith("✗")
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(when {
                passed -> Icons.Default.CheckCircle
                failed -> Icons.Default.Warning
                else -> Icons.Default.Info
            },
            contentDescription = when {
                passed -> tr("ناجح", "Passed"); failed -> tr("يحتاج انتباهًا", "Needs attention")
                else -> tr("معلومة", "Info") },
            tint = when {
                passed -> MaterialTheme.colorScheme.primary
                failed -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant },
            modifier = Modifier.size(20.dp))
        Text(line.removePrefix("✓").removePrefix("✗").trim(),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall)
    }
}

/** Gold-styled slider used everywhere (1.5). Same contract as Slider. */
@Composable
fun GoldSlider(value: Float, onValueChange: (Float) -> Unit,
               valueRange: ClosedFloatingPointRange<Float>,
               modifier: Modifier = Modifier) {
    Slider(value = value, onValueChange = onValueChange,
        valueRange = valueRange, modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = StudioGoldBright,
            activeTrackColor = StudioGold,
            inactiveTrackColor =
                MaterialTheme.colorScheme.surfaceVariant))
}

@Composable
fun TipBanner(text: String, onDismiss: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldMedallion(Icons.Default.Lightbulb, tr("نصيحة", "Tip"), size = 34.dp)
            Text(text, Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Close, contentDescription = tr("إخفاء النصيحة", "Dismiss the tip"),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// App shell
// ---------------------------------------------------------------------------


// ---------------------------------------------------------------------------
// 1.3 navigation model: every editor section is reachable from the bottom
// navigation bar and cross-linked from related screens (QC/validation ->
// fix location, subtitles -> preview, preview -> export). Pure logic so
// it is unit-testable without a device.
// ---------------------------------------------------------------------------
enum class EditorSection(val label: String) {
    SCENES(tr("المشاهد", "Scenes")), AUDIO(tr("الصوت", "Audio")), SUBTITLES("الترجمة"),
    EXPORT("التصدير"), PREVIEW("المعاينة")
}
val editorSections: List<EditorSection> = EditorSection.entries
fun sectionForQcIssue(issue: String): EditorSection = when {
    issue.contains("ترجمة") -> EditorSection.SUBTITLES
    issue.contains("صوت") || issue.contains("موسيقى") ||
        issue.contains("راو") || issue.contains("شعار") ||
        issue.contains("علامة مائية") -> EditorSection.AUDIO
    issue.contains("مرمّز") || issue.contains("مساحة") ||
        issue.contains("حجم تقديري") -> EditorSection.EXPORT
    else -> EditorSection.SCENES
}
fun backTarget(selectedProjectId: String?): String? =
    if (selectedProjectId == null) null else null // editor -> home; home -> system

// ---------------------------------------------------------------------------
// 2.2 interlinking pure logic (unit-tested): scene<->cue time mapping,
// QC fix routing with scene selection, breadcrumb/summary labels.
// ---------------------------------------------------------------------------

/** Start second of each scene on the project timeline (cumulative). */
fun sceneStartSeconds(scenes: List<Scene>): List<Int> {
    var cursor = 0
    return scenes.map { scene -> val start = cursor; cursor += scene.duration; start }
}

/** [startMs, endMs) of scene [index], or null when out of range. */
fun sceneTimeRangeMs(scenes: List<Scene>, index: Int): Pair<Long, Long>? {
    if (index !in scenes.indices) return null
    val startSec = sceneStartSeconds(scenes)[index]
    return startSec * 1000L to (startSec + scenes[index].duration) * 1000L
}

/** Scene containing [timeMs]; clamps to first/last scene, null if none. */
fun sceneIndexAtTimeMs(scenes: List<Scene>, timeMs: Long): Int? {
    if (scenes.isEmpty()) return null
    if (timeMs <= 0L) return 0
    var cursorMs = 0L
    scenes.forEachIndexed { index, scene ->
        cursorMs += scene.duration * 1000L
        if (timeMs < cursorMs) return index
    }
    return scenes.lastIndex
}

/** Scene a subtitle cue belongs to (by its start time). */
fun sceneIndexForCue(cue: SubtitleCue, scenes: List<Scene>): Int? =
    sceneIndexAtTimeMs(scenes, cue.startMs)

/** Indices of cues overlapping scene [index]'s time range. */
fun cueIndicesForScene(cues: List<SubtitleCue>, scenes: List<Scene>,
                       index: Int): List<Int> {
    val range = sceneTimeRangeMs(scenes, index) ?: return emptyList()
    return cues.indices.filter { i ->
        cues[i].startMs < range.second && cues[i].endMs > range.first
    }
}

/** Scene index named in a QC/validation issue (tr("المشهد ٣ ...", "Scene 3 ...") -> 2). */
fun qcSceneIndex(issue: String): Int? {
    // 4.3: also parse plural lists like «المشاهد 1، 3» (first scene).
    val match = Regex("(?:المشهد|المشاهد)\\s+(\\d+)").find(issue) ?: return null
    val number = match.groupValues[1].toIntOrNull() ?: return null
    return if (number >= 1) number - 1 else null
}

/** Editor section that owns a media-bin entry kind. */
fun sectionForMediaKind(kind: String): EditorSection = when (kind) {
    "narration", "music", "watermark" -> EditorSection.AUDIO
    else -> EditorSection.SCENES
}

/** Narration/scenes duration mismatch in seconds, null when close/unknown. */
fun audioMismatchSeconds(trackSec: Int?, scenesSec: Int): Int? {
    if (trackSec == null || scenesSec <= 0) return null
    val diff = kotlin.math.abs(trackSec - scenesSec)
    return if (diff > 2) diff else null
}

fun nextSection(section: EditorSection): EditorSection? =
    editorSections.getOrNull(section.ordinal + 1)

fun previousSection(section: EditorSection): EditorSection? =
    editorSections.getOrNull(section.ordinal - 1)

/** Breadcrumb label: home / project / current section. */
fun breadcrumbLabel(projectTitle: String, section: EditorSection): String =
    tr("المشاريع", "Projects") + " / " +
        projectTitle.ifBlank { tr("مشروع بلا عنوان", "Untitled project") } +
        " / " + sectionLabel41(section)

/** One-line editor summary chips (duration, scenes, ready media, platform). */
fun projectSummaryLabels(project: VideoProject): List<String> {
    val ready = project.scenes.count {
        it.imageUri.isNotBlank() || it.videoUri.isNotBlank() }
    return listOf(
        formatDuration(project.scenes.sumOf { it.duration }),
        tr("${project.scenes.size} مشاهد", "${project.scenes.size} scenes"),
        "$ready/${project.scenes.size} وسائط جاهزة",
        project.platform)
}

/** Short description shown for each new-project template kind. */
fun templateDescription(kind: String): String = when (kind) {
    "recipe_muluk", "recipe_city30", "recipe_curiosity", "recipe_story",
    "recipe_documentary", "recipe_travel30" ->
        (recipeKinds.firstOrNull { it.kind == kind }?.description
            ?: tr("وصفة توليد كاملة.", "A complete generation recipe.")) +
            " ثم يُفتح المحرر قسم المشاهد ولوحة التوليد."
    "documentary" -> tr("٦ مشاهد وثائقية عامة 16:9 لأي موضوع أو بلد، ثم يُفتح المحرر قسم المشاهد.", "Six general documentary scenes in 16:9 for any topic or country, then the editor opens on the scenes section.")
    "travel30" -> tr("١٢ مشهدًا عموديًا بمجموع ٣٠ ثانية لأي مدينة في العالم، ثم يُفتح المحرر قسم المشاهد.", "Twelve vertical scenes totalling 30 seconds for any city in the world, then the editor opens on the scenes section.")
    "muluk" -> tr("٦ مشاهد وثائقية 16:9 بهوك منارة وخاتمة، ثم يُفتح المحرر قسم المشاهد.", "Six documentary scenes in 16:9 with a lighthouse hook and an ending, then the editor opens on the scenes section.")
    "shorts" -> tr("٤ مشاهد عمودية 9:16 سريعة مع حرق ترجمة، ثم يُفتح المحرر قسم المشاهد.", "Four fast vertical 9:16 scenes with burned captions, then the editor opens on the scenes section.")
    "education" -> tr("٤ مشاهد تعليمية 16:9 مع حرق ترجمة، ثم يُفتح المحرر قسم المشاهد.", "Four educational 16:9 scenes with burned captions, then the editor opens on the scenes section.")
    "city_yemen" -> tr("١٢ مشهدًا عموديًا بمجموع ٣٠ ثانية على نمط فيديوهات المدن، ثم يُفتح المحرر قسم المشاهد.", "Twelve vertical scenes totalling 30 seconds in the city-video style, then the editor opens on the scenes section.")
    "curiosity" -> tr("٦ مشاهد هوك متسلسلة تفتح حلقات فضول وتغلقها، ثم يُفتح المحرر قسم المشاهد.", "Six chained hook scenes that open and close curiosity loops, then the editor opens on the scenes section.")
    "product_ad" -> tr("٥ مشاهد إعلانية: مشكلة، منتج، ميزة، إثبات، دعوة للطلب، ثم يُفتح المحرر قسم المشاهد.", "Five ad scenes: problem, product, benefit, proof, call to order, then the editor opens on the scenes section.")
    else -> tr("مشروع فارغ تختار منصته وأسلوبه، ثم يُفتح المحرر قسم المشاهد.", "An empty project where you pick the platform and style, then the editor opens on the scenes section.")
}


// ---------------------------------------------------------------------------
// 2.3 deepening pure logic (unit-tested): tags/archive/stats/clone, scene
// batch tools, presets, audio segments/check, subtitle cue tools + VTT/TXT,
// platform presets, history stats, filename template, QC score, publishing
// text, backup reminder, cache sizing. No Android APIs here.
// ---------------------------------------------------------------------------

/** True when an export message reports success (Arabic or English UI). */
fun exportMessageIsSuccess(message: String): Boolean {
    if (message.isBlank()) return false
    val markers = listOf("بنجاح", "تم حفظ", "success", "saved")
    return markers.any { message.contains(it, ignoreCase = true) }
}

/** Comma-separated tags (Latin or Arabic comma), trimmed + de-duplicated. */
fun parseTags(tags: String): List<String> =
    tags.split(',', '،').map { it.trim() }.filter { it.isNotEmpty() }
        .distinct()

/** Archived projects are hidden unless the user asks to show them. */
fun visibleProjects(projects: List<VideoProject>,
                    showArchived: Boolean): List<VideoProject> =
    if (showArchived) projects else projects.filterNot { it.archived }

/** Deep clone: new project/scene ids, title + نسخة, un-archived.
 *  Media URIs are shared links (relink may be needed if files move). */
fun cloneProject(project: VideoProject): VideoProject = project.copy(
    id = UUID.randomUUID().toString(),
    title = project.title + " (نسخة)",
    archived = false,
    scenes = project.scenes.map { it.copy(id = UUID.randomUUID().toString()) },
    updatedAt = System.currentTimeMillis())

data class ProjectStats(
    val scenes: Int, val readyMedia: Int, val missingMedia: Int,
    val durationSec: Int, val subtitleCues: Int, val exportsCount: Int)

fun projectStats(project: VideoProject, exportsCount: Int): ProjectStats {
    val ready = project.scenes.count {
        it.imageUri.isNotBlank() || it.videoUri.isNotBlank() }
    return ProjectStats(
        scenes = project.scenes.size, readyMedia = ready,
        missingMedia = project.scenes.size - ready,
        durationSec = project.scenes.sumOf { it.duration },
        subtitleCues = parseSrt(project.subtitlesSrt).first.size,
        exportsCount = exportsCount.coerceAtLeast(0))
}

fun exportsCountForProject(history: List<ExportRecord>,
                           projectTitle: String): Int =
    history.count { it.projectTitle == projectTitle }

/** Batch duration for every unlocked scene (locked scenes keep theirs). */
fun batchSetDuration(scenes: List<Scene>, seconds: Int): List<Scene> =
    scenes.map { if (it.locked) it
        else it.copy(duration = seconds.coerceIn(1, 600)) }

/** Words that drive duration distribution for one scene. */
fun sceneNarrationWords(scene: Scene): Int = max(1,
    countWords(scene.title) + countWords(scene.notes) +
        countWords(scene.imagePrompt))

/**
 * Distribute [totalSeconds] over unlocked scenes proportionally to their
 * narration/prompt words (minimum 1s each); locked scenes keep their
 * duration and consume part of the total. If the total cannot cover the
 * 1s minimums, unlocked scenes get 1s and the total is exceeded honestly.
 */
fun distributeDurations(scenes: List<Scene>,
                        totalSeconds: Int): List<Scene> {
    val unlocked = scenes.indices.filter { !scenes[it].locked }
    if (unlocked.isEmpty()) return scenes
    val lockedSec = scenes.filter { it.locked }.sumOf { it.duration }
    val remaining = totalSeconds - lockedSec
    if (remaining <= unlocked.size) return scenes.map {
        if (it.locked) it else it.copy(duration = 1) }
    val weights = unlocked.map { sceneNarrationWords(scenes[it]) }
    val totalWeight = weights.sum().coerceAtLeast(1)
    val durations = weights.map {
        max(1, remaining * it / totalWeight) }.toMutableList()
    var diff = remaining - durations.sum()
    var guard = 0
    while (diff != 0 && guard < 10000) {
        guard++
        if (diff > 0) {
            val i = weights.indices.maxByOrNull { weights[it] } ?: 0
            durations[i]++; diff--
        } else {
            val candidates = durations.indices.filter { durations[it] > 1 }
            if (candidates.isEmpty()) break
            val i = candidates.maxByOrNull { durations[it] } ?: break
            durations[i]--; diff++
        }
    }
    val byIndex = unlocked.zip(durations).toMap()
    return scenes.mapIndexed { index, scene ->
        byIndex[index]?.let { scene.copy(duration = it) } ?: scene }
}

/** Insert a fresh scene right after [index] (clamped; -1 = at the start). */
fun insertSceneAfter(scenes: List<Scene>, index: Int,
                     newScene: Scene = Scene(title = tr("مشهد جديد", "New scene"))):
        List<Scene> {
    val at = (index + 1).coerceIn(0, scenes.size)
    return scenes.toMutableList().apply { add(at, newScene) }
}

/** A move is allowed only when neither scene is locked. */
fun canMoveScene(scenes: List<Scene>, from: Int, to: Int): Boolean =
    from in scenes.indices && to in scenes.indices &&
        !scenes[from].locked && !scenes[to].locked

/** ARGB for a scene colour label, or null for none/unknown. */
fun sceneLabelColorArgb(label: String): Long? = when (label) {
    "gold" -> 0xFFD9A441L
    "green" -> 0xFF43A047L
    "blue" -> 0xFF1E88E5L
    "red" -> 0xFFE53935L
    "purple" -> 0xFF8E24AAL
    else -> null
}

/** Motion presets applied to all scenes (3.8: full recipes). */
fun applyMotionPreset(scenes: List<Scene>, preset: String): List<Scene> =
    scenes.mapIndexed { index, scene ->
        when (preset) {
            "documentary" -> if (index % 2 == 0)
                motionRecipePreset(scene, "calm")
            else scene.copy(motion = "none", motionParallax = 0f,
                motionHandheld = 0f, motionAtmosphere = "none")
            "energetic" -> motionRecipePreset(
                scene.copy(motion = listOf("arc_right", "zoom_pan_right",
                    "arc_left", "zoom_out")[index % 4]), "energetic")
                .copy(motion = listOf("arc_right", "zoom_pan_right",
                    "arc_left", "zoom_out")[index % 4])
            "cinematic" -> motionRecipePreset(scene, "deep_documentary")
            else -> scene
        }
    }

/** Filter preset -> (brightness, contrast, saturation) on existing fields.
 *  Saturation 0 maps to HslAdjustment -100 (full black & white) at export. */
fun filterPresetValues(preset: String): Triple<Float, Float, Float>? =
    when (preset) {
        "warm" -> Triple(0.05f, 1.05f, 1.2f)
        "cold" -> Triple(-0.02f, 1.05f, 0.85f)
        "cinematic" -> Triple(-0.03f, 1.15f, 0.9f)
        "bw" -> Triple(0f, 1.1f, 0f)
        else -> null
    }

fun applyFilterPresetToScene(scene: Scene, preset: String): Scene {
    val (b, c, s) = filterPresetValues(preset) ?: return scene
    return scene.copy(brightness = b, contrast = c, saturation = s)
}

fun applyFilterPreset(scenes: List<Scene>, preset: String): List<Scene> =
    scenes.map { applyFilterPresetToScene(it, preset) }

/** Paste adjustments (settings, not media/title) from [source] to all
 *  other scenes; locked targets keep their duration. */
fun pasteAdjustmentsToAll(scenes: List<Scene>, source: Scene): List<Scene> =
    scenes.map { target ->
        if (target.id == source.id) target
        else copySceneSettings(source, target).let {
            if (target.locked) it.copy(duration = target.duration) else it }
    }

/** Fade length actually used for a scene (user setting, capped at half
 *  the scene so fade-in and fade-out never overlap). */
fun transitionFadeMs(requestedSec: Float, sceneDurationMs: Long): Long =
    min((requestedSec.coerceIn(0.2f, 1.5f) * 1000).toLong(),
        sceneDurationMs / 2).coerceAtLeast(1L)

data class NarrationSegment(
    val index: Int, val title: String, val startSec: Int,
    val endSec: Int, val words: Int)

/** Narration plan derived from scenes: title + time range + word count. */
fun narrationSegments(project: VideoProject): List<NarrationSegment> {
    val starts = sceneStartSeconds(project.scenes)
    return project.scenes.mapIndexed { index, scene ->
        NarrationSegment(index, scene.title, starts[index],
            starts[index] + scene.duration, sceneNarrationWords(scene))
    }
}

/** Honest audio check lines from durations/levels only. */
fun audioCheckLines(narrationSec: Int?, musicSec: Int?, scenesSec: Int,
                    narrationVolume: Float, musicVolume: Float,
                    musicTrimStartSec: Int, musicTrimEndSec: Int):
        List<String> {
    val lines = mutableListOf<String>()
    lines += tr("مدة المشاهد: ${formatDuration(scenesSec)}", "Scene duration: ${formatDuration(scenesSec)}")
    lines += tr("الراوي: ", "Narration: ") + if (narrationSec != null)
        tr("${formatDuration(narrationSec)} • المستوى ", "${formatDuration(narrationSec)} • level ") +
            tr("${(narrationVolume * 100).toInt()}٪", "${(narrationVolume * 100).toInt()}%") else tr("غير مرفق", "Not attached")
    lines += tr("الموسيقى: ", "Music: ") + if (musicSec != null)
        tr("${formatDuration(musicSec)} • المستوى ", "${formatDuration(musicSec)} • level ") +
            tr("${(musicVolume * 100).toInt()}٪", "${(musicVolume * 100).toInt()}%") else tr("غير مرفقة", "Not attached")
    val mismatch = audioMismatchSeconds(narrationSec, scenesSec)
    if (mismatch != null) lines +=
        tr("⚠ مدة الراوي تختلف عن المشاهد بنحو $mismatch ثانية", "⚠ The narration length differs from the scenes by about $mismatch seconds")
    if (musicTrimStartSec > 0 || musicTrimEndSec > 0) lines +=
        tr("قصّ الموسيقى: من ${musicTrimStartSec}ث", "Music trim: from ${musicTrimStartSec}s") +
            if (musicTrimEndSec > 0) tr(" إلى ${musicTrimEndSec}ث", " to ${musicTrimEndSec}s")
            else tr(" حتى نهاية المقطع/الفيديو", " up to the end of the clip/video")
    if (musicTrimEndSec in 1..musicTrimStartSec) lines +=
        tr("⚠ نهاية قصّ الموسيقى قبل بدايتها؛ سيُتجاهل حد النهاية", "⚠ The music trim end is before its start; the end limit will be ignored")
    lines += tr("لتحليل الموجة والجهارة والتشويش والصمت فعليًا ", "To actually analyse the waveform, loudness, clipping and silence ") +
        tr("استخدم بطاقة «تحليل الصوت الحقيقي 2.4» أعلاه.", "use the 'Real audio analysis 2.4' card above.")
    return lines
}

/** Music intro/outro segment gain: blends from the intro level to 100%
 *  across the intro segment, and from 100% to the outro level across the
 *  outro segment. Levels are 0..1. */
fun musicSegmentGain(positionMs: Long, totalMs: Long,
                     introMs: Long, outroMs: Long,
                     introGain: Float, outroGain: Float): Float {
    if (totalMs <= 0) return 1f
    var gain = 1f
    if (introMs > 0 && positionMs < introMs) {
        val t = positionMs.toFloat() / introMs
        gain = min(gain, introGain + (1f - introGain) * t)
    }
    if (outroMs > 0 && positionMs > totalMs - outroMs) {
        val t = (positionMs - (totalMs - outroMs)).toFloat() / outroMs
        gain = min(gain, 1f + (outroGain - 1f) * t.coerceIn(0f, 1f))
    }
    return gain.coerceIn(0f, 1f)
}

/** Subtitle style presets on the existing style fields. */
fun applySubtitleStylePreset(project: VideoProject,
                             preset: String): VideoProject =
    when (preset) {
        // هورموزي: large yellow bold look (scale up, dark backing)
        "hormozi" -> project.copy(subtitleColor = "yellow",
            subtitleScale = 1.6f, subtitleBackground = true,
            subtitleBurnIn = true)
        // وثائقي: clean white
        "documentary" -> project.copy(subtitleColor = "white",
            subtitleScale = 1f, subtitleBackground = true)
        // سينمائي: cyan, no backing box
        "cinematic" -> project.copy(subtitleColor = "cyan",
            subtitleScale = 1.15f, subtitleBackground = false)
        else -> project
    }

/** Overlay anchor Y for a subtitle position (bottom/center/top). */
fun subtitlePositionAnchorY(position: String): Float = when (position) {
    "top" -> 0.82f
    "center" -> 0f
    else -> -0.82f
}

/** Split a cue at its time midpoint, splitting its words in half. */
fun splitCue(cues: List<SubtitleCue>, index: Int): List<SubtitleCue> {
    val cue = cues.getOrNull(index) ?: return cues
    if (cue.endMs - cue.startMs < 200L) return cues
    val mid = (cue.startMs + cue.endMs) / 2
    val words = cue.text.split(Regex("\\s+")).filter { it.isNotBlank() }
    val (firstText, secondText) = if (words.size >= 2) {
        val half = (words.size + 1) / 2
        words.take(half).joinToString(" ") to
            words.drop(half).joinToString(" ")
    } else cue.text to cue.text
    return cues.toMutableList().apply {
        set(index, cue.copy(endMs = mid, text = firstText))
        add(index + 1, cue.copy(startMs = mid, text = secondText))
    }
}

/** Merge a cue with the next one (times span both, texts joined). */
fun mergeCueWithNext(cues: List<SubtitleCue>,
                     index: Int): List<SubtitleCue> {
    val cue = cues.getOrNull(index) ?: return cues
    val next = cues.getOrNull(index + 1) ?: return cues
    return cues.toMutableList().apply {
        set(index, SubtitleCue(cue.startMs, max(cue.endMs, next.endMs),
            (cue.text + " " + next.text).trim()))
        removeAt(index + 1)
    }
}

/** Shift cues from [fromIndex] to the end by [deltaMs] (clamped at 0). */
fun shiftCuesFrom(cues: List<SubtitleCue>, fromIndex: Int,
                  deltaMs: Long): List<SubtitleCue> =
    cues.mapIndexed { index, cue ->
        if (index < fromIndex) cue else {
            val start = max(0L, cue.startMs + deltaMs)
            cue.copy(startMs = start,
                endMs = start + max(100L, cue.endMs - cue.startMs))
        }
    }

private fun formatVttTime(ms: Long): String {
    val safe = max(0L, ms)
    return String.format(Locale.US, "%02d:%02d:%02d.%03d",
        safe / 3600000, (safe % 3600000) / 60000,
        (safe % 60000) / 1000, safe % 1000)
}

/** WebVTT export of the cues. */
fun formatVtt(cues: List<SubtitleCue>): String =
    "WEBVTT\n\n" + cues.sortedBy { it.startMs }.joinToString("\n\n") { cue ->
        "${formatVttTime(cue.startMs)} --> ${formatVttTime(cue.endMs)}\n" +
            cue.text
    } + if (cues.isEmpty()) "" else "\n"

/** Plain-text export: cue texts only, one per line. */
fun formatSubtitleTxt(cues: List<SubtitleCue>): String =
    cues.sortedBy { it.startMs }.joinToString("\n") { it.text } +
        if (cues.isEmpty()) "" else "\n"

/** Platform export presets on the existing resolution/fps/bitrate fields. */
fun applyPlatformPreset(project: VideoProject,
                        preset: String): VideoProject = when (preset) {
    "youtube" -> project.copy(platform = "YouTube 16:9",
        resolution = "1080", fps = 30, bitrateMbps = 16)
    "shorts" -> project.copy(platform = "Shorts 9:16",
        resolution = "1080", fps = 30, bitrateMbps = 12)
    "tiktok" -> project.copy(platform = "TikTok 9:16",
        resolution = "1080", fps = 30, bitrateMbps = 12)
    "facebook" -> project.copy(platform = "Facebook 16:9",
        resolution = "720", fps = 30, bitrateMbps = 8)
    else -> project
}

data class ExportHistoryStats(
    val count: Int, val totalBytes: Long, val lastTimestampMs: Long)

fun exportHistoryStats(history: List<ExportRecord>): ExportHistoryStats =
    ExportHistoryStats(history.size, history.sumOf { it.sizeBytes },
        history.maxOfOrNull { it.timestampMs } ?: 0L)

/** Export filename (no extension) from the chosen template. */
fun exportFileName(project: VideoProject, template: String,
                   dateString: String): String {
    val safeTitle = project.title.trim().ifBlank { "video" }
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .replace(Regex("\\s+"), "_")
    val ratio = if (project.platform.contains("9:16")) "9x16" else "16x9"
    return when (template) {
        "project" -> safeTitle
        "date_project" -> "${dateString}_$safeTitle"
        "project_platform" -> "${safeTitle}_$ratio"
        else -> "${safeTitle}_$dateString" // project_date
    }
}

/** Quick QC checks (pure, no file IO): label to passed. */
fun qcCheckResults(project: VideoProject): List<Pair<String, Boolean>> {
    val cues = parseSrt(project.subtitlesSrt).first
    return listOf(
        "يوجد مشهد واحد على الأقل" to project.scenes.isNotEmpty(),
        "كل المشاهد لها وسائط" to (project.scenes.isNotEmpty() &&
            project.scenes.all {
                it.imageUri.isNotBlank() || it.videoUri.isNotBlank() }),
        "نص التعليق مكتوب" to project.narration.isNotBlank(),
        "التعليق الصوتي مرفق" to project.narrationAudioUri.isNotBlank(),
        "الموسيقى مرفقة" to project.musicAudioUri.isNotBlank(),
        "الترجمة جاهزة عند الحرق" to
            (!project.subtitleBurnIn || cues.isNotEmpty()),
        "الوسوم مكتوبة للنشر" to parseTags(project.tags).isNotEmpty(),
        "كل المشاهد معتمدة توليديًا" to (project.scenes.isNotEmpty() &&
            approvedSceneCount(project.scenes) == project.scenes.size),
        "لا مقاطع ضعيفة الجودة" to
            scenesWithFailedQuality(project).isEmpty()
    )
}

/** English rendering of a QC check label. The Arabic label stays the logic
 *  key used by sectionForQcIssue/qcSceneIndex, so this only affects display. */
fun qcLabelEn(labelAr: String): String = when {
    labelAr.startsWith("يوجد مشهد واحد") -> "At least one scene"
    labelAr.startsWith("كل المشاهد لها وسائط") -> "Every scene has media"
    labelAr.startsWith("نص التعليق مكتوب") -> "Narration text written"
    labelAr.startsWith("التعليق الصوتي مرفق") -> "Voice-over attached"
    labelAr.startsWith("الموسيقى مرفقة") -> "Music attached"
    labelAr.startsWith("الترجمة جاهزة") -> "Captions ready for burn-in"
    labelAr.startsWith("الوسوم مكتوبة") -> "Publishing tags written"
    labelAr.startsWith("كل المشاهد معتمدة") -> "Every scene approved"
    labelAr.startsWith("لا مقاطع ضعيفة") -> "No low-quality clips"
    else -> labelAr
}

/** QC label in the current UI language (display only). */
fun qcLabel(labelAr: String): String =
    if (UiLang.isEnglish) qcLabelEn(labelAr) else labelAr

fun qcScorePercent(checks: List<Pair<String, Boolean>>): Int =
    if (checks.isEmpty()) 0
    else checks.count { it.second } * 100 / checks.size

/** Score from ✓/✗ probe/QC lines. */
fun qcScoreFromLines(lines: List<String>): Int {
    val passed = lines.count { it.startsWith("✓") }
    val failed = lines.count { it.startsWith("✗") }
    return if (passed + failed == 0) 0 else passed * 100 / (passed + failed)
}

/** Ready-to-paste publishing text: title, description, hashtags. */
/** 4.3: honest pre-export audio warnings (pure, unit-tested). */
fun exportAudioWarnings(project: VideoProject): List<String> {
    val warnings = mutableListOf<String>()
    val hasNarrationText = project.narration.isNotBlank() ||
        project.scenes.any { it.voiceText.isNotBlank() }
    val hasSegments = project.voiceSegmentsJson.isNotBlank() &&
        project.voiceSegmentsJson != "[]"
    if (hasNarrationText && project.narrationAudioUri.isBlank() &&
        !hasSegments)
        warnings += tr("يوجد نص تعليق بلا صوت: سيخرج الفيديو صامتًا " +
            "ما لم تولّد التعليق أو تسجّله من قسم الصوت",
            "There is narration text without audio: the video will be silent " +
                "unless you generate or record the narration from the audio section")
    if (project.narrationAudioUri.isNotBlank() && hasSegments)
        warnings += tr("يوجد تعليق كامل ومقاطع صوت مشاهد معًا: " +
            "سيُسمع الاثنان في التصدير؛ احذف أحدهما إن لم تقصد",
            "A full narration and per-scene clips are both present: " +
                "both will play on export; remove one if that is not intended")
    return warnings
}

/** 4.3: export history scoped to one project (pure, unit-tested). */
fun exportHistoryForProject(history: List<ExportRecord>,
                            projectTitle: String): List<ExportRecord> =
    history.filter { it.projectTitle == projectTitle }

/** 4.3: scene indices with no subtitle cue overlapping them. */
fun scenesWithoutCues(project: VideoProject,
                      cues: List<SubtitleCue>): List<Int> =
    project.scenes.indices.filter { index ->
        cueIndicesForScene(cues, project.scenes, index).isEmpty() }

fun buildPublishingText(project: VideoProject): String {
    val sb = StringBuilder()
    sb.appendLine(project.title.ifBlank { tr("فيديو جديد", "New video") })
    sb.appendLine()
    val description = project.narration.trim().ifBlank {
        project.scenes.joinToString(" • ") { it.title } }
    if (description.isNotBlank()) {
        sb.appendLine(description.take(500))
        sb.appendLine()
    }
    val hashtags = parseTags(project.tags).map {
        "#" + it.replace(Regex("\\s+"), "_") }
    val platformTag = when {
        project.platform.contains("9:16") -> tr("#شورتس", "#shorts")
        else -> tr("#يوتيوب", "#youtube")
    }
    sb.appendLine((hashtags + platformTag).distinct().joinToString(" "))
    return sb.toString().trim()
}

/** Character consistency sheet text (empty when nothing is filled). */
fun characterSheetText(project: VideoProject): String {
    val lines = mutableListOf<String>()
    if (project.characterName.isNotBlank())
        lines += tr("الشخصية: ${project.characterName}", "Character: ${project.characterName}")
    if (project.characterAppearance.isNotBlank())
        lines += tr("المظهر: ${project.characterAppearance}", "Appearance: ${project.characterAppearance}")
    if (project.characterClothing.isNotBlank())
        lines += tr("الملابس: ${project.characterClothing}", "Clothing: ${project.characterClothing}")
    if (project.characterVoiceNotes.isNotBlank())
        lines += tr("الصوت: ${project.characterVoiceNotes}", "Voice: ${project.characterVoiceNotes}")
    return lines.joinToString("\n")
}

/** Backup reminder is due when enabled and the last backup is >7 days
 *  old (or never happened). */
fun backupReminderDue(enabled: Boolean, lastBackupMs: Long,
                      nowMs: Long, intervalDays: Int = 7): Boolean =
    enabled && (lastBackupMs <= 0L ||
        nowMs - lastBackupMs >=
            intervalDays.coerceAtLeast(1).toLong() * 24 * 60 * 60 * 1000)

/** Recursive size of a directory (0 when missing). */
fun directorySizeBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    return dir.listFiles()?.sumOf { directorySizeBytes(it) } ?: 0L
}

/** Delete everything inside [dir] (not [dir] itself); returns how many
 *  top-level entries were removed. */
fun clearDirectoryContents(dir: File): Int {
    val children = dir.listFiles() ?: return 0
    var removed = 0
    children.forEach { child ->
        val ok = if (child.isDirectory) child.deleteRecursively()
            else child.delete()
        if (ok) removed++
    }
    return removed
}

/** 4.3: clear cache without deleting exported MP4 app copies or the
 *  in-flight export project file. Returns removed count. */
fun clearCacheContents(dir: File): Int {
    val children = dir.listFiles() ?: return 0
    var removed = 0
    children.forEach { child ->
        if (child.name == "export_project.json" ||
            child.name.endsWith(".mp4", ignoreCase = true))
            return@forEach
        val ok = if (child.isDirectory) child.deleteRecursively()
            else child.delete()
        if (ok) removed++
    }
    return removed
}

/** Full-fidelity single-project JSON (same format as the backup file). */
fun serializeSingleProject(project: VideoProject): String =
    serializeProjects(listOf(project))

/**
 * Import projects from JSON text: accepts the backup/single format
 * (array) and the older lossy single-project object format
 * (snake_case fields from projectToJson).
 */
fun parseImportedProjects(text: String): List<VideoProject> {
    val trimmed = text.trim()
    if (trimmed.startsWith("[")) return parseProjects(trimmed)
    val o = JSONObject(trimmed)
    val sceneArray = o.optJSONArray("scenes") ?: JSONArray()
    val scenes = (0 until sceneArray.length()).map { i ->
        val x = sceneArray.getJSONObject(i)
        Scene(
            title = x.optString("title"),
            duration = x.optInt("duration_seconds", 8).coerceIn(1, 600),
            imagePrompt = x.optString("image_prompt"),
            videoPrompt = x.optString("video_prompt"),
            notes = x.optString("notes"),
            imageUri = x.optString("image_uri"),
            videoUri = x.optString("video_uri"),
            preferredMedia = x.optString("preferred_media", "video"),
            motion = x.optString("motion", "none"),
            transition = x.optString("transition", "cut"),
            motionEasing = normalizeMotionEasing(
                x.optString("motion_easing", "linear")),
            motionIntensity = x.optDouble("motion_intensity", 1.0)
                .toFloat().coerceIn(0f, 2.5f),
            motionSpeed = x.optDouble("motion_speed", 1.0)
                .toFloat().coerceIn(0.25f, 2.5f),
            motionParallax = x.optDouble("motion_parallax", 0.0)
                .toFloat().coerceIn(0f, 1f),
            motionHandheld = x.optDouble("motion_handheld", 0.0)
                .toFloat().coerceIn(0f, 1f),
            motionAtmosphere = normalizeMotionAtmosphere(
                x.optString("motion_atmosphere", "none")),
            status = x.optString("status", "قيد التخطيط"),
            genState = x.optString("gen_state"),
            genPlatform = x.optString("gen_platform"),
            genSentAt = x.optLong("gen_sent_at", 0L))
    }
    return listOf(VideoProject(
        title = o.optString("title").ifBlank { "مشروع مستورد" },
        platform = o.optString("platform", "YouTube 16:9"),
        style = o.optString("visual_style", "سينمائي واقعي"),
        narration = o.optString("narration"),
        narrationAudioUri = o.optString("narration_audio_uri"),
        musicAudioUri = o.optString("music_audio_uri"),
        subtitlesSrt = o.optString("subtitles_srt"),
        scenes = scenes))
}

@Composable
fun SectionHeader(icon: ImageVector, title: String, subtitle: String = "") {
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GoldMedallion(icon, title, size = 50.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) Text(subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    Spacer(Modifier.height(8.dp))
    LatticeStrip(heightDp = 12)
    Spacer(Modifier.height(12.dp))
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String,
               actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Card(Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.40f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
                .copy(alpha = 0.94f))) {
        Column(Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(96.dp).clip(StudioArchShape)
                .background(cinemaBrush())
                .border(1.5.dp, StudioGold.copy(alpha = 0.7f),
                    StudioArchShape),
                contentAlignment = Alignment.Center) {
                YemeniLattice(Modifier.fillMaxSize(), alpha = 0.18f,
                    cellDp = 16)
                GoldMedallion(icon, title, size = 54.dp)
            }
            Text(title, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onAction != null)
                Button(onClick = onAction,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(actionLabel) }
        }
    }
}

// ---------------------------------------------------------------------------
// 2.2 cohesion system: one design language shared by every screen.
// Gold/charcoal tokens, one card shape/border, one cross-link button,
// one dialog title, one editor context header. Incremental extraction:
// existing screens keep their layout, new/shared pieces use these.
// ---------------------------------------------------------------------------
val StudioCardShape = RoundedCornerShape(22.dp) // DESIGN.md lg
val StudioInnerShape = RoundedCornerShape(16.dp) // DESIGN.md md

/** Shared card: same shape, border and inner rhythm on every screen. */
@Composable
fun StudioCard(modifier: Modifier = Modifier, highlighted: Boolean = false,
               content: @Composable ColumnScope.() -> Unit) {
    // Glassmorphism pass: frosted translucent panel (StudioGlass.kt)
    // over the gradient backdrop; opaque flat fill when glass is off.
    Box(modifier.fillMaxWidth()
        .glassPanel(shape = StudioCardShape, highlighted = highlighted)) {
        Column(Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content)
    }
}

/** Shared contextual cross-link button (scene<->subtitles, audio->scenes…). */
@Composable
fun CrossLinkButton(icon: ImageVector, label: String,
                    onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, StudioGold.copy(alpha = 0.75f)),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 8.dp, pressedElevation = 2.dp),
        modifier = modifier.heightIn(min = 52.dp)) {
        Icon(icon, contentDescription = label,
            tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Shared dialog title: gold icon tile + bold title, same everywhere. */
@Composable
fun StudioDialogTitle(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GoldMedallion(icon, title, size = 44.dp)
        Text(title, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
    }
}

fun sectionIcon(section: EditorSection): ImageVector = when (section) {
    EditorSection.SCENES -> Icons.Default.Timeline
    EditorSection.AUDIO -> Icons.Default.LibraryMusic
    EditorSection.SUBTITLES -> Icons.Default.Subtitles
    EditorSection.EXPORT -> Icons.Default.SmartDisplay
    EditorSection.PREVIEW -> Icons.Default.Visibility
}

/**
 * 2.2 editor context header, identical at the top of every editor
 * section: breadcrumb back to home, project summary chips, and a
 * section chip row mirroring the bottom navigation.
 */
@Composable
fun EditorContextHeader(project: VideoProject, section: EditorSection,
                        onNavigate: (EditorSection) -> Unit,
                        onBackHome: () -> Unit) {
    StudioCard(highlighted = true) {
        LatticeStrip(heightDp = 12)
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBackHome,
                modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ArrowBack,
                    contentDescription = tr("رجوع إلى قائمة المشاريع", "Back to the projects list"),
                    tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(breadcrumbLabel(project.title, section),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(project.title.ifBlank { tr("مشروع بلا عنوان", "Untitled project") },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            MetaChip(sectionLabel41(section), sectionIcon(section))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            projectSummaryLabels(project).forEach { label ->
                MetaChip(label, Icons.Default.Info)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            editorSections.forEach { item ->
                FilterChip(selected = section == item,
                    onClick = { onNavigate(item) },
                    label = { Text(sectionLabel41(item),
                        fontWeight = if (section == item)
                            FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon = { Icon(sectionIcon(item),
                        contentDescription = sectionLabel41(item),
                        modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioGoldBright,
                        selectedLabelColor = StudioCharcoal,
                        selectedLeadingIconColor = StudioCharcoal))
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** Previous/next section footer: the workflow order is always visible. */
@Composable
fun EditorFooterNav(section: EditorSection,
                    onNavigate: (EditorSection) -> Unit) {
    val previous = previousSection(section)
    val next = nextSection(section)
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (previous != null) CrossLinkButton(
            sectionIcon(previous), tr("السابق: ", "Previous: ") + sectionLabel41(previous),
            onClick = { onNavigate(previous) },
            modifier = Modifier.weight(1f))
        if (next != null) CrossLinkButton(
            sectionIcon(next), tr("التالي: ", "Next: ") + sectionLabel41(next),
            onClick = { onNavigate(next) },
            modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(24.dp))
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { CrashRecovery.install(applicationContext) }
        if (intent?.getBooleanExtra(EXTRA_OPEN_PREVIEW, false) == true)
            ExportState.previewRequested = true
        // 4.1: if first composition fails, show a recoverable error
        // screen instead of closing silently.
        try { setContent { StudioApp() } } catch (_: Throwable) {
            runCatching { setContent {
                MaterialTheme { Text(
                    tr("تعذر بدء الواجهة. أعد تشغيل التطبيق؛ مشاريعك ", "The UI could not start. Restart the app; your projects ") +
                    tr("محفوظة محليًا. / UI failed to start; your ", "are saved locally. / UI failed to start; your ") +
                    "projects are saved locally.",
                    modifier = Modifier.padding(24.dp)) } } }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_PREVIEW, false))
            ExportState.previewRequested = true
    }
    companion object { const val EXTRA_OPEN_PREVIEW = "open_preview" }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioApp() {
    val context = LocalContext.current
    val store = remember { ProjectStore(context) }
    var projects by remember { mutableStateOf(
        sanitizeProjects41(runCatching { store.load() }
            .getOrDefault(emptyList()))) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf(
        if (store.restoredFromBackup)
            tr("استُعيدت مشاريعك من النسخة الاحتياطية التلقائية", "Your projects were restored from the automatic backup") else "") }
    var section by remember { mutableStateOf(EditorSection.SCENES) }
    val systemDark = isSystemInDarkTheme()
    // 1.4: theme + onboarding + hints persisted (fixes 1.3 theme limit)
    val ux = remember { UxPrefs(context) }
    var themeMode by remember { mutableStateOf(
        runCatching { ux.themeMode }.getOrDefault("dark")) }
    // 3.1: user-owned settings (themes, defaults, accessibility...).
    var appSettings by remember { mutableStateOf(
        runCatching { ux.appSettings }.getOrDefault(AppSettings())) }
    var showOnboarding by remember { mutableStateOf(
        runCatching { !ux.onboardingDone }.getOrDefault(false)) }
    var onboardingReopened by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    // 5.1: reference home + bottom taskbar tabs.
    var homeTab by remember { mutableStateOf(HomeTab51.HOME) }
    var pendingAssistantText by remember { mutableStateOf("") }
    var crashInfo by remember { mutableStateOf(
        runCatching {
            val f = CrashRecovery.crashFile(context)
            if (f.exists()) f.readText(Charsets.UTF_8) else ""
        }.getOrDefault("")) }
    var dismissedHints by remember { mutableStateOf(
        runCatching { ux.dismissedHints() }.getOrDefault(emptySet())) }
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Export-completion notification tap: open preview of latest project.
    LaunchedEffect(projects) {
        if (ExportState.previewRequested && projects.isNotEmpty()) {
            ExportState.previewRequested = false
            selectedId = recentProjects(projects, 1).firstOrNull()?.id
            section = EditorSection.PREVIEW
        }
    }
    LaunchedEffect(notice) {
        if (notice.isNotBlank()) { snackbarHost.showSnackbar(notice); notice = "" }
    }
    // System back: editor -> home (never exits the app from the editor).
    BackHandler(enabled = selectedId != null) { selectedId = null }
    BackHandler(enabled = selectedId == null &&
        homeTab != HomeTab51.HOME) { homeTab = HomeTab51.HOME }
    LaunchedEffect(selectedId) {
        if (selectedId != null) ux.lastProjectId = selectedId!!
    }
    val selected = remember(projects, selectedId) {
        projects.firstOrNull { it.id == selectedId } }

    // 1.2: UI state updates instantly, but the disk save is debounced
    // (700 ms after the last edit) so typing in narration/script/subtitle
    // fields and dragging sliders coalesce into one background write
    // instead of a full JSON rewrite per keystroke.
    val saveHandler = remember { Handler(Looper.getMainLooper()) }
    val pendingSave = remember { arrayOfNulls<List<VideoProject>>(1) }
    val saveRunnable = remember {
        Runnable { pendingSave[0]?.let { store.save(it) }; pendingSave[0] = null }
    }
    DisposableEffect(Unit) {
        onDispose {
            saveHandler.removeCallbacks(saveRunnable)
            pendingSave[0]?.let { store.save(it) }
            pendingSave[0] = null
        }
    }
    fun persist(next: List<VideoProject>) {
        projects = next
        pendingSave[0] = next
        saveHandler.removeCallbacks(saveRunnable)
        saveHandler.postDelayed(saveRunnable, 1200)
    }

    // Real undo/redo for editor edits (StudioEditHistory). Records are
    // coalesced, so typing in a text field or dragging a slider becomes one
    // step instead of one step per frame.
    val editHistory = remember { EditHistory<VideoProject>(capacity = 60) }
    var historyProjectId by remember { mutableStateOf<String?>(null) }
    var historyTick by remember { mutableStateOf(0) }
    var showProTools by remember { mutableStateOf(false) }

    // 5.0: persistent export queue (resumed after a kill), audio-only export
    // and portable .avs bundles all live here so the dialog stays declarative.
    var exportQueue by remember { mutableStateOf(ExportQueue()) }
    var queueStatus by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val loaded = runCatching { loadResumedQueue(context) }
            .getOrDefault(ExportQueue() to 0)
        exportQueue = loaded.first
        if (loaded.second > 0) {
            queueStatus = tr("استُكمل ${loaded.second} عنصرًا كان قيد التصدير", "${loaded.second} items that were mid-export were resumed")
        }
    }
    fun persistQueueState(next: ExportQueue) {
        exportQueue = next
        saveQueue(context, next)
    }
    fun runQueueItemAudio(item: QueueItem) {
        val target = projects.firstOrNull { it.id == item.projectId }
        if (target == null) {
            persistQueueState(markQueueFailed(exportQueue, item.projectId,
                tr("المشروع غير موجود في هذا الجهاز", "The project is not on this device")))
            queueStatus = tr("المشروع غير موجود — عُلّم كفاشل", "Project not found - marked as failed")
            return
        }
        persistQueueState(markQueueRunning(exportQueue, item.projectId))
        queueStatus = tr("قيد تصدير «${target.title}»", "Exporting \"${target.title}\"")
        val outFile = File(queueExportDir(context), audioExportFileName(target))
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
        startLocalAudioExport(context, target, outFile,
            onStatus = { queueStatus = it },
            onProgress = { },
            onComplete = { path ->
                persistQueueState(markQueueDone(exportQueue,
                    item.projectId, path))
                queueStatus = tr("تم التصدير: $path", "Exported: $path")
            },
            onFailure = { message ->
                persistQueueState(markQueueFailed(exportQueue,
                    item.projectId, message))
                queueStatus = tr("فشل: $message", "Failed: $message")
            })
        }
    }
    val audioExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/mp4")
    ) { uri ->
        val target = projects.firstOrNull { it.id == selectedId }
        if (uri != null && target != null) {
            val outFile = File(context.cacheDir, "audio_${target.id}.m4a")
            runCatching { outFile.delete() }
            notice = tr("بدأ التصدير الصوتي…", "Audio export started…")
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            startLocalAudioExport(context, target, outFile,
                onStatus = { notice = it },
                onProgress = { },
                onComplete = { path ->
                    val ok = runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            File(path).inputStream().use { input ->
                                input.copyTo(out)
                            }
                        } ?: error("no stream")
                    }.isSuccess
                    runCatching { File(path).delete() }
                    notice = if (ok) tr("تم حفظ الملف الصوتي (.m4a)", "The audio file (.m4a) was saved")
                    else tr("تعذر حفظ الملف الصوتي", "The audio file could not be saved")
                },
                onFailure = { message -> notice = message })
            }
        }
    }
    val bundleExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val target = projects.firstOrNull { it.id == selectedId }
        if (uri != null && target != null) {
            val bytes = runCatching { buildPortableBundle(target) }.getOrNull()
            val ok = bytes != null && runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(bytes)
                } ?: error("no stream")
            }.isSuccess
            notice = if (ok) tr("صُدّرت حزمة .avs (${formatBytes(bytes!!.size.toLong())})", "Exported the .avs bundle (${formatBytes(bytes!!.size.toLong())})")
            else tr("تعذر تصدير الحزمة", "The bundle could not be exported")
        }
    }
    val bundleImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes()
                } ?: error("no stream")
                readPortableBundle(bytes)
            }
            result.onSuccess { contents ->
                val imported = contents.project
                if (imported == null) {
                    notice = tr("حزمة غير صالحة: ", "Invalid bundle: ") +
                        (contents.problems.firstOrNull() ?: tr("لا مشروع داخلها", "no project inside"))
                } else {
                    val fresh = imported.copy(
                        id = UUID.randomUUID().toString(),
                        scenes = imported.scenes.map {
                            it.copy(id = UUID.randomUUID().toString())
                        })
                    persist(listOf(fresh) + projects)
                    selectedId = fresh.id
                    notice = tr("استُوردت «${fresh.title}»", "Imported \"${fresh.title}\"") + when {
                        contents.verified -> tr(" — تحقق السلامة ✓", " - integrity verified ✓")
                        else -> tr(" (تحذير: ${contents.problems.size} مشكلة تحقق)", " (warning: ${contents.problems.size} verification problems)")
                    }
                }
            }.onFailure { notice = tr("تعذرت قراءة الحزمة", "The bundle could not be read") }
        }
    }
    LaunchedEffect(selectedId) {
        val current = projects.firstOrNull { it.id == selectedId }
        if (current != null) {
            editHistory.reset(current)
            historyProjectId = current.id
        } else {
            editHistory.clear()
            historyProjectId = null
        }
        historyTick++
    }
    fun applyProjectEdit(changed: VideoProject) {
        persist(projects.map {
            if (it.id == changed.id)
                changed.copy(updatedAt = System.currentTimeMillis()) else it
        })
        historyTick++
    }
    fun undoEdit() {
        val target = editHistory.undo() ?: return
        applyProjectEdit(target)
        notice = tr("تراجع — ", "Undo - ") + editHistory.currentLabel
    }
    fun redoEdit() {
        val target = editHistory.redo() ?: return
        applyProjectEdit(target)
        notice = tr("إعادة — ", "Redo - ") + editHistory.currentLabel
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val p = projects.firstOrNull { it.id == selectedId }
            if (p != null) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(serializeSingleProject(p)
                            .toByteArray(Charsets.UTF_8))
                    } ?: error("no stream")
                }.isSuccess
                notice = if (ok) tr("تم تصدير بيانات المشروع JSON", "The project JSON was exported")
                    else tr("تعذر تصدير بيانات المشروع", "The project JSON could not be exported")
            }
        }
    }
    // Stage 12: backup / restore all projects as one JSON file.
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(serializeProjects(projects).toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
            }.isSuccess
            if (ok) ux.lastBackupMs = System.currentTimeMillis()
            notice = if (ok) tr("تم حفظ النسخة الاحتياطية (${projects.size} مشروع)", "Backup saved (${projects.size} projects)")
                     else tr("تعذر حفظ النسخة الاحتياطية", "The backup could not be saved")
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use {
                    readTextCapped(it) ?: error("too large")
                } ?: error("no stream")
                parseImportedProjects(text)
            }
            result.onSuccess { imported ->
                // Fresh ids so restoring never overwrites existing projects.
                val fresh = imported.map { p ->
                    p.copy(id = UUID.randomUUID().toString(),
                        scenes = p.scenes.map { it.copy(id = UUID.randomUUID().toString()) })
                }
                persist(sanitizeProjects41(fresh + projects))
                val linked = fresh.sumOf { mediaBinEntries(it).size }
                notice = tr("تمت استعادة ${fresh.size} مشروع", "Restored ${fresh.size} projects") +
                    if (linked > 0) tr("؛ فيها $linked رابط وسيط — ", "; $linked of them hold a media link - ") +
                        tr("تحقق منها في مكتبة وسائط كل مشروع وأعد ", "check them in each project's media library and ") +
                        tr("ربط ما نُقل أو حُذف", "re-link whatever was moved or deleted") else ""
            }.onFailure {
                notice = tr("تعذرت الاستعادة: الملف غير صالح", "Restore failed: the file is not valid")
            }
        }
    }

    val useDark = when (themeMode) { "dark" -> true; "light" -> false; else -> systemDark }
    // 3.1: apply the user's theme/accent/density/animations instantly.
    SideEffect { StudioPalette.apply(appSettings, useDark) }
    // 4.1: UI language (Arabic RTL / English LTR) applies instantly.
    SideEffect { UiLang.apply(appSettings.language) }
    val activeTheme = themeById(appSettings.themeId)
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        @Suppress("DEPRECATION")
        window.statusBarColor =
            (if (useDark) activeTheme.ink else activeTheme.lightBackground)
                .toArgb()
        @Suppress("DEPRECATION")
        window.navigationBarColor =
            (if (useDark) activeTheme.surfaceDark else activeTheme.lightSurface)
                .toArgb()
    }
    MaterialTheme(
        colorScheme = studioColorScheme(appSettings, useDark),
        typography = studioTypography(appSettings.fontScale),
        // 4.2 DESIGN.md radii: sm 10 / md 16 / lg 22 / xl 28.
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp))
    ) {
      CompositionLocalProvider(LocalLayoutDirection provides
            if (appSettings.language == "en") LayoutDirection.Ltr
            else LayoutDirection.Rtl) {
        Scaffold(
            // Transparent shell: the glass gradient backdrop (below)
            // shows through every display screen.
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHost) { data ->
                Snackbar(snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                        .copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(18.dp)) } },
            bottomBar = {
                // 5.1 taskbar at home; editor keeps its section nav.
                if (selected != null) FloatingSectionNav(section) {
                    section = it }
                else Taskbar51(homeTab) { homeTab = it }
            },
            topBar = {
              Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                            .copy(alpha = glassTopBarAlpha(
                                StudioPalette.glassEnabled)),
                        titleContentColor = MaterialTheme.colorScheme.onBackground),
                    title = { Text(if (selected == null) tr("استوديو الفيديو العربي", "Arabic Video Studio") else selected.title,
                        fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        if (selected != null) IconButton(onClick = { selectedId = null }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = tr("رجوع", "Back"))
                        } else GoldMedallion(Icons.Default.Movie,
                            tr("استوديو الفيديو العربي", "Arabic Video Studio"), size = 40.dp,
                            modifier = Modifier.padding(start = 12.dp))
                    },
                    actions = {
                        IconButton(onClick = {
                            onboardingReopened = true; showOnboarding = true }) {
                            Icon(Icons.Default.Help, contentDescription = tr("دليل الاستخدام", "User guide"))
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = tr("الإعدادات", "Settings"))
                        }
                        IconButton(onClick = {
                            themeMode = if (useDark) "light" else "dark"
                            ux.themeMode = themeMode }) {
                            Icon(if (useDark) Icons.Default.LightMode
                                else Icons.Default.DarkMode,
                                contentDescription = if (useDark)
                                    tr("الوضع الفاتح", "Light mode") else tr("الوضع الداكن", "Dark mode"))
                        }
                        if (selected != null) {
                            // Real undo/redo of editor edits.
                            val ready = historyTick
                            IconButton(onClick = { undoEdit() },
                                enabled = ready >= 0 && editHistory.canUndo) {
                                Icon(Icons.Default.Undo,
                                    contentDescription = undoLabel(editHistory))
                            }
                            IconButton(onClick = { redoEdit() },
                                enabled = ready >= 0 && editHistory.canRedo) {
                                Icon(Icons.Default.Redo,
                                    contentDescription = redoLabel(editHistory))
                            }
                            IconButton(onClick = { showProTools = true }) {
                                Icon(Icons.Default.Tune,
                                    contentDescription = tr("الاستوديو الاحترافي",
                                        "Professional studio"))
                            }
                        }
                        if (selected != null) IconButton(onClick = {
                            exportLauncher.safeLaunch("${selected.title.replace(" ", "_")}.json")
                        }) { Icon(Icons.Default.FileDownload, contentDescription = tr("تصدير بيانات المشروع JSON", "Export the project JSON")) }
                    }
                )
                LatticeStrip(heightDp = 10)
              }
            },
            floatingActionButton = {
                if (selected == null && homeTab == HomeTab51.PROJECTS) FloatingActionButton(
                    onClick = { showNew = true },
                    containerColor = StudioGoldBright.copy(alpha = 0.92f),
                    contentColor = StudioCharcoal,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.size(62.dp)
                        .border(1.5.dp, StudioBronze.copy(alpha = 0.7f),
                            RoundedCornerShape(20.dp))) {
                    Icon(Icons.Default.Add, contentDescription = tr("مشروع جديد", "New project"))
                }
            }
        ) { padding ->
          // Frosted-glass backdrop behind every display screen
          // (assistant home, dashboard, editor sections, preview).
          Box(Modifier.fillMaxSize()) {
            GlassBackdrop(Modifier.matchParentSize(), dark = useDark)
            Box(Modifier.fillMaxSize()) {
            if (selected == null && homeTab == HomeTab51.HOME) {
                // 5.1 reference home: manual card, talk card, tools.
                ReferenceHome51(
                    projects = projects, padding = padding,
                    onManualStart = { showNew = true },
                    onAssistantText = { text ->
                        pendingAssistantText = text
                        homeTab = HomeTab51.CHAT },
                    onTool = { tool ->
                        val target = tool.section
                        val latest = projects.firstOrNull()
                        when {
                            target == null -> homeTab = HomeTab51.CHAT
                            latest != null -> {
                                selectedId = latest.id; section = target }
                            else -> showNew = true
                        } },
                    onOpenProject = { id ->
                        selectedId = id; section = EditorSection.SCENES })
            } else if (selected == null && homeTab == HomeTab51.CHAT) {
                AssistantHome(
                    projects = projects, padding = padding,
                    onCreateProject = { created ->
                        persist(listOf(applyAppSettingsToProject(
                            created, appSettings)) + projects) },
                    onUpdateProject = { changed ->
                        persist(projects.map {
                            if (it.id == changed.id) changed.copy(
                                updatedAt = System.currentTimeMillis())
                            else it }) },
                    onOpenProject = { id, sec ->
                        selectedId = id; section = sec },
                    onAdvancedHome = { homeTab = HomeTab51.PROJECTS },
                    initialInput = pendingAssistantText,
                    onInitialInputConsumed = {
                        pendingAssistantText = "" })
            } else if (selected == null &&
                homeTab == HomeTab51.SETTINGS) {
                // 5.1 «حسابي»: settings/guide/theme, all real screens.
                Column(Modifier.fillMaxSize().padding(padding)
                    .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(tr("حسابي والإعدادات", "Account & settings"),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold)
                    Text(tr("كل شيء محلي على هاتفك — لا حساب ولا أرصدة",
                            "Everything is local — no account, no credits"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Deep3DButton51(tr("الإعدادات الكاملة", "Full settings"),
                        Icons.Default.Settings, Modifier.fillMaxWidth()) {
                        showSettings = true }
                    Deep3DButton51(tr("دليل الاستخدام", "User guide"),
                        Icons.Default.Help, Modifier.fillMaxWidth()) {
                        onboardingReopened = true; showOnboarding = true }
                    Deep3DButton51(
                        if (useDark) tr("الوضع الفاتح", "Light mode")
                        else tr("الوضع الداكن", "Dark mode"),
                        if (useDark) Icons.Default.LightMode
                        else Icons.Default.DarkMode,
                        Modifier.fillMaxWidth()) {
                        themeMode = if (useDark) "light" else "dark"
                        ux.themeMode = themeMode }
                    Deep3DButton51(tr("مشاريعي", "My projects"),
                        Icons.Default.FolderOpen, Modifier.fillMaxWidth()) {
                        homeTab = HomeTab51.PROJECTS }
                }
            } else if (selected == null) {
                Box {
                Dashboard(projects, padding, notice,
                    onOpen = { selectedId = it; section = EditorSection.SCENES },
                    onDelete = { id ->
                        val deleted = projects.firstOrNull { it.id == id }
                        val before = projects
                        persist(projects.filterNot { it.id == id })
                        if (deleted != null) scope.launch {
                            val result = snackbarHost.showSnackbar(
                                tr("حُذف «${deleted.title}»", "Deleted \"${deleted.title}\""), actionLabel = tr("تراجع", "Undo"),
                                duration = SnackbarDuration.Long)
                            if (result == SnackbarResult.ActionPerformed)
                                persist(before)
                        }
                    },
                    onDuplicate = { id ->
                        val src = projects.firstOrNull { it.id == id }
                        if (src != null) {
                            persist(listOf(cloneProject(src)) + projects)
                            notice = tr("نُسخ المشروع؛ روابط الوسائط مشتركة " +
                                "بين النسختين وقد تحتاج إعادة ربط إن " +
                                "نُقلت الملفات الأصلية",
                                "Project duplicated; the media links are shared " +
                                    "between both copies and may need re-linking " +
                                    "if the original files were moved")
                        }
                    },
                    onToggleArchive = { id ->
                        persist(projects.map {
                            if (it.id == id)
                                it.copy(archived = !it.archived) else it })
                    },
                    backupReminder = backupReminderDue(
                        appSettings.backupReminder, ux.lastBackupMs,
                        System.currentTimeMillis(),
                        appSettings.backupIntervalDays),
                    backupIntervalDays = appSettings.backupIntervalDays,
                    onBackup = { backupLauncher.safeLaunch("arabic-video-studio-backup.json") },
                    onRestore = { restoreLauncher.safeLaunch(arrayOf("application/json", "text/*")) },
                    onNew = { showNew = true })
                RaisedButton(tr("الرئيسية", "Home"),
                    Icons.Default.Home,
                    Modifier.align(Alignment.TopStart)
                        .padding(padding).padding(12.dp),
                    primary = false) { homeTab = HomeTab51.HOME }
                }
            } else {
                ProjectEditor(
                    project = selected,
                    section = section,
                    onNavigate = { section = it },
                    modifier = Modifier.padding(padding),
                    onChange = { changed ->
                        val previous = projects.firstOrNull { it.id == changed.id }
                        if (previous != null && previous != changed) {
                            if (historyProjectId != changed.id) {
                                editHistory.reset(previous)
                                historyProjectId = changed.id
                            }
                            editHistory.recordCoalesced(tr("تعديل", "Edit"), changed)
                        }
                        applyProjectEdit(changed)
                    },
                    onBackHome = { selectedId = null },
                    onAssistant = { selectedId = null
                        homeTab = HomeTab51.CHAT },
                    dismissedHints = dismissedHints,
                    onDismissHint = { sec ->
                        ux.dismissHint(sec); dismissedHints = ux.dismissedHints() },
                    appSettings = appSettings,
                    onUndoNotice = { message, undo ->
                        scope.launch {
                            val result = snackbarHost.showSnackbar(message,
                                actionLabel = tr("تراجع", "Undo"),
                                duration = SnackbarDuration.Long)
                            if (result == SnackbarResult.ActionPerformed) undo()
                        }
                    }
                )
            }
            }
          }
        }

        if (showNew) NewProjectDialog(
            defaultPlatform = appSettings.defaultPlatform,
            onDismiss = { showNew = false },
            onCreate = { created ->
                // 3.1: every production/audio/subtitle default the user
                // chose in settings lands on the new project.
                val p = applyAppSettingsToProject(created, appSettings)
                persist(listOf(p) + projects)
                selectedId = p.id
                section = EditorSection.SCENES
                showNew = false
            }
        )
        if (shouldShowOnboarding(ux.onboardingDone, onboardingReopened) &&
            showOnboarding) OnboardingDialog(
            onFinish = {
                ux.onboardingDone = true
                onboardingReopened = false; showOnboarding = false })
        if (crashInfo.isNotBlank()) AlertDialog(
            onDismissRequest = {
                runCatching { CrashRecovery.crashFile(context).delete() }
                crashInfo = "" },
            icon = { Icon(Icons.Default.Warning,
                contentDescription = tr("استرداد بعد عطل", "Crash recovery")) },
            title = { StudioDialogTitle(Icons.Default.Warning, tr("استرداد بعد إغلاق غير متوقع", "Recovery after an unexpected close")) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("أُغلق التطبيق فجأة في المرة الماضية. مشاريعك " +
                    "محفوظة محليًا بحفظ ذري مع نسخة احتياطية، ولم يُفقد شيء " +
                    "بإذن الله.\n\n",
                    "The app closed abruptly last time. Your projects are " +
                        "stored locally with atomic writes and a backup, so " +
                        "nothing was lost.\n\n") +
                    crashInfo.lineSequence().take(12)
                        .joinToString("\n")) } },
            confirmButton = {
                val lastId = ux.lastProjectId
                if (projects.any { it.id == lastId }) TextButton(onClick = {
                    selectedId = lastId; section = EditorSection.SCENES
                    runCatching { CrashRecovery.crashFile(context).delete() }
                    crashInfo = "" },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("فتح آخر مشروع", "Open the last project")) }
            },
            dismissButton = { TextButton(onClick = {
                runCatching { CrashRecovery.crashFile(context).delete() }
                crashInfo = "" },
                modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("حسنًا", "OK")) } })
        if (showProTools && selected != null) {
            val current = selected!!
            StudioProToolsDialog(
                project = current,
                onApply = { changed ->
                    if (historyProjectId != changed.id) {
                        editHistory.reset(changed)
                        historyProjectId = changed.id
                    } else {
                        editHistory.recordCoalesced(tr("أدوات احترافية", "Pro tools"), changed)
                    }
                    applyProjectEdit(changed)
                },
                onClose = { showProTools = false },
                onAudioExport = {
                    audioExportLauncher.safeLaunch(
                        audioExportFileName(current))
                },
                onBundleExport = {
                    bundleExportLauncher.safeLaunch(bundleFileName(current))
                },
                onBundleImport = {
                    bundleImportLauncher.safeLaunch(
                        arrayOf("application/zip", "application/octet-stream"))
                },
                queue = exportQueue,
                queueStatus = queueStatus,
                onQueueAdd = {
                    persistQueueState(enqueueProject(exportQueue, current))
                    queueStatus = tr("أُضيف «${current.title}» إلى الطابور", "Added \"${current.title}\" to the queue")
                },
                onQueueNext = {
                    val next = exportQueue.nextPending()
                    if (next == null) queueStatus = tr("لا عنصر في الانتظار", "No item is pending")
                    else runQueueItemAudio(next)
                },
                onQueueRetry = {
                    val (retried, count) = retryFailedQueue(exportQueue)
                    persistQueueState(retried)
                    queueStatus = tr("أُعيدت $count محاولة إلى الانتظار", "$count attempts were reset to pending")
                },
                onQueueClearFinished = {
                    persistQueueState(dropFinishedQueue(exportQueue))
                    queueStatus = tr("أُفرغت العناصر المنتهية", "Finished items were cleared")
                },
                onQueueRemove = { projectId ->
                    persistQueueState(removeQueueItem(exportQueue, projectId))
                    queueStatus = tr("أُزيل عنصر من الطابور", "An item was removed from the queue")
                })
        }
        if (showSettings) SettingsControlCenter(ux, appSettings, useDark,
            themeMode,
            onSettingsChange = { appSettings = it; ux.appSettings = it },
            onThemeMode = { themeMode = it; ux.themeMode = it },
            onResetHints = { ux.resetHints(); dismissedHints = emptySet() },
            onDismiss = { showSettings = false },
            onOpenGuide = { showSettings = false
                onboardingReopened = true; showOnboarding = true })
      }
    }
}

@Composable
fun OnboardingDialog(onFinish: () -> Unit) {
    var slide by remember { mutableStateOf(0) }
    val (title, body, kind) = onboardingSlides.safeGet41(slide)
        ?: onboardingSlides.first()
    AlertDialog(
        onDismissRequest = onFinish,
        icon = { OnboardingArt(kind,
            Modifier.fillMaxWidth().height(190.dp)) },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(body)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    onboardingSlides.indices.forEach { i ->
                        Box(Modifier.size(if (i == slide) 12.dp else 8.dp)
                            .background(if (i == slide)
                                MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(50)))
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    editorSections.forEach { item ->
                        MetaChip(sectionLabel41(item), sectionIcon(item)) }
                }
                Text(tr("خطوة ${slide + 1} من ${onboardingSlides.size}",
                        "Step ${slide + 1} of ${onboardingSlides.size}"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (slide < onboardingSlides.lastIndex) slide++ else onFinish()
            }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (slide < onboardingSlides.lastIndex)
                        tr("التالي", "Next") else tr("ابدأ الإنتاج", "Start creating"))
            }
        },
        dismissButton = {
            TextButton(onClick = onFinish,
                modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("تخطي", "Skip")) }
        })
}

@Composable
fun Dashboard(
    projects: List<VideoProject>, padding: PaddingValues, notice: String,
    onOpen: (String) -> Unit, onDelete: (String) -> Unit,
    onDuplicate: (String) -> Unit, onBackup: () -> Unit, onRestore: () -> Unit,
    onNew: () -> Unit = {},
    onToggleArchive: (String) -> Unit = {},
    backupReminder: Boolean = false,
    backupIntervalDays: Int = 7
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<VideoProject?>(null) }
    var statsProject by remember { mutableStateOf<VideoProject?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf("recent") }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val visible = remember(projects, query, sortMode, showArchived) {
        filterAndSortProjects(visibleProjects(projects, showArchived),
            query, sortMode) }
    val exportHistory = remember(projects) {
        ExportHistoryStore(context).load() }
    val totalScenes = remember(projects) {
        projects.sumOf { it.scenes.size } }
    val totalDurationSec = remember(projects) {
        projects.sumOf { p -> p.scenes.sumOf { it.duration } } }
    Column(Modifier.fillMaxSize().padding(padding)
        .padding(horizontal = adaptiveScreenPadding(), vertical = 16.dp)) {
        // 1.5 branded home header: gold gradient, app motif, live stats.
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
            .background(cinemaBrush())
            .border(1.5.dp, StudioGold.copy(alpha = 0.65f),
                RoundedCornerShape(30.dp))) {
            YemeniLattice(Modifier.fillMaxWidth().height(120.dp),
                alpha = 0.13f, cellDp = 22)
            GlobalSkyline41(Modifier.fillMaxWidth().height(118.dp)
                .align(Alignment.BottomCenter))
            Column(Modifier.padding(20.dp)
                .padding(bottom = 74.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoldMedallion(Icons.Default.Movie,
                        tr("استوديو الفيديو العربي", "Arabic Video Studio"), size = 58.dp)
                    Column {
                        Text(tr("مساحة إنتاجك", "Your production space"),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEDEAF6))
                        Text(tr("استوديو سينمائي عربي على هاتفك", "A cinematic video studio on your phone"),
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioGoldBright)
                    }
                }
                Text(tr("خطّط، اكتب، قسّم المشاهد، ثم صدّر فيديو MP4 " +
                    "من هاتفك دون خادم ودون إنفاق.",
                    "Plan, write, split the scenes and export an MP4 on your " +
                        "phone - no server and no spend."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFC9C2DE))
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetaChip(tr("${projects.size} مشروع", "${projects.size} projects"), Icons.Default.VideoLibrary)
                    MetaChip(tr("$totalScenes مشهد", "$totalScenes scenes"),
                        Icons.Default.Timeline)
                    MetaChip(formatDuration(totalDurationSec),
                        Icons.Default.Speed)
                    MetaChip(tr("إنتاج محلي ١٠٠٪", "100% local"), Icons.Default.CloudOff)
                }
                // 2.2 workflow strip: the whole app in one glance.
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    editorSections.forEachIndexed { index, item ->
                        if (index > 0) Text("‹",
                            color = StudioGoldBright,
                            fontWeight = FontWeight.Bold)
                        MetaChip(sectionLabel41(item), sectionIcon(item))
                    }
                }
            }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBackup, enabled = projects.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.Backup, contentDescription = tr("نسخة احتياطية", "Backup"))
                Spacer(Modifier.width(6.dp)); Text(tr("نسخة احتياطية", "Backup"))
            }
            OutlinedButton(onClick = onRestore,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.Restore, contentDescription = tr("استعادة نسخة", "Restore a copy"))
                Spacer(Modifier.width(6.dp)); Text(tr("استعادة نسخة", "Restore"))
            }
            Button(onClick = onNew,
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioGoldBright,
                    contentColor = StudioCharcoal)) {
                Icon(Icons.Default.Add, contentDescription = tr("مشروع جديد", "New project"))
                Spacer(Modifier.width(6.dp)); Text(tr("مشروع جديد", "New project"))
            }
        }
        var showLinkMap by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { showLinkMap = true },
            modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Default.AccountTree,
                contentDescription = tr("فحص ترابط الشاشات",
                    "Check screen linkage"))
            Spacer(Modifier.width(6.dp))
            Text(tr("خريطة ترابط الشاشات", "Screen linkage map"))
        }
        if (showLinkMap) AlertDialog(
            onDismissRequest = { showLinkMap = false },
            title = { Text(tr("ترابط التطبيق بالكامل",
                "Full app linkage")) },
            text = { Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                appLinkMap41.forEach { (screen, links) ->
                    Text("• $screen: $links",
                        style = MaterialTheme.typography.bodySmall)
                }
                Text(tr("كل قسم يصل إلى الأقسام الأخرى من الشريط " +
                    "السفلي وروابط السياق؛ لا شاشة يتيمة.",
                    "Every section reaches the others via the bottom " +
                    "bar and context links; no orphan screen."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary)
            } },
            confirmButton = { TextButton(
                onClick = { showLinkMap = false },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("حسنًا", "OK")) } })
        if (notice.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(notice, color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall)
        }
        if (backupReminder && projects.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            StudioCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Backup,
                        contentDescription = tr("تذكير النسخ الاحتياطي", "Backup reminder"),
                        tint = MaterialTheme.colorScheme.primary)
                    Text(tr("حان وقت النسخة الاحتياطية (فترتك: كل " +
                        "$backupIntervalDays يوم؛ أو لم تأخذ واحدة " +
                        "بعد). احفظ نسخة JSON الآن — روابط الوسائط " +
                        "تُحفظ ولا تُنسخ الملفات نفسها.",
                        "Time for a backup (your interval: every " +
                            "$backupIntervalDays days, or none taken yet). " +
                            "Save a JSON copy now - the media links are stored " +
                            "but the files themselves are not copied."),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(onClick = onBackup,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Backup,
                        contentDescription = tr("نسخة احتياطية الآن", "Back up now"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("نسخة احتياطية الآن", "Back up now"))
                }
            }
        }
        val recent = remember(projects) {
            recentProjects(visibleProjects(projects, false), 5) }
        if (recent.size > 1) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.History, contentDescription = tr("المشاريع الأخيرة", "Recent projects"),
                    modifier = Modifier.size(20.dp))
                Text(tr("أكمل من حيث توقفت", "Continue where you left off"), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { rp ->
                    Card(onClick = { onOpen(rp.id) },
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp,
                            StudioGold.copy(alpha = 0.38f)),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = 3.dp),
                        modifier = Modifier.width(178.dp).heightIn(min = 48.dp)) {
                        Column(Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ProjectThumbnail(rp)
                            Text(rp.title, fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Text("${formatDuration(rp.scenes.sumOf { it.duration })}" +
                                tr(" • ${rp.scenes.size} مشاهد • ${rp.platform}", " • ${rp.scenes.size} scenes • ${rp.platform}"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(query, { query = it },
            label = { Text(tr("بحث في المشاريع", "Search projects")) }, singleLine = true,
            placeholder = { Text(tr("ابحث بالعنوان أو الأسلوب…", "Search by title or style…")) },
            leadingIcon = { Icon(Icons.Default.Search,
                contentDescription = tr("بحث", "Search")) },
            trailingIcon = if (query.isNotEmpty()) {
                { IconButton(onClick = { query = "" },
                    modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close,
                        contentDescription = tr("مسح البحث", "Clear the search")) } }
            } else null,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = showArchived,
                onClick = { showArchived = !showArchived },
                label = { Text(tr("المؤرشفة (${projects.count { it.archived }})", "Archived (${projects.count { it.archived }})")) },
                leadingIcon = { Icon(Icons.Default.Archive,
                    contentDescription = tr("إظهار المؤرشفة", "Show archived"),
                    modifier = Modifier.size(18.dp)) },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StudioGoldBright,
                    selectedLabelColor = StudioCharcoal,
                    selectedLeadingIconColor = StudioCharcoal))
            listOf("recent" to tr("الأحدث", "Newest"), "title" to tr("الاسم", "Name"),
                "scenes" to tr("الأكثر مشاهد", "Most scenes"),
                "ready" to tr("الأقرب للإنتاج", "Closest to production")).forEach { (mode, label) ->
                FilterChip(selected = sortMode == mode,
                    onClick = { sortMode = mode }, label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioGoldBright,
                        selectedLabelColor = StudioCharcoal))
            }
        }
        Spacer(Modifier.height(14.dp))
        if (visible.isEmpty()) {
            EmptyState(Icons.Default.Movie,
                if (projects.isEmpty()) tr("لا توجد مشاريع بعد", "No projects yet")
                else tr("لا نتائج مطابقة للبحث", "No results match the search"),
                if (projects.isEmpty())
                    tr("أنشئ مشروعك الأول أو ابدأ من قالب عام جاهز.", "Create your first project or start from a ready general template.")
                else tr("جرّب كلمة بحث أخرى أو امسح البحث.", "Try another keyword or clear the search."),
                actionLabel = if (projects.isEmpty()) tr("إنشاء مشروع", "Create a project") else tr("مسح البحث", "Clear the search"),
                onAction = if (projects.isEmpty()) onNew else ({ query = "" }))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible, key = { it.id }) { p ->
                    Card(onClick = { onOpen(p.id) },
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp,
                            StudioGold.copy(alpha = 0.34f)),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = 3.dp),
                        modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            ProjectThumbnail(p)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.title, fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(5.dp))
                                Row(Modifier.horizontalScroll(
                                        rememberScrollState()),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(6.dp)) {
                                    MetaChip(formatDuration(
                                        p.scenes.sumOf { it.duration }),
                                        Icons.Default.Speed)
                                    MetaChip(tr("${p.scenes.size} مشاهد", "${p.scenes.size} scenes"),
                                        Icons.Default.Timeline)
                                    MetaChip(p.platform,
                                        Icons.Default.AspectRatio)
                                    MetaChip("${p.scenes.count {
                                        it.imageUri.isNotBlank() ||
                                            it.videoUri.isNotBlank() }}" +
                                        tr("/${p.scenes.size} وسائط جاهزة", "/${p.scenes.size} media ready"),
                                        Icons.Default.CheckCircle)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(p.style,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                if (p.archived ||
                                    parseTags(p.tags).isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Row(Modifier.horizontalScroll(
                                            rememberScrollState()),
                                        horizontalArrangement =
                                            Arrangement.spacedBy(6.dp)) {
                                        if (p.archived) MetaChip(tr("مؤرشف", "Archived"),
                                            Icons.Default.Archive)
                                        parseTags(p.tags).forEach { tag ->
                                            MetaChip("#$tag",
                                                Icons.Default.Info)
                                        }
                                    }
                                }
                                if (p.scenes.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { p.scenes.count {
                                            it.imageUri.isNotBlank() ||
                                                it.videoUri.isNotBlank()
                                        }.toFloat() / p.scenes.size },
                                        modifier = Modifier.fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = StudioGold,
                                        trackColor = MaterialTheme
                                            .colorScheme.surfaceVariant)
                                }
                            }
                            IconButton(onClick = { onOpen(p.id) },
                                modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.PlayArrow,
                                    contentDescription =
                                        tr("فتح محرر ${p.title}", "Open the editor for ${p.title}"),
                                    tint = MaterialTheme
                                        .colorScheme.primary)
                            }
                            IconButton(onClick = { onDuplicate(p.id) },
                                modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.ContentCopy,
                                    contentDescription = tr("تكرار المشروع", "Duplicate the project"))
                            }
                            IconButton(onClick = { statsProject = p },
                                modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Info,
                                    contentDescription =
                                        tr("إحصاءات المشروع", "Project statistics"))
                            }
                            IconButton(onClick = { onToggleArchive(p.id) },
                                modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Archive,
                                    contentDescription = if (p.archived)
                                        tr("إلغاء أرشفة المشروع", "Unarchive the project")
                                        else tr("أرشفة المشروع", "Archive the project"))
                            }
                            IconButton(onClick = { pendingDelete = p },
                                modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = tr("حذف", "Delete"))
                            }
                        }
                    }
                }
            }
        }
    }
    statsProject?.let { target ->
        val stats = projectStats(target,
            exportsCountForProject(exportHistory, target.title))
        AlertDialog(
            onDismissRequest = { statsProject = null },
            icon = { Icon(Icons.Default.Info,
                contentDescription = tr("إحصاءات المشروع", "Project statistics")) },
            title = { StudioDialogTitle(Icons.Default.Info,
                tr("إحصاءات: ${target.title}", "Statistics: ${target.title}")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SummaryRow(tr("المشاهد", "Scenes"), "${stats.scenes}")
                    SummaryRow(tr("وسائط جاهزة", "Media ready"),
                        "${stats.readyMedia}/${stats.scenes}")
                    SummaryRow(tr("مشاهد بلا وسائط", "Scenes without media"), "${stats.missingMedia}")
                    SummaryRow(tr("المدة الإجمالية", "Total duration"),
                        formatDuration(stats.durationSec))
                    SummaryRow(tr("أسطر الترجمة", "Caption cues"), "${stats.subtitleCues}")
                    SummaryRow(tr("مرات التصدير المسجلة", "Recorded exports"),
                        "${stats.exportsCount}")
                    SummaryRow(tr("الوسوم", "Tags"),
                        parseTags(target.tags).joinToString(tr("، ", ", "))
                            .ifBlank { tr("لا وسوم", "No tags") })
                    SummaryRow(tr("الحالة", "Status"),
                        if (target.archived) tr("مؤرشف", "Archived") else tr("نشط", "Active"))
                }
            },
            confirmButton = { Button(onClick = { statsProject = null },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("حسنًا", "OK")) } })
    }
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Default.Warning,
                contentDescription = tr("تأكيد الحذف", "Confirm deletion")) },
            title = { StudioDialogTitle(Icons.Default.Warning, tr("حذف المشروع؟", "Delete the project?")) },
            text = { Text(tr("سيُحذف «${target.title}» من التطبيق. " +
                "ملفات الوسائط الأصلية على هاتفك لا تُمس.",
                "\"${target.title}\" will be deleted from the app. The " +
                    "original media files on your phone are untouched.")) },
            confirmButton = { TextButton(onClick = {
                onDelete(target.id); pendingDelete = null },
                modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("حذف", "Delete")) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("إلغاء", "Cancel")) } })
    }
}

@Composable
fun ProjectThumbnail(project: VideoProject) {
    val context = LocalContext.current
    val uriString = project.scenes.firstOrNull { it.imageUri.isNotBlank() }?.imageUri
    // 1.2: cache-first, downsampled to ~112px; LazyColumn already composes
    // only visible rows, so off-screen thumbnails are never decoded.
    val bitmap by produceState<Bitmap?>(
        uriString?.let { ThumbnailCache.get(it, 112) }, uriString) {
        if (value == null && !uriString.isNullOrBlank()) {
            // 4.1: decode off the main thread (editor-open jank/ANR).
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) {
                decodeDownsampled(context, uriString, 112)
            }?.also { ThumbnailCache.put(uriString, 112, it) }
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
            .border(1.dp, StudioGold.copy(alpha = 0.55f),
                RoundedCornerShape(16.dp))) {
            Image(bmp.asImageBitmap(),
                contentDescription = tr("صورة مصغرة لمشروع ${project.title}", "Thumbnail of the project ${project.title}"),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                listOf(Color.Transparent,
                    StudioCharcoal.copy(alpha = 0.45f)))))
        }
    } else {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(
                StudioGradientStart.copy(alpha = 0.55f), StudioCharcoal)))
            .border(1.dp, StudioGold.copy(alpha = 0.45f),
                RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center) {
            if (!uriString.isNullOrBlank()) {
                // Skeleton while the thumbnail decodes.
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Movie,
                    contentDescription = tr("مشروع بلا صورة مصغرة", "Project without a thumbnail"),
                    tint = StudioGoldBright, modifier = Modifier.size(28.dp))
            }
        }
    }
}


/** 2.1 scene thumbnail for scannable scene cards (same cache as projects). */
@Composable
fun SceneThumbnail(scene: Scene) {
    val context = LocalContext.current
    val uriString = scene.imageUri.ifBlank { null }
    val bitmap by produceState<Bitmap?>(
        uriString?.let { ThumbnailCache.get(it, 112) }, uriString) {
        if (value == null && !uriString.isNullOrBlank()) {
            // 4.1: decode off the main thread (editor-open jank/ANR).
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) {
                decodeDownsampled(context, uriString, 112)
            }?.also { ThumbnailCache.put(uriString, 112, it) }
        }
    }
    val bmp = bitmap
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
        .background(Brush.linearGradient(listOf(
            StudioGradientStart.copy(alpha = 0.55f), StudioCharcoal)))
        .border(1.dp, StudioGold.copy(alpha = 0.45f),
            RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp.asImageBitmap(),
            contentDescription = tr("صورة مصغرة للمشهد ${scene.title}", "Thumbnail of the scene ${scene.title}"),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop)
        else Icon(
            if (scene.videoUri.isNotBlank()) Icons.Default.VideoLibrary
            else Icons.Default.Movie,
            contentDescription = if (scene.videoUri.isNotBlank())
                tr("مشهد فيديو", "Video scene") else tr("مشهد بلا صورة بعد", "Scene without an image yet"),
            tint = StudioGoldBright, modifier = Modifier.size(26.dp))
    }
}

@Composable
fun NewProjectDialog(
    defaultPlatform: String = "YouTube 16:9",
    onDismiss: () -> Unit,
    onCreate: (VideoProject) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf(defaultPlatform) }
    var style by remember { mutableStateOf("سينمائي واقعي") }
    var template by remember { mutableStateOf("blank") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Movie,
            contentDescription = tr("مشروع جديد", "New project")) },
        title = { StudioDialogTitle(Icons.Default.Movie,
            tr("إنشاء مشروع فيديو", "Create video project")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it },
                    label = { Text(tr("عنوان المشروع", "Project title")) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Text(tr("قالب جاهز (مشاهد وأسلوب معدّان مسبقًا)",
                    "Ready template (scenes and style prepared)"))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    templateKinds.forEach { (kind, label) ->
                        if (kind == "recipe_muluk") Text(
                            tr("قوالب يمنية (اختيارية)",
                                "Yemeni templates (optional)"),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary)
                        FilterChip(selected = template == kind,
                            onClick = { template = kind },
                            label = { Text(label, maxLines = 1,
                                overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioGoldBright,
                                selectedLabelColor = StudioCharcoal))
                    }
                }
                Text(templateDescription(template),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                // 4.3: real template preview from the template itself.
                if (template != "blank") {
                    val preview = remember(template) {
                        templateProject(template, "") }
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetaChip(tr("${preview.scenes.size} مشهدًا", "${preview.scenes.size} scenes"),
                            Icons.Default.Timeline)
                        MetaChip(formatDuration(
                            preview.scenes.sumOf { it.duration }),
                            Icons.Default.Speed)
                        MetaChip(preview.platform,
                            Icons.Default.AspectRatio)
                        if (preview.subtitlesSrt.isNotBlank()) MetaChip(
                            tr("ترجمة موقوتة جاهزة", "Timed captions included"), Icons.Default.Subtitles)
                        if (preview.narration.isNotBlank()) MetaChip(
                            tr("نص تعليق جاهز", "Narration text included"), Icons.Default.LibraryMusic)
                    }
                }
                if (template == "blank") {
                Text(tr("المنصة", "Platform"))
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = platform == "YouTube 16:9",
                        onClick = { platform = "YouTube 16:9" },
                        label = { Text("YouTube 16:9") },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioGoldBright,
                            selectedLabelColor = StudioCharcoal))
                    FilterChip(selected = platform == "Shorts 9:16",
                        onClick = { platform = "Shorts 9:16" },
                        label = { Text("Shorts 9:16") },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioGoldBright,
                            selectedLabelColor = StudioCharcoal))
                }
                OutlinedTextField(style, { style = it },
                    label = { Text(tr("الأسلوب البصري", "Visual style")) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val project = if (template == "blank")
                    VideoProject(title = title.trim().ifBlank { tr("مشروع جديد", "New project") },
                        platform = platform, style = style)
                else templateProject(template, title.trim())
                onCreate(project)
            }, modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioGoldBright,
                    contentColor = StudioCharcoal)) {
                    Text(tr("إنشاء", "Create")) }
        },
        dismissButton = { TextButton(onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("إلغاء", "Cancel")) } }
    )
}

@Composable
fun ChoiceRow(label: String, options: List<Pair<String, String>>,
              selected: String, onSelect: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, text) ->
            FilterChip(selected = selected == value,
                onClick = { onSelect(value) }, label = { Text(text,
                    fontWeight = if (selected == value)
                        FontWeight.Bold else FontWeight.Normal) },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StudioGoldBright,
                    selectedLabelColor = StudioCharcoal))
        }
    }
}


// ---------------------------------------------------------------------------
// Project editor: stages 5-11 UI
// ---------------------------------------------------------------------------

@OptIn(UnstableApi::class)
/**
 * 5.0 typing-lag isolation: the editor edits a LOCAL project state, so
 * every keystroke recomposes only the editor — never the app shell,
 * dashboard, or save serialization. Changes sync upward debounced
 * (450 ms) and flush on dispose (back navigation loses nothing).
 */
@Composable
fun ProjectEditor(
    project: VideoProject, modifier: Modifier = Modifier,
    section: EditorSection = EditorSection.SCENES,
    onNavigate: (EditorSection) -> Unit = {},
    dismissedHints: Set<String> = emptySet(),
    onDismissHint: (EditorSection) -> Unit = {},
    onUndoNotice: (String, () -> Unit) -> Unit = { _, _ -> },
    onBackHome: () -> Unit = {},
    onAssistant: () -> Unit = onBackHome,
    appSettings: AppSettings = AppSettings(),
    onChange: (VideoProject) -> Unit
) {
    var local by remember(project.id) { mutableStateOf(project) }
    val latestLocal = rememberUpdatedState(local)
    val latestOnChange = rememberUpdatedState(onChange)
    LaunchedEffect(local) {
        if (local != project) {
            kotlinx.coroutines.delay(450)
            latestOnChange.value(latestLocal.value)
        }
    }
    DisposableEffect(project.id) {
        onDispose { latestOnChange.value(latestLocal.value) }
    }
    ProjectEditorContent(
        project = local, modifier = modifier, section = section,
        onNavigate = onNavigate, dismissedHints = dismissedHints,
        onDismissHint = onDismissHint, onUndoNotice = onUndoNotice,
        onBackHome = onBackHome, onAssistant = onAssistant,
        appSettings = appSettings,
        onChange = { local = it })
}

@OptIn(UnstableApi::class)
@Composable
fun ProjectEditorContent(
    project: VideoProject, modifier: Modifier = Modifier,
    section: EditorSection = EditorSection.SCENES,
    onNavigate: (EditorSection) -> Unit = {},
    dismissedHints: Set<String> = emptySet(),
    onDismissHint: (EditorSection) -> Unit = {},
    onUndoNotice: (String, () -> Unit) -> Unit = { _, _ -> },
    onBackHome: () -> Unit = {},
    onAssistant: () -> Unit = onBackHome,
    appSettings: AppSettings = AppSettings(),
    onChange: (VideoProject) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var exportMessage by remember(project.id) { mutableStateOf("") }
    val narrationPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(project.copy(narrationAudioUri = uri.toString()))
        }
    }
    val musicPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(project.copy(musicAudioUri = uri.toString()))
        }
    }
    val watermarkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(project.copy(watermarkUri = uri.toString()))
        }
    }
    // 2.0 re-link: when a media URI loses permission/file, pick it again.
    var pendingRelink by remember { mutableStateOf<MediaBinEntry?>(null) }
    val relinkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        val entry = pendingRelink
        pendingRelink = null
        if (uri != null && entry != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(relinkMediaEntry(project, entry, uri.toString()))
            exportMessage = tr("أُعيد ربط ${entry.label} بنجاح",
                "${entry.label} was re-linked successfully")
        }
    }
    val promptFileSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(buildPromptPack(project).toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
            }.isSuccess
            exportMessage = if (ok) tr("حُفظ ملف البرومبتات على الهاتف", "The prompt file was saved on the phone")
                else "تعذر حفظ ملف البرومبتات"
        }
    }
    // 1.4 bulk add: pick many images, one scene each.
    val bulkImagesPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri -> runCatching {
                context.contentResolver.takePersistableUriPermission(uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            val added = scenesFromImageUris(
                uris.map { it.toString() }, project.scenes.size,
                durationSec = appSettings.defaultSceneDurationSec,
                motion = appSettings.defaultSceneMotion,
                transition = appSettings.defaultSceneTransition)
            onChange(project.copy(scenes = project.scenes + added))
            exportMessage = tr("أُضيف ${added.size} مشهد من الصور المختارة", "${added.size} scene(s) added from the selected images")
        }
    }
    val srtImporter = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                }
            }.getOrNull()
            if (text != null) onChange(project.copy(subtitlesSrt = text))
            else exportMessage = tr("تعذر قراءة ملف الترجمة", "The caption file could not be read")
        }
    }
    val srtExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(project.subtitlesSrt.toByteArray(Charsets.UTF_8))
            }
        }
    }

    var pendingSubtitleText by remember { mutableStateOf("") }
    val subtitleTextSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(pendingSubtitleText.toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
            }.isSuccess
            exportMessage = if (ok) tr("حُفظ ملف الترجمة على الهاتف", "The caption file was saved on the phone")
                else "تعذر حفظ ملف الترجمة"
        }
    }
    var completedExportPath by remember(project.id) {
        mutableStateOf<String?>(null) }
    val historyStore = remember { ExportHistoryStore(context) }
    var exportHistory by remember { mutableStateOf(historyStore.load()) }
    var probeLines by remember(project.id) {
        mutableStateOf<List<String>>(emptyList()) }
    var lastExportPath by remember(project.id) { mutableStateOf(
        exportHistory.firstOrNull {
            it.projectTitle == project.title &&
                File(it.filePath).exists() }?.filePath) }
    var exporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf<Int?>(null) }
    var cancelRequested by remember { mutableStateOf(false) }
    var exportQueue by remember { mutableStateOf<List<VideoProject>>(emptyList()) }
    var exportingTitle by remember { mutableStateOf("") }
    var exportStartedMs by remember { mutableStateOf(0L) }
    var etaSmoothSec by remember { mutableStateOf<Int?>(null) }
    var pendingValidation by remember { mutableStateOf<ExportValidation?>(null) }
    var pendingBoth by remember { mutableStateOf(false) }
    var pendingQuick by remember { mutableStateOf(false) }
    var qcReport by remember { mutableStateOf<String?>(null) }
    var selectedSceneId by remember(project.id) {
        mutableStateOf<String?>(null) }
    // 2.2: expanded scenes hoisted so switching sections keeps them open.
    var expandedSceneIds by remember(project.id) {
        mutableStateOf<Set<String>>(emptySet()) }
    // 4.3 hoisted so cross-links can reveal scenes beyond page one.
    var visibleSceneCount by remember(project.id) { mutableStateOf(30) }
    var showMore51 by remember(project.id) { mutableStateOf(false) }
    // 5.6 DeepCore: batch duration scale dialog percent (null = closed).
    var pendingScalePercent by remember(project.id) {
        mutableStateOf<Int?>(null) }
    var timelineZoom by rememberSaveable { mutableStateOf(1f) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var previewLabel by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { runCatching { previewPlayer?.release() }
            previewPlayer = null }
    }
    fun toggleAudioPreview(uriString: String, label: String) {
        // 1.2: one reused MediaPlayer instance (reset between sources)
        // instead of allocating/releasing a player per preview.
        val player = previewPlayer ?: MediaPlayer().also { previewPlayer = it }
        if (previewLabel == label) {
            runCatching { if (player.isPlaying) player.pause() else player.start() }
            return
        }
        val ok = runCatching {
            player.reset()
            player.setDataSource(context, Uri.parse(uriString))
            player.setOnCompletionListener { previewLabel = "" }
            player.prepare()
            player.start()
        }.isSuccess
        previewLabel = if (ok) label else ""
        if (!ok) exportMessage = tr("تعذر تشغيل المعاينة الصوتية", "The audio preview could not play")
    }

    val beginExportHolder = remember { arrayOfNulls<(VideoProject) -> Unit>(1) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }
    val mp4Exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("video/mp4")) { uri ->
        val sourcePath = completedExportPath
        if (uri != null && sourcePath != null) {
            runCatching {
                File(sourcePath).inputStream().use { input ->
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        input.copyTo(output)
                    } ?: error(tr("تعذر فتح ملف الحفظ", "The saved file could not be opened"))
                }
            }.onSuccess {
                exportMessage = tr("تم حفظ الفيديو MP4 على الهاتف",
                    "The MP4 video was saved to the phone")
            }
             .onFailure { exportMessage = tr("فشل نسخ الفيديو: ${it.localizedMessage}", "Copying the video failed: ${it.localizedMessage}") }
        }
        completedExportPath = null
    }
    fun beginExport(targetIn: VideoProject = project) {
        // 2.0 real preflight: storage + codec, with 720p fallback.
        // 4.1: codec/storage probing must never crash the editor.
        val preflight = runCatching { preflightExport(context, targetIn) }
            .getOrElse {
                exportMessage = tr("تعذر فحص جهاز التصدير: ", "The export device could not be checked: ") +
                    (it.localizedMessage ?: tr("خطأ غير معروف", "unknown error"))
                return
            }
        val target = preflight.adjustedProject
        if (preflight.availableBytes in 0 until (preflight.estimatedBytes * 12 / 10)) {
            exportMessage = preflight.notes.joinToString("\n")
            exportQueue = emptyList()
            return
        }
        if (preflight.notes.isNotEmpty()) {
            exportMessage = preflight.notes.joinToString("\n")
        }
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching {
                notificationPermission.safeLaunch(
                    android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        exporting = true
        etaSmoothSec = null
        Thread { runCatching { warmMediaCaches(context, target) } }.start()
        exportStartedMs = System.currentTimeMillis()
        cancelRequested = false
        exportProgress = null
        exportingTitle = target.title
        exportMessage = tr("جارٍ تجهيز الفيديو (${target.platform})...", "Preparing the video (${target.platform})…")
        val projectFile = File(context.cacheDir, "export_project.json")
        runCatching {
            projectFile.writeText(
                serializeProjects(listOf(target)), Charsets.UTF_8)
        }.onFailure {
            exporting = false
            exportMessage = tr("تعذر تجهيز بيانات التصدير: ${it.localizedMessage}", "The export data could not be prepared: ${it.localizedMessage}")
            return
        }
        ExportState.reset()
        val intent = Intent(context, ExportService::class.java)
            .putExtra(ExportService.EXTRA_PROJECT_FILE, projectFile.absolutePath)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }.isSuccess
        if (!started) {
            exporting = false
            exportMessage = tr("تعذر بدء خدمة التصدير", "The export service could not start")
            return
        }
        // Poll shared export state until the service finishes.
        val handler = Handler(Looper.getMainLooper())
        val poll = object : Runnable {
            override fun run() {
                exportProgress = ExportState.progress
                etaSmoothSec = smoothEtaSeconds(etaSmoothSec,
                    exportEtaSeconds(
                        System.currentTimeMillis() - exportStartedMs,
                        ExportState.progress))
                if (ExportState.status.isNotBlank()) {
                    exportMessage = ExportState.status
                }
                when {
                    ExportState.resultPath != null -> {
                        val path = ExportState.resultPath!!
                        ExportState.resultPath = null
                        exporting = false
                        exportProgress = null
                        // 3.2: real measured export duration for Settings.
                        PerfLog.record(tr("إنتاج الفيديو", "Producing the video"),
                            System.currentTimeMillis() - exportStartedMs)
                        completedExportPath = path
                        lastExportPath = path
                        runCatching { haptics.performIf(
                            appSettings.haptics,
                            HapticFeedbackType.LongPress) }
                        val outFile = File(path)
                        val displayName = exportFileName(target,
                            target.filenameTemplate,
                            SimpleDateFormat("yyyyMMdd", Locale.US)
                                .format(Date())) + ".mp4"
                        val (pw, ph) = outputSizeFor(
                            target.platform, target.resolution)
                        val expectedSec = target.scenes.filter {
                            it.imageUri.isNotBlank() || it.videoUri.isNotBlank()
                        }.sumOf { it.duration }
                        probeLines = runCatching { probeExportedFile(
                            path, expectedSec, pw, ph) }
                            .getOrDefault(listOf(
                                tr("✗ تعذر فحص الملف المُصدَّر", "✗ The exported file could not be inspected")))
                        exportMessage = tr("اكتمل إنتاج الفيديو، جارٍ حفظه ", "Video production finished, saving it ") +
                            "في معرض الهاتف (Movies/ArabicVideoStudio)..."
                        Thread { runCatching {
                            val mediaUri = saveToMediaStore(
                                context, outFile, displayName)
                            val record = ExportRecord(
                                projectTitle = target.title,
                                filePath = path,
                                mediaUri = mediaUri?.toString() ?: "",
                                sizeBytes = outFile.length(),
                                durationSec = expectedSec,
                                width = pw, height = ph,
                                timestampMs = System.currentTimeMillis())
                            exportHistory = historyStore.add(record, appSettings.exportHistoryLimit)
                            exportMessage = if (mediaUri != null)
                                tr("اكتمل الإنتاج وحُفظ في المعرض: ", "Production finished and saved to the gallery: ") +
                                    "Movies/ArabicVideoStudio/$displayName"
                            else "اكتمل الإنتاج؛ احفظ نسخة من قسم " +
                                "المعاينة (الحفظ التلقائي للمعرض " +
                                "يتطلب أندرويد 10+)"
                        } }.start()
                        val next = exportQueue.firstOrNull()
                        if (next != null) {
                            exportQueue = exportQueue.drop(1)
                            beginExportHolder[0]?.invoke(next)
                        }
                    }
                    ExportState.error != null -> {
                        val message = ExportState.error!!
                        ExportState.error = null
                        exporting = false
                        exportProgress = null
                        exportQueue = emptyList()
                        exportMessage = if (cancelRequested ||
                            ExportState.cancelRequested) tr("أُلغي إنتاج الفيديو", "Video production was cancelled")
                            else "تعذر إنتاج الفيديو: $message"
                    }
                    else -> handler.postDelayed(this, 250)
                }
            }
        }
        handler.postDelayed(poll, 250)
    }

    beginExportHolder[0] = { target -> beginExport(target) }

    fun beginExportBoth() {
        val otherPlatform = if (project.platform.contains("9:16"))
            "YouTube 16:9" else "Shorts 9:16"
        exportQueue = listOf(project.copy(platform = otherPlatform))
        beginExport(project)
    }

    // 1.1 undo/redo for scene edits (in-memory snapshot stacks)
    var undoStack by remember(project.id) { mutableStateOf<List<List<Scene>>>(emptyList()) }
    var redoStack by remember(project.id) { mutableStateOf<List<List<Scene>>>(emptyList()) }
    fun updateScenes(scenes: List<Scene>) {
        if (scenes != project.scenes) {
            undoStack = (undoStack + listOf(project.scenes)).takeLast(50)
            redoStack = emptyList()
        }
        onChange(project.copy(scenes = scenes))
    }
    fun undoScenes() {
        val previous = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        redoStack = redoStack + listOf(project.scenes)
        onChange(project.copy(scenes = previous))
    }
    fun redoScenes() {
        val next = redoStack.lastOrNull() ?: return
        redoStack = redoStack.dropLast(1)
        undoStack = undoStack + listOf(project.scenes)
        onChange(project.copy(scenes = next))
    }

    // Keep the screen awake while exporting or previewing.
    DisposableEffect(exporting, section) {
        val window = (context as? Activity)?.window
        if (exporting || section == EditorSection.PREVIEW) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    // 2.2: one scroll state per section, hoisted above the section
    // switch so each section keeps its scroll position when revisited.
    val scenesScroll = rememberScrollState()
    val audioScroll = rememberScrollState()
    val subtitlesScroll = rememberScrollState()
    val exportScroll = rememberScrollState()
    val previewScroll = rememberScrollState()
    val sectionScroll = when (section) {
        EditorSection.SCENES -> scenesScroll
        EditorSection.AUDIO -> audioScroll
        EditorSection.SUBTITLES -> subtitlesScroll
        EditorSection.EXPORT -> exportScroll
        EditorSection.PREVIEW -> previewScroll
    }
    // 2.2 cross-link target: select + expand a scene, then show scenes.
    fun openSceneAt(index: Int, announce: Boolean = true) {
        project.scenes.getOrNull(index)?.let { target ->
            selectedSceneId = target.id
            expandedSceneIds = expandedSceneIds + target.id
            // 4.3: reveal the target card even beyond the first page.
            if (visibleSceneCount < index + 1)
                visibleSceneCount = index + 1
            if (announce) exportMessage =
                tr("المشهد ${index + 1}: ${target.title} ", "Scene ${index + 1}: ${target.title} ") +
                "محدد وموسّع في قائمة المشاهد"
        }
        onNavigate(EditorSection.SCENES)
    }
    // 5.1 speed: warm media caches in parallel as soon as the editor
    // opens, so preflight/export never wait on cold duration/thumbnail IO.
    LaunchedEffect(project.id) {
        Thread { runCatching { warmMediaCaches(context, project) } }
            .start() }
    Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(sectionScroll)
        .padding(horizontal = adaptiveScreenPadding(), vertical = 16.dp)) {
      // 5.1 reference editor: preview, timeline, audio bar, tool tiles.
      EditorHeader51(project, onNavigate, onAssistant) { index ->
          openSceneAt(index) }
      Spacer(Modifier.height(14.dp))
      EditorContextHeader(project, section, onNavigate, onBackHome)
      // 1.4 first-visit contextual tip per section (dismissible, persisted)
      if (section.name !in dismissedHints) {
          sectionHints[section]?.let { hint ->
              TipBanner(hint) { onDismissHint(section) }
          }
      }
      if (section == EditorSection.SCENES) {
        SectionHeader(Icons.Default.Tune, tr("إعدادات المشروع والمشاهد", "Project & scenes"),
            tr("الاسم والمنصة والأسلوب ونص التعليق، ثم الخط الزمني والمشاهد", "Name, platform and style plus the narration text, then the timeline and scenes"))
        Deep3SummaryCard(tr("الخط الزمني", "Timeline"),
            remember(project) { runCatching { listOf(
                deep3TimelineSummary(project),
                deep3RecipeTagsSummary(project)) }
                .getOrDefault(emptyList()) })
        Spacer(Modifier.height(12.dp))
        DeepPlusAdviceCard(tr("جاهزية المشاهد", "Scene readiness"),
            remember(project) { runCatching {
                deepPlusSceneReadiness(project)
            }.getOrDefault(emptyList()) }) { onNavigate(it.section) }
        Spacer(Modifier.height(12.dp))
        // 5.6 DeepCore: real undo/redo depths + batch duration scaling.
        DeepCoreHistoryCard(undoStack.size, redoStack.size,
            onUndo = { undoScenes() }, onRedo = { redoScenes() })
        Spacer(Modifier.height(12.dp))
        Deep3DButton51(
            tr("تكبير/تصغير مدد كل المشاهد", "Scale all scene durations"),
            Icons.Default.Speed, Modifier.fillMaxWidth()) {
            pendingScalePercent = 125 }
        Spacer(Modifier.height(12.dp))
        val scalePercent = pendingScalePercent
        if (scalePercent != null) {
            val scaled = remember(project.scenes, scalePercent) {
                runCatching {
                    deepenCoreScaledDurations(project.scenes, scalePercent)
                }.getOrDefault(project.scenes.map { it.duration }) }
            AlertDialog(
                onDismissRequest = { pendingScalePercent = null },
                title = { Text(tr("مدد المشاهد جماعيًا", "Scale the scene durations together")) },
                text = { Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("المشاهد المقفلة تحتفظ بمدتها. ", "Locked scenes keep their duration. ") +
                        tr("المدة الكلية: ${project.scenes.sumOf { it.duration }} ", "Total duration: ${project.scenes.sumOf { it.duration }} ") +
                        tr("← ${scaled.sum()} ثانية. التراجع متاح بعد التطبيق.", "→ ${scaled.sum()} seconds. Undo is available after applying."))
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(50, 75, 125, 150, 200).forEach { pct ->
                            FilterChip(selected = scalePercent == pct,
                                onClick = { pendingScalePercent = pct },
                                label = { Text(tr("$pct٪", "$pct%")) },
                                modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                } },
                confirmButton = { Button(onClick = {
                    updateScenes(project.scenes.mapIndexed { i, s ->
                        if (s.locked) s
                        else s.copy(duration = scaled.getOrElse(i) {
                            s.duration }) })
                    exportMessage =
                        tr("طُبّق تكبير المدد $scalePercent٪ (المقفل لم يتغير)", "Duration scaling applied at $scalePercent% (locked scenes unchanged)")
                    pendingScalePercent = null
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("تطبيق", "Apply")) } },
                dismissButton = { TextButton(
                    onClick = { pendingScalePercent = null },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إلغاء", "Cancel")) } })
        }
        val savedTime = remember(project.updatedAt) {
            if (project.updatedAt > 0) SimpleDateFormat("HH:mm:ss", Locale.US)
                .format(Date(project.updatedAt)) else ""
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("حُفظ تلقائيًا على الهاتف", "Autosaved on the phone") +
                if (savedTime.isNotBlank()) tr(" • آخر حفظ $savedTime", " • last save $savedTime") else "",
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary, maxLines = 2)
            TextButton(onClick = { undoScenes() },
                enabled = undoStack.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.Restore, contentDescription = tr("تراجع", "Undo"))
                Text(tr("تراجع", "Undo")) }
            TextButton(onClick = { redoScenes() },
                enabled = redoStack.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.RestartAlt, contentDescription = tr("إعادة", "Redo"))
                Text(tr("إعادة", "Redo")) }
        }
        OutlinedTextField(project.title, { onChange(project.copy(title = it)) },
            label = { Text(tr("اسم المشروع", "Project name")) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        ChoiceRow(tr("المنصة", "Platform"),
            listOf("YouTube 16:9" to "YouTube 16:9",
                "Shorts 9:16" to "Shorts 9:16",
                "TikTok 9:16" to "TikTok 9:16",
                "Facebook 16:9" to "Facebook 16:9"),
            project.platform) { onChange(project.copy(platform = it)) }
        // 5.1: essential fields first; advanced behind «المزيد».
        Deep3DButton51(if (showMore51) tr("إخفاء المزيد", "Hide more")
            else tr("المزيد: الأسلوب والشخصية والوسوم", "More options"),
            Icons.Default.Tune, Modifier.fillMaxWidth()) {
            showMore51 = !showMore51 }
        Spacer(Modifier.height(8.dp))
        if (showMore51) {
        OutlinedTextField(project.style, { onChange(project.copy(style = it)) },
            label = { Text(tr("الأسلوب البصري", "Visual style")) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(project.tags, { onChange(project.copy(tags = it)) },
            label = { Text(tr("وسوم المشروع (افصل بفاصلة)", "Project tags (separate with a comma)")) },
            placeholder = { Text(tr("وثائقي، سفر، تعليم","documentary, travel, education")) },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable {
                    onChange(project.copy(archived = !project.archived)) }) {
            Icon(Icons.Default.Archive,
                contentDescription = tr("أرشفة المشروع", "Archive the project"),
                tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(if (project.archived)
                    tr("المشروع مؤرشف (مخفي من الرئيسية)", "The project is archived (hidden from home)")
                else tr("أرشفة المشروع (إخفاؤه من الرئيسية)", "Archive the project (hide it from home)"),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall)
            Switch(checked = project.archived,
                onCheckedChange = {
                    onChange(project.copy(archived = it)) })
        }
        // 2.3 character consistency sheet, included in the prompt pack.
        StudioCard {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome,
                    contentDescription = tr("ورقة ثبات الشخصية", "Character consistency sheet"),
                    tint = MaterialTheme.colorScheme.primary)
                Text(tr("ورقة ثبات الشخصية", "Character consistency sheet"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
            }
            Text(tr("تُرفق بحزمة البرومبتات لتبقى الشخصية ثابتة في كل مشهد.", "Attached to the prompt pack so the character stays consistent in every scene."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(project.characterName,
                { onChange(project.copy(characterName = it)) },
                label = { Text(tr("اسم الشخصية", "Character name")) },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(project.characterAppearance,
                { onChange(project.copy(characterAppearance = it)) },
                label = { Text(tr("المظهر (وجه، شعر، عمر)", "Appearance (face, hair, age)")) },
                modifier = Modifier.fillMaxWidth(), minLines = 2)
            OutlinedTextField(project.characterClothing,
                { onChange(project.copy(characterClothing = it)) },
                label = { Text(tr("الملابس والألوان", "Clothing and colours")) },
                modifier = Modifier.fillMaxWidth(), minLines = 2)
            OutlinedTextField(project.characterVoiceNotes,
                { onChange(project.copy(characterVoiceNotes = it)) },
                label = { Text(tr("ملاحظات الصوت", "Voice notes")) },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            CharacterReferencesRow(project, onChange,
                onMessage = { exportMessage = it })
        }
        Spacer(Modifier.height(8.dp))
        StyleLockCard(project, onChange)
        Spacer(Modifier.height(8.dp))
        TaifStudioCard(
            project = project,
            onChange = onChange,
            onMessage = { exportMessage = it }
        )
        Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(project.narration, { onChange(project.copy(narration = it)) },
            label = { Text(tr("نص التعليق الصوتي", "Voice-over script")) }, modifier = Modifier.fillMaxWidth(),
            minLines = 4)
        OutlinedButton(onClick = {
            onChange(project.copy(narration = buildNarrationDraft(project)))
        }, enabled = project.scenes.isNotEmpty(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = tr("مسودة تعليق", "Draft a narration"))
            Spacer(Modifier.width(6.dp))
            Text(tr("مسودة تعليق من المشاهد (محلي)", "Draft a narration from the scenes (offline)"))
        }
        // 2.0 narration tools: word count, speaking estimate, teleprompter,
        // find/replace in the script.
        val narrationWords = remember(project.narration) {
            countWords(project.narration) }
        val speakingSec = remember(project.narration) {
            estimateSpeakingSeconds(project.narration) }
        val scenesSec = remember(project.scenes) {
            project.scenes.sumOf { it.duration } }
        Text(tr("نص التعليق: $narrationWords كلمة • قراءته نحو ", "Narration: $narrationWords words • about ") +
            tr("${formatDuration(speakingSec)} بسرعة وثائقية", "${formatDuration(speakingSec)} at a documentary pace") +
            if (scenesSec > 0) tr(" • مدة المشاهد ${formatDuration(scenesSec)}", " • scenes ${formatDuration(scenesSec)}")
            else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        var showTeleprompter by remember { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showTeleprompter = true },
                enabled = project.narration.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.RecordVoiceOver,
                    contentDescription = tr("ملقّن القراءة", "Teleprompter"))
                Spacer(Modifier.width(6.dp)); Text(tr("ملقّن القراءة للتسجيل", "Teleprompter for recording"))
            }
        }
        if (showTeleprompter) TeleprompterDialog(
            text = project.narration,
            onDismiss = { showTeleprompter = false })
        var scriptFind by remember { mutableStateOf("") }
        var scriptReplace by remember { mutableStateOf("") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(scriptFind, { scriptFind = it },
                label = { Text(tr("بحث في النص", "Search the text")) },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(scriptReplace, { scriptReplace = it },
                label = { Text(tr("استبدال بـ", "Replace with")) },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedButton(onClick = {
                val (newText, count) = replaceTextCounted(
                    project.narration, scriptFind, scriptReplace)
                if (count > 0) {
                    onChange(project.copy(narration = newText))
                    exportMessage = tr("استُبدل $count موضع في نص التعليق", "Replaced $count occurrence(s) in the narration text")
                } else exportMessage = tr("لم يُعثر على النص المطلوب", "The requested text was not found")
            }, enabled = scriptFind.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("استبدال الكل", "Replace all"))
            }
        }
        Spacer(Modifier.height(12.dp))

      }
      if (section == EditorSection.EXPORT) {
        SectionHeader(Icons.Default.SmartDisplay, tr("التصدير", "Export"),
            tr("إعدادات الإخراج وإنتاج MP4 وتقرير الجودة", "Output settings, MP4 production and the quality report"))
        // 5.2 deepening pack: project health + next steps (محمد's code).
        val deepenReport = remember(project) {
            runCatching { analyzeProjectDeepen(project) }.getOrNull() }
        if (deepenReport != null) {
            DeepHealthCard(report = deepenReport) { issue ->
                val idx = issue.sceneIndex
                if (idx != null && issue.section == EditorSection.SCENES) {
                    openSceneAt(idx)
                } else {
                    if (idx != null) project.scenes.getOrNull(idx)?.let {
                        selectedSceneId = it.id }
                    onNavigate(issue.section)
                }
            }
            Spacer(Modifier.height(12.dp))
            DeepNextStepsCard(
                steps = remember(project) {
                    runCatching { deepenNextSteps(project) }
                        .getOrDefault(emptyList()) }) { step ->
                val idx = step.sceneIndex
                if (idx != null && step.section == EditorSection.SCENES) {
                    openSceneAt(idx)
                } else {
                    if (idx != null) project.scenes.getOrNull(idx)?.let {
                        selectedSceneId = it.id }
                    onNavigate(step.section)
                }
            }
            Spacer(Modifier.height(12.dp))
            // 5.2 DeepPlus: export advice by device + publishing list.
            DeepPlusAdviceCard(
                tr("نصائح ذكية", "Smart advice"),
                remember(project) { runCatching {
                    listOf(deepPlusExportAdvice(project,
                        readDeviceProfile(context)),
                        deepPlusVoiceCoverage(project),
                        deepPlusSubtitleAdvice(project))
                }.getOrDefault(emptyList()) }) { onNavigate(it.section) }
            Spacer(Modifier.height(12.dp))
            DeepPlusChecklistCard(remember(project) { runCatching {
                deepPlusPublishingChecklist(project)
            }.getOrDefault(emptyList()) })
            Spacer(Modifier.height(12.dp))
            Deep3SummaryCard(tr("دورة المشروع والجودة", "Lifecycle & QC"),
                remember(project) { runCatching { listOf(
                    deep3LifecycleSummary(project),
                    deep3ExportEstimate(project),
                    deep3QcSummary(project)) }
                    .getOrDefault(emptyList()) })
            Spacer(Modifier.height(12.dp))
        }
        // 5.5 DeepExport: mode comparison + recommendation (apply mode),
        // deep preflight with real free space/encoder, cache explanation.
        val deepTier = remember(project.id) {
            runCatching { readDeviceProfile(context).tier }
                .getOrDefault(DeviceTier.MEDIUM) }
        val deepAdvice = remember(project, deepTier) {
            runCatching { deepenExportRecommendedMode(project, deepTier) }
                .getOrNull() }
        if (deepAdvice != null) {
            DeepExportModeCard(
                options = remember(project) { runCatching {
                    deepenExportCompareModes(project) }
                    .getOrDefault(emptyList()) },
                recommendedMode = deepAdvice.mode,
                currentMode = project.renderMode,
                adviceReason = deepAdvice.reason) { mode ->
                onChange(applyRenderMode(project, mode))
                exportMessage = tr("وضع الإنتاج: ${renderModeLabel(mode)}", "Production mode: ${renderModeLabel(mode)}")
            }
            Spacer(Modifier.height(12.dp))
        }
        val deepOutSize = outputSizeFor(project.platform, project.resolution)
        val deepHasEncoder by produceState<Boolean?>(
            null, deepOutSize.first, deepOutSize.second) {
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    preferredH264Encoder(
                        deepOutSize.first, deepOutSize.second) != null
                }.getOrNull() } }
        val deepFreeBytes = remember(project.id) {
            runCatching { availableStorageBytes(context) }
                .getOrDefault(-1L) }
        val deepPreflight = remember(project, deepFreeBytes, deepHasEncoder) {
            runCatching { deepenExportPreflightDeep(
                project,
                freeBytes = deepFreeBytes.takeIf { it >= 0 },
                hasEncoder = deepHasEncoder) }.getOrNull() }
        if (deepPreflight != null) {
            DeepExportPreflightCard(deepPreflight)
            Spacer(Modifier.height(12.dp))
        }
        // 5.6 DeepCore: per-scene export effects plan.
        remember(project) { runCatching {
            deepenCoreEffectPlan(project) }.getOrNull() }
            ?.let { DeepCoreEffectsCard(it) { index -> openSceneAt(index) }
                Spacer(Modifier.height(12.dp)) }
        val deepCachePlan by produceState<DeepExportCachePlan?>(
            null, project) {
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val sizes = (project.scenes.flatMap {
                        listOf(it.imageUri, it.videoUri) } +
                        listOf(project.narrationAudioUri,
                            project.musicAudioUri))
                        .map { if (it.isBlank()) 0L
                            else uriSizeBytes(context, it) }
                    val store = RenderCacheStore(context)
                    val cachedPath = store.lastPath(project.id)
                    deepenExportCachePlan(
                        project = project,
                        mediaSizes = sizes,
                        cachedHash = store.lastHash(project.id),
                        cachedPathBlank = cachedPath.isNullOrBlank(),
                        cachedFileExists = cachedPath != null &&
                            File(cachedPath).exists())
                }.getOrNull() } }
        if (deepCachePlan != null) {
            DeepExportCacheCard(deepCachePlan!!) {
                val cachedPath = runCatching {
                    RenderCacheStore(context).lastPath(project.id)
                }.getOrNull()
                if (cachedPath != null && File(cachedPath).exists()) {
                    lastExportPath = cachedPath
                    completedExportPath = cachedPath
                    val (cw, ch) = outputSizeFor(
                        project.platform, project.resolution)
                    probeLines = probeExportedFile(cachedPath,
                        project.scenes.filter {
                            it.imageUri.isNotBlank() ||
                                it.videoUri.isNotBlank()
                        }.sumOf { it.duration }, cw, ch)
                    exportMessage =
                        tr("أُعيد استخدام النسخة الجاهزة دون ترميز؛ ", "The ready copy was reused without re-encoding; ") +
                            tr("عاينها من قسم المعاينة", "preview it from the preview section")
                    onNavigate(EditorSection.PREVIEW)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        // ---- Export card (stage 9 settings + stage 10 QC) ----
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.4f))) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("إنتاج الفيديو محلياً", "Produce the video locally"), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                val (outW, outH) = outputSizeFor(project.platform, project.resolution)
                val preflight = remember(project.platform, project.resolution,
                    project.fps, project.bitrateMbps,
                    project.scenes.sumOf { it.duration }) {
                    runCatching { preflightExport(context, project) }
                        .getOrElse { ExportPreflight(0L, -1L, null,
                            project, listOf(
                                tr("تعذر فحص جهاز التصدير", "The export device could not be checked"))) } }
                // 2.1 export summary card (existing computed values only).
                Card(Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme
                            .surfaceVariant)) {
                    Column(Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Storage,
                                contentDescription = tr("ملخص التصدير", "Export summary"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp))
                            Text(tr("ملخص الإخراج", "Output summary"),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium)
                        }
                        SummaryRow(tr("الأبعاد", "Dimensions"), "$outW×$outH")
                        SummaryRow(tr("الإطارات", "Frames"), tr("${project.fps} إطار/ثانية", "${project.fps} fps"))
                        SummaryRow(tr("معدل البت", "Bitrate"),
                            if (project.bitrateMbps == 0) tr("تلقائي", "Automatic")
                            else "${project.bitrateMbps} Mbps")
                        SummaryRow(tr("مدة المشاهد الجاهزة", "Duration of the ready scenes"),
                            formatDuration(project.scenes.filter {
                                it.imageUri.isNotBlank() ||
                                    it.videoUri.isNotBlank()
                            }.sumOf { it.duration }))
                        SummaryRow(tr("الحجم التقديري", "Estimated size"),
                            formatBytes(preflight.estimatedBytes))
                        SummaryRow(tr("المساحة الحرة", "Free space"),
                            formatBytes(preflight.availableBytes))
                        SummaryRow(tr("مرمّز H.264", "H.264 encoder"),
                            preflight.encoderName ?: tr("غير مؤكد الدعم", "Support not confirmed"))
                    }
                }
                preflight.notes.forEach { note ->
                    Text("⚠ $note", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error)
                }
                Text(tr("إخراج MP4 بأبعاد $outW×$outH و${project.fps} إطار/ثانية، ", "MP4 output at $outW×$outH and ${project.fps} fps, ") +
                    tr("مع حركة المشاهد وانتقالاتها والصوت والترجمة حسب إعداداتك.", "with scene motion, transitions, audio and captions as configured."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                VideoEngine24Card(project, onChange,
                    onMessage = { exportMessage = it },
                    onReuseCached = { path ->
                        lastExportPath = path
                        completedExportPath = path
                        probeLines = probeExportedFile(path,
                            project.scenes.filter {
                                it.imageUri.isNotBlank() ||
                                    it.videoUri.isNotBlank()
                            }.sumOf { it.duration },
                            outW, outH)
                        exportMessage =
                            tr("أُعيد استخدام النسخة الجاهزة دون ترميز؛ ", "The ready copy was reused without re-encoding; ") +
                                tr("عاينها من قسم المعاينة", "preview it from the preview section")
                        onNavigate(EditorSection.PREVIEW)
                    },
                    onSavePromptPack = {
                        promptFileSaver.safeLaunch(
                            "prompt-pack-${project.title}.txt") })
                Text(tr("إعدادات منصة جاهزة", "Ready platform presets"),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("youtube" to tr("يوتيوب 16:9 ‏1080p30",
                            "YouTube 16:9 1080p30"),
                        "shorts" to tr("شورتس 9:16 ‏1080p30",
                            "Shorts 9:16 1080p30"),
                        "tiktok" to tr("تيك توك 9:16 ‏1080p30",
                            "TikTok 9:16 1080p30"),
                        "facebook" to tr("فيسبوك 16:9 ‏720p30",
                            "Facebook 16:9 720p30"))
                        .forEach { (preset, label) ->
                        OutlinedButton(onClick = {
                            onChange(applyPlatformPreset(project, preset))
                            exportMessage = tr("طُبّق إعداد المنصة: $label", "Platform preset applied: $label")
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(label)
                        }
                    }
                }
                ChoiceRow(tr("الدقة", "Resolution"),
                    listOf("1080" to "1080p", "720" to tr("720p أخف", "720p (lighter)")),
                    project.resolution) { onChange(project.copy(resolution = it)) }
                ChoiceRow(tr("الإطارات", "Frames"),
                    listOf("24" to "24", "30" to "30"),
                    project.fps.toString()) {
                        onChange(project.copy(fps = it.toIntOrNull() ?: 30)) }
                ChoiceRow(tr("الجودة (معدل البت)", "Quality (bitrate)"),
                    listOf("0" to tr("تلقائي", "Automatic"), "4" to "4 Mbps", "8" to "8 Mbps",
                        "16" to "16 Mbps"),
                    project.bitrateMbps.toString()) {
                        onChange(project.copy(bitrateMbps = it.toIntOrNull() ?: 0)) }
                ChoiceRow(tr("ملاءمة الإطار", "Frame fitting"),
                    listOf("crop" to tr("ملء وقصّ", "Fill and crop"), "fit" to tr("احتواء كامل", "Fit whole frame"),
                        "stretch" to tr("تمديد", "Stretch")),
                    project.frameLayout) { onChange(project.copy(frameLayout = it)) }
                ChoiceRow(tr("قالب اسم ملف التصدير", "Export file name template"),
                    listOf("project_date" to tr("المشروع_التاريخ", "Project_Date"),
                        "project" to tr("المشروع فقط", "Project only"),
                        "date_project" to tr("التاريخ_المشروع", "Date_Project"),
                        "project_platform" to tr("المشروع_الأبعاد", "Project_Size")),
                    project.filenameTemplate) {
                        onChange(project.copy(filenameTemplate = it)) }
                Text(tr("اسم الملف عند الحفظ في المعرض: ",
                    "File name saved to the gallery: ") +
                    exportFileName(project, project.filenameTemplate,
                        SimpleDateFormat("yyyyMMdd", Locale.US)
                            .format(Date())) + ".mp4",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                // 2.3 quick QC score + export history statistics
                val qcChecks = remember(project) { qcCheckResults(project) }
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaChip(tr("نتيجة الجودة ",
                        "Quality score ") +
                        tr("${qcScorePercent(qcChecks)}٪ ", "${qcScorePercent(qcChecks)}% ") +
                        "(${qcChecks.count { it.second }}/" +
                        "${qcChecks.size})", Icons.Default.FactCheck)
                    val historyStats = exportHistoryStats(exportHistory)
                    MetaChip(tr("صادرات مسجلة ${historyStats.count}", "Recorded exports ${historyStats.count}"),
                        Icons.Default.History)
                    MetaChip(tr("حجمها الكلي ", "Total size ") +
                        formatBytes(historyStats.totalBytes),
                        Icons.Default.Storage)
                    if (historyStats.lastTimestampMs > 0) MetaChip(
                        tr("آخر تصدير ", "Last export ") + SimpleDateFormat(
                            "yyyy-MM-dd HH:mm", Locale.US)
                            .format(Date(historyStats.lastTimestampMs)),
                        Icons.Default.Speed)
                }
                qcChecks.filterNot { it.second }.forEach { (label, _) ->
                    // 4.3: every missing item leads to its fix location.
                    TextButton(onClick = {
                        val target = sectionForQcIssue(label)
                        val sceneIndex = qcSceneIndex(label)
                        if (target == EditorSection.SCENES &&
                            sceneIndex != null) openSceneAt(sceneIndex)
                        else onNavigate(target)
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Warning,
                            contentDescription = tr("إصلاح: $label",
                                "Fix: ${qcLabelEn(label)}"),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("ينقص: $label — اضغط للإصلاح",
                            "Missing: ${qcLabelEn(label)} - tap to fix"),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
                exportAudioWarnings(project).forEach { warning ->
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("⚠ $warning", Modifier.weight(1f),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = {
                            onNavigate(EditorSection.AUDIO) },
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("الصوت", "Audio")) }
                    }
                }
                if (!exporting && project.scenes.none {
                        it.imageUri.isNotBlank() ||
                            it.videoUri.isNotBlank() })
                    Text(tr("أزرار الإنتاج معطّلة: أرفق صورة أو فيديو " +
                        "لمشهد واحد على الأقل أولًا.",
                        "Production is disabled: attach an image or a video " +
                            "to at least one scene first."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error)
                PremiereButton(
                    label = if (exporting) tr("جارٍ الإنتاج...", "Producing…")
                        else tr("إنتاج وتصدير MP4", "Produce and export MP4"),
                    icon = Icons.Default.Movie,
                    enabled = !exporting && project.scenes.any {
                        it.imageUri.isNotBlank() || it.videoUri.isNotBlank() },
                    busy = exporting,
                    onClick = {
                        val validation = validateExport(context, project)
                        when {
                            validation.blockers.isNotEmpty() ->
                                exportMessage = validation.blockers.joinToString("\n")
                            validation.warnings.isNotEmpty() ->
                                pendingValidation = validation
                            else -> beginExport()
                        }
                    })
                if (exporting) {
                    val progress = exportProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            // 4.2 brand progress (orange ribbon end).
                            color = StudioGradientEnd,
                            trackColor = MaterialTheme.colorScheme
                                .surfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(10.dp)
                                .clip(RoundedCornerShape(50)))
                        val elapsedMs =
                            System.currentTimeMillis() - exportStartedMs
                        val speedFactor = renderSpeedFactor(elapsedMs,
                            progress, project.scenes.filter {
                                it.imageUri.isNotBlank() ||
                                    it.videoUri.isNotBlank()
                            }.sumOf { it.duration })
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetaChip(tr("الترميز $progress٪", "Encoding $progress%"),
                                Icons.Default.Speed)
                            Text(if (etaSmoothSec != null)
                                    tr("المتبقي نحو $etaSmoothSec ثانية • ",
                                        "About $etaSmoothSec s left • ") +
                                        tr("المنقضي ${elapsedMs / 1000} ثانية",
                                            "elapsed ${elapsedMs / 1000} s") +
                                        if (speedFactor != null)
                                            tr(" • السرعة ×${"%.2f".format(speedFactor)}",
                                                " • speed ×${"%.2f".format(speedFactor)}")
                                        else ""
                                else tr("جارٍ حساب الوقت المتبقي…",
                                    "Estimating the remaining time…"),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(10.dp)
                                .clip(RoundedCornerShape(50)),
                            color = StudioGold,
                            trackColor = MaterialTheme.colorScheme
                                .surfaceVariant)
                        Text(tr("جارٍ تجهيز الترميز…", "Preparing the encoder…"),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    // 5.5 DeepExport progress/ETA card (smoothed ETA from
                    // the poll loop; cancel = same ExportService cancel).
                    DeepExportProgressCard(
                        eta = deepenExportEta(
                            elapsedMs = System.currentTimeMillis() -
                                exportStartedMs,
                            progress = exportProgress,
                            durationSec = project.scenes.filter {
                                it.imageUri.isNotBlank() ||
                                    it.videoUri.isNotBlank()
                            }.sumOf { it.duration },
                            previousEtaSec = etaSmoothSec
                        ).copy(etaSec = etaSmoothSec)
                    ) {
                        cancelRequested = true
                        exportMessage = tr("جارٍ إلغاء الإنتاج...", "Cancelling production…")
                        ExportState.cancelRequested = true
                        runCatching { ExportState.transformer?.cancel() }
                    }
                }
                OutlinedButton(
                    onClick = {
                        val validation = validateExport(context, project)
                        when {
                            validation.blockers.isNotEmpty() ->
                                exportMessage =
                                    validation.blockers.joinToString("\n")
                            validation.warnings.isNotEmpty() -> {
                                pendingBoth = true
                                pendingValidation = validation
                            }
                            else -> beginExportBoth()
                        }
                    },
                    enabled = !exporting && project.scenes.any {
                        it.imageUri.isNotBlank() || it.videoUri.isNotBlank() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Default.AspectRatio, contentDescription = tr("تصدير النسختين", "Export both versions"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("تصدير النسختين: 16:9 و9:16 بالتسلسل", "Export both versions: 16:9 and 9:16 in sequence"))
                }
                OutlinedButton(
                    onClick = {
                        val quick = quickExportPreset(project)
                        val validation = validateExport(context, quick)
                        when {
                            validation.blockers.isNotEmpty() ->
                                exportMessage =
                                    validation.blockers.joinToString("\n")
                            validation.warnings.isNotEmpty() -> {
                                pendingQuick = true
                                pendingValidation = validation
                            }
                            else -> beginExport(quick)
                        }
                    },
                    enabled = !exporting && project.scenes.any {
                        it.imageUri.isNotBlank() || it.videoUri.isNotBlank() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Default.Speed, contentDescription = tr("تصدير سريع", "Fast export"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("تصدير سريع 720p (أخف على البطارية والحرارة)", "Fast 720p export (easier on battery and heat)"))
                }
                if (exporting) {
                    Text(tr("يُصدَّر الآن: $exportingTitle — يمكنك مغادرة التطبيق، ", "Exporting now: $exportingTitle - you can leave the app, ") +
                        tr("ويظهر التقدم في الإشعارات مع زر إلغاء.", "the progress shows in the notifications with a cancel button."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(
                    onClick = { qcReport = buildQcReport(context, project) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Default.FactCheck,
                        contentDescription = tr("تقرير ضبط الجودة", "Quality control report"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("تقرير ضبط الجودة قبل التصدير", "Quality control report before export"))
                }
                val donePath = lastExportPath
                if (donePath != null) StudioCard(highlighted = true) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CheckCircle,
                            contentDescription = tr("آخر إنتاج جاهز", "Latest production ready"),
                            tint = MaterialTheme.colorScheme.primary)
                        Text(tr("آخر فيديو مُنتج جاهز للمعاينة والمشاركة", "The latest produced video is ready to preview and share"),
                            Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            onNavigate(EditorSection.PREVIEW) },
                            modifier = Modifier.heightIn(min = 52.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioGoldBright,
                                contentColor = StudioCharcoal)) {
                            Icon(Icons.Default.Visibility,
                                contentDescription = tr("معاينة آخر فيديو", "Preview the latest video"))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("معاينة آخر فيديو", "Preview the latest video"))
                        }
                        CrossLinkButton(Icons.Default.Share, tr("مشاركة", "Share"),
                            onClick = {
                                if (!shareVideoFile(context,
                                        File(donePath), project.title))
                                    exportMessage = tr("تعذّرت المشاركة", "Sharing failed")
                            })
                        CrossLinkButton(Icons.Default.History, tr("سجل التصدير", "Export history"),
                            onClick = {
                                onNavigate(EditorSection.PREVIEW) })
                    }
                }
                if (exportMessage.isNotBlank()) Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (exportMessageIsSuccess(exportMessage))
                        Icon(Icons.Default.CheckCircle,
                            contentDescription = tr("نجاح", "Success"),
                            tint = MaterialTheme.colorScheme.primary)
                    Text(exportMessage, Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        pendingValidation?.let { validation ->
            AlertDialog(
                onDismissRequest = { pendingValidation = null },
                icon = { Icon(Icons.Default.FactCheck,
                    contentDescription = tr("فحص ما قبل التصدير", "Pre-export check")) },
                title = { StudioDialogTitle(Icons.Default.FactCheck, tr("فحص ما قبل التصدير", "Pre-export check")) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        validation.warnings.forEach { warning ->
                            Row(verticalAlignment =
                                    Alignment.CenterVertically,
                                horizontalArrangement =
                                    Arrangement.spacedBy(6.dp)) {
                                Text("• $warning", Modifier.weight(1f),
                                    style = MaterialTheme
                                        .typography.bodySmall)
                                TextButton(onClick = {
                                    val target =
                                        sectionForQcIssue(warning)
                                    val sceneIndex =
                                        qcSceneIndex(warning)
                                    pendingValidation = null
                                    pendingBoth = false
                                    pendingQuick = false
                                    if (target == EditorSection.SCENES &&
                                        sceneIndex != null)
                                        openSceneAt(sceneIndex)
                                    else onNavigate(target)
                                }, modifier = Modifier
                                    .heightIn(min = 48.dp)) {
                                    Text(tr("إصلاح", "Fix")) }
                            }
                        }
                        Text(tr("يمكن المتابعة، وسيُتخطى ما لا يمكن قراءته.", "You can continue; anything unreadable will be skipped."))
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        pendingValidation = null
                        when {
                            pendingBoth -> { pendingBoth = false; beginExportBoth() }
                            pendingQuick -> {
                                pendingQuick = false
                                beginExport(quickExportPreset(project))
                            }
                            else -> beginExport()
                        }
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("متابعة التصدير", "Continue the export")) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        val first = validation.warnings.firstOrNull() ?: ""
                        val target = sectionForQcIssue(first)
                        val sceneIndex = qcSceneIndex(first)
                        pendingValidation = null
                        pendingBoth = false; pendingQuick = false
                        if (target == EditorSection.SCENES &&
                            sceneIndex != null) openSceneAt(sceneIndex)
                        else onNavigate(target)
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("إصلاح الآن", "Fix now")) }
                }
            )
        }
        qcReport?.let { report ->
            AlertDialog(
                onDismissRequest = { qcReport = null },
                icon = { Icon(Icons.Default.FactCheck,
                    contentDescription = tr("تقرير ضبط الجودة", "Quality control report")) },
                title = { StudioDialogTitle(Icons.Default.FactCheck, tr("تقرير ضبط الجودة", "Quality control report")) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(report, style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { qcReport = null },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("حسنًا", "OK")) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        val firstIssue = report.lineSequence()
                            .firstOrNull { it.startsWith("• ") }
                            ?.removePrefix("• ") ?: ""
                        qcReport = null
                        val target = sectionForQcIssue(firstIssue)
                        val sceneIndex = qcSceneIndex(firstIssue)
                        if (target == EditorSection.SCENES &&
                            sceneIndex != null) openSceneAt(sceneIndex)
                        else onNavigate(target)
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("إصلاح أول مشكلة", "Fix the first problem")) }
                }
            )
        }

      }
      if (section == EditorSection.PREVIEW) {
        SectionHeader(Icons.Default.Visibility, tr("المعاينة", "Preview"),
            tr("اللوحة القصصية قبل الإنتاج وآخر فيديو مُنتج", "The storyboard before production and the latest produced video"))
        StoryboardPreview(project,
            onEditScene = { index -> openSceneAt(index) },
            onNavigate = onNavigate)
        Spacer(Modifier.height(14.dp))
        if (lastExportPath == null || !File(lastExportPath!!).exists()) {
            EmptyState(Icons.Default.SmartDisplay, tr("لا فيديو للمعاينة بعد", "No video to preview yet"),
                tr("صدّر المشروع أولًا وستظهر المعاينة هنا مباشرة.", "Export the project first and the preview appears here right away."),
                actionLabel = tr("إلى التصدير", "To the export"),
                onAction = { onNavigate(EditorSection.EXPORT) })
        }
        // ---- Preview of last export (stage 10) ----
        val previewPath = lastExportPath
        if (previewPath != null && File(previewPath).exists()) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetaChip(project.platform, Icons.Default.AspectRatio)
                val (pvW, pvH) = outputSizeFor(
                    project.platform, project.resolution)
                MetaChip("$pvW×$pvH", Icons.Default.SmartDisplay)
            }
            Spacer(Modifier.height(8.dp))
            // 2.1 adaptive player frame: 9:16 projects get a tall centred
            // frame, 16:9 the full width; both keep the project ratio.
            val isVertical = project.platform.contains("9:16")
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CinemaArchFrame(Modifier.fillMaxWidth(
                    if (isVertical) 0.62f else 1f)
                .aspectRatio(if (isVertical) 9f / 16f else 16f / 9f)) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        tag = previewPath
                        // 4.1: a corrupt/unsupported preview file shows
                        // nothing instead of crashing the app.
                        setOnErrorListener { _, _, _ -> true }
                        runCatching {
                            setVideoPath(previewPath)
                            setMediaController(MediaController(ctx).also {
                                it.setAnchorView(this)
                            })
                            seekTo(1)
                        }
                    }
                },
                // 1.2: reload only when the exported file actually changes;
                // stop playback when the view leaves composition.
                update = { view ->
                    if (view.tag != previewPath) {
                        view.tag = previewPath
                        runCatching {
                            view.setVideoPath(previewPath)
                            view.seekTo(1)
                        }
                    }
                },
                onRelease = { view -> runCatching { view.stopPlayback() } },
                modifier = Modifier.fillMaxSize()
            )
            }
            }
            Text(tr("اضغط على الفيديو للتشغيل والإيقاف.", "Tap the video to play or pause."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    if (!shareVideoFile(context, File(previewPath), project.title))
                        exportMessage = tr("تعذّرت المشاركة", "Sharing failed")
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                    Icon(Icons.Default.Share, contentDescription = tr("مشاركة الفيديو", "Share the video"))
                    Spacer(Modifier.width(6.dp)); Text(tr("مشاركة", "Share"))
                }
                OutlinedButton(onClick = {
                    completedExportPath = previewPath
                    mp4Exporter.safeLaunch(exportFileName(project,
                        project.filenameTemplate,
                        SimpleDateFormat("yyyyMMdd", Locale.US)
                            .format(Date())) + ".mp4")
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Save,
                        contentDescription = tr("حفظ نسخة بمكان آخر", "Save a copy somewhere else"))
                    Spacer(Modifier.width(6.dp)); Text(tr("حفظ نسخة...", "Save a copy…"))
                }
                OutlinedButton(onClick = {
                    val (pw, ph) = outputSizeFor(
                        project.platform, project.resolution)
                    probeLines = probeExportedFile(previewPath,
                        project.scenes.filter {
                            it.imageUri.isNotBlank() ||
                                it.videoUri.isNotBlank()
                        }.sumOf { it.duration }, pw, ph)
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.FactCheck,
                        contentDescription = tr("فحص الملف المُصدَّر", "Inspect the exported file"))
                    Spacer(Modifier.width(6.dp)); Text(tr("فحص الملف", "Inspect the file"))
                }
            }
            if (probeLines.isNotEmpty()) {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                    Column(Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("قائمة فحص الملف المُصدَّر فعليًا", "The actual inspection list of the exported file"),
                            fontWeight = FontWeight.Bold)
                        probeLines.forEach { QcLineRow(it) }
                    }
                }
            }
        }
        // ---- 2.3 publishing text + cover image ----
        Spacer(Modifier.height(14.dp))
        StudioCard {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Share,
                    contentDescription = tr("نص النشر", "Publishing text"),
                    tint = MaterialTheme.colorScheme.primary)
                Text(tr("نص النشر الجاهز", "Ready publishing text"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
            }
            Text(tr("عنوان ووصف وهاشتاقات من عنوان المشروع ووسومه ", "A title, description and hashtags from the project title and tags ") +
                tr("ومشاهده؛ انسخه والصقه عند النشر.", "and scenes; copy it and paste it when you publish."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            val publishingText = remember(project.title, project.tags,
                project.narration, project.scenes, project.platform) {
                buildPublishingText(project) }
            Text(publishingText,
                style = MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val clipboard = context.getSystemService(
                        ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText(
                        tr("نص نشر ${project.title}", "Publishing text for ${project.title}"), publishingText))
                    exportMessage = tr("نُسخ نص النشر كاملًا", "The full publishing text was copied")
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.ContentPaste,
                        contentDescription = tr("نسخ نص النشر", "Copy the publishing text"))
                    Spacer(Modifier.width(6.dp)); Text(tr("نسخ نص النشر", "Copy the publishing text"))
                }
                OutlinedButton(onClick = {
                    exportMessage = tr("جارٍ حفظ صورة الغلاف في المعرض...", "Saving the cover image to the gallery…")
                    Thread {
                        val ok = saveCoverImage(context, project)
                        exportMessage = if (ok)
                            tr("حُفظت صورة الغلاف في ", "The cover image was saved to ") +
                                "Pictures/ArabicVideoStudio"
                        else tr("تعذر حفظ الغلاف: أرفق صورة لمشهد ", "Could not save the cover: attach an image to at least ") +
                            tr("واحد على الأقل (ويتطلب أندرويد 10+)", "one scene (requires Android 10+)")
                    }.start()
                }, enabled = project.scenes.any {
                        it.imageUri.isNotBlank() },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate,
                        contentDescription = tr("حفظ صورة غلاف", "Save a cover image"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("صورة غلاف من أول مشهد", "Cover image from the first scene"))
                }
            }
            Text(tr("الغلاف صورة أول مشهد مرفق، وليس لقطة من إطار ", "The cover is the first attached scene image, not a frame grab ") +
                tr("الفيديو نفسه.", "from the video itself."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // 2.2 preview next steps: back to editing or export again.
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CrossLinkButton(Icons.Default.Timeline, tr("تعديل المشاهد", "Edit the scenes"),
                onClick = { onNavigate(EditorSection.SCENES) })
            CrossLinkButton(Icons.Default.LibraryMusic, tr("تعديل الصوت", "Edit the audio"),
                onClick = { onNavigate(EditorSection.AUDIO) })
            CrossLinkButton(Icons.Default.Subtitles, tr("تعديل الترجمة", "Edit the captions"),
                onClick = { onNavigate(EditorSection.SUBTITLES) })
            CrossLinkButton(Icons.Default.SmartDisplay,
                tr("تصدير نسخة أخرى", "Export another version"),
                onClick = { onNavigate(EditorSection.EXPORT) })
        }
        // 2.0 export history (persisted, real files)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.History, contentDescription = tr("سجل التصدير", "Export history"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("سجل التصدير", "Export history"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        }
        var showAllHistory by remember(project.id) {
            mutableStateOf(false) }
        val visibleHistory = if (showAllHistory) exportHistory
            else exportHistoryForProject(exportHistory, project.title)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = !showAllHistory,
                onClick = { showAllHistory = false },
                label = { Text(tr("هذا المشروع (", "This project (") +
                    "${exportHistoryForProject(exportHistory, project.title).size})") },
                modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = showAllHistory,
                onClick = { showAllHistory = true },
                label = { Text(tr("كل المشاريع (${exportHistory.size})", "All projects (${exportHistory.size})")) },
                modifier = Modifier.heightIn(min = 48.dp))
        }
        if (visibleHistory.isEmpty()) Text(
            if (showAllHistory)
                tr("لا صادرات بعد؛ كل فيديو تنتجه يُسجَّل هنا بحجمه وأبعاده.", "No exports yet; every video you produce is recorded here with its size and dimensions.")
            else tr("لا صادرات لهذا المشروع بعد؛ صدّره وستظهر هنا، ", "No exports for this project yet; export it and they appear here, ") +
                tr("أو اعرض سجل كل المشاريع.", "or show the history of all projects."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        visibleHistory.forEach { record ->
            val exists = File(record.filePath).exists() ||
                record.mediaUri.isNotBlank()
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))) {
                Column(Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(record.projectTitle, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetaChip("${record.width}×${record.height}",
                            Icons.Default.AspectRatio)
                        MetaChip(formatDuration(record.durationSec),
                            Icons.Default.Speed)
                        MetaChip(formatBytes(record.sizeBytes),
                            Icons.Default.Storage)
                        MetaChip(if (record.mediaUri.isNotBlank())
                                tr("في المعرض", "In the gallery") else tr("نسخة التطبيق فقط", "App copy only"),
                            Icons.Default.CheckCircle)
                    }
                    Text(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                            .format(Date(record.timestampMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val ok = if (record.mediaUri.isNotBlank())
                                shareVideoUri(context, record.mediaUri,
                                    record.projectTitle)
                            else shareVideoFile(context,
                                File(record.filePath), record.projectTitle)
                            if (!ok) exportMessage = tr("تعذّرت مشاركة هذا الفيديو", "This video could not be shared")
                        }, enabled = exists,
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.Share,
                                contentDescription = tr("مشاركة", "Share"))
                            Spacer(Modifier.width(4.dp)); Text(tr("مشاركة", "Share"))
                        }
                        if (File(record.filePath).exists())
                            OutlinedButton(onClick = {
                                lastExportPath = record.filePath
                                probeLines = probeExportedFile(
                                    record.filePath, record.durationSec,
                                    record.width, record.height)
                            }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Icon(Icons.Default.Visibility,
                                    contentDescription = tr("معاينة وفحص", "Preview and inspect"))
                                Spacer(Modifier.width(4.dp))
                                Text(tr("معاينة وفحص", "Preview and inspect"))
                            }
                        IconButton(onClick = {
                            runCatching { File(record.filePath).delete() }
                            exportHistory = historyStore.remove(record)
                        }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete,
                                contentDescription = tr("حذف من السجل ونسخة التطبيق", "Delete from the history and the app copy"))
                        }
                    }
                    if (!exists) Text(
                        tr("الملف لم يعد موجودًا على الهاتف.", "The file is no longer on the phone."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (exportMessage.isNotBlank()) Text(exportMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(14.dp))

      }
      if (section == EditorSection.AUDIO) {
        SectionHeader(Icons.Default.LibraryMusic, tr("استوديو الصوت", "Audio studio"),
            tr("الراوي والموسيقى والمستويات والتلاشي والشعار", "Narration, music, levels, fades and the logo"))
        Deep3SummaryCard(tr("الصوت والتوليد", "Voice & TTS"),
            remember(project) { runCatching {
                listOf(deep3VoiceSummary(project)) }
                .getOrDefault(emptyList()) })
        Spacer(Modifier.height(12.dp))
        DeepPlusAdviceCard(tr("نصيحة الصوت", "Voice advice"),
            remember(project) { runCatching {
                listOf(deepPlusVoiceCoverage(project))
            }.getOrDefault(emptyList()) }) { onNavigate(it.section) }
        Spacer(Modifier.height(12.dp))
        // 5.3 DeepAudio pack (محمد's code): session/takes/DSP/mix/TTS/steps.
        val deepAudioSession = remember(project) { runCatching {
            deepenAudioSessionPlan(project) }.getOrNull() }
        if (deepAudioSession != null) {
            DeepAudioSessionCard(deepAudioSession) { openSceneAt(it) }
            Spacer(Modifier.height(12.dp))
            val deepAudioTakes = remember(project) { runCatching {
                deepenAudioTakeAudit(project) }.getOrNull() }
            if (deepAudioTakes != null) {
                DeepAudioTakesCard(deepAudioTakes) { openSceneAt(it) }
                Spacer(Modifier.height(8.dp))
                // Canonical latest-takes: confirm first, undo after.
                var confirmCanonical by remember(project.id) {
                    mutableStateOf(false) }
                var previousSegmentsJson by remember(project.id) {
                    mutableStateOf<String?>(null) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Deep3DButton51(
                        tr("توحيد اللقطات: أحدث لقطة لكل مشهد",
                            "Keep latest take per scene"),
                        Icons.Default.DoneAll,
                        Modifier.weight(1f)) { confirmCanonical = true }
                    if (previousSegmentsJson != null) {
                        OutlinedButton(onClick = {
                            previousSegmentsJson?.let { prev ->
                                onChange(project.copy(
                                    voiceSegmentsJson = prev))
                                exportMessage = tr("استُعيدت اللقطات السابقة", "The previous takes were restored")
                            }
                            previousSegmentsJson = null
                        }, modifier = Modifier.heightIn(min = 52.dp)) {
                            Icon(Icons.Default.Restore,
                                contentDescription = tr("تراجع عن توحيد اللقطات", "Undo the take unification"))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("تراجع", "Undo"))
                        }
                    }
                }
                if (confirmCanonical) AlertDialog(
                    onDismissRequest = { confirmCanonical = false },
                    title = { Text(tr("توحيد اللقطات؟",
                        "Keep latest takes?")) },
                    text = { Text(
                        tr("سيُبقى أحدث مقطع صوتي لكل مشهد (وأحدث مقطع عام)، ", "The newest audio clip per scene (plus the newest general clip) is kept, ") +
                        tr("وتُحذف اللقطات الأقدم واليتيمة وذات الرابط الفارغ ", "and older, orphaned or empty-link takes are removed ") +
                        tr("من قائمة المقاطع. يمكنك التراجع مباشرة بعدها.", "from the clip list. You can undo right after.")) },
                    confirmButton = {
                        TextButton(onClick = {
                            previousSegmentsJson = project.voiceSegmentsJson
                            onChange(deepenAudioWithLatestTakes(project))
                            exportMessage =
                                tr("وُحّدت اللقطات: أحدث لقطة لكل مشهد", "Takes unified: the newest take per scene")
                            confirmCanonical = false
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("توحيد", "Keep latest")) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmCanonical = false },
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("إلغاء", "Cancel")) }
                    })
                Spacer(Modifier.height(12.dp))
            }
            remember(project) { runCatching {
                deepenAudioDspAudit(project) }.getOrNull() }
                ?.let { DeepAudioDspCard(it)
                    Spacer(Modifier.height(12.dp)) }
            remember(project) { runCatching {
                deepenAudioMixPlan(project) }.getOrNull() }
                ?.let { DeepAudioMixCard(it)
                    Spacer(Modifier.height(12.dp)) }
            remember(project) { runCatching {
                deepenAudioTtsPlan(project) }.getOrNull() }
                ?.let { DeepAudioTtsCard(it)
                    Spacer(Modifier.height(12.dp)) }
            DeepAudioStepsCard(
                remember(project) { runCatching {
                    deepenAudioSessionSteps(project) }
                    .getOrDefault(emptyList()) }) { openSceneAt(it) }
            Spacer(Modifier.height(12.dp))
        }
        // ---- Audio studio (stage 7) ----
        // 2.1 track summary cards with decorative duration bars.
        val narrationTrackMs by produceState<Long?>(
            null, project.narrationAudioUri) {
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) {
                runCatching { mediaDurationMs(
                    context, project.narrationAudioUri) }.getOrNull() } }
        val musicTrackMs by produceState<Long?>(
            null, project.musicAudioUri) {
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) {
                runCatching { mediaDurationMs(
                    context, project.musicAudioUri) }.getOrNull() } }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
            Column(Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.RecordVoiceOver,
                        contentDescription = tr("مسار الراوي", "Narration track"),
                        tint = MaterialTheme.colorScheme.primary)
                    Text(tr("الراوي", "Narration"), fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    MetaChip(if (project.narrationAudioUri.isBlank())
                            tr("غير مرفق", "Not attached") else tr("مرفق", "Attached"),
                        Icons.Default.CheckCircle)
                }
                DurationBars(narrationTrackMs?.let { (it / 1000).toInt() })
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaChip(tr("المستوى ", "Level ") +
                        tr("${(project.narrationVolume * 100).toInt()}٪",
                            "${(project.narrationVolume * 100).toInt()}%"),
                        Icons.Default.LibraryMusic)
                    MetaChip(tr("يبدأ بعد ${project.narrationOffsetSec}ث", "Starts after ${project.narrationOffsetSec}s"),
                        Icons.Default.Speed)
                    MetaChip(tr("تلاشي ", "Fade ") +
                        "${"%.1f".format(project.narrationFadeInSec)}" +
                        tr("/${"%.1f".format(project.narrationFadeOutSec)}ث",
                            "/${"%.1f".format(project.narrationFadeOutSec)}s"),
                        Icons.Default.Timeline)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
            Column(Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MusicNote,
                        contentDescription = tr("مسار الموسيقى", "Music track"),
                        tint = MaterialTheme.colorScheme.primary)
                    Text(tr("الموسيقى", "Music"), fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    MetaChip(if (project.musicAudioUri.isBlank())
                            tr("غير مرفقة", "Not attached") else tr("مرفقة", "Attached"),
                        Icons.Default.CheckCircle)
                }
                DurationBars(musicTrackMs?.let { (it / 1000).toInt() })
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaChip(tr("المستوى ", "Level ") +
                        tr("${(project.musicVolume * 100).toInt()}٪",
                            "${(project.musicVolume * 100).toInt()}%"),
                        Icons.Default.LibraryMusic)
                    MetaChip(tr("تبدأ بعد ${project.musicOffsetSec}ث", "Starts after ${project.musicOffsetSec}s"),
                        Icons.Default.Speed)
                    MetaChip(tr("تلاشي ", "Fade ") +
                        "${"%.1f".format(project.musicFadeInSec)}" +
                        tr("/${"%.1f".format(project.musicFadeOutSec)}ث",
                            "/${"%.1f".format(project.musicFadeOutSec)}s"),
                        Icons.Default.Timeline)
                    if (project.ducking) MetaChip(tr("خفض عند الراوي", "Ducked under narration"),
                        Icons.Default.DoneAll)
                }
            }
        }
        // 2.2: narration/scenes duration mismatch -> scenes fix link.
        val audioScenesSec = project.scenes.sumOf { it.duration }
        val narrationMismatch = audioMismatchSeconds(
            narrationTrackMs?.let { (it / 1000).toInt() }, audioScenesSec)
        if (narrationMismatch != null) {
            Spacer(Modifier.height(10.dp))
            StudioCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Warning,
                        contentDescription = tr("اختلاف مدة الراوي عن المشاهد", "Narration length differs from the scenes"),
                        tint = MaterialTheme.colorScheme.error)
                    Text(tr("مدة الراوي تختلف عن مدة المشاهد ", "The narration length differs from the scenes' length ") +
                        tr("بنحو $narrationMismatch ثانية", "by about $narrationMismatch seconds"),
                        Modifier.weight(1f), fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall)
                }
                Text(tr("عند التصدير يُقصّ الأطول على مدة الفيديو. ", "On export the longer one is cut to the video length. ") +
                    tr("راجع مدد المشاهد أو أعد تسجيل التعليق.", "Review the scene durations or re-record the narration."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                CrossLinkButton(Icons.Default.Timeline,
                    tr("مراجعة المشاهد ومددها", "Review the scenes and their durations"),
                    onClick = { onNavigate(EditorSection.SCENES) })
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CrossLinkButton(Icons.Default.Timeline, tr("إلى المشاهد", "To the scenes"),
                onClick = { onNavigate(EditorSection.SCENES) })
            CrossLinkButton(Icons.Default.Subtitles, tr("إلى الترجمة", "To the captions"),
                onClick = { onNavigate(EditorSection.SUBTITLES) })
            CrossLinkButton(Icons.Default.SmartDisplay, tr("إلى التصدير", "To the export"),
                onClick = { onNavigate(EditorSection.EXPORT) })
        }
        VoiceStudio33Card(project, onChange,
            onMessage = { exportMessage = it })
        Spacer(Modifier.height(10.dp))
        AudioMax24Card(project, onChange,
            onMessage = { exportMessage = it })
        Spacer(Modifier.height(10.dp))
        SubHeader(Icons.Default.Tune, tr("اختيار الملفات والمعاينة", "Pick the files and preview"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { narrationPicker.safeLaunch(arrayOf("audio/*")) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Icon(Icons.Default.RecordVoiceOver, contentDescription = tr("التعليق الصوتي", "Voice-over"))
                Spacer(Modifier.width(6.dp))
                Text(if (project.narrationAudioUri.isBlank())
                    tr("اختيار التعليق الصوتي", "Choose the voice-over") else tr("تغيير التعليق الصوتي", "Change the voice-over"))
            }
            OutlinedButton(onClick = { musicPicker.safeLaunch(arrayOf("audio/*")) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Icon(Icons.Default.MusicNote, contentDescription = tr("الموسيقى", "Music"))
                Spacer(Modifier.width(6.dp))
                Text(if (project.musicAudioUri.isBlank())
                    tr("اختيار الموسيقى", "Choose the music") else tr("تغيير الموسيقى", "Change the music"))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { toggleAudioPreview(project.narrationAudioUri, "narration") },
                enabled = project.narrationAudioUri.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
            ) {
                Icon(if (previewLabel == "narration") Icons.Default.Pause
                    else Icons.Default.PlayArrow, contentDescription = tr("معاينة الراوي", "Preview the narration"))
                Spacer(Modifier.width(6.dp))
                Text(if (previewLabel == "narration") tr("إيقاف الراوي", "Stop the narration") else tr("تشغيل الراوي", "Play the narration"),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { toggleAudioPreview(project.musicAudioUri, "music") },
                enabled = project.musicAudioUri.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
            ) {
                Icon(if (previewLabel == "music") Icons.Default.Pause
                    else Icons.Default.PlayArrow, contentDescription = tr("معاينة الموسيقى", "Preview the music"))
                Spacer(Modifier.width(6.dp))
                Text(if (previewLabel == "music") tr("إيقاف الموسيقى", "Stop the music") else tr("تشغيل الموسيقى", "Play the music"),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        SubHeader(Icons.Default.LibraryMusic, tr("المستوى والإزاحة والخفض", "Level, offset and ducking"))
        Text(tr("مستوى صوت الراوي: ${(project.narrationVolume * 100).toInt()}٪", "Narration level: ${(project.narrationVolume * 100).toInt()}%"),
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = project.narrationVolume,
            onValueChange = { onChange(project.copy(narrationVolume = it)) },
            valueRange = 0f..1.5f, modifier = Modifier.fillMaxWidth())
        Text(tr("مستوى صوت الموسيقى: ${(project.musicVolume * 100).toInt()}٪", "Music level: ${(project.musicVolume * 100).toInt()}%"),
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = project.musicVolume,
            onValueChange = { onChange(project.copy(musicVolume = it)) },
            valueRange = 0f..1.5f, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                project.narrationOffsetSec.toString(),
                { onChange(project.copy(narrationOffsetSec =
                    it.toIntOrNull()?.coerceIn(0, 600) ?: project.narrationOffsetSec)) },
                label = { Text(tr("بدء الراوي بعد (ث)", "Narration start offset (s)")) },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(
                project.musicOffsetSec.toString(),
                { onChange(project.copy(musicOffsetSec =
                    it.toIntOrNull()?.coerceIn(0, 600) ?: project.musicOffsetSec)) },
                label = { Text(tr("بدء الموسيقى بعد (ث)", "Music start offset (s)")) },
                modifier = Modifier.weight(1f), singleLine = true)
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable {
                    onChange(project.copy(ducking = !project.ducking)) }) {
            Checkbox(checked = project.ducking,
                onCheckedChange = { onChange(project.copy(ducking = it)) })
            Text(tr("خفض الموسيقى أثناء وجود الراوي (تقريب Ducking)", "Duck the music while the narrator speaks (approximate ducking)"),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall)
        }
        SubHeader(Icons.Default.Timeline, tr("التلاشي", "Fades"))
        Text(tr(
            "تلاشي دخول الراوي: ${"%.1f".format(project.narrationFadeInSec)}ث • " +
                "خروجه: ${"%.1f".format(project.narrationFadeOutSec)}ث",
            "Narration fade in: ${"%.1f".format(project.narrationFadeInSec)}s • " +
                "out: ${"%.1f".format(project.narrationFadeOutSec)}s"),
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldSlider(value = project.narrationFadeInSec,
                onValueChange = { onChange(project.copy(narrationFadeInSec = it)) },
                valueRange = 0f..5f, modifier = Modifier.weight(1f))
            GoldSlider(value = project.narrationFadeOutSec,
                onValueChange = { onChange(project.copy(narrationFadeOutSec = it)) },
                valueRange = 0f..5f, modifier = Modifier.weight(1f))
        }
        Text(tr(
            "تلاشي دخول الموسيقى: ${"%.1f".format(project.musicFadeInSec)}ث • " +
                "خروجها: ${"%.1f".format(project.musicFadeOutSec)}ث",
            "Music fade in: ${"%.1f".format(project.musicFadeInSec)}s • " +
                "out: ${"%.1f".format(project.musicFadeOutSec)}s"),
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldSlider(value = project.musicFadeInSec,
                onValueChange = { onChange(project.copy(musicFadeInSec = it)) },
                valueRange = 0f..5f, modifier = Modifier.weight(1f))
            GoldSlider(value = project.musicFadeOutSec,
                onValueChange = { onChange(project.copy(musicFadeOutSec = it)) },
                valueRange = 0f..5f, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))

        // ---- 2.3 narration segments, music trim/levels, audio check ----
        SubHeader(Icons.Default.RecordVoiceOver, tr("مقاطع التعليق حسب المشاهد", "Narration segments per scene"))
        val segments = remember(project.scenes) {
            narrationSegments(project) }
        if (segments.isEmpty()) Text(
            tr("لا مشاهد بعد؛ أضف مشاهد لتظهر خطة مقاطع التعليق.", "No scenes yet; add scenes to see the narration segment plan."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        segments.forEach { segment ->
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)) {
                MetaChip("${segment.index + 1}", Icons.Default.Timeline)
                Column(Modifier.weight(1f)) {
                    Text(segment.title.ifBlank {
                            tr("المشهد ${segment.index + 1}", "Scene ${segment.index + 1}") },
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${formatDuration(segment.startSec)} ← " +
                        "${formatDuration(segment.endSec)} • " +
                        tr("${segment.words} كلمة", "${segment.words} words"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant)
                }
                TextButton(onClick = { openSceneAt(segment.index) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("المشهد", "Scene"))
                }
            }
        }
        SubHeader(Icons.Default.ContentCut, tr("قصّ الموسيقى ومستوى المقدمة والخاتمة", "Music trim, intro and outro levels"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                project.musicTrimStartSec.toString(),
                { onChange(project.copy(musicTrimStartSec =
                    it.toIntOrNull()?.coerceIn(0, 3600)
                        ?: project.musicTrimStartSec)) },
                label = { Text(tr("قصّ الموسيقى من (ث)", "Trim the music from (s)")) },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(
                project.musicTrimEndSec.toString(),
                { onChange(project.copy(musicTrimEndSec =
                    it.toIntOrNull()?.coerceIn(0, 3600)
                        ?: project.musicTrimEndSec)) },
                label = { Text(tr("إلى (ث، 0=للنهاية)", "To (s, 0 = the end)")) },
                modifier = Modifier.weight(1f), singleLine = true)
        }
        Text(tr("يُطبق القصّ فعليًا عند التصدير على ملف الموسيقى، ", "The trim is applied to the music file on export, ") +
            tr("وتتكرر الموسيقى المقصوصة إن قصرت عن الفيديو.", "and the trimmed music repeats if it is shorter than the video."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tr("مستوى موسيقى المقدمة: ${project.musicIntroLevelPercent}٪ • ", "Intro music level: ${project.musicIntroLevelPercent}% • ") +
            tr("الخاتمة: ${project.musicOutroLevelPercent}٪", "outro: ${project.musicOutroLevelPercent}%"),
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldSlider(value = project.musicIntroLevelPercent / 100f,
                onValueChange = { onChange(project.copy(
                    musicIntroLevelPercent = (it * 100).toInt()
                        .coerceIn(0, 100))) },
                valueRange = 0f..1f, modifier = Modifier.weight(1f))
            GoldSlider(value = project.musicOutroLevelPercent / 100f,
                onValueChange = { onChange(project.copy(
                    musicOutroLevelPercent = (it * 100).toInt()
                        .coerceIn(0, 100))) },
                valueRange = 0f..1f, modifier = Modifier.weight(1f))
        }
        Text(tr("يمتزج المستوى تدريجيًا إلى ١٠٠٪ عبر مدة تلاشي ", "The level blends gradually to 100% over the fade ") +
            tr("الدخول/الخروج (أو ٣ ثوانٍ إن لم يوجد تلاشٍ).", "in/out length (or 3 seconds when there is no fade)."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        SubHeader(Icons.Default.FactCheck, tr("فحص الصوت", "Audio check"))
        StudioCard {
            audioCheckLines(
                narrationTrackMs?.let { (it / 1000).toInt() },
                musicTrackMs?.let { (it / 1000).toInt() },
                audioScenesSec, project.narrationVolume,
                project.musicVolume, project.musicTrimStartSec,
                project.musicTrimEndSec).forEach { line ->
                Text(line, style = MaterialTheme.typography.bodySmall,
                    color = if (line.startsWith("⚠"))
                        MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(Modifier.height(14.dp))

        // ---- Watermark (1.1) ----
        SubHeader(Icons.Default.BrandingWatermark, tr("الشعار / العلامة المائية", "Logo / watermark"))
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { watermarkPicker.safeLaunch(arrayOf("image/*")) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.BrandingWatermark, contentDescription = tr("الشعار", "Logo"))
                Spacer(Modifier.width(6.dp))
                Text(if (project.watermarkUri.isBlank()) tr("اختيار صورة الشعار", "Choose the logo image")
                    else tr("تغيير الشعار", "Change the logo"))
            }
            if (project.watermarkUri.isNotBlank()) {
                OutlinedButton(onClick = { onChange(project.copy(watermarkUri = "")) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إزالة", "Remove"))
                }
            }
        }
        if (project.watermarkUri.isNotBlank()) {
            ChoiceRow(tr("موضع الشعار", "Logo position"),
                listOf("top_start" to tr("أعلى البداية", "Top start"), "top_end" to tr("أعلى النهاية", "Top end"),
                    "bottom_start" to tr("أسفل البداية", "Bottom start"), "bottom_end" to tr("أسفل النهاية", "Bottom end"),
                    "center" to tr("الوسط", "Center")),
                project.watermarkPosition) {
                    onChange(project.copy(watermarkPosition = it)) }
            Text(tr("شفافية الشعار: ${(project.watermarkOpacity * 100).toInt()}٪", "Logo opacity: ${(project.watermarkOpacity * 100).toInt()}%"),
                style = MaterialTheme.typography.bodySmall)
            GoldSlider(value = project.watermarkOpacity,
                onValueChange = { onChange(project.copy(watermarkOpacity = it)) },
                valueRange = 0.1f..1f, modifier = Modifier.fillMaxWidth())
            Text(tr("حجم الشعار: ${(project.watermarkScale * 100).toInt()}٪ من العرض", "Logo size: ${(project.watermarkScale * 100).toInt()}% of the width"),
                style = MaterialTheme.typography.bodySmall)
            GoldSlider(value = project.watermarkScale,
                onValueChange = { onChange(project.copy(watermarkScale = it)) },
                valueRange = 0.05f..0.6f, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(14.dp))

      }
      if (section == EditorSection.SUBTITLES) {
        SectionHeader(Icons.Default.Subtitles, tr("استوديو الترجمة", "Subtitle studio"),
            "أسطر SRT والحرق داخل الفيديو والمعاينة")
        DeepPlusAdviceCard(tr("نصيحة الترجمة", "Subtitle advice"),
            remember(project) { runCatching {
                listOf(deepPlusSubtitleAdvice(project))
            }.getOrDefault(emptyList()) }) { onNavigate(it.section) }
        Spacer(Modifier.height(12.dp))
        // ---- Subtitles (stage 8) ----
        SubtitleSection(project, onChange,
            onPreview = { onNavigate(EditorSection.PREVIEW) },
            onOpenScene = { index -> openSceneAt(index) },
            onOpenScenes = { onNavigate(EditorSection.SCENES) },
            onNotice = { exportMessage = it },
            onImport = { srtImporter.safeLaunch(arrayOf("text/*", "application/x-subrip", "*/*")) },
            onExport = { srtExporter.safeLaunch("${project.title.replace(" ", "_")}.srt") },
            onSaveText = { fileName, content ->
                pendingSubtitleText = content
                subtitleTextSaver.safeLaunch(fileName)
            })
        Spacer(Modifier.height(14.dp))

        if (exportMessage.isNotBlank())
            Text(exportMessage, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
      }
      if (section == EditorSection.SCENES) {
        GenerationBoard(project, onChange,
            onOpenScene = { index -> openSceneAt(index) },
            onMessage = { exportMessage = it })
        GenerationDashboard(project, onChange,
            onOpenScene = { index -> openSceneAt(index) },
            onMessage = { exportMessage = it })
        // 5.4 DeepGen pack: board/gates/regen/references/stats + bulk send.
        Spacer(Modifier.height(12.dp))
        remember(project) { runCatching {
            deepenGenBoard(project) }.getOrNull() }
            ?.let { DeepGenBoardCard(it) { index -> openSceneAt(index) }
                Spacer(Modifier.height(12.dp)) }
        DeepGenGatesCard(
            remember(project) { runCatching {
                deepenGenBlockedScenes(project) }
                .getOrDefault(emptyList()) }) { openSceneAt(it) }
        Spacer(Modifier.height(12.dp))
        DeepGenRegenCard(
            remember(project) { runCatching {
                deepenGenRegenQueue(project) }
                .getOrDefault(emptyList()) }) { openSceneAt(it) }
        Spacer(Modifier.height(12.dp))
        remember(project) { runCatching {
            deepenGenReferences(project) }.getOrNull() }
            ?.let { DeepGenReferencesCard(it) { index ->
                    openSceneAt(index) }
                Spacer(Modifier.height(12.dp)) }
        remember(project) { runCatching {
            deepenGenStatsSummary(project) }.getOrNull() }
            ?.let { DeepGenStatsCard(it)
                Spacer(Modifier.height(12.dp)) }
        Deep3DButton51(
            tr("نسخ حزمة الإرسال الجماعي للتوليد",
                "Copy bulk generation pack"),
            Icons.Default.Send, Modifier.fillMaxWidth()) {
            val text = runCatching {
                deepenGenBulkSendText(project) }.getOrDefault("")
            if (text.isBlank()) {
                exportMessage =
                    tr("لا مشاهد معلّقة للإرسال؛ كلها أُرسلت أو اعتُمدت", "No scenes are pending submission; all were sent or approved")
            } else {
                val clipboard = context.getSystemService(
                    ClipboardManager::class.java)
                clipboard?.setPrimaryClip(
                    ClipData.newPlainText(tr("حزمة إرسال جماعي", "Batch submission pack"), text))
                exportMessage =
                    tr("نُسخت حزمة الإرسال الجماعي للمشاهد المعلّقة", "The batch submission pack for pending scenes was copied")
            }
        }
        Spacer(Modifier.height(12.dp))
        RecipeApplyCard(project, onChange = { changed ->
            // 4.3: recipe apply pushes a scene-undo snapshot first,
            // so the dialog's undo promise is real.
            if (changed.scenes != project.scenes) {
                undoStack = (undoStack + listOf(project.scenes))
                    .takeLast(50)
                redoStack = emptyList()
            }
            onChange(changed)
        }, onMessage = { exportMessage = it })
        // ---- Timeline (stage 6) ----
        val (totalSeconds, readyCount) = remember(project.scenes) {
            project.scenes.sumOf { it.duration } to project.scenes.count {
                it.imageUri.isNotBlank() || it.videoUri.isNotBlank() }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("الخط الزمني", "Timeline"), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("المدة الإجمالية", "Total duration"), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatDuration(totalSeconds),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(tr("المشاهد", "Scenes"), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${project.scenes.size}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(tr("وسائط مرفقة", "Attached media"), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$readyCount / ${project.scenes.size}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                    }
                }
                if (project.scenes.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("تكبير الخط الزمني", "Timeline zoom"),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall)
                        MetaChip("×${"%.1f".format(timelineZoom)}",
                            Icons.Default.Timeline)
                    }
                    GoldSlider(value = timelineZoom, onValueChange = { timelineZoom = it },
                        valueRange = 0.5f..3f, modifier = Modifier.fillMaxWidth())
                    // 2.1 time ruler (second labels at each scene start) +
                    // playhead marker on the selected scene, scrolling
                    // together with the scene blocks below it.
                    FilmStripFrame {
                    Column(Modifier.fillMaxWidth()
                        .horizontalScroll(rememberScrollState())) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        var cumSec = 0
                        project.scenes.forEach { rulerScene ->
                            val startSec = cumSec
                            cumSec += rulerScene.duration
                            val isSelected = rulerScene.id == selectedSceneId
                            Box(Modifier.width(timelineBlockWidthDp(
                                    rulerScene.duration, timelineZoom).dp)
                                .height(28.dp)) {
                                Column {
                                    Row(verticalAlignment =
                                            Alignment.CenterVertically) {
                                        if (isSelected) Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription =
                                                tr("المشهد المحدد يبدأ هنا", "The selected scene starts here"),
                                            tint = MaterialTheme
                                                .colorScheme.primary,
                                            modifier = Modifier.size(14.dp))
                                        Text(formatDuration(startSec),
                                            style = MaterialTheme
                                                .typography.labelSmall,
                                            fontWeight = if (isSelected)
                                                FontWeight.Bold
                                                else FontWeight.Normal,
                                            color = if (isSelected)
                                                MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme
                                                    .onSurfaceVariant,
                                            maxLines = 1)
                                    }
                                    Box(Modifier.fillMaxWidth()
                                        .height(if (isSelected) 4.dp else 2.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isSelected)
                                            StudioGoldBright
                                            else MaterialTheme.colorScheme
                                                .outline.copy(alpha = 0.5f)))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        project.scenes.forEachIndexed { index, scene ->
                            val hasMedia = scene.imageUri.isNotBlank() ||
                                scene.videoUri.isNotBlank()
                            var dragX by remember(scene.id) {
                                mutableStateOf(0f) }
                            Box(
                                Modifier
                                    .width(timelineBlockWidthDp(
                                        scene.duration, timelineZoom).dp)
                                    .height(64.dp)
                                    .pointerInput(scene.id, project.scenes.size) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { dragX = 0f },
                                            onDragEnd = { dragX = 0f },
                                            onDragCancel = { dragX = 0f }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            dragX += dragAmount.x
                                            val threshold = 70f
                                            val currentIndex =
                                                project.scenes.indexOfFirst {
                                                    it.id == scene.id }
                                            if (dragX > threshold &&
                                                currentIndex >= 0 &&
                                                currentIndex < project.scenes.lastIndex &&
                                                canMoveScene(project.scenes,
                                                    currentIndex,
                                                    currentIndex + 1)) {
                                                dragX = 0f
                                                haptics.performIf(appSettings.haptics, 
                                                    HapticFeedbackType.TextHandleMove)
                                                selectedSceneId = scene.id
                                                updateScenes(moveScene(
                                                    project.scenes, currentIndex,
                                                    currentIndex + 1))
                                            } else if (dragX < -threshold &&
                                                currentIndex > 0 &&
                                                canMoveScene(project.scenes,
                                                    currentIndex,
                                                    currentIndex - 1)) {
                                                dragX = 0f
                                                haptics.performIf(appSettings.haptics, 
                                                    HapticFeedbackType.TextHandleMove)
                                                selectedSceneId = scene.id
                                                updateScenes(moveScene(
                                                    project.scenes, currentIndex,
                                                    currentIndex - 1))
                                            }
                                        }
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (scene.id == selectedSceneId)
                                            StudioGoldBright
                                        else if (hasMedia)
                                            MaterialTheme.colorScheme.surfaceVariant
                                        else MaterialTheme.colorScheme.errorContainer
                                    )
                                    .border(1.dp,
                                        if (scene.id == selectedSceneId)
                                            StudioGoldDeep
                                        else MaterialTheme.colorScheme.outline
                                            .copy(alpha = 0.4f),
                                        RoundedCornerShape(12.dp))
                                    .clickable {
                                        openSceneAt(index, announce = false) }
                                    .padding(6.dp)
                            ) {
                                Column {
                                    if (scene.id == selectedSceneId)
                                        Box(Modifier.fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(StudioCharcoal))
                                    Text(tr("${index + 1} • ${scene.duration}ث", "${index + 1} • ${scene.duration}s"),
                                        style = MaterialTheme
                                            .typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (scene.id == selectedSceneId)
                                            StudioCharcoal
                                            else MaterialTheme.colorScheme
                                                .onSurface,
                                        maxLines = 1)
                                    Row(verticalAlignment =
                                            Alignment.CenterVertically,
                                        horizontalArrangement =
                                            Arrangement.spacedBy(3.dp)) {
                                        sceneLabelColorArgb(
                                            scene.colorLabel)?.let { argb ->
                                            Box(Modifier.size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(argb)))
                                        }
                                        if (scene.locked) Icon(
                                            Icons.Default.Lock,
                                            contentDescription =
                                                tr("مشهد مقفل", "Locked scene"),
                                            modifier = Modifier.size(12.dp),
                                            tint = if (
                                                scene.id == selectedSceneId)
                                                StudioCharcoal
                                                else MaterialTheme
                                                    .colorScheme.primary)
                                        Text(scene.title,
                                            style = MaterialTheme
                                                .typography.labelSmall,
                                            color = if (
                                                scene.id == selectedSceneId)
                                                StudioCharcoal
                                                else MaterialTheme
                                                    .colorScheme
                                                    .onSurfaceVariant,
                                            maxLines = 1,
                                            overflow =
                                                TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                    }
                    }
                    Text(tr("المسطرة أعلى الكتل تُظهر ثانية بدء كل مشهد، والسهم الذهبي عند المشهد المحدد. اضغط كتلة لتحديد المشهد، واضغط مطولًا ثم اسحب لإعادة الترتيب. الأحمر بلا وسائط.", "The ruler above the blocks shows each scene's start second and the gold arrow marks the selected scene. Tap a block to select it; press and hold, then drag, to reorder. Red means no media."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val selectedIndex = project.scenes.indexOfFirst {
                        it.id == selectedSceneId }
                    if (selectedIndex >= 0) {
                        val range = sceneTimeRangeMs(
                            project.scenes, selectedIndex)
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)) {
                            MetaChip(tr("المحدد: المشهد ", "Selected: scene ") +
                                "${selectedIndex + 1} من " +
                                formatDuration((range?.first ?: 0L)
                                    .div(1000).toInt()) + " إلى " +
                                formatDuration((range?.second ?: 0L)
                                    .div(1000).toInt()),
                                Icons.Default.PlayArrow)
                            CrossLinkButton(Icons.Default.Subtitles,
                                "ترجمة هذا المشهد",
                                onClick = { onNavigate(
                                    EditorSection.SUBTITLES) })
                        }
                    }
                    // 1.1 audio bars: narration/music span vs scene timeline
                    val narrationMs by produceState<Long?>(
                        null, project.narrationAudioUri) {
                        value = kotlinx.coroutines.withContext(
                            kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { mediaDurationMs(context,
                                project.narrationAudioUri) }.getOrNull() } }
                    val musicMs by produceState<Long?>(
                        null, project.musicAudioUri) {
                        value = kotlinx.coroutines.withContext(
                            kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { mediaDurationMs(context,
                                project.musicAudioUri) }.getOrNull() } }
                    @Composable fun audioBar(label: String, offsetSec: Int, durationMs: Long?,
                                 color: Color) {
                        if (durationMs == null || totalSeconds <= 0) return
                        val startFrac = (offsetSec.toFloat() / totalSeconds)
                            .coerceIn(0f, 1f)
                        val widthFrac = ((durationMs / 1000f) / totalSeconds)
                            .coerceIn(0.02f, 1f - startFrac)
                        Text(label, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box(Modifier.fillMaxWidth().height(14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)) {
                            Box(Modifier.fillMaxHeight()
                                .fillMaxWidth(widthFrac)
                                .padding(start = (startFrac * 300).dp)
                                .background(color))
                        }
                    }
                    audioBar(tr("الراوي: ${narrationMs?.div(1000) ?: 0}ث", "Narration: ${narrationMs?.div(1000) ?: 0}s") +
                        if (project.narrationOffsetSec > 0)
                            tr(" (يبدأ بعد ${project.narrationOffsetSec}ث)", " (starts after ${project.narrationOffsetSec}s)") else "",
                        project.narrationOffsetSec, narrationMs,
                        MaterialTheme.colorScheme.primary)
                    audioBar(tr("الموسيقى: ${musicMs?.div(1000) ?: 0}ث (تتكرر إن قصرت)", "Music: ${musicMs?.div(1000) ?: 0}s (loops if shorter)"),
                        project.musicOffsetSec, musicMs,
                        MaterialTheme.colorScheme.secondary)
                }
            }
        }
        // ---- 2.3 batch scene tools ----
        Spacer(Modifier.height(14.dp))
        StudioCard {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Tune,
                    contentDescription = tr("أدوات جماعية للمشاهد", "Batch scene tools"),
                    tint = MaterialTheme.colorScheme.primary)
                Text(tr("أدوات جماعية للمشاهد", "Batch scene tools"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
            }
            Text(tr("المشاهد المقفلة لا تتغير مدتها ولا تُحذف ولا تتحرك.", "Locked scenes keep their duration, are never deleted and never move."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            var batchDuration by remember { mutableStateOf("8") }
            var totalDuration by remember {
                mutableStateOf(project.scenes.sumOf { it.duration }
                    .toString()) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(batchDuration, { batchDuration = it },
                    label = { Text(tr("مدة موحدة (ث)", "Uniform duration (s)")) },
                    modifier = Modifier.weight(1f), singleLine = true)
                OutlinedButton(onClick = {
                    val sec = batchDuration.toIntOrNull()
                    if (sec != null) {
                        updateScenes(batchSetDuration(project.scenes, sec))
                        exportMessage = tr("طُبّقت مدة ${sec}ث على " +
                            "المشاهد غير المقفلة",
                            "Duration ${sec}s applied to the unlocked scenes")
                    } else exportMessage = tr("أدخل مدة صحيحة بالثواني", "Enter a valid duration in seconds")
                }, enabled = project.scenes.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 52.dp)) {
                    Text(tr("تطبيق على الكل", "Apply to all"))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(totalDuration, { totalDuration = it },
                    label = { Text(tr("المدة الكلية (ث)", "Total duration (s)")) },
                    modifier = Modifier.weight(1f), singleLine = true)
                OutlinedButton(onClick = {
                    val total = totalDuration.toIntOrNull()
                    if (total != null) {
                        updateScenes(distributeDurations(
                            project.scenes, total))
                        exportMessage = tr("وُزّعت المدة على المشاهد " +
                            "حسب كلمات التعليق/البرومبت لكل مشهد",
                            "The total was distributed across scenes " +
                                "by each scene's narration/prompt words")
                    } else exportMessage = tr("أدخل مدة كلية صحيحة", "Enter a valid total duration")
                }, enabled = project.scenes.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 52.dp)) {
                    Text(tr("توزيع حسب الكلمات", "Distribute by words"))
                }
            }
            Text(tr("إعداد حركة لكل المشاهد", "Motion for every scene"),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold)
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("documentary" to "وثائقي هادئ",
                    "energetic" to "حماسي منحني",
                    "cinematic" to "سينمائي عميق").forEach {
                        (preset, label) ->
                    OutlinedButton(onClick = {
                        updateScenes(applyMotionPreset(
                            project.scenes, preset))
                        exportMessage = tr("طُبّقت حركة «$label» على كل المشاهد", "Motion '$label' applied to every scene")
                    }, enabled = project.scenes.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(label)
                    }
                }
            }
            Text(tr("إعداد فلتر لكل المشاهد", "Filter for every scene"),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold)
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("warm" to tr("دافئ", "Warm"), "cold" to tr("بارد", "Cold"),
                    "cinematic" to tr("سينمائي", "Cinematic"),
                    "bw" to tr("أبيض وأسود", "Black and white")).forEach { (preset, label) ->
                    OutlinedButton(onClick = {
                        updateScenes(applyFilterPreset(
                            project.scenes, preset))
                        exportMessage = tr("طُبّق فلتر «$label» على كل المشاهد", "Filter '$label' applied to every scene")
                    }, enabled = project.scenes.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(label)
                    }
                }
            }
            Text(tr("مدة انتقال التلاشي: ",
                    "Fade transition: ") +
                tr("${"%.1f".format(project.transitionDurationSec)} ثانية",
                    "${"%.1f".format(project.transitionDurationSec)} seconds"),
                style = MaterialTheme.typography.bodySmall)
            GoldSlider(value = project.transitionDurationSec,
                onValueChange = {
                    onChange(project.copy(transitionDurationSec = it)) },
                valueRange = 0.2f..1.5f, modifier = Modifier.fillMaxWidth())
            val selectedScene = project.scenes.firstOrNull {
                it.id == selectedSceneId }
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val index = project.scenes.indexOfFirst {
                        it.id == selectedSceneId }
                    val inserted = insertSceneAfter(project.scenes, index,
                        defaultScene(appSettings, tr("مشهد جديد", "New scene")))
                    updateScenes(inserted)
                    selectedSceneId = inserted.getOrNull(index + 1)?.id
                    exportMessage = tr("أُدرج مشهد جديد بعد المشهد المحدد", "A new scene was inserted after the selected one")
                }, enabled = selectedScene != null,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Add,
                        contentDescription = tr("إدراج مشهد بعد المحدد", "Insert a scene after the selected one"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("إدراج بعد المحدد", "Insert after selected"))
                }
                OutlinedButton(onClick = {
                    if (selectedScene != null) {
                        updateScenes(pasteAdjustmentsToAll(
                            project.scenes, selectedScene))
                        exportMessage = tr("نُسخت تعديلات ", "Edits copied from ") +
                            "«${selectedScene.title}» إلى كل المشاهد"
                    }
                }, enabled = selectedScene != null,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.ContentPaste,
                        contentDescription = tr("لصق التعديلات على الكل", "Paste the edits on all"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("نسخ تعديلات المحدد للكل", "Copy the selected scene's edits to all"))
                }
            }
            if (selectedScene == null) Text(
                tr("حدّد مشهدًا من الخط الزمني لتفعيل الإدراج والنسخ.", "Select a scene on the timeline to enable inserting and copying."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("المشاهد (${project.scenes.size})", "Scenes (${project.scenes.size})"),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            FilledTonalButton(onClick = {
                updateScenes(project.scenes +
                    defaultScene(appSettings, tr("مشهد ${project.scenes.size + 1}", "Scene ${project.scenes.size + 1}")))
            }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.Add, contentDescription = tr("إضافة مشهد", "Add a scene"))
                Text(tr("إضافة مشهد", "Add a scene"))
            }
        }
        OutlinedButton(onClick = { bulkImagesPicker.safeLaunch(arrayOf("image/*")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Default.Collections,
                contentDescription = tr("إضافة صور دفعة واحدة", "Add images in bulk"))
            Spacer(Modifier.width(6.dp))
            Text(tr("إضافة صور دفعة واحدة (مشهد لكل صورة)", "Add images in bulk (one scene per image)"))
        }
        if (exportMessage.isNotBlank())
            Text(exportMessage, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(10.dp))
        if (project.scenes.isEmpty()) {
            EmptyState(Icons.Default.VideoLibrary, "لا مشاهد بعد",
                "أضف أول مشهد واربط به صورة أو فيديو لبدء الإنتاج.",
                actionLabel = tr("إضافة مشهد", "Add a scene"),
                onAction = { updateScenes(listOf(defaultScene(appSettings, "مشهد 1"))) })
            Spacer(Modifier.height(10.dp))
        }
        val sceneStarts = remember(project.scenes) {
            sceneStartSeconds(project.scenes) }
        val sceneCues = remember(project.subtitlesSrt) {
            runCatching { parseSrt(project.subtitlesSrt).first }
                .getOrDefault(emptyList()) }
        // 4.1: render scene cards in pages so opening a huge project
        // never composes hundreds of heavy cards at once (OOM/ANR).
        // 5.2 deepening pack: safe paging for huge scene lists.
        val scenePage = deepenPage(project.scenes,
            pagesShown = (visibleSceneCount + 29) / 30, pageSize = 30)
        scenePage.items.forEachIndexed { index, scene ->
          key(index.toString() + "|" + scene.id) {
            SceneCard(index + 1, scene, project,
                selected = scene.id == selectedSceneId,
                canMoveUp = index > 0,
                canMoveDown = index < project.scenes.lastIndex,
                onMove = { direction ->
                    haptics.performIf(appSettings.haptics, HapticFeedbackType.TextHandleMove)
                    val list = project.scenes.toMutableList()
                    val to = index + direction
                    if (canMoveScene(project.scenes, index, to)) {
                        val item = list.removeAt(index)
                        list.add(to, item)
                        updateScenes(list)
                    }
                },
                onChange = { changed ->
                    updateScenes(project.scenes.map {
                        if (it.id == changed.id) changed else it })
                },
                onSplit = {
                    val (a, b) = splitScene(scene)
                    updateScenes(project.scenes.toMutableList().apply {
                        set(index, a); add(index + 1, b)
                    })
                },
                onDuplicate = {
                    updateScenes(project.scenes.toMutableList().apply {
                        add(index + 1, scene.copy(
                            id = UUID.randomUUID().toString(),
                            title = scene.title + " (نسخة)"))
                    })
                },
                onApplyMotionToAll = {
                    updateScenes(applyMotionRecipeToAll(
                        project.scenes, scene))
                    exportMessage = tr("طُبّقت وصفة حركة «${scene.title}» على كل المشاهد", "Motion recipe '${scene.title}' applied to every scene")
                },
                onApplyMotionToFollowing = {
                    updateScenes(applyMotionRecipeToFollowing(
                        project.scenes, index, scene))
                    exportMessage = tr("طُبّقت وصفة حركة «${scene.title}» ", "Motion recipe '${scene.title}' applied ") +
                        "على المشاهد التالية"
                },
                onApplyFilterToAll = {
                    updateScenes(applyFilterToAll(project.scenes, scene))
                    exportMessage = tr("طُبّقت فلاتر «${scene.title}» على كل المشاهد", "Filters from '${scene.title}' applied to every scene")
                },
                onCopySettingsToAll = {
                    updateScenes(project.scenes.map {
                        if (it.id == scene.id) it else copySceneSettings(scene, it) })
                    exportMessage = tr("نُسخت إعدادات «${scene.title}» لكل المشاهد", "Settings from '${scene.title}' copied to every scene")
                },
                onDelete = {
                    val before = project.scenes
                    updateScenes(project.scenes.filterNot { it.id == scene.id })
                    haptics.performIf(appSettings.haptics, HapticFeedbackType.LongPress)
                    onUndoNotice(tr("حُذف ${scene.title}", "${scene.title} was deleted")) {
                        onChange(project.copy(scenes = before)) }
                },
                startSec = sceneStarts.getOrElse(index) { 0 },
                cueCount = cueIndicesForScene(
                    sceneCues, project.scenes, index).size,
                expanded = scene.id in expandedSceneIds,
                onExpandedChange = { open ->
                    expandedSceneIds = if (open)
                        expandedSceneIds + scene.id
                    else expandedSceneIds - scene.id
                },
                onOpenSubtitles = {
                    selectedSceneId = scene.id
                    onNavigate(EditorSection.SUBTITLES)
                },
                onInsertAfter = {
                    val inserted = insertSceneAfter(project.scenes, index,
                        defaultScene(appSettings, tr("مشهد جديد", "New scene")))
                    updateScenes(inserted)
                    selectedSceneId = inserted.getOrNull(index + 1)?.id
                },
                onMergeNext = {
                    val merged = deepenCoreMergeScenes(
                        project.scenes, index)
                    if (merged != project.scenes) {
                        updateScenes(merged)
                        exportMessage = tr("دُمج المشهد ${index + 1} مع التالي؛ " +
                            "التراجع متاح",
                            "Scene ${index + 1} was merged with the next one; " +
                                "undo is available")
                    } else exportMessage =
                        tr("تعذر الدمج: مشهد مقفل أو لا مشهد تالٍ", "Merge failed: the scene is locked or there is no next scene")
                },
                onProjectChange = onChange)
            Spacer(Modifier.height(10.dp))
          }
        }

        if (scenePage.hasMore) {
            OutlinedButton(onClick = { visibleSceneCount += 30 },
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)) {
                Text(tr("عرض المزيد من المشاهد " +
                    "(${project.scenes.size - visibleSceneCount} متبقٍ)",
                    "Show more scenes " +
                    "(${project.scenes.size - visibleSceneCount} left)"))
            }
            Spacer(Modifier.height(10.dp))
        }
        // ---- 2.0 media bin: real attached files, sizes, missing flags,
        // re-link and remove; storage usage for this project. ----
        Spacer(Modifier.height(8.dp))
        val binEntries = remember(project) { mediaBinEntries(project) }
        val binUris = binEntries.map { it.uriString }
        // 4.1: file probing off the main thread on editor open.
        val binSizes by produceState<List<Long>>(
            emptyList(), binUris) {
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) {
                binEntries.map { runCatching {
                    uriSizeBytes(context, it.uriString) }
                    .getOrDefault(-1L) } } }
        val binMissing by produceState<List<Boolean>>(
            emptyList(), binUris) {
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) {
                binEntries.map { !runCatching {
                    uriReadable(context, it.uriString) }
                    .getOrDefault(false) } } }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
            Column(Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FolderOpen,
                        contentDescription = tr("مكتبة وسائط المشروع", "Project media library"),
                        tint = MaterialTheme.colorScheme.primary)
                    Text(tr("مكتبة وسائط المشروع (${binEntries.size})", "Project media library (${binEntries.size})"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                }
                val knownBytes = binSizes.filter { it >= 0 }.sum()
                Text(tr("حجم الوسائط المرتبطة المعروف: ${formatBytes(knownBytes)}", "Known size of linked media: ${formatBytes(knownBytes)}") +
                    " • مفقود/غير مقروء: ${binMissing.count { it }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (binEntries.isEmpty()) {
                    Text(tr("لا وسائط مرتبطة بعد؛ أرفق صورة أو فيديو " +
                        "لأي مشهد، أو استورد مقاطع جاهزة دفعة واحدة.",
                        "No linked media yet; attach an image or a video " +
                            "to any scene, or import ready clips in bulk."),
                        style = MaterialTheme.typography.bodySmall)
                    SmartImportButton(project, onChange,
                        onMessage = { exportMessage = it })
                }
                binEntries.forEachIndexed { i, entry ->
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(if (binMissing.getOrElse(i) { false }) Icons.Default.LinkOff
                            else Icons.Default.CheckCircle,
                            contentDescription = if (binMissing.getOrElse(i) { false })
                                tr("وسيط مفقود", "Missing media") else "وسيط جاهز",
                            tint = if (binMissing.getOrElse(i) { false })
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.label, fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall)
                            Text(uriDisplayName(context, entry.uriString) +
                                " • " + formatBytes(binSizes.getOrElse(i) { -1L }) +
                                if (binMissing.getOrElse(i) { false })
                                    tr(" • مفقود أو انتهت صلاحيته", " • missing or the permission expired") else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (binMissing.getOrElse(i) { false })
                                    MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1)
                        }
                        TextButton(onClick = {
                            val sceneIndex = project.scenes
                                .indexOfFirst { it.id == entry.sceneId }
                            if (entry.sceneId != null && sceneIndex >= 0)
                                openSceneAt(sceneIndex)
                            else onNavigate(sectionForMediaKind(entry.kind))
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(if (entry.sceneId != null)
                                tr("المشهد", "Scene") else tr("الصوت", "Audio"))
                        }
                        TextButton(onClick = {
                            pendingRelink = entry
                            relinkPicker.safeLaunch(arrayOf(
                                when (entry.kind) {
                                    "image", "watermark", "reference" ->
                                        "image/*"
                                    "video" -> "video/*"
                                    else -> "audio/*"
                                }))
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("إعادة ربط", "Re-link"))
                        }
                        IconButton(onClick = {
                            onChange(unlinkMediaEntry(project, entry))
                            exportMessage = tr("فُك ارتباط ${entry.label}", "${entry.label} was unlinked")
                        }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete,
                                contentDescription = tr("فك ارتباط الوسيط", "Unlink the media"))
                        }
                    }
                }
            }
        }
        // ---- 2.0 prompt pack (replaces display-only BYOK fields: the app
        // is local-only, so no provider fields implying sending) ----
        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
            Column(Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AutoAwesome,
                        contentDescription = tr("مساعد البرومبتات المحلي", "Local prompt assistant"),
                        tint = MaterialTheme.colorScheme.primary)
                    Text(tr("مساعد البرومبتات المحلي", "Local prompt assistant"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                }
                Text(tr("يولّد برومبت صورة وفيديو لكل مشهد على الهاتف دون ", "Generates an image and a video prompt for every scene on the phone without ") +
                    "إنترنت. انسخ الحزمة كاملة أو احفظها ملفًا، ولّد " +
                    "الوسائط بأداتك الخارجية إن أردت، ثم أرفقها هنا. " +
                    "التطبيق نفسه لا يتصل بأي خدمة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val clipboard = context.getSystemService(
                            ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText(
                            tr("برومبتات ${project.title}", "Prompts for ${project.title}"),
                            buildPromptPack(project)))
                        exportMessage = tr("نُسخت حزمة البرومبتات كاملة", "The whole prompt pack was copied")
                    }, enabled = project.scenes.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ContentPaste,
                            contentDescription = tr("نسخ البرومبتات", "Copy the prompts"))
                        Spacer(Modifier.width(6.dp)); Text(tr("نسخ الكل", "Copy all"))
                    }
                    OutlinedButton(onClick = {
                        promptFileSaver.safeLaunch(
                            project.title.replace(" ", "_") + "_prompts.txt")
                    }, enabled = project.scenes.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Save,
                            contentDescription = tr("حفظ ملف البرومبتات", "Save the prompts file"))
                        Spacer(Modifier.width(6.dp)); Text(tr("حفظ ملف", "Save file"))
                    }
                }
                val firstMissing = project.scenes.indexOfFirst {
                    it.imageUri.isBlank() && it.videoUri.isBlank() }
                if (firstMissing >= 0) CrossLinkButton(
                    Icons.Default.Timeline,
                    tr("أول مشهد بلا وسائط: المشهد ${firstMissing + 1}", "First scene without media: scene ${firstMissing + 1}"),
                    onClick = { openSceneAt(firstMissing) })
                else if (project.scenes.isNotEmpty()) MetaChip(
                    tr("كل المشاهد جاهزة الوسائط", "Every scene has its media"), Icons.Default.CheckCircle)
            }
        }
        Spacer(Modifier.height(96.dp))
      }
      EditorFooterNav(section, onNavigate)
    }
    // 2.1 floating add-scene action, always reachable while scrolling scenes.
    if (section == EditorSection.SCENES) FloatingActionButton(
        onClick = {
            updateScenes(project.scenes +
                defaultScene(appSettings, tr("مشهد ${project.scenes.size + 1}", "Scene ${project.scenes.size + 1}")))
        },
        containerColor = StudioGoldBright,
        contentColor = StudioCharcoal,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
        Icon(Icons.Default.Add, contentDescription = tr("إضافة مشهد", "Add a scene"))
    }
    }
}

/** 2.0 teleprompter: large auto-scrolling narration for recording the
 *  voiceover on the phone. Speed and font size adjustable, tap to pause. */
@Composable
fun TeleprompterDialog(text: String, onDismiss: () -> Unit) {
    var playing by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }
    var fontSize by remember { mutableStateOf(30f) }
    val scrollState = rememberScrollState()
    LaunchedEffect(playing, speed) {
        while (playing) {
            delay(50)
            val next = scrollState.value + (speed * 2).toInt().coerceAtLeast(1)
            if (next >= scrollState.maxValue) {
                playing = false
            } else scrollState.scrollTo(next)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { StudioDialogTitle(Icons.Default.RecordVoiceOver, tr("ملقّن القراءة — سجّل تعليقك", "Teleprompter - record your narration")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth().height(320.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
                    .clickable { playing = !playing }
                    .padding(16.dp)) {
                    Text(text,
                        modifier = Modifier.verticalScroll(scrollState),
                        color = Color.White,
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * 1.6f).sp,
                        fontWeight = FontWeight.SemiBold)
                }
                Text(tr("سرعة التمرير", "Scroll speed"), style = MaterialTheme.typography.bodySmall)
                GoldSlider(value = speed, onValueChange = { speed = it },
                    valueRange = 0.3f..3f, modifier = Modifier.fillMaxWidth())
                Text(tr("حجم الخط", "Font size"), style = MaterialTheme.typography.bodySmall)
                GoldSlider(value = fontSize, onValueChange = { fontSize = it },
                    valueRange = 20f..44f, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { playing = !playing },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(if (playing) Icons.Default.Pause
                            else Icons.Default.PlayArrow,
                            contentDescription = tr("تشغيل التمرير", "Start scrolling"))
                        Spacer(Modifier.width(6.dp))
                        Text(if (playing) tr("إيقاف", "Stop") else tr("بدء التمرير", "Start scrolling"))
                    }
                    val teleScope = rememberCoroutineScope()
                    OutlinedButton(onClick = {
                        playing = false
                        teleScope.launch { scrollState.scrollTo(0) }
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("إعادة من الأعلى", "Restart from the top"))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("إغلاق", "Close")) } })
}

@Composable
fun SubtitleSection(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onPreview: () -> Unit = {},
    onNotice: (String) -> Unit = {},
    // 2.2 cross-links: cue -> its scene; empty state -> scenes
    onOpenScene: (Int) -> Unit = {},
    onOpenScenes: () -> Unit = {},
    // 2.3 save VTT/TXT text through the editor's file saver
    onSaveText: (String, String) -> Unit = { _, _ -> }
) {
    val (cues, errors) = remember(project.subtitlesSrt) { parseSrt(project.subtitlesSrt) }
    var pendingCueDelete by remember { mutableStateOf<Int?>(null) }
    // 5.6 DeepCore cue tools: last results + one-step SRT undo.
    var cueOpResults by remember(project.id) {
        mutableStateOf<List<DeepCoreCueOpResult>>(emptyList()) }
    var previousSrt by remember(project.id) { mutableStateOf<String?>(null) }
    fun applyCueOp(result: DeepCoreCueOpResult) {
        if (result.applied) {
            previousSrt = project.subtitlesSrt
            onChange(project.copy(subtitlesSrt = formatSrt(result.cues)))
        }
        cueOpResults = (listOf(result) + cueOpResults).take(5)
        onNotice(result.detail)
    }
    // 2.2 cohesion: same summary-chip language as every other section.
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MetaChip(tr("${cues.size} سطر ترجمة", "${cues.size} caption cues"), Icons.Default.Subtitles)
        MetaChip(tr("${project.scenes.size} مشاهد", "${project.scenes.size} scenes"),
            Icons.Default.Timeline)
        MetaChip(if (project.subtitleBurnIn) tr("الحرق مفعّل", "Burn-in on")
            else tr("الحرق غير مفعّل", "Burn-in off"), Icons.Default.CheckCircle)
        val uncovered = scenesWithoutCues(project, cues)
        MetaChip(tr("مشاهد بلا ترجمة: ${uncovered.size}", "Scenes without captions: ${uncovered.size}"),
            Icons.Default.Warning)
    }
    val firstUncovered = scenesWithoutCues(project, cues).firstOrNull()
    if (firstUncovered != null && cues.isNotEmpty()) CrossLinkButton(
        Icons.Default.Timeline,
        tr("أول مشهد بلا سطر ترجمة: المشهد ${firstUncovered + 1}", "First scene without a caption line: scene ${firstUncovered + 1}"),
        onClick = { onOpenScene(firstUncovered) })
    Spacer(Modifier.height(8.dp))
    // 5.6 DeepCore: clamp to video / retime to scene bounds / undo.
    DeepCoreCueToolsCard(cueOpResults)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            val totalMs = storyboardTotalMs(project.scenes)
            val clamped = deepenCoreClampCues(cues, totalMs)
            applyCueOp(DeepCoreCueOpResult(clamped,
                clamped != cues,
                if (clamped != cues)
                    tr("قُصّت الأسطر إلى حدود مدة الفيديو", "Cues were clipped to the video length")
                else tr("الأسطر داخل حدود الفيديو أصلًا", "The cues already fit inside the video")))
        }, enabled = cues.isNotEmpty() && project.scenes.isNotEmpty(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Text(tr("قصّ لحدود الفيديو", "Clip to the video length")) }
        OutlinedButton(onClick = {
            val retimed = deepenCoreRetimedToScenes(cues, project.scenes)
            applyCueOp(DeepCoreCueOpResult(retimed,
                retimed != cues,
                if (retimed != cues)
                    tr("أُعيد توقيت الأسطر داخل حدود مشاهدها", "Cues were re-timed inside their scenes")
                else tr("لا سطر يتجاوز حدود مشهده", "No cue goes past its scene")))
        }, enabled = cues.isNotEmpty() && project.scenes.isNotEmpty(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Text(tr("إعادة توقيت على المشاهد", "Re-time onto the scenes")) }
        OutlinedButton(onClick = {
            val prev = previousSrt
            if (prev != null) {
                onChange(project.copy(subtitlesSrt = prev))
                previousSrt = null
                onNotice(tr("تراجعت عن آخر عملية أسطر", "Reverted the last caption change"))
            }
        }, enabled = previousSrt != null,
            modifier = Modifier.heightIn(min = 48.dp)) {
            Text(tr("تراجع عن عملية الأسطر", "Undo the caption change")) }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onImport,
            modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Default.FileUpload, contentDescription = tr("استيراد SRT", "Import SRT"))
            Spacer(Modifier.width(6.dp)); Text(tr("استيراد SRT", "Import SRT"))
        }
        OutlinedButton(onClick = onExport,
            enabled = project.subtitlesSrt.isNotBlank(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Default.FileDownload, contentDescription = tr("تصدير SRT", "Export SRT"))
            Spacer(Modifier.width(6.dp)); Text(tr("تصدير SRT", "Export SRT"))
        }
        OutlinedButton(onClick = {
            onSaveText(project.title.replace(" ", "_") + ".vtt",
                formatVtt(cues))
        }, enabled = cues.isNotEmpty(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Default.FileDownload, contentDescription = tr("تصدير VTT", "Export VTT"))
            Spacer(Modifier.width(6.dp)); Text(tr("تصدير VTT", "Export VTT"))
        }
        OutlinedButton(onClick = {
            onSaveText(project.title.replace(" ", "_") + ".txt",
                formatSubtitleTxt(cues))
        }, enabled = cues.isNotEmpty(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Default.FileDownload, contentDescription = tr("تصدير TXT", "Export TXT"))
            Spacer(Modifier.width(6.dp)); Text(tr("تصدير TXT", "Export TXT"))
        }
        OutlinedButton(onClick = {
            val start = (cues.lastOrNull()?.endMs ?: 0L)
            val next = cues + SubtitleCue(start, start + 3000, tr("نص جديد", "New text"))
            onChange(project.copy(subtitlesSrt = formatSrt(next)))
        }, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Default.Add, contentDescription = tr("إضافة سطر ترجمة", "Add a caption cue"))
            Spacer(Modifier.width(6.dp)); Text(tr("إضافة سطر", "Add a cue"))
        }
    }
    // 1.3 fix: total duration computed in composition, not inside onClick
    // (remember() in a click lambda does not compile).
    val totalSceneSec = remember(project.scenes) {
        project.scenes.sumOf { it.duration } }
    OutlinedButton(onClick = {
        val generated = narrationToCues(project.narration, totalSceneSec)
        if (generated.isNotEmpty()) {
            onChange(project.copy(subtitlesSrt = formatSrt(generated)))
            onNotice(tr("وُلّدت ${generated.size} أسطر ترجمة؛ راجع توقيتها", "Generated ${generated.size} caption cues; review their timing"))
        } else onNotice(tr("تعذر توليد الترجمة: اكتب نص التعليق أولًا", "Captions could not be generated: write the narration text first"))
    }, enabled = project.narration.isNotBlank() &&
        project.scenes.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Icon(Icons.Default.AutoAwesome, contentDescription = tr("توليد الترجمة", "Generate captions"))
        Spacer(Modifier.width(6.dp))
        Text(tr("توليد الترجمة من نص التعليق (تقسيم جمل وتوقيت تقديري)", "Generate captions from the narration text (sentence split, estimated timing)"),
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    // 2.0: shift all cues and find/replace inside subtitles.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            onChange(project.copy(
                subtitlesSrt = formatSrt(nudgeCues(cues, -500))))
            onNotice(tr("أُزيحت الترجمة نصف ثانية للخلف", "Captions shifted half a second earlier"))
        }, enabled = cues.isNotEmpty(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Text(tr("إزاحة الكل −٠٫٥ث", "Shift all -0.5s"))
        }
        OutlinedButton(onClick = {
            onChange(project.copy(
                subtitlesSrt = formatSrt(nudgeCues(cues, 500))))
            onNotice(tr("أُزيحت الترجمة نصف ثانية للأمام", "Captions shifted half a second later"))
        }, enabled = cues.isNotEmpty(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Text(tr("إزاحة الكل +٠٫٥ث", "Shift all +0.5s"))
        }
    }
    var cueFind by remember { mutableStateOf("") }
    var cueReplace by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(cueFind, { cueFind = it },
            label = { Text(tr("بحث في الترجمة", "Search the captions")) },
            modifier = Modifier.weight(1f), singleLine = true)
        OutlinedTextField(cueReplace, { cueReplace = it },
            label = { Text(tr("استبدال بـ", "Replace with")) },
            modifier = Modifier.weight(1f), singleLine = true)
        OutlinedButton(onClick = {
            val (updated, count) = replaceInCues(cues, cueFind, cueReplace)
            if (count > 0) {
                onChange(project.copy(subtitlesSrt = formatSrt(updated)))
                onNotice(tr("استُبدل $count موضع في الترجمة", "Replaced $count places in the captions"))
            } else onNotice(tr("لم يُعثر على النص في الترجمة", "The text was not found in the captions"))
        }, enabled = cueFind.isNotEmpty() && cues.isNotEmpty(),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Text(tr("استبدال الكل", "Replace all"))
        }
    }
    OutlinedButton(onClick = onPreview,
        modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Default.Visibility, contentDescription = tr("معاينة الفيديو", "Video preview"))
        Spacer(Modifier.width(6.dp)); Text(tr("إلى معاينة الفيديو", "To the video preview"))
    }
    if (cues.isEmpty()) {
        EmptyState(Icons.Default.Subtitles, tr("لا أسطر ترجمة بعد", "No caption cues yet"),
            tr("استورد ملف SRT أو ولّد الأسطر من نص التعليق أو أضف سطرًا يدويًا.", "Import an SRT file, generate the cues from the narration text, or add one by hand."),
            actionLabel = tr("إلى المشاهد ونص التعليق", "To the scenes and narration text"),
            onAction = onOpenScenes)
    }
    if (errors.isNotEmpty()) {
        Text(tr("أخطاء في الترجمة: ", "Caption problems: ") + errors.joinToString(tr("؛ ", "; ")),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall)
    }
    cues.forEachIndexed { index, cue ->
        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape)
                        .background(goldBrush()),
                        contentAlignment = Alignment.Center) {
                        Text("${index + 1}", fontWeight = FontWeight.Bold,
                            color = StudioCharcoal,
                            style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedTextField(
                        (cue.startMs / 1000.0).toString(),
                        { value ->
                            val sec = value.toDoubleOrNull()
                            if (sec != null) {
                                val updated = cues.toMutableList()
                                updated[index] = cue.copy(startMs = (sec * 1000).toLong())
                                onChange(project.copy(subtitlesSrt = formatSrt(updated)))
                            }
                        },
                        label = { Text(tr("بداية (ث)", "Start (s)")) },
                        modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(
                        (cue.endMs / 1000.0).toString(),
                        { value ->
                            val sec = value.toDoubleOrNull()
                            if (sec != null) {
                                val updated = cues.toMutableList()
                                updated[index] = cue.copy(endMs = (sec * 1000).toLong())
                                onChange(project.copy(subtitlesSrt = formatSrt(updated)))
                            }
                        },
                        label = { Text(tr("نهاية (ث)", "End (s)")) },
                        modifier = Modifier.weight(1f), singleLine = true)
                    IconButton(onClick = { pendingCueDelete = index },
                        modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = tr("حذف السطر", "Delete the cue"))
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaChip(tr("من ${cue.startMs / 1000.0}ث إلى ", "from ${cue.startMs / 1000.0}s to ") +
                        tr("${cue.endMs / 1000.0}ث", "${cue.endMs / 1000.0}s"), Icons.Default.Timeline)
                    MetaChip(tr("المدة ", "Length ") +
                        tr("${(cue.endMs - cue.startMs) / 1000.0}ث", "${(cue.endMs - cue.startMs) / 1000.0}s"),
                        Icons.Default.Speed)
                    val cueScene = sceneIndexForCue(cue, project.scenes)
                    if (cueScene != null) CrossLinkButton(
                        Icons.Default.Timeline,
                        tr("المشهد ${cueScene + 1}", "Scene ${cueScene + 1}"),
                        onClick = { onOpenScene(cueScene) })
                }
                OutlinedTextField(cue.text, { value ->
                    val updated = cues.toMutableList()
                    updated[index] = cue.copy(text = value)
                    onChange(project.copy(subtitlesSrt = formatSrt(updated)))
                }, label = { Text(tr("النص", "Text")) }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        applyCueOp(deepenCoreSplitCueAt(cues, index))
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ContentCut,
                            contentDescription = tr("تقسيم السطر", "Split the cue"))
                        Spacer(Modifier.width(4.dp)); Text(tr("تقسيم", "Split"))
                    }
                    OutlinedButton(onClick = {
                        applyCueOp(deepenCoreMergeCueAt(cues, index))
                    }, enabled = index < cues.lastIndex,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("دمج مع التالي", "Merge with the next"))
                    }
                    OutlinedButton(onClick = {
                        applyCueOp(deepenCoreShiftCuesFrom(
                            cues, index, -500))
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("إزاحة من هنا −٠٫٥ث", "Shift from here -0.5s"))
                    }
                    OutlinedButton(onClick = {
                        applyCueOp(deepenCoreShiftCuesFrom(
                            cues, index, 500))
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("إزاحة من هنا +٠٫٥ث", "Shift from here +0.5s"))
                    }
                }
            }
        }
    }
    pendingCueDelete?.let { cueIndex ->
        AlertDialog(
            onDismissRequest = { pendingCueDelete = null },
            icon = { Icon(Icons.Default.Warning,
                contentDescription = tr("تأكيد حذف سطر الترجمة", "Confirm deleting the caption cue")) },
            title = { StudioDialogTitle(Icons.Default.Warning, tr("حذف سطر الترجمة؟", "Delete the caption cue?")) },
            text = { Text(tr("سيُحذف السطر ${cueIndex + 1} من الترجمة.", "Cue ${cueIndex + 1} will be removed from the captions.")) },
            confirmButton = { TextButton(onClick = {
                onChange(project.copy(subtitlesSrt = formatSrt(
                    cues.filterIndexed { i, _ -> i != cueIndex })))
                pendingCueDelete = null },
                modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("حذف", "Delete")) } },
            dismissButton = { TextButton(onClick = { pendingCueDelete = null },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("إلغاء", "Cancel")) } })
    }
    SubHeader(Icons.Default.Subtitles, tr("أسلوب الترجمة والحرق", "Caption style and burn-in"))
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable {
                onChange(project.copy(
                    subtitleBurnIn = !project.subtitleBurnIn)) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.Subtitles,
                contentDescription = tr("حرق الترجمة", "Burn the captions in"),
                tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Column(Modifier.weight(1f)) {
                Text(tr("حرق الترجمة داخل الفيديو", "Burn the captions into the video"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(if (project.subtitleBurnIn)
                        tr("مفعّل: ستظهر الأسطر داخل الفيديو المُصدَّر", "On: the cues appear inside the exported video")
                    else tr("غير مفعّل: لن تظهر الترجمة في الفيديو", "Off: the captions will not appear in the video"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Switch(checked = project.subtitleBurnIn,
                onCheckedChange = {
                    onChange(project.copy(subtitleBurnIn = it)) })
        }
    }
    Text(tr("إعدادات أسلوب جاهزة", "Ready style presets"),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold)
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("hormozi" to tr("هورموزي (كبير أصفر)", "Hormozi (big yellow)"),
            "documentary" to tr("وثائقي (أبيض)", "Documentary (white)"),
            "cinematic" to tr("سينمائي (سماوي)", "Cinematic (cyan)")).forEach { (preset, label) ->
            OutlinedButton(onClick = {
                onChange(applySubtitleStylePreset(project, preset))
                onNotice(tr("طُبّق أسلوب الترجمة: $label", "Caption style applied: $label"))
            }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(label)
            }
        }
    }
    ChoiceRow(tr("موضع الترجمة على الشاشة", "Caption position on screen"),
        listOf("bottom" to tr("أسفل", "Bottom"), "center" to tr("وسط", "Center"), "top" to tr("أعلى", "Top")),
        project.subtitlePosition) {
            onChange(project.copy(subtitlePosition = it)) }
    ChoiceRow(tr("لون الترجمة", "Caption colour"),
        listOf("white" to tr("أبيض", "White"), "yellow" to tr("أصفر", "Yellow"), "cyan" to tr("سماوي", "Cyan")),
        project.subtitleColor) { onChange(project.copy(subtitleColor = it)) }
    Text(tr("حجم الترجمة: ${(project.subtitleScale * 100).toInt()}٪", "Caption size: ${(project.subtitleScale * 100).toInt()}%"),
        style = MaterialTheme.typography.bodySmall)
    GoldSlider(value = project.subtitleScale,
        onValueChange = { onChange(project.copy(subtitleScale = it)) },
        valueRange = 0.5f..2f, modifier = Modifier.fillMaxWidth())
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable {
                onChange(project.copy(
                    subtitleBackground = !project.subtitleBackground)) }) {
        Text(tr("خلفية داكنة خلف النص", "Dark background behind the text"), Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall)
        Switch(checked = project.subtitleBackground,
            onCheckedChange = {
                onChange(project.copy(subtitleBackground = it)) })
    }
    // 2.1 style preview: chosen colour/size/background over a gradient
    // sample frame in the project ratio (sample text when no cues yet).
    val previewCueText = cues.firstOrNull()?.text
        ?: tr("نص ترجمة تجريبي — هكذا سيظهر داخل الفيديو", "Sample caption - this is how it looks in the video")
    val previewVertical = project.platform.contains("9:16")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CinemaArchFrame(Modifier.fillMaxWidth(
                if (previewVertical) 0.55f else 1f)
            .aspectRatio(if (previewVertical) 9f / 16f else 16f / 9f)) {
          // 4.3: preview over a real scene frame when one exists.
          project.scenes.firstOrNull {
              it.imageUri.isNotBlank() || it.videoUri.isNotBlank() }
              ?.let { StoryboardSceneImage(it, Modifier.fillMaxSize()) }
          Box(Modifier.fillMaxSize().padding(16.dp),
            contentAlignment = when (project.subtitlePosition) {
                "top" -> Alignment.TopCenter
                "center" -> Alignment.Center
                else -> Alignment.BottomCenter
            }) {
            Text(previewCueText,
                color = when (project.subtitleColor) {
                    "yellow" -> Color.Yellow
                    "cyan" -> Color.Cyan
                    else -> Color.White
                },
                fontSize = (18f * project.subtitleScale).sp,
                lineHeight = (24f * project.subtitleScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = if (project.subtitleBackground)
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                else Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
          }
        }
    }
    Text(tr("معاينة شكل الترجمة داخل إطار سينما مقوّس", "Caption style preview inside a cinematic arch frame") +
        if (cues.isNotEmpty()) tr(" (أول سطر فعلي).", " (first real cue).") else tr(" (نص تجريبي).", " (sample text)."),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}


@Composable
fun SceneCard(
    index: Int, scene: Scene, project: VideoProject, selected: Boolean,
    canMoveUp: Boolean, canMoveDown: Boolean,
    onMove: (Int) -> Unit, onChange: (Scene) -> Unit,
    onSplit: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit,
    onApplyMotionToAll: () -> Unit = {},
    onApplyMotionToFollowing: () -> Unit = {},
    onApplyFilterToAll: () -> Unit = {},
    onCopySettingsToAll: () -> Unit = {},
    // 2.2 cross-links + hoisted expansion (survives section switches)
    startSec: Int = 0,
    cueCount: Int = 0,
    expanded: Boolean = false,
    onExpandedChange: (Boolean) -> Unit = {},
    onOpenSubtitles: () -> Unit = {},
    onInsertAfter: () -> Unit = {},
    // 5.6 DeepCore: merge with next scene (preview + confirm in card).
    onMergeNext: () -> Unit = {},
    // 3.7: project-level changes (generation history logging)
    onProjectChange: (VideoProject) -> Unit = {}
) {
    var confirmDelete by remember(scene.id) { mutableStateOf(false) }
    var confirmMerge by remember(scene.id) { mutableStateOf(false) }
    var panelMessage by remember(scene.id) { mutableStateOf("") }
    LaunchedEffect(selected) { if (selected) onExpandedChange(true) }
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(sceneAfterMediaAttached(scene, "image", uri.toString()))
        }
    }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val attached = sceneAfterMediaAttached(
                scene, "video", uri.toString())
            onProjectChange(logGenImported(
                project.copy(scenes = project.scenes.map {
                    if (it.id == attached.id) attached else it }),
                listOf(scene.id)))
        }
    }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp,
            if (selected) StudioGold
            else StudioGold.copy(alpha = 0.30f)),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (selected) 5.dp else 2.dp)) {
        Column(Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SprocketRow(holeColor = StudioGold.copy(
                alpha = if (selected) 0.85f else 0.35f))
            sceneLabelColorArgb(scene.colorLabel)?.let { argb ->
                Box(Modifier.fillMaxWidth().height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(argb)))
            }
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(34.dp).clip(CircleShape)
                    .background(goldBrush()),
                    contentAlignment = Alignment.Center) {
                    Text("$index", fontWeight = FontWeight.Bold,
                        color = StudioCharcoal,
                        style = MaterialTheme.typography.labelMedium)
                }
                SceneThumbnail(scene)
                Column(Modifier.weight(1f)) {
                    Text(scene.title.ifBlank { tr("المشهد $index", "Scene $index") } +
                        if (selected) tr(" • محدد", " • selected") else "",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetaChip(tr("${scene.duration} ثوانٍ", "${scene.duration} seconds"),
                            Icons.Default.Speed)
                        MetaChip(motionLabel38(scene.motion),
                            Icons.Default.AutoAwesome)
                        if (scene.motionParallax > 0.01f)
                            MetaChip(tr("بارالاكس", "Parallax"), Icons.Default.Timeline)
                        if (scene.imageUri.isNotBlank() ||
                            scene.videoUri.isNotBlank())
                            MetaChip(tr("وسائط جاهزة", "Media ready"), Icons.Default.CheckCircle)
                        else MetaChip(tr("بلا وسائط", "No media"), Icons.Default.Warning)
                        MetaChip(tr("يبدأ ${formatDuration(startSec)}", "Starts ${formatDuration(startSec)}"),
                            Icons.Default.Timeline)
                        if (cueCount > 0)
                            MetaChip(tr("$cueCount سطر ترجمة", "$cueCount caption cues"),
                                Icons.Default.Subtitles)
                        MetaChip(genStateLabel(effectiveGenState(scene)),
                            Icons.Default.AutoAwesome)
                        ClipQualityBadge(scene)
                        if (scene.locked)
                            MetaChip(tr("مقفل", "Locked"), Icons.Default.Lock)
                        if (scene.notes.isNotBlank())
                            MetaChip(tr("فيه ملاحظات", "Has notes"), Icons.Default.Info)
                    }
                }
                IconButton(onClick = { onExpandedChange(!expanded) },
                    modifier = Modifier.size(48.dp)) {
                    Icon(if (expanded) Icons.Default.ExpandLess
                        else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) tr("طيّ المشهد", "Collapse the scene") else tr("فتح المشهد", "Expand the scene"))
                }
                IconButton(onClick = {
                        onChange(scene.copy(locked = !scene.locked)) },
                    modifier = Modifier.size(48.dp)) {
                    Icon(if (scene.locked) Icons.Default.Lock
                        else Icons.Default.LockOpen,
                        contentDescription = if (scene.locked)
                            tr("فتح قفل المشهد", "Unlock the scene") else tr("قفل المشهد", "Lock the scene"),
                        tint = if (scene.locked)
                            MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme
                                .onSurfaceVariant)
                }
                IconButton(onClick = { confirmDelete = true },
                    enabled = !scene.locked,
                    modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = tr("حذف المشهد", "Delete the scene"))
                }
            }
            // 1.4 quick actions: attach media without expanding the card.
            // 2.1: move up/down live here too, keeping the header scannable.
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMove(-1) },
                    enabled = canMoveUp && !scene.locked,
                    modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.KeyboardArrowUp,
                        contentDescription = tr("تحريك للأعلى", "Move up"))
                }
                IconButton(onClick = { onMove(1) },
                    enabled = canMoveDown && !scene.locked,
                    modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown,
                        contentDescription = tr("تحريك للأسفل", "Move down"))
                }
                OutlinedButton(onClick = { imagePicker.safeLaunch(arrayOf("image/*")) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate,
                        contentDescription = tr("إرفاق صورة سريعًا", "Attach an image quickly"))
                    Spacer(Modifier.width(4.dp))
                    Text(if (scene.imageUri.isBlank()) tr("صورة", "Image") else tr("تغيير الصورة", "Change the image"))
                }
                OutlinedButton(onClick = { videoPicker.safeLaunch(arrayOf("video/*")) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.VideoLibrary,
                        contentDescription = tr("إرفاق فيديو سريعًا", "Attach a video quickly"))
                    Spacer(Modifier.width(4.dp))
                    Text(if (scene.videoUri.isBlank()) tr("فيديو", "Video") else tr("تغيير الفيديو", "Change the video"))
                }
                CrossLinkButton(Icons.Default.Subtitles,
                    tr("الترجمة عند ${formatDuration(startSec)}", "Captions at ${formatDuration(startSec)}"),
                    onClick = onOpenSubtitles)
            }
            if (confirmDelete) AlertDialog(
                onDismissRequest = { confirmDelete = false },
                icon = { Icon(Icons.Default.Warning,
                    contentDescription = tr("تأكيد حذف المشهد", "Confirm deleting the scene")) },
                title = { StudioDialogTitle(Icons.Default.Warning, tr("حذف المشهد؟", "Delete the scene?")) },
                text = { Text(tr("سيُحذف «${scene.title}» من المشروع، ", "\"${scene.title}\" will be removed from the project, ") +
                    tr("ويمكن التراجع فورًا من شريط الإشعار.", "and you can undo it right away from the notice bar.")) },
                confirmButton = { TextButton(onClick = {
                    confirmDelete = false; onDelete() },
                    modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("حذف", "Delete")) } },
                dismissButton = { TextButton(onClick = { confirmDelete = false },
                    modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("إلغاء", "Cancel")) } })
            if (expanded) {
                SubHeader(Icons.Default.Tune, tr("بيانات المشهد ومدته", "Scene details and duration"))
                OutlinedTextField(scene.title, { onChange(scene.copy(title = it)) },
                    label = { Text(tr("عنوان المشهد", "Scene title")) }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { onChange(scene.copy(
                        duration = (scene.duration - 1).coerceAtLeast(1))) },
                        enabled = !scene.locked,
                        modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Remove, contentDescription = tr("إنقاص المدة", "Decrease the duration"))
                    }
                    OutlinedTextField(scene.duration.toString(), {
                        onChange(scene.copy(
                            duration = it.toIntOrNull()?.coerceIn(1, 600)
                                ?: scene.duration))
                    }, label = { Text(tr("المدة بالثواني", "Duration in seconds")) },
                        enabled = !scene.locked,
                        modifier = Modifier.weight(1f), singleLine = true)
                    IconButton(onClick = { onChange(scene.copy(
                        duration = (scene.duration + 1).coerceAtMost(600))) },
                        enabled = !scene.locked,
                        modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Add, contentDescription = tr("زيادة المدة", "Increase the duration"))
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSplit,
                        enabled = scene.duration >= 2,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ContentCut, contentDescription = tr("تقسيم المشهد", "Split the scene"))
                        Spacer(Modifier.width(6.dp)); Text(tr("تقسيم المشهد", "Split the scene"))
                    }
                    OutlinedButton(onClick = onDuplicate,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = tr("تكرار المشهد", "Duplicate the scene"))
                        Spacer(Modifier.width(6.dp)); Text(tr("تكرار المشهد", "Duplicate the scene"))
                    }
                    OutlinedButton(onClick = onInsertAfter,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Add,
                            contentDescription = tr("إدراج مشهد بعد هذا", "Insert a scene after this one"))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("إدراج بعده", "Insert after"))
                    }
                    // 5.6 DeepCore merge-with-next (locked-safe).
                    val mergePreview = deepenCoreMergePreview(
                        project.scenes, index - 1)
                    OutlinedButton(onClick = { confirmMerge = true },
                        enabled = mergePreview.valid && !scene.locked &&
                            project.scenes.getOrNull(index)?.locked != true,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Merge,
                            contentDescription = tr("دمج مع المشهد التالي", "Merge with the next scene"))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("دمج مع التالي", "Merge with the next"))
                    }
                }
                if (confirmMerge) {
                    val preview = deepenCoreMergePreview(
                        project.scenes, index - 1)
                    AlertDialog(
                        onDismissRequest = { confirmMerge = false },
                        title = { Text(tr("دمج المشهدين؟", "Merge the two scenes?")) },
                        text = { Text(
                            tr("سيُدمج «${preview.title}» مع المشهد التالي ", "\"${preview.title}\" will merge with the next scene ") +
                            tr("بمدة ${preview.newDurationSec} ثانية", "for ${preview.newDurationSec} seconds") +
                            (if (preview.lostSec > 0)
                                tr(" (يُفقد ${preview.lostSec} ثانية فوق سقف 600)", " (${preview.lostSec} seconds are lost above the 600 cap)")
                             else "") +
                            tr(". البرومبتات والوسائط والملاحظات تُحفظ، ", ". Prompts, media and notes are kept, ") +
                            tr("والتراجع متاح بعد الدمج.", "and the merge can be undone.")) },
                        confirmButton = { Button(onClick = {
                            confirmMerge = false
                            onMergeNext()
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("دمج", "Merge")) } },
                        dismissButton = { TextButton(
                            onClick = { confirmMerge = false },
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("إلغاء", "Cancel")) } })
                }
                ChoiceRow(tr("لون تمييز المشهد", "Scene colour label"),
                    listOf("none" to tr("بلا لون", "No colour"), "gold" to tr("ذهبي", "Gold"),
                        "green" to tr("أخضر", "Green"), "blue" to tr("أزرق", "Blue"),
                        "red" to tr("أحمر", "Red"), "purple" to tr("بنفسجي", "Purple")),
                    scene.colorLabel) {
                        onChange(scene.copy(colorLabel = it)) }
                if (scene.locked) Text(
                    tr("المشهد مقفل: لا حذف ولا تحريك ولا تغيير مدة ", "The scene is locked: no deleting, moving or duration change ") +
                        tr("حتى تفتح القفل من أيقونة القفل أعلى البطاقة.", "until you unlock it from the lock icon on the card."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary)
                SubHeader(Icons.Default.AutoAwesome, tr("البرومبتات والملاحظات", "Prompts and notes"))
                OutlinedTextField(scene.imagePrompt,
                    { onChange(scene.copy(imagePrompt = it)) },
                    label = { Text(tr("برومبت الصورة", "Image prompt")) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(scene.videoPrompt,
                    { onChange(scene.copy(videoPrompt = it)) },
                    label = { Text(tr("برومبت تحريك المشهد", "Scene motion prompt")) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedButton(onClick = {
                    onChange(scene.copy(
                        imagePrompt = buildImagePrompt(project, scene),
                        videoPrompt = buildVideoPrompt(project, scene)))
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = tr("توليد برومبتات", "Generate prompts"))
                    Spacer(Modifier.width(6.dp)); Text(tr("توليد برومبتات محليًا", "Generate prompts locally"))
                }
                // 5.2 deepening pack: copy-ready prompt for this scene.
                OutlinedButton(onClick = {
                    val clipboard = context.getSystemService(
                        ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText(
                        tr("برومبت المشهد $index", "Scene $index prompt"),
                        deepenScenePromptCopy(scene, index - 1,
                            project.styleLock)))
                    panelMessage = tr("نُسخ برومبت المشهد $index جاهزًا للتوليد الخارجي", "Scene $index prompt copied, ready for external generation")
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.ContentPaste,
                        contentDescription = tr("نسخ برومبت المشهد", "Copy the scene prompt"))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("نسخ برومبت هذا المشهد", "Copy this scene's prompt"))
                }
                if (panelMessage.isNotBlank()) Text(panelMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(scene.notes, { onChange(scene.copy(notes = it)) },
                    label = { Text(tr("ملاحظات الإنتاج", "Production notes")) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                SubHeader(Icons.Default.Timeline, tr("الحركة المحلية والانتقال", "Local motion and transition"))
                MotionRecipePanel38(scene, onChange,
                    onApplyToAll = onApplyMotionToAll,
                    onApplyToFollowing = onApplyMotionToFollowing)
                ChoiceRow(tr("الانتقال إلى هذا المشهد", "Transition into this scene"),
                    listOf("cut" to tr("قطع", "Cut"), "fade" to tr("تلاشي أسود", "Black fade")),
                    scene.transition) { onChange(scene.copy(transition = it)) }
                SubHeader(Icons.Default.Tune, tr("فلاتر المشهد", "Scene filters"))
                Text(tr("سطوع ${(scene.brightness * 100).toInt()} • ", "brightness ${(scene.brightness * 100).toInt()} • ") +
                    tr("تباين ${(scene.contrast * 100).toInt()}٪ • ", "contrast ${(scene.contrast * 100).toInt()}% • ") +
                    tr("تشبع ${(scene.saturation * 100).toInt()}٪", "saturation ${(scene.saturation * 100).toInt()}%"),
                    style = MaterialTheme.typography.bodySmall)
                GoldSlider(value = scene.brightness,
                    onValueChange = { onChange(scene.copy(brightness = it)) },
                    valueRange = -0.5f..0.5f, modifier = Modifier.fillMaxWidth())
                GoldSlider(value = scene.contrast,
                    onValueChange = { onChange(scene.copy(contrast = it)) },
                    valueRange = 0.5f..1.5f, modifier = Modifier.fillMaxWidth())
                GoldSlider(value = scene.saturation,
                    onValueChange = { onChange(scene.copy(saturation = it)) },
                    valueRange = 0f..2f, modifier = Modifier.fillMaxWidth())
                if (sceneHasFilter(scene)) {
                    TextButton(onClick = {
                        onChange(scene.copy(brightness = 0f, contrast = 1f,
                            saturation = 1f))
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.RestartAlt, contentDescription = tr("إعادة الفلاتر", "Reset the filters"))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("إعادة الفلاتر للوضع الطبيعي", "Reset the filters to neutral"))
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("warm" to tr("دافئ", "Warm"), "cold" to tr("بارد", "Cold"),
                        "cinematic" to tr("سينمائي", "Cinematic"),
                        "bw" to tr("أبيض وأسود", "Black and white")).forEach { (preset, label) ->
                        OutlinedButton(onClick = {
                            onChange(applyFilterPresetToScene(
                                scene, preset))
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("فلتر $label", "Filter $label"))
                        }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onApplyFilterToAll,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Tune,
                            contentDescription = tr("تطبيق الفلاتر على الكل", "Apply the filters to every scene"))
                        Spacer(Modifier.width(4.dp)); Text(tr("الفلاتر على الكل", "Filters on all"))
                    }
                    OutlinedButton(onClick = onCopySettingsToAll,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ContentCopy,
                            contentDescription = tr("نسخ إعدادات المشهد للكل", "Copy this scene's settings to every scene"))
                        Spacer(Modifier.width(4.dp)); Text(tr("نسخ الإعدادات للكل", "Settings on all"))
                    }
                }
                SubHeader(Icons.Default.FolderOpen, tr("الوسائط المرتبطة", "Linked media"))
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { imagePicker.safeLaunch(arrayOf("image/*")) },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.AddPhotoAlternate,
                            contentDescription = tr("إرفاق صورة", "Attach an image"))
                        Spacer(Modifier.width(6.dp))
                        Text(if (scene.imageUri.isBlank()) tr("إرفاق صورة", "Attach an image") else tr("تغيير الصورة", "Change the image"))
                    }
                    OutlinedButton(onClick = { videoPicker.safeLaunch(arrayOf("video/*")) },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.VideoLibrary,
                            contentDescription = tr("إرفاق فيديو", "Attach a video"))
                        Spacer(Modifier.width(6.dp))
                        Text(if (scene.videoUri.isBlank()) tr("إرفاق فيديو", "Attach a video") else tr("تغيير الفيديو", "Change the video"))
                    }
                }
                if (scene.imageUri.isNotBlank()) Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = tr("الصورة مرفقة", "Image attached"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp))
                    Text(tr("الصورة مرفقة", "Image attached"), color = MaterialTheme.colorScheme.primary)
                }
                if (scene.videoUri.isNotBlank()) Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = tr("الفيديو مرفق", "Video attached"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp))
                    Text(tr("الفيديو مرفق", "Video attached"), color = MaterialTheme.colorScheme.primary)
                }
                if (scene.imageUri.isNotBlank() && scene.videoUri.isNotBlank()) {
                    Text(tr("المشهد فيه صورة وفيديو؛ اختر ما يُستخدم في التصدير:", "This scene has both an image and a video; choose what the export uses:"),
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = scene.preferredMedia == "video",
                            onClick = { onChange(scene.copy(preferredMedia = "video")) },
                            label = { Text(tr("استخدام الفيديو", "Use the video")) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioGoldBright,
                                selectedLabelColor = StudioCharcoal))
                        FilterChip(selected = scene.preferredMedia == "image",
                            onClick = { onChange(scene.copy(preferredMedia = "image")) },
                            label = { Text(tr("استخدام الصورة", "Use the image")) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioGoldBright,
                                selectedLabelColor = StudioCharcoal))
                    }
                }
                // 2.0 real scene editing: trim, scene audio, focus point.
                SubHeader(Icons.Default.LibraryMusic,
                    tr("صوت المشهد والتركيز والحالة", "Scene audio, focus and status"))
                if (scene.videoUri.isNotBlank()) {
                    Text(tr("قصّ الفيديو: يبدأ من ", "Video trim: starts at ") +
                        tr("${"%.1f".format(scene.trimStartSec)}ث ويستمر ",
                            "${"%.1f".format(scene.trimStartSec)}s and runs ") +
                        tr("${scene.duration}ث", "${scene.duration}s"),
                        style = MaterialTheme.typography.bodySmall)
                    GoldSlider(value = scene.trimStartSec,
                        onValueChange = {
                            onChange(scene.copy(trimStartSec = it)) },
                        valueRange = 0f..60f, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp).clickable {
                                onChange(scene.copy(
                                    muteVideoAudio = !scene.muteVideoAudio)) }) {
                        Checkbox(checked = scene.muteVideoAudio,
                            onCheckedChange = {
                                onChange(scene.copy(muteVideoAudio = it)) })
                        Text(tr("كتم صوت مقطع الفيديو", "Mute the video clip's audio"), Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (!scene.muteVideoAudio) {
                        Text(tr("مستوى صوت المقطع: ", "Clip volume: ") +
                            tr("${(scene.videoVolume * 100).toInt()}٪", "${(scene.videoVolume * 100).toInt()}%"),
                            style = MaterialTheme.typography.bodySmall)
                        GoldSlider(value = scene.videoVolume,
                            onValueChange = {
                                onChange(scene.copy(videoVolume = it)) },
                            valueRange = 0f..1f,
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                if (scene.imageUri.isNotBlank()) {
                    Text(tr("نقطة تركيز الصورة (تبقى داخل الإطار عند القصّ): ", "Image focus point (kept inside the frame when cropping): ") +
                        tr("أفقي ${(scene.focusX * 100).toInt()}٪ • ", "horizontal ${(scene.focusX * 100).toInt()}% • ") +
                        tr("عمودي ${(scene.focusY * 100).toInt()}٪", "vertical ${(scene.focusY * 100).toInt()}%"),
                        style = MaterialTheme.typography.bodySmall)
                    GoldSlider(value = scene.focusX,
                        onValueChange = { onChange(scene.copy(focusX = it)) },
                        valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
                    GoldSlider(value = scene.focusY,
                        onValueChange = { onChange(scene.copy(focusY = it)) },
                        valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
                    if (scene.focusX != 0.5f || scene.focusY != 0.5f)
                        TextButton(onClick = {
                            onChange(scene.copy(focusX = 0.5f, focusY = 0.5f))
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("إعادة التركيز للوسط", "Reset the focus to the center")) }
                }
                GenerationScenePanel(project, scene, onChange,
                    onProjectChange = onProjectChange,
                    onMessage = { panelMessage = it })
                ClipQualityPanel(project, scene, onChange,
                    onProjectChange = onProjectChange,
                    onMessage = { panelMessage = it })
                GenerationHistoryScenePanel(project, scene,
                    onProjectChange = onProjectChange,
                    onMessage = { panelMessage = it })
                SceneReferencesPanel(scene, onChange,
                    onMessage = { panelMessage = it })
                if (panelMessage.isNotBlank()) Text(panelMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
}


// ---------------------------------------------------------------------------
// 2.0 real local services: media info, MediaStore, share, preflight, probe
// ---------------------------------------------------------------------------

fun uriDisplayName(context: Context, uriString: String): String {
    if (uriString.isBlank()) return ""
    val uri = Uri.parse(uriString)
    val queried = runCatching {
        context.contentResolver.query(uri,
            arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
    return queried ?: uri.lastPathSegment ?: uriString
}

fun uriSizeBytes(context: Context, uriString: String): Long {
    if (uriString.isBlank()) return -1
    val uri = Uri.parse(uriString)
    val queried = runCatching {
        context.contentResolver.query(uri,
            arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
        }
    }.getOrNull() ?: -1L
    if (queried >= 0) return queried
    return runCatching {
        DocumentFile.fromSingleUri(context, uri)?.length() ?: -1L
    }.getOrDefault(-1L)
}

data class MediaBinEntry(
    val kind: String, val label: String, val uriString: String,
    val sceneId: String? = null,
    // 4.3: reference entries carry their exact target so re-link/unlink
    // can never fall through to the watermark.
    val refRole: String = "", val refIndex: Int = -1
)

/** 4.3 pure re-link: every bin kind writes only its own field. */
fun relinkMediaEntry(project: VideoProject, entry: MediaBinEntry,
                     newUri: String): VideoProject = when (entry.kind) {
    "image" -> project.copy(scenes = project.scenes.map {
        if (it.id == entry.sceneId) it.copy(imageUri = newUri) else it })
    "video" -> project.copy(scenes = project.scenes.map {
        if (it.id == entry.sceneId) it.copy(videoUri = newUri) else it })
    "narration" -> project.copy(narrationAudioUri = newUri)
    "music" -> project.copy(musicAudioUri = newUri)
    "watermark" -> project.copy(watermarkUri = newUri)
    "reference" -> if (entry.sceneId != null)
        project.copy(scenes = project.scenes.map {
            if (it.id == entry.sceneId)
                sceneWithReference(it, entry.refRole, newUri) else it })
        else {
            val refs = characterReferenceUris(project).toMutableList()
            if (entry.refIndex in refs.indices) refs[entry.refIndex] = newUri
            project.copy(characterRefUrisJson = uriListToJson(refs))
        }
    else -> project
}

/** 4.3 pure unlink: clears only the entry's own field. */
fun unlinkMediaEntry(project: VideoProject,
                     entry: MediaBinEntry): VideoProject =
    if (entry.kind == "reference" && entry.sceneId == null)
        projectWithoutCharacterReference(project, entry.uriString)
    else relinkMediaEntry(project, entry, "")

fun mediaBinEntries(project: VideoProject): List<MediaBinEntry> {
    val entries = mutableListOf<MediaBinEntry>()
    project.scenes.forEachIndexed { index, scene ->
        if (scene.imageUri.isNotBlank()) entries += MediaBinEntry(
            "image", tr("مشهد ${index + 1} — صورة", "Scene ${index + 1} — image"), scene.imageUri, scene.id)
        if (scene.videoUri.isNotBlank()) entries += MediaBinEntry(
            "video", tr("مشهد ${index + 1} — فيديو — مصدر: ", "Scene ${index + 1} — video — source: ") +
                scene.genPlatform.ifBlank { tr("مستورد", "imported") } +
                tr("/حالة: ", "/state: ") + genStateLabel(effectiveGenState(scene)) +
                tr(" — جودة: ", " — quality: ") + clipQualityLabel(sceneQualityVerdict(scene)),
            scene.videoUri, scene.id)
    }
    if (project.narrationAudioUri.isNotBlank()) entries += MediaBinEntry(
        "narration", tr("التعليق الصوتي", "Voice-over"), project.narrationAudioUri)
    if (project.musicAudioUri.isNotBlank()) entries += MediaBinEntry(
        "music", tr("الموسيقى", "Music"), project.musicAudioUri)
    if (project.watermarkUri.isNotBlank()) entries += MediaBinEntry(
        "watermark", tr("الشعار", "Logo"), project.watermarkUri)
    characterReferenceUris(project).forEachIndexed { i, uri ->
        entries += MediaBinEntry("reference",
            tr("مرجع شخصية ${i + 1} — مصدر: مرجعي/حالة: ", "Character reference ${i + 1} — source: mine/state: ") +
                if (project.scenes.any { it.needsCharacter })
                    tr("مطلوب لمشاهد شخصية", "needed for character scenes") else tr("محفوظ", "saved"),
            uri, refRole = "character", refIndex = i)
    }
    project.scenes.forEachIndexed { index, scene ->
        listOf("character" to scene.refCharacterUri,
            "place" to scene.refPlaceUri,
            "style" to scene.refStyleUri).forEach { (role, uri) ->
            if (uri.isNotBlank()) entries += MediaBinEntry("reference",
                "مشهد ${index + 1} — مرجع ${referenceRoleLabel(role)}" +
                    " — مصدر: مرجعي/حالة: " +
                    genStateLabel(effectiveGenState(scene)),
                uri, scene.id, refRole = role)
        }
    }
    return entries
}

/** Save a copy into Movies/ArabicVideoStudio via MediaStore (Android 10+,
 *  no permission needed for own media). Returns the content Uri or null. */
fun saveToMediaStore(context: Context, source: File, displayName: String): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH,
                Environment.DIRECTORY_MOVIES + "/ArabicVideoStudio")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { it.copyTo(output) }
            } ?: error("no output stream")
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }.getOrNull()
}

/**
 * 2.3 cover image: save the first scene image (downsampled to ~1080px)
 * as a JPEG in Pictures/ArabicVideoStudio via MediaStore (Android 10+).
 * Honestly a cover from the first scene, not a video frame snapshot.
 */
fun saveCoverImage(context: Context, project: VideoProject): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val uriString = project.scenes.firstOrNull {
        it.imageUri.isNotBlank() }?.imageUri ?: return false
    val bitmap = decodeDownsampled(context, uriString, 1080) ?: return false
    return runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME,
                exportFileName(project, project.filenameTemplate,
                    SimpleDateFormat("yyyyMMdd", Locale.US)
                        .format(Date())) + "_cover.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/ArabicVideoStudio")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        try {
            resolver.openOutputStream(uri)?.use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
            } ?: error("no output stream")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }.getOrDefault(false)
}

fun shareVideoFile(context: Context, file: File, title: String): Boolean =
    runCatching {
        val uri = FileProvider.getUriForFile(
            context, context.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, tr("مشاركة الفيديو", "Share the video")))
        true
    }.getOrDefault(false)

fun shareVideoUri(context: Context, uriString: String, title: String): Boolean =
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString))
            putExtra(Intent.EXTRA_TITLE, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, tr("مشاركة الفيديو", "Share the video")))
        true
    }.getOrDefault(false)

fun availableStorageBytes(context: Context): Long = runCatching {
    StatFs(context.cacheDir.absolutePath).availableBytes
}.getOrDefault(-1L)

/** Preferred H.264 encoder for w×h (hardware first, 2.4), or null. */
fun h264EncoderFor(width: Int, height: Int): String? =
    preferredH264Encoder(width, height)?.let {
        it.name + if (it.hardware) tr(" (عتادي)", " (hardware)") else tr(" (برمجي)", " (software)")
    } ?: runCatching {
        val format = MediaFormat.createVideoFormat(
            MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
        MediaCodecList(MediaCodecList.REGULAR_CODECS)
            .findEncoderForFormat(format)
    }.getOrNull()

data class ExportPreflight(
    val estimatedBytes: Long, val availableBytes: Long,
    val encoderName: String?, val adjustedProject: VideoProject,
    val notes: List<String>
)

/** Real preflight: storage estimate vs free space + codec support with
 *  automatic 1080p -> 720p fallback when the device encoder cannot do it. */
fun preflightExport(context: Context, project: VideoProject): ExportPreflight {
    val notes = mutableListOf<String>()
    var adjusted = project
    var (w, h) = outputSizeFor(project.platform, project.resolution)
    var encoder = h264EncoderFor(w, h)
    if (encoder == null && project.resolution == "1080") {
        val (w720, h720) = outputSizeFor(project.platform, "720")
        val encoder720 = h264EncoderFor(w720, h720)
        if (encoder720 != null) {
            adjusted = project.copy(resolution = "720")
            w = w720; h = h720; encoder = encoder720
            notes += tr("مرمّز الهاتف لا يدعم 1080p لهذه الأبعاد؛ ", "The phone encoder does not support 1080p at these dimensions; ") +
                "خُفّض التصدير تلقائيًا إلى 720p."
        }
    }
    if (encoder == null) notes +=
        tr("تحذير: لم يُعثر على مرمّز H.264 يدعم $w×$h؛ قد يفشل التصدير.", "Warning: no H.264 encoder supporting $w×$h was found; the export may fail.")
    val durationSec = project.scenes
        .filter { it.imageUri.isNotBlank() || it.videoUri.isNotBlank() }
        .sumOf { it.duration }.coerceAtLeast(1)
    val estimated = estimateExportBytes(
        durationSec, adjusted.bitrateMbps, w, h, adjusted.fps)
    val available = availableStorageBytes(context)
    if (available in 0 until (estimated * 12 / 10)) notes +=
        tr("مساحة التخزين الحرة ${formatBytes(available)} أقل من الحاجة ", "Free storage ${formatBytes(available)} is below the needed ") +
            "التقديرية ${formatBytes(estimated)}؛ حرّر مساحة أو اختر 720p."
    return ExportPreflight(estimated, available, encoder, adjusted, notes)
}

/** Probe an actual exported MP4 and compare with expectations (real QC). */
fun probeExportedFile(path: String, expectedDurationSec: Int,
                      expectedWidth: Int, expectedHeight: Int): List<String> {
    val file = File(path)
    if (!file.exists()) return listOf(tr("✗ الملف غير موجود على الهاتف", "✗ The file is not on the phone"))
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        val duration = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        val width = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        val height = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        val bitrate = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
        listOf(tr("حجم الملف: ${formatBytes(file.length())}", "File size: ${formatBytes(file.length())}")) + probeVerdict(
            expectedDurationSec, expectedWidth, expectedHeight,
            duration, width, height, bitrate)
    } catch (_: Exception) {
        listOf(tr("✗ تعذّرت قراءة بيانات الملف المُصدَّر", "✗ The exported file data could not be read"))
    } finally {
        runCatching { retriever.release() }
    }
}

class ExportHistoryStore(context: Context) {
    private val prefs =
        context.getSharedPreferences("studio_exports", Context.MODE_PRIVATE)
    fun load(): List<ExportRecord> =
        parseExportHistory(prefs.getString("history", "[]"))
    fun add(record: ExportRecord, limit: Int = 50): List<ExportRecord> {
        val next = (listOf(record) + load()).take(limit.coerceIn(5, 200))
        prefs.edit().putString("history", serializeExportHistory(next)).apply()
        return next
    }
    fun clear(): List<ExportRecord> {
        prefs.edit().putString("history", "[]").apply()
        return emptyList()
    }
    fun remove(record: ExportRecord): List<ExportRecord> {
        val next = load().filterNot {
            it.timestampMs == record.timestampMs && it.filePath == record.filePath }
        prefs.edit().putString("history", serializeExportHistory(next)).apply()
        return next
    }
}

/** 2.0 crash safety: persist crash info + last open project so the next
 *  launch can explain and recover instead of silently restarting. */
object CrashRecovery {
    @Volatile private var installed = false
    fun crashFile(context: Context) = File(context.filesDir, "crash_recovery.txt")
    fun install(context: Context) {
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(Date())
                atomicWriteText(crashFile(context),
                    "$stamp\n${error.javaClass.simpleName}: " +
                        "${error.localizedMessage ?: ""}\n" +
                        error.stackTrace.take(30)
                            .joinToString("\n") { it.toString() })
            }
            previous?.uncaughtException(thread, error)
        }
    }
}

// ---------------------------------------------------------------------------
// Validation & QC (stage 10)
// ---------------------------------------------------------------------------

// 1.2: short-lived readability cache so validation + QC + export setup
// open each media file once instead of once per check. 15 s TTL keeps
// permission/file changes visible almost immediately.
private object ReadabilityCache {
    private val entries = HashMap<String, Pair<Boolean, Long>>()
    @Synchronized fun get(uriString: String, nowMs: Long): Boolean? {
        val entry = entries[uriString] ?: return null
        return if (nowMs - entry.second < 15_000L) entry.first else null
    }
    @Synchronized fun put(uriString: String, readable: Boolean, nowMs: Long) {
        if (entries.size > 256) entries.clear()
        entries[uriString] = readable to nowMs
    }
}

fun uriReadable(context: Context, uriString: String): Boolean {
    if (uriString.isBlank()) return false
    val now = System.currentTimeMillis()
    ReadabilityCache.get(uriString, now)?.let { return it }
    val readable = try {
        context.contentResolver.openInputStream(Uri.parse(uriString))?.use { true } ?: false
    } catch (_: Throwable) { false }
    ReadabilityCache.put(uriString, readable, now)
    return readable
}

// 1.2: media durations cached per URI (bounded), so timeline bars,
// validation and QC share one MediaMetadataRetriever call per file.
private object DurationCache {
    private val entries = object : LinkedHashMap<String, Long?>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Long?>?): Boolean = size > 64
    }
    @Synchronized fun get(uriString: String): Pair<Boolean, Long?> =
        entries.containsKey(uriString) to entries[uriString]
    @Synchronized fun put(uriString: String, durationMs: Long?) {
        entries[uriString] = durationMs
    }
}

fun mediaDurationMs(context: Context, uriString: String): Long? {
    if (uriString.isBlank()) return null
    val (cached, cachedValue) = DurationCache.get(uriString)
    if (cached) return cachedValue
    val retriever = MediaMetadataRetriever()
    val result = try {
        retriever.setDataSource(context, Uri.parse(uriString))
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
    DurationCache.put(uriString, result)
    return result
}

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
        blockers += tr("لا توجد مشاهد في المشروع؛ أضف مشهدًا واحدًا على الأقل.", "The project has no scenes; add at least one scene.")
        return ExportValidation(blockers, warnings)
    }
    var usable = 0
    var usableSeconds = 0
    project.scenes.forEachIndexed { index, scene ->
        val label = tr("المشهد ${index + 1} (${scene.title})",
            "Scene ${index + 1} (${scene.title})")
        if (scene.imageUri.isBlank() && scene.videoUri.isBlank()) {
            warnings += tr("$label بلا صورة أو فيديو، وسيُتخطى في التصدير.", "$label has no image or video and will be skipped in the export.")
        } else {
            val choice = sceneMediaChoice(context, scene)
            if (choice == null) {
                warnings += tr("$label: تعذّرت قراءة الوسائط المرفقة ", "$label: the attached media could not be read ") +
                    tr("(ملف مفقود أو صلاحية منتهية)، وسيُتخطى.", "(missing file or expired permission), so it will be skipped.")
            } else {
                usable++
                usableSeconds += scene.duration
                val preferred = if (scene.preferredMedia == "image") "image" else "video"
                if (choice != preferred) {
                    warnings += tr("$label: تعذّرت قراءة الوسيط المختار، ", "$label: the selected media could not be read, ") +
                        tr("وسيُستخدم البديل المرفق بدلًا منه.", "so the attached alternative will be used instead.")
                }
                if (choice == "video") {
                    val clipMs = mediaDurationMs(context, scene.videoUri)
                    if (clipMs != null && clipMs < scene.duration * 1000L) {
                        warnings += tr("$label: المقطع أقصر من مدة المشهد ", "$label: the clip is shorter than the scene ") +
                            tr("(${clipMs / 1000}ث مقابل ${scene.duration}ث).", "(${clipMs / 1000}s vs ${scene.duration}s).")
                    }
                }
            }
        }
    }
    if (usable == 0) {
        blockers += tr("لا يوجد أي مشهد بوسائط قابلة للقراءة؛ ", "No scene has readable media; ") +
            tr("أرفق صورة أو فيديو صالحًا واحدًا على الأقل.", "attach at least one valid image or video.")
    }
    if (project.narrationAudioUri.isNotBlank() &&
        !uriReadable(context, project.narrationAudioUri)) {
        warnings += tr("تعذّرت قراءة ملف التعليق الصوتي، وسيُتخطى في التصدير.", "The narration file could not be read and will be skipped in the export.")
    }
    if (project.musicAudioUri.isNotBlank() &&
        !uriReadable(context, project.musicAudioUri)) {
        warnings += tr("تعذّرت قراءة ملف الموسيقى، وسيُتخطى في التصدير.", "The music file could not be read and will be skipped in the export.")
    }
    val narrationMs = mediaDurationMs(context, project.narrationAudioUri)
    if (narrationMs != null && usableSeconds > 0) {
        val diffSec = kotlin.math.abs(narrationMs / 1000 - usableSeconds)
        if (diffSec > 2) {
            warnings += tr("مدة الراوي ${narrationMs / 1000}ث تختلف عن مدة المشاهد ", "The narration length ${narrationMs / 1000}s differs from the scenes' ") +
                tr("${usableSeconds}ث؛ سيُقصّ الأطول على مدة الفيديو.", "${usableSeconds}s; the longer one will be cut to the video length.")
        }
    }
    val (cues, errors) = parseSrt(project.subtitlesSrt)
    errors.forEach { warnings += tr("ترجمة: $it", "Captions: $it") }
    if (project.subtitleBurnIn && cues.isEmpty()) {
        warnings += tr("حرق الترجمة مفعّل لكن لا توجد أسطر ترجمة صالحة.", "Burn-in is enabled but there are no valid caption lines.")
    }
    if (project.narrationAudioUri.isBlank() && project.musicAudioUri.isBlank()) {
        warnings += tr("لا يوجد تعليق صوتي ولا موسيقى؛ سيخرج الفيديو صامتًا.", "There is no narration and no music; the video will be silent.")
    }
    val missingRefs = scenesMissingCharacterReference(project)
    if (missingRefs.isNotEmpty()) {
        val missingRefsList =
            missingRefs.joinToString(tr("، ", ", ")) { (it + 1).toString() }
        warnings += tr("مراجع: ${missingRefs.size} مشهد شخصية بلا صورة مرجعية " +
            "(المشاهد $missingRefsList)؛ " +
            "أرفق مرجع شخصية لثبات المظهر قبل التوليد.",
            "References: ${missingRefs.size} character scene(s) without a reference image " +
                "(scenes $missingRefsList); " +
                "attach a character reference to keep the look consistent before generating.")
    }
    scenesWithFailedQuality(project).forEach { index ->
        val quality = sceneClipQuality(project.scenes[index])
        val issueNote = quality?.issues?.firstOrNull()?.let { " — $it" } ?: ""
        warnings += tr("جودة مقطع: المشهد ${index + 1} " +
            "(${project.scenes[index].title}) مقطعه ضعيف الجودة$issueNote؛ " +
            "أعد توليده أو استبدله قبل الإنتاج.",
            "Clip quality: scene ${index + 1} " +
                "(${project.scenes[index].title}) has a weak clip$issueNote; " +
                "regenerate or replace it before producing.")
    }
    val approved = approvedSceneCount(project.scenes)
    if (approved < project.scenes.size) {
        warnings += tr("توليد: ${generationProgressLabel(project.scenes)}؛ " +
            "مشاهد غير معتمدة في لوحة التوليد قد تحتاج مراجعة قبل الإنتاج.",
            "Generation: ${generationProgressLabel(project.scenes)}; " +
                "unapproved scenes in the generation panel may need a review before production.")
    }
    return ExportValidation(blockers, warnings)
}

fun buildQcReport(context: Context, project: VideoProject): String {
    val validation = validateExport(context, project)
    val (w, h) = outputSizeFor(project.platform, project.resolution)
    val totalSec = project.scenes.sumOf { it.duration }
    val (cues, errors) = parseSrt(project.subtitlesSrt)
    val sb = StringBuilder()
    sb.appendLine(tr("المشروع: ${project.title}", "Project: ${project.title}"))
    sb.appendLine(tr("المنصة: ${project.platform} — الإخراج: $w×$h، ${project.fps} إطار/ث، ", "Platform: ${project.platform} - output: $w×$h, ${project.fps} fps, ") +
        if (project.bitrateMbps == 0) tr("معدل بت تلقائي", "automatic bitrate") else "${project.bitrateMbps} Mbps")
    val qcChecks = qcCheckResults(project)
    sb.appendLine(tr("نتيجة الجودة السريعة: ", "Quick quality score: ") +
        tr("${qcScorePercent(qcChecks)}٪ ", "${qcScorePercent(qcChecks)}% ") +
        "(${qcChecks.count { it.second }}/" +
        tr("${qcChecks.size} فحصًا ناجحًا)", "${qcChecks.size} checks passed)"))
    sb.appendLine(tr("المشاهد: ${project.scenes.size} — المدة الإجمالية: ", "Scenes: ${project.scenes.size} - total duration: ") +
        formatDuration(totalSec))
    sb.appendLine(tr("التوليد: ${generationProgressLabel(project.scenes)} — ", "Generation: ${generationProgressLabel(project.scenes)} - ") +
        generationCounts(project.scenes).entries
            .filter { it.value > 0 }
            .joinToString(tr("، ", ", ")) { "${genStateLabel(it.key)} ${it.value}" })
    sb.appendLine(recipeSummaryLabel(project))
    sb.appendLine(qualityCountsLabel(project))
    sb.appendLine(genStatsLabel(project))
    scenesWithQualityVerdict(project, "warn").forEach { index ->
        sb.appendLine(tr("• جودة مقطع: المشهد ${index + 1} ", "• Clip quality: scene ${index + 1} ") +
            tr("(${project.scenes[index].title}) تحذير — ", "(${project.scenes[index].title}) warning - ") +
            (sceneClipQuality(project.scenes[index])?.issues
                ?.firstOrNull() ?: tr("راجع تفاصيل الفحص", "review the check details")))
    }
    sb.appendLine(tr("المراجع وقفل الأسلوب: ", "References and style lock: ") + referenceReadinessLabel(project) +
        if (project.styleLock.isNotBlank()) tr(" — الأسلوب مقفل", " - style locked") else tr(" — لا قفل أسلوب", " - no style lock"))
    sb.appendLine(motionSummaryLabel38(project) +
        tr("، انتقالات تلاشي: ${project.scenes.count { it.transition == "fade" }}",
            ", fade transitions: ${project.scenes.count { it.transition == "fade" }}"))
    val narrationMs = mediaDurationMs(context, project.narrationAudioUri)
    val musicMs = mediaDurationMs(context, project.musicAudioUri)
    sb.appendLine(tr("الراوي: ", "Narration: ") + if (narrationMs != null) tr("${narrationMs / 1000}ث", "${narrationMs / 1000}s") else tr("غير مرفق/غير معروف", "not attached/unknown"))
    sb.appendLine(tr("الموسيقى: ", "Music: ") + if (musicMs != null) tr("${musicMs / 1000}ث (تتكرر إن قصرت)", "${musicMs / 1000}s (loops if shorter)") else tr("غير مرفقة/غير معروفة", "not attached/unknown"))
    sb.appendLine(tr("الترجمة: ${cues.size} سطر صالح، ${errors.size} خطأ، ", "Captions: ${cues.size} valid lines, ${errors.size} errors, ") +
        tr("الحرق ", "burn-in ") + if (project.subtitleBurnIn) tr("مفعّل", "on") else tr("غير مفعّل", "off"))
    if (validation.blockers.isNotEmpty()) {
        sb.appendLine(tr("\nموانع تصدير:", "\nExport blockers:"))
        validation.blockers.forEach { sb.appendLine("• $it") }
    }
    if (validation.warnings.isNotEmpty()) {
        sb.appendLine(tr("\nتحذيرات:", "\nWarnings:"))
        validation.warnings.forEach { sb.appendLine("• $it") }
    }
    val preflight = preflightExport(context, project)
    sb.appendLine(tr("فحص الجهاز: الحجم التقديري ", "Device check: estimated size ") +
        tr("${formatBytes(preflight.estimatedBytes)}، الحر ", "${formatBytes(preflight.estimatedBytes)}, free ") +
        tr("${formatBytes(preflight.availableBytes)}، المرمّز: ", "${formatBytes(preflight.availableBytes)}, encoder: ") +
        (preflight.encoderName ?: tr("غير مؤكد الدعم", "Support not confirmed")))
    preflight.notes.forEach { sb.appendLine("• $it") }
    val integrity = projectsIntegrityProblems(serializeProjects(listOf(project)))
    sb.appendLine(tr("سلامة بيانات المشروع: ", "Project data integrity: ") +
        if (integrity.isEmpty()) tr("سليمة ✓", "healthy ✓") else integrity.joinToString(tr("؛ ", "; ")))
    val missing = mediaBinEntries(project).count {
        !uriReadable(context, it.uriString) }
    sb.appendLine(tr("وسائط مفقودة/غير مقروءة: $missing", "Missing/unreadable media: $missing"))
    if (validation.blockers.isEmpty() && validation.warnings.isEmpty()) {
        sb.appendLine(tr("\nلا موانع ولا تحذيرات. جاهز للتصدير.", "\nNo blockers or warnings. Ready to export."))
    }
    return sb.toString()
}

// ---------------------------------------------------------------------------
// Export engine (stages 4, 5, 7, 8, 9)
// ---------------------------------------------------------------------------

/**
 * 1.1 audio fade in/out: custom BaseAudioProcessor scaling 16-bit PCM
 * samples by fadeGain(). Non-16-bit input passes through unchanged.
 * Note: looping music may re-apply the fade on each loop.
 */
@OptIn(UnstableApi::class)
private class FadeAudioProcessor(
    private val totalMs: Long,
    private val fadeInMs: Long,
    private val fadeOutMs: Long,
    // 2.3 music intro/outro segment levels (0..1); 1 = unchanged
    private val introGain: Float = 1f,
    private val outroGain: Float = 1f,
    private val curve: String = "smooth"
) : BaseAudioProcessor() {
    private var framesProcessed = 0L

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat = inputAudioFormat

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        framesProcessed = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val format = inputAudioFormat
        val remaining = inputBuffer.remaining()
        val output = replaceOutputBuffer(remaining)
        if (format.encoding != C.ENCODING_PCM_16BIT || format.sampleRate <= 0 ||
            format.channelCount <= 0) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        output.order(ByteOrder.nativeOrder())
        val frameSize = 2 * format.channelCount
        var offset = inputBuffer.position()
        val end = inputBuffer.limit()
        while (offset + frameSize <= end) {
            val positionMs = framesProcessed * 1000L / format.sampleRate
            // Intro/outro segments span the fade lengths (or 3s when
            // no fade is set) and blend to/from 100% (musicSegmentGain).
            val gain = fadeGain(positionMs, totalMs, fadeInMs, fadeOutMs, curve) *
                musicSegmentGain(positionMs, totalMs,
                    if (fadeInMs > 0) fadeInMs else 3000L,
                    if (fadeOutMs > 0) fadeOutMs else 3000L,
                    introGain, outroGain)
            for (channel in 0 until format.channelCount) {
                val sample = inputBuffer.getShort(offset + channel * 2)
                output.putShort((sample * gain).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort())
            }
            offset += frameSize
            framesProcessed++
        }
        output.flip()
    }
}

@OptIn(UnstableApi::class)
internal fun audioProcessorsFor(
    volume: Float, totalMs: Long, fadeInSec: Float, fadeOutSec: Float,
    introGain: Float = 1f, outroGain: Float = 1f,
    curve: String = "smooth"
): List<AudioProcessor> {
    val processors = mutableListOf<AudioProcessor>()
    if (volume < 0.999f || volume > 1.001f) {
        val processor = ChannelMixingAudioProcessor()
        processor.putChannelMixingMatrix(
            ChannelMixingMatrix.createForConstantGain(1, 1).scaleBy(volume))
        processor.putChannelMixingMatrix(
            ChannelMixingMatrix.createForConstantGain(2, 2).scaleBy(volume))
        processors += processor
    }
    if (fadeInSec > 0f || fadeOutSec > 0f ||
        introGain < 0.999f || outroGain < 0.999f) {
        processors += FadeAudioProcessor(
            totalMs, (fadeInSec * 1000).toLong(),
            (fadeOutSec * 1000).toLong(), introGain, outroGain, curve)
    }
    return processors
}

@OptIn(UnstableApi::class)
private fun audioEffects(
    volume: Float, totalMs: Long, fadeInSec: Float, fadeOutSec: Float,
    introGain: Float = 1f, outroGain: Float = 1f,
    curve: String = "smooth"
): Effects = Effects(audioProcessorsFor(volume, totalMs, fadeInSec,
    fadeOutSec, introGain, outroGain, curve), emptyList())

/** 2.0 image focus point: gentle scale + shift so the chosen point stays
 *  in frame when the image is cropped to the output aspect. */
@OptIn(UnstableApi::class)
private fun focusEffect(scene: Scene): MatrixTransformation? {
    if (scene.focusX == 0.5f && scene.focusY == 0.5f) return null
    val shiftX = (0.5f - scene.focusX) * 0.3f
    val shiftY = (scene.focusY - 0.5f) * 0.3f
    return MatrixTransformation { _ ->
        Matrix().apply {
            postScale(1.15f, 1.15f)
            postTranslate(shiftX, shiftY)
        }
    }
}

/**
 * Stage 5 fade transition: Media3 has no crossfade/dissolve between items,
 * so fade is a black overlay whose alpha ramps at scene start/end
 * (fade from/to black), via documented BitmapOverlay + OverlaySettings.
 */
@OptIn(UnstableApi::class)
private class FadeOverlay(
    private val durationMs: Long,
    private val fadeIn: Boolean,
    private val fadeOut: Boolean,
    private val requestedFadeSec: Float = 0.6f
) : BitmapOverlay() {
    private val black: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        .apply { eraseColor(AndroidColor.BLACK) }

    override fun getBitmap(presentationTimeUs: Long): Bitmap = black

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val fadeMs = transitionFadeMs(requestedFadeSec, durationMs)
        val timeMs = presentationTimeUs / 1000
        var alpha = 0f
        if (fadeIn && timeMs < fadeMs) {
            alpha = max(alpha, 1f - timeMs.toFloat() / fadeMs)
        }
        if (fadeOut && timeMs > durationMs - fadeMs) {
            alpha = max(alpha, (timeMs - (durationMs - fadeMs)).toFloat() / fadeMs)
        }
        return StaticOverlaySettings.Builder()
            .setAlphaScale(alpha.coerceIn(0f, 1f))
            .setScale(2f, 2f)
            .build()
    }
}

/** Stage 8 subtitle burn-in: timestamp-based TextOverlay. */
@OptIn(UnstableApi::class)
private class SubtitleOverlay(
    private val cues: List<SubtitleCue>,
    private val project: VideoProject
) : TextOverlay() {
    override fun getText(presentationTimeUs: Long): SpannableString {
        val timeMs = presentationTimeUs / 1000
        val cue = cueAt(cues, timeMs)
            ?: return SpannableString("")
        // Karaoke layout flattens newlines so the highlight offsets always
        // match the string that is drawn.
        val body = if (project.karaokeHighlight) cue.text.replace('\n', ' ')
            else cue.text
        val text = SpannableString(body)
        val color = when (project.subtitleColor) {
            "yellow" -> AndroidColor.YELLOW
            "cyan" -> AndroidColor.CYAN
            else -> AndroidColor.WHITE
        }
        text.setSpan(ForegroundColorSpan(color), 0, text.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (project.subtitleBackground) {
            text.setSpan(BackgroundColorSpan(AndroidColor.argb(160, 0, 0, 0)),
                0, text.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (project.karaokeHighlight) {
            // Word-timed highlight: the active word gets the accent colour,
            // bold weight and a bright box, while the rest stays readable.
            karaokeHighlightRange(body, cue.startMs, cue.endMs, timeMs)?.let {
                val (from, to) = it
                if (from in 0 until to && to <= text.length) {
                    text.setSpan(ForegroundColorSpan(AndroidColor.BLACK),
                        from, to, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    text.setSpan(BackgroundColorSpan(AndroidColor.rgb(230, 179, 74)),
                        from, to, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    text.setSpan(android.text.style.StyleSpan(
                        android.graphics.Typeface.BOLD), from, to,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return text
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val hasCue = cueAt(cues, presentationTimeUs / 1000) != null
        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(0f,
                subtitlePositionAnchorY(project.subtitlePosition))
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(project.subtitleScale, project.subtitleScale)
            .setAlphaScale(if (hasCue) 1f else 0f)
            .build()
    }
}

/** 1.1 watermark/logo overlay at a chosen corner/center. */
@OptIn(UnstableApi::class)
private class WatermarkOverlay(
    private val bitmap: Bitmap,
    private val project: VideoProject
) : BitmapOverlay() {
    override fun getBitmap(presentationTimeUs: Long): Bitmap = bitmap

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val (anchorX, anchorY) = when (project.watermarkPosition) {
            "top_start" -> -0.82f to 0.82f
            "top_end" -> 0.82f to 0.82f
            "bottom_start" -> -0.82f to -0.82f
            "center" -> 0f to 0f
            else -> 0.82f to -0.82f // bottom_end
        }
        val aspect = if (bitmap.height > 0)
            bitmap.width.toFloat() / bitmap.height else 1f
        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(anchorX, anchorY)
            .setOverlayFrameAnchor(anchorX, anchorY)
            .setScale(project.watermarkScale * 2f,
                project.watermarkScale * 2f / max(0.2f, aspect))
            .setAlphaScale(project.watermarkOpacity.coerceIn(0f, 1f))
            .build()
    }
}

fun decodeWatermark(context: Context, project: VideoProject): Bitmap? {
    // 1.2: watermark is an overlay, not full-frame art; cap decode at
    // ~512px instead of loading the original photo into the export.
    return decodeDownsampled(context, project.watermarkUri, 512)
}

// 1.2: reuse one encoder factory per bitrate instead of rebuilding
// encoder settings for every export (incl. the two-version queue).
@OptIn(UnstableApi::class)
private object EncoderFactoryCache {
    @Volatile var bitrateMbps: Int = -1
    @Volatile var audioBitrateKbps: Int = -1
    @Volatile var factory: DefaultEncoderFactory? = null
}

@OptIn(UnstableApi::class)
private fun encoderFactoryFor(context: Context, bitrateMbps: Int,
                              audioBitrateKbps: Int = 128):
        DefaultEncoderFactory {
    EncoderFactoryCache.factory?.let {
        if (EncoderFactoryCache.bitrateMbps == bitrateMbps &&
            EncoderFactoryCache.audioBitrateKbps == audioBitrateKbps)
            return it
    }
    val builder = DefaultEncoderFactory.Builder(context.applicationContext)
        .setEnableFallback(true)
        // 2.4: requested AAC bitrate (encoder may adjust for quality).
        .setRequestedAudioEncoderSettings(
            androidx.media3.transformer.AudioEncoderSettings.Builder()
                .setBitrate(audioBitrateKbps.coerceIn(32, 320) * 1000)
                .build())
    if (bitrateMbps > 0) {
        builder.setRequestedVideoEncoderSettings(
            VideoEncoderSettings.Builder()
                .setBitrate(bitrateMbps * 1_000_000)
                .build())
    }
    val created = builder.build()
    EncoderFactoryCache.bitrateMbps = bitrateMbps
    EncoderFactoryCache.audioBitrateKbps = audioBitrateKbps
    EncoderFactoryCache.factory = created
    return created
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
        // Export-start speedup: probe each scene's media choice and
        // decode its motion effects in parallel (bounded by device
        // cores) instead of sequentially on the service main thread.
        // Submission order is preserved, so output order is unchanged.
        val prepPool = java.util.concurrent.Executors.newFixedThreadPool(
            boundedWorkers(Runtime.getRuntime().availableProcessors(), 4))
        val prepared = try {
            val futures = project.scenes.map { scene ->
                prepPool.submit(java.util.concurrent.Callable {
                    val choice = sceneMediaChoice(context, scene)
                    val effects = if (choice == "image")
                        motionEffectsForScene38(context, scene,
                            scene.duration.coerceIn(1, 600) * 1000L)
                    else emptyList<androidx.media3.common.Effect>()
                    Triple(scene, choice, effects)
                })
            }
            // Report real preparation progress as scenes are prepared, so
            // the bar moves only when work actually finished.
            futures.mapIndexed { index, future ->
                val value = future.get()
                onProgress(preparationProgress(index + 1, futures.size))
                if (futures.size > 1) {
                    onStatus(tr("تحضير المشاهد ${index + 1}/${futures.size}", "Preparing scenes ${index + 1}/${futures.size}"))
                }
                value
            }
        } finally {
            prepPool.shutdown()
        }
        val usableScenes = prepared.mapNotNull { (scene, choice, effects) ->
            choice?.let { Triple(scene, it, effects) }
        }
        if (usableScenes.isEmpty()) {
            onFailure(tr("أرفق صورة أو فيديو قابلًا للقراءة واحدًا على الأقل.", "Attach at least one readable image or video."))
            return null
        }
        // 5.0 cinematic stage: the intro/outro slates are real image items
        // added to the composition, so the timeline (and every audio offset)
        // must account for them.
        val slatePlan = runCatching { buildSlatePlan(project) }
            .getOrDefault(SlatePlan(0L, 0L, project.title, "", "", ""))
        val scenesDurationMs = usableScenes.sumOf { (scene, _, _) ->
            scene.duration.coerceIn(1, 600) * 1000L
        }
        val totalDurationMs = scenesDurationMs + slatePlan.extraMs
        val introShiftSec =
            if (slatePlan.hasIntro) (slatePlan.introMs / 1000L).toInt() else 0

        val videoItems = usableScenes.mapIndexed { index, (scene, choice, preMotion) ->
            val durationMs = scene.duration.coerceIn(1, 600) * 1000L
            val item = if (choice == "video") {
                // 2.0: real trim — start offset + scene duration window.
                val trimStartMs = (scene.trimStartSec * 1000).toLong()
                    .coerceAtLeast(0L)
                MediaItem.Builder()
                    .setUri(Uri.parse(scene.videoUri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(trimStartMs)
                            .setEndPositionMs(trimStartMs + durationMs).build())
                    .build()
            } else {
                MediaItem.Builder()
                    .setUri(Uri.parse(scene.imageUri))
                    .setImageDurationMs(durationMs)
                    .build()
            }
            val videoEffects = mutableListOf<androidx.media3.common.Effect>()
            // 5.0: a project-level colour grade (cinematic preset) overrides
            // the per-scene channels, so the whole episode shares one look.
            val grade = effectiveGrade(scene, project)
            if (grade.brightness != 0f) {
                videoEffects += Brightness(grade.brightness)
            }
            if (grade.contrast != 1f) {
                videoEffects += Contrast(
                    (grade.contrast - 1f).coerceIn(-1f, 1f))
            }
            if (grade.saturation != 1f) {
                videoEffects += HslAdjustment.Builder()
                    .adjustSaturation(((grade.saturation - 1f) * 100f)
                        .coerceIn(-100f, 100f))
                    .build()
            }
            if (choice == "image") {
                focusEffect(scene)?.let { videoEffects += it }
                videoEffects += preMotion
            }
            val fadeIn = scene.transition == "fade"
            val nextScene = usableScenes.getOrNull(index + 1)?.first
            val fadeOut = nextScene?.transition == "fade"
            if (fadeIn || fadeOut) {
                videoEffects += OverlayEffect(
                    listOf(FadeOverlay(durationMs, fadeIn, fadeOut,
                        project.transitionDurationSec)))
            }
            val builder = EditedMediaItem.Builder(item)
                .setFrameRate(project.fps.coerceIn(1, 60))
            // 2.0: per-scene video audio — mute removes the track,
            // volume < 100% adds a gain processor.
            val sceneAudio = if (choice == "video" && !scene.muteVideoAudio &&
                scene.videoVolume < 0.999f)
                audioProcessorsFor(scene.videoVolume, durationMs, 0f, 0f)
            else emptyList()
            if (choice == "video" && scene.muteVideoAudio) {
                builder.setRemoveAudio(true)
            }
            val needsVideo = sceneNeedsVideoEffects(scene, choice, fadeIn, fadeOut) ||
                (choice == "image" &&
                    (scene.focusX != 0.5f || scene.focusY != 0.5f))
            if ((needsVideo && videoEffects.isNotEmpty()) ||
                sceneAudio.isNotEmpty()) {
                builder.setEffects(Effects(sceneAudio,
                    if (needsVideo) videoEffects else emptyList()))
            }
            builder.build()
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        // 5.0: intro/outro cards are rendered locally as JPEGs and exported as
        // still image items, so they behave exactly like any other scene.
        fun slateItem(kind: String, durationMs: Long): EditedMediaItem? {
            val (slateWidth, slateHeight) = outputSizeFor(
                project.platform, project.resolution)
            val file = renderSlateJpeg(context, project, kind,
                slateWidth, slateHeight) ?: return null
            val item = MediaItem.Builder()
                .setUri(Uri.fromFile(file))
                .setImageDurationMs(durationMs)
                .build()
            return EditedMediaItem.Builder(item)
                .setFrameRate(project.fps.coerceIn(1, 60))
                .build()
        }
        val introItem = if (slatePlan.hasIntro)
            slateItem("intro", slatePlan.introMs) else null
        val outroItem = if (slatePlan.hasOutro)
            slateItem("outro", slatePlan.outroMs) else null
        val allVideoItems = listOfNotNull(introItem) + videoItems +
            listOfNotNull(outroItem)
        sequences += EditedMediaItemSequence.withVideoFrom(allVideoItems)

        fun audioSequence(
            uriString: String, volume: Float, offsetSec: Int, loop: Boolean,
            fadeInSec: Float = 0f, fadeOutSec: Float = 0f,
            trimStartSec: Float = 0f, trimEndSec: Float = 0f,
            introGain: Float = 1f, outroGain: Float = 1f,
            extraProcessors: List<AudioProcessor> = emptyList()
        ): EditedMediaItemSequence {
            val neededMs = max(1000L, totalDurationMs - offsetSec * 1000L)
            // 2.3 music trim / 2.4 narration silence trim window.
            val trimStartMs = (trimStartSec.coerceAtLeast(0f) * 1000).toLong()
            val trimWindowMs = if (trimEndSec > trimStartSec)
                ((trimEndSec - trimStartSec) * 1000).toLong() else neededMs
            val clipLengthMs = min(neededMs, max(1000L, trimWindowMs))
            val item = MediaItem.Builder()
                .setUri(Uri.parse(uriString))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(trimStartMs)
                        .setEndPositionMs(trimStartMs + clipLengthMs)
                        .build())
                .build()
            val editedBuilder = EditedMediaItem.Builder(item)
            // 1.2: 100% volume + no fade = no audio processors in the chain.
            if (audioNeedsProcessors(volume, fadeInSec, fadeOutSec) ||
                introGain < 0.999f || outroGain < 0.999f ||
                extraProcessors.isNotEmpty()) {
                val base = audioProcessorsFor(volume, clipLengthMs,
                    fadeInSec, fadeOutSec, introGain, outroGain,
                    project.fadeCurve)
                editedBuilder.setEffects(Effects(
                    base + extraProcessors, emptyList()))
            }
            val edited = editedBuilder.build()
            val builder = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
            if (offsetSec > 0) builder.addGap(offsetSec * 1_000_000L)
            builder.addItem(edited)
            if (loop) builder.setIsLooping(true)
            return builder.build()
        }

        val voiceSegments = parseVoiceSegments(project.voiceSegmentsJson)
            .filter { uriReadable(context, it.uri) }
        val hasNarration = uriReadable(context, project.narrationAudioUri) ||
            voiceSegments.isNotEmpty()
        // 5.0: automatic loudness balancing. Measured once per export from the
        // real tracks; a failure simply keeps the user's own levels.
        val loudProject = if (project.autoLoudness) {
            onStatus(tr("قياس مستوى الصوت للموازنة التلقائية", "Measuring the audio level for auto balance"))
            val plan = runCatching {
                buildProjectLoudnessPlan(context, project)
            }.getOrNull()
            if (plan != null && !plan.isEmpty) {
                applyAutoLoudness(project, plan)
            } else project
        } else project
        if (uriReadable(context, project.narrationAudioUri)) {
            sequences += audioSequence(project.narrationAudioUri,
                loudProject.narrationVolume,
                project.narrationOffsetSec + introShiftSec, loop = false,
                fadeInSec = project.narrationFadeInSec,
                fadeOutSec = project.narrationFadeOutSec,
                trimStartSec = project.narrationTrimStartSec,
                trimEndSec = project.narrationTrimEndSec,
                extraProcessors = voiceDspProcessors(project))
        }
        // 3.3: merge chosen per-scene voice segments at their offsets,
        // each with its own volume and the project voice DSP chain.
        voiceSegments.forEach { segment ->
            sequences += audioSequence(segment.uri, segment.volume,
                segment.offsetSec.toInt() + introShiftSec, loop = false,
                extraProcessors = voiceDspProcessors(project))
        }
        if (uriReadable(context, project.musicAudioUri)) {
            // Real sidechain ducking (StudioDuckEngine): the narration track
            // and per-scene voice segments are decoded, projected onto the
            // export timeline and turned into a smoothed gain map, so music
            // dips only while the narrator speaks. If analysis fails we keep
            // the previous constant-gain behaviour instead of risking a
            // loud music bed under the voice.
            val canDuck = project.ducking && hasNarration
            if (canDuck) onProgress(analysisProgress(true, false))
            val duckPlan = if (canDuck) {
                runCatching {
                    buildProjectDuckPlan(context, project, totalDurationMs)
                }.getOrNull()
            } else null
            onProgress(analysisProgress(canDuck, true))
            val musicVolume = if (project.ducking && hasNarration && duckPlan == null)
                loudProject.musicVolume *
                    duckingGain(project.duckingLevelPercent)
                else loudProject.musicVolume
            sequences += audioSequence(project.musicAudioUri,
                musicVolume, project.musicOffsetSec + introShiftSec, loop = true,
                fadeInSec = project.musicFadeInSec,
                fadeOutSec = project.musicFadeOutSec,
                trimStartSec = project.musicTrimStartSec.toFloat(),
                trimEndSec = project.musicTrimEndSec.toFloat(),
                introGain = project.musicIntroLevelPercent / 100f,
                outroGain = project.musicOutroLevelPercent / 100f,
                extraProcessors = duckPlan
                    ?.let { plan -> listOf<AudioProcessor>(DuckAudioProcessor(plan)) }
                    ?: emptyList<AudioProcessor>())
        }
        // 5.0: procedural transition SFX, generated locally as WAV files and
        // placed at the real boundaries between scenes.
        val sfxFile = if (sfxSpecById(project.sfxStyle).durationMs > 0)
            runCatching { writeSfxWav(context, project) }.getOrNull() else null
        if (sfxFile != null) {
            val cues = sfxCuesFor(usableScenes.map { it.first },
                project.sfxStyle)
            cues.forEach { cue ->
                sequences += audioSequence(Uri.fromFile(sfxFile).toString(),
                    1f, (cue.atMs / 1000L).toInt() + introShiftSec,
                    loop = false)
            }
        }

        val (outWidth, outHeight) = outputSizeFor(project.platform, project.resolution)
        val layout = when (project.frameLayout) {
            "fit" -> Presentation.LAYOUT_SCALE_TO_FIT
            "stretch" -> Presentation.LAYOUT_STRETCH_TO_FIT
            else -> Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        }
        val compositionEffects = mutableListOf<androidx.media3.common.Effect>(
            Presentation.createForWidthAndHeight(outWidth, outHeight, layout)
        )
        val overlays = mutableListOf<androidx.media3.effect.TextureOverlay>()
        if (project.subtitleBurnIn) {
            val (rawCues, _) = parseSrt(project.subtitlesSrt)
            // QA guard: never burn overlapping, overlong or too-short cues.
            // autoFixCaptions is idempotent, so clean projects are unchanged.
            val cues = runCatching { autoFixCaptions(rawCues).cues }
                .getOrElse { rawCues }
            if (cues.isNotEmpty()) overlays += SubtitleOverlay(cues, project)
        }
        decodeWatermark(context, project)?.let { bitmap ->
            overlays += WatermarkOverlay(bitmap, project)
        }
        if (overlays.isNotEmpty()) {
            compositionEffects += OverlayEffect(overlays)
        }
        val composition = Composition.Builder(sequences)
            .setEffects(Effects(emptyList(), compositionEffects))
            .build()
        val output = File(context.cacheDir,
            "arabic_video_${System.currentTimeMillis()}.mp4")
        onStatus(tr("بدأ ترميز الفيديو على الهاتف بأبعاد $outWidth×$outHeight...", "Video encoding started on the phone at $outWidth×$outHeight…"))
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        val transformerBuilder = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
        transformerBuilder.setEncoderFactory(
            encoderFactoryFor(context, project.bitrateMbps,
                project.audioBitrateKbps))
        val transformer = transformerBuilder
            .addListener(object : Transformer.Listener {
                override fun onCompleted(
                    composition: Composition, exportResult: ExportResult) {
                    finished = true
                    val expectedSec = (totalDurationMs / 1000).toInt()
                    if (!verifyOutputFile(output.absolutePath,
                            expectedSec)) {
                        output.delete()
                        onFailure(tr("اكتمل الترميز لكن ملف الإخراج ", "Encoding finished but the output file ") +
                            "غير صالح؛ حُذف الملف الجزئي")
                        return
                    }
                    onProgress(100)
                    onStatus(tr("اكتمل الترميز وتُحقق من الملف، ", "Encoding finished and the file was verified, ") +
                        "جارٍ تجهيز ملف الحفظ...")
                    onComplete(output.absolutePath)
                }
                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    finished = true
                    output.delete()
                    onFailure(exportException.localizedMessage
                        ?: tr("خطأ غير معروف أثناء الترميز", "Unknown error while encoding"))
                }
            })
            .build()
        transformer.start(composition, output.absolutePath)
        val progressHolder = ProgressHolder()
        var lastProgress = -1
        // Wall clock start, used for the remaining-time estimate below.
        val startedAtMs = android.os.SystemClock.elapsedRealtime()
        val poll = object : Runnable {
            override fun run() {
                if (finished) return
                try {
                    val state = transformer.getProgress(progressHolder)
                    var delayMs = 500L
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        // 2.4 adaptive polling: fast while progress
                        // moves, slower while the encoder is steady.
                        if (progressHolder.progress != lastProgress) {
                            lastProgress = progressHolder.progress
                            val overall = encodingToOverallProgress(
                                progressHolder.progress)
                            onProgress(overall)
                            onStatus(exportProgressLineAr(overall,
                                exportEtaSeconds(startedAtMs,
                                    progressHolder.progress)))
                            delayMs = 200L
                        }
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        handler.postDelayed(this, delayMs)
                    }
                } catch (_: Exception) {
                    // Progress is best-effort; completion arrives via listener.
                }
            }
        }
        handler.postDelayed(poll, 200)
        transformer
    } catch (e: Exception) {
        onFailure(e.localizedMessage ?: tr("حدث خطأ أثناء إعداد التصدير", "An error occurred while preparing the export"))
        null
    }
}


// ---------------------------------------------------------------------------
// 1.1 foreground export service: export survives leaving the app screen,
// with notification progress and a cancel action. Type mediaProcessing on
// Android 15+ (documented for transcoding), dataSync fallback below it.
// ---------------------------------------------------------------------------

object ExportState {
    @Volatile var running: Boolean = false
    @Volatile var progress: Int? = null
    @Volatile var status: String = ""
    @Volatile var resultPath: String? = null
    @Volatile var error: String? = null
    @Volatile var transformer: Transformer? = null
    @Volatile var cancelRequested: Boolean = false
    @Volatile var previewRequested: Boolean = false

    fun reset() {
        running = false; progress = null; status = ""
        resultPath = null; error = null; transformer = null
        cancelRequested = false
    }
}

@OptIn(UnstableApi::class)
class ExportService : Service() {
    private var lastNotificationMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(progress: Int?, text: String): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager?.createNotificationChannel(NotificationChannel(
                CHANNEL_ID, "تصدير الفيديو", NotificationManager.IMPORTANCE_LOW))
        }
        val cancelIntent = Intent(this, ExportService::class.java)
            .setAction(ACTION_CANCEL)
        val cancelPending = PendingIntent.getService(
            this, 1, cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val openIntent = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }
        builder.setContentTitle(tr("استوديو الفيديو العربي", "Arabic Video Studio"))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,
                "إلغاء التصدير", cancelPending).build())
        if (progress != null) {
            builder.setProgress(100, progress.coerceIn(0, 100), false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun promote(progress: Int?, text: String) {
        val notif = notification(progress, text)
        when {
            Build.VERSION.SDK_INT >= 35 -> startForeground(
                NOTIFICATION_ID, notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> startForeground(
                NOTIFICATION_ID, notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else -> startForeground(NOTIFICATION_ID, notif)
        }
    }

    private fun updateNotification(progress: Int?, text: String) {
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, notification(progress, text))
        }
    }

    /** Completion notification; tapping it opens the preview section. */
    private fun postCompletionNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager?.createNotificationChannel(NotificationChannel(
                CHANNEL_ID, "تصدير الفيديو", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val openIntent = PendingIntent.getActivity(
            this, 3,
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_PREVIEW, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }
        manager?.notify(COMPLETION_NOTIFICATION_ID, builder
            .setContentTitle(tr("اكتمل إنتاج الفيديو", "Video production finished"))
            .setContentText(tr("اضغط لمعاينة الفيديو داخل التطبيق", "Tap to preview the video inside the app"))
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build())
    }

    private fun finish() {
        runCatching { finishInternal() }
    }

    private fun finishInternal() {
        ExportState.running = false
        ExportState.transformer = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION") stopForeground(true)
        }
        stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            ExportState.cancelRequested = true
            ExportState.status = tr("جارٍ إلغاء الإنتاج...", "Cancelling production…")
            runCatching { ExportState.transformer?.cancel() }
            return START_NOT_STICKY
        }
        val projectFile = intent?.getStringExtra(EXTRA_PROJECT_FILE)
        val project = projectFile?.let { path ->
            runCatching {
                parseProjects(File(path).readText(Charsets.UTF_8)).firstOrNull()
            }.getOrNull()
        }
        if (project == null) {
            ExportState.error = tr("تعذر قراءة بيانات المشروع للتصدير", "The project data could not be read for export")
            ExportState.running = false
            stopSelf()
            return START_NOT_STICKY
        }
        ExportState.reset()
        ExportState.running = true
        ExportState.status = tr("جارٍ تجهيز الفيديو...", "Preparing the video…")
        // 4.1 CRITICAL: if startForeground fails (Android 12+ FGS
        // restrictions / type permission), the system kills the whole
        // app seconds later unless the service stops itself now.
        val promoted = runCatching { promote(null, ExportState.status) }
            .isSuccess
        if (!promoted) {
            ExportState.error = tr("تعذر بدء خدمة التصدير الأمامية على ", "The foreground export service could not start on ") +
                "هذا الهاتف؛ أبقِ التطبيق مفتوحًا وحاول مجددًا"
            ExportState.running = false
            stopSelf()
            return START_NOT_STICKY
        }
        // Media caches are warmed from the editor at export start
        // (beginExport); warming again here only contended IO with
        // the encoder startup, so the duplicate pass was removed.
        fun attempt(target: VideoProject, retried720: Boolean) {
            ExportState.transformer = startLocalMp4Export(
                applicationContext, target,
                onStatus = { status ->
                    ExportState.status = status
                    updateNotification(ExportState.progress, status)
                },
                onProgress = { progress ->
                    ExportState.progress = progress
                    val now = System.currentTimeMillis()
                    if (shouldUpdateNotification(
                            lastNotificationMs, now, progress)) {
                        lastNotificationMs = now
                        updateNotification(progress,
                            "جارٍ إنتاج الفيديو: $progress٪")
                    }
                },
                onComplete = { path ->
                    // 2.4 render cache for unchanged-input reuse.
                    // Probing every media size must not freeze the
                    // service main thread at completion, so the whole
                    // finish sequence runs on a background thread.
                    Thread {
                        runCatching {
                            val sizes = (target.scenes.flatMap {
                                listOf(it.imageUri, it.videoUri) } +
                                listOf(target.narrationAudioUri,
                                    target.musicAudioUri)).map {
                                if (it.isBlank()) 0L
                                else uriSizeBytes(applicationContext, it) }
                            RenderCacheStore(applicationContext).save(
                                target.id,
                                renderInputHash(project, sizes), path)
                        }
                        ExportState.resultPath = path
                        ExportState.progress = 100
                        finish()
                        runCatching { postCompletionNotification() }
                    }.start()
                },
                onFailure = { message ->
                    // 2.4: one automatic 720p retry on encoder failure
                    // (never after a user cancel).
                    if (!retried720 && !ExportState.cancelRequested &&
                        target.resolution == "1080") {
                        ExportState.status =
                            tr("فشل الترميز بدقة 1080p؛ إعادة محاولة ", "1080p encoding failed; retrying ") +
                                "تلقائية بدقة 720p..."
                        ExportState.progress = null
                        updateNotification(null, ExportState.status)
                        attempt(target.copy(resolution = "720"), true)
                    } else {
                        ExportState.error = message
                        finish()
                    }
                }
            )
            if (ExportState.transformer == null &&
                ExportState.error != null) {
                finish()
            }
        }
        // 5.1 speed: unchanged inputs reuse the last render instantly —
        // no re-encode. Hash/sizes on a background thread (never block
        // the main thread); a miss falls through to the normal encode.
        Thread {
            val cacheHit = runCatching {
                val sizes = (project.scenes.flatMap {
                    listOf(it.imageUri, it.videoUri) } +
                    listOf(project.narrationAudioUri,
                        project.musicAudioUri))
                    .map { if (it.isBlank()) 0L
                        else uriSizeBytes(applicationContext, it) }
                val store = RenderCacheStore(applicationContext)
                if (store.lastHash(project.id) ==
                    renderInputHash(project, sizes))
                    store.lastPath(project.id)?.takeIf {
                        java.io.File(it).exists() &&
                            java.io.File(it).length() > 10_000L }
                else null
            }.getOrNull()
            Handler(Looper.getMainLooper()).post {
                if (cacheHit != null && !ExportState.cancelRequested) {
                    ExportState.status = "لم تتغير المدخلات — أُعيد " +
                        "استخدام الإنتاج الجاهز دون ترميز"
                    ExportState.resultPath = cacheHit
                    ExportState.progress = 100
                    finish()
                    runCatching { postCompletionNotification() }
                } else {
                    runCatching { attempt(project, retried720 = false) }
                        .onFailure {
                            ExportState.error =
                                "تعذر بدء إنتاج الفيديو: " +
                                (it.localizedMessage ?: tr("خطأ غير معروف", "unknown error"))
                            runCatching { finish() }
                        }
                }
            }
        }.start()
        return START_NOT_STICKY
    }

    companion object {
        const val ACTION_CANCEL = "com.arabicvideostudio.app.CANCEL_EXPORT"
        const val EXTRA_PROJECT_FILE = "project_file"
        private const val CHANNEL_ID = "video_export"
        private const val NOTIFICATION_ID = 1001
        private const val COMPLETION_NOTIFICATION_ID = 1002
    }
}
