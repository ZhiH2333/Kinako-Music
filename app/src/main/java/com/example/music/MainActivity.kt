package com.example.music

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

private const val RouteHome = "home"
private const val RoutePlayer = "player"
private const val RouteSettings = "settings"
private const val SourceNowPlaying = "now-playing"
private const val SourceSettings = "settings"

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
        label = "音乐",
        selectedIcon = { tint -> MochiLucideIcon("house", tint = tint, style = MochiIconStyle.Filled) },
    ) { tint -> MochiLucideIcon("house", tint = tint) },
    MochiTabItem(
        label = "曲库",
        selectedIcon = { tint -> MochiLucideIcon("list-music", tint = tint, style = MochiIconStyle.Filled) },
    ) { tint -> MochiLucideIcon("list-music", tint = tint) },
    MochiTabItem(
        label = "专辑",
        selectedIcon = { tint -> MochiLucideIcon("disc-album", tint = tint, style = MochiIconStyle.Filled) },
    ) { tint -> MochiLucideIcon("disc-album", tint = tint) },
)

@Composable
private fun MusicApp() {
    val context = LocalContext.current
    val listenStore = remember { ListenStore(context) }
    var settings by rememberSaveable { mutableStateOf(AppSettings()) }
    var visualMode by rememberSaveable { mutableStateOf(settings.defaultVisualMode) }
    var player by rememberSaveable { mutableStateOf(PlayerState()) }
    var records by remember { mutableStateOf(listenStore.loadRecords()) }

    var queue by remember { mutableStateOf<List<Song>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(LocalLibrary.hasAudioPermission(context)) }
    var scanNonce by remember { mutableIntStateOf(0) }
    val enrichments = remember { mutableStateMapOf<String, SongEnrichment>() }
    val bitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val extractedColors = remember { mutableStateMapOf<String, Color>() }

    var albumSearchQuery by rememberSaveable { mutableStateOf("") }
    var fetchingAll by remember { mutableStateOf(false) }
    var detailAlbum by remember { mutableStateOf<Album?>(null) }
    val albumSheetState = rememberMochiSheetState(detents = listOf(MochiSheetDetent.Medium))
    val toast = rememberMochiToastState()
    val scope = rememberCoroutineScope()
    val playback = remember { PlaybackController(context) }
    val nav = rememberMochiNavigator(RouteHome)
    val tabState = rememberMochiTabScaffoldState()

    DisposableEffect(playback) {
        onDispose { playback.release() }
    }

    LaunchedEffect(Unit) {
        val favorites = listenStore.loadFavorites()
        if (favorites.isNotEmpty()) {
            player = player.copy(favorites = favorites)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionGranted = granted
        if (granted) {
            scanNonce += 1
        } else {
            toast.show("未获得音乐读取权限，暂时无法扫描本地曲库")
        }
    }

    suspend fun rescanLibrary() {
        scanning = true
        val scanned = LocalLibrary.scan(context)
        queue = scanned
        if (player.index >= scanned.size) {
            player = player.copy(index = 0, progress = 0f, isPlaying = false)
        }
        scanning = false
        if (scanned.isEmpty()) {
            toast.show("没有扫描到本地音乐")
        }
    }

    LaunchedEffect(Unit) {
        if (!permissionGranted) {
            permissionLauncher.launch(LocalLibrary.audioPermission())
        }
    }

    LaunchedEffect(permissionGranted, scanNonce) {
        if (!permissionGranted) return@LaunchedEffect
        rescanLibrary()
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
        if (song.id == placeholderSong.id) return
        val existing = enrichments[song.id] ?: SongEnrichment()
        var merged = existing

        if (bitmaps[song.id] == null || force) {
            val embedded = LocalLibrary.loadArtwork(context, song)
            if (embedded != null) {
                bitmaps[song.id] = embedded
                extractedColors[song.id] = MetadataRepository.extractDominantColor(
                    embedded,
                    Color(song.seedColorArgb),
                )
            }
        }

        if (settings.autoFetchMetadata && (force || !existing.metadataFetched)) {
            val fetched = MetadataRepository.fetchTrackMetadata(song)
            val latest = enrichments[song.id] ?: merged
            merged = latest.copy(
                album = song.album.ifBlank { fetched.album } ?: latest.album,
                year = song.year.ifBlank { fetched.year } ?: latest.year,
                genre = fetched.genre ?: song.genre.ifBlank { null } ?: latest.genre,
                artworkUrl = fetched.artworkUrl ?: song.artworkUrl ?: latest.artworkUrl,
                metadataFetched = true,
            )
            enrichments[song.id] = merged
        }

        val artUrl = merged.artworkUrl ?: song.artworkUrl
        if (bitmaps[song.id] == null && artUrl != null) {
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

    }

    suspend fun loadLyrics(song: Song, force: Boolean = false, localOnly: Boolean = false) {
        if (song.id == placeholderSong.id) return
        val existing = enrichments[song.id] ?: SongEnrichment()
        if (!force && lyricsResolved(existing.lyricsSource)) return

        val local = LocalLibrary.readLocalLyrics(song)
        val cached = if (force || localOnly) null else MetadataRepository.cachedLyrics(song.id)
        val ready = preferLocalLyrics(local, cached)
        if (ready != null) {
            if (local.isNotEmpty()) {
                MetadataRepository.fetchLyrics(song, localLyrics = local)
            }
            val latest = enrichments[song.id] ?: existing
            enrichments[song.id] = latest.copy(lyrics = ready.first, lyricsSource = ready.second)
            return
        }
        if (localOnly || (!force && !settings.autoFetchLyrics)) return

        val beforeSearch = enrichments[song.id] ?: existing
        enrichments[song.id] = beforeSearch.copy(lyricsSource = LyricsSource.Searching)
        try {
            val (lines, source) = MetadataRepository.fetchLyrics(
                song,
                forceRefresh = force,
                localLyrics = emptyList(),
            )
            val latest = enrichments[song.id] ?: beforeSearch
            enrichments[song.id] = latest.copy(lyrics = lines, lyricsSource = source)
        } catch (cancelled: CancellationException) {
            val latest = enrichments[song.id]
            if (latest?.lyricsSource == LyricsSource.Searching) {
                enrichments[song.id] = latest.copy(
                    lyrics = beforeSearch.lyrics,
                    lyricsSource = beforeSearch.lyricsSource,
                )
            }
            throw cancelled
        }
    }

    fun refreshAllMetadata() {
        if (fetchingAll) return
        scope.launch {
            fetchingAll = true
            queue.forEach { song ->
                enrichSong(song, force = true)
                loadLyrics(song, force = true)
            }
            fetchingAll = false
            toast.show("已完成曲库封面与歌词刷新")
        }
    }

    fun requestLibraryAccess() {
        if (LocalLibrary.hasAudioPermission(context)) {
            permissionGranted = true
            scanNonce += 1
        } else {
            permissionLauncher.launch(LocalLibrary.audioPermission())
        }
    }

    fun openPlayer() {
        if (queue.isEmpty() || nav.current == RoutePlayer) return
        nav.push(RoutePlayer, MochiPageTransition.MochiCardLift, from = SourceNowPlaying)
    }

    fun checkpointListen(song: Song, furthestMs: Long, durationMs: Long, sessionStarted: Boolean) {
        if (song.id == placeholderSong.id) return
        val updated = ListenStats.applyCheckpoint(
            previous = records[song.id],
            songId = song.id,
            furthestMs = furthestMs,
            durationMs = durationMs,
            now = System.currentTimeMillis(),
            sessionStarted = sessionStarted,
        )
        records = records + (song.id to updated)
        listenStore.saveRecords(records)
    }

    LaunchedEffect(currentSong.id, currentSong.mediaUri, queue.size) {
        if (queue.isEmpty() || currentSong.mediaUri.isBlank()) {
            playback.pause()
            return@LaunchedEffect
        }
        playback.load(currentSong, playWhenReady = player.isPlaying, startProgress = player.progress)
    }

    LaunchedEffect(player.isPlaying, currentSong.id, queue.size) {
        if (queue.isEmpty() || currentSong.mediaUri.isBlank()) return@LaunchedEffect
        if (player.isPlaying) playback.play() else playback.pause()
    }

    LaunchedEffect(player.isPlaying, currentSong.id, queue.size, player.repeatMode) {
        if (queue.isEmpty() || currentSong.id == placeholderSong.id) return@LaunchedEffect
        val song = currentSong
        val durationNow = {
            playback.durationMs.takeIf { it > 0L } ?: (song.durationSeconds * 1000L)
        }
        if (!player.isPlaying) {
            checkpointListen(song, playback.positionMs, durationNow(), sessionStarted = false)
            return@LaunchedEffect
        }
        var sessionStarted = true
        var sinceCheckpoint = 0
        try {
            while (player.isPlaying && player.currentSong(queue).id == song.id) {
                delay(1_000L)
                sinceCheckpoint += 1
                val duration = durationNow()
                val position = playback.positionMs
                if (playback.hasEnded) {
                    checkpointListen(song, duration, duration, sessionStarted)
                    if (player.repeatMode == RepeatMode.One) {
                        playback.seekTo(0f)
                        playback.play()
                        player = player.copy(progress = 0f)
                        sessionStarted = true
                    } else {
                        player = player.advanceOnTrackEnd(queue.size)
                    }
                } else {
                    if (duration > 0L) {
                        player = player.seek(position.toFloat() / duration.toFloat())
                    }
                    if (sinceCheckpoint >= 10) {
                        checkpointListen(song, position, duration, sessionStarted)
                        sessionStarted = false
                        sinceCheckpoint = 0
                    }
                }
            }
        } finally {
            checkpointListen(song, playback.positionMs, durationNow(), sessionStarted)
        }
    }

    LaunchedEffect(player.favorites) {
        listenStore.saveFavorites(player.favorites)
    }

    LaunchedEffect(currentSong.id, settings.autoFetchMetadata) {
        enrichSong(currentSong, force = false)
    }

    LaunchedEffect(queue.size, settings.autoFetchMetadata) {
        if (!settings.autoFetchMetadata) return@LaunchedEffect
        for (song in queue) {
            if (song.id != currentSong.id && enrichments[song.id]?.metadataFetched != true) {
                enrichSong(song, force = false)
            }
        }
    }

    val lyricQueueKey = queue.joinToString(separator = ",") { it.id }
    LaunchedEffect(lyricQueueKey, currentSong.id, settings.autoFetchLyrics) {
        if (queue.isEmpty()) return@LaunchedEffect
        val ordered = buildList {
            queue.firstOrNull { it.id == currentSong.id }?.let(::add)
            queue.filter { it.id != currentSong.id }.forEach(::add)
        }
        ordered.forEach { song -> loadLyrics(song, force = false, localOnly = true) }
        if (!settings.autoFetchLyrics) return@LaunchedEffect
        ordered.forEach { song -> loadLyrics(song, force = false) }
    }

    val materials = if (settings.glassMaterials) mochiGlassMaterials() else MochiMaterials()

    MochiTheme(colors = colorScheme, materials = materials) {
        ProvideMochiOverscroll {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MochiTheme.colorScheme.background),
            ) {
                MochiNavHost(nav) { route ->
                    when (route) {
                        RouteSettings -> SettingsScreen(
                            settings = settings,
                            enrichedCount = enrichments.values.count { it.metadataFetched },
                            totalCount = queue.size,
                            fetchingAll = fetchingAll,
                            scanning = scanning,
                            onSettingsChange = { updated ->
                                if (updated.defaultVisualMode != settings.defaultVisualMode) {
                                    visualMode = updated.defaultVisualMode
                                }
                                settings = updated
                            },
                            onRefreshAllMetadata = ::refreshAllMetadata,
                            onRescanLibrary = ::requestLibraryAccess,
                            onBack = { nav.pop() },
                        )

                        RoutePlayer -> PlayerScreen(
                            state = player,
                            queue = queue,
                            enrichment = currentEnrichment,
                            bitmap = bitmaps[currentSong.id],
                            accentColor = currentAccent,
                            visualMode = visualMode,
                            onVisualModeChange = { visualMode = it },
                            onCollapse = { nav.pop() },
                            onPrevious = { player = player.previous(queue.size) },
                            onToggle = { player = player.togglePlayback() },
                            onNext = { player = player.next(queue.size) },
                            onSeek = { value ->
                                player = player.seek(value)
                                playback.seekTo(value)
                            },
                            onToggleFavorite = { player = player.toggleFavorite(currentSong.id) },
                            onCycleRepeat = {
                                player = player.cycleRepeatMode()
                                toast.show(player.repeatMode.label)
                            },
                            onSelectFromQueue = { idx ->
                                player = player.select(idx, queue.size).copy(isPlaying = true)
                            },
                            onRefetchMetadata = {
                                scope.launch {
                                    loadLyrics(currentSong, force = true)
                                    toast.show("已重新搜寻歌词")
                                }
                            },
                            bitmaps = bitmaps,
                        )

                        else -> Box(Modifier.fillMaxSize()) {
                            MochiTabScaffold(
                                items = RootTabs,
                                state = tabState,
                                adaptiveNavigation = false,
                                collapseOnScroll = false,
                                behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
                            ) { index ->
                                when (index) {
                                    0 -> MusicHomeScreen(
                                        queue = queue,
                                        records = records.values,
                                        bitmaps = bitmaps,
                                        scanning = scanning,
                                        permissionGranted = permissionGranted,
                                        onPlaySong = { song ->
                                            val idx = queue.indexOfFirst { it.id == song.id }
                                            if (idx >= 0) {
                                                player = player.select(idx, queue.size).copy(isPlaying = true)
                                                openPlayer()
                                            }
                                        },
                                        onOpenAlbum = { album ->
                                            detailAlbum = album
                                            albumSheetState.show()
                                        },
                                        onOpenSettings = {
                                            nav.push(RouteSettings, MochiPageTransition.MochiCardLift, from = SourceSettings)
                                        },
                                        onRequestPermission = ::requestLibraryAccess,
                                        onRescan = { scanNonce += 1 },
                                    )

                                    1 -> LibraryScreen(
                                        queue = queue,
                                        player = player,
                                        enrichments = enrichments,
                                        bitmaps = bitmaps,
                                        scanning = scanning,
                                        permissionGranted = permissionGranted,
                                        onSelectSong = { idx ->
                                            player = player.select(idx, queue.size).copy(isPlaying = true)
                                        },
                                        onRequestPermission = ::requestLibraryAccess,
                                        onRescan = { scanNonce += 1 },
                                    )

                                    else -> AlbumsScreen(
                                        queue = queue,
                                        enrichments = enrichments,
                                        bitmaps = bitmaps,
                                        searchQuery = albumSearchQuery,
                                        onQueryChange = { albumSearchQuery = it },
                                        onOpenAlbum = { album ->
                                            detailAlbum = album
                                            albumSheetState.show()
                                        },
                                    )
                                }
                            }

                            if (queue.isNotEmpty()) {
                                MiniPlayerAccessory(
                                    song = currentSong,
                                    bitmap = bitmaps[currentSong.id],
                                    accentColor = currentAccent,
                                    isPlaying = player.isPlaying,
                                    onExpand = ::openPlayer,
                                    onToggle = { player = player.togglePlayback() },
                                    onNext = { player = player.next(queue.size) },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                        .padding(start = 20.dp, end = 20.dp, bottom = 76.dp),
                                )
                            }
                        }
                    }
                }

                AlbumDetailSheet(
                    state = albumSheetState,
                    album = detailAlbum,
                    bitmaps = bitmaps,
                    onPlayTrack = { selected, _ ->
                        val existingIdx = queue.indexOfFirst { it.id == selected.id }
                        if (existingIdx >= 0) {
                            player = player.select(existingIdx, queue.size).copy(isPlaying = true)
                        }
                        openPlayer()
                    },
                )

                MochiToastHost(toast)
            }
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
    modifier: Modifier = Modifier,
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(colors.surfaceContainerHigh, MochiCapsule)
            .mochiNavSource(SourceNowPlaying, cornerRadius = 24.dp, color = colors.surfaceContainerHigh)
            .semantics {
                role = Role.Button
                contentDescription = "打开播放页"
            }
            .clickable(onClick = onExpand)
            .padding(start = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArtwork(
            bitmap = bitmap,
            seedColor = accentColor,
            cornerRadius = 16.dp,
            iconSize = 16.dp,
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = styles.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = styles.labelSmall,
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
                size = 44.dp,
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                    container = Color.Transparent,
                    content = colors.onSurface,
                ),
            ) {
                MochiLucideIcon(
                    name = if (isPlaying) "pause" else "play",
                    size = 18.dp,
                    style = MochiIconStyle.Filled,
                    contentDescription = if (isPlaying) "暂停" else "播放",
                )
            }
            MochiIconButton(
                onClick = onNext,
                size = 44.dp,
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                    container = Color.Transparent,
                    content = colors.onSurface,
                ),
            ) {
                MochiLucideIcon(
                    name = "skip-forward",
                    size = 18.dp,
                    style = MochiIconStyle.Filled,
                    contentDescription = "下一首",
                )
            }
        }
    }
}
