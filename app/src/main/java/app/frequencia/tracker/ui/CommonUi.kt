package app.frequencia.tracker.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.frequencia.tracker.ui.theme.Spacing
import java.time.DayOfWeek

/** Nomes dos dias em português. Sábado e domingo existem porque a grade é editável. */
val WEEKDAY_NAMES: Map<DayOfWeek, String> = mapOf(
    DayOfWeek.MONDAY to "Segunda",
    DayOfWeek.TUESDAY to "Terça",
    DayOfWeek.WEDNESDAY to "Quarta",
    DayOfWeek.THURSDAY to "Quinta",
    DayOfWeek.FRIDAY to "Sexta",
    DayOfWeek.SATURDAY to "Sábado",
    DayOfWeek.SUNDAY to "Domingo",
)

/** Dias na ordem em que a semana letiva aparece na tela. */
val WEEKDAYS_IN_ORDER: List<DayOfWeek> = DayOfWeek.entries.sortedBy { it.value }

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier
            .padding(bottom = Spacing.md)
            .semantics { heading() },
    )
}
