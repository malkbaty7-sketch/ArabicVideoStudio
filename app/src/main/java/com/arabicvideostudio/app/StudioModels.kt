package com.arabicvideostudio.app

import java.util.UUID

// ---------------------------------------------------------------------------
// StudioModels - the data model extracted from MainActivity.kt (step 2 of the
// gradual split the user asked for).
//
// Scene and VideoProject are pure data: every field is defaulted so that old
// saved projects keep loading, and nothing here touches Android. They are used
// by the editor, the exporter, the engines and the whole test suite, which is
// why the move is behaviour-free: same package, same declarations.
// ---------------------------------------------------------------------------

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
    // Stage 5: none | zoom_in | zoom_out | pan_left | pan_right | ken_burns
    val motion: String = "none",
    // Stage 5: cut | fade  (fade = fade to/from black; Media3 has no
    // crossfade/dissolve transition between items)
    val transition: String = "cut",
    // 1.1 scene filters: brightness -1..1, contrast 0..2, saturation 0..2
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    // 2.0 real editing: video trim start, scene audio, image focus point
    val trimStartSec: Float = 0f,
    val videoVolume: Float = 1f,
    val muteVideoAudio: Boolean = false,
    val focusX: Float = 0.5f,
    val focusY: Float = 0.5f,
    val status: String = "قيد التخطيط",
    // 2.3: colour label (none|gold|green|blue|red|purple) + lock.
    // Locked scenes cannot be deleted, moved or duration-changed.
    val colorLabel: String = "none",
    val locked: Boolean = false,
    // 3.3 per-scene voice: narration text + character preset override
    val voiceText: String = "",
    val voicePreset: String = "",
    // 3.4 generation state machine (empty = migrate from legacy status)
    val genState: String = "",
    val genPlatform: String = "",
    val genSentAt: Long = 0L,
    // 3.5 references + style lock (defaulted; old saves keep loading)
    val needsCharacter: Boolean = false,
    val refCharacterUri: String = "",
    val refPlaceUri: String = "",
    val refStyleUri: String = "",
    val genSeed: String = "",
    val genModel: String = "",
    val genAspect: String = "",
    val genDurationSec: Int = 0,
    // 3.6 clip quality + regenerate + clip history (defaulted JSON/text;
    // old saves keep loading, quality is stale-guarded by clip URI)
    val clipQualityJson: String = "",
    val clipHistoryJson: String = "",
    val regenReasonKind: String = "",
    val regenReason: String = "",
    // 3.8 richer local motion (defaulted; old saves keep old behaviour)
    val motionEasing: String = "linear",
    val motionIntensity: Float = 1f,
    val motionSpeed: Float = 1f,
    val motionParallax: Float = 0f,
    val motionHandheld: Float = 0f,
    val motionAtmosphere: String = "none"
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
    // Stage 7: audio studio
    val narrationOffsetSec: Int = 0,
    val musicOffsetSec: Int = 0,
    val ducking: Boolean = false,
    // Stage 8: subtitles
    val subtitlesSrt: String = "",
    val subtitleBurnIn: Boolean = false,
    // Word-timed highlight burned with the subtitles (karaoke style).
    val karaokeHighlight: Boolean = false,
    val subtitleScale: Float = 1f,
    val subtitleColor: String = "white",
    val subtitleBackground: Boolean = true,
    // Stage 9: export settings
    val resolution: String = "720",
    val fps: Int = 24,
    val bitrateMbps: Int = 4, // 0 = encoder default
    val frameLayout: String = "crop", // crop | fit | stretch
    // 1.1 audio fades (seconds, 0 = off)
    val narrationFadeInSec: Float = 0f,
    val narrationFadeOutSec: Float = 0f,
    val musicFadeInSec: Float = 0f,
    val musicFadeOutSec: Float = 2f,
    // 1.1 watermark/logo overlay
    val watermarkUri: String = "",
    val watermarkPosition: String = "bottom_end", // top_start|top_end|bottom_start|bottom_end|center
    val watermarkOpacity: Float = 0.85f,
    val watermarkScale: Float = 0.22f,
    // Stage 11: optional BYOK provider fields, stored locally only.
    // The app never sends them anywhere; generation stays external.
    val aiEndpoint: String = "",
    val aiModel: String = "",
    val aiKey: String = "",
    val scenes: List<Scene> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    // 2.3 deepening fields (all defaulted; old saves keep loading)
    val tags: String = "",
    val archived: Boolean = false,
    val transitionDurationSec: Float = 0.6f,
    val musicTrimStartSec: Int = 0,
    val musicTrimEndSec: Int = 0, // 0 = until the track/video ends
    val musicIntroLevelPercent: Int = 100,
    val musicOutroLevelPercent: Int = 100,
    val subtitlePosition: String = "bottom", // bottom|center|top
    val filenameTemplate: String = "project_date",
    // 2.3 character consistency sheet (included in the prompt pack)
    val characterName: String = "",
    val characterAppearance: String = "",
    val characterClothing: String = "",
    val characterVoiceNotes: String = "",
    // 2.4 video engine + audio max (defaulted; old saves keep loading)
    val renderMode: String = "fast", // fast|balanced|max
    val audioBitrateKbps: Int = 128,
    val fadeCurve: String = "smooth", // smooth|linear
    val duckingLevelPercent: Int = 35,
    val narrationTrimStartSec: Float = 0f,
    val narrationTrimEndSec: Float = 0f, // 0 = until narration/video ends
    // 3.3 voice library: device TTS voice + character preset + DSP chain
    val voicePreset: String = "documentary",
    val voiceName: String = "",
    val voicePitch: Float = 0.82f,
    val voiceRate: Float = 0.92f,
    val voiceEq: String = "cinematic",
    val voiceEcho: Float = 0f,
    val voiceReverb: Float = 0.18f,
    val voiceGate: Boolean = true,
    val voiceCompress: Boolean = true,
    val voiceDeEss: Boolean = false,
    val voiceSegmentsJson: String = "",
    // 3.5 character references + style lock (defaulted)
    val characterRefUrisJson: String = "",
    val styleLock: String = "",
    val colorPalette: String = "",
    val eraEnvironment: String = "",
    val forbiddenElements: String = "",
    val projectSeed: String = "",
    val genModelDefault: String = "",
    // 3.7 generation history + user-entered cost estimates (defaulted)
    val genHistoryJson: String = "",
    val genCostPerAttempt: Double = 0.0,
    val genCostCurrency: String = "USD",
    val genPlatformCostsJson: String = "",
    // 3.9 generation recipe kind (empty = none; old saves keep loading)
    val recipeKind: String = "",
    // 5.0 cinematic stage: intro/outro slates, colour grade, procedural SFX,
    // automatic loudness balancing. All defaulted so old saves load as-is.
    val introCardEnabled: Boolean = false,
    val introCardSeconds: Float = 2f,
    val outroCardEnabled: Boolean = false,
    val outroCardSeconds: Float = 3f,
    val outroCtaText: String = "",
    val brandText: String = "",
    val colorGrade: String = "none",
    val sfxStyle: String = "none",
    val sfxVolumePercent: Int = 55,
    val autoLoudness: Boolean = false,
    val loudnessTargetLufs: Float = -14f
)
