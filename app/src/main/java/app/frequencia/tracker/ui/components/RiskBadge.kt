package app.frequencia.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.frequencia.tracker.domain.RiskLevel
import app.frequencia.tracker.ui.theme.Spacing
import app.frequencia.tracker.ui.theme.riskColorsFor

/** Rótulo textual de cada nível. A cor reforça, mas nunca carrega sozinha a informação. */
fun RiskLevel.label(): String = when (this) {
    RiskLevel.SAFE -> "Tranquilo"
    RiskLevel.WARNING -> "Atenção"
    RiskLevel.AT_LIMIT -> "No limite"
    RiskLevel.OVER_LIMIT -> "Acima do limite"
}

private fun RiskLevel.symbol(): String = when (this) {
    RiskLevel.SAFE -> "✓"
    RiskLevel.WARNING -> "!"
    RiskLevel.AT_LIMIT -> "!"
    RiskLevel.OVER_LIMIT -> "×"
}

@Composable
fun RiskBadge(level: RiskLevel, modifier: Modifier = Modifier) {
    val (background, foreground) = riskColorsFor(level)

    Row(
        modifier = modifier
            .background(background, RoundedCornerShape(8.dp))
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
            // O texto do selo já é anunciado pela descrição do cartão inteiro; repeti-lo faria o
            // TalkBack ler a mesma informação duas vezes.
            .clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            text = level.symbol(),
            style = MaterialTheme.typography.labelLarge,
            color = foreground,
        )
        Text(
            text = level.label(),
            style = MaterialTheme.typography.labelLarge,
            color = foreground,
        )
    }
}
