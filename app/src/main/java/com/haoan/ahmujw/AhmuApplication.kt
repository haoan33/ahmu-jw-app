package com.haoan.ahmujw

import android.app.Application
import com.haoan.ahmujw.data.sync.SyncScheduler

class AhmuApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SyncScheduler.scheduleDailySync(this)
    }
}
