package com.tripspend.app

import android.app.Application
import com.tripspend.app.data.sync.PendingConversionSync
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class TripSpendApp : Application() {

    @Inject lateinit var pendingConversionSync: PendingConversionSync

    override fun onCreate() {
        super.onCreate()
        pendingConversionSync.start()
    }
}
