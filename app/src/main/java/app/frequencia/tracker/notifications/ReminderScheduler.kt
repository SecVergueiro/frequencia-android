package app.frequencia.tracker.notifications

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Agenda os dois lembretes diários (CONF-06, LEMB-01) como uma cadeia de trabalhos únicos.
 *
 * Um [androidx.work.PeriodicWorkRequest] de 24h não deixa reagir a um horário configurável nem a
 * mudanças de fuso: o intervalo é fixo desde o primeiro disparo. Em vez disso, cada execução de
 * [ReminderWorker] recalcula o próximo horário-alvo e reagenda a si mesma (ver
 * [millisUntilNextOccurrence]), o que também absorve mudanças de horário de verão e de fuso sem
 * nenhum código extra: o alvo é sempre "a próxima vez que o relógio de parede mostrar HH:mm", nunca
 * "daqui a 24 horas".
 *
 * `enqueueUniqueWork` com nome fixo garante um único trabalho pendente por lembrete — reabrir o
 * aplicativo nunca duplica a fila (LEMB-03).
 */
object ReminderScheduler {

    const val WORK_PRIMARY = "reminder_primary"
    const val WORK_REPEAT = "reminder_repeat"

    /** Agenda os dois lembretes. [replace] força o novo horário a valer imediatamente. */
    fun scheduleDaily(
        context: Context,
        primaryTime: LocalTime,
        repeatTime: LocalTime,
        replace: Boolean,
    ) {
        enqueue(context, WORK_PRIMARY, ReminderWorker.KIND_PRIMARY, primaryTime, replace)
        enqueue(context, WORK_REPEAT, ReminderWorker.KIND_REPEAT, repeatTime, replace)
    }

    /** Reagenda um único lembrete para amanhã no mesmo horário — chamado pelo próprio worker ao terminar. */
    fun rescheduleTomorrow(context: Context, kind: String, time: LocalTime) {
        val workName = if (kind == ReminderWorker.KIND_PRIMARY) WORK_PRIMARY else WORK_REPEAT
        enqueue(context, workName, kind, time, replace = true)
    }

    private fun enqueue(
        context: Context,
        workName: String,
        kind: String,
        time: LocalTime,
        replace: Boolean,
    ) {
        val delayMillis = millisUntilNextOccurrence(time)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_KIND to kind))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName,
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    /**
     * Milissegundos até a próxima vez que o relógio de parede marcar [target].
     *
     * Recalculado a partir de "agora" em vez de somado a um disparo anterior, para que um ajuste de
     * fuso ou horário de verão nunca acumule deriva: cada chamada pergunta de novo "que horas são
     * agora" e "quando é a próxima ocorrência de HH:mm daqui".
     */
    fun millisUntilNextOccurrence(target: LocalTime, now: ZonedDateTime = ZonedDateTime.now()): Long {
        var next = now.toLocalDate().atTime(target).atZone(now.zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }
}
