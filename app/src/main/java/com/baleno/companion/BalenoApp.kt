package com.baleno.companion

import android.app.Application
import com.baleno.companion.data.AppDatabase
import com.baleno.companion.data.Prefs
import com.baleno.companion.data.Repository
import com.baleno.companion.util.Notifications

class BalenoApp : Application() {
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = Repository(AppDatabase.build(this), Prefs(this))
        Notifications.createChannels(this)
        repository.seedIfNeeded()
        com.baleno.companion.media.BroadcastMeta.register(this)
    }

    companion object {
        lateinit var instance: BalenoApp
            private set

        val repo: Repository get() = instance.repository
    }
}
