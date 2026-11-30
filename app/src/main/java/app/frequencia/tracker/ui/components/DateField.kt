package app.frequencia.tracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import app.frequencia.tracker.ui.formattedFull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Campo de data somente leitura que abre o seletor Material 3 ao toque.
 *
 * A conversão usa UTC nos dois sentidos de propósito. O seletor do Material trabalha em epoch
 * millis; interpretá-los no fuso local deslocaria a data em um dia para quem está a oeste de
 * Greenwich — exatamente o caso do Brasil.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    value: LocalDate,
    onValueChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    errorText: String? = null,
) {
    var showPicker by remember { mutableStateOf(false) }
    val text = value.formattedFull()
    val description = buildString {
        append(label)
        append(", ")
        append(text)
        errorText?.let { append(". "); append(it) }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        // O campo fica desabilitado para que o teclado nunca abra; as cores desabilitadas são
        // sobrescritas para que ele continue parecendo — e contrastando como — um campo ativo.
        OutlinedTextField(
            value = text,
            onValueChange = {},
            enabled = false,
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            isError = errorText != null,
            supportingText = (errorText ?: supportingText)?.let { { Text(it) } },
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(onClickLabel = "Escolher data") { showPicker = true }
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                },
        )
    }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = value.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            onValueChange(
                                Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate(),
                            )
                        }
                        showPicker = false
                    },
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancelar") }
            },
        ) {
            DatePicker(state = state)
        }
    }
}
