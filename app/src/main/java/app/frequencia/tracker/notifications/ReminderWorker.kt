package app.frequencia.tracker.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.frequencia.tracker.FrequenciaApplication
import kotlinx.coroutines.flow.first

/**
 * Dispara um dos dois lembretes diários e reagenda a si mesmo para amanhã (LEMB-01, LEMB-04).
 *
 * O mesmo worker serve aos dois horários, diferenciados por [KEY_KIND] em vez de duas classes quase
 * idênticas: a única diferença real entre "lembrete principal" e "repetição" é qual preferência de
 * horário e qual ID de notificação usar, e [ReminderNotifier] já absorve isso.
 *
 * A pendência considerada é sempre "o que já aconteceu e segue sem resposta", nunca só "ontem": se
 * a usuária ficar alguns dias sem abrir o aplicativo, o lembrete continua enxergando o acumulado
 * inteiro, em vez de perder o rastro do que ficou para trás de "ontem".
 */
class ReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_KIND) ?: KIND_PRIMARY
        val container = (applicationContext as FrequenciaApplication).container

        val today = container.academicRepository.today()
        val pending = container.academicRepository.observeOccurrences().first()
            .filter { it.isPending && it.date <= today }

        val notificationId = if (kind == KIND_PRIMARY) {
            ReminderNotifier.PRIMARY_NOTIFICATION_ID
        } else {
            ReminderNotifier.REPEAT_NOTIFICATION_ID
        }
        ReminderNotifier.notify(applicationContext, notificationId, pending)

        val nextTime = if (kind == KIND_PRIMARY) {
            container.preferencesRepository.primaryReminderTime.first()
        } else {
            container.preferencesRepository.secondaryReminderTime.first()
        }
        ReminderScheduler.rescheduleTomorrow(applicationContext, kind, nextTime)

        return Result.success()
    }

    companion object {
        const val KEY_KIND = "kind"
        const val KIND_PRIMARY = "primary"
        const val KIND_REPEAT = "repeat"
    }
}
