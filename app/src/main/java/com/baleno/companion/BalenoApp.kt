package com.baleno.companion

import android.app.Application
import com.baleno.companion.data.AppDatabase
import com.baleno.companion.data.Prefs
import com.baleno.companion.data.Repository
import com.baleno.companion.ui.theme.Look
import com.baleno.companion.ui.theme.fontById
import com.baleno.companion.ui.theme.themeById
import com.baleno.companion.util.Notifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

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
        // Keep the colour theme and font style in step with Settings (applied before the first frame).
        MainScope().launch(Dispatchers.Main.immediate) {
            repository.settings.collect { s ->
                // Drive modes recolour the cabin: Sport = red, Eco = green, Comfort = your theme.
                Look.theme = themeById(
                    when (s.driveMode) {
                        "sport" -> "adreno"
                        "eco" -> "emerald"
                        else -> s.colorTheme
                    }
                )
                Look.font = fontById(s.fontStyle)
                Look.nightVision = s.nightVision
                com.baleno.companion.util.SoundProfile.apply(s.soundProfile)
            }
        }
    }

    companion object {
        lateinit var instance: BalenoApp
            private set

        val repo: Repository get() = instance.repository
    }
}
