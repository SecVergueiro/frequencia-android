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
import app.frequencia.tracker.ui.components.AnswerButtons
import app.frequencia.tracker.ui.components.OverLimitGuard
import app.frequencia.tracker.ui.components.CatMascot
import app.frequencia.tracker.ui.components.CatMood
import app.frequencia.tracker.ui.theme.Spacing

/**
 * Aba Responder: o que exige uma ação da usuária hoje.
 *
 * É o destino do lembrete da Fase 3. A notificação não vai carregar a lista de aulas dentro dela —
 * vai apenas abrir esta aba, que relê as pendências atuais (LEMB-03).
 */
@Composable
fun PendingScreen(
    state: UiState.Ready,
    onAnswer: (ClassOccurrence, Attendance?) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    OverLimitGuard(state.statuses, onAnswer) { requestAnswer ->
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Spacing.md,
                end = Spacing.md,
                top = contentPadding.calculateTopPadding() + Spacing.md,
                bottom = contentPadding.calculateBottomPadding() + Spacing.xl,
            ),
        ) {
            if (state.pending.isEmpty()) {
                item("empty") { AllAnsweredState(modifier = Modifier.animateItem()) }
            }

            state.pending.forEach { day ->
                item(key = "day-${day.date}") {
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = Spacing.md, bottom = Spacing.sm)
                            .semantics { heading() },
                    )
                }
                items(day.items, key = { it.id }) { occurrence ->
                    // Ao responder, a aula sai da lista e as de baixo sobem deslizando. Sem isto o
                    // cartão simplesmente sumia, e o toque parecia ter dado errado.
                    Column(modifier = Modifier.animateItem()) {
                        PendingCard(occurrence) { requestAnswer(occurrence, it) }
                        Spacer(Modifier.height(Spacing.sm))
                    }
                }
            }
        }
    }
}

@Composable
private fun AllAnsweredState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 64.dp, bottom = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // O gatinho ancora o estado vazio; sem ele a frase fica flutuando no meio de nada. E um
        // gato dormindo diz "não há nada para fazer" melhor do que qualquer texto.
        CatMascot(mood = CatMood.HAPPY, size = 132.dp)
        Spacer(Modifier.height(Spacing.md))
        Text(
            text = "Tudo respondido",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = "Nenhuma aula esperando resposta.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PendingCard(
    occurrence: ClassOccurrence,
    onAnswer: (Attendance?) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Text(
                text = occurrence.subjectName,
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = "${occurrence.startTime.formatted()} – ${occurrence.endTime.formatted()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.md))
            AnswerButtons(selected = occurrence.answer, onSelect = onAnswer)
        }
    }
}
