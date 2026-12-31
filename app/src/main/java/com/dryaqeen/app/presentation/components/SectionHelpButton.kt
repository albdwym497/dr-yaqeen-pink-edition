package com.dryaqeen.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dryaqeen.app.presentation.theme.DeepRose

/**
 * Contextual in-section help button displaying a concise Arabic guide tailored strictly
 * to the real, currently shipped capabilities of each screen.
 */
@Composable
fun SectionHelpIconButton(
    title: String,
    purpose: String,
    howToUse: String,
    savedData: String,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }

    IconButton(onClick = { open = true }, modifier = modifier) {
        Icon(
            Icons.AutoMirrored.Rounded.HelpOutline,
            contentDescription = "مساعدة: $title",
            tint = DeepRose,
            modifier = Modifier.size(22.dp),
        )
    }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("وظيفة القسم:", style = MaterialTheme.typography.labelLarge, color = DeepRose)
                    Text(purpose, style = MaterialTheme.typography.bodySmall)
                    Text("كيفية الاستخدام:", style = MaterialTheme.typography.labelLarge, color = DeepRose)
                    Text(howToUse, style = MaterialTheme.typography.bodySmall)
                    Text("ما الذي يُحفظ محلياً؟", style = MaterialTheme.typography.labelLarge, color = DeepRose)
                    Text(savedData, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("فهمت") }
            },
        )
    }
}
