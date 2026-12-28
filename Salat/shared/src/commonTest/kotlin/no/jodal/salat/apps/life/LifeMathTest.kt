package no.jodal.salat.apps.life

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class LifeMathTest {
    private val birth = LocalDate(2000, 6, 15)

    @Test
    fun countsWholeUnits() {
        val today = LocalDate(2030, 12, 15)
        assertEquals(LifeSpan(80, 30, 49), lifeSpan(birth, today, LifeUnit.Years))
        assertEquals(LifeSpan(960, 366, 594), lifeSpan(birth, today, LifeUnit.Months))
        val days = lifeSpan(birth, today, LifeUnit.Days)
        assertEquals(29220, days.total)
        assertEquals(days.total, days.lived + days.left)
    }

    @Test
    fun startsFullAndNeverGoesNegative() {
        assertEquals(LifeSpan(80, 0, 80), lifeSpan(birth, birth, LifeUnit.Years))
        assertEquals(LifeSpan(80, 80, 0), lifeSpan(birth, LocalDate(2095, 1, 1), LifeUnit.Years))
    }

    @Test
    fun groupsThousands() {
        assertEquals("29\u00A0220", grouped(29220))
        assertEquals("80", grouped(80))
    }
}
