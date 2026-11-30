package app.frequencia.tracker.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.frequencia.tracker.ui.SectionHeader
import app.frequencia.tracker.ui.theme.Spacing

/**
 * Uma seção de configuração: título fora, conteúdo dentro de um cartão.
 *
 * A tela tinha cinco assuntos diferentes empilhados como texto corrido, sem nada indicando onde um
 * terminava e o outro começava. O cartão faz esse trabalho sem acrescentar nenhum controle novo.
 */
@Composable
fun SettingsCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(title)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.md),
                content = content,
            )
        }
    }
}
