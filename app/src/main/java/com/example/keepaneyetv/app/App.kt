package com.example.keepaneyetv.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.example.keepaneyetv.R

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "overlay"
    }
}
