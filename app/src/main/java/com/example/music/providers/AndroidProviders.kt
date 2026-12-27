package com.example.music.providers

import com.example.music.Song
import com.example.music.library.SearchNorm
import com.example.music.shared.MusicProvider
import com.example.music.shared.ProviderCapabilities
import com.example.music.shared.ProviderKind
import com.example.music.shared.ProviderRegistry
import com.example.music.shared.ProviderSearchPage
import com.example.music.shared.ProviderTrack

class LocalMusicProvider(
    private val songs: () -> List<Song>,
) : MusicProvider {
    override val kind = ProviderKind.Local
    override val instanceId = "local"
    override val displayName = "本机曲库"
    override val enabled = true
    override val capabilities = ProviderCapabilities(
        search = true,
        browse = true,
        playback = true,
        lyrics = true,
        download = false,
        account = false,
        write = true,
    )

    override suspend fun search(query: String): ProviderSearchPage {
        val hits = songs().filter { song ->
            SearchNorm.score(query, song.title, song.artist, song.album, song.lyricsText) > 0
        }.take(40).map { song ->
            ProviderTrack(
                sourceInstanceId = instanceId,
                remoteId = song.id,
                title = song.title,
                artist = song.artist,
                album = song.album,
                durationSeconds = song.durationSeconds,
                localTrackId = song.id,
                playableOffline = !song.missing,
            )
        }
        return ProviderSearchPage(instanceId, query, hits)
    }
}

class NasMusicProvider(
    private val songs: () -> List<Song>,
    override val enabled: Boolean,
) : MusicProvider {
    override val kind = ProviderKind.Nas
    override val instanceId = "nas"
    override val displayName = "私人曲库"
    override val capabilities = ProviderCapabilities(
        search = true,
        browse = true,
        playback = true,
        lyrics = false,
        download = false,
        account = true,
        write = false,
    )

    override suspend fun search(query: String): ProviderSearchPage {
        if (!enabled) {
            return ProviderSearchPage(instanceId, query, emptyList(), error = "私人曲库未启用", unavailable = true)
        }
        val hits = songs().filter { it.libraryId != "local" }.filter { song ->
            SearchNorm.score(query, song.title, song.artist, song.album, "") > 0
        }.take(40).map { song ->
            ProviderTrack(
                sourceInstanceId = instanceId,
                remoteId = song.id,
                title = song.title,
                artist = song.artist,
                album = song.album,
                durationSeconds = song.durationSeconds,
                localTrackId = song.id,
                playableOffline = false,
            )
        }
        return ProviderSearchPage(instanceId, query, hits)
    }
}

data class NcsBookmark(
    val id: String,
    val title: String,
    val url: String,
    val localTrackId: String? = null,
)

class NcsBookmarkProvider(
    private val bookmarks: () -> List<NcsBookmark>,
) : MusicProvider {
    override val kind = ProviderKind.NcsBookmark
    override val instanceId = "ncs"
    override val displayName = "NCS 书签"
    override val enabled = true
    override val capabilities = ProviderCapabilities(
        search = true,
        browse = true,
        playback = false,
        lyrics = false,
        download = false,
        account = false,
        write = true,
    )

    override suspend fun search(query: String): ProviderSearchPage {
        val hits = bookmarks().filter {
            it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
        }.map {
            ProviderTrack(
                sourceInstanceId = instanceId,
                remoteId = it.id,
                title = it.title,
                artist = "NCS",
                localTrackId = it.localTrackId,
                playableOffline = it.localTrackId != null,
                externalUrl = it.url,
            )
        }
        return ProviderSearchPage(instanceId, query, hits)
    }
}

object AndroidProviderRegistry {
    fun create(
        songs: () -> List<Song>,
        nasEnabled: Boolean,
        ncs: () -> List<NcsBookmark>,
        includeExperimentalNetease: Boolean,
    ): ProviderRegistry {
        val providers = mutableListOf<MusicProvider>(
            LocalMusicProvider(songs),
            NasMusicProvider(songs, nasEnabled),
            NcsBookmarkProvider(ncs),
        )
        if (includeExperimentalNetease) {
            providers += ExperimentalProviderLoader.load()
        }
        return ProviderRegistry(providers)
    }
}
