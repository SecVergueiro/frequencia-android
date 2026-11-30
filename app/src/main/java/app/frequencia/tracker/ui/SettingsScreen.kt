package app.frequencia.tracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.frequencia.tracker.data.preferences.ThemeChoice
import app.frequencia.tracker.domain.ScheduleSlot
import app.frequencia.tracker.domain.Subject
import app.frequencia.tracker.domain.SubjectStatus
import app.frequencia.tracker.ui.components.DateField
import app.frequencia.tracker.ui.components.SemesterFields
import app.frequencia.tracker.ui.components.rememberSemesterFormController
import app.frequencia.tracker.ui.settings.AppearanceSection
import app.frequencia.tracker.ui.settings.ReminderSection
import app.frequencia.tracker.ui.settings.SettingsCard
import app.frequencia.tracker.ui.settings.SlotEditorSheet
import app.frequencia.tracker.ui.settings.SubjectEditorSheet
import app.frequencia.tracker.ui.theme.Spacing
import java.time.LocalDate
import java.time.LocalTime

/** Qual editor modal está aberto. Um por vez, sempre. */
private sealed interface OpenEditor {
    data class EditSubject(val subjectId: String) : OpenEditor
    data object NewSubject : OpenEditor
    data class EditSlot(val slotId: String) : OpenEditor
    /** [initialSubjectId] pré-seleciona a disciplina — usado ao encadear a partir de [NewSubject]. */
    data class NewSlot(val initialSubjectId: String? = null) : OpenEditor
}

/**
 * Aba Ajustes: tudo o que a usuária informou e pode ter errado, mais a aparência.
 *
 * Cada edição de grade passa pela transação de vigência do repositório, então nada aqui é capaz de
 * reescrever o histórico.
 */
@Composable
fun SettingsScreen(
    state: UiState.Ready,
    isSaving: Boolean,
    themeChoice: ThemeChoice,
    onThemeChange: (ThemeChoice) -> Unit,
    primaryReminderTime: LocalTime,
    secondaryReminderTime: LocalTime,
    onSaveReminderTimes: (LocalTime, LocalTime) -> Unit,
    onUpdateSemester: (LocalDate, LocalDate) -> Unit,
    onSetTrackingStart: (LocalDate) -> Unit,
    onSaveSubject: (Subject) -> Unit,
    onSaveSlot: (ScheduleSlot, LocalDate) -> Unit,
    onRemoveSlot: (String, LocalDate) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var editor by remember { mutableStateOf<OpenEditor?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                start = Spacing.md,
                end = Spacing.md,
                top = contentPadding.calculateTopPadding() + Spacing.md,
                bottom = contentPadding.calculateBottomPadding() + Spacing.xl,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        AppearanceSection(choice = themeChoice, onChoiceChange = onThemeChange)

        SettingsCard("Período do semestre") {
            SemesterSection(state, isSaving, onUpdateSemester)
        }

        SettingsCard("Começar a contar") {
            TrackingStartSection(state, isSaving, onSetTrackingStart)
        }

        SettingsCard("Lembretes") {
            ReminderSection(
                primaryTime = primaryReminderTime,
                secondaryTime = secondaryReminderTime,
                isSaving = isSaving,
                onSaveTimes = onSaveReminderTimes,
            )
        }

        SettingsCard("Disciplinas") {
            state.statuses.forEachIndexed { index, status ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SubjectRow(status) { editor = OpenEditor.EditSubject(status.subject.id) }
            }
            Spacer(Modifier.height(Spacing.sm))
            TextButton(
                onClick = { editor = OpenEditor.NewSubject },
                modifier = Modifier.heightIn(min = Spacing.touchTarget),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(Spacing.sm))
                Text("Adicionar disciplina")
            }
        }

        SettingsCard("Grade semanal") {
            if (state.slots.isEmpty()) {
                Text(
                    text = "Nenhum horário na grade. Adicione um para o aplicativo saber quando você tem aula.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val subjectNames = state.subjects.associate { it.id to it.name }
            WEEKDAYS_IN_ORDER.forEach { day ->
                val slots = state.slots.filter { it.dayOfWeek == day }.sortedBy { it.startTime }
                if (slots.isEmpty()) return@forEach
                Text(
                    text = WEEKDAY_NAMES.getValue(day),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = Spacing.md, bottom = Spacing.xs)
                        .semantics { heading() },
                )
                slots.forEach { slot ->
                    SlotRow(
                        slot = slot,
                        subjectName = subjectNames[slot.subjectId].orEmpty(),
                        dayName = WEEKDAY_NAMES.getValue(day),
                    ) { editor = OpenEditor.EditSlot(slot.id) }
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            TextButton(
                onClick = { editor = OpenEditor.NewSlot() },
                modifier = Modifier.heightIn(min = Spacing.touchTarget),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(Spacing.sm))
                Text("Adicionar horário")
            }
        }
    }

    when (val open = editor) {
        is OpenEditor.EditSubject -> state.statuses
            .firstOrNull { it.subject.id == open.subjectId }
            ?.let { status ->
                SubjectEditorSheet(
                    status = status,
                    onDismiss = { editor = null },
                    onSave = { onSaveSubject(it); editor = null },
                )
            }

        OpenEditor.NewSubject -> SubjectEditorSheet(
            status = null,
            onDismiss = { editor = null },
            onSave = { created ->
                onSaveSubject(created)
                // Ela cria uma disciplina nova quase sempre porque tem um horário novo para ela —
                // encadear os dois editores poupa a segunda ida ao menu de Ajustes.
                editor = OpenEditor.NewSlot(initialSubjectId = created.id)
            },
        )

        is OpenEditor.EditSlot -> state.slots
            .firstOrNull { it.id == open.slotId }
            ?.let { slot ->
                SlotEditorSheet(
                    slot = slot,
                    subjects = state.subjects,
                    today = state.today,
                    onDismiss = { editor = null },
                    onSave = { edited, from -> onSaveSlot(edited, from); editor = null },
                    onRemove = { id, from -> onRemoveSlot(id, from); editor = null },
                )
            }

        is OpenEditor.NewSlot -> SlotEditorSheet(
            slot = null,
            subjects = state.subjects,
            today = state.today,
            onDismiss = { editor = null },
            onSave = { created, from -> onSaveSlot(created, from); editor = null },
            onRemove = { _, _ -> },
            initialSubjectId = open.initialSubjectId,
        )

        null -> Unit
    }
}

@Composable
private fun SemesterSection(
    state: UiState.Ready,
    isSaving: Boolean,
    onUpdateSemester: (LocalDate, LocalDate) -> Unit,
) {
    val controller = rememberSemesterFormController(
        start = state.semester.startDate,
        end = state.semester.endDate,
    )
    val form = controller.state
    val isDirty = form.start != state.semester.startDate || form.end != state.semester.endDate

    SemesterFields(
        controller = controller,
        supportingText = "Encurtar o semestre apaga aulas futuras que você ainda não respondeu. " +
            "As já respondidas ficam.",
    )
    Spacer(Modifier.height(Spacing.md))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
    ) {
        if (isDirty) {
            TextButton(
                onClick = { controller.reset(state.semester.startDate, state.semester.endDate) },
                enabled = !isSaving,
                modifier = Modifier.heightIn(min = Spacing.touchTarget),
            ) { Text("Descartar") }
        }
        Button(
            onClick = { if (controller.validate()) onUpdateSemester(form.start, form.end) },
            enabled = isDirty && !isSaving,
            modifier = Modifier.heightIn(min = Spacing.touchTarget),
        ) { Text(if (isSaving) "Salvando…" else "Salvar semestre") }
    }
}

