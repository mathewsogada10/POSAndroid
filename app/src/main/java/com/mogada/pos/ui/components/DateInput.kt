package com.mogada.pos.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.time.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateInput(label: String, value: LocalDate, enabled: Boolean, onChange: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = enabled) { Text("$label: $value") }
    if (open) {
        val selection =
            rememberDatePickerState(
                initialSelectedDateMillis =
                    value.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        selection.selectedDateMillis?.let {
                            onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        open = false
                    },
                    enabled = selection.selectedDateMillis != null,
                ) {
                    Text("Choose date")
                }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = selection)
        }
    }
}
