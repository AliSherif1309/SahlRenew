package com.sahl.renew

import android.app.Application
import com.sahl.renew.data.local.SahlRenewDatabase
import com.sahl.renew.data.local.SettingsStore
import com.sahl.renew.data.repository.RenewalRepository
import com.sahl.renew.notifications.ReminderNotifier
import com.sahl.renew.notifications.RenewalCheckWorker

class SahlRenewApp : Application() {

    val database: SahlRenewDatabase by lazy { SahlRenewDatabase.getInstance(this) }
    val repository: RenewalRepository by lazy { RenewalRepository(database) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        ReminderNotifier.createChannel(this)
        RenewalCheckWorker.schedulePeriodic(this)
    }
}
