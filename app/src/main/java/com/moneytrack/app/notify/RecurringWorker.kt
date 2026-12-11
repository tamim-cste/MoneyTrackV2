package com.moneytrack.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.moneytrack.app.MoneyApp

class RecurringWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        (applicationContext as MoneyApp).container.repo.processRecurring()
        return Result.success()
    }
}
