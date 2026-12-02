package no.jodal.salat.apps.kompis

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Alt Kompis lagrer, bortsett fra API-nøkkelen, som ligger i nøkkelringen. */
@Serializable
data class KompisData(
    val conversations: List<Conversation> = emptyList(),
    val settings: KompisSettings = KompisSettings(),
    val searchUsage: SearchUsage = SearchUsage(),
)

@Serializable
data class Conversation(
    val id: String,
    val title: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val messages: List<Message> = emptyList(),
    /** Hvor lenge man har snakket til sammen, i sekunder. */
    val durationSeconds: Int = 0,
    val favorite: Boolean = false,
)

@Serializable
data class Message(
    val role: Role,
    val text: String,
    val atMillis: Long,
    val info: MessageInfo? = null,
    val toolCalls: List<ToolCall> = emptyList(),
    val toolCallId: String? = null,
    val card: no.jodal.salat.apps.kompis.tools.ToolCard? = null,
    /** Lagres ikke, se [SearchResult]. */
    @Transient val search: SearchResult? = null,
)

/** Målingene til akkurat dette svaret, lagret sammen med meldingen. */
@Serializable
data class MessageInfo(
    val engine: String,
    val model: String,
    val stats: LlmStats? = null,
    val timings: TurnTimings? = null,
    val interrupted: Boolean = false,
    val tools: List<ToolRecord> = emptyList(),
)

@Serializable
data class ToolRecord(val name: String, val arguments: String, val result: String, val isError: Boolean)

@Serializable
enum class Role {
    @SerialName("user") User,
    @SerialName("kompis") Kompis,
    @SerialName("tool") Tool,
}

/** Hva som står for samtalen: Gemini Live alene, eller tale til tekst, en språkmodell og tekst til tale hver for seg. */
enum class KompisEngine(val id: String, val label: String, val description: String) {
    GeminiLive("gemini", "Gemini Live", "Én modell hører og snakker. Bruker Gemini-nøkkelen."),
    OpenRouter("openrouter", "OpenRouter", "Tale til tekst, språkmodell og tekst til tale hver for seg. Hold inne en knapp for å snakke. Bruker OpenRouter-nøkkelen."),
    ;

    companion object {
        fun byId(id: String): KompisEngine = entries.firstOrNull { it.id == id } ?: GeminiLive
    }

    /** Hvem nøkkelen er fra, f.eks. «Gemini». */
    val keyName: String get() = when (this) {
        GeminiLive -> "Gemini"
        OpenRouter -> "OpenRouter"
    }
}

@Serializable
data class KompisSettings(
    val engine: String = KompisEngine.GeminiLive.id,
    val voice: String = KompisVoice.Kore.id,
    val personality: String = DefaultPersonality,
    /** Modellen og språket i testen av tale til tekst. Tomt språk betyr at modellen finner det selv. */
    val sttModel: String = DefaultSttModel,
    val sttLanguage: String = "no",
    /** Språkmodellen og leverandørene i rekkefølge. Ingen leverandører lar OpenRouter velge. */
    val llmModel: String = DefaultLlmModel,
    val llmProviders: List<String> = DefaultLlmProviders,
    val llmRouting: LlmRouting = LlmRouting(),
    /** Testen av tekst til tale: modellen, stemmen og samplingsfrekvensen per modell (0 = finn ut selv). */
    val ttsModel: String = DefaultTtsModel,
    val ttsVoices: Map<String, String> = emptyMap(),
    val ttsSampleRates: Map<String, Int> = emptyMap(),
    /** Regi til stemmen, f.eks. «varm og rolig». Ikke alle modeller bruker den. */
    val ttsInstructions: String = "",
    /** Spill av med samme lydoppsett som i samtaler, i stedet for best mulig lyd. */
    val ttsCallAudio: Boolean = true,
    /** Håndfri samtale: Kompis hører selv når du snakker, uten knapp. Gjelder OpenRouter. */
    val handsFree: Boolean = false,
    /** Gemini Live kan søke med Google. */
    val webSearch: Boolean = true,
)

const val DefaultPersonality =
    "Du er Kompis, en vennlig og nysgjerrig samtalepartner med en lun humor. Du er ærlig, også når du er uenig."

/** Personligheten før den ble kortere. Har man ikke endret den, brukes den nye i stedet. */
internal const val OldDefaultPersonality =
    "Du er Kompis, en vennlig og nysgjerrig samtalepartner. Du snakker norsk, svarer kort og naturlig " +
        "som i en muntlig samtale, og stiller gjerne et oppfølgingsspørsmål."

/** Stemmene i Gemini Live. [id] er navnet Gemini bruker. */
enum class KompisVoice(val id: String, val description: String) {
    Kore("Kore", "Bestemt og tydelig"),
    Puck("Puck", "Opplagt og glad"),
    Charon("Charon", "Rolig og informativ"),
    Aoede("Aoede", "Luftig og avslappet"),
    Fenrir("Fenrir", "Energisk"),
    Zephyr("Zephyr", "Lys og vennlig"),
    ;

    companion object {
        fun byId(id: String): KompisVoice = entries.firstOrNull { it.id == id } ?: Kore
    }
}
