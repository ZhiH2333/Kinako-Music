package com.example.music.shared

enum class ProviderKind {
    Local,
    Nas,
    NcsBookmark,
    PlaylistSnapshot,
    NeteaseExperimental,
}

data class ProviderCapabilities(
    val search: Boolean,
    val browse: Boolean,
    val playback: Boolean,
    val lyrics: Boolean,
    val download: Boolean,
    val account: Boolean,
    val write: Boolean,
)

data class ProviderTrack(
    val sourceInstanceId: String,
    val remoteId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSeconds: Int = 0,
    val localTrackId: String? = null,
    val playableOffline: Boolean = false,
    val externalUrl: String? = null,
)

data class ProviderSearchPage(
    val sourceInstanceId: String,
    val query: String,
    val tracks: List<ProviderTrack>,
    val error: String? = null,
    val unavailable: Boolean = false,
)

interface MusicProvider {
    val kind: ProviderKind
    val instanceId: String
    val displayName: String
    val capabilities: ProviderCapabilities
    val enabled: Boolean
    suspend fun search(query: String): ProviderSearchPage
}

class ProviderRegistry(
    private val providers: List<MusicProvider>,
) {
    fun all(): List<MusicProvider> = providers
    fun enabled(): List<MusicProvider> = providers.filter { it.enabled }
    fun find(instanceId: String): MusicProvider? = providers.firstOrNull { it.instanceId == instanceId }

    suspend fun searchAll(query: String): List<ProviderSearchPage> =
        enabled().map { provider ->
            runCatching { provider.search(query) }.getOrElse { error ->
                ProviderSearchPage(
                    sourceInstanceId = provider.instanceId,
                    query = query,
                    tracks = emptyList(),
                    error = error.message ?: "来源失败",
                    unavailable = true,
                )
            }
        }
}

interface PlaybackClock {
    fun positionMs(): Long
    fun isPlaying(): Boolean
    fun speed(): Float
}

interface LyricsStore {
    suspend fun read(songId: String): LyricsDocument?
    suspend fun write(songId: String, document: LyricsDocument)
}

interface PlaybackCommands {
    suspend fun play()
    suspend fun pause()
    suspend fun seekTo(positionMs: Long)
    suspend fun skipNext()
    suspend fun skipPrevious()
}
