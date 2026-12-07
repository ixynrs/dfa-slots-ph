package ph.dfaslots.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.dfaslots.app.data.OfficeStatus
import ph.dfaslots.app.data.engine.EngineStatus
import ph.dfaslots.app.ui.theme.LocalAvailabilityColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Fmt {
    val monthDay: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d")
    val monthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
    val weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE")
    val fullDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d yyyy")
    private val timeHM: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a").withZone(ZoneId.systemDefault())

    fun time(instant: Instant?): String =
        if (instant == null) "-" else timeHM.format(instant)

    fun relative(instant: Instant?, nowMs: Long = System.currentTimeMillis()): String {
        if (instant == null) return "never"
        val s = (nowMs - instant.toEpochMilli()) / 1000
        return when {
            s < 15 -> "just now"
            s < 60 -> "${s}s ago"
            s < 3600 -> "${s / 60}m ago"
            s < 86400 -> "${s / 3600}h ago"
            else -> "${s / 86400}d ago"
        }
    }
}

data class StatusVisual(
    val label: String,
    val icon: ImageVector,
    val container: Color,
    val content: Color
)

@Composable
fun statusVisual(status: OfficeStatus): StatusVisual {
    val a = LocalAvailabilityColors.current
    return when (status) {
        OfficeStatus.AVAILABLE -> StatusVisual("Slots open", Icons.Rounded.EventAvailable, a.open, a.openOn)
        OfficeStatus.FULLY_BOOKED -> StatusVisual("Fully booked", Icons.Rounded.EventBusy, a.closed, a.closedOn)
        OfficeStatus.CHECKING -> StatusVisual("Checking\u2026", Icons.Rounded.HourglassTop, a.unknown, a.unknownOn)
        OfficeStatus.ERROR -> StatusVisual("Unreachable", Icons.Rounded.CloudOff, a.error, a.errorOn)
        OfficeStatus.UNKNOWN -> StatusVisual("Not checked", Icons.Rounded.HelpOutline, a.unknown, a.unknownOn)
    }
}

@Composable
fun StatusBadge(status: OfficeStatus, modifier: Modifier = Modifier) {
    val v = statusVisual(status)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = v.container,
        contentColor = v.content
    ) {
        Row(
            Modifier.padding(start = 10.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(v.icon, contentDescription = v.label, Modifier.size(14.dp))
            Text(v.label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Small pulsing dot - attention cue for offices with open slots. */
@Composable
fun PulsingDot(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    Box(
        modifier
            .size(9.dp)
            .alpha(alpha)
            .background(color, CircleShape)
    )
}

/** Skeleton card while an office is being checked. */
@Composable
fun ShimmerOfficeCard(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "shimmerAlpha"
    )
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.fillMaxWidth(0.55f).height(16.dp).alpha(alpha).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp)))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(0.8f).height(12.dp).alpha(alpha).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp)))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(90.dp).height(12.dp).alpha(alpha).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp)))
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (ctaLabel != null && onCta != null) {
                Spacer(Modifier.height(16.dp))
                androidx.compose.material3.FilledTonalButton(onClick = onCta) {
                    Text(ctaLabel)
                }
            }
        }
    }
}

enum class BannerTone { INFO, WARN, ERROR, SUCCESS }

@Composable
fun InfoBanner(
    tone: BannerTone,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val (container, content, icon) = when (tone) {
        BannerTone.INFO -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Rounded.Verified
        )
        BannerTone.WARN -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.WarningAmber
        )
        BannerTone.ERROR -> Triple(
            LocalAvailabilityColors.current.error,
            LocalAvailabilityColors.current.errorOn,
            Icons.Rounded.CloudOff
        )
        BannerTone.SUCCESS -> Triple(
            LocalAvailabilityColors.current.open,
            LocalAvailabilityColors.current.openOn,
            Icons.Rounded.NotificationsActive
        )
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.width(8.dp))
                androidx.compose.material3.TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
fun EngineStatusPill(status: EngineStatus, modifier: Modifier = Modifier) {
    val (label, container, content) = when (status) {
        is EngineStatus.Using -> Triple("Live", LocalAvailabilityColors.current.open, LocalAvailabilityColors.current.openOn)
        is EngineStatus.Blocked -> Triple("Shielded", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        is EngineStatus.NeedsUnlock -> Triple("Verify needed", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        is EngineStatus.Offline -> Triple("Offline", LocalAvailabilityColors.current.error, LocalAvailabilityColors.current.errorOn)
        EngineStatus.Demo -> Triple("Demo", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        EngineStatus.Idle -> Triple("Idle", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (status is EngineStatus.Using) PulsingDot(content)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
