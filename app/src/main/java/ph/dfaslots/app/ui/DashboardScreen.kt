@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ph.dfaslots.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ph.dfaslots.app.DfaSlotsApp
import ph.dfaslots.app.data.Office
import ph.dfaslots.app.data.OfficeSlotState
import ph.dfaslots.app.data.OfficeStatus
import ph.dfaslots.app.data.SlotEvent
import ph.dfaslots.app.data.engine.EngineStatus
import ph.dfaslots.app.ui.components.BannerTone
import ph.dfaslots.app.ui.components.EmptyState
import ph.dfaslots.app.ui.components.EngineStatusPill
import ph.dfaslots.app.ui.components.Fmt
import ph.dfaslots.app.ui.components.InfoBanner
import ph.dfaslots.app.ui.components.PulsingDot
import ph.dfaslots.app.ui.components.ShimmerOfficeCard
import ph.dfaslots.app.ui.components.StatusBadge
import ph.dfaslots.app.ui.theme.LocalAvailabilityColors
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

@Composable
fun DashboardScreen(
    vm: SlotsViewModel,
    onOpenOffice: (String) -> Unit,
    onOpenLocations: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUnlock: () -> Unit
) {
    val context = LocalContext.current
    val container = (context.applicationContext as DfaSlotsApp).container

    val offices by vm.offices.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val states by vm.slotStates.collectAsStateWithLifecycle()
    val engineStatus by vm.engineStatus.collectAsStateWithLifecycle()
    val isChecking by vm.isChecking.collectAsStateWithLifecycle()
    val lastCheck by vm.lastCheckAt.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) vm.consumeMessage()
    }

    // Initial check on first visit.
    LaunchedEffect(Unit) {
        if (!vm.repository.hasCheckedOnce) vm.checkNow()
    }

    PullToRefreshBox(isRefreshing = isChecking, onRefresh = { vm.checkNow() }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header") {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "DFA Slots PH",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f)
                        )
                        EngineStatusPill(engineStatus)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Last checked ${Fmt.relative(lastCheck)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (settings.refreshIntervalMin > 0) {
                            NextRefreshText(lastCheck, settings.refreshIntervalMin)
                        }
                        IconButton(onClick = { vm.checkNow() }) {
                            SpinningRefresh(isChecking)
                        }
                    }
                }
            }

            if (engineStatus is EngineStatus.NeedsUnlock) {
                item(key = "unlock") {
                    InfoBanner(
                        tone = BannerTone.WARN,
                        text = "passport.gov.ph asks for a one-time security check before slot queries.",
                        actionLabel = "Verify",
                        onAction = onOpenUnlock
                    )
                }
            }

            if (settings.notifyEnabled && !container.notifier.hasPermission() &&
                !container.notifier.areNotificationsEnabled()
            ) {
                item(key = "perm") {
                    InfoBanner(
                        tone = BannerTone.INFO,
                        text = "Allow notifications to be pinged the moment slots open.",
                        actionLabel = "Allow",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }

            message?.let { m ->
                item(key = "msg") {
                    InfoBanner(
                        tone = BannerTone.WARN,
                        text = m,
                        actionLabel = "OK",
                        onAction = { vm.consumeMessage() }
                    )
                }
            }

            events.firstOrNull()?.let { latest ->
                if (Duration.between(latest.at, Instant.now()).toMinutes() < 30) {
                    item(key = "latest") {
                        InfoBanner(
                            tone = BannerTone.SUCCESS,
                            text = "New slots: ${latest.officeName} - " +
                                latest.newDates.take(3).joinToString { Fmt.monthDay.format(it) }
                        )
                    }
                }
            }

            val selected = offices.filter { it.active && it.id in settings.selectedOfficeIds }

            item(key = "summary") {
                val openCount = selected.count { states[it.id]?.status == OfficeStatus.AVAILABLE }
                val earliest = selected.mapNotNull { states[it.id]?.earliestAvailable }.minOrNull()
                SummaryCard(
                    selectedCount = selected.size,
                    openCount = openCount,
                    earliest = earliest,
                    isChecking = isChecking,
                    onCheckNow = { vm.checkNow() },
                    onOpenLocations = onOpenLocations
                )
            }

            if (selected.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Rounded.Place,
                        title = "No locations selected",
                        body = "Pick the DFA offices you want to watch - or select all of them in one tap.",
                        ctaLabel = "Choose locations",
                        onCta = onOpenLocations
                    )
                }
            }

            val sorted = selected
                .map { it to (states[it.id] ?: OfficeSlotState(it.id)) }
                .sortedWith(
                    compareBy(
                        { statusRank(it.second.status) },
                        { it.second.earliestAvailable ?: LocalDate.MAX },
                        { it.first.name }
                    )
                )

            items(sorted, key = { it.first.id }) { (office, st) ->
                if (st.status == OfficeStatus.CHECKING) {
                    ShimmerOfficeCard()
                } else {
                    OfficeCard(
                        office = office,
                        st = st,
                        favorite = office.id in settings.favoriteOfficeIds,
                        onOpen = { onOpenOffice(office.id) }
                    )
                }
            }
        }
    }
}

