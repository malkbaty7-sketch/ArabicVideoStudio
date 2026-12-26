package com.arabicvideostudio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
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

// DeepGen cards (5.4): board, gates, regen queue, references, import
// review, stats. Raised 3D design (RaisedCard), gold icons, 48dp targets.

@Composable
private fun DeepGenCardShell(
    title: String,
    icon: ImageVector,
    lines: List<String>,
    warnings: List<String> = emptyList(),
    content: @Composable () -> Unit = {}
) {
    RaisedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = title, tint = StudioGold)
                Text(title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
            }
            lines.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodySmall)
            }
            warnings.forEach { warning ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error)
                    Text(warning,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error)
                }
            }
            content()
        }
    }
}

@Composable
fun DeepGenBoardCard(
    board: DeepGenBoard,
    onOpenScene: (Int) -> Unit = {}
) {
    DeepGenCardShell(
        tr("ملخص لوحة التوليد", "Generation board summary"),
        Icons.Default.AutoAwesome, board.lines) {
        board.nextSceneIndex?.let { index ->
            TextButton(onClick = { onOpenScene(index) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("افتح المشهد التالي الناقص (${index + 1})")
            }
        }
        if (board.isComplete) Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle,
                contentDescription = null, tint = StudioGold)
            Text("كل المشاهد معتمدة — اللوحة مكتملة.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun DeepGenGatesCard(
    gates: List<DeepGenGate>,
    onOpenScene: (Int) -> Unit = {}
) {
    DeepGenCardShell(
        tr("بوابات الانتقال", "Transition gates"),
        Icons.Default.FactCheck,
        if (gates.isEmpty())
            listOf("لا مشاهد عالقة — كل مشهد يستطيع التقدم لخطوته التالية.")
        else gates.take(8).map { gate ->
            "المشهد ${gate.sceneIndex + 1} " +
                "(${genStateLabel(gate.state)} ← " +
                "${gate.nextState?.let { genStateLabel(it) } ?: "—"}): " +
                gate.blockers.joinToString("؛ ")
        }) {
        gates.firstOrNull()?.let { gate ->
            TextButton(onClick = { onOpenScene(gate.sceneIndex) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("افتح أول مشهد عالق (${gate.sceneIndex + 1})")
            }
        }
    }
}

@Composable
fun DeepGenRegenCard(
    queue: List<DeepGenRegenItem>,
    onOpenScene: (Int) -> Unit = {}
) {
    DeepGenCardShell(
        tr("قائمة إعادة التوليد", "Regenerate queue"),
        Icons.Default.Refresh,
        if (queue.isEmpty())
            listOf("لا مشاهد تحتاج إعادة توليد.")
        else queue.take(8).map { item ->
            "المشهد ${item.sceneIndex + 1}: ${item.title} — " +
                "${item.reasonText} (جودة: " +
                "${clipQualityLabel(item.qualityVerdict)})"
        }) {
        queue.firstOrNull()?.let { item ->
            TextButton(onClick = { onOpenScene(item.sceneIndex) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("افتح أول مشهد للإعادة (${item.sceneIndex + 1})")
            }
        }
    }
}

@Composable
fun DeepGenReferencesCard(
    refs: DeepGenReferences,
    onOpenScene: (Int) -> Unit = {}
) {
    DeepGenCardShell(
        tr("جاهزية المراجع", "Reference readiness"),
        Icons.Default.Image, refs.lines) {
        refs.missingScenes.firstOrNull()?.let { index ->
            TextButton(onClick = { onOpenScene(index) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("افتح مشهدًا بلا مرجع (${index + 1})")
            }
        }
    }
}

@Composable
fun DeepGenImportReviewCard(review: DeepGenImportReview) {
    DeepGenCardShell(
        tr("مراجعة الاستيراد قبل الربط", "Import review before applying"),
        Icons.Default.VideoLibrary,
        listOf(review.summary), review.warnings)
}

@Composable
fun DeepGenStatsCard(summary: DeepGenStatsSummary) {
    DeepGenCardShell(
        tr("إحصاءات التوليد", "Generation statistics"),
        Icons.Default.FactCheck, summary.lines)
}
