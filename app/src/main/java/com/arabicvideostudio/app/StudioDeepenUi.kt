package com.arabicvideostudio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Deepening pack UI (5.2, from محمد's code): project-health card and
// next-steps card, styled with the 5.1 raised 3D design (RaisedCard).

private fun deepenSeverityLabel(severity: DeepSeverity): String = when (severity) {
    DeepSeverity.BLOCKER -> "مانع"
    DeepSeverity.WARNING -> "تنبيه"
    DeepSeverity.TIP -> "نصيحة"
}

@Composable
fun DeepHealthCard(
    report: DeepProjectReport,
    onOpenIssue: (DeepIssue) -> Unit = {}
) {
    RaisedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Icon(
                    Icons.Default.Favorite,
                    contentDescription = tr("صحّة المشروع", "Project health"),
                    tint = StudioGold)
                Text(
                    text = tr("صحّة المشروع", "Project health"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "الجاهزية ${report.readinessPercent}% • " +
                    "معتمد ${report.approvedCount}/${report.totalScenes} • " +
                    "مدة المشاهد ${report.totalDurationSec} ثانية",
                style = MaterialTheme.typography.bodyMedium
            )
            if (report.issues.isEmpty()) {
                Text(
                    text = "لا مشكلات ظاهرة. جاهز للانتقال إلى التصدير.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                report.issues.forEach { issue ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${issue.title} (${deepenSeverityLabel(issue.severity)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = when (issue.severity) {
                                    DeepSeverity.BLOCKER ->
                                        MaterialTheme.colorScheme.error
                                    DeepSeverity.WARNING -> StudioGold
                                    DeepSeverity.TIP ->
                                        MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = issue.message,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(
                            onClick = { onOpenIssue(issue) },
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            androidx.compose.material3.Icon(
                                Icons.Default.Build,
                                contentDescription = null)
                            Text(tr("إصلاح", "Fix"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeepNextStepsCard(
    steps: List<DeepNextStep>,
    onOpenStep: (DeepNextStep) -> Unit = {}
) {
    RaisedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = tr("الخطوة التالية", "Next step"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            steps.forEach { step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = step.detail,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(
                        onClick = { onOpenStep(step) },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        androidx.compose.material3.Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null)
                        Text(tr("افتح", "Open"))
                    }
                }
            }
        }
    }
}
