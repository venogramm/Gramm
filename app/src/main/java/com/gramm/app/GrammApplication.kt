package com.gramm.app

import android.app.Application
import com.gramm.app.core.di.AppContainer
import com.gramm.app.data.local.seed.DatabaseSeeder
import com.gramm.app.worker.ReminderNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GrammApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderNotificationHelper.ensureChannels(this)
        appScope.launch {
            DatabaseSeeder.seedIfNeeded(container.database)
            ReminderNotificationHelper.rescheduleAll(this@GrammApplication, container.database)
        }
    }
}
