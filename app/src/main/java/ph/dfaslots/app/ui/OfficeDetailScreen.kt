@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package ph.dfaslots.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.dfaslots.app.data.DateAvailability
import ph.dfaslots.app.data.Office
import ph.dfaslots.app.data.OfficeSlotState
import ph.dfaslots.app.data.OfficeStatus
import ph.dfaslots.app.data.Timeslot
import ph.dfaslots.app.data.engine.EngineResult
import ph.dfaslots.app.ui.components.BannerTone
import ph.dfaslots.app.ui.components.EmptyState
import ph.dfaslots.app.ui.components.Fmt
import ph.dfaslots.app.ui.components.InfoBanner
import ph.dfaslots.app.ui.components.StatusBadge
import ph.dfaslots.app.ui.theme.LocalAvailabilityColors
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

private sealed interface SlotLoad {
    data object Loading : SlotLoad
    data class Done(val slots: List<Timeslot>) : SlotLoad
    data class Failed(val msg: String) : SlotLoad

    companion object {
        fun from(res: EngineResult<List<Timeslot>>): SlotLoad = when (res) {
            is EngineResult.Success -> Done(res.data)
            is EngineResult.Blocked -> Failed(res.reason)
            is EngineResult.NeedsUnlock -> Failed("One-time verification needed")
            is EngineResult.HttpError -> Failed("HTTP ${res.code}")
            is EngineResult.NetworkError -> Failed(res.error.message ?: "network error")
        }
    }
}

@Composable
fun OfficeDetailScreen(
    vm: SlotsViewModel,
    officeId: String,
    onBack: () -> Unit
) {
    val offices by vm.offices.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val states by vm.slotStates.collectAsStateWithLifecycle()
    val office = offices.firstOrNull { it.id == officeId }
    val st = states[officeId] ?: OfficeSlotState(officeId)

    var expandedDate by remember(officeId) { mutableStateOf<LocalDate?>(null) }
    var slotLoads by remember(officeId) { mutableStateOf<Map<LocalDate, SlotLoad>>(emptyMap()) }

    // Refresh this office when opening, if the data is stale.
    LaunchedEffect(officeId, office?.siteId) {
        val last = st.lastChecked
        val stale = last == null ||
            Duration.between(last, Instant.now()).seconds > 300
        if (office != null && office.siteId.isNotBlank() && stale) {
            vm.checkOne(officeId)
        }
    }

    // Load timeslots when a date is expanded.
    LaunchedEffect(expandedDate, office?.siteId) {
        val d = expandedDate ?: return@LaunchedEffect
        if (office == null || office.siteId.isBlank()) return@LaunchedEffect
        if (!slotLoads.containsKey(d)) {
            slotLoads = slotLoads + (d to SlotLoad.Loading)
            val res = vm.timeslots(officeId, d)
            slotLoads = slotLoads + (d to SlotLoad.from(res))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(office?.name ?: "Office", maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.checkOne(officeId) }) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh this office"
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (office == null) {
            Column(Modifier.padding(padding)) {
                EmptyState(
                    icon = Icons.Rounded.EventBusy,
                    title = "Office not found",
                    body = "This office is no longer in the catalog."
                )
            }
            return@Scaffold
        }

        PullToRefreshBox(
            isRefreshing = st.status == OfficeStatus.CHECKING,
            onRefresh = { vm.checkOne(officeId) }
        ) {
            LazyColumn(
                Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "header") { DetailHeader(office, st, settings.requestedSlots) }

                item(key = "book") { BookButton() }

                if (office.siteId.isBlank()) {
                    item(key = "pending") {
                        InfoBanner(
                            tone = BannerTone.WARN,
                            text = "This office is missing its site ID. Run 'Sync site IDs from DFA site' in Settings once, then check again."
                        )
                    }
                }

                if (st.dates.isEmpty()) {
                    item(key = "nodata") {
                        EmptyState(
                            icon = Icons.Rounded.EventBusy,
                            title = if (st.status == OfficeStatus.CHECKING) "Fetching schedule\u2026"
                            else "No schedule data yet",
                            body = "Pull down to refresh, or run 'Test connection' in Settings."
                        )
                    }
                }

                for ((ym, list) in st.dates.groupBy { YearMonth.from(it.date) }) {
                    item(key = "m-$ym") {
                        Text(
                            Fmt.monthYear.format(ym.atDay(1)),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    }
                    items(list, key = { "d-${it.date}" }) { da ->
                        DateRow(
                            da = da,
                            expanded = expandedDate == da.date,
                            load = slotLoads[da.date],
                            onClick = {
                                expandedDate = if (expandedDate == da.date) null else da.date
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailHeader(office: Office, st: OfficeSlotState, requestedSlots: Int) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(office.name, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(2.dp))
                    Text(office.venue, style = MaterialTheme.typography.bodyMedium)
                }
                StatusBadge(st.status)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                buildString {
                    append(office.region.label)
                    append("  \u00b7  ")
                    append("$requestedSlots applicant(s)")
                    if (st.lastChecked != null) {
                        append("  \u00b7  checked ")
                        append(Fmt.relative(st.lastChecked))
                    }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            if (office.note != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    office.note ?: "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun BookButton() {
    val context = LocalContext.current
    Button(
        onClick = {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.passport.gov.ph/appointment")
                )
            )
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Icon(Icons.Rounded.Language, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Book at passport.gov.ph")
    }
}

@Composable
private fun DateRow(
    da: DateAvailability,
    expanded: Boolean,
    load: SlotLoad?,
    onClick: () -> Unit
) {
    val a = LocalAvailabilityColors.current
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (da.available) a.open else MaterialTheme.colorScheme.surface,
        contentColor = if (da.available) a.openOn else MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Fmt.fullDate.format(da.date), style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (da.available) "Open for booking" else "Fully booked or closed",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Icon(
                    if (da.available) Icons.Rounded.CheckCircle else Icons.Rounded.EventBusy,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    if (expanded) Icons.Rounded.KeyboardArrowUp
                    else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }

            AnimatedVisibility(visible = expanded && da.available) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    when (load) {
                        is SlotLoad.Loading, null -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "Fetching time slots\u2026",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        is SlotLoad.Failed -> {
                            Text(
                                "Couldn't load time slots: ${load.msg}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        is SlotLoad.Done -> {
                            if (load.slots.isEmpty()) {
                                Text(
                                    "No bookable times listed for this date.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    load.slots.forEach { slot ->
                                        AssistChip(
                                            onClick = {},
                                            label = { Text(slot.time) },
                                            leadingIcon = {
                                                Icon(
                                                    if (slot.available) Icons.Rounded.CheckCircle
                                                    else Icons.Rounded.EventBusy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
