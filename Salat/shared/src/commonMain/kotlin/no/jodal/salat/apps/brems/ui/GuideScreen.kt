package no.jodal.salat.apps.brems.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import no.jodal.salat.NativeBridge
import no.jodal.salat.apps.brems.BremsStore
import no.jodal.salat.apps.brems.appName

/** Hvordan man lager automasjonene i Snarveier med handlingen Brems. */
@Composable
fun GuideScreen(bridge: NativeBridge, store: BremsStore, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        NavBar("Brems", onBack)
        Box(Modifier.padding(horizontal = 4.dp)) { LargeTitle("Oppsett") }
        Text(
            "Snarveier sier fra til Brems når en av appene åpnes. Skal appen vente eller er den sperret, " +
                "hopper Salat fram med en gang. Alt annet stilles inn her i Brems.",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textDim,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(20.dp))
        Status(store)

        Spacer(Modifier.height(28.dp))
        var simple by remember { mutableStateOf(false) }
        Segmented(listOf("Per app (anbefalt)", "Enkel"), if (simple) 1 else 0) { simple = it == 1 }

        Section("1", if (simple) "Én automasjon" else "Én automasjon per app")
        Card(padding = 20.dp) {
            Steps(
                listOfNotNull(
                    "I **Snarveier**, gå til **Automatisering** og trykk **+**.",
                    if (simple) {
                        "Velg **App**, trykk **Velg** og huk av appene, f.eks. Snapchat og TikTok."
                    } else {
                        "Velg **App**, trykk **Velg** og huk av **bare én** app, f.eks. Snapchat."
                    },
                    "Huk av både **Er åpnet** og **Er lukket**. Velg **Kjør umiddelbart** og trykk **Neste**.",
                    "Velg **Ny tom automatisering**, søk etter **Brems** og legg til **Brems**.",
                    "Trykk på **App** i handlingen og skriv navnet, f.eks. **Snapchat**.".takeUnless { simple },
                    "Gjør det samme for hver app du vil ha med.".takeUnless { simple },
                ),
            )
        }
        Footnote(
            if (simple) {
                "Raskest, men Brems vet ikke hvilken app du åpnet. Mål for én app teller ikke, og alle appene deler «To minutter til»."
            } else {
                "Da får hver app sine egne mål, sin egen statistikk og sine egne to minutter. Skriv navnet likt som i målet."
            },
        )

        Section("2", "Kastes ut ved grensen")
        Card(padding = 20.dp) {
            Steps(
                listOf(
                    "Lag en ny automasjon for de samme appene, men huk bare av **Er åpnet**. Velg **Kjør umiddelbart**.",
                    "Legg til **Brems**, trykk på **Åpnet eller lukket** og velg **Tid til grensen**.",
                    "Legg til **Vent** og dra resultatet fra Brems inn som antall sekunder.",
                    "Legg til **Brems** en gang til og velg **Grensen nådd**.",
                ),
            )
        }
        Footnote(
            "Er du fortsatt i appen når grensen per økt er nådd, hopper Salat fram med grensepausen, og appen er låst til den er over. " +
                "Dette er et triks: iOS kan stoppe snarveier som venter lenge. Se i loggen nederst om det virker. " +
                "Virker det ikke, kommer et varsel som før.",
        )

        Spacer(Modifier.height(20.dp))
        Card(padding = 20.dp) {
            Text("Valgfritt", style = MaterialTheme.typography.titleMedium, color = palette.text)
            Spacer(Modifier.height(10.dp))
            Bullets(
                listOf(
                    "**Sperr:** Trykk på **Åpnet eller lukket** i handlingen og velg **Sperr** for å sperre alle appene i noen minutter. Legg den i en automasjon for et klokkeslett, " +
                        "en fokusmodus eller når du kommer på jobb. Hver app kan få to minutter til to ganger, med minst 5 minutter mellom. Ellers kan den ikke oppheves.",
                    "**Status:** Gir **Sperret**, **Pause**, **Fri** eller **Av**, til å bruke videre i egne snarveier.",
                    "**Gamle automasjoner:** Slett dem når de nye er laget, også hvis du bytter fra **Enkel** til **Per app**, ellers teller Brems alt to ganger.",
                ),
            )
        }

        Spacer(Modifier.height(20.dp))
        PrimaryButton("Åpne Snarveier", { bridge.openUrl("shortcuts://") })

        Spacer(Modifier.height(28.dp))
        GroupLabel("Logg")
        Log(store)
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun Section(number: String, title: String) {
    Spacer(Modifier.height(28.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(26.dp).clip(CircleShape).background(palette.accent)) {
            Text(number, style = MaterialTheme.typography.labelLarge, color = palette.onAccent)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = palette.text)
    }
}

/** Om Brems har hørt fra Snarveier, så man ser at oppsettet virker. */
@Composable
private fun Status(store: BremsStore) {
    val last = store.data.opens.lastOrNull()
    val names = store.knownApps()
    Card {
        ListRow(
            title = if (last != null) "Brems hører fra Snarveier" else "Venter på Snarveier",
            icon = if (last != null) Icons.Rounded.CheckCircle else Icons.Rounded.HourglassEmpty,
            iconTint = if (last != null) TileColors.Teal else TileColors.Orange,
            subtitle = if (last != null) "Sist: ${appName(last.app)} åpnet kl. ${clock(last.atMillis)}" else "Lag automasjonen, og åpne en av appene for å teste.",
        )
        if (last != null) {
            Footnote(
                if (names.isEmpty()) "Ingen appnavn ennå." else "Har hørt fra: ${names.joinToString()}.",
                Modifier.padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun Bullets(items: List<String>) {
    val accent = palette.accent
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { item ->
            Text(item.bold(accent), style = MaterialTheme.typography.bodyMedium, color = palette.textDim)
        }
    }
}

@Composable
private fun Steps(steps: List<String>) {
    val accent = palette.accent
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        steps.forEachIndexed { index, step ->
            Row {
                Text("${index + 1}", style = MaterialTheme.typography.titleSmall, color = palette.textFaint, modifier = Modifier.width(22.dp))
                Text(step.bold(accent), style = MaterialTheme.typography.bodyMedium, color = palette.text, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Det siste Brems har hørt fra Snarveier, nyeste først. */
@Composable
private fun Log(store: BremsStore) {
    val entries = store.data.log.asReversed()
    Card(padding = 16.dp) {
        if (entries.isEmpty()) {
            Text("Ingenting ennå.", style = MaterialTheme.typography.bodyMedium, color = palette.textDim)
        }
        entries.forEachIndexed { index, entry ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            Row {
                Text(clock(entry.atMillis, seconds = true), style = MaterialTheme.typography.labelMedium, color = palette.textFaint, modifier = Modifier.width(70.dp))
                Text(entry.text, style = MaterialTheme.typography.bodySmall, color = palette.text, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Gjør **slik** tekst fet, som navnene på knappene i Snarveier. */
private fun String.bold(color: Color) = buildAnnotatedString {
    split("**").forEachIndexed { index, part ->
        if (index % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = color)) { append(part) } else append(part)
    }
}

/** «14:02», eller «14:02:09». */
private fun clock(millis: Long, seconds: Boolean = false): String {
    val time = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault()).time
    fun two(n: Int) = n.toString().padStart(2, '0')
    return "${two(time.hour)}:${two(time.minute)}" + if (seconds) ":${two(time.second)}" else ""
}
