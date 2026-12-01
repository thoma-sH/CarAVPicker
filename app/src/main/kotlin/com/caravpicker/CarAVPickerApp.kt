package com.caravpicker

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class CarAVPickerApp : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        scheduleCatalogUpdates()
    }

    /** Asks for one catalog check a day. KEEP leaves an already scheduled check alone on later launches. */
    private fun scheduleCatalogUpdates() {
        val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val daily = PeriodicWorkRequestBuilder<CatalogUpdateWorker>(1, TimeUnit.DAYS)
            .setConstraints(online)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("catalog-update", ExistingPeriodicWorkPolicy.KEEP, daily)
    }
}
