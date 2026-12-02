package no.jodal.salat.apps.kompis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import no.jodal.salat.apps.kompis.*
import no.jodal.salat.apps.rise.ui.SectionDivider
import no.jodal.salat.apps.rise.ui.SettingsSection
import no.jodal.salat.ui.pressable

/** Avbrutte hentinger får ikke overskrive et nyere modell-/nøkkelvalg. */
private suspend fun fetchCatalog(store: KompisStore, key: String, path: String): Pair<String?, String?> =
    suspendCancellableCoroutine { continuation ->
        store.openRouterGet(path, key.trim()) { body, error ->
            if (continuation.isActive) continuation.resume(body to error)
        }
    }

/** Modellene for ett av de tre stegene, hentet fra OpenRouter. */
internal class Catalog(val path: String, cached: List<OpenRouterModel>) {
    var models by mutableStateOf(cached)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var retries by mutableIntStateOf(0)

    /** Nøkkelen listen sist ble hentet med. */
    var loadedKey: String? = null
}

internal class OpenRouterCatalogs {
    val stt = Catalog(OpenRouter.SttModelsPath, emptyList())
    val llm = Catalog(OpenRouter.LlmModelsPath, ModelCache.llm)
    val tts = Catalog(OpenRouter.TtsModelsPath, ModelCache.tts)
}

/** Henter modellene når [enabled], og bare på nytt når nøkkelen er endret. */
@Composable
internal fun rememberOpenRouterCatalogs(store: KompisStore, key: String, enabled: Boolean): OpenRouterCatalogs {
    val catalogs = remember { OpenRouterCatalogs() }
    for (catalog in listOf(catalogs.stt, catalogs.llm, catalogs.tts)) {
        LaunchedEffect(catalog, key.trim(), enabled, catalog.retries) {
            catalog.loading = false
            if (!enabled || catalog.loadedKey == key.trim()) return@LaunchedEffect
            catalog.error = null
            if (key.isBlank()) {
                catalog.models = emptyList()
                catalog.error = "Legg inn en OpenRouter-nøkkel først."
                return@LaunchedEffect
            }
            catalog.loading = true
            delay(500)
            val (body, failure) = fetchCatalog(store, key, catalog.path)
            val parsed = body?.let { runCatching { OpenRouter.parseModels(it) }.getOrNull() }
            catalog.loading = false
            if (parsed == null) {
                catalog.models = emptyList()
                catalog.error = failure ?: "Kunne ikke hente modeller."
                return@LaunchedEffect
            }
            catalog.models = parsed
            catalog.loadedKey = key.trim()
            when (catalog.path) {
                OpenRouter.LlmModelsPath -> ModelCache.llm = parsed
                OpenRouter.TtsModelsPath -> ModelCache.tts = parsed
            }
        }
    }
    return catalogs
}