private fun statusRank(status: OfficeStatus): Int = when (status) {
    OfficeStatus.AVAILABLE -> 0
    OfficeStatus.CHECKING -> 1
    OfficeStatus.ERROR -> 2
    OfficeStatus.UNKNOWN -> 3
    OfficeStatus.FULLY_BOOKED -> 4
}

@Composable
private fun SpinningRefresh(spin: Boolean) {
    val transition = rememberInfiniteTransition(label = "spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Restart),
        label = "angle"
    )
    Icon(
        Icons.Rounded.Refresh,
        contentDescription = "Check now",
        modifier = Modifier.rotate(if (spin) angle else 0f)
    )
}

@Composable
private fun NextRefreshText(lastCheck: Instant?, intervalMin: Int) {
    var now by remember(lastCheck, intervalMin) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastCheck, intervalMin) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }
    val nextAt = lastCheck?.plusSeconds(intervalMin * 60L)?.toEpochMilli() ?: return
    val secs = ((nextAt - now) / 1000).coerceAtLeast(0)
    val m = secs / 60
    val s = secs % 60
    Text(
        if (m > 0) "Next in ${m}m ${s}s" else "Next in ${s}s",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SummaryCard(
    selectedCount: Int,
    openCount: Int,
    earliest: LocalDate?,
    isChecking: Boolean,
    onCheckNow: () -> Unit,
    onOpenLocations: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            openCount > 0 -> "Slots are open!"
                            isChecking -> "Checking DFA schedules\u2026"
                            else -> "No open slots right now"
                        },
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "$openCount of $selectedCount offices have open dates",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (earliest != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Earliest opening: ${Fmt.fullDate.format(earliest)}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Surface(
                    onClick = onCheckNow,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        if (isChecking) "Checking\u2026" else "Check all",
                        Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Watching $selectedCount locations",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
internal fun OfficeCard(office: Office, st: OfficeSlotState, favorite: Boolean, onOpen: () -> Unit) {
    val a = LocalAvailabilityColors.current
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (st.status == OfficeStatus.AVAILABLE) 3.dp else 0.dp,
        border = if (st.status == OfficeStatus.AVAILABLE) BorderStroke(1.5.dp, a.open) else null
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (favorite) {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = "Favorite",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            office.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        office.venue,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadge(st.status)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (st.status) {
                    OfficeStatus.AVAILABLE -> {
                        PulsingDot(a.openOn)
                        Text(
                            "${st.openDates} open date(s) - earliest ${Fmt.monthDay.format(st.earliestAvailable)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = a.openOn
                        )
                    }
                    OfficeStatus.FULLY_BOOKED -> {
                        Text(
                            "No open dates in the appointment window",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OfficeStatus.CHECKING -> {
                        Text(
                            "Checking\u2026",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OfficeStatus.ERROR -> {
                        Text(
                            "Couldn't reach DFA${st.lastError?.let { ": $it" } ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = a.errorOn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OfficeStatus.UNKNOWN -> {
                        Text(
                            st.lastError ?: "Not checked yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "Checked ${Fmt.relative(st.lastChecked)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
