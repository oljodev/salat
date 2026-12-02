package no.jodal.salat.apps.kompis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import no.jodal.salat.apps.kompis.SearchResult

/** Søkeforslagene fra Google, vist uendret. Lenkene åpnes i nettleseren. */
@Composable
internal expect fun SearchSuggestions(html: String, dark: Boolean, modifier: Modifier)

/** Kildene og søkeforslagene som hører til et svar. */
@Composable
internal fun SearchResultView(result: SearchResult, dark: Boolean, modifier: Modifier = Modifier) {
    if (result.isEmpty) return
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (result.sources.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                result.sources.forEach { source ->
                    Text(
                        source.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (dark) Color.White else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .clip(CircleShape)
                            .background(if (dark) KompisPalette.NightSurface else colors.surfaceVariant)
                            .clickable { uriHandler.openUri(source.uri) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
        result.suggestionsHtml?.let { SearchSuggestions(it, dark, Modifier.fillMaxWidth().height(60.dp)) }
    }
}
