package com.arabicvideostudio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Tune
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

// DeepAudio cards (5.3, from محمد's code): session/teleprompter, takes,
// DSP, measured levels, mix plan, TTS plan, ordered session steps.
// Styled with the 5.1 raised 3D design (RaisedCard), gold icons, 48dp
// touch targets. No new assets/network.

@Composable
private fun DeepAudioCardShell(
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
fun DeepAudioSessionCard(
    plan: DeepAudioSessionPlan,
    onOpenScene: (Int) -> Unit = {}
) {
    DeepAudioCardShell(
        tr("جلسة التسجيل والتلقين", "Recording session & teleprompter"),
        Icons.Default.Mic, plan.lines) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            plan.tooLongScenes.firstOrNull()?.let { index ->
                TextButton(onClick = { onOpenScene(index) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("مشهد نصه طويل (${index + 1})")
                }
            }
            plan.scenesWithoutText.firstOrNull()?.let { index ->
                TextButton(onClick = { onOpenScene(index) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("مشهد بلا نص (${index + 1})")
                }
            }
        }
    }
}

@Composable
fun DeepAudioTakesCard(
    audit: DeepAudioTakeAudit,
    onOpenScene: (Int) -> Unit = {}
) {
    DeepAudioCardShell(
        tr("لقطات الصوت", "Voice takes"),
        Icons.Default.RecordVoiceOver, audit.lines) {
        audit.duplicateScenes.firstOrNull()?.let { index ->
            TextButton(onClick = { onOpenScene(index) },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("راجع ازدواج اللقطات (${index + 1})")
            }
        }
    }
}

@Composable
fun DeepAudioDspCard(audit: DeepAudioDspAudit) {
    DeepAudioCardShell(
        tr("سلسلة معالجة الصوت", "Voice DSP chain"),
        Icons.Default.Tune, audit.lines, audit.warnings)
}

@Composable
fun DeepAudioLevelCard(advice: DeepAudioLevelAdvice) {
    DeepAudioCardShell(
        tr("تحليل مستوى اللقطة", "Take level analysis"),
        Icons.Default.GraphicEq, advice.lines, advice.warnings) {
        if (advice.warnings.isEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle,
                    contentDescription = null, tint = StudioGold)
                Text("المستوى سليم ولا قصّ مكتشف.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun DeepAudioMixCard(mix: DeepAudioMixPlan) {
    DeepAudioCardShell(
        tr("خطة المزج عند التصدير", "Export mix plan"),
        Icons.Default.LibraryMusic, mix.lines, mix.warnings)
}

@Composable
fun DeepAudioTtsCard(plan: DeepAudioTtsPlan) {
    DeepAudioCardShell(
        tr("توليد التعليق: ${plan.presetLabel}",
            "Narration TTS: ${plan.presetLabel}"),
        Icons.Default.RecordVoiceOver,
        listOf(
            "أحرف: ${plan.chars} • دفعات: ${plan.chunks} • " +
                "تقدير إجمالي: ${formatDuration(plan.totalEstimateSec)}",
            "طبقة ${plan.pitch} • سرعة ${plan.rate} • صوت جهاز محدد: " +
                if (plan.hasSpecificDeviceVoice) "نعم" else "لا"
        ),
        plan.warnings)
}

@Composable
fun DeepAudioStepsCard(
    steps: List<DeepAudioStep>,
    onOpenScene: (Int) -> Unit = {}
) {
    RaisedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CheckCircle,
                    contentDescription =
                        tr("خطوات الجلسة بالترتيب", "Session steps"),
                    tint = StudioGold)
                Text(tr("خطوات الجلسة بالترتيب", "Session steps in order"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
            }
            steps.forEachIndexed { index, step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            (if (step.done) "✓ " else "○ ") +
                                "${index + 1}. ${step.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (step.done) StudioGold
                                else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            step.detail,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    step.sceneIndex?.let { sceneIndex ->
                        TextButton(onClick = { onOpenScene(sceneIndex) },
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.PlayArrow,
                                contentDescription = null)
                            Text(tr("افتح", "Open"))
                        }
                    }
                }
            }
        }
    }
}
