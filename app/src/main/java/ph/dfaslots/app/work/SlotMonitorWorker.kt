package ph.dfaslots.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import ph.dfaslots.app.DfaSlotsApp
import java.util.concurrent.TimeUnit

/**
 * Periodic background check of the user's selected offices.
 * Notifies when new slots appear. WorkManager persists this across reboots.
 */
class SlotMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DfaSlotsApp).container
        val s = container.settings.flow.first()
        if (!s.notifyEnabled || s.selectedOfficeIds.isEmpty()) return Result.success()
        container.repository.checkOffices(s.selectedOfficeIds, notify = true)
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "dfa-slot-monitor"

        fun schedule(context: Context, minutes: Int) {
            val period = minutes.coerceAtLeast(15).toLong() // WorkManager floor
            val req = PeriodicWorkRequestBuilder<SlotMonitorWorker>(period, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
        }
    }
}
