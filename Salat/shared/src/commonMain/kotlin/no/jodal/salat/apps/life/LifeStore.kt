package no.jodal.salat.apps.life

import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import no.jodal.salat.NativeBridge

/** Hvilke varsler Life sender. Alle er på til man skrur dem av. */
@Serializable
data class LifeSettings(
    val birthday: Boolean = true,
    val weeks: Boolean = true,
    val months: Boolean = true,
    val hundredDays: Boolean = true,
    val thousandDays: Boolean = true,
    val tenthPercent: Boolean = true,
    val yearProgress: Boolean = true,
)

/** Det Life lagrer på telefonen. Hver endring planlegger varslene på nytt og oppdaterer widgetene. */
object LifeStore {
    private const val BirthDateKey = "life.birthDate"
    private const val SettingsKey = "life.settings"
    private val json = Json { ignoreUnknownKeys = true }

    fun birthDate(bridge: NativeBridge): LocalDate? =
        bridge.loadText(BirthDateKey)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun saveBirthDate(bridge: NativeBridge, date: LocalDate) {
        bridge.saveText(BirthDateKey, date.toString())
        sync(bridge)
    }

    fun settings(bridge: NativeBridge): LifeSettings = bridge.loadText(SettingsKey)
        ?.let { runCatching { json.decodeFromString(LifeSettings.serializer(), it) }.getOrNull() }
        ?: LifeSettings()

    fun saveSettings(bridge: NativeBridge, settings: LifeSettings) {
        bridge.saveText(SettingsKey, json.encodeToString(LifeSettings.serializer(), settings))
        sync(bridge)
    }

    fun sync(bridge: NativeBridge, now: LocalDateTime = now()) {
        val birth = birthDate(bridge) ?: return
        bridge.saveWidgetData("life", """{"birth":"$birth"}""")
        val notices = lifeNotices(birth, settings(bridge), now)
        bridge.lifeNotify(json.encodeToString(ListSerializer(LifeNotice.serializer()), notices))
    }

    fun now(): LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
}

/** Kalles fra Swift når Salat åpnes, så varslene alltid er fylt på. */
fun lifeSalatOpened(bridge: NativeBridge) = LifeStore.sync(bridge)
