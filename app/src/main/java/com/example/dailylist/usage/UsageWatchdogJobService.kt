package com.example.dailylist.usage

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class UsageWatchdogJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        if (!UsagePermissionHelper.hasUsageAccess(this)) {
            return false
        }

        jobScope.launch {
            runCatching {
                UsageTracker.collectAndPersistToday(this@UsageWatchdogJobService)
                UsageMonitorService.start(this@UsageWatchdogJobService)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    override fun onDestroy() {
        jobScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 4103
        private const val PERIODIC_INTERVAL_MS = 15 * 60 * 1000L

        fun schedule(context: Context) {
            if (!UsagePermissionHelper.hasUsageAccess(context)) return
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return

            val component = ComponentName(context, UsageWatchdogJobService::class.java)
            val jobInfo = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(PERIODIC_INTERVAL_MS)
                .setPersisted(true)
                .build()

            scheduler.schedule(jobInfo)
        }
    }
}
