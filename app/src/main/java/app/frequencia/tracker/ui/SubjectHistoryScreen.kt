package app.frequencia.tracker.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.frequencia.tracker.domain.Attendance
import app.frequencia.tracker.domain.ClassOccurrence
import app.frequencia.tracker.domain.SubjectStatus
import app.frequencia.tracker.ui.components.AnswerButtons
import app.frequencia.tracker.ui.components.OverLimitGuard
import app.frequencia.tracker.ui.components.CatMascot
import app.frequencia.tracker.ui.components.CatMood
import app.frequencia.tracker.ui.theme.Spacing

/**
 * Histórico de uma disciplina, da aula mais recente para a mais antiga (FREQ-04).
 *
 * A correção usa exatamente os mesmos botões da aba Responder (FREQ-05): não existe uma segunda
 * maneira de mudar uma resposta, então não há dois caminhos que possam divergir.
 */
@Composable
fun SubjectHistoryScreen(
    status: SubjectStatus,
    days: List<DaySection>,
    statuses: List<SubjectStatus>,
    onAnswer: (ClassOccurrence, Attendance?) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    OverLimitGuard(statuses, onAnswer) { requestAnswer ->
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Spacing.md,
                end = Spacing.md,
                top = contentPadding.calculateTopPadding() + Spacing.md,
                bottom = contentPadding.calculateBottomPadding() + Spacing.xl,
            ),
        ) {
            item("summary") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SubjectFigures(status, modifier = Modifier.padding(Spacing.md))
                }
                Spacer(Modifier.height(Spacing.sm))
            }

            if (days.isEmpty()) {
                item("empty") { NoClassesYet() }
            }

            days.forEach { day ->
                item(key = "day-${day.date}") {
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = Spacing.lg, bottom = Spacing.sm)
                            .semantics { heading() },
                    )
                }
                items(day.items, key = { it.id }) { occurrence ->
                    HistoryRow(occurrence) { requestAnswer(occurrence, it) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun NoClassesYet() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CatMascot(mood = CatMood.ASLEEP, size = 108.dp)
        Spacer(Modifier.height(Spacing.md))
        Text(
            text = "Nenhuma aula ainda",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = "As aulas aparecem aqui conforme o semestre avança.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HistoryRow(
    occurrence: ClassOccurrence,
    onAnswer: (Attendance?) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = Spacing.md)) {
        Text(
            text = "${occurrence.startTime.formatted()} – ${occurrence.endTime.formatted()}" +
                if (occurrence.isPending) " · Sem resposta" else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
        AnswerButtons(selected = occurrence.answer, onSelect = onAnswer)
    }
}
