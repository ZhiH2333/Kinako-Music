package com.example.music.providers

import com.example.music.provider.netease.NeteaseExperimentalProvider
import com.example.music.shared.MusicProvider

internal object ExperimentalProviderLoader {
    fun load(): List<MusicProvider> = listOf(NeteaseExperimentalProvider(enabled = false))
}
