package app.frequencia.tracker.ui

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BRAZIL = Locale.forLanguageTag("pt-BR")

private val dayMonthFormatter = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", BRAZIL)
private val fullDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", BRAZIL)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", BRAZIL)

fun LocalTime.formatted(): String = format(timeFormatter)

fun LocalDate.formattedFull(): String = format(fullDateFormatter)

/**
 * Rótulo de um dia relativo a hoje.
 *
 * "Ontem" é o caso mais frequente — o lembrete da Fase 3 chega na manhã seguinte às aulas — então
 * vale mais do que uma data absoluta que a usuária teria de traduzir mentalmente.
 */
fun LocalDate.dayLabel(today: LocalDate): String = when (this) {
    today -> "Hoje"
    today.minusDays(1) -> "Ontem"
    else -> format(dayMonthFormatter).replaceFirstChar { it.uppercase(BRAZIL) }
}

/** Rótulo completo: "Ontem · qua, 13 de ago". */
fun LocalDate.dayLabelWithDate(today: LocalDate): String {
    val relative = dayLabel(today)
    val absolute = format(dayMonthFormatter)
    return if (relative == absolute.replaceFirstChar { it.uppercase(BRAZIL) }) {
        relative
    } else {
        "$relative · $absolute"
    }
}

/** Concordância de número sem parênteses feios: "1 aula" / "3 aulas". */
fun pluralClasses(count: Int): String = if (count == 1) "1 aula" else "$count aulas"

fun pluralAbsences(count: Int): String = if (count == 1) "1 falta" else "$count faltas"

/** Percentual sem casa decimal: a usuária pensa em "92%", não em "91,7%". */
fun Double.asPercent(): String = "${Math.round(this)}%"
