@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.myfinancetracker.util.DateUtil

/**
 * Read-only date with a picker behind a button. [onDateChange] receives local midnight of the
 * chosen day. Pass [onClear] for optional dates.
 */
@Composable
fun DateField(
    label: String,
    dateMillis: Long?,
    onDateChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null
) {
    var showPicker by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = dateMillis?.let(DateUtil::formatDate) ?: "Not set",
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            Row {
                if (onClear != null && dateMillis != null) {
                    TextButton(onClick = onClear) { Text("Clear") }
                }
                TextButton(onClick = { showPicker = true }) { Text(if (dateMillis == null) "Set" else "Change") }
            }
        },
        modifier = modifier.fillMaxWidth()
    )

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = DateUtil.toPickerMillis(dateMillis ?: DateUtil.now())
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDateChange(DateUtil.fromPickerMillis(it)) }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}
