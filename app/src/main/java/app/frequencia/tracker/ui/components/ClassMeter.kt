package app.frequencia.tracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.frequencia.tracker.domain.RiskLevel
import app.frequencia.tracker.domain.SubjectStatus
import app.frequencia.tracker.ui.theme.Spacing
import app.frequencia.tracker.ui.theme.riskColorsFor

/**
 * Medidor segmentado: uma célula por aula que cabe no limite.
 *
 * Uma barra contínua mentiria sobre a granularidade. As faltas andam de duas em duas, então o que
 * existe de verdade são sete aulas inteiras — não um percentual que pode parar em qualquer ponto.
 * Sete caixinhas, duas acesas, cinco livres: a resposta sem precisar ler número nenhum.
 *
 * O medidor inteiro é invisível para o leitor de tela; a frase completa já é anunciada pelo cartão.
 */
@Composable
fun ClassMeter(
    status: SubjectStatus,
    modifier: Modifier = Modifier,
) {
    val accent = riskColorsFor(status.risk).second
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val usedColor by animateColorAsState(
        targetValue = if (status.risk == RiskLevel.SAFE) {
            MaterialTheme.colorScheme.primary
        } else {
            accent
        },
        animationSpec = tween(220),
        label = "meterColor",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        repeat(status.classSlots.coerceAtLeast(1)) { index ->
            val isUsed = index < status.classSlotsUsed
            // Cada célula preenche em sequência; a animação torna visível qual acabou de acender.
            val fill by animateFloatAsState(
                targetValue = if (isUsed) 1f else 0f,
                animationSpec = tween(durationMillis = 220, delayMillis = index * 40),
                label = "meterCell$index",
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .background(emptyColor, RoundedCornerShape(3.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .alpha(fill)
                        .background(usedColor, RoundedCornerShape(3.dp)),
                ) {}
            }
        }
    }
}
