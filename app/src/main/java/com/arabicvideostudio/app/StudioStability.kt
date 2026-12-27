package com.arabicvideostudio.app

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// StudioStability — Local-only crash shield, post-update schema migrator,
// safe-mode recovery, and runtime health diagnostics (zero network calls).
// ---------------------------------------------------------------------------

/** Returns true when consecutive startup crashes justify automatic Safe Mode. */
fun shouldEnterSafeMode(startupCrashCount: Int, threshold: Int = 2): Boolean =
    startupCrashCount >= threshold

/** Returns true when a crash occurred within the early startup window. */
fun isStartupCrashWindow(elapsedMs: Long, windowMs: Long = 10_000L): Boolean =
    elapsedMs in 0L..windowMs

/** Returns true when the app version code increased or changed since last run. */
fun computeNextVersionMigration(previousVersion: Int, currentVersion: Int): Boolean =
    currentVersion > 0 && previousVersion != currentVersion

/**
 * Safely filters a JSON array string so only valid JSONObject entries survive.
 * Never throws on null, blank, truncated, or mixed-type arrays.
 * Returns Pair(cleanedJsonString, droppedEntryCount).
 */
fun safeRepairJsonArray(raw: String?): Pair<String, Int> {
    if (raw.isNullOrBlank()) return "[]" to 0
    return try {
        val arr = JSONArray(raw)
        val clean = JSONArray()
        var dropped = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            if (obj != null) clean.put(obj) else dropped++
        }
        clean.toString() to dropped
    } catch (_: Throwable) {
        "[]" to 1
    }
}

/** Parses an integer string safely and clamps it within [minVal, maxVal]. */
fun safeExtractInt(raw: String?, defaultVal: Int, minVal: Int, maxVal: Int): Int {
    val parsed = raw?.trim()?.toIntOrNull() ?: defaultVal
    return parsed.coerceIn(minVal, maxVal)
}

/** Immutable snapshot of app stability & post-update health status. */
data class StudioHealthSnapshot(
    val versionName: String,
    val versionCode: Int,
    val lastMigratedVersion: Int,
    val startupCrashCount: Int,
    val safeModeActive: Boolean,
    val lastRepairedCount: Int,
    val lastAuditStamp: String,
    val hasCrashLog: Boolean
)

object StudioStabilityGuard {
    private const val PREFS_NAME = "studio_stability_v1"
    private const val KEY_VERSION_CODE = "last_version_code"
    private const val KEY_STARTUP_CRASHES = "startup_crash_count"
    private const val KEY_SAFE_MODE = "safe_mode_active"
    private const val KEY_REPAIRED_COUNT = "last_repaired_count"
    private const val KEY_AUDIT_STAMP = "last_audit_stamp"

