package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.ResonanciaDatabase
import com.example.data.ResonanciaRepository
import com.example.data.SettingsStore

class ResonanciaApp : Application() {
    lateinit var database: ResonanciaDatabase
        private set
    lateinit var repository: ResonanciaRepository
        private set
    lateinit var settingsStore: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = ResonanciaDatabase.getInstance(this)
        repository = ResonanciaRepository(database)
        settingsStore = SettingsStore(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_PLAYBACK,
                getString(R.string.channel_playback_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_playback_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_PLAYBACK = "resonancia_playback"

        @Volatile
        lateinit var instance: ResonanciaApp
            private set
    }
}
