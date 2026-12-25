package com.mato0115.smartcashbook

import android.app.Application
import android.content.Context
import com.mato0115.smartcashbook.data.TransactionRepository

class SmartCashbookApp : Application() {
    lateinit var repository: TransactionRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = TransactionRepository(this)
    }

    companion object {
        fun from(context: Context): SmartCashbookApp =
            context.applicationContext as SmartCashbookApp
    }
}
