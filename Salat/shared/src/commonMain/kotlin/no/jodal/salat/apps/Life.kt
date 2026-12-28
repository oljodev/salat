package no.jodal.salat.apps

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassBottom
import no.jodal.salat.MiniApp
import no.jodal.salat.MiniAppIcon
import no.jodal.salat.apps.life.ui.LifeScreen
import no.jodal.salat.ui.SalatColors

val Life = MiniApp(
    title = "Life",
    description = "Hvor mye du har igjen til du blir 80",
    icon = MiniAppIcon.Symbol(Icons.Rounded.HourglassBottom),
    color = SalatColors.Lavender,
    customTopBar = true,
    content = { LifeScreen(it.bridge, onBack = it.onBack) },
)
