package app.frequencia.tracker.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.frequencia.tracker.MainActivity
import app.frequencia.tracker.R
import app.frequencia.tracker.domain.ClassOccurrence
import app.frequencia.tracker.ui.pluralClasses

/**
 * Canal e conteúdo da notificação agrupada (LEMB-03).
 *
 * Um único ID por lembrete — [PRIMARY_NOTIFICATION_ID] e [REPEAT_NOTIFICATION_ID] — é o que garante
 * "no máximo uma notificação": postar de novo com o mesmo ID atualiza a existente em vez de
 * empilhar uma segunda. Isso vale mesmo quando o dia muda sem que a anterior tenha sido tocada.
 */
object ReminderNotifier {

    const val CHANNEL_ID = "lembretes"
    const val PRIMARY_NOTIFICATION_ID = 100
    const val REPEAT_NOTIFICATION_ID = 101

    // Sem checagem de versão: o canal existe desde a API 26, e o minSdk do aplicativo já é 26.
    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Lembretes de aulas",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Avisa quando há aulas sem resposta."
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /**
     * Mostra a notificação agrupada, se houver permissão.
     *
     * A verificação de permissão fica aqui, não em quem chama: sem ela em runtime (Android 13+, com
     * a usuária tendo negado), `notify` lançaria `SecurityException` em vez de simplesmente não
     * notificar (LEMB-02) — o app continua funcionando, só o lembrete não aparece.
     */
    // hasPermission já cobre a checagem em runtime; o lint não segue essa indireção entre métodos.
    @SuppressLint("MissingPermission")
    fun notify(context: Context, notificationId: Int, pending: List<ClassOccurrence>) {
        if (pending.isEmpty()) return
        if (!hasPermission(context) || !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return
        }

        val bySubject = pending.groupBy { it.subjectName }
        val summary = if (bySubject.size == 1) {
            "${bySubject.keys.first()}: ${pluralClasses(pending.size)} sem resposta"
        } else {
            "${pluralClasses(pending.size)} sem resposta em ${bySubject.size} disciplinas"
        }
        val detail = bySubject.entries.joinToString("\n") { (name, list) ->
            "$name: ${pluralClasses(list.size)}"
        }

        val openApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openApp,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle("Frequência")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    /** Antes do Android 13 (API 33) postar notificação nunca pediu permissão em runtime. */
    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
}
