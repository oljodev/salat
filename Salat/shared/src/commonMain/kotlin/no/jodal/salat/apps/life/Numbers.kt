package no.jodal.salat.apps.life

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.until

/** Noe som skjer på [date]. */
data class Upcoming(val title: String, val date: LocalDate)

/** Neste bursdag, i dag medregnet, og alderen man fyller da. */
fun nextBirthday(birth: LocalDate, today: LocalDate): Pair<LocalDate, Int> {
    var age = maxOf(today.year - birth.year, 1)
    while (birth.plus(age, DateTimeUnit.YEAR) < today) age++
    return birth.plus(age, DateTimeUnit.YEAR) to age
}

/** Det neste som skjer etter [today], det nærmeste først. */
fun upcoming(birth: LocalDate, today: LocalDate): List<Upcoming> {
    val days = birth.daysUntil(today)
    val total = totalDays(birth)
    fun after(day: Long) = birth.plus(day.toInt(), DateTimeUnit.DAY)
    fun nextMultiple(of: Int) = (days / of + 1) * of

    val result = mutableListOf<Upcoming>()
    val (birthday, age) = nextBirthday(birth, today)
    result += Upcoming("Your ${ordinal(age)} birthday", birthday)
    if (days < total) {
        // Første dag der andelen har passert neste hele prosent eller tidel.
        val percent = days * 100L / total + 1
        result += Upcoming("$percent% of your life", after((percent * total + 99) / 100))
        val permille = days * 1000L / total + 1
        // En hel prosent er også en tidel, så den vises bare én gang.
        if (permille % 10 != 0L) {
            result += Upcoming("${permille / 10}.${permille % 10}% of your life", after((permille * total + 999) / 1000))
        }
    }
    listOf(1000, 100).forEach { step ->
        val day = nextMultiple(step)
        result += Upcoming("Day ${grouped(day)}", after(day.toLong()))
    }
    val week = nextMultiple(7)
    result += Upcoming("Week ${grouped(week / 7)}", after(week.toLong()))
    var month = birth.until(today, DateTimeUnit.MONTH).toInt()
    while (birth.plus(month, DateTimeUnit.MONTH) <= today) month++
    result += Upcoming("Month ${grouped(month)}", birth.plus(month, DateTimeUnit.MONTH))
    return result.sortedBy { it.date }
}

/** Hvor mange ganger man har igjen av noe før 80-årsdagen. */
data class Remaining(val birthdays: Int, val weekends: Int, val summers: Int, val christmases: Int)

fun remaining(birth: LocalDate, today: LocalDate): Remaining {
    val end = birth.plus(LifeYears, DateTimeUnit.YEAR)
    fun yearly(month: Int, day: Int) =
        (today.year..end.year).count { val date = LocalDate(it, month, day); date >= today && date < end }
    val saturday = today.plus((DayOfWeek.SATURDAY.ordinal - today.dayOfWeek.ordinal + 7) % 7, DateTimeUnit.DAY)
    val (next, age) = nextBirthday(birth, today)
    // Bursdagen i dag er allerede her.
    val first = if (next == today) age + 1 else age
    return Remaining(
        birthdays = (LifeYears - first + 1).coerceAtLeast(0),
        weekends = if (saturday < end) (saturday.daysUntil(end) + 6) / 7 else 0,
        summers = yearly(6, 21),
        christmases = yearly(12, 24),
    )
}

/** 1 blir «1st», 22 blir «22nd», 13 blir «13th». */
fun ordinal(number: Int): String {
    val suffix = when {
        number % 100 in 11..13 -> "th"
        number % 10 == 1 -> "st"
        number % 10 == 2 -> "nd"
        number % 10 == 3 -> "rd"
        else -> "th"
    }
    return "$number$suffix"
}
