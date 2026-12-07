@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ph.dfaslots.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.dfaslots.app.DfaSlotsApp
import ph.dfaslots.app.data.engine.EngineStatus
import ph.dfaslots.app.data.settings.EngineMode
import ph.dfaslots.app.ui.components.BannerTone
import ph.dfaslots.app.ui.components.EngineStatusPill
import ph.dfaslots.app.ui.components.Fmt
import ph.dfaslots.app.ui.components.InfoBanner
import ph.dfaslots.app.ui.components.SectionLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    vm: SlotsViewModel,
    onOpenUnlock: () -> Unit
) {
    val context = LocalContext.current
    val container = (context.applicationContext as DfaSlotsApp).container
    val settings by vm.settings.collectAsStateWithLifecycle()
    val engineStatus by vm.engineStatus.collectAsStateWithLifecycle()
    val offices by vm.offices.collectAsStateWithLifecycle()
    val busy by vm.busyAction.collectAsStateWithLifecycle()
    val testResult by vm.testResult.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> vm.setNotifyEnabled(granted) }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        LazyColumn(
            Modifier
                .padding(padding)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SectionLabel("Connection") }

            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    EngineMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = settings.engineMode == mode,
                            onClick = { vm.setEngineMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = EngineMode.entries.size
                            )
                        ) {
                            Text(mode.label, maxLines = 1)
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EngineStatusPill(engineStatus)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when (settings.engineMode) {
                            EngineMode.AUTO -> "Direct first, then the in-app browser engine as fallback."
                            EngineMode.DIRECT -> "Only direct API calls."
                            EngineMode.WEBVIEW -> "Only the in-app browser engine (most reliable)."
                            EngineMode.DEMO -> "Sample data - great for exploring, not live."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = { vm.testConnection() }, enabled = !busy) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Test connection")
                        }
                    }
                    if (engineStatus is EngineStatus.NeedsUnlock) {
                        Button(onClick = onOpenUnlock) {
                            Text("Verify now")
                        }
                    }
                }
            }

            testResult?.let { result ->
                item { InfoBanner(BannerTone.INFO, result) }
            }

            item { SectionLabel("Checking") }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Number of applicants", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Slots are checked for this many people, same as the DFA form.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = { vm.setRequestedSlots(settings.requestedSlots - 1) },
                                enabled = settings.requestedSlots > 1
                            ) { Icon(Icons.Rounded.Remove, contentDescription = "Fewer") }
                            Text(
                                "${settings.requestedSlots}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            IconButton(
                                onClick = { vm.setRequestedSlots(settings.requestedSlots + 1) },
                                enabled = settings.requestedSlots < 5
                            ) { Icon(Icons.Rounded.Add, contentDescription = "More") }
                        }
                    }
                }
            }

            item {
                Column(Modifier.padding(top = 4.dp)) {
                    Text("Appointment window", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 6, 12).forEach { months ->
                            FilterChip(
                                selected = settings.windowMonths == months,
                                onClick = { vm.setWindowMonths(months) },
                                label = { Text("$months mo") }
                            )
                        }
                    }
                }
            }

            item {
                Column(Modifier.padding(top = 4.dp)) {
                    Text("Auto-refresh on dashboard", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Off", 1 to "1 min", 5 to "5 min", 15 to "15 min", 30 to "30 min")
                            .forEach { (min, label) ->
                                FilterChip(
                                    selected = settings.refreshIntervalMin == min,
                                    onClick = { vm.setRefreshInterval(min) },
                                    label = { Text(label) }
                                )
                            }
                    }
                }
            }

            item { SectionLabel("Alerts") }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Notify me when slots open", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Background check every ${maxOf(settings.refreshIntervalMin, 15)} min " +
                                "(WorkManager minimum is 15 min).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.notifyEnabled,
                        onCheckedChange = { want ->
                            if (!want) {
                                vm.setNotifyEnabled(false)
                            } else if (Build.VERSION.SDK_INT >= 33 &&
                                !container.notifier.hasPermission()
                            ) {
                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                vm.setNotifyEnabled(true)
                            }
                        }
                    )
                }
            }

            item { SectionLabel("Site catalog") }

            item {
                Column {
                    Text(
                        "${offices.size} offices bundled (${offices.count { it.siteId.isBlank() }} pending live sync)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { vm.syncSiteIds() }, enabled = !busy) {
                        if (busy) {
                            CircularProgressIndicator(
                                Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Sync site IDs from DFA site")
                    }
                    if (settings.lastSyncAt > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Last sync: " + DateTimeFormatter.ofPattern("MMM d, h:mm a")
                                .withZone(ZoneId.systemDefault())
                                .format(Instant.ofEpochMilli(settings.lastSyncAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            message?.let { m ->
                item { InfoBanner(BannerTone.WARN, m, actionLabel = "OK", onAction = { vm.consumeMessage() }) }
            }

            item { SectionLabel("About") }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("DFA Slots PH", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(8.dp))
                        AboutText(
                            "Unofficial helper. It reads availability from the DFA Online " +
                                "Passport Appointment System (passport.gov.ph) - the same data the " +
                                "official site shows when you pick a site and date."
                        )
                        AboutText(
                            "Passport appointments are FREE and can only be made through the " +
                                "official website. Never use fixers or paid booking services."
                        )
                        AboutText(
                            "If the site shows a security check, complete it once in the app " +
                                "(Verify now) - the app then continues automatically."
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutText(text: String) {
    Spacer(Modifier.height(6.dp))
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