@Composable
internal fun OpenRouterModels(catalogs: OpenRouterCatalogs, settings: KompisSettings, onChange: (KompisSettings) -> Unit) {
    var voicePicker by remember { mutableStateOf(false) }
    SettingsSection("Modeller") {
        ModelSetting("Tale til tekst", catalogs.stt, settings.sttModel) { onChange(settings.copy(sttModel = it)) }
        SectionDivider()
        ModelSetting("Språkmodell", catalogs.llm, settings.llmModel) { onChange(settings.copy(llmModel = it, llmProviders = emptyList())) }
        SectionDivider()
        ModelSetting("Tekst til tale", catalogs.tts, settings.ttsModel) { onChange(settings.copy(ttsModel = it)) }
    }

    val voices = catalogs.tts.models.firstOrNull { it.id == settings.ttsModel }?.voices.orEmpty().sortedBy { !isNorwegianVoice(it) }
    val voice = settings.ttsVoices[settings.ttsModel] ?: voices.firstOrNull()
    SettingsSection("Språk og stemme") {
        ChoiceMenu("Du snakker", SttLanguage.byId(settings.sttLanguage).label, SttLanguage.entries.map { it.id to it.label }) {
            onChange(settings.copy(sttLanguage = it))
        }
        if (voices.isNotEmpty()) {
            SectionDivider()
            SettingRow("Stemme", voice.orEmpty()) { voicePicker = true }
        }
        SectionDivider()
        OutlinedTextField(
            value = settings.ttsInstructions,
            onValueChange = { onChange(settings.copy(ttsInstructions = it)) },
            label = { Text("Stemmens stil") }, placeholder = { Text("For eksempel varm og rolig") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Hint("Bare noen stemmemodeller bruker stilen.")
    }
    if (voicePicker) ChoiceSheet(
        title = "Velg stemme", options = voices, selected = voice,
        highlight = { if (isNorwegianVoice(it)) "Norsk" else null },
        onSelect = { onChange(settings.copy(ttsVoices = settings.ttsVoices + (settings.ttsModel to it))) },
        onDismiss = { voicePicker = false },
    )
}

@Composable
private fun ModelSetting(title: String, catalog: Catalog, selected: String, onSelect: (String) -> Unit) {
    var picker by remember { mutableStateOf(false) }
    SettingRow(title, catalog.models.firstOrNull { it.id == selected }?.shortName ?: selected.substringAfter('/')) { picker = true }
    if (picker) ModelSheet(
        models = catalog.models, isLoading = catalog.loading, error = catalog.error, selectedId = selected,
        averageMillis = { null }, onRetry = { catalog.retries++ }, onSelect = { if (it != selected) onSelect(it) },
        onDismiss = { picker = false },
    )
}

/** En rad med [title] til venstre og valget til høyre. */
@Composable
internal fun SettingRow(title: String, value: String, icon: ImageVector = Icons.Rounded.ChevronRight, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().pressable(onClick = onClick, pressedScale = 0.98f).heightIn(min = 32.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun ProviderSettings(store: KompisStore, key: String, settings: KompisSettings, onChange: (KompisSettings) -> Unit) {
    val routing = settings.llmRouting
    ChoiceMenu("Leverandør", when (routing.strategy) {
        "latency" -> "Lavest latency"
        "price" -> "Lavest pris"
        "auto" -> "OpenRouter velger"
        else -> "Min rekkefølge"
    }, listOf("auto" to "OpenRouter velger", "latency" to "Lavest latency", "price" to "Lavest pris", "manual" to "Min rekkefølge")) {
        onChange(settings.copy(llmRouting = routing.copy(strategy = it)))
    }
    if (routing.strategy == "auto") {
        Hint("OpenRouter balanserer pris, fart og tilgjengelighet. Prisgrensene under gjelder fortsatt.")
        return
    }
    var providers by remember { mutableStateOf(emptyList<OpenRouterProvider>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(settings.llmModel, key.trim(), retry) {
        providers = emptyList()
        error = null
        loading = false
        if (key.isBlank()) { error = "Legg inn OpenRouter-nøkkelen for å hente leverandører."; return@LaunchedEffect }
        loading = true
        delay(500)
        val (body, failure) = fetchCatalog(store, key, OpenRouter.endpointsPath(settings.llmModel))
        val parsed = body?.let { runCatching { OpenRouter.parseProviders(it) }.getOrNull() }
        providers = parsed.orEmpty()
        error = if (parsed == null) failure ?: "Kunne ikke hente leverandører." else null
        loading = false
    }
    val order = settings.llmProviders
    Hint(if (routing.strategy == "manual") "Velg leverandører og flytt dem opp eller ned. Bare de valgte brukes, i denne rekkefølgen. Uten valg bestemmer OpenRouter."
        else "OpenRouter prioriterer ${if (routing.strategy == "latency") "lav ventetid til første token" else "lav pris"}. Velg leverandører under for å begrense utvalget; uten valg brukes alle tilgjengelige.")
    order.forEachIndexed { index, slug ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text((if (routing.strategy == "manual") "${index + 1}. " else "") + (providers.firstOrNull { it.slug == slug }?.name ?: slug), Modifier.weight(1f))
            if (routing.strategy == "manual") {
                IconButton(enabled = index > 0, onClick = {
                    val reordered = order.toMutableList().apply { add(index - 1, removeAt(index)) }
                    onChange(settings.copy(llmProviders = reordered))
                }) { Icon(Icons.Rounded.ArrowUpward, "Flytt $slug opp") }
                IconButton(enabled = index < order.lastIndex, onClick = {
                    val reordered = order.toMutableList().apply { add(index + 1, removeAt(index)) }
                    onChange(settings.copy(llmProviders = reordered))
                }) { Icon(Icons.Rounded.ArrowDownward, "Flytt $slug ned") }
            }
            IconButton(onClick = { onChange(settings.copy(llmProviders = order - slug)) }) { Icon(Icons.Rounded.Close, "Fjern $slug") }
        }
    }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Skjul leverandører" else "Velg leverandører") }
    if (expanded) {
        if (loading) Hint("Henter leverandører …")
        error?.let { Hint(it); TextButton(onClick = { retry++ }) { Text("Prøv igjen") } }
        providers.filter { it.slug !in order }.forEach { provider ->
            TextButton(onClick = { onChange(settings.copy(llmProviders = order + provider.slug)) }) { Text("+ ${provider.name}") }
        }
        if (!loading && error == null && providers.isEmpty()) Hint("Ingen leverandører ble oppgitt for denne modellen.")
    }
}

@Composable
internal fun ChoiceMenu(label: String, selected: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        SettingRow(label, selected, Icons.Rounded.UnfoldMore) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            options.forEach { (id, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { open = false; onSelect(id) }) }
        }
    }
}

@Composable
internal fun PriceLimit(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        placeholder = { Text("Ingen grense") }, singleLine = true,
        isError = !validPriceLimit(value),
        supportingText = { if (!validPriceLimit(value)) Text("Skriv et tall som er 0 eller større.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Hint(text: String) { Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
