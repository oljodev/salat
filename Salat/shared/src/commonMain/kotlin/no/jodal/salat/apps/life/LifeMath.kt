package no.jodal.salat.apps.life

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.until

/** Alderen Life teller ned til. */
const val LifeYears = 80

enum class LifeUnit(val title: String, val one: String, val many: String, val dateUnit: DateTimeUnit.DateBased) {
    Days("Days", "day", "days", DateTimeUnit.DAY),
    Weeks("Weeks", "week", "weeks", DateTimeUnit.WEEK),
    Months("Months", "month", "months", DateTimeUnit.MONTH),
    Years("Years", "year", "years", DateTimeUnit.YEAR),
}

/**
 * Livet delt i [total] ruter. [lived] er hele enheter som er gått, og [left] hele enheter som er igjen
 * til 80-årsdagen. Er man midt i en uke, måned eller et år, telles den i ingen av dem.
 */
data class LifeSpan(val total: Int, val lived: Int, val left: Int) {
    val fractionLived: Float get() = lived.toFloat() / total
}

fun lifeSpan(birth: LocalDate, today: LocalDate, unit: LifeUnit): LifeSpan {
    val end = birth.plus(LifeYears, DateTimeUnit.YEAR)
    val total = birth.until(end, unit.dateUnit).toInt()
    return LifeSpan(
        total = total,
        lived = birth.until(today, unit.dateUnit).toInt().coerceIn(0, total),
        left = today.until(end, unit.dateUnit).toInt().coerceIn(0, total),
    )
}

/** 29220 blir «29 220». */
fun grouped(number: Int): String = grouped(number.toLong())

fun grouped(number: Long): String = number.toString().reversed().chunked(3).joinToString("\u00A0").reversed()
