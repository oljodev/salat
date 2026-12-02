package no.jodal.salat.apps.kompis

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class SearchSource(val title: String, val uri: String)

/**
 * Det Gemini fant med Google. Vilkårene lar oss lagre teksten i svaret som historikk, men ikke lenkene
 * og forslagene, så dette ligger bare i minnet.
 */
data class SearchResult(
    val queries: List<String> = emptyList(),
    val sources: List<SearchSource> = emptyList(),
    /** Søkeforslagene fra Google, som HTML. De må vises sammen med svaret, uendret. */
    val suggestionsHtml: String? = null,
) {
    val isEmpty: Boolean get() = sources.isEmpty() && suggestionsHtml == null

    /** Gemini kan sende resultatet i flere biter, og det samme flere ganger. */
    operator fun plus(other: SearchResult) = SearchResult(
        queries = (queries + other.queries).distinct(),
        sources = (sources + other.sources).distinctBy { it.uri },
        suggestionsHtml = other.suggestionsHtml ?: suggestionsHtml,
    )

    companion object {
        /** Leser `groundingMetadata` fra Gemini. */
        fun parse(metadataJson: String): SearchResult? {
            val root = runCatching { Json.parseToJsonElement(metadataJson) }.getOrNull() as? JsonObject ?: return null
            fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            return SearchResult(
                queries = (root["webSearchQueries"] as? JsonArray).orEmpty()
                    .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }.distinct(),
                sources = (root["groundingChunks"] as? JsonArray).orEmpty().mapNotNull { chunk ->
                    val web = (chunk as? JsonObject)?.get("web") as? JsonObject ?: return@mapNotNull null
                    val uri = web.text("uri")?.takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: return@mapNotNull null
                    SearchSource(web.text("title") ?: uri, uri)
                }.distinctBy { it.uri },
                suggestionsHtml = (root["searchEntryPoint"] as? JsonObject)?.text("renderedContent"),
            )
        }
    }
}

/**
 * Søkene i Kompis i én måned. Google gir 5000 gratis i måneden, delt med andre prosjekter og apper som
 * bruker samme konto, så Kompis stopper litt før.
 */
@Serializable
data class SearchUsage(val month: String = "", val count: Int = 0) {
    fun countIn(month: String): Int = if (month == this.month) count else 0

    fun add(month: String, searches: Int) = SearchUsage(month, countIn(month) + searches)

    companion object {
        const val MonthlyLimit = 4000
    }
}
