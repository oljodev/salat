package no.jodal.salat.apps.brems

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import no.jodal.salat.NativeBridge

/** Holder på det Brems husker, og lagrer det på telefonen. Brukes både av skjermene og av Snarveier. */
class BremsStore private constructor(private val bridge: NativeBridge) {
    var data by mutableStateOf(load())
        private set

    fun update(transform: (BremsData) -> BremsData) {
        data = transform(data)
        bridge.saveText(StorageKey, json.encodeToString(BremsData.serializer(), data))
    }

    fun updateSettings(transform: (BremsSettings) -> BremsSettings) = update { it.copy(settings = transform(it.settings)) }

    /** En app er åpnet. Gir `true` hvis Brems skal vise en pause. */
    fun opened(app: String?): Boolean {
        val now = nowMillis()
        val before = data.active
        val (next, decision) = BremsRules.opened(BremsRules.trim(data, now), app, now)
        update { next.copy(foreground = true, lastEventMillis = now) }
        if (next.active != before) scheduleNotices()
        val name = appName(app.orEmpty()).replaceFirstChar { it.uppercase() }
        log(
            when {
                decision !is Decision.Wait -> "$name åpnet: fri"
                decision.pause.kind == PauseKind.Block ->
                    "$name åpnet: sperret til ${formatUntil(decision.pause.untilMillis, now, TimeZone.currentSystemDefault())}"
                else -> "$name åpnet: pause, ${(decision.pause.untilMillis - now + 999) / 1000} s igjen"
            },
        )
        return decision is Decision.Wait
    }

    fun closed() {
        val before = data.active
        val now = nowMillis()
        update { BremsRules.closed(it, now).copy(foreground = false, lastEventMillis = now) }
        val ended = before?.takeIf { data.active != it }
        if (ended != null) {
            scheduleNotices()
            log("${appName(ended.app).replaceFirstChar { it.uppercase() }} lukket etter ${formatPrecise(now - ended.startMillis)}")
        } else {
            log("Lukket")
        }
    }

    /** Sperrer alle appene i [minutes] minutter, fra Snarveier. Kan bare utsettes med «To minutter til». */
    fun block(minutes: Int) {
        val now = nowMillis()
        update { BremsRules.block(it, minutes, now) }
        val until = data.blockUntilMillis
        log(if (until != null) "Sperret til ${formatUntil(until, now, TimeZone.currentSystemDefault())}" else "Sperr: 0 minutter, ingenting skjedde")
        scheduleNotices()
    }

    /** Sekunder til grensen for økta, til «Vent» i Snarveier. */
    fun secondsToLimit(): Int = BremsRules.secondsToLimit(data, nowMillis()).also { log("Venter ${formatSeconds(it)} på grensen") }

    /** Snarveier har ventet til grensen. Gir `true` hvis økta er over grensen og Brems skal vise grensepausen. */
    fun limitReached(): Boolean {
        val now = nowMillis()
        val before = data.active
        val result = BremsRules.limitReached(data, now)
        if (result == null) {
            log(if (before == null) "Grensen: ingen app er åpen" else "Grensen: økta er ikke over grensen")
            return false
        }
        update { result.first }
        scheduleNotices()
        log("${appName(before!!.app).replaceFirstChar { it.uppercase() }} over grensen etter ${formatPrecise(now - before.startMillis)}: grensepause")
        return true
    }

    /** «Sperret», «Pause» eller «Fri» for [app], uten å telle det som en åpning. */
    fun status(app: String?): String {
        val now = nowMillis()
        val name = app?.trim().orEmpty()
        return when {
            !data.settings.enabled -> "Av"
            data.activeExtension(name, now) == null && data.blockFor(name, now, TimeZone.currentSystemDefault()) != null -> "Sperret"
            currentPause()?.let { now < it.untilMillis } == true -> "Pause"
            else -> "Fri"
        }
    }

    /** Om en sperre gjelder nå, så Brems og sperrene ikke kan skrus av. */
    fun locked(): Boolean = data.anyBlock(nowMillis(), TimeZone.currentSystemDefault())

    /** Salat er åpnet, så appen som var åpen er forlatt. Avslutter økta og fjerner varslene. */
    fun salatOpened() {
        if (data.active != null) closed()
        if (data.foreground) update { it.copy(foreground = false) }
    }

    /**
     * En app ble åpnet eller lukket, fra en automasjon med begge deler huket av. Gir `true` hvis det var en
     * åpning og Brems skal vise en pause.
     */
    fun event(app: String?, salatActive: Boolean): Boolean =
        if (BremsRules.isOpening(data, nowMillis(), salatActive)) opened(app) else false.also { closed() }

