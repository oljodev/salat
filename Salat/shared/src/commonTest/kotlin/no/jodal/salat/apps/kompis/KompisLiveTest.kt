package no.jodal.salat.apps.kompis

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import no.jodal.salat.FakeBridge
import no.jodal.salat.apps.kompis.ui.LiveStatus

class KompisLiveTest {
    @Test
    fun favoritingAnActiveConversationSurvivesTheNextReply() {
        live.start(null)
        live.onUserText("Hei")
        live.onKompisText("Hallo")
        live.onTurnComplete()
        val id = live.conversationId!!
        store.toggleFavorite(id)
        live.onUserText("Fortsett")
        live.onKompisText("Ja!")
        live.onTurnComplete()
        live.end()
        assertTrue(store.conversation(id)!!.favorite)
        assertEquals(4, store.conversation(id)!!.messages.size)
    }

    @Test
    fun metricsStayWithTheirMessageAndSurviveSerialization() {
        live.start(null)
        live.onUserText("Hei")
        live.onKompisText("Hallo")
        val info = MessageInfo("OpenRouter", "test/model", timings = TurnTimings(123, 456, 78, 900))
        live.onMessageInfo(info)
        live.onTurnComplete()
        live.onUserText("En gang til")
        live.onKompisText("Hei igjen")
        live.onTurnComplete()
        val data = Json.decodeFromString(KompisData.serializer(), Json.encodeToString(KompisData.serializer(), store.data))
        val messages = data.conversations.single().messages
        assertNull(messages[0].info)
        assertEquals(info, messages[1].info)
        assertEquals(LiveModel, messages[3].info?.model)
        assertNull(messages[3].info?.timings)
        live.end()
    }

    @Test
    fun oldMessagesWithoutMetricsStillLoad() {
        val message = Json.decodeFromString(Message.serializer(), """{"role":"kompis","text":"Hei","atMillis":123}""")
        assertEquals("Hei", message.text)
        assertNull(message.info)
    }

    // KompisStore og KompisLive finnes bare én gang, så alle testene må bruke samme bro.
    private val bridge = FakeBridge
    private lateinit var store: KompisStore
    private lateinit var live: KompisLive

    @BeforeTest
    fun setUp() {
        bridge.startedWith = null
        bridge.rolledWith = null
        bridge.openRouterResult = null
        ModelCache.llm = emptyList()
        ModelCache.tts = emptyList()
        store = KompisStore.get(bridge)
        store.saveApiKey("test-key")
        store.update { KompisData() }
        live = KompisLive.get(store, bridge)
        live.end()
        bridge.startedWith = null
        bridge.liveToolResults.clear()
        bridge.answersRise = true
        bridge.liveSearchDisabled = false
    }

    private val grounding = """{"webSearchQueries":["vær oslo","vær oslo",""],"groundingChunks":[{"web":{"uri":"https://example.com/a","title":"yr.no"}},{"web":{"uri":"javascript:x","title":"nei"}}],"searchEntryPoint":{"renderedContent":"<div>forslag</div>"}}"""

    @Test
    fun searchResultsAreShownWithTheAnswerButNotSaved() {
        live.start(continuing = null)
        assertNotNull(Json.decodeFromString(LiveConfig.serializer(), bridge.startedWith!!).searchInstruction)
        live.onUserText("Hvordan blir været?")
        live.onKompisText("Det blir sol.")
        live.onSearch(grounding)
        live.onSearch(grounding)
        assertEquals(1, store.searchesThisMonth, "det samme søket telles én gang")
        live.onTurnComplete()
        live.onSearch(grounding)
        assertEquals(1, store.searchesThisMonth, "også når det kommer igjen etter svaret")

        val answer = store.data.conversations.single().messages.last()
        assertEquals(listOf(SearchSource("yr.no", "https://example.com/a")), answer.search?.sources)
        assertEquals("<div>forslag</div>", answer.search?.suggestionsHtml)
        assertNull(live.state.search)
        val saved = Json.encodeToString(KompisData.serializer(), store.data)
        assertFalse("example.com" in saved || "forslag" in saved)
        assertTrue("Det blir sol." in saved)
    }