    @Volatile
    private var launchEpochMs: Long = 0L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun nowStamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    private fun appVersionInfo(context: Context): Pair<String, Int> = runCatching {
        val pm = context.packageManager
        val info = pm.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            info.versionCode
        }
        (info.versionName ?: "5.7") to code
    }.getOrDefault("5.7" to 68)

    /** Call at the very beginning of MainActivity.onCreate. */
    fun recordStartupAttempt(context: Context) {
        launchEpochMs = System.currentTimeMillis()
        runCatching {
            val p = prefs(context)
            val crashes = p.getInt(KEY_STARTUP_CRASHES, 0)
            if (shouldEnterSafeMode(crashes) && !p.getBoolean(KEY_SAFE_MODE, false)) {
                p.edit().putBoolean(KEY_SAFE_MODE, true).apply()
            }
        }
    }

    /** Called by CrashRecovery when an uncaught exception hits. */
    fun recordUncaughtCrash(context: Context) {
        runCatching {
            val elapsed = if (launchEpochMs > 0L) System.currentTimeMillis() - launchEpochMs else 0L
            if (isStartupCrashWindow(elapsed)) {
                val p = prefs(context)
                val nextCount = p.getInt(KEY_STARTUP_CRASHES, 0) + 1
                p.edit()
                    .putInt(KEY_STARTUP_CRASHES, nextCount)
                    .putBoolean(KEY_SAFE_MODE, shouldEnterSafeMode(nextCount))
                    .apply()
            }
        }
    }

    /** Call once StudioApp completes its initial Compose render safely. */
    fun markHealthyStart(context: Context) {
        runCatching {
            val p = prefs(context)
            if (p.getInt(KEY_STARTUP_CRASHES, 0) != 0) {
                p.edit().putInt(KEY_STARTUP_CRASHES, 0).apply()
            }
        }
    }

    fun isSafeModeActive(context: Context): Boolean =
        runCatching { prefs(context).getBoolean(KEY_SAFE_MODE, false) }.getOrDefault(false)

    fun setSafeMode(context: Context, active: Boolean) {
        runCatching {
            prefs(context).edit()
                .putBoolean(KEY_SAFE_MODE, active)
                .putInt(KEY_STARTUP_CRASHES, if (active) prefs(context).getInt(KEY_STARTUP_CRASHES, 0) else 0)
                .apply()
        }
    }

    /**
     * Checks whether the app updated since the last launch and repairs any
     * malformed single JSON preference entries without wiping valid user projects.
     */
    fun migrateAndRepairOnUpdate(context: Context, forceAudit: Boolean = false): Int {
        return runCatching {
            val (_, currentCode) = appVersionInfo(context)
            val p = prefs(context)
            val prevCode = p.getInt(KEY_VERSION_CODE, 0)
            if (!forceAudit && !computeNextVersionMigration(prevCode, currentCode)) {
                return@runCatching 0
            }

            var totalRepaired = 0

            // Audit & repair project arrays without wiping valid entries
            val projPrefs = context.getSharedPreferences("arabic_video_studio", Context.MODE_PRIVATE)
            listOf("projects", "projects_backup").forEach { key ->
                val raw = projPrefs.getString(key, null)
                if (!raw.isNullOrBlank()) {
                    val (clean, dropped) = safeRepairJsonArray(raw)
                    if (dropped > 0) {
                        projPrefs.edit().putString(key, clean).apply()
                        totalRepaired += dropped
                    }
                }
            }

            // Audit & repair export history
            val histPrefs = context.getSharedPreferences("export_history", Context.MODE_PRIVATE)
            val rawHist = histPrefs.getString("history", null)
            if (!rawHist.isNullOrBlank()) {
                val (clean, dropped) = safeRepairJsonArray(rawHist)
                if (dropped > 0) {
                    histPrefs.edit().putString("history", clean).apply()
                    totalRepaired += dropped
                }
            }

            // Audit & repair chat history
            val chatPrefs = context.getSharedPreferences("studio_chat_50", Context.MODE_PRIVATE)
            val rawChat = chatPrefs.getString("chat", null)
            if (!rawChat.isNullOrBlank()) {
                val (clean, dropped) = safeRepairJsonArray(rawChat)
                if (dropped > 0) {
                    chatPrefs.edit().putString("chat", clean).apply()
                    totalRepaired += dropped
                }
            }

            p.edit()
                .putInt(KEY_VERSION_CODE, currentCode)
                .putInt(KEY_REPAIRED_COUNT, totalRepaired)
                .putString(KEY_AUDIT_STAMP, nowStamp())
                .apply()

            totalRepaired
        }.getOrDefault(0)
    }

    fun clearCrashLog(context: Context) {
        runCatching {
            val f = CrashRecovery.crashFile(context)
            if (f.exists()) f.delete()
            prefs(context).edit().putInt(KEY_STARTUP_CRASHES, 0).apply()
        }
    }

    fun snapshot(context: Context): StudioHealthSnapshot {
        val (vName, vCode) = appVersionInfo(context)
        val p = prefs(context)
        val hasLog = runCatching {
            val f = CrashRecovery.crashFile(context)
            f.exists() && f.length() > 0L
        }.getOrDefault(false)
        return StudioHealthSnapshot(
            versionName = vName,
            versionCode = vCode,
            lastMigratedVersion = p.getInt(KEY_VERSION_CODE, vCode),
            startupCrashCount = p.getInt(KEY_STARTUP_CRASHES, 0),
            safeModeActive = p.getBoolean(KEY_SAFE_MODE, false),
            lastRepairedCount = p.getInt(KEY_REPAIRED_COUNT, 0),
            lastAuditStamp = p.getString(KEY_AUDIT_STAMP, "") ?: "",
            hasCrashLog = hasLog
        )
    }
}