    /** Skriver [text] i loggen. */
    fun log(text: String) = update { it.copy(log = (it.log + LogEntry(nowMillis(), text)).takeLast(LogSize)) }

    fun currentPause(): Pause? = BremsRules.currentPause(data, nowMillis())

    /** Går tilbake til appen etter pausen. Kjenner vi appen, åpnes den. */
    fun continueToApp() {
        val app = data.pauses.lastOrNull()?.app.orEmpty()
        update { BremsRules.continueToApp(it, nowMillis()) }
        appUrl(app)?.let(bridge::openUrl)
    }

    fun stop() = update(BremsRules::stop)

    /** Åpner [app], hvis vi kjenner lenken til den. */
    fun openApp(app: String) {
        appUrl(app)?.let(bridge::openUrl)
    }

    /** Om sperreskjermen for [app] skal tilby «To minutter til». */
    fun canExtend(app: String): Boolean = data.canExtend(app, nowMillis(), TimeZone.currentSystemDefault())

    /** Tar «To minutter til» og går til appen. Kjenner vi appen, åpnes den. */
    fun extend() {
        val app = data.pauses.lastOrNull()?.app.orEmpty()
        val next = BremsRules.extend(data, nowMillis(), TimeZone.currentSystemDefault())
        if (next == data) return
        update { next }
        log("${appName(app).replaceFirstChar { it.uppercase() }}: to minutter til")
        appUrl(app)?.let(bridge::openUrl)
    }

    fun answerWhy(why: String?) = update { BremsRules.answerWhy(it, why) }

    fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

    /** Planlegger varslene for økta som pågår, eller fjerner dem hvis ingen app er åpen. */
    private fun scheduleNotices() {
        val active = data.active
        val notices = if (active == null || !data.settings.enabled) {
            emptyList()
        } else {
            val now = nowMillis()
            val zone = TimeZone.currentSystemDefault()
            val session = BremsRules.notifications(data.settings, active.app).map {
                ScheduledNotice(it.title, it.body, active.startMillis + it.minutes * 60_000L + it.seconds * 1000L)
            }
            // Med «To minutter til» sier Brems fra når tiden er ute, og varsler ikke om sperrene før det.
            val extension = data.activeExtension(active.app, now)
            if (extension != null) {
                val name = appName(active.app)
                val over = listOf(ScheduledNotice("De to minuttene er over", "Lukk $name. Den er sperret.", extension.untilMillis)) +
                    HardNagMinutes.map { ScheduledNotice("Lukk $name", "$name er sperret.", extension.untilMillis + it * 60_000L) }
                bridge.bremsNotify(json.encodeToString(ListSerializer(ScheduledNotice.serializer()), over))
                return
            }
            // Et varsel når dagens mål for appen nås, hvis det skjer i denne økta. En hard grense maser litt etterpå.
            val goals = data.goals.filter { it.appliesTo(active.app) }.flatMap { goal ->
                val left = goal.minutesPerDay * 60_000L - data.goalMillis(goal, today(now, zone), now, zone)
                if (left <= 0) return@flatMap emptyList()
                val label = if (goal.app.isEmpty()) "appene" else goal.app
                if (goal.hard) {
                    listOf(ScheduledNotice("Tiden er ute", "${formatMinutes(goal.minutesPerDay).replaceFirstChar { it.uppercase() }} er brukt. $label er sperret resten av dagen. Lukk appen nå.", now + left)) +
                        HardNagMinutes.map { ScheduledNotice("Lukk ${appName(active.app)}", "$label er sperret resten av dagen.", now + left + it * 60_000L) }
                } else {
                    listOf(
                        ScheduledNotice(
                            if (goal.app.isEmpty()) "Dagens mål er nådd" else "Målet for ${goal.app} er nådd",
                            "Du har brukt ${formatMinutes(goal.minutesPerDay)} i dag. Lukk appen for å holde rekka.",
                            now + left,
                        ),
                    )
                }
            }
            // Begynner sengetida mens appen er åpen, eller en sperre fra Snarveier, sier Brems fra.
            val bedtime = bedtimeStart(data.settings.bedtime, now, zone)?.takeIf { it - now < BremsRules.MaxSessionMillis }?.let { at ->
                listOf(ScheduledNotice("Sengetid", "Appene er sperret til kl. ${formatClock(data.settings.bedtime.toMinute)}. Legg fra deg telefonen.", at)) +
                    HardNagMinutes.map { ScheduledNotice("Sengetid", "Lukk ${appName(active.app)} og legg fra deg telefonen.", at + it * 60_000L) }
            }.orEmpty()
            val manual = data.blockUntilMillis?.takeIf { it > now }?.let {
                listOf(ScheduledNotice("Appene er sperret", "Lukk ${appName(active.app)}. Sperret til ${formatUntil(it, now, zone)}.", now + 1_000))
            }.orEmpty()
            (session + goals + bedtime + manual).sortedBy { it.atMillis }
        }
        bridge.bremsNotify(json.encodeToString(ListSerializer(ScheduledNotice.serializer()), notices))
    }

