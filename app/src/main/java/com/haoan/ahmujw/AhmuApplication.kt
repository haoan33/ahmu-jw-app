package com.haoan.ahmujw

import android.app.Application
import com.haoan.ahmujw.data.sync.SyncScheduler
import com.haoan.ahmujw.ui.notification.ClassReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AhmuApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        SyncScheduler.scheduleDailySync(this)
        appScope.launch {
            runCatching { ClassReminderScheduler.refreshFromDatabaseAndSchedule(this@AhmuApplication) }
        }
    }
}
