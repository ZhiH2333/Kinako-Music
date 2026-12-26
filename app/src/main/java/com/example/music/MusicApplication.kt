package com.example.music

import android.app.Application
import com.example.music.data.SettingsStore
import com.example.music.library.LibraryRepository
import com.example.music.network.LocalApiServer

class MusicApplication : Application() {
    lateinit var repository: LibraryRepository
        private set
    lateinit var settingsStore: SettingsStore
        private set
    var apiServer: LocalApiServer? = null
        private set
    val streamProxy = com.example.music.network.RemoteStreamProxy()

    override fun onCreate() {
        super.onCreate()
        instance = this
        MetadataRepository.initStorage(this)
        repository = LibraryRepository(this)
        settingsStore = SettingsStore(this)
        runCatching { streamProxy.start() }
    }

    fun startApiIfNeeded(enabled: Boolean, lan: Boolean, token: String) {
        apiServer?.stop()
        apiServer = null
        if (!enabled) return
        apiServer = LocalApiServer(this, lan, token).also { it.start() }
    }

    companion object {
        lateinit var instance: MusicApplication
            private set
    }
}