    /** Legger til [goal], eller erstatter målet med samme id. */
    fun saveGoal(goal: Goal) = update { data ->
        val exists = data.goals.any { it.id == goal.id }
        data.copy(goals = if (exists) data.goals.map { if (it.id == goal.id) goal else it } else data.goals + goal)
    }

    fun deleteGoal(id: String) = update { data -> data.copy(goals = data.goals.filter { it.id != id }) }

    /** Appene Brems har hørt om, til å velge mellom når man lager et mål. */
    fun knownApps(): List<String> =
        (data.opens.map { it.app } + data.sessions.map { it.app }).filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.sorted()

    private fun load(): BremsData = bridge.loadText(StorageKey)
        ?.let { runCatching { json.decodeFromString(BremsData.serializer(), it) }.getOrNull() }
        ?: BremsData()

    companion object {
        private const val StorageKey = "brems.data"
        private const val LogSize = 40

        /** Ekstra varsler etter at en hard grense er nådd, i minutter. */
        private val HardNagMinutes = listOf(1, 3, 5)
        private val json = Json { ignoreUnknownKeys = true }
        private var instance: BremsStore? = null

        fun get(bridge: NativeBridge): BremsStore = instance ?: BremsStore(bridge).also { instance = it }
    }
}

/** Et varsel som skal komme ved [atMillis]. */
@Serializable
data class ScheduledNotice(val title: String, val body: String, val atMillis: Long)

/** Kalles fra Swift hver gang Salat åpnes. */
fun bremsSalatOpened(bridge: NativeBridge) = BremsStore.get(bridge).salatOpened()

/** Kalles fra Snarveier når en app åpnes. Gir `true` hvis Brems skal åpnes og vise en pause. */
fun bremsOpened(bridge: NativeBridge, app: String?): Boolean = BremsStore.get(bridge).opened(app)

/** Kalles fra Snarveier når en app åpnes eller lukkes, uten å vite hvilken. Gir `true` hvis det skal være pause. */
fun bremsEvent(bridge: NativeBridge, app: String?, salatActive: Boolean): Boolean = BremsStore.get(bridge).event(app, salatActive)

/** Kalles fra Snarveier for å sperre alle appene i [minutes] minutter. */
fun bremsBlock(bridge: NativeBridge, minutes: Int) = BremsStore.get(bridge).block(minutes)

/** Kalles fra Snarveier før «Vent»: sekunder til grensen for økta. */
fun bremsSecondsToLimit(bridge: NativeBridge): Int = BremsStore.get(bridge).secondsToLimit()

/** Kalles fra Snarveier etter «Vent». Gir `true` hvis appen er over grensen og Brems skal vise grensepausen. */
fun bremsLimitReached(bridge: NativeBridge): Boolean = BremsStore.get(bridge).limitReached()

/** Kalles fra Snarveier: «Sperret», «Pause», «Fri» eller «Av». */
fun bremsStatus(bridge: NativeBridge, app: String?): String = BremsStore.get(bridge).status(app)

/** Kalles fra Snarveier når en app lukkes. */
fun bremsClosed(bridge: NativeBridge) = BremsStore.get(bridge).closed()

/** Skriver noe fra Swift i loggen, f.eks. at Brems ikke fikk komme fram. */
fun bremsLog(bridge: NativeBridge, text: String) = BremsStore.get(bridge).log(text)

/** Lenken som åpner [app], for appene vi kjenner. */
fun appUrl(app: String): String? = AppSchemes[app.trim().lowercase()]

private val AppSchemes = mapOf(
    "snapchat" to "snapchat://",
    "youtube" to "youtube://",
    "tiktok" to "tiktok://",
    "instagram" to "instagram://",
    "facebook" to "fb://",
    "messenger" to "fb-messenger://",
    "x" to "twitter://",
    "twitter" to "twitter://",
    "reddit" to "reddit://",
    "threads" to "barcelona://",
    "pinterest" to "pinterest://",
    "discord" to "discord://",
    "twitch" to "twitch://",
    "netflix" to "nflx://",
    "spotify" to "spotify://",
    "linkedin" to "linkedin://",
)
