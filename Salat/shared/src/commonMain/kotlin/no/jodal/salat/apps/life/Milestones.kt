package no.jodal.salat.apps.life

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

/** Et varsel fra Life på et klokkeslett, i telefonens tidssone. */
@Serializable
data class LifeNotice(val title: String, val body: String, val at: String)

/** Så mange varsler planlegges. iOS tillater 64 per app, og resten av Salat trenger også noen. */
const val MaxLifeNotices = 14

/** Varslene kommer klokka ni om morgenen. */
private val NoticeTime = LocalTime(9, 0)

/** Langt nok til at neste bursdag alltid er med. */
private const val LookAheadDays = 400

/** Antall dager fra fødsel til 80-årsdagen. */
fun totalDays(birth: LocalDate): Int = birth.daysUntil(birth.plus(LifeYears, DateTimeUnit.YEAR))

/** Alderen man fyller på [date], eller `null` hvis det ikke er bursdag. */
fun ageTurnedOn(birth: LocalDate, date: LocalDate): Int? {
    val age = date.year - birth.year
    return age.takeIf { it > 0 && birth.plus(it, DateTimeUnit.YEAR) == date }
}

/** Antall måneder man fyller på [date], eller `null` hvis det ikke er en månedsdag. */
private fun monthsTurnedOn(birth: LocalDate, date: LocalDate): Int? {
    val months = (date.year - birth.year) * 12 + date.month.ordinal - birth.month.ordinal
    return months.takeIf { it > 0 && birth.plus(it, DateTimeUnit.MONTH) == date }
}

/** De neste [MaxLifeNotices] varslene etter [now]. */
fun lifeNotices(birth: LocalDate, settings: LifeSettings, now: LocalDateTime): List<LifeNotice> =
    (0..LookAheadDays).asSequence()
        .map { now.date.plus(it, DateTimeUnit.DAY) }
        .filter { LocalDateTime(it, NoticeTime) > now }
        .flatMap { noticesOn(birth, settings, it) }
        .take(MaxLifeNotices)
        .toList()

private fun noticesOn(birth: LocalDate, settings: LifeSettings, date: LocalDate): List<LifeNotice> {
    val notices = mutableListOf<LifeNotice>()
    fun add(title: String, body: String) {
        notices += LifeNotice(title, body, LocalDateTime(date, NoticeTime).toString())
    }

    val days = birth.daysUntil(date)
    val total = totalDays(birth)
    val age = ageTurnedOn(birth, date)

    if (days > 0) {
        if (settings.birthday && age != null) add("Happy birthday! 🎉", "You turn $age today. Enjoy your day.")

        val thousand = settings.thousandDays && days % 1000 == 0
        if (thousand) add("${grouped(days)} days! 🏆", "Today you have been alive for ${grouped(days)} days.")
        if (!thousand && settings.hundredDays && days % 100 == 0) {
            add("${grouped(days)} days", "Today you have been alive for ${grouped(days)} days.")
        }

        // Bursdagen er også en månedsdag, så den trenger ikke to varsler.
        val months = monthsTurnedOn(birth, date)
        if (settings.months && months != null && !(settings.birthday && age != null)) {
            add("Another month has passed", "You have now lived ${grouped(months)} months.")
        }
        if (settings.weeks && days % 7 == 0) add("Another week", "You have now lived ${grouped(days / 7)} weeks.")

        val permille = days * 1000L / total
        if (settings.tenthPercent && days <= total && permille > (days - 1) * 1000L / total) {
            add("0.1% more", "You have now lived ${permille / 10}.${permille % 10}% of your life.")
        }
    }

    if (settings.yearProgress) {
        val start = LocalDate(date.year, 1, 1)
        val length = start.daysUntil(start.plus(1, DateTimeUnit.YEAR))
        val passed = start.daysUntil(date)
        val step = passed * 100 / length / 10
        if (passed > 0 && step > (passed - 1) * 100 / length / 10 && step in 1..9) {
            add("${date.year} is ${step * 10}% done", "${length - passed} days left of the year.")
        }
    }
    return notices
}
