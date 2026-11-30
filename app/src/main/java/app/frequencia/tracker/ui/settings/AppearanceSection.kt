package app.frequencia.tracker.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.frequencia.tracker.data.preferences.ThemeChoice
import app.frequencia.tracker.ui.theme.Spacing

private fun ThemeChoice.label(): String = when (this) {
    ThemeChoice.SYSTEM -> "Sistema"
    ThemeChoice.LIGHT -> "Claro"
    ThemeChoice.DARK -> "Escuro"
}

/**
 * Escolha de tema.
 *
 * "Sistema" continua sendo o padrão: quem já configurou o Android para escurecer à noite não quer
 * refazer isso em cada aplicativo. As outras duas existem para quem quer o contrário do sistema —
 * e uma aula às 20:00 num quarto escuro é um bom motivo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSection(
    choice: ThemeChoice,
    onChoiceChange: (ThemeChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsCard(title = "Aparência", modifier = modifier) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val options = listOf(ThemeChoice.LIGHT, ThemeChoice.DARK, ThemeChoice.SYSTEM)
            options.forEachIndexed { index, option ->
                val selected = option == choice
                SegmentedButton(
                    selected = selected,
                    onClick = { onChoiceChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    modifier = Modifier
                        .heightIn(min = Spacing.touchTarget)
                        .testTag("theme-${option.name}")
                        .semantics {
                            stateDescription = if (selected) "Selecionado" else "Não selecionado"
                        },
                ) { Text(option.label()) }
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = "Sistema acompanha o tema do seu Android.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
