package com.mogada.pos.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun AppearanceDialog(darkTheme: Boolean, onThemeChange: (Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Appearance") },
        text = {
            Column(Modifier.selectableGroup()) {
                Text(
                    "Choose light or dark mode. Saved on this device for sign-in and every screen."
                )
                Spacer(Modifier.height(12.dp))
                for ((dark, label) in listOf(false to "Light mode", true to "Dark mode")) {
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(
                                selected = darkTheme == dark,
                                onClick = { onThemeChange(dark) },
                                role = Role.RadioButton,
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = darkTheme == dark, onClick = null)
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
