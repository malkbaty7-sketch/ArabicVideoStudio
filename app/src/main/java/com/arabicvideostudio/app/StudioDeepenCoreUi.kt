package com.arabicvideostudio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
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

// DeepCore cards (5.6): raised 3D, gold icons, 48dp targets — undo/redo
// state, export effects plan, theme contrast audit, recovery pick,
// cue-operation results, and settings-diff preview.

@Composable
private fun DeepCoreCardShell(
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
fun DeepCoreHistoryCard(
    undoDepth: Int,
    redoDepth: Int,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {}
) {
    DeepCoreCardShell(
        tr("سجل التراجع", "Undo history"), Icons.Default.History) {
        Text(
            "خطوات قابلة للتراجع: $undoDepth • للإعادة: $redoDepth " +
                "(يحتفظ بآخر 50 خطوة)",
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onUndo, enabled = undoDepth > 0,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text("تراجع")
            }
            Button(onClick = onRedo, enabled = redoDepth > 0,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إعادة")
            }
        }
    }
}

@Composable
fun DeepCoreEffectsCard(
    summary: DeepCoreEffectSummary,
    onOpenScene: (Int) -> Unit = {}
) {
    DeepCoreCardShell(
        tr("خطة مؤثرات التصدير", "Export effects plan"),
        Icons.Default.AutoFixHigh) {
        summary.lines.forEach { line ->
            Text(line, style = MaterialTheme.typography.bodySmall)
        }
        summary.plan.filter { it.needsEffects }.take(8).forEach { item ->
            Row(modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${item.sceneIndex + 1}. ${item.title}: " +
                        item.reasons.joinToString("، "),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { onOpenScene(item.sceneIndex) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("افتح")
                }
            }
        }
    }
}

@Composable
fun DeepCoreThemeCard(audit: DeepCoreContrastAudit) {
    DeepCoreCardShell(
        tr("تباين الثيم", "Theme contrast") + ": ${audit.themeLabel} " +
            if (audit.dark) "(داكن)" else "(فاتح)",
        Icons.Default.Contrast) {
        audit.pairs.forEach { pair ->
            Text(
                (if (pair.passes) "✓ " else "✗ ") +
                    "${pair.label}: ${"%.2f".format(pair.ratio)} " +
                    "(المطلوب ${pair.required})",
                style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "أدنى تباين: ${"%.2f".format(audit.minRatio)}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DeepCoreRecoveryCard(pick: DeepCoreRecoveryPick) {
    DeepCoreCardShell(
        tr("استرداد البيانات", "Data recovery"), Icons.Default.Backup) {
        Text(pick.message, style = MaterialTheme.typography.bodySmall)
        if (pick.projects.isNotEmpty()) {
            Text(
                "المشاريع المستعادة: ${pick.projects.size} • " +
                    "المصدر: ${pick.source}",
                style = MaterialTheme.typography.bodySmall)
        }
        pick.problems.take(3).forEach { problem ->
            Text(problem, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "فحص قراءة فقط — لا يُكتب ولا يُستبدل أي شيء من هنا.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DeepCoreCueToolsCard(results: List<DeepCoreCueOpResult>) {
    DeepCoreCardShell(
        tr("أدوات الأسطر", "Cue tools"), Icons.Default.Subtitles) {
        if (results.isEmpty()) {
            Text(
                "قسّم أو ادمج أو أزح سطرًا وستظهر نتيجته هنا.",
                style = MaterialTheme.typography.bodySmall)
        } else {
            results.forEach { result ->
                Text(
                    (if (result.applied) "✓ " else "✗ ") + result.detail,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Settings-import diff preview lines (before applying). */
@Composable
fun DeepCoreSettingsDiffCard(lines: List<String>) {
    DeepCoreCardShell(
        tr("معاينة فروق الإعدادات", "Settings diff preview"),
        Icons.Default.Contrast) {
        if (lines.isEmpty()) {
            Text("لا فروق عن إعداداتك الحالية.",
                style = MaterialTheme.typography.bodySmall)
        } else {
            lines.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
