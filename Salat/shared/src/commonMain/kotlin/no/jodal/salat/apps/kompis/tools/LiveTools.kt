package no.jodal.salat.apps.kompis.tools

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.*
import no.jodal.salat.apps.kompis.VoicePrompt

/**
 * Klokka, for Gemini Live. En samtale kan vare lenge, så tiden kan ikke bare stå i instruksjonene.
 */
class TimeTool(private val now: () -> LocalDateTime) : KompisTool {
    override val name = "current_time"
    override val description = "Gir dato, ukedag, klokkeslett og tidssone akkurat nå."
    override val parameters = buildJsonObject {
        put("type", "object")
        put("properties", JsonObject(emptyMap()))
    }
    override val promptHint = "Kall alltid denne før du regner ut tider som «om ti minutter» eller «i morgen»."
    override suspend fun execute(args: JsonObject): ToolResult {
        val time = now()
        return ToolResult("$time. Det er ${VoicePrompt.formatNow(time)}. Tidssone: ${TimeZone.currentSystemDefault().id}.")
    }
}

/** Verktøyene slik Gemini Live vil ha dem i `functionDeclarations`. */
internal fun liveDeclarations(tools: List<KompisTool>): JsonArray = JsonArray(tools.map { tool ->
    buildJsonObject {
        put("name", tool.name)
        put("description", tool.description)
        // Gemini venter på resultatet, så den ikke sier at noe er gjort før det er det.
        put("behavior", "BLOCKING")
        // Et objekt uten felt utelates, siden et tomt skjema kan bli avvist.
        if (!(tool.parameters["properties"] as? JsonObject).isNullOrEmpty()) put("parameters", geminiSchema(tool.parameters))
    }
})

/** Gjør om JSON Schema til utvalget Gemini dokumenterer: én type, `nullable`, og ingen `additionalProperties`. */
internal fun geminiSchema(schema: JsonObject): JsonObject = buildJsonObject {
    for ((key, value) in schema) when (key) {
        "additionalProperties" -> Unit
        "type" -> {
            val types = if (value is JsonArray) value.map { it.jsonPrimitive.content } else listOf(value.jsonPrimitive.content)
            put("type", types.first { it != "null" }.uppercase())
            if ("null" in types) put("nullable", true)
        }
        // Nøklene her er navn på felt, og et felt kan godt hete «type».
        "properties" -> put("properties", JsonObject(value.jsonObject.mapValues { geminiSchema(it.value.jsonObject) }))
        "items" -> put("items", geminiSchema(value.jsonObject))
        else -> put(key, value)
    }
}
