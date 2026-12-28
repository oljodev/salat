package no.jodal.salat.apps.life.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.until
import no.jodal.salat.apps.life.LifeUnit
import no.jodal.salat.apps.life.grouped
import no.jodal.salat.apps.life.lifeSpan
import no.jodal.salat.apps.life.remaining
import no.jodal.salat.apps.life.totalDays
import no.jodal.salat.apps.life.upcoming
import no.jodal.salat.apps.rise.ui.SectionDivider
import no.jodal.salat.apps.rise.ui.SettingsSection

private val ShortMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

internal fun LocalDate.short(): String = "$day ${ShortMonths[month.ordinal]} $year"

internal fun inDays(days: Int): String = when (days) {
    0 -> "Today"
    1 -> "Tomorrow"
    else -> "in ${grouped(days)} days"
}

/** Bare tall: hvor lenge man har levd, hva som kommer, og hva som er igjen. */
@Composable
internal fun NumbersScreen(birth: LocalDate, today: LocalDate, onBack: () -> Unit) {
    // Fødselstidspunktet er ukjent, så sekundene regnes fra midnatt.
    val now by produceState(Clock.System.now()) {
        while (true) {
            delay(1000)
            value = Clock.System.now()
        }
    }
    val zone = TimeZone.currentSystemDefault()
    val born: Instant = birth.atStartOfDayIn(zone)
    val seconds = (now - born).inWholeSeconds.coerceAtLeast(0)
    val date = now.toLocalDateTime(zone).date
    val days = birth.daysUntil(date)
    val total = totalDays(birth)
    val years = birth.until(date, DateTimeUnit.YEAR).toInt()
    val months = birth.until(date, DateTimeUnit.MONTH).toInt()
    val left = remaining(birth, today)

    Column(Modifier.fillMaxSize()) {
        TopBar(onBack, backLabel = "Life")
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
        ) {
            ScreenTitle("Your numbers")
            Numbers(
                "You have lived",
                listOf(
                    "Years" to grouped(years),
                    "Months" to grouped(months),
                    "Weeks" to grouped(days / 7),
                    "Days" to grouped(days),
                    "Hours" to grouped(seconds / 3600),
                    "Minutes" to grouped(seconds / 60),
                    "Seconds" to grouped(seconds),
                    "Of your life" to percent(seconds.toDouble() / (total * 86_400.0)),
                ),
            )
            SettingsSection("Coming up") {
                upcoming(birth, today).forEachIndexed { i, next ->
                    if (i > 0) SectionDivider()
                    NumberRow(next.title, inDays(today.daysUntil(next.date)), next.date.short())
                }
            }
            Numbers(
                "Left until you turn 80",
                listOf(LifeUnit.Years, LifeUnit.Months, LifeUnit.Weeks, LifeUnit.Days)
                    .map { it.title to grouped(lifeSpan(birth, today, it).left) } + listOf(
                    "Weekends" to grouped(left.weekends),
                    "Summers" to grouped(left.summers),
                    "Christmases" to grouped(left.christmases),
                    "Birthdays" to grouped(left.birthdays),
                ),
            )
            Numbers(
                "Roughly, so far",
                listOf(
                    "Nights slept" to grouped(days),
                    "Years asleep (8 h a night)" to oneDecimal(days / 3.0 / 365.25),
                    "Heartbeats (70 a minute)" to grouped(seconds / 60 * 70),
                    "Breaths (15 a minute)" to grouped(seconds / 60 * 15),
                ),
            )
        }
    }
}

/** 0,359712 blir «35.9712%». */
private fun percent(fraction: Double): String {
    val scaled = (fraction * 1_000_000).toLong()
    return "${scaled / 10_000}.${(scaled % 10_000).toString().padStart(4, '0')}%"
}

private fun oneDecimal(value: Double): String {
    val tenths = (value * 10).roundToLong()
    return "${tenths / 10}.${tenths % 10}"
}

@Composable
private fun Numbers(title: String, rows: List<Pair<String, String>>) {
    SettingsSection(title) {
        rows.forEachIndexed { i, (label, value) ->
            if (i > 0) SectionDivider()
            NumberRow(label, value)
        }
    }
}

@Composable
private fun NumberRow(label: String, value: String, note: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            // Like brede sifre, så sekundene ikke hopper.
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxWidth(),
    )
}
