package no.jodal.salat.apps.life

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import no.jodal.salat.FakeBridge

class MilestonesTest {
    private val birth = LocalDate(2000, 6, 15)
    private val off = LifeSettings(false, false, false, false, false, false, false)

    private fun first(settings: LifeSettings, now: String) = lifeNotices(birth, settings, LocalDateTime.parse(now)).first()

    @Test
    fun birthdayComesAtNine() {
        val notice = first(off.copy(birthday = true), "2030-06-01T12:00")
        assertEquals("2030-06-15T09:00", notice.at)
        assertEquals("You turn 30 today. Enjoy your day.", notice.body)
    }

    @Test
    fun aNoticeAlreadyPastTodayIsSkipped() {
        assertEquals("2031-06-15T09:00", first(off.copy(birthday = true), "2030-06-15T09:00").at)
    }

    @Test
    fun aThousandthDayIsNotAlsoAHundredthDay() {
        val day = birth.plus(10_000, DateTimeUnit.DAY)
        val settings = off.copy(hundredDays = true, thousandDays = true)
        val notices = lifeNotices(birth, settings, LocalDateTime.parse("${day}T00:00")).filter { it.at.startsWith("$day") }
        assertEquals(listOf("10\u00A0000 days! 🏆"), notices.map { it.title })
    }

    @Test
    fun yearProgressCountsTheCalendarYear() {
        val notice = first(off.copy(yearProgress = true), "2027-01-01T12:00")
        assertEquals("2027 is 10% done", notice.title)
        assertEquals("2027-02-07T09:00", notice.at)
    }

    @Test
    fun nothingWhenAllIsOffAndNeverTooMany() {
        val now = LocalDateTime.parse("2027-01-01T12:00")
        assertTrue(lifeNotices(birth, off, now).isEmpty())
        assertEquals(MaxLifeNotices, lifeNotices(birth, LifeSettings(), now).size)
    }

    @Test
    fun upcomingAndRemaining() {
        val today = LocalDate(2030, 6, 15)
        val next = upcoming(birth, today)
        assertEquals(Upcoming("Your 30th birthday", today), next.first())
        assertTrue(next.drop(1).all { it.date > today })
        assertEquals(50, remaining(birth, today).birthdays)
        assertEquals(50, remaining(birth, today).christmases)
    }

    @Test
    fun savingSchedulesAndGivesTheWidgetsTheDate() {
        LifeStore.saveBirthDate(FakeBridge, birth)
        assertEquals("""{"birth":"2000-06-15"}""", FakeBridge.widgetData["life"])
        assertTrue("\"at\"" in FakeBridge.lifeNotices.orEmpty())
    }
}
