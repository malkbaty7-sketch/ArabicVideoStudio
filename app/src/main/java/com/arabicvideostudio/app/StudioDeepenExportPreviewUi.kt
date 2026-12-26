package com.arabicvideostudio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// DeepExport/DeepPreview cards (5.5): raised 3D, gold icons, 48dp targets.

@Composable
private fun DeepExportCardShell(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    RaisedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = title, tint = StudioGold)
                Text(title, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
fun DeepExportModeCard(
    options: List<DeepExportModeOption>,
    recommendedMode: String = "",
    currentMode: String = "",
    adviceReason: String = "",
    onSelectMode: (String) -> Unit = {}
) {
    DeepExportCardShell(
        tr("مقارنة أوضاع الإنتاج", "Render mode comparison"),
        Icons.Default.Speed) {
        if (adviceReason.isNotBlank()) Text(adviceReason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        options.forEach { option ->
            Row(modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${option.label} — ${option.width}×${option.height} • " +
                            "${option.resolution}p/${option.fps}fps • " +
                            "${option.bitrateMbps}Mbps" +
                            (if (option.mode == recommendedMode) " • موصى به" else "") +
                            (if (option.mode == currentMode) " • الحالي" else ""),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold)
                    Text(
                        "زمن تقديري: ${option.estimatedSeconds} ثانية • " +
                            "حجم تقديري: ${option.estimatedBytesLabel}",
                        style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { onSelectMode(option.mode) },
                    enabled = option.mode != currentMode,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (option.mode == currentMode) "مفعّل" else "اختر")
                }
            }
        }
        Text(
            "الأزمنة تقديرية ورقية — الفعلي يعتمد على مرمّز هاتفك وحرارته، " +
                "مع إعادة 720p تلقائية عند فشل الترميز.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DeepExportPreflightCard(report: DeepExportPreflightDeep) {
    DeepExportCardShell(
        tr("فحص ما قبل التصدير", "Pre-export check") +
            ": ${report.checkPercent}٪",
        Icons.Default.FactCheck) {
        report.checks.forEach { (label, passed) ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (passed) Icons.Default.CheckCircle
                    else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (passed) StudioGold
                    else MaterialTheme.colorScheme.error)
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("الحجم التقديري للناتج: ${report.estimatedLabel}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold)
        report.blockers.forEach { blocker ->
            Text(blocker, style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error)
        }
        report.warnings.forEach { warning ->
            Text(warning, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun DeepExportCacheCard(
    plan: DeepExportCachePlan,
    onReuseCached: () -> Unit = {}
) {
    DeepExportCardShell(
        tr("كاش الإنتاج", "Render cache"), Icons.Default.Refresh) {
        Text(plan.reason, style = MaterialTheme.typography.bodySmall)
        if (plan.canReuse) {
            TextButton(onClick = onReuseCached,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("إعادة استخدام النسخة الجاهزة دون ترميز")
            }
        }
    }
}

@Composable
fun DeepExportProgressCard(
    eta: DeepExportEta,
    onCancel: () -> Unit = {}
) {
    DeepExportCardShell(eta.phaseLabel, Icons.Default.Speed) {
        Text(
            "تقدمنا: ${formatDuration(eta.processedSec.toInt())} من " +
                formatDuration(eta.totalDurationSec) +
                (eta.progress?.let { " • $it٪" } ?: ""),
            style = MaterialTheme.typography.bodyMedium)
        Text(
            "المتبقي تقديرًا: " +
                (eta.etaSec?.let { formatDuration(it) } ?: "—") +
                " • السرعة: " +
                (eta.speedFactor?.let { "%.2f×".format(it) } ?: "—"),
            style = MaterialTheme.typography.bodySmall)
        if (!eta.isComplete) {
            TextButton(onClick = onCancel,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إلغاء الإنتاج")
            }
        }
    }
}

@Composable
fun DeepPreviewTimelineCard(
    frames: List<DeepPreviewFrame>,
    onJumpToScene: (Int) -> Unit = {}
) {
    DeepExportCardShell(
        tr("خط المعاينة الزمني", "Preview timeline"),
        Icons.Default.Timeline) {
        if (frames.isEmpty()) {
            Text("لا مشاهد بعد.", style = MaterialTheme.typography.bodySmall)
        } else {
            frames.forEach { frame ->
                Row(modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)
                        .padding(end = 8.dp)) {
                        Text(
                            "${frame.sceneIndex + 1}. ${frame.title} — " +
                                "${formatDuration((frame.startMs / 1000L).toInt())}" +
                                " ← ${formatDuration((frame.endMs / 1000L).toInt())} " +
                                "(${frame.mediaKind})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold)
                        Text(
                            frame.stateLabel +
                                (if (frame.cueText.isNotBlank())
                                    " • " + frame.cueText else ""),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(
                        onClick = { onJumpToScene(frame.sceneIndex) },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("انتقل")
                    }
                }
            }
        }
    }
}

@Composable
fun DeepPreviewAuditCard(
    audit: DeepPreviewAudit,
    onOpenScene: (Int) -> Unit = {}
) {
    DeepExportCardShell(
        tr("تدقيق المعاينة القصصية", "Storyboard audit"),
        Icons.Default.Visibility) {
        audit.lines.forEach { line ->
            Text(line, style = MaterialTheme.typography.bodySmall)
        }
        audit.missingMediaScenes.firstOrNull()?.let { index ->
            TextButton(onClick = { onOpenScene(index) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("افتح أول مشهد بلا وسيط (${index + 1})")
            }
        }
    }
}
