package app.frequencia.tracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.frequencia.tracker.domain.CanonicalAcademicDefaults
import app.frequencia.tracker.domain.ScheduleSlot
import app.frequencia.tracker.ui.components.SemesterFields
import app.frequencia.tracker.ui.components.rememberSemesterFormController
import app.frequencia.tracker.ui.components.CatMascot
import app.frequencia.tracker.ui.components.CatMood
import app.frequencia.tracker.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Primeiro uso: a usuária confirma o período e vê a grade que já vem carregada.
 *
 * Só duas datas são pedidas. Tudo o mais — disciplinas, horários, limite e peso das faltas — já está
 * preenchido a partir da grade conhecida, então não há formulário a preencher antes de usar o app.
 */
@Composable
fun SetupScreen(
    today: LocalDate,
    isSaving: Boolean,
    onStart: (LocalDate, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller = rememberSemesterFormController(start = today, end = today.plusMonths(5))
    val form = controller.state

    val slotsByDay = remember {
        CanonicalAcademicDefaults.slots
            .groupBy { it.dayOfWeek }
            .toSortedMap(compareBy { it.value })
    }
    val subjectNames = remember {
        CanonicalAcademicDefaults.subjects.associate { it.id to it.name }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = Spacing.md,
                end = Spacing.md,
                top = Spacing.lg,
                bottom = Spacing.xl,
            ),
        ) {
            item {
                CatMascot(mood = CatMood.AWAKE, size = 104.dp)
                Spacer(Modifier.height(Spacing.md))
                Text(
                    text = "Configurar semestre",
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = "Diga quando o semestre começa e termina. O resto já está pronto.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.lg))
            }

            item {
                SectionHeader("Período")
                SemesterFields(controller)
                Spacer(Modifier.height(Spacing.xl))
            }

            item {
                SectionHeader("Sua grade")
                Text(
                    text = "Já preenchida com suas cinco disciplinas. Cada aula perdida vale " +
                        "${CanonicalAcademicDefaults.DEFAULT_ABSENCE_UNITS} faltas, e o limite é " +
                        "${CanonicalAcademicDefaults.DEFAULT_ABSENCE_LIMIT} por disciplina.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.md))
            }

            slotsByDay.forEach { (day, slots) ->
                item(key = "day-${day.name}") {
                    Text(
                        text = WEEKDAY_NAMES.getValue(day),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .padding(top = Spacing.md, bottom = Spacing.xs)
                            .semantics { heading() },
                    )
                }
                items(slots, key = ScheduleSlot::id) { slot ->
                    SlotRow(
                        time = "${slot.startTime.formatted()} – ${slot.endTime.formatted()}",
                        subject = subjectNames.getValue(slot.subjectId),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
        ) {
            Button(
                onClick = {
                    if (controller.validate()) onStart(form.start, form.end)
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.md)
                    .navigationBarsPadding()
                    .imePadding()
                    .heightIn(min = 56.dp),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.width(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text("Salvando…")
                } else {
                    Text("Começar acompanhamento")
                }
            }
        }
    }
}

@Composable
private fun SlotRow(time: String, subject: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.touchTarget)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(
            text = time,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp),
        )
        // Nomes acadêmicos quebram em linhas; nunca são truncados com reticências.
        Text(
            text = subject,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}
