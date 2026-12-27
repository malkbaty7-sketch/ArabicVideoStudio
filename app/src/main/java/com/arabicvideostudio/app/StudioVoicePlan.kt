package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// StudioVoicePlan — bridges Studio Taif (dialects + character roles) to the
// per-scene TTS plan, so one episode can hold several speakers and every
// scene keeps the right voice. Pure Kotlin, unit-tested.
//
// Nothing is generated here: the plan only assigns preset/pitch/rate per
// scene, which the existing narration generator already understands. That
// keeps the feature honest (local TTS) and reversible (one undo step).
// ---------------------------------------------------------------------------

/** The voice a specific scene should be narrated with. */
data class SceneVoiceAssignment(
    val sceneIndex: Int,
    val sceneTitle: String,
    val roleId: String,
    val dialectId: String,
    val presetId: String,
    val pitch: Float,
    val rate: Float,
    val labelAr: String,
    val previewText: String
)

/**
 * Builds one assignment per scene.
 *
 * - [alternateRoles] cycles through the Taif voice roles scene by scene, which
 *   is what a two-speaker episode needs; when false every scene gets [roleId].
 * - Scenes with no voice text are still assigned (the UI shows them greyed),
 *   so the list length always equals the scene count.
 */
fun buildSceneVoiceAssignments(
    scenes: List<Scene>,
    dialectId: String,
    roleId: String,
    alternateRoles: Boolean = false
): List<SceneVoiceAssignment> {
    val dialect = taifDialectById(dialectId)
    return scenes.mapIndexed { index, scene ->
        val role = if (alternateRoles) {
            taifVoiceRoles[index % taifVoiceRoles.size]
        } else {
            taifVoiceRoleById(roleId)
        }
        SceneVoiceAssignment(
            sceneIndex = index,
            sceneTitle = scene.title,
            roleId = role.id,
            dialectId = dialect.id,
            presetId = role.presetId,
            pitch = role.pitch,
            rate = role.rate,
            labelAr = localizedLabel(role.labelAr, role.labelEn) + " • " +
                localizedLabel(dialect.labelAr, dialect.labelEn),
            previewText = taifPreviewLine(dialect.id, role.id)
        )
    }
}

/** Applies a plan to the project's scenes (voice fields only, nothing else). */
fun applySceneVoiceAssignments(
    project: VideoProject,
    assignments: List<SceneVoiceAssignment>
): VideoProject {
    if (assignments.isEmpty()) return project
    val byIndex = assignments.associateBy { it.sceneIndex }
    val scenes = project.scenes.mapIndexed { index, scene ->
        val assignment = byIndex[index] ?: return@mapIndexed scene
        scene.copy(voicePreset = assignment.presetId)
    }
    val lead = assignments.first()
    return project.copy(
        scenes = scenes,
        voicePreset = lead.presetId,
        voicePitch = lead.pitch,
        voiceRate = lead.rate,
        voiceEq = project.voiceEq,
        updatedAt = System.currentTimeMillis()
    )
}

/** Quick audition line for a dialect/role pair (no audio is synthesised). */
fun taifPreviewLine(dialectId: String, roleId: String): String {
    val dialect = taifDialectById(dialectId)
    val role = taifVoiceRoleById(roleId)
    return tr("دور: ${localizedLabel(role.labelAr, role.labelEn)} — " +
        "لهجة ${localizedLabel(dialect.labelAr, dialect.labelEn)}\n",
        "Role: ${localizedLabel(role.labelAr, role.labelEn)} - " +
            "dialect ${localizedLabel(dialect.labelAr, dialect.labelEn)}\n") +
        "«${dialect.introLineVocalized}»\n" +
        "${dialect.outroLineVocalized}"
}

/** One-line summary of a plan for the panel header. */
fun voicePlanSummary(assignments: List<SceneVoiceAssignment>): String {
    if (assignments.isEmpty()) return tr("لا خطة أصوات بعد", "No voice plan yet")
    val roles = assignments.map { it.roleId }.distinct().size
    val dialects = assignments.map { it.dialectId }.distinct()
    val dialectLabel = dialects.map {
        taifDialectById(it).let { d -> localizedLabel(d.labelAr, d.labelEn) }
    }.joinToString(tr("، ", ", "))
    return tr("${assignments.size} مشهدًا • $roles أدوار صوتية • لهجة $dialectLabel",
        "${assignments.size} scenes • $roles voice roles • dialect $dialectLabel")
}

/** Number of scenes that carry narration text (they can be generated). */
fun narratedSceneCount(scenes: List<Scene>): Int =
    scenes.count { it.voiceText.isNotBlank() }

/** True when a scene already has an assignment-preset different from [presetId]. */
fun sceneVoiceDiffers(scene: Scene, presetId: String): Boolean =
    scene.voicePreset.isNotBlank() && scene.voicePreset != presetId

/** Role id that should narrate scene [index] under an alternating plan. */
fun roleIdForScene(index: Int): String {
    val size = taifVoiceRoles.size
    val safe = if (size <= 0) 0 else ((index % size) + size) % size
    return taifVoiceRoles[safe].id
}

/** Human label of the role that owns a scene. */
fun roleLabelForScene(index: Int): String {
    val size = taifVoiceRoles.size
    val safe = if (size <= 0) 0 else ((index % size) + size) % size
    return taifVoiceRoles[safe].labelAr
}
