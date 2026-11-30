package app.frequencia.tracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.frequencia.tracker.domain.RiskLevel
import app.frequencia.tracker.domain.SubjectStatus
import app.frequencia.tracker.ui.components.ClassMeter
import app.frequencia.tracker.ui.components.RiskBadge
import app.frequencia.tracker.ui.components.label
import app.frequencia.tracker.ui.theme.Spacing

/** Texto da margem restante. Sempre acompanha o selo de risco, para que a cor nunca informe sozinha. */
internal fun SubjectStatus.marginText(): String = when {
    risk == RiskLevel.OVER_LIMIT ->
        "${-remaining} ${if (-remaining == 1) "falta" else "faltas"} acima do limite"
    classesCanStillMiss == 0 -> "Não pode faltar mais"
    else -> "Você ainda pode perder ${pluralClasses(classesCanStillMiss)}"
}

/**
 * Legenda do número em destaque.
 *
 * A unidade muda junto com o número: dentro do limite a conta é em aulas, que é como a usuária
 * pensa; ultrapassado o limite, o excedente só existe em faltas, porque foi uma falta — e não uma
 * aula inteira — que cruzou a linha.
 */
private fun SubjectStatus.heroCaption(): String = when {
    risk == RiskLevel.OVER_LIMIT ->
        if (-remaining == 1) "falta acima do limite" else "faltas acima do limite"
    classesCanStillMiss == 1 -> "aula que você ainda pode perder"
    else -> "aulas que você ainda pode perder"
}

private fun SubjectStatus.heroNumber(): Int =
    if (risk == RiskLevel.OVER_LIMIT) -remaining else classesCanStillMiss

/**
 * Aba Faltas: a resposta para "quantas aulas eu ainda posso perder".
 *
 * O número que responde a pergunta ocupa o maior tamanho do aplicativo. Antes ele era texto cinza
 * pequeno no canto direito da linha, enquanto o total de faltas — que é um detalhe da regra da
 * faculdade — tinha o mesmo peso. A hierarquia agora corresponde à pergunta real.
 */
@Composable
fun SubjectsScreen(
    state: UiState.Ready,
    onOpenSubject: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = Spacing.md,
            end = Spacing.md,
            top = contentPadding.calculateTopPadding() + Spacing.sm,
            bottom = contentPadding.calculateBottomPadding() + Spacing.xl,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        items(state.statuses, key = { it.subject.id }) { status ->
            SubjectCard(status) { onOpenSubject(status.subject.id) }
        }
    }
}

@Composable
private fun SubjectCard(status: SubjectStatus, onClick: () -> Unit) {
    val margin = status.marginText()

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = Modifier
            .fillMaxWidth()
            // Anunciado como uma frase única; ler seis fragmentos soltos seria pior.
            .semantics(mergeDescendants = true) {
                contentDescription = "${status.subject.name}. " +
                    "${status.totalAbsences} de ${status.limit} faltas. " +
                    "${status.attendanceRate.asPercent()} de frequência. " +
                    "${status.risk.label()}. $margin. Toque para ver o histórico."
                role = Role.Button
            },
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = status.subject.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Spacing.md))
            SubjectFigures(status)
        }
    }
}

/**
 * Número em destaque, selo de risco, medidor e total exato.
 *
 * Compartilhado entre o cartão da aba Faltas e o topo do histórico de uma disciplina: são a mesma
 * informação, e duas versões divergiriam na primeira mudança.
 */
@Composable
internal fun SubjectFigures(status: SubjectStatus, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${status.heroNumber()}",
                style = MaterialTheme.typography.displayMedium,
                color = if (status.risk == RiskLevel.OVER_LIMIT) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                text = status.heroCaption(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            RiskBadge(status.risk)
        }
        Spacer(Modifier.height(Spacing.md))
        ClassMeter(status)
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = "${status.totalAbsences} de ${status.limit} faltas · " +
                "${status.attendanceRate.asPercent()} de frequência",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
