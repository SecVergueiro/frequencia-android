package app.frequencia.tracker.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.frequencia.tracker.ui.components.TimeField
import app.frequencia.tracker.ui.theme.Spacing
import java.time.LocalTime

/**
 * Horários dos lembretes e o que o Android exige para eles chegarem de verdade (CONF-06, LEMB-02).
 *
 * Permissão de notificação e isenção de bateria são lidas de novo a cada `ON_RESUME`: as duas só
 * mudam quando a usuária volta de uma tela do sistema — o diálogo de permissão ou Ajustes do
 * Android — e não há outro jeito de saber que voltou além de escutar o ciclo de vida.
 */
@Composable
fun ReminderSection(
    primaryTime: LocalTime,
    secondaryTime: LocalTime,
    isSaving: Boolean,
    onSaveTimes: (LocalTime, LocalTime) -> Unit,
) {
    var primary by remember(primaryTime) { mutableStateOf(primaryTime) }
    var secondary by remember(secondaryTime) { mutableStateOf(secondaryTime) }
    val isDirty = primary != primaryTime || secondary != secondaryTime

    TimeField(label = "Lembrete principal", value = primary, onValueChange = { primary = it })
    Spacer(Modifier.height(Spacing.md))
    TimeField(label = "Repetição", value = secondary, onValueChange = { secondary = it })
    Spacer(Modifier.height(Spacing.md))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
    ) {
        if (isDirty) {
            TextButton(
                onClick = { primary = primaryTime; secondary = secondaryTime },
                enabled = !isSaving,
                modifier = Modifier.heightIn(min = Spacing.touchTarget),
            ) { Text("Descartar") }
        }
        Button(
            onClick = { onSaveTimes(primary, secondary) },
            enabled = isDirty && !isSaving,
            modifier = Modifier.heightIn(min = Spacing.touchTarget),
        ) { Text(if (isSaving) "Salvando…" else "Salvar horários") }
    }

    Spacer(Modifier.height(Spacing.lg))
    NotificationPermissionRow()
    Spacer(Modifier.height(Spacing.md))
    BatteryOptimizationRow()
}

@Composable
private fun StatusRow(title: String, status: String, actionLabel: String?, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Com peso: o botão de ação pede sua largura natural primeiro, e o texto — que varia de
        // tamanho conforme o status — quebra dentro do que sobra. Sem isso, o Row famintava o botão
        // e "Permitir" quebrava letra a letra.
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionLabel != null) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = Spacing.touchTarget)) {
                Text(actionLabel)
            }
        }
    }
}

/**
 * Reexecuta [check] sempre que a Activity volta ao primeiro plano.
 *
 * Devolve o [MutableState] em si, não só o valor: quem chama também precisa escrever nele — o
 * retorno de um pedido de permissão, por exemplo — sem esperar o próximo `ON_RESUME` para refletir.
 */
@Composable
private fun rememberResumableState(check: () -> Boolean): MutableState<Boolean> {
    val state = remember { mutableStateOf(check()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.value = check()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return state
}

@Composable
private fun NotificationPermissionRow() {
    val context = LocalContext.current

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        StatusRow(
            title = "Permissão de notificações",
            status = "Liberada automaticamente neste Android.",
            actionLabel = null,
            onAction = {},
        )
        return
    }

    var granted by rememberResumableState {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { result -> granted = result }

    StatusRow(
        title = "Permissão de notificações",
        status = if (granted) "Permitida." else "Não permitida — os lembretes não vão aparecer.",
        actionLabel = "Permitir".takeIf { !granted },
        onAction = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },
    )
}

// O lint de "BatteryLife" existe para a política da Play Store, que este aplicativo não usa: ele é
// distribuído como APK direto para uma única usuária (ver PROJECT.md), exatamente o caso de uso
// pessoal que a própria documentação do Android cita como legítimo para este pedido.
@SuppressLint("BatteryLife")
@Composable
private fun BatteryOptimizationRow() {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {}

    val ignoring by rememberResumableState {
        val powerManager = context.getSystemService(PowerManager::class.java)
        powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    }

    StatusRow(
        title = "Otimização de bateria",
        status = if (ignoring) {
            "Desativada para este app — o lembrete sobrevive a longos períodos sem abrir o app."
        } else {
            "Ativada — o Android pode suspender o app e atrasar o lembrete."
        },
        actionLabel = "Desativar".takeIf { !ignoring },
        onAction = {
            launcher.launch(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    "package:${context.packageName}".toUri(),
                ),
            )
        },
    )
}
