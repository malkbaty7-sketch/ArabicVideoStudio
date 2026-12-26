package com.arabicvideostudio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// DeepPlus cards (5.2): advice list + publishing checklist, 3D raised.

@Composable
fun DeepPlusAdviceCard(title: String, items: List<DeepPlusAdvice>,
                       onOpen: (DeepPlusAdvice) -> Unit = {}) {
    RaisedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            items.forEach { item ->
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold)
                        Text(item.detail,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { onOpen(item) },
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

@Composable
fun DeepPlusChecklistCard(items: List<String>) {
    RaisedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("قائمة ما قبل النشر", "Publishing checklist"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            items.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
