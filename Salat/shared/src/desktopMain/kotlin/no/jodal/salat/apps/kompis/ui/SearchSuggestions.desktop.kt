package no.jodal.salat.apps.kompis.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Forhåndsvisningen har ingen nettvisning. */
@Composable
internal actual fun SearchSuggestions(html: String, dark: Boolean, modifier: Modifier) = Text("Søkeforslag fra Google", modifier)
