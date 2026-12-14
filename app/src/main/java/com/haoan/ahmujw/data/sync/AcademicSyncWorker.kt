package com.haoan.ahmujw.data.sync

import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.haoan.ahmujw.core.network.AhmuHttpClient
import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.data.local.db.AhmuDatabase
import com.haoan.ahmujw.data.remote.jwgl.JwglWebService
import com.haoan.ahmujw.data.remote.jwwx.JwwxApiService
import com.haoan.ahmujw.data.repository.AcademicRepository
import com.haoan.ahmujw.data.repository.SyncOutcome
import com.haoan.ahmujw.ui.auth.SilentAuthRefresher
import com.haoan.ahmujw.ui.notification.ClassReminderScheduler
import com.haoan.ahmujw.ui.widget.WidgetUpdater
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that silently synchronizes timetable, grades, and exam schedules
 * once per day (or when triggered on app startup / manual pill tap).
 */
class AcademicSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = EncryptedSessionStore(applicationContext)
        val httpClient = AhmuHttpClient(store)
        val db = AhmuDatabase.getInstance(applicationContext)
        val jwwxApi = JwwxApiService(httpClient)
        val refresher = SilentAuthRefresher(
            context = applicationContext,
            sessionStore = store,
            httpClient = httpClient,
            jwwxApi = jwwxApi
        )
        val repository = AcademicRepository(
            dao = db.academicDao(),
            sessionStore = store,
            jwwxApi = jwwxApi,
            jwglWeb = JwglWebService(httpClient),
            silentReauth = refresher::refresh
        )

        return when (repository.syncJwwxAll()) {
            is SyncOutcome.Success -> {
                WidgetUpdater.updateAllWidgets(applicationContext)
                ClassReminderScheduler.refreshFromDatabaseAndSchedule(applicationContext)
                applicationContext.sendBroadcast(
                    Intent(ACTION_ACADEMIC_DATA_UPDATED).setPackage(applicationContext.packageName)
                )
                Result.success()
            }
            is SyncOutcome.AuthExpired -> Result.success()
            is SyncOutcome.NetworkFailure -> Result.retry()
        }
    }

    companion object {
        const val ACTION_ACADEMIC_DATA_UPDATED = "com.haoan.ahmujw.ACTION_ACADEMIC_DATA_UPDATED"
    }
}

object SyncScheduler {
    private const val DAILY_WORK_NAME = "ahmu_daily_academic_sync"
    private const val IMMEDIATE_WORK_NAME = "ahmu_immediate_academic_sync"

    fun scheduleDailySync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<AcademicSyncWorker>(1, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun triggerImmediateSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<AcademicSyncWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
