package com.airlinks.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this); Push.init(this)
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("network", "Network", NotificationManager.IMPORTANCE_HIGH))
            nm.createNotificationChannel(NotificationChannel("customers", "Suspended customers", NotificationManager.IMPORTANCE_HIGH))
            nm.createNotificationChannel(NotificationChannel("billing", "Payments and expiry", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}
