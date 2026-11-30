package app.frequencia.tracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.frequencia.tracker.domain.ScheduleSlot
import app.frequencia.tracker.domain.Subject
import app.frequencia.tracker.ui.SectionHeader
import app.frequencia.tracker.ui.WEEKDAYS_IN_ORDER
import app.frequencia.tracker.ui.WEEKDAY_NAMES
import app.frequencia.tracker.ui.components.DateField
import app.frequencia.tracker.ui.components.TimeField
import app.frequencia.tracker.ui.theme.Spacing
import java.time.LocalDate
import java.time.LocalTime

/**
 * Editor de horário (CONF-04, AULA-03).
 *
 * "Vale a partir de" nunca oferece o passado. Uma vigência retroativa só afetaria aulas ainda sem
 * resposta naquele intervalo, deixando o dia meio reescrito por um motivo que a usuária não teria
 * como reconstruir depois. Aulas passadas aconteceram no horário antigo — é isso que o histórico
 * deve continuar dizendo.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SlotEditorSheet(
    slot: ScheduleSlot?,
    subjects: List<Subject>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (ScheduleSlot, LocalDate) -> Unit,
    onRemove: (String, LocalDate) -> Unit,
    /** Disciplina pré-selecionada ao criar, para o horário já nascer ligado a ela. */
    initialSubjectId: String? = null,
) {
    val isEditing = slot != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var dayOfWeek by remember { mutableStateOf(slot?.dayOfWeek ?: WEEKDAYS_IN_ORDER.first()) }
    var subjectId by remember {
        mutableStateOf(slot?.subjectId ?: initialSubjectId ?: subjects.first().id)
    }
    var startTime by remember { mutableStateOf(slot?.startTime ?: LocalTime.of(8, 0)) }
    var endTime by remember { mutableStateOf(slot?.endTime ?: LocalTime.of(9, 40)) }
    var effectiveFrom by remember { mutableStateOf(today) }
    var showErrors by remember { mutableStateOf(false) }
    var confirmingRemoval by remember { mutableStateOf(false) }

    val timeError = "O horário final deve ser depois do inicial."
        .takeIf { showErrors && !startTime.isBefore(endTime) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md)
                .padding(bottom = Spacing.xl)
                .navigationBarsPadding(),
        ) {
            SectionHeader(if (isEditing) "Editar horário" else "Adicionar horário")

            FieldLabel("Dia da semana")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                WEEKDAYS_IN_ORDER.forEach { day ->
                    val selected = day == dayOfWeek
                    FilterChip(
                        selected = selected,
                        onClick = { dayOfWeek = day },
                        label = { Text(WEEKDAY_NAMES.getValue(day)) },
                        modifier = Modifier
                            .heightIn(min = Spacing.touchTarget)
                            .semantics {
                                stateDescription = if (selected) "Selecionado" else "Não selecionado"
                            },
                    )
                }
            }

            Spacer(Modifier.height(Spacing.lg))
            FieldLabel("Disciplina")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                subjects.forEach { subject ->
                    val selected = subject.id == subjectId
                    FilterChip(
                        selected = selected,
                        onClick = { subjectId = subject.id },
                        label = { Text(subject.name) },
                        modifier = Modifier
                            .heightIn(min = Spacing.touchTarget)
                            .semantics {
                                stateDescription = if (selected) "Selecionado" else "Não selecionado"
                            },
                    )
                }
            }

            Spacer(Modifier.height(Spacing.lg))
            TimeField(
                label = "Horário inicial",
                value = startTime,
                onValueChange = { startTime = it },
            )
            Spacer(Modifier.height(Spacing.md))
            TimeField(
                label = "Horário final",
                value = endTime,
                onValueChange = { endTime = it },
                errorText = timeError,
            )

            Spacer(Modifier.height(Spacing.md))
            DateField(
                label = "Vale a partir de",
                value = effectiveFrom,
                onValueChange = { effectiveFrom = maxOf(it, today) },
                supportingText = "Só muda as aulas a partir desta data que você ainda não respondeu.",
            )

            Spacer(Modifier.height(Spacing.xl))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isEditing) {
                    TextButton(
                        onClick = { confirmingRemoval = true },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier.heightIn(min = Spacing.touchTarget),
                    ) { Text("Remover horário") }
                    Spacer(Modifier.weight(1f))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = Spacing.touchTarget),
                ) { Text("Cancelar") }
                Button(
                    onClick = {
                        showErrors = true
                        if (!startTime.isBefore(endTime)) return@Button
                        onSave(
                            ScheduleSlot(
                                id = slot?.id ?: java.util.UUID.randomUUID().toString(),
                                subjectId = subjectId,
                                dayOfWeek = dayOfWeek,
                                startTime = startTime,
                                endTime = endTime,
                                active = true,
                                effectiveFrom = effectiveFrom,
                            ),
                            effectiveFrom,
                        )
                    },
                    modifier = Modifier.heightIn(min = Spacing.touchTarget),
                ) { Text("Salvar") }
            }
        }
    }

    if (confirmingRemoval && slot != null) {
        AlertDialog(
            onDismissRequest = { confirmingRemoval = false },
            title = { Text("Remover horário?") },
            text = {
                Text(
                    "As aulas futuras ainda sem resposta deste horário serão removidas. " +
                        "O histórico será mantido.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemove(slot.id, effectiveFrom)
                        confirmingRemoval = false
                    },
                ) { Text("Remover") }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRemoval = false }) { Text("Manter horário") }
            },
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = Spacing.sm),
    )
}