@Composable
private fun TrackingStartSection(
    state: UiState.Ready,
    isSaving: Boolean,
    onSetTrackingStart: (LocalDate) -> Unit,
) {
    var candidate by remember(state.semester.trackingStart) {
        mutableStateOf(state.semester.trackingStart)
    }
    val isDirty = candidate != state.semester.trackingStart
    val answeredBefore = state.answeredBefore(candidate)

    DateField(
        label = "Contar aulas a partir de",
        value = candidate,
        onValueChange = { candidate = it },
        supportingText = "Aulas antes desta data não entram na conta.",
    )
    if (answeredBefore > 0) {
        Spacer(Modifier.height(Spacing.sm))
        Text(
            // Esconder isto produziria um total que ela não consegue explicar olhando o histórico.
            text = "$answeredBefore ${if (answeredBefore == 1) "aula já respondida" else "aulas já respondidas"} " +
                "antes desta data continuam contando.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(Spacing.md))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
    ) {
        Button(
            onClick = { onSetTrackingStart(candidate) },
            enabled = isDirty && !isSaving,
            modifier = Modifier.heightIn(min = Spacing.touchTarget),
        ) { Text("Salvar início") }
    }
}

@Composable
private fun SubjectRow(status: SubjectStatus, onClick: () -> Unit) {
    val subject = status.subject
    val summary = "Limite ${subject.absenceLimit} faltas · cada aula vale ${subject.absenceUnits} · " +
        "${subject.initialAbsenceBalance} antes do app"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = Spacing.touchTarget)
            .padding(vertical = Spacing.sm)
            .testTag("subject-${subject.id}")
            .semantics(mergeDescendants = true) {
                contentDescription = "${subject.name}. $summary. Toque para editar a disciplina."
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = subject.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Filled.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SlotRow(
    slot: ScheduleSlot,
    subjectName: String,
    dayName: String,
    onClick: () -> Unit,
) {
    val time = "${slot.startTime.formatted()} – ${slot.endTime.formatted()}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = Spacing.touchTarget)
            .padding(vertical = Spacing.sm)
            .testTag("slot-${slot.id}")
            .semantics(mergeDescendants = true) {
                contentDescription = "$dayName, $time, $subjectName. Toque para editar o horário."
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(
            text = time,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp),
        )
        Text(
            text = subjectName,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Filled.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
