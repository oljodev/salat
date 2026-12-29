package no.jodal.salat.apps.life.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.until
import no.jodal.salat.Haptics
import no.jodal.salat.NativeBridge
import no.jodal.salat.apps.life.LifeSpan
import no.jodal.salat.apps.life.LifeStore
import no.jodal.salat.apps.life.LifeUnit
import no.jodal.salat.apps.life.LifeYears
import no.jodal.salat.apps.life.grouped
import no.jodal.salat.apps.life.lifeSpan
import no.jodal.salat.apps.rise.ui.WheelPicker
import no.jodal.salat.ui.BackButton
import no.jodal.salat.ui.LocalDarkTheme
import no.jodal.salat.ui.SalatColors
import no.jodal.salat.ui.pressable
import no.jodal.salat.ui.tint

private enum class Page { Overview, Numbers, Settings, BirthDate }

private val MonthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

@Composable
fun LifeScreen(bridge: NativeBridge, onBack: () -> Unit) {
    var birth by remember { mutableStateOf(LifeStore.birthDate(bridge)) }
    var settings by remember { mutableStateOf(LifeStore.settings(bridge)) }
    var page by remember { mutableStateOf(Page.Overview) }
    val today = remember { LifeStore.now().date }
    val colors = MaterialTheme.colorScheme
    val toOverview = { page = Page.Overview }

    LaunchedEffect(Unit) { LifeStore.sync(bridge) }

    // Surface, så tekst uten egen farge blir lys i mørk modus.
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Crossfade(targetState = if (birth == null) Page.BirthDate else page) { shown ->
            val date = birth
            when {
                shown == Page.BirthDate || date == null -> BirthDateScreen(
                    initial = date,
                    today = today,
                    onBack = onBack,
                    onCancel = if (date != null) toOverview else null,
                    onSave = {
                        LifeStore.saveBirthDate(bridge, it)
                        birth = it
                        page = Page.Overview
                        Haptics.success()
                    },
                )
                shown == Page.Numbers -> NumbersScreen(date, today, onBack = toOverview)
                shown == Page.Settings -> LifeSettingsScreen(
                    settings,
                    onChange = {
                        settings = it
                        LifeStore.saveSettings(bridge, it)
                        Haptics.select()
                    },
                    onBack = toOverview,
                )
                else -> OverviewScreen(
                    date,
                    today,
                    onBack = onBack,
                    onNumbers = { page = Page.Numbers },
                    onEdit = { page = Page.BirthDate },
                    onSettings = { page = Page.Settings },
                )
            }
        }
    }
}

@Composable
internal fun TopBar(onBack: () -> Unit, backLabel: String = "Salat", trailing: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = 8.dp),
    ) {
        BackButton(onBack, label = backLabel)
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun TopBarButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Icon(
        icon,
        contentDescription = description,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.pressable(onClick = onClick).padding(10.dp).size(24.dp),
    )
}

/** Oppsettet: tre hjul for fødselsdatoen. Brukes også når datoen skal endres. */
@Composable
internal fun BirthDateScreen(
    initial: LocalDate?,
    today: LocalDate,
    onBack: () -> Unit,
    onCancel: (() -> Unit)?,
    onSave: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val firstYear = today.year - 110
    var year by remember { mutableStateOf(initial?.year ?: (today.year - 25)) }
    var month by remember { mutableStateOf(initial?.let { it.month.ordinal + 1 } ?: 6) }
    var day by remember { mutableStateOf(initial?.day ?: 15) }
    val days = daysInMonth(year, month)
    val date = LocalDate(year, month, day.coerceAtMost(days))
    val valid = date <= today

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
    ) {
        TopBar(onBack) {
            if (onCancel != null) TextButton(onClick = onCancel) { Text("Cancel") }
        }
        Spacer(Modifier.weight(0.6f))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(88.dp).clip(CircleShape).background(colors.tint(SalatColors.Lavender, LocalDarkTheme.current)),
        ) {
            Icon(Icons.Rounded.Cake, contentDescription = null, tint = colors.onBackground, modifier = Modifier.size(42.dp))
        }
        Text(
            "When were you born?",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = colors.onBackground,
            modifier = Modifier.padding(top = 20.dp, start = 24.dp, end = 24.dp),
        )
        Spacer(Modifier.weight(0.5f))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(colors.surfaceContainer)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Båndet som markerer den valgte raden.
            Box(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(16.dp))
                    .background(SalatColors.Lavender.copy(alpha = 0.28f)),
            )
            Row {
                WheelPicker(days, date.day - 1, { day = it + 1 }, { "${it + 1}" }, Modifier.weight(1f))
                WheelPicker(12, month - 1, { month = it + 1 }, { MonthNames[it] }, Modifier.weight(1f))
                WheelPicker(today.year - firstYear + 1, year - firstYear, { year = firstYear + it }, { "${firstYear + it}" }, Modifier.weight(1.3f))
            }
        }
        val age = if (valid) date.until(today, DateTimeUnit.YEAR).toInt() else 0
        Text(
            if (valid) "That makes you $age ${if (age == 1) "year" else "years"} old" else "That date hasn't happened yet",
            style = MaterialTheme.typography.bodyLarge,
            color = if (valid) colors.onSurfaceVariant else colors.error,
            modifier = Modifier.padding(top = 16.dp),
        )
        Spacer(Modifier.weight(1f))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .pressable(enabled = valid, onClick = { onSave(date) })
                .fillMaxWidth()
                .height(56.dp)
                .clip(CircleShape)
                .background(if (valid) colors.primary else colors.surfaceVariant),
        ) {
            Text(
                if (initial == null) "Show my time" else "Save",
                style = MaterialTheme.typography.titleMedium,
                color = if (valid) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}

private fun daysInMonth(year: Int, month: Int): Int {
    val first = LocalDate(year, month, 1)
    return first.until(first.plus(1, DateTimeUnit.MONTH), DateTimeUnit.DAY).toInt()
}

@Composable
internal fun OverviewScreen(
    birth: LocalDate,
    today: LocalDate,
    onBack: () -> Unit,
    onNumbers: () -> Unit,
    onEdit: () -> Unit,
    onSettings: () -> Unit,
    initialUnit: LifeUnit = LifeUnit.Years,
) {
    val colors = MaterialTheme.colorScheme
    var unit by rememberSaveable { mutableStateOf(initialUnit) }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        TopBar(onBack) {
            TopBarButton(Icons.Rounded.Numbers, "Your numbers", onNumbers)
            TopBarButton(Icons.Rounded.EditCalendar, "Change birth date", onEdit)
            TopBarButton(Icons.Rounded.Settings, "Notification settings", onSettings)
        }
        AnimatedContent(
            targetState = unit,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
            modifier = Modifier.weight(1f),
        ) { shown ->
            LifeGraph(shown, remember(birth, today, shown) { lifeSpan(birth, today, shown) })
        }
        UnitBar(unit, onSelect = { unit = it })
    }
}

