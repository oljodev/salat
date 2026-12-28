package no.jodal.salat.apps.life.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import no.jodal.salat.apps.life.LifeSettings
import no.jodal.salat.apps.rise.ui.SectionDivider
import no.jodal.salat.apps.rise.ui.SettingsSection
import no.jodal.salat.apps.rise.ui.SwitchRow

/** En bryter for hvert varsel. */
@Composable
internal fun LifeSettingsScreen(settings: LifeSettings, onChange: (LifeSettings) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(onBack, backLabel = "Life")
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
        ) {
            ScreenTitle("Notifications")
            SettingsSection("Celebrations") {
                SwitchRow("Happy birthday", "On your birthday", settings.birthday) { onChange(settings.copy(birthday = it)) }
                SectionDivider()
                SwitchRow("Every 1,000 days", "Day 10,000, 11,000 and so on", settings.thousandDays) {
                    onChange(settings.copy(thousandDays = it))
                }
                SectionDivider()
                SwitchRow("Every 100 days", "Day 8,800, 8,900 and so on", settings.hundredDays) {
                    onChange(settings.copy(hundredDays = it))
                }
            }
            SettingsSection("Time passing") {
                SwitchRow("Every week", "Each week you have lived", settings.weeks) { onChange(settings.copy(weeks = it)) }
                SectionDivider()
                SwitchRow("Every month", "Each month you have lived", settings.months) { onChange(settings.copy(months = it)) }
                SectionDivider()
                SwitchRow("Every 0.1% of your life", "About once a month", settings.tenthPercent) {
                    onChange(settings.copy(tenthPercent = it))
                }
                SectionDivider()
                SwitchRow("The year's progress", "When the year is 10%, 20% … 90% done", settings.yearProgress) {
                    onChange(settings.copy(yearProgress = it))
                }
            }
            Text(
                "Notifications arrive at 09:00. If you have none at all, check that Salat is allowed to send them in iOS Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
