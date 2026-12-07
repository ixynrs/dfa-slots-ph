package ph.dfaslots.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ph.dfaslots.app.MainActivity
import ph.dfaslots.app.R
import ph.dfaslots.app.data.SlotEvent
import java.time.format.DateTimeFormatter

class Notifier(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_slots_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_slots_desc)
            }
            NotificationManagerCompat.from(context).createNotificationChannel(ch)
        }
    }

    fun areNotificationsEnabled(): Boolean = NotificationManagerCompat.from(context)
        .areNotificationsEnabled()

    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    fun postSlotsFound(events: List<SlotEvent>) {
        if (events.isEmpty()) return
        ensureChannel()
        if (!areNotificationsEnabled() || !hasPermission()) return

        val first = events.first()
        val monthDay = DateTimeFormatter.ofPattern("MMM d")
        val lines = events.joinToString("\n") { e ->
            val dates = e.newDates.take(3).joinToString { it.format(monthDay) }
            val extra = if (e.newDates.size > 3) " +${e.newDates.size - 3} more" else ""
            "\u2022 ${e.officeName}: $dates$extra"
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            data = Uri.parse("dfaslots://office/${first.officeId}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            first.officeId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_slots)
            .setContentTitle(context.getString(R.string.noti_slots_title))
            .setContentText(lines.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
        NotificationManagerCompat.from(context)
            .notify(NOTI_BASE + first.officeId.hashCode(), notif)
    }

    companion object {
        const val CHANNEL_ID = "dfa_slots"
        private const val NOTI_BASE = 4100
    }
}