/** Tallet som er igjen, og en rute for hver enhet av livet. */
@Composable
private fun LifeGraph(unit: LifeUnit, span: LifeSpan) {
    val colors = MaterialTheme.colorScheme
    val leftColor = if (LocalDarkTheme.current) SalatColors.Leaf else colors.primary
    val livedColor = colors.outlineVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
    ) {
        Text(
            grouped(span.left),
            fontSize = 72.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
        )
        Text(
            "${if (span.left == 1) unit.one else unit.many} left until you turn $LifeYears",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurfaceVariant,
        )
        LifeGrid(unit, span, leftColor, livedColor, Modifier.weight(1f).fillMaxWidth().padding(vertical = 20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Legend(livedColor, "${grouped(span.lived)} lived")
            Legend(leftColor, "${grouped(span.left)} left")
        }
        Text(
            "One square is one ${unit.one} · ${(span.fractionLived * 100).toInt()}% lived",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
        )
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun LifeGrid(unit: LifeUnit, span: LifeSpan, leftColor: Color, livedColor: Color, modifier: Modifier) {
    val nowColor = SalatColors.Orange
    // Ruter som er gått fylles inn når grafen vises.
    val filled = remember { Animatable(0f) }
    LaunchedEffect(span) { filled.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }

    Canvas(modifier) {
        val columns = when (unit) {
            LifeUnit.Years -> 8
            // To år per rad.
            LifeUnit.Months -> 24
            else -> ceil(sqrt(span.total * size.width / size.height)).toInt()
        }
        val rows = (span.total + columns - 1) / columns
        val cell = min(size.width / columns, size.height / rows)
        val square = cell * 0.78f
        val left = (size.width - cell * columns) / 2
        val top = (size.height - cell * rows) / 2
        val shownLived = (span.lived * filled.value).toInt()
        fun center(index: Int) = Offset(left + (index % columns + 0.5f) * cell, top + (index / columns + 0.5f) * cell)

        // Punkter i bolker i stedet for én rektangel-tegning per rute, siden det er nesten 30 000 dager.
        fun squares(from: Int, to: Int, color: Color) {
            if (to <= from) return
            if (unit == LifeUnit.Days) {
                drawPoints(List(to - from) { center(from + it) }, PointMode.Points, color, strokeWidth = square, cap = StrokeCap.Square)
                return
            }
            val radius = CornerRadius(square * 0.25f)
            for (i in from until to) {
                drawRoundRect(color, center(i) - Offset(square / 2, square / 2), Size(square, square), radius)
            }
        }
        squares(0, shownLived, livedColor)
        squares(shownLived, span.total, leftColor)
        // Ruta man er i nå.
        if (span.lived < span.total) {
            val now = if (unit == LifeUnit.Days) maxOf(square, 5.dp.toPx()) else square
            drawRoundRect(nowColor, center(span.lived) - Offset(now / 2, now / 2), Size(now, now), CornerRadius(now * 0.25f))
        }
    }
}

/** Den lille linja nederst for å bytte mellom dager, uker, måneder og år. */
@Composable
private fun UnitBar(selected: LifeUnit, onSelect: (LifeUnit) -> Unit) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        Modifier
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainer)
            .padding(4.dp),
    ) {
        val width = maxWidth / LifeUnit.entries.size
        val offset by animateDpAsState(width * selected.ordinal, spring(dampingRatio = 0.8f, stiffness = 500f))
        Box(Modifier.offset(x = offset).width(width).fillMaxHeight().clip(CircleShape).background(colors.primaryContainer))
        Row(Modifier.fillMaxSize()) {
            LifeUnit.entries.forEach { unit ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressable(onClick = { onSelect(unit) }, haptic = Haptics::select),
                ) {
                    Text(
                        unit.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (unit == selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
