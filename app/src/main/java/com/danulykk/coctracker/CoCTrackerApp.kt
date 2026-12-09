package com.danulykk.coctracker

import android.app.Application
import com.danulykk.coctracker.notifications.NotificationScheduler
import com.danulykk.coctracker.widget.WidgetUpdateWorker

class CoCTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationScheduler.createNotificationChannels(this)
        WidgetUpdateWorker.schedulePeriodic(this)
    }
}
