package no.jodal.salat.apps.kompis.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import no.jodal.salat.Haptics
import no.jodal.salat.apps.kompis.DefaultPersonality
import no.jodal.salat.apps.kompis.KompisEngine
import no.jodal.salat.apps.kompis.KompisStore
import no.jodal.salat.apps.kompis.KompisVoice
import no.jodal.salat.apps.kompis.SearchUsage
import no.jodal.salat.apps.kompis.parsePriceLimit
import no.jodal.salat.apps.kompis.validPriceLimit
import no.jodal.salat.apps.rise.ui.SectionDivider
import no.jodal.salat.apps.rise.ui.SettingsSection
import no.jodal.salat.apps.rise.ui.SwitchRow
import no.jodal.salat.ui.pressable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KompisSettingsSheet(store: KompisStore, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        KompisSettingsContent(store) { save ->
            save()
            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
        }
    }
}

/** Innholdet i [KompisSettingsSheet]. [onClose] kalles med det som skal skje før arket lukkes. */
@Composable
fun KompisSettingsContent(store: KompisStore, onClose: (save: () -> Unit) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var apiKey by remember { mutableStateOf(store.apiKey) }
    var openRouterKey by remember { mutableStateOf(store.openRouterKey) }
    var draft by remember { mutableStateOf(store.data.settings) }
    var maxInput by remember { mutableStateOf(draft.llmRouting.maxInput?.toString().orEmpty()) }
    var maxOutput by remember { mutableStateOf(draft.llmRouting.maxOutput?.toString().orEmpty()) }
    val validPrices = validPriceLimit(maxInput) && validPriceLimit(maxOutput)
    val engine = KompisEngine.byId(draft.engine)
    // Ligger her og ikke under OpenRouter, så listene ikke hentes på nytt når man bytter fram og tilbake.
    val catalogs = rememberOpenRouterCatalogs(store, openRouterKey, enabled = engine == KompisEngine.OpenRouter)

    val scroll = rememberScrollState()
    LaunchedEffect(engine) { scroll.animateScrollTo(0) }

    fun save() {
        store.saveApiKey(apiKey)
        store.saveOpenRouterKey(openRouterKey)
        // Ugyldige prisgrenser stopper bare lagring for OpenRouter. Ellers beholdes de gamle.
        val routing = if (validPrices) {
            draft.llmRouting.copy(maxInput = parsePriceLimit(maxInput), maxOutput = parsePriceLimit(maxOutput))
        } else {
            draft.llmRouting
        }
        store.update {
            it.copy(settings = draft.copy(personality = draft.personality.trim().ifEmpty { DefaultPersonality }, llmRouting = routing))
        }
    }

    // Fast høyde, så arket ikke hopper når man bytter motor.
    Column(Modifier.fillMaxHeight(0.94f)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            TextButton(onClick = { onClose {} }) { Text("Avbryt", style = MaterialTheme.typography.bodyLarge) }
            Text("Innstillinger", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            TextButton(enabled = validPrices || engine == KompisEngine.GeminiLive, onClick = { onClose(::save) }) {
                Text("Lagre", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            }
        }

        // Bryteren står fast over det som ruller.
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SlidingSwitch(KompisEngine.entries.map { it.label }, engine.ordinal) { draft = draft.copy(engine = KompisEngine.entries[it].id) }
            Text(
                when (engine) {
                    KompisEngine.GeminiLive -> "Én modell hører og snakker. Bare snakk i vei."
                    KompisEngine.OpenRouter -> "Velg selv modellene som hører, tenker og snakker."
                } + if (engine != store.engine) " Gjelder fra neste samtale." else "",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                minLines = 2,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            AnimatedContent(
                targetState = engine,
                transitionSpec = {
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(tween(260)) { direction * it / 6 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(260)) { -direction * it / 6 } + fadeOut(tween(160)))
                },
            ) { shown ->
                Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    when (shown) {
                        KompisEngine.GeminiLive -> {
                            KeySection("Gemini-nøkkel", apiKey, "https://aistudio.google.com/apikey") { apiKey = it }
                            SettingsSection("Nettsøk") {
                                SwitchRow(
                                    "Søk med Google",
                                    "${store.searchesThisMonth} av ${SearchUsage.MonthlyLimit} søk brukt i Kompis denne måneden. Søk slås av når grensen er nådd.",
                                    draft.webSearch,
                                ) { draft = draft.copy(webSearch = it) }
                            }
                            SettingsSection("Stemme") {
                                KompisVoice.entries.forEachIndexed { index, voice ->
                                    if (index > 0) SectionDivider()
                                    RadioRow(voice.id, voice.description, selected = KompisVoice.byId(draft.voice) == voice) {
                                        draft = draft.copy(voice = voice.id)
                                    }
                                }
                            }
                        }
                        KompisEngine.OpenRouter -> {
                            KeySection("OpenRouter-nøkkel", openRouterKey, "https://openrouter.ai/settings/keys") { openRouterKey = it }
                            SettingsSection("Slik snakker du") {
                                SlidingSwitch(listOf("Hold inne", "Håndfri"), if (draft.handsFree) 1 else 0) { draft = draft.copy(handsFree = it == 1) }
                                Text(
                                    if (draft.handsFree) "Kompis hører når du snakker og når du er ferdig. Du kan avbryte den."
                                    else "Hold inne knappen mens du snakker.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            OpenRouterModels(catalogs, draft) { draft = it }
                            AdvancedSection(forceOpen = !validPrices) {
                                ProviderSettings(store, openRouterKey, draft) { draft = it }
                                SectionDivider()
                                Text("Makspris for språkmodellen", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "USD per million tokens. Tomt betyr ingen grense, 0 betyr bare gratis. Finnes ingen leverandør innenfor grensen, får du en feil i stedet for et dyrere svar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                                PriceLimit("Tokens inn", maxInput) { maxInput = it }
                                PriceLimit("Tokens ut", maxOutput) { maxOutput = it }
                            }
                        }
                    }
                }
            }

            SettingsSection("Personlighet") {
                BasicTextField(
                    value = draft.personality,
                    onValueChange = { draft = draft.copy(personality = it) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                )
                if (draft.personality != DefaultPersonality) {
                    TextButton(onClick = { draft = draft.copy(personality = DefaultPersonality) }) { Text("Tilbakestill") }
                }
            }

            Text(
                "Nøklene lagres i nøkkelringen, og samtalene bare på telefonen.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
            )
        }
    }
}

/** Valg mellom noen få alternativer, der markeringen glir over til det man velger. */
@Composable
private fun SlidingSwitch(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val position by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.8f, stiffness = 500f))
    BoxWithConstraints(Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(colors.surfaceVariant).padding(4.dp)) {
        val width = maxWidth / options.size
        Box(Modifier.offset { IntOffset((width.toPx() * position).roundToInt(), 0) }.width(width).fillMaxHeight().clip(CircleShape).background(colors.primary))
        Row(Modifier.fillMaxSize().selectableGroup()) {
            options.forEachIndexed { index, option ->
                val isSelected = index == selected
                val color by animateColorAsState(if (isSelected) colors.onPrimary else colors.onSurfaceVariant)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(
                        selected = isSelected,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                        onClick = {
                            if (!isSelected) {
                                Haptics.tap()
                                onSelect(index)
                            }
                        },
                    ),
                ) { Text(option, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun KeySection(title: String, value: String, url: String, onValueChange: (String) -> Unit) {
    val uriHandler = LocalUriHandler.current
    SettingsSection(title) {
        KeyField(value, onValueChange)
        if (value.isBlank()) {
            SectionDivider()
            SettingRow("Lag en nøkkel", "") { uriHandler.openUri(url) }
        }
    }
}

/** Det de fleste ikke trenger å se. [forceOpen] viser det likevel, når noe der må rettes. */
@Composable
private fun AdvancedSection(forceOpen: Boolean, content: @Composable ColumnScope.() -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val open = expanded || forceOpen
    val rotation by animateFloatAsState(if (open) 180f else 0f)
    SettingsSection(null) {
        // Alt i samme kolonne, så mellomrommet også glir ut og inn.
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().pressable(onClick = { expanded = !open }, pressedScale = 0.98f),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Avansert", style = MaterialTheme.typography.bodyLarge)
                    Text("Leverandører og makspris", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = if (open) "Skjul" else "Vis",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(rotation),
                )
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
            }
        }
    }
}

/** Et felt for en API-nøkkel, skjult til man trykker på øyet. */
@Composable
private fun KeyField(value: String, onValueChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var showKey by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, fontFamily = FontFamily.Monospace),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text("Lim inn nøkkelen her", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                    }
                    inner()
                }
            },
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(32.dp).clip(CircleShape).clickable { showKey = !showKey },
        ) {
            Icon(
                if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = if (showKey) "Skjul nøkkelen" else "Vis nøkkelen",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** En rad med tittel og beskrivelse, og en rund avkrysning til høyre. */
@Composable
private fun RadioRow(title: String, description: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().pressable(onClick = onClick, pressedScale = 0.98f),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        RadioDot(selected)
    }
}
