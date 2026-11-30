package app.frequencia.tracker.notifications

import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [ReminderScheduler.millisUntilNextOccurrence] é a única parte agendável testável sem um
 * dispositivo: o resto é WorkManager real, que só se prova no aparelho (ver STATE.md).
 */
class ReminderSchedulerTest {

    private val zone = ZoneOffset.UTC

    @Test
    fun `alvo ainda hoje conta a partir de agora`() {
        val now = ZonedDateTime.of(2026, 8, 3, 6, 0, 0, 0, zone)
        val target = LocalTime.of(8, 0)

        val millis = ReminderScheduler.millisUntilNextOccurrence(target, now)

        assertEquals(TimeUnit.HOURS.toMillis(2), millis)
    }

    @Test
    fun `alvo ja passado hoje vira amanha`() {
        val now = ZonedDateTime.of(2026, 8, 3, 21, 0, 0, 0, zone)
        val target = LocalTime.of(8, 0)

        val millis = ReminderScheduler.millisUntilNextOccurrence(target, now)

        // 3 horas até meia-noite + 8 horas até as 08:00 de amanhã.
        assertEquals(TimeUnit.HOURS.toMillis(11), millis)
    }

    @Test
    fun `o proprio instante do alvo conta como ja passado`() {
        // Nunca dispara duas vezes seguidas no mesmo segundo: "agora" nunca é "ainda por vir".
        val now = ZonedDateTime.of(2026, 8, 3, 8, 0, 0, 0, zone)
        val target = LocalTime.of(8, 0)

        val millis = ReminderScheduler.millisUntilNextOccurrence(target, now)

        assertEquals(TimeUnit.HOURS.toMillis(24), millis)
    }
}