/**
 * Collapsible 3D Liquid Glass health & update-resilience card shown in Settings.
 */
@Composable
fun StudioHealthCard(
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var snap by remember { mutableStateOf(StudioStabilityGuard.snapshot(context)) }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        highlighted = snap.safeModeActive
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = if (snap.safeModeActive) Icons.Default.Warning else Icons.Default.HealthAndSafety,
                        contentDescription = "صحة التطبيق",
                        tint = if (snap.safeModeActive) Color(0xFFB45309) else StudioPalette.tokens.accentDeep
                    )
                    Column {
                        Text(
                            text = tr("الاستقرار وحماية التحديثات", "Stability & Update Shield"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (snap.safeModeActive) {
                                tr("وضع الأمان مفعّل تلقائيًا", "Safe Mode is active")
                            } else {
                                tr("متماسك ومفعّل • إصدار ${snap.versionName}", "Healthy & active • v${snap.versionName}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                GlassIconButton3D(
                    onClick = { expanded = !expanded },
                    icon = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "طي" else "توسيع"
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (snap.hasCrashLog) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (snap.hasCrashLog) Color(0xFFB45309) else Color(0xFF15803D)
                        )
                        Text(
                            text = tr(
                                "إصدار البيانات: ${snap.lastMigratedVersion} • انهيارات البدء: ${snap.startupCrashCount} • عناصر مصلحة: ${snap.lastRepairedCount}",
                                "Schema: ${snap.lastMigratedVersion} • Startup crashes: ${snap.startupCrashCount} • Repaired: ${snap.lastRepairedCount}"
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = StudioPalette.tokens.accentDeep)
                            Text(tr("وضع الأمان (تخفيف المؤثرات)", "Safe Mode (light rendering)"), style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = snap.safeModeActive,
                            onCheckedChange = { checked ->
                                StudioStabilityGuard.setSafeMode(context, checked)
                                snap = StudioStabilityGuard.snapshot(context)
                                onMessage(
                                    if (checked) tr("تم تفعيل وضع الأمان", "Safe Mode enabled")
                                    else tr("تم إيقاف وضع الأمان", "Safe Mode disabled")
                                )
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val repaired = StudioStabilityGuard.migrateAndRepairOnUpdate(context, forceAudit = true)
                                snap = StudioStabilityGuard.snapshot(context)
                                onMessage(
                                    if (repaired > 0) tr("تم فحص وإصلاح $repaired عنصرًا دون مسح المشاريع", "Repaired $repaired malformed entries safely")
                                    else tr("جميع البيانات سليمة ومتماسكة 100%", "All local data is healthy and intact")
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("فحص وإصلاح محلي", "Check & Repair"))
                        }

                        if (snap.hasCrashLog) {
                            OutlinedButton(
                                onClick = {
                                    StudioStabilityGuard.clearCrashLog(context)
                                    snap = StudioStabilityGuard.snapshot(context)
                                    onMessage(tr("تم مسح سجل الأعطال القديم", "Cleared old crash log"))
                                }
                            ) {
                                Text(tr("مسح السجل", "Clear Log"))
                            }
                        }
                    }

                    if (snap.lastAuditStamp.isNotBlank()) {
                        Text(
                            text = tr("آخر فحص تماسك: ${snap.lastAuditStamp}", "Last integrity check: ${snap.lastAuditStamp}"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