    @Test
    fun searchStopsAtTheMonthlyLimit() {
        store.countSearches(SearchUsage.MonthlyLimit - 1)
        live.start(continuing = null)
        live.onUserText("Nyheter?")
        live.onSearch(grounding)
        assertTrue(bridge.liveSearchDisabled)
        live.end()
        live.start(continuing = null)
        assertNull(Json.decodeFromString(LiveConfig.serializer(), bridge.startedWith!!).searchInstruction)
        assertEquals(0, store.data.searchUsage.countIn("2000-01"), "en ny måned starter på null")
    }

    @Test
    fun searchCanBeTurnedOff() {
        store.update { it.copy(settings = it.settings.copy(webSearch = false)) }
        live.start(continuing = null)
        assertNull(Json.decodeFromString(LiveConfig.serializer(), bridge.startedWith!!).searchInstruction)
    }

    @Test
    fun geminiGetsTheRiseToolsInItsOwnSchemaFormat() {
        live.start(continuing = null)
        val config = Json.decodeFromString(LiveConfig.serializer(), bridge.startedWith!!)
        val tools = Json.parseToJsonElement(config.tools).jsonArray.map { it.jsonObject }.associateBy { it["name"]!!.jsonPrimitive.content }
        assertEquals(setOf("rise_list", "rise_create", "rise_update", "rise_set_enabled", "rise_delete", "current_time"), tools.keys)
        assertTrue(tools.values.all { it["behavior"]!!.jsonPrimitive.content == "BLOCKING" })
        assertNull(tools["rise_list"]!!["parameters"], "tomme skjemaer utelates")
        assertFalse("additionalProperties" in config.tools)

        val properties = tools["rise_create"]!!["parameters"]!!.jsonObject["properties"]!!.jsonObject
        assertEquals("STRING", properties["group"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("true", properties["group"]!!.jsonObject["nullable"]!!.jsonPrimitive.content)
        val repeat = properties["repeat"]!!.jsonObject
        assertEquals("OBJECT", repeat["type"]!!.jsonPrimitive.content)
        assertEquals("STRING", repeat["properties"]!!.jsonObject["type"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertTrue("rise_delete" in config.systemInstruction)
    }

    @Test
    fun geminiCanCreateAnAlarm() {
        live.start(continuing = null)
        live.onUserText("Vekk meg klokka sju på hverdager")
        live.onToolCalls("""[{"id":"a","name":"rise_create","args":{"title":"Geminitest","time":"07:00","kind":"alarm","repeat":{"type":"weekly","days":[1,2,3,4,5]}}}]""")

        val sent = Json.parseToJsonElement(bridge.liveToolResults.single()).jsonArray.single().jsonObject
        assertEquals("a", sent["id"]!!.jsonPrimitive.content)
        assertEquals("rise_create", sent["name"]!!.jsonPrimitive.content)
        assertEquals("false", sent["response"]!!.jsonObject["isError"]!!.jsonPrimitive.content)
        val rise = no.jodal.salat.apps.rise.RiseStore.get(bridge)
        assertEquals(1, rise.data.alarms.count { it.title == "Geminitest" })

        live.onKompisText("Da vekker jeg deg klokka sju.")
        live.onTurnComplete()
        val messages = store.data.conversations.single().messages
        assertEquals(listOf("Vekk meg klokka sju på hverdager", "", "Da vekker jeg deg klokka sju."), messages.map { it.text })
        assertEquals("Opprettet: Geminitest", messages[1].card?.title)
        assertEquals(listOf("rise_create"), messages[2].info?.tools?.map { it.name })
        rise.update { it.copy(alarms = it.alarms.filterNot { a -> a.title == "Geminitest" }) }
    }

    @Test
    fun cancelledAndUnknownToolCalls() {
        live.start(continuing = null)
        live.onToolCallsCancelled("""["a"]""")
        live.onToolCalls("""[{"id":"a","name":"rise_list"},{"id":"b","name":"finnes_ikke"}]""")
        val sent = Json.parseToJsonElement(bridge.liveToolResults.single()).jsonArray.single().jsonObject
        assertEquals("b", sent["id"]!!.jsonPrimitive.content)
        assertEquals("true", sent["response"]!!.jsonObject["isError"]!!.jsonPrimitive.content)

        live.end()
        live.onToolCalls("""[{"id":"c","name":"rise_list"}]""")
        assertEquals(1, bridge.liveToolResults.size, "ingen verktøy etter at samtalen er over")
    }

    @Test
    fun savesTheConversationTurnByTurn() {
        live.start(continuing = null)
        assertEquals(LiveStatus.Connecting, live.state.status)
        assertEquals(emptyList(), store.data.conversations, "en tom samtale skal ikke lagres")

        live.onUserText("Hei! Jeg går ")
        live.onUserText("tur nå.")
        live.onKompisText("Så ")
        live.onKompisText("fint!")
        assertEquals("Så fint!", live.state.kompisDraft)
        live.onTurnComplete()

        val conversation = store.data.conversations.single()
        assertEquals("Hei", conversation.title)
        assertEquals(listOf(Role.User to "Hei! Jeg går tur nå.", Role.Kompis to "Så fint!"), conversation.messages.map { it.role to it.text })
        assertNull(live.state.userDraft)
        assertNull(live.state.kompisDraft)
    }

    @Test
    fun interruptingKeepsWhatKompisHadSaid() {
        live.start(continuing = null)
        live.onUserText("Fortell en lang historie")
        live.onKompisText("Det var en gang")
        live.onInterrupted()
        live.onUserText("Stopp")
        live.end()

        assertEquals(
            listOf("Fortell en lang historie", "Det var en gang", "Stopp"),
            store.data.conversations.single().messages.map { it.text },
        )
        assertEquals(LiveStatus.Ended, live.state.status)
    }

    @Test
    fun continuingSendsTheHistory() {
        val earlier = Conversation(
            id = "c1",
            title = "Tidligere",
            createdAtMillis = 0,
            updatedAtMillis = 0,
            messages = listOf(Message(Role.User, "Hei", 0), Message(Role.Kompis, "Hallo!", 0)),
        )
        store.update { it.copy(conversations = listOf(earlier)) }
        live.start(continuing = earlier)

        val config = Json.decodeFromString(LiveConfig.serializer(), bridge.startedWith!!)
        assertEquals(listOf("user" to "Hei", "model" to "Hallo!"), config.history.map { it.role to it.text })
        assertEquals(LiveModel, config.model)

        live.onUserText("Husker du meg?")
        live.onTurnComplete()
        val messages = store.conversation("c1")!!.messages
        assertEquals(3, messages.size)
        assertEquals("Tidligere", store.conversation("c1")!!.title, "tittelen skal ikke endres når samtalen fortsetter")
    }

    @Test
    fun withoutKeyNothingStarts() {
        store.saveApiKey("")
        live.start(continuing = null)
        assertEquals(LiveStatus.NeedsApiKey, live.state.status)
        assertNull(bridge.startedWith)
        assertTrue(!live.isActive)
    }

    @Test
    fun startsANewSessionWithTextMemoryEveryFewTurns() {
        live.start(continuing = null)
        repeat(KompisLive.TurnsPerSession - 1) { turn ->
            live.onUserText("Spørsmål $turn")
            live.onKompisText("Svar $turn")
            live.onTurnComplete()
        }
        assertNull(bridge.rolledWith, "ingen ny økt før nok turer")

        live.onUserText("Siste spørsmål")
        live.onKompisText("Siste svar")
        live.onTurnComplete()
        val history = Json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(HistoryTurn.serializer()), bridge.rolledWith!!)
        assertEquals(KompisLive.TurnsPerSession * 2, history.size)
        assertEquals("user" to "Spørsmål 0", history.first().role to history.first().text)
        assertEquals("model" to "Siste svar", history.last().role to history.last().text)

        // Telleren starter på nytt.
        bridge.rolledWith = null
        live.onUserText("Enda en")
        live.onTurnComplete()
        assertNull(bridge.rolledWith)
    }

    @Test
    fun titles() {
        assertEquals("Kan du hjelpe meg med middag", KompisLive.titleFrom("Kan du hjelpe meg med middag? Jeg har egg."))
        assertEquals(46, KompisLive.titleFrom("a".repeat(80)).length)
    }

    @Test
    fun geminiLiveIsTheDefaultEngine() {
        assertEquals(KompisEngine.GeminiLive, store.engine)
        live.start(continuing = null)
        assertTrue(bridge.startedWith != null)
    }

    @Test
    fun theOpenRouterEngineNeedsItsOwnKey() {
        store.saveOpenRouterKey("")
        store.update { it.copy(settings = it.settings.copy(engine = KompisEngine.OpenRouter.id)) }
        assertEquals(KompisEngine.OpenRouter, store.engine)

        live.start(continuing = null)
        assertEquals(LiveStatus.NeedsApiKey, live.state.status)
        assertEquals("Legg inn en OpenRouter-nøkkel i innstillingene for å snakke med Kompis.", live.state.message)
        assertFalse(live.isActive)
        assertNull(bridge.startedWith, "Gemini skal ikke startes")
    }

    @Test
    fun theOpenRouterEngineOpensTheMicrophoneInsteadOfGemini() {
        useOpenRouter()
        live.start(continuing = null)
        assertTrue(live.isActive)
        assertNull(bridge.startedWith, "Gemini skal ikke startes")
        assertTrue(live.state.pushToTalk)
        assertEquals(LiveStatus.Connecting, live.state.status)
        assertEquals("mic opened", bridge.pipelineCalls.first())
        assertEquals(emptyList(), store.data.conversations, "en tom samtale skal ikke lagres")

        bridge.sttListener!!.onMicrophone("AirPods Pro")
        assertEquals(LiveStatus.Listening, live.state.status)
        assertEquals("AirPods Pro", live.state.audioRoute)

        live.toggleMute()
        assertFalse(live.state.muted, "det er ingen mikrofon å dempe med push-to-talk")

        live.end()
        assertFalse(live.isActive)
        assertTrue("mic closed" in bridge.pipelineCalls)
    }

    @Test
    fun aTurnThroughOpenRouterIsSavedAsAConversation() {
        useOpenRouter()
        live.start(continuing = null)
        bridge.sttListener!!.onMicrophone("iPhone-mikrofon")

        live.talkStart()
        assertEquals(LiveStatus.Recording, live.state.status)
        live.talkStop()
        assertEquals(LiveStatus.Thinking, live.state.status)
        bridge.sttListener!!.onTranscribed("""{"text":"Hva er en hare?"}""", 2.0, 64_000, 210)
        assertEquals("Hva er en hare?", live.state.userDraft)

        bridge.chatListener!!.onEvent("""{"choices":[{"delta":{"content":"Et dyr. Og rask."}}]}""", 300)
        bridge.chatListener!!.onDone(500)
        bridge.speechListener!!.onItemStarted("s0")
        assertEquals(LiveStatus.Speaking, live.state.status)
        assertEquals("Et dyr.", live.state.kompisDraft)
        bridge.speechListener!!.onItemStarted("s1")
        bridge.speechListener!!.onFinished()

        assertEquals(LiveStatus.Listening, live.state.status)
        assertNotNull(live.state.timings)
        val conversation = store.data.conversations.single()
        assertEquals("Hva er en hare", conversation.title)
        assertEquals(listOf(Role.User to "Hva er en hare?", Role.Kompis to "Et dyr. Og rask."), conversation.messages.map { it.role to it.text })
        assertNull(bridge.rolledWith, "tekstminnet gjelder bare Gemini")
        live.end()
    }

    @Test
    fun aMissingMicrophoneEndsTheConversation() {
        useOpenRouter()
        live.start(continuing = null)
        bridge.sttListener!!.onMicrophoneError("Kompis har ikke tilgang til mikrofonen.")
        assertFalse(live.isActive)
        assertEquals(LiveStatus.Failed, live.state.status)
    }

    @Test
    fun geminiWorksAgainAfterAConversationThroughOpenRouter() {
        useOpenRouter()
        live.start(continuing = null)
        live.end()
        store.update { it.copy(settings = it.settings.copy(engine = KompisEngine.GeminiLive.id)) }
        bridge.startedWith = null
        live.start(continuing = null)
        assertNotNull(bridge.startedWith)
        assertFalse(live.state.pushToTalk)
        live.toggleMute()
        assertTrue(live.state.muted)
    }

    private fun useOpenRouter() {
        store.saveOpenRouterKey("or-key")
        store.update { it.copy(settings = it.settings.copy(engine = KompisEngine.OpenRouter.id)) }
        bridge.pipelineCalls.clear()
    }

    @Test
    fun theGeminiKeyDoesNotCountForTheOpenRouterEngine() {
        assertTrue(store.hasKeyFor(KompisEngine.GeminiLive))
        store.saveOpenRouterKey("")
        assertFalse(store.hasKeyFor(KompisEngine.OpenRouter))
        assertEquals(KompisEngine.GeminiLive, KompisEngine.byId("noe-ukjent"))
    }
}
