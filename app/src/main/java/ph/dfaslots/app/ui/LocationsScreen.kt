@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ph.dfaslots.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.dfaslots.app.data.Office
import ph.dfaslots.app.data.OfficeSlotState
import ph.dfaslots.app.data.OfficeStatus
import ph.dfaslots.app.data.Region
import ph.dfaslots.app.ui.components.Fmt
import ph.dfaslots.app.ui.theme.LocalAvailabilityColors

@Composable
fun LocationsScreen(
    vm: SlotsViewModel,
    onOpenOffice: (String) -> Unit
) {
    val offices by vm.offices.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val states by vm.slotStates.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var regionFilter by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("All DFA locations") },
                actions = {
                    IconButton(onClick = { vm.setAllSelected(true) }) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Select all locations")
                    }
                    IconButton(onClick = { vm.setAllSelected(false) }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear selection")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                placeholder = { Text("Search office or mall") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = regionFilter == null,
                        onClick = { regionFilter = null },
                        label = { Text("All regions") }
                    )
                }
                items(Region.entries) { region ->
                    FilterChip(
                        selected = regionFilter == region.name,
                        onClick = {
                            regionFilter = if (regionFilter == region.name) null else region.name
                        },
                        label = { Text(region.label) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            val q = query.trim().lowercase()
            val filtered = offices.filter { o ->
                (regionFilter == null || o.region.name == regionFilter) &&
                    (q.isBlank() ||
                        o.name.lowercase().contains(q) ||
                        o.venue.lowercase().contains(q))
            }

            if (filtered.isEmpty()) {
                Text(
                    "No location matches your search.",
                    Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Region.entries.forEach { region ->
                        val list = filtered.filter { it.region == region }
                        if (list.isNotEmpty()) {
                            item(key = "h-${region.name}") {
                                val selectedCount =
                                    list.count { it.id in settings.selectedOfficeIds }
                                RegionHeader(
                                    region = region,
                                    totalCount = list.size,
                                    selectedCount = selectedCount,
                                    onSelectRegion = { sel ->
                                        vm.setRegionSelected(region, sel)
                                    }
                                )
                            }
                            items(list, key = { it.id }) { office ->
                                OfficeRow(
                                    office = office,
                                    selected = office.id in settings.selectedOfficeIds,
                                    state = states[office.id],
                                    favorite = office.id in settings.favoriteOfficeIds,
                                    onToggle = { vm.toggleSelected(office.id) },
                                    onFav = { vm.toggleFavorite(office.id) },
                                    onOpen = { onOpenOffice(office.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegionHeader(
    region: Region,
    totalCount: Int,
    selectedCount: Int,
    onSelectRegion: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                region.label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                "$selectedCount/$totalCount selected",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = { onSelectRegion(selectedCount < totalCount) }) {
                Icon(
                    if (selectedCount == totalCount) Icons.Rounded.Deselect
                    else Icons.Rounded.DoneAll,
                    contentDescription = "Toggle whole region",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
internal fun OfficeRow(
    office: Office,
    selected: Boolean,
    state: OfficeSlotState?,
    favorite: Boolean,
    onToggle: () -> Unit,
    onFav: () -> Unit,
    onOpen: () -> Unit
) {
    val a = LocalAvailabilityColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)
                else androidx.compose.ui.graphics.Color.Transparent
            )
            .toggleable(value = selected, onValueChange = { onToggle() }, role = Role.Checkbox)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = selected, onCheckedChange = null)
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpen)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    office.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state?.status == OfficeStatus.AVAILABLE) {
                    Spacer(Modifier.width(8.dp))
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .size(8.dp)
                            .background(a.openOn, CircleShape)
                    )
                }
                if (!office.active) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "inactive",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
            Text(
                office.venue,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (office.siteId.isBlank()) {
                Text(
                    "Site ID pending live sync",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            } else if (office.note != null) {
                Text(
                    office.note ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            state?.earliestAvailable?.let {
                Text(
                    "Open from ${Fmt.monthDay.format(it)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = a.openOn
                )
            }
        }
        IconButton(onClick = onFav) {
            Icon(
                if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (favorite) "Unfavorite" else "Favorite",
                tint = if (favorite) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
