package com.example.music

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.LocalMochiBottomBarInset
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        MetadataRepository.initStorage(applicationContext)
        super.onCreate(savedInstanceState)
        setContent {
            MusicApp()
        }
    }
}

private val RootTabs = persistentListOf(
    MochiTabItem(
        label = "音乐库",
        selectedIcon = { tint -> MochiLucideIcon("list-music", tint = tint, style = MochiIconStyle.Filled) },
    ) { tint -> MochiLucideIcon("list-music", tint = tint) },
    MochiTabItem(
        label = "专辑",
        selectedIcon = { tint -> MochiLucideIcon("disc-album", tint = tint, style = MochiIconStyle.Filled) },
    ) { tint -> MochiLucideIcon("disc-album", tint = tint) },
    MochiTabItem(
        label = "设置",
        selectedIcon = { tint -> MochiLucideIcon("settings", tint = tint, style = MochiIconStyle.Filled) },
    ) { tint -> MochiLucideIcon("settings", tint = tint) },
)

@Composable
private fun MusicApp() {
    var settings by rememberSaveable { mutableStateOf(AppSettings()) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var visualMode by rememberSaveable { mutableStateOf(settings.defaultVisualMode) }
    var player by rememberSaveable { mutableStateOf(PlayerState()) }

    var queue by remember { mutableStateOf(songs) }
    var downloadedCustomSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    val enrichments = remember { mutableStateMapOf<String, SongEnrichment>() }
    val bitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val extractedColors = remember { mutableStateMapOf<String, Color>() }

    var albumSearchQuery by rememberSaveable { mutableStateOf("") }
    var onlineAlbums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var searchingAlbums by remember { mutableStateOf(false) }
    var fetchingAll by remember { mutableStateOf(false) }

    var ncsQuery by rememberSaveable { mutableStateOf("") }
    var ncsResults by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searchingNcs by remember { mutableStateOf(false) }
    var downloadingNcsIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var detailAlbum by remember { mutableStateOf<Album?>(null) }
    val albumSheetState = rememberMochiSheetState()
    val ncsSheetState = rememberMochiSheetState()
    val toast = rememberMochiToastState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val saved = MetadataRepository.loadSavedSongs()
        if (saved.isNotEmpty()) {
            downloadedCustomSongs = saved
            queue = (songs + saved).distinctBy { it.id }
        }
    }

    val currentSong = player.currentSong(queue)
    val currentEnrichment = enrichments[currentSong.id] ?: SongEnrichment()
    val currentAccent = if (settings.dynamicAlbumColor) {
        extractedColors[currentSong.id] ?: Color(currentSong.seedColorArgb)
    } else {
        Color(0xFF4A7D6B)
    }

    val colorScheme = animateMochiColorScheme(
        darkColorScheme(
            keyColor = currentAccent,
            style = settings.palette.style,
            pureBlackDark = settings.pureBlackDark,
        ),
    )

    suspend fun enrichSong(song: Song, force: Boolean = false) {
        val existing = enrichments[song.id] ?: SongEnrichment()
        var merged = existing

        if (settings.autoFetchMetadata && (force || !existing.metadataFetched)) {
            val fetched = MetadataRepository.fetchTrackMetadata(song)
            merged = merged.copy(
                album = fetched.album ?: merged.album,
                year = fetched.year ?: merged.year,
                genre = fetched.genre ?: merged.genre,
                artworkUrl = fetched.artworkUrl ?: song.artworkUrl ?: merged.artworkUrl,
                metadataFetched = true,
            )
            enrichments[song.id] = merged
        }

        val artUrl = merged.artworkUrl ?: song.artworkUrl
        if (artUrl != null && (force || bitmaps[song.id] == null)) {
            val bmp = MetadataRepository.loadBitmap(artUrl)
            if (bmp != null) {
                bitmaps[song.id] = bmp
                bitmaps[artUrl] = bmp
                extractedColors[song.id] = MetadataRepository.extractDominantColor(
                    bmp,
                    Color(song.seedColorArgb),
                )
            }
        }

        if (settings.autoFetchLyrics && (force || merged.lyricsSource == LyricsSource.None)) {
            enrichments[song.id] = merged.copy(lyricsSource = LyricsSource.Searching)
            val (lines, source) = MetadataRepository.fetchLyrics(song, forceRefresh = force)
            merged = merged.copy(lyrics = lines, lyricsSource = source)
            enrichments[song.id] = merged
        }
    }

    fun triggerAlbumSearch(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            searchingAlbums = true
            val found = MetadataRepository.searchAlbums(trimmed)
            onlineAlbums = found
            searchingAlbums = false
            if (found.isEmpty()) {
                toast.show("未搜寻到相关专辑")
            } else {
                found.forEach { album ->
                    val url = album.artworkUrl ?: return@forEach
                    if (bitmaps[url] == null) {
                        launch {
                            MetadataRepository.loadBitmap(url)?.let { bitmaps[url] = it }
                        }
                    }
                }
            }
        }
    }

    fun triggerNcsSearch(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            searchingNcs = true
            val found = MetadataRepository.searchNcsSongs(trimmed, limit = 16)
            ncsResults = found
            searchingNcs = false
            if (found.isEmpty()) {
                toast.show("未搜寻到匹配的 NCS 曲目")
            } else {
                found.forEach { song ->
                    val url = song.artworkUrl ?: return@forEach
                    if (bitmaps[url] == null) {
                        launch {
                            MetadataRepository.loadBitmap(url)?.let {
                                bitmaps[url] = it
                                bitmaps[song.id] = it
                            }
                        }
                    }
                }
            }
        }
    }

    fun openNcsDownloader(initialQuery: String) {
        if (initialQuery.isNotBlank()) {
            ncsQuery = initialQuery
            triggerNcsSearch(initialQuery)
        } else if (ncsResults.isEmpty()) {
            ncsQuery = "NCS"
            triggerNcsSearch("NCS")
        }
        ncsSheetState.show()
    }

    fun addOrPlayDownloadedSong(song: Song, autoOpenLyrics: Boolean) {
        scope.launch {
            downloadingNcsIds = downloadingNcsIds + song.id
            val existingIdx = queue.indexOfFirst {
                it.id == song.id || (it.title.equals(song.title, true) && it.primaryArtist.equals(song.primaryArtist, true))
            }
            val targetIdx = if (existingIdx >= 0) {
                existingIdx
            } else {
                val updatedQueue = queue + song
                queue = updatedQueue
                val updatedCustom = (downloadedCustomSongs + song).distinctBy { it.id }
                downloadedCustomSongs = updatedCustom
                MetadataRepository.saveDownloadedSongs(updatedCustom)
                updatedQueue.lastIndex
            }
            enrichSong(queue[targetIdx], force = false)
            downloadingNcsIds = downloadingNcsIds - song.id
            player = player.select(targetIdx, queue.size).copy(isPlaying = true)
            if (autoOpenLyrics) {
                visualMode = PlayerVisualMode.Lyrics
                playerExpanded = true
            }
            toast.show("已下载并缓存《${song.title}》封面与歌词")
        }
    }

    fun downloadNcsBatch(batch: List<Song>) {
        if (batch.isEmpty()) return
        scope.launch {
            val additions = batch.filter { candidate ->
                queue.none {
                    it.id == candidate.id ||
                        (it.title.equals(candidate.title, true) && it.primaryArtist.equals(candidate.primaryArtist, true))
                }
            }
            if (additions.isEmpty()) return@launch
            downloadingNcsIds = downloadingNcsIds + additions.map { it.id }
            val updatedQueue = queue + additions
            queue = updatedQueue
            val updatedCustom = (downloadedCustomSongs + additions).distinctBy { it.id }
            downloadedCustomSongs = updatedCustom
            MetadataRepository.saveDownloadedSongs(updatedCustom)
            additions.forEach { song ->
                enrichSong(song, force = false)
                downloadingNcsIds = downloadingNcsIds - song.id
            }
            toast.show("已批量下载 ${additions.size} 首 NCS 曲目与歌词")
        }
    }

    fun refreshAllMetadata() {
        if (fetchingAll) return
        scope.launch {
            fetchingAll = true
            queue.forEach { song -> enrichSong(song, force = true) }
            fetchingAll = false
            toast.show("已完成曲库封面与同步歌词刷新")
        }
    }

    LaunchedEffect(player.isPlaying, player.index, queue) {
        if (!player.isPlaying) return@LaunchedEffect
        val durationSec = player.currentSong(queue).durationSeconds.coerceAtLeast(1)
        val stepFraction = 0.12f / durationSec
        while (player.isPlaying) {
            delay(120L)
            val nextProgress = player.progress + stepFraction
            player = if (nextProgress >= 1f) {
                player.advanceOnTrackEnd(queue.size)
            } else {
                player.seek(nextProgress)
            }
        }
    }

    LaunchedEffect(currentSong.id, settings.autoFetchMetadata, settings.autoFetchLyrics) {
        enrichSong(currentSong, force = false)
    }

    LaunchedEffect(queue.size, settings.autoFetchMetadata) {
        if (!settings.autoFetchMetadata) return@LaunchedEffect
        for (song in queue) {
            if (song.id != currentSong.id && enrichments[song.id] == null) {
                enrichSong(song, force = false)
            }
        }
    }

    MochiTheme(colors = colorScheme) {
        val density = LocalDensity.current
        var bottomBarPx by remember { mutableIntStateOf(with(density) { 148.dp.roundToPx() }) }
        val bottomInset = with(density) { bottomBarPx.toDp() }

        BackHandler(enabled = playerExpanded) {
            playerExpanded = false
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MochiTheme.colorScheme.background),
        ) {
            CompositionLocalProvider(LocalMochiBottomBarInset provides bottomInset) {
                when (selectedTab) {
                    0 -> LibraryScreen(
                        queue = queue,
                        player = player,
                        enrichments = enrichments,
                        bitmaps = bitmaps,
                        fetchingAll = fetchingAll,
                        onSelectSong = { idx ->
                            player = player.select(idx, queue.size).copy(isPlaying = true)
                        },
                        onOpenLyricsNow = {
                            visualMode = PlayerVisualMode.Lyrics
                            if (!player.isPlaying) player = player.togglePlayback()
                            playerExpanded = true
                        },
                        onOpenNcsDownload = ::openNcsDownloader,
                        onOpenAlbum = { album ->
                            detailAlbum = album
                            albumSheetState.show()
                        },
                        onRefreshAllMetadata = ::refreshAllMetadata,
                    )

                    1 -> AlbumsScreen(
                        queue = queue,
                        enrichments = enrichments,
                        bitmaps = bitmaps,
                        searchQuery = albumSearchQuery,
                        onlineAlbums = onlineAlbums,
                        searchingAlbums = searchingAlbums,
                        onQueryChange = { albumSearchQuery = it },
                        onSubmitSearch = ::triggerAlbumSearch,
                        onOpenAlbum = { album ->
                            detailAlbum = album
                            albumSheetState.show()
                        },
                        onOpenNcsDownload = ::openNcsDownloader,
                    )

                    else -> SettingsScreen(
                        settings = settings,
                        enrichedCount = enrichments.values.count { it.metadataFetched },
                        totalCount = queue.size,
                        fetchingAll = fetchingAll,
                        onSettingsChange = { updated ->
                            if (updated.defaultVisualMode != settings.defaultVisualMode) {
                                visualMode = updated.defaultVisualMode
                            }
                            settings = updated
                        },
                        onRefreshAllMetadata = ::refreshAllMetadata,
                    )
                }
            }

            MochiTabBar(
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                items = RootTabs,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { bottomBarPx = it.height }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                accessory = {
                    MiniPlayerAccessory(
                        song = currentSong,
                        bitmap = bitmaps[currentSong.id],
                        accentColor = currentAccent,
                        isPlaying = player.isPlaying,
                        onExpand = { playerExpanded = true },
                        onToggle = { player = player.togglePlayback() },
                        onNext = { player = player.next(queue.size) },
                    )
                },
            )

            AnimatedVisibility(
                visible = playerExpanded,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                    initialOffsetY = { it / 2 },
                ) + fadeIn(),
                exit = slideOutVertically(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                    targetOffsetY = { it / 2 },
                ) + fadeOut(),
            ) {
                PlayerScreen(
                    state = player,
                    queue = queue,
                    enrichment = currentEnrichment,
                    bitmap = bitmaps[currentSong.id],
                    accentColor = currentAccent,
                    visualMode = visualMode,
                    onVisualModeChange = { visualMode = it },
                    onCollapse = { playerExpanded = false },
                    onPrevious = { player = player.previous(queue.size) },
                    onToggle = { player = player.togglePlayback() },
                    onNext = { player = player.next(queue.size) },
                    onSeek = { player = player.seek(it) },
                    onToggleFavorite = { player = player.toggleFavorite(currentSong.id) },
                    onCycleRepeat = {
                        player = player.cycleRepeatMode()
                        toast.show(player.repeatMode.label)
                    },
                    onSelectFromQueue = { idx ->
                        player = player.select(idx, queue.size)
                    },
                    onRefetchMetadata = {
                        scope.launch {
                            enrichSong(currentSong, force = true)
                            toast.show("已更新 LRCLIB 歌词与封面")
                        }
                    },
                    bitmaps = bitmaps,
                )
            }

            AlbumDetailSheet(
                state = albumSheetState,
                album = detailAlbum,
                bitmaps = bitmaps,
                onLoadAlbumTracks = { album ->
                    MetadataRepository.fetchAlbumTracks(album)
                },
                onPlayTrack = { selected, albumTracks ->
                    val existingIdx = queue.indexOfFirst { it.id == selected.id }
                    if (existingIdx >= 0) {
                        player = player.select(existingIdx, queue.size).copy(isPlaying = true)
                    } else {
                        val additions = albumTracks.filter { candidate ->
                            queue.none { it.id == candidate.id }
                        }
                        val updatedQueue = queue + additions
                        val targetIdx = updatedQueue.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
                        queue = updatedQueue
                        player = player.select(targetIdx, updatedQueue.size).copy(isPlaying = true)
                    }
                    playerExpanded = true
                },
            )

            NcsDownloadSheet(
                state = ncsSheetState,
                query = ncsQuery,
                results = ncsResults,
                searching = searchingNcs,
                downloadingIds = downloadingNcsIds,
                existingIds = remember(queue) { queue.map { it.id }.toSet() },
                existingKeys = remember(queue) {
                    queue.map { "${it.title.lowercase()}|${it.primaryArtist.lowercase()}" }.toSet()
                },
                bitmaps = bitmaps,
                onQueryChange = { ncsQuery = it },
                onSearch = ::triggerNcsSearch,
                onDownloadAndPlay = { song -> addOrPlayDownloadedSong(song, autoOpenLyrics = true) },
                onDownloadBatch = ::downloadNcsBatch,
            )

            MochiToastHost(toast)
        }
    }
}

@Composable
private fun MiniPlayerAccessory(
    song: Song,
    bitmap: Bitmap?,
    accentColor: Color,
    isPlaying: Boolean,
    onExpand: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Button
                contentDescription = "打开播放页"
            }
            .clickable(onClick = onExpand)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArtwork(
            bitmap = bitmap,
            seedColor = accentColor,
            cornerRadius = 10.dp,
            iconSize = 16.dp,
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = styles.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = styles.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Normal,
                ),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MochiIconButton(
                onClick = onToggle,
                size = 36.dp,
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                    container = Color.Transparent,
                    content = colors.onSurface,
                ),
            ) {
                MochiLucideIcon(
                    name = if (isPlaying) "pause" else "play",
                    size = 18.dp,
                    style = MochiIconStyle.Filled,
                    contentDescription = if (isPlaying) "迷你栏暂停" else "迷你栏播放",
                )
            }
            MochiIconButton(
                onClick = onNext,
                size = 36.dp,
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                    container = Color.Transparent,
                    content = colors.onSurface,
                ),
            ) {
                MochiLucideIcon(
                    name = "skip-forward",
                    size = 18.dp,
                    style = MochiIconStyle.Filled,
                    contentDescription = "迷你栏下一首",
                )
            }
        }
    }
}
