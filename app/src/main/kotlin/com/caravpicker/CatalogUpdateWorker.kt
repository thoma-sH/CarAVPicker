package com.caravpicker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Checks for a newer catalog in the background. WorkManager runs it about once a day while the
 * phone is online, whether or not the app is open, and the next launch shows the new prices.
 */
class CatalogUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as CarAVPickerApp).container
        val current = container.catalogRepository.catalog()
        container.catalogUpdater.update(current.updatedOn)
        return Result.success()
    }
}
