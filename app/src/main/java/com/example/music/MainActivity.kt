package com.example.music

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.analysis.LoudnessScanner
import com.example.music.audio.AudioPipeline
import com.example.music.library.DuplicateDetector
import com.example.music.library.PlaylistIo
import com.example.music.library.PlaylistMatcher
import com.example.music.library.SmartPlaylistKind
import com.example.music.library.SmartPlaylists
import com.example.music.lyrics.LyricCandidate
import com.example.music.lyrics.FloatingLyricsService
import com.example.music.network.NasSources
import com.example.music.playback.AlarmReceiver
import com.example.music.playback.PlaybackConnection
import com.example.music.ui.ArtistDetailScreen
import com.example.music.ui.ArtistsScreen
import com.example.music.ui.FoldersScreen
import com.example.music.ui.GenreScreen
import com.example.music.ui.LyricCandidateScreen
import com.example.music.ui.LyricEditorScreen
import com.example.music.ui.PlaylistsScreen
import com.example.music.ui.SongCollectionScreen
import com.example.music.ui.SongDetailScreen
import com.example.music.ui.StatsScreen
import com.example.music.ui.ToolsScreen
import com.example.music.ui.YearScreen
import java.io.File
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.mochiNavSharedElement
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

private const val RouteHome = "home"
private const val RoutePlayer = "player"
private const val RouteSettings = "settings"
private const val RouteAlbum = "album"
private const val SourceNowPlaying = "now-playing"
private const val SourceSettings = "settings"

class MainActivity : ComponentActivity() {
    internal val incomingUri = mutableStateOf<String?>(null)
    internal val incomingAutoplay = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        setContent { MusicApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri = intent?.data ?: @Suppress("DEPRECATION") intent?.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        if (uri != null) {
            incomingUri.value = uri.toString()
            intent?.putExtra("open_uri", uri.toString())
        }
        if (intent?.getBooleanExtra(AlarmReceiver.EXTRA_AUTOPLAY, false) == true) {
            incomingAutoplay.value = true
            intent.putExtra("autoplay", true)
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
    val app = context.applicationContext as MusicApplication
    val repository = app.repository
    val settingsStore = app.settingsStore
    val listenStore = remember { ListenStore(context) }
    val settings by settingsStore.settings.collectAsStateWithLifecycle(AppSettings())
    var visualMode by rememberSaveable { mutableStateOf(settings.defaultVisualMode) }
    var visualModeReady by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(settings.defaultVisualMode) {
        if (!visualModeReady) {
            visualMode = settings.defaultVisualMode
            visualModeReady = true
        }
    }
    var records by remember { mutableStateOf(listenStore.loadRecords()) }

    var library by remember { mutableStateOf<List<Song>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(LocalLibrary.hasAudioPermission(context)) }
    var scanNonce by remember { mutableIntStateOf(0) }
    val enrichments = remember { mutableStateMapOf<String, SongEnrichment>() }
    val bitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val extractedColors = remember { mutableStateMapOf<String, Color>() }

    var albumSearchQuery by rememberSaveable { mutableStateOf("") }
    var fetchingAll by remember { mutableStateOf(false) }
    var detailAlbum by remember { mutableStateOf<Album?>(null) }
    var browseOpen by remember { mutableStateOf(false) }
    var browseMode by rememberSaveable { mutableIntStateOf(0) }
    var collectionTitle by remember { mutableStateOf<String?>(null) }
    var collectionSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var statsReport by remember { mutableStateOf<com.example.music.analysis.ListenReport?>(null) }
    var toolsOpen by remember { mutableStateOf(false) }
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var pinInput by rememberSaveable { mutableStateOf("") }
    var pinSetup by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var nasOpen by remember { mutableStateOf(false) }
    var nasUrl by rememberSaveable { mutableStateOf("") }
    var nasUser by rememberSaveable { mutableStateOf("") }
    var nasPassword by rememberSaveable { mutableStateOf("") }
    var abArmed by remember { mutableStateOf(false) }
    var abStart by remember { mutableStateOf<Long?>(null) }
    var playlistPairs by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var missingCount by remember { mutableIntStateOf(0) }
    var duplicateCount by remember { mutableIntStateOf(0) }
    var pendingPlay by remember { mutableStateOf<Pair<List<Song>, Song>?>(null) }
    var detailSong by remember { mutableStateOf<Song?>(null) }
    var lyricPickOpen by remember { mutableStateOf(false) }
    var lyricEditOpen by remember { mutableStateOf(false) }
    var lyricCandidates by remember { mutableStateOf<List<LyricCandidate>>(emptyList()) }
    var lyricSearching by remember { mutableStateOf(false) }
    var playlistPickSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var artistDetail by remember { mutableStateOf<String?>(null) }
    var relocateSong by remember { mutableStateOf<Song?>(null) }
    var coverSong by remember { mutableStateOf<Song?>(null) }
    var renamePlaylistId by remember { mutableStateOf<String?>(null) }
    var renamePlaylistDraft by remember { mutableStateOf("") }
    var musicBrainzChoices by remember { mutableStateOf<List<com.example.music.network.MusicBrainzCandidate>>(emptyList()) }
    var bookmarkRows by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var discoveryOpen by remember { mutableStateOf(false) }
    var lyricsToolsOpen by remember { mutableStateOf(false) }
    var snapshotText by remember { mutableStateOf("") }
    var snapshotName by remember { mutableStateOf("") }
    var ncsBookmarks by remember { mutableStateOf(loadNcsBookmarks(context)) }
    var rejectedRecommend by remember { mutableStateOf(loadRejectedRecommend(context)) }
    val albumSheetState = rememberMochiSheetState(detents = listOf(MochiSheetDetent.Medium))
    val toast = rememberMochiToastState()
    val scope = rememberCoroutineScope()
    val playback = remember { PlaybackConnection(context) }
    val playbackState by playback.state.collectAsState()
    val nav = rememberMochiNavigator(RouteHome)
    val tabState = rememberMochiTabScaffoldState()
    val wide = LocalConfiguration.current.screenWidthDp >= 840

    DisposableEffect(playback) {
        playback.connect()
        onDispose { playback.release() }
    }

    LaunchedEffect(Unit) {
        while (true) {
            playback.refreshProgress()
            delay(250L)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        permissionGranted = result[LocalLibrary.audioPermission()] == true || LocalLibrary.hasAudioPermission(context)
        if (permissionGranted) scanNonce += 1 else toast.show("未获得音乐读取权限，暂时无法扫描本地曲库")
    }

    val lyricImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }
            val song = library.firstOrNull { it.id == playbackState.currentId } ?: library.firstOrNull()
            if (song == null) {
                toast.show("当前没有可写入歌词的歌曲")
                return@launch
            }
            val parsed = parseLrc(raw).ifEmpty { parsePlainLyrics(raw, song.durationSeconds) }
            if (parsed.isEmpty()) {
                toast.show("无法解析这个歌词文件")
            } else {
                repository.setLyrics(song.id, raw)
                MetadataRepository.applyLyrics(song.id, parsed, LyricsSource.Sidecar)
                library = repository.allSongs()
                enrichments[song.id] = (enrichments[song.id] ?: SongEnrichment()).copy(
                    lyrics = parsed,
                    lyricsSource = LyricsSource.Sidecar,
                )
                toast.show("已导入歌词")
            }
        }
    }
    val coverLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val song = coverSong ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }
            if (bytes == null) {
                toast.show("无法读取封面图片")
            } else {
                repository.writeCover(song, bytes)
                library = repository.allSongs()
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bitmaps[song.id] = it }
                toast.show("已更换封面")
            }
            coverSong = null
        }
    }
    val playlistExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = com.example.music.library.PlaylistIo.toM3u(library)
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } != null
                }.getOrDefault(false)
            }
            toast.show(if (ok) "已导出播放列表，可用导入重新读取" else "导出失败")
        }
    }
    val snapshotLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            snapshotName = uri.lastPathSegment ?: "import.m3u"
            snapshotText = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }
            if (snapshotText.isBlank()) toast.show("无法读取歌单快照")
        }
    }
    val playlistImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = uri.lastPathSegment ?: "playlist.m3u"
            val bytes = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            }
            val matched = PlaylistMatcher.match(PlaylistIo.parseBytes(name, bytes), library)
            if (matched.isEmpty()) {
                toast.show("播放列表里没有匹配到曲库歌曲")
            } else {
                repository.savePlaylist("pl-${System.currentTimeMillis()}", name.substringBeforeLast('.'), matched.map { it.id })
                playlistPairs = repository.playlists().map { it.id to it.name }
                toast.show("已导入 ${matched.size} 首")
            }
        }
    }
    val relocateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val song = relocateSong ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val path = uri.path.orEmpty()
            repository.relocate(song.id, uri.toString(), path, path.substringBeforeLast('/', ""))
            library = repository.allSongs()
            missingCount = repository.missing().size
            collectionSongs = repository.missing()
            toast.show("已重新定位 ${song.title}")
            relocateSong = null
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            scope.launch {
                val count = repository.addDocumentLibrary(uri, uri.lastPathSegment ?: "文件夹")
                library = repository.allSongs()
                toast.show("已加入文件夹曲库，$count 首")
            }
        }
    }

    suspend fun rescanLibrary() {
        scanning = true
        repository.scanLocal(incremental = library.isNotEmpty(), enrichTags = false) {}
        repository.enrichMissingTags()
        library = repository.allSongs()
        missingCount = repository.missing().size
        duplicateCount = DuplicateDetector.groups(library).size
        playlistPairs = repository.playlists().map { it.id to it.name }
        scanning = false
        if (library.isEmpty()) toast.show("没有扫描到本地音乐")
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!permissionGranted) add(LocalLibrary.audioPermission())
            LocalLibrary.notificationPermission()?.let { add(it) }
        }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
        library = repository.allSongs()
        val storedFavorites = listenStore.loadFavorites()
        storedFavorites.forEach { repository.setFavorite(it, true) }
        if (storedFavorites.isNotEmpty()) library = repository.allSongs()
    }

    LaunchedEffect(permissionGranted, scanNonce) {
        if (!permissionGranted) return@LaunchedEffect
        rescanLibrary()
    }

    DisposableEffect(permissionGranted) {
        if (!permissionGranted) return@DisposableEffect onDispose { }
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scanNonce += 1
            }
        }
        val uri = if (Build.VERSION.SDK_INT >= 29) {
            android.provider.MediaStore.Audio.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL)
        } else {
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        context.contentResolver.registerContentObserver(uri, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    LaunchedEffect(settings.playbackSpeed, settings.playbackPitch) {
        playback.setSpeedPitch(settings.playbackSpeed, settings.playbackPitch)
    }
    LaunchedEffect(
        settings.replayGain,
        settings.equalizerEnabled,
        settings.eqBands,
        settings.channelMode,
        settings.preferredDeviceId,
        settings.skipSilence,
        settings.gapless,
        settings.pauseAfterEachTrack,
        settings.crossfadeMs,
        settings.parametricEq,
        settings.dspOrder,
    ) {
        playback.applyAudioSettings()
    }
    LaunchedEffect(settings.httpApiEnabled, settings.httpApiLan, settings.httpApiToken) {
        if (settings.httpApiEnabled && settings.httpApiToken.isBlank()) {
            settingsStore.update { it.copy(httpApiToken = java.util.UUID.randomUUID().toString()) }
        } else {
            app.startApiIfNeeded(settings.httpApiEnabled, settings.httpApiLan, settings.httpApiToken)
        }
    }

    val libraryById = remember(library) { library.associateBy { it.id } }
    val queue = if (!playbackState.queueLoaded) {
        emptyList()
    } else {
        playbackState.queueIds.mapNotNull { id -> libraryById[id] }
    }
    val currentSong = playbackState.currentId?.let { id -> libraryById[id] }
        ?: queue.getOrNull(playbackState.index)
        ?: placeholderSong
    LaunchedEffect(currentSong.id) {
        bookmarkRows = if (currentSong.id == placeholderSong.id) emptyList() else {
            repository.bookmarks(currentSong.id).map { it.positionMs to it.label }
        }
    }
    val player = PlayerState(
        index = playbackState.index.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
        isPlaying = playbackState.isPlaying,
        progress = if (playbackState.durationMs > 0) {
            playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()
        } else {
            0f
        },
        positionMs = playbackState.positionMs,
        durationMs = playbackState.durationMs,
        repeatMode = playbackState.repeatMode,
        favorites = library.filter { it.favorite }.map { it.id }.toSet() + listenStore.loadFavorites(),
        currentTrackId = currentSong.id,
        speed = settings.playbackSpeed,
    )
    val currentEnrichment = enrichments[currentSong.id] ?: SongEnrichment()
    val currentAccent = if (settings.dynamicAlbumColor) {
        extractedColors[currentSong.id] ?: Color(currentSong.seedColorArgb)
    } else {
        Color(0xFF4A7D6B)
    }
    val darkTheme = when (settings.themeMode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val colorScheme = animateMochiColorScheme(
        if (darkTheme) {
            darkColorScheme(
                keyColor = currentAccent,
                style = settings.palette.style,
                pureBlackDark = settings.pureBlackDark,
            )
        } else {
            lightColorScheme(
                keyColor = currentAccent,
                style = settings.palette.style,
            )
        },
    )
    val outputs = remember(settings.preferredDeviceId, scanNonce) { AudioPipeline.listOutputs(context) }
    val audioPath = AudioPipeline.describePath(
        currentSong.takeIf { it.id != placeholderSong.id },
        settings,
        outputs.firstOrNull { it.id == settings.preferredDeviceId } ?: outputs.firstOrNull(),
        decoderName = playbackState.decoderName,
        observedSampleRate = playbackState.sampleRate,
        observedChannels = playbackState.channels,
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
            merged = merged.copy(
                album = song.album.ifBlank { fetched.album } ?: merged.album,
                year = song.year.ifBlank { fetched.year } ?: merged.year,
                genre = fetched.genre ?: song.genre.ifBlank { null } ?: merged.genre,
                artworkUrl = fetched.artworkUrl ?: song.artworkUrl ?: merged.artworkUrl,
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
                extractedColors[song.id] = MetadataRepository.extractDominantColor(bmp, Color(song.seedColorArgb))
            }
        }
    }

    suspend fun loadLyrics(song: Song, force: Boolean = false, localOnly: Boolean = false) {
        if (song.id == placeholderSong.id) return
        val existing = enrichments[song.id] ?: SongEnrichment()
        if (!force && lyricsResolved(existing.lyricsSource) && existing.lyrics.isNotEmpty()) return
        val beforeSearch = enrichments[song.id] ?: existing
        if (!localOnly && (force || settings.autoFetchLyrics)) {
            enrichments[song.id] = beforeSearch.copy(lyricsSource = LyricsSource.Searching)
        }
        try {
            val next = queue.getOrNull(playbackState.index + 1)
            val state = app.lyricsCoordinator.load(
                song = song,
                allowOnline = !localOnly && (force || settings.autoFetchLyrics),
                forceRefresh = force,
                dataSaver = settings.dataSaver,
                nextSong = next,
            )
            if (currentSong.id != song.id) return
            val latest = enrichments[song.id] ?: beforeSearch
            enrichments[song.id] = latest.copy(
                lyrics = state.document?.lines.orEmpty(),
                lyricsSource = if (state.searching) LyricsSource.Searching else state.source,
            )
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
            library.forEach { song ->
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
            permissionLauncher.launch(arrayOf(LocalLibrary.audioPermission()))
        }
    }

    fun playSongs(songs: List<Song>, start: Song, openPlayer: Boolean = true) {
        if (!playbackState.connected) {
            pendingPlay = songs to start
        } else {
            playback.playQueue(songs, start.id, play = true)
        }
        if (openPlayer && !wide && nav.current != RoutePlayer) {
            nav.push(RoutePlayer, MochiPageTransition.MochiCardLift, from = SourceNowPlaying)
        }
    }

    fun openPlayer() {
        if (queue.isEmpty() || wide || nav.current == RoutePlayer) return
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

    LaunchedEffect(playbackState.connected, pendingPlay) {
        val pending = pendingPlay ?: return@LaunchedEffect
        if (!playbackState.connected) return@LaunchedEffect
        playback.playQueue(pending.first, pending.second.id, play = true)
        pendingPlay = null
    }

    val incomingUri = (context as? MainActivity)?.incomingUri?.value
    val incomingAutoplay = (context as? MainActivity)?.incomingAutoplay?.value == true
    LaunchedEffect(library, playbackState.connected, incomingUri, incomingAutoplay) {
        if (incomingUri != null) {
            val match = library.find { it.mediaUri == incomingUri || it.path == incomingUri || it.filePath == incomingUri }
            if (match != null) {
                playSongs(library, match)
                (context as? MainActivity)?.incomingUri?.value = null
            }
        }
        if (incomingAutoplay && library.isNotEmpty() && playbackState.connected) {
            playback.play()
            (context as? MainActivity)?.incomingAutoplay?.value = false
        }
    }

    LaunchedEffect(player.isPlaying, currentSong.id, queue.size, player.repeatMode) {
        if (queue.isEmpty() || currentSong.id == placeholderSong.id) return@LaunchedEffect
        val song = currentSong
        val durationNow = {
            playbackState.durationMs.takeIf { it > 0L } ?: (song.durationSeconds * 1000L)
        }
        if (!player.isPlaying) {
            checkpointListen(song, playbackState.positionMs, durationNow(), sessionStarted = false)
            return@LaunchedEffect
        }
        var sessionStarted = true
        var sinceCheckpoint = 0
        try {
            while (playback.state.value.isPlaying && playback.state.value.currentId == song.id) {
                delay(1_000L)
                sinceCheckpoint += 1
                val snapshot = playback.state.value
                val duration = snapshot.durationMs.takeIf { it > 0L } ?: durationNow()
                if (sinceCheckpoint >= 10) {
                    checkpointListen(song, snapshot.positionMs, duration, sessionStarted)
                    sessionStarted = false
                    sinceCheckpoint = 0
                }
            }
        } finally {
            checkpointListen(song, playback.state.value.positionMs, durationNow(), sessionStarted)
        }
    }

    LaunchedEffect(player.favorites) {
        listenStore.saveFavorites(player.favorites)
    }

    LaunchedEffect(currentSong.id, settings.autoFetchMetadata) {
        enrichSong(currentSong, force = false)
    }

    LaunchedEffect(library.size, settings.autoFetchMetadata) {
        if (!settings.autoFetchMetadata) return@LaunchedEffect
        for (song in library) {
            if (song.id != currentSong.id && enrichments[song.id]?.metadataFetched != true) {
                enrichSong(song, force = false)
            }
        }
    }

    LaunchedEffect(currentSong.id, settings.autoFetchLyrics) {
        if (currentSong.id == placeholderSong.id) return@LaunchedEffect
        loadLyrics(currentSong, force = false, localOnly = !settings.autoFetchLyrics)
    }

    val materials = if (settings.glassMaterials) mochiGlassMaterials() else MochiMaterials()

    if (settings.pinEnabled && !unlocked) {
        MochiTheme(colors = darkColorScheme(keyColor = Color(0xFF4A7D6B), style = settings.palette.style, pureBlackDark = true)) {
            PinGate(
                value = pinInput,
                onValueChange = { pinInput = it },
                onSubmit = {
                    scope.launch {
                        if (com.example.music.security.PinHasher.verify(pinInput, settingsStore.pinHash())) {
                            unlocked = true
                            pinError = null
                        } else {
                            pinError = "PIN 不正确"
                        }
                    }
                },
                error = pinError,
            )
        }
        MochiToastHost(toast)
        return
    }

    if (pinSetup) {
        PinGate(
            value = pinInput,
            onValueChange = { pinInput = it },
            onSubmit = {
                scope.launch {
                    if (pinInput.length < 4) {
                        pinError = "PIN 至少 4 位"
                    } else {
                        settingsStore.setPinHash(com.example.music.security.PinHasher.hash(pinInput))
                        pinSetup = false
                        pinInput = ""
                        pinError = null
                        toast.show("已开启应用锁")
                    }
                }
            },
            error = pinError,
            title = "设置 PIN",
        )
        return
    }

    fun playerScreen(onCollapse: () -> Unit) = @Composable {
        PlayerScreen(
            state = player,
            queue = queue,
            enrichment = currentEnrichment,
            bitmap = bitmaps[currentSong.id],
            accentColor = currentAccent,
            visualMode = visualMode,
            onVisualModeChange = {
                visualMode = it
                playback.setSpectrumEnabled(it == PlayerVisualMode.Spectrum)
            },
            onCollapse = onCollapse,
            onPrevious = { playback.skipPrevious() },
            onToggle = { playback.toggle() },
            onNext = { playback.skipNext() },
            onSeek = { value -> playback.seekTo(value) },
            onToggleFavorite = {
                scope.launch {
                    val next = !player.isFavorite(currentSong.id)
                    repository.setFavorite(currentSong.id, next)
                    library = repository.allSongs()
                    listenStore.saveFavorites(
                        if (next) player.favorites + currentSong.id else player.favorites - currentSong.id,
                    )
                }
            },
            onCycleRepeat = {
                val mode = playback.cycleRepeatMode()
                toast.show(mode.label)
            },
            onSelectFromQueue = { idx -> playback.playIndex(idx) },
            onRefetchMetadata = {
                scope.launch {
                    loadLyrics(currentSong, force = true)
                    toast.show("已重新搜寻歌词")
                }
            },
            bitmaps = bitmaps,
            artistLabel = currentSong.artist,
            onOpenArtist = { artistDetail = currentSong.displayAlbumArtist },
            outputLabel = outputs.firstOrNull { it.id == settings.preferredDeviceId }?.name ?: "系统默认 · 音频信息",
            onOpenAudioInfo = {
                nav.push(RouteSettings, MochiPageTransition.MochiCardLift, from = SourceSettings)
            },
            bookmarks = bookmarkRows,
            onSeekBookmark = { playback.seekToMs(it) },
            globalOffsetMs = settings.lyricsOffsetMs,
            trackOffsetMs = currentSong.lyricsOffsetMs,
            sourceLabel = currentSong.album.ifBlank { "正在播放" },
            spectrumCapturing = visualMode == PlayerVisualMode.Spectrum && playbackState.isPlaying && settings.visualizer,
            spectrumReason = when {
                !settings.visualizer -> "频谱已在设置中关闭"
                !playbackState.isPlaying -> "暂停或缓冲时不捕获 PCM"
                visualMode != PlayerVisualMode.Spectrum -> "打开频谱页后开始捕获"
                else -> ""
            },
            reduceMotion = settings.reduceMotion,
            onPlayNext = {
                playback.playNext(currentSong.id)
            },
            onRemoveFromQueue = { idx -> playback.removeAt(idx) },
            onClearQueue = { playback.clearQueue() },
            onAppend = {
                playback.append(currentSong.id)
            },
            onRate = { rating ->
                scope.launch {
                    repository.setRating(currentSong.id, rating)
                    library = repository.allSongs()
                    toast.show("已评为 $rating 星")
                }
            },
            onBookmark = {
                scope.launch {
                    repository.addBookmark(currentSong.id, playbackState.positionMs, formatTimeMs(playbackState.positionMs))
                    toast.show("已添加书签")
                }
            },
            onToggleAb = {
                if (!abArmed) {
                    abStart = playbackState.positionMs
                    abArmed = true
                    toast.show("已标记 A 点，再次点击设置 B 点")
                } else {
                    val end = playbackState.positionMs
                    if (abStart == null || end <= abStart!!) {
                        toast.show("B 点必须晚于 A 点")
                    } else {
                        playback.setAbLoop(abStart, end)
                        toast.show("A-B 循环已开启")
                    }
                    abArmed = false
                }
            },
            onCycleSpeed = {
                val next = when (settings.playbackSpeed) {
                    1f -> 1.25f
                    1.25f -> 1.5f
                    1.5f -> 0.75f
                    else -> 1f
                }
                scope.launch { settingsStore.update { it.copy(playbackSpeed = next) } }
                playback.setSpeedPitch(next, settings.playbackPitch)
                toast.show("播放速度 ${next}x")
            },
            onMoveQueue = { from, to -> playback.move(from, to) },
            onSaveQueue = {
                scope.launch {
                    if (playbackState.queueIds.isEmpty()) {
                        toast.show("队列为空，无法保存")
                        return@launch
                    }
                    val name = "队列 ${java.util.UUID.randomUUID().toString().take(8)}"
                    repository.savePlaylist("pl-${java.util.UUID.randomUUID()}", name, playbackState.queueIds)
                    playlistPairs = repository.playlists().map { it.id to it.name }
                    toast.show("已保存当前队列")
                }
            },
            onPickLyrics = {
                lyricPickOpen = true
                lyricSearching = true
                scope.launch {
                    lyricCandidates = MetadataRepository.searchLyricCandidates(currentSong)
                    lyricSearching = false
                }
            },
            onImportLyrics = { lyricImportLauncher.launch(arrayOf("text/*", "application/octet-stream")) },
            onEditLyrics = { lyricEditOpen = true },
            onOpenLyricsTools = { lyricsToolsOpen = true },
        )
    }

    MochiTheme(colors = colorScheme, materials = materials) {
        ProvideMochiOverscroll {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MochiTheme.colorScheme.background),
            ) {
                BackHandler(enabled = browseOpen || collectionTitle != null || statsReport != null || toolsOpen || nasOpen || detailSong != null || lyricPickOpen || lyricEditOpen || artistDetail != null || playlistPickSongs.isNotEmpty() || detailAlbum != null || discoveryOpen || lyricsToolsOpen) {
                    when {
                        lyricsToolsOpen -> lyricsToolsOpen = false
                        discoveryOpen -> discoveryOpen = false
                        lyricEditOpen -> lyricEditOpen = false
                        lyricPickOpen -> lyricPickOpen = false
                        detailSong != null -> detailSong = null
                        detailAlbum != null -> detailAlbum = null
                        artistDetail != null -> artistDetail = null
                        playlistPickSongs.isNotEmpty() -> playlistPickSongs = emptyList()
                        nasOpen -> nasOpen = false
                        toolsOpen -> toolsOpen = false
                        statsReport != null -> statsReport = null
                        collectionTitle != null -> collectionTitle = null
                        browseMode != 0 -> browseMode = 0
                        else -> browseOpen = false
                    }
                }

                when {
                    discoveryOpen -> com.example.music.ui.DiscoveryScreen(
                        songs = library,
                        discoveryEnabled = settings.discoveryEnabled,
                        ncsBookmarks = ncsBookmarks,
                        snapshotText = snapshotText,
                        snapshotName = snapshotName,
                        rejectedIds = rejectedRecommend,
                        onBack = { discoveryOpen = false },
                        onPlayLocal = { song -> playSongs(library, song) },
                        onImportSnapshot = { snapshotLauncher.launch(arrayOf("text/*", "application/json", "application/octet-stream")) },
                        onAddNcs = { title, url ->
                            ncsBookmarks = ncsBookmarks + com.example.music.providers.NcsBookmark(
                                id = java.util.UUID.randomUUID().toString(),
                                title = title,
                                url = url,
                            )
                            saveNcsBookmarks(context, ncsBookmarks)
                        },
                        onReject = { id ->
                            rejectedRecommend = rejectedRecommend + id
                            saveRejectedRecommend(context, rejectedRecommend)
                        },
                        onResetCuration = {
                            rejectedRecommend = emptySet()
                            saveRejectedRecommend(context, rejectedRecommend)
                        },
                    )
                    lyricsToolsOpen -> ui.feice.mochi.navigation.MochiCompactTitleScaffold(
                        title = "歌词工具",
                        navigationIcon = { ui.feice.mochi.navigation.MochiBackButton(onClick = { lyricsToolsOpen = false }) },
                    ) {
                        ui.feice.mochi.list.MochiListSection {
                            ui.feice.mochi.list.MochiListRow(title = "重新搜寻歌词", onClick = {
                                lyricsToolsOpen = false
                                scope.launch { loadLyrics(currentSong, force = true) }
                            })
                            ui.feice.mochi.list.MochiListRow(title = "挑选歌词", onClick = {
                                lyricsToolsOpen = false
                                lyricPickOpen = true
                                lyricSearching = true
                                scope.launch {
                                    lyricCandidates = MetadataRepository.searchLyricCandidates(currentSong)
                                    lyricSearching = false
                                }
                            })
                            ui.feice.mochi.list.MochiListRow(title = "导入歌词", onClick = {
                                lyricsToolsOpen = false
                                lyricImportLauncher.launch(arrayOf("text/*", "application/octet-stream", "application/ttml+xml"))
                            })
                            ui.feice.mochi.list.MochiListRow(title = "编辑歌词", onClick = {
                                lyricsToolsOpen = false
                                lyricEditOpen = true
                            })
                            bookmarkRows.forEach { (position, label) ->
                                ui.feice.mochi.list.MochiListRow(
                                    title = label.ifBlank { "书签" },
                                    subtitle = formatTimeMs(position),
                                    onClick = { playback.seekToMs(position) },
                                )
                            }
                        }
                    }
                    lyricEditOpen -> LyricEditorScreen(
                        initialText = currentEnrichment.lyrics.joinToString("\n") { line ->
                            val total = line.timeMs
                            val m = total / 60_000
                            val s = (total % 60_000) / 1000
                            val cs = (total % 1000) / 10
                            "[%02d:%02d.%02d]%s".format(m, s, cs, line.text)
                        },
                        offsetMs = currentSong.lyricsOffsetMs,
                        onSave = { text, offset ->
                            scope.launch {
                                val parsed = parseLrc(text).ifEmpty { parsePlainLyrics(text, currentSong.durationSeconds) }
                                repository.setLyrics(currentSong.id, text)
                                repository.setLyricsOffset(currentSong.id, offset)
                                MetadataRepository.applyLyrics(currentSong.id, parsed, LyricsSource.Sidecar)
                                library = repository.allSongs()
                                val song = library.firstOrNull { it.id == currentSong.id } ?: currentSong
                                enrichments[song.id] = (enrichments[song.id] ?: SongEnrichment()).copy(
                                    lyrics = parsed,
                                    lyricsSource = LyricsSource.Sidecar,
                                )
                                lyricEditOpen = false
                                toast.show("已保存歌词")
                            }
                        },
                        onBack = { lyricEditOpen = false },
                    )
                    lyricPickOpen -> LyricCandidateScreen(
                        candidates = lyricCandidates,
                        searching = lyricSearching,
                        onPick = { candidate ->
                            scope.launch {
                                val loaded = MetadataRepository.loadLyricCandidate(currentSong, candidate)
                                if (loaded == null) {
                                    toast.show("这份歌词无法下载")
                                } else {
                                    repository.setLyrics(currentSong.id, loaded.first.joinToString("\n") { it.text })
                                    enrichments[currentSong.id] = (enrichments[currentSong.id] ?: SongEnrichment()).copy(
                                        lyrics = loaded.first,
                                        lyricsSource = loaded.second,
                                    )
                                    lyricPickOpen = false
                                    toast.show("已选用 ${candidate.source.label}")
                                }
                            }
                        },
                        onBack = { lyricPickOpen = false },
                    )
                    detailSong != null && !wide -> SongDetailScreen(
                        song = detailSong!!,
                        bitmap = bitmaps[detailSong!!.id],
                        onBack = { detailSong = null },
                        onPlay = { playSongs(library, detailSong!!) },
                        onSaveTags = { updated ->
                            scope.launch {
                                repository.updateTags(updated)
                                library = repository.allSongs()
                                detailSong = library.firstOrNull { it.id == updated.id } ?: updated
                                toast.show(if (updated.path.isNotBlank() && java.io.File(updated.path).canWrite()) "已保存标签" else "已更新曲库，文件不可写")
                            }
                        },
                        onPickCover = {
                            coverSong = detailSong
                            coverLauncher.launch("image/*")
                        },
                        onLookupMusicBrainz = if (settings.musicBrainz) {
                            {
                                scope.launch {
                                    val song = detailSong ?: return@launch
                                    val found = withContext(Dispatchers.IO) {
                                        com.example.music.network.MusicBrainzClient.candidates(song)
                                    }
                                    if (found.isEmpty()) {
                                        toast.show("MusicBrainz 没有返回候选")
                                    } else {
                                        musicBrainzChoices = found
                                    }
                                }
                            }
                        } else {
                            { toast.show("请先在设置中打开 MusicBrainz 标签") }
                        },
                        onRelocate = if (detailSong?.missing == true) {
                            {
                                relocateSong = detailSong
                                relocateLauncher.launch(arrayOf("audio/*"))
                            }
                        } else {
                            null
                        },
                    )
                    artistDetail != null && !wide -> ArtistDetailScreen(
                        artist = artistDetail!!,
                        songs = library.filter { it.displayAlbumArtist == artistDetail || it.artist == artistDetail },
                        onPlay = { playSongs(library.filter { song -> song.displayAlbumArtist == artistDetail || song.artist == artistDetail }, it) },
                        onPlayAll = { songs -> songs.firstOrNull()?.let { playSongs(songs, it) } },
                        onShuffle = { songs -> songs.shuffled().let { shuffled -> shuffled.firstOrNull()?.let { playSongs(shuffled, it) } } },
                        onBack = { artistDetail = null },
                    )
                    playlistPickSongs.isNotEmpty() -> PlaylistsScreen(
                        playlists = playlistPairs,
                        onOpen = { id ->
                            scope.launch {
                                val existing = repository.playlistSongs(id).map { it.id }
                                repository.savePlaylist(id, playlistPairs.find { it.first == id }?.second ?: "播放列表", (existing + playlistPickSongs.map { it.id }).distinct())
                                playlistPickSongs = emptyList()
                                toast.show("已加入播放列表")
                            }
                        },
                        onOpenSmart = { kind ->
                            collectionTitle = kind.title
                            collectionSongs = SmartPlaylists.builtin(kind, library)
                            playlistPickSongs = emptyList()
                        },
                        onBack = { playlistPickSongs = emptyList() },
                    )
                    nasOpen -> NasForm(
                        url = nasUrl,
                        user = nasUser,
                        password = nasPassword,
                        onUrlChange = { nasUrl = it },
                        onUserChange = { nasUser = it },
                        onPasswordChange = { nasPassword = it },
                        onBack = { nasOpen = false },
                        onScan = {
                            scope.launch {
                                val root = nasUrl.trim()
                                if (root.isBlank()) {
                                    toast.show("请填写 SMB 或 WebDAV 地址")
                                    return@launch
                                }
                                val tracks = withContext(Dispatchers.IO) {
                                    when {
                                        root.startsWith("smb://") -> NasSources.scanSmb(root, nasUser, nasPassword, "nas")
                                        root.startsWith("ftp://") -> com.example.music.network.RemoteSources.scanFtp(root, nasUser, nasPassword, "ftp")
                                        root.contains("/rest/") || root.contains("navidrome", true) || root.contains("subsonic", true) ->
                                            com.example.music.network.RemoteSources.scanSubsonic(root, nasUser, nasPassword, "subsonic")
                                        root.endsWith(".xml") || root.contains("rss", true) || root.contains("podcast", true) ->
                                            com.example.music.network.RemoteSources.parsePodcast(root)
                                        root.startsWith("http") && (root.contains(".m3u") || root.contains("stream") || root.contains("radio")) ->
                                            listOf(com.example.music.network.RemoteSources.radioTrack(root, "网络电台"))
                                        else -> NasSources.scanWebDav(root, nasUser, nasPassword, "nas")
                                    }
                                }
                                app.streamProxy.user = nasUser
                                app.streamProxy.password = nasPassword
                                val count = repository.addRemoteLibrary("nas", "NAS", if (root.startsWith("smb://")) "smb" else "webdav", root, tracks)
                                library = repository.allSongs()
                                nasOpen = false
                                toast.show(if (count == 0) "没有扫到可播放曲目，请检查地址和账号" else "已加入 NAS 曲库，$count 首")
                            }
                        },
                    )
                    toolsOpen -> ToolsScreen(
                        songs = library,
                        musicRoot = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC),
                        onBack = { toolsOpen = false },
                        onMessage = { toast.show(it) },
                        onHideFromLibrary = { hidden ->
                            scope.launch {
                                repository.hideTracks(hidden.map { it.id })
                                library = repository.allSongs()
                            }
                        },
                    )
                    statsReport != null -> StatsScreen(
                        report = statsReport!!,
                        onBack = { statsReport = null },
                        onExportCsv = {
                            val file = File(context.filesDir, "kinako-stats.csv")
                            file.writeText(statsReport!!.toCsv())
                            toast.show("已导出 ${file.name}")
                        },
                    )
                    collectionTitle != null -> SongCollectionScreen(
                        title = collectionTitle!!,
                        songs = collectionSongs,
                        onPlay = { playSongs(collectionSongs, it) },
                        onBack = { collectionTitle = null },
                        onPlayAll = { songs -> songs.firstOrNull()?.let { playSongs(songs, it) } },
                        onShuffle = { songs ->
                            val shuffled = songs.shuffled()
                            shuffled.firstOrNull()?.let { playSongs(shuffled, it) }
                        },
                        onRelocate = if (collectionTitle == "缺失文件") {
                            { song ->
                                relocateSong = song
                                relocateLauncher.launch(arrayOf("audio/*"))
                            }
                        } else {
                            null
                        },
                    )
                    browseOpen -> when (browseMode) {
                        1 -> ArtistsScreen(library, onOpenArtist = { artist ->
                            artistDetail = artist
                        }, onBack = { browseMode = 0 })
                        4 -> GenreScreen(library, onOpenGenre = { genre ->
                            collectionTitle = genre
                            collectionSongs = library.filter { it.genre.ifBlank { "未知流派" } == genre }
                        }, onBack = { browseMode = 0 })
                        5 -> YearScreen(library, onOpenYear = { year ->
                            collectionTitle = year
                            collectionSongs = library.filter { it.year.ifBlank { "未知年份" } == year }
                        }, onBack = { browseMode = 0 })
                        2 -> FoldersScreen(library, onOpenFolder = { folder ->
                            collectionTitle = folder.substringAfterLast('/').ifBlank { folder }
                            collectionSongs = library.filter { it.folder == folder }
                        }, onBack = { browseMode = 0 })
                        3 -> PlaylistsScreen(
                            playlists = playlistPairs,
                            onOpen = { id ->
                                scope.launch {
                                    collectionTitle = playlistPairs.find { it.first == id }?.second ?: "播放列表"
                                    collectionSongs = repository.playlistSongs(id)
                                }
                            },
                            onOpenSmart = { kind ->
                                collectionTitle = kind.title
                                collectionSongs = SmartPlaylists.builtin(kind, library)
                            },
                            onBack = { browseMode = 0 },
                            onCreate = {
                                scope.launch {
                                    val name = "播放列表 ${playlistPairs.size + 1}"
                                    repository.savePlaylist("pl-${java.util.UUID.randomUUID()}", name, emptyList())
                                    playlistPairs = repository.playlists().map { it.id to it.name }
                                }
                            },
                            onDelete = { id ->
                                scope.launch {
                                    repository.deletePlaylist(id)
                                    playlistPairs = repository.playlists().map { it.id to it.name }
                                }
                            },
                            onRename = { id ->
                                renamePlaylistId = id
                                renamePlaylistDraft = playlistPairs.find { it.first == id }?.second.orEmpty()
                            },
                            onImport = { playlistImportLauncher.launch(arrayOf("*/*")) },
                        )
                        else -> BrowseHome(
                            onBack = { browseOpen = false },
                            onArtists = { browseMode = 1 },
                            onFolders = { browseMode = 2 },
                            onPlaylists = { browseMode = 3 },
                            onSaveQueue = {
                                scope.launch {
                                    if (playbackState.queueIds.isEmpty()) {
                                        toast.show("队列为空，无法保存")
                                        return@launch
                                    }
                                    val name = "队列 ${java.util.UUID.randomUUID().toString().take(8)}"
                                    repository.savePlaylist("pl-${java.util.UUID.randomUUID()}", name, playbackState.queueIds)
                                    playlistPairs = repository.playlists().map { it.id to it.name }
                                    toast.show("已保存当前队列")
                                }
                            },
                            onExport = { playlistExportLauncher.launch("kinako-library.m3u") },
                        )
                    }
                    else -> Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            MochiNavHost(nav) { route ->
                                when (route) {
                                    RouteSettings -> SettingsScreen(
                                        settings = settings,
                                        enrichedCount = enrichments.values.count { it.metadataFetched },
                                        totalCount = library.size,
                                        fetchingAll = fetchingAll,
                                        scanning = scanning,
                                        onSettingsChange = { updated ->
                                            scope.launch { settingsStore.update { updated } }
                                        },
                                        onRefreshAllMetadata = ::refreshAllMetadata,
                                        onRescanLibrary = ::requestLibraryAccess,
                                        onBack = { nav.pop() },
                                        outputs = outputs,
                                        audioPath = audioPath,
                                        missingCount = missingCount,
                                        duplicateCount = duplicateCount,
                                        sleepRemainingMs = (playbackState.sleepEndsAtMs - System.currentTimeMillis()).coerceAtLeast(0L),
                                        onScanLoudness = {
                                            scope.launch {
                                                val targets = repository.tracksMissingReplayGain()
                                                var done = 0
                                                targets.forEach { song ->
                                                    val gain = withContext(Dispatchers.IO) {
                                                        LoudnessScanner.measureGainDb(context, Uri.parse(song.mediaUri))
                                                    }
                                                    if (gain != null) {
                                                        repository.setReplayGainTrack(song.id, gain)
                                                        done += 1
                                                    }
                                                }
                                                library = repository.allSongs()
                                                toast.show("已写入 $done 首响度增益")
                                            }
                                        },
                                        onAddFolder = { folderLauncher.launch(null) },
                                        onOpenStats = {
                                            statsReport = com.example.music.analysis.ListenReports.build(
                                                library,
                                                records.values,
                                                java.util.TimeZone.getDefault(),
                                                System.currentTimeMillis(),
                                            )
                                        },
                                        onSleepSongs = { count ->
                                            playback.setSleepTimer(0, count)
                                            toast.show("将在播完 $count 首后暂停")
                                        },
                                        onOpenMissing = {
                                            scope.launch {
                                                collectionTitle = "缺失文件"
                                                collectionSongs = repository.missing()
                                            }
                                        },
                                        onOpenDuplicates = {
                                            collectionTitle = "疑似重复"
                                            collectionSongs = DuplicateDetector.groups(library).flatten()
                                        },
                                        onOpenTools = { toolsOpen = true },
                                        onOpenBrowse = { browseOpen = true },
                                        onTogglePin = {
                                            scope.launch {
                                                if (settings.pinEnabled) {
                                                    settingsStore.setPinHash(null)
                                                    toast.show("已关闭应用锁")
                                                } else {
                                                    pinSetup = true
                                                }
                                            }
                                        },
                                        onScanDlna = {
                                            scope.launch {
                                                val found = withContext(Dispatchers.IO) { NasSources.discoverDlna() }
                                                if (found.isEmpty()) {
                                                    toast.show("没有发现 DLNA 媒体服务器")
                                                    return@launch
                                                }
                                                val tracks = withContext(Dispatchers.IO) { NasSources.browseDlna(found.first()) }
                                                val count = repository.addRemoteLibrary("dlna", "DLNA", "dlna", found.first(), tracks)
                                                library = repository.allSongs()
                                                toast.show("已加入 DLNA 曲库，$count 首。扫描不会向任何设备投送。")
                                            }
                                        },
                                        onAddNas = { nasOpen = true },
                                        onBackup = {
                                            scope.launch {
                                                val file = File(context.filesDir, "library-backup.db")
                                                repository.backupTo(file)
                                                toast.show("已备份到 ${file.name}")
                                            }
                                        },
                                        onRestore = {
                                            scope.launch {
                                                val file = File(context.filesDir, "library-backup.db")
                                                if (file.exists()) {
                                                    repository.restoreFrom(file)
                                                    library = repository.allSongs()
                                                    toast.show("已恢复曲库备份")
                                                } else {
                                                    toast.show("还没有备份文件")
                                                }
                                            }
                                        },
                                        onSleep = { minutes ->
                                            playback.setSleepTimer(minutes)
                                            toast.show(if (minutes == 0) "已关闭睡眠定时" else "将在 $minutes 分钟后暂停")
                                        },
                                        onScheduleAlarm = {
                                            val trigger = System.currentTimeMillis() + 10 * 60_000L
                                            val pending = PendingIntent.getBroadcast(
                                                context,
                                                42,
                                                Intent(context, AlarmReceiver::class.java),
                                                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                                            )
                                            val alarm = context.getSystemService(AlarmManager::class.java)
                                            val scheduled = runCatching {
                                                if (Build.VERSION.SDK_INT < 31 || alarm?.canScheduleExactAlarms() == true) {
                                                    alarm?.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                                                } else {
                                                    alarm?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                                                }
                                            }.isSuccess
                                            toast.show(if (scheduled) "已安排 10 分钟后开始播放" else "无法安排定时播放")
                                        },
                                    )

                                    RoutePlayer -> playerScreen { nav.pop() }()

                                    RouteAlbum -> {
                                        val album = detailAlbum
                                        if (album == null) {
                                            nav.pop()
                                        } else {
                                            AlbumDetailScreen(
                                                album = album,
                                                bitmaps = bitmaps,
                                                onPlayTrack = { selected, albumTracks -> playSongs(albumTracks, selected) },
                                                onShuffle = { tracks ->
                                                    val shuffled = tracks.shuffled()
                                                    shuffled.firstOrNull()?.let { playSongs(shuffled, it) }
                                                },
                                                onBack = {
                                                    detailAlbum = null
                                                    nav.pop()
                                                },
                                            )
                                        }
                                    }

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
                                                    queue = library,
                                                    records = records.values,
                                                    bitmaps = bitmaps,
                                                    scanning = scanning,
                                                    permissionGranted = permissionGranted,
                                                    onPlaySong = { song -> playSongs(library, song) },
                                                    onOpenAlbum = { album ->
                                                        detailAlbum = album
                                                        nav.push(RouteAlbum, MochiPageTransition.MochiCardLift, from = "album-${album.id}")
                                                    },
                                                    onResumeSong = { song, positionMs ->
                                                        playSongs(library, song)
                                                        playback.seekToMs(positionMs)
                                                    },
                                                    onShuffleAll = {
                                                        val shuffled = ListenStats.shuffledLibrary(library)
                                                        shuffled.firstOrNull()?.let { playSongs(shuffled, it) }
                                                    },
                                                    onOpenLibraryShortcut = { shortcut ->
                                                        when (shortcut) {
                                                            HomeLibraryShortcut.Playlists -> { browseOpen = true; browseMode = 3 }
                                                            HomeLibraryShortcut.Artists -> { browseOpen = true; browseMode = 1 }
                                                            HomeLibraryShortcut.Albums -> tabState.select(2)
                                                            HomeLibraryShortcut.Songs -> tabState.select(1)
                                                            HomeLibraryShortcut.RecentlyAdded -> {
                                                                collectionTitle = "最近添加"
                                                                collectionSongs = ListenStats.recentlyAddedSongs(library, 40)
                                                            }
                                                        }
                                                    },
                                                    onOpenRecent = {
                                                        collectionTitle = "最近添加"
                                                        collectionSongs = ListenStats.recentlyAddedSongs(library, 40)
                                                    },
                                                    onOpenDiscovery = { discoveryOpen = true },
                                                    onOpenSettings = {
                                                        nav.push(RouteSettings, MochiPageTransition.MochiCardLift, from = SourceSettings)
                                                    },
                                                    onRequestPermission = ::requestLibraryAccess,
                                                    onRescan = { scanNonce += 1 },
                                                )

                                                1 -> LibraryScreen(
                                                    queue = library,
                                                    player = player.copy(
                                                        index = library.indexOfFirst { it.id == currentSong.id }.coerceAtLeast(0),
                                                    ),
                                                    enrichments = enrichments,
                                                    bitmaps = bitmaps,
                                                    scanning = scanning,
                                                    permissionGranted = permissionGranted,
                                                    sort = settings.librarySort,
                                                    onSortChange = { sort ->
                                                        scope.launch { settingsStore.update { it.copy(librarySort = sort) } }
                                                    },
                                                    onSelectSong = { song -> playSongs(library, song, openPlayer = false) },
                                                    onOpenArtists = { browseOpen = true; browseMode = 1 },
                                                    onOpenFolders = { browseOpen = true; browseMode = 2 },
                                                    onOpenPlaylists = { browseOpen = true; browseMode = 3 },
                                                    onOpenGenres = { browseOpen = true; browseMode = 4 },
                                                    onOpenYears = { browseOpen = true; browseMode = 5 },
                                                    onOpenAlbums = { tabState.select(2) },
                                                    onOpenRecent = {
                                                        collectionTitle = "最近添加"
                                                        collectionSongs = ListenStats.recentlyAddedSongs(library, 40)
                                                    },
                                                    onOpenSongs = { tabState.select(1) },
                                                    onPlayNext = { song -> playback.playNext(song.id) },
                                                    onAppend = { song -> playback.append(song.id) },
                                                    onAddToPlaylist = { song -> playlistPickSongs = listOf(song) },
                                                    onToggleFavorite = { song ->
                                                        scope.launch {
                                                            val next = !song.favorite
                                                            repository.setFavorite(song.id, next)
                                                            library = repository.allSongs()
                                                        }
                                                    },
                                                    onOpenInfo = { song -> detailSong = song },
                                                    onShare = { song ->
                                                        val share = Intent(Intent.ACTION_SEND).apply {
                                                            type = song.mimeType.ifBlank { "audio/*" }
                                                            putExtra(Intent.EXTRA_STREAM, Uri.parse(song.mediaUri))
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(Intent.createChooser(share, "分享歌曲"))
                                                    },
                                                    onBatchFavorite = { songs ->
                                                        scope.launch {
                                                            songs.forEach { repository.setFavorite(it.id, true) }
                                                            library = repository.allSongs()
                                                        }
                                                    },
                                                    onBatchQueue = { songs -> playback.appendAll(songs.map { it.id }) },
                                                    onBatchPlaylist = { songs -> playlistPickSongs = songs },
                                                    onRequestPermission = ::requestLibraryAccess,
                                                    onRescan = { scanNonce += 1 },
                                                )

                                                else -> AlbumsScreen(
                                                    queue = library,
                                                    enrichments = enrichments,
                                                    bitmaps = bitmaps,
                                                    searchQuery = albumSearchQuery,
                                                    onQueryChange = { albumSearchQuery = it },
                                                    onOpenAlbum = { album ->
                                                        detailAlbum = album
                                                        nav.push(RouteAlbum, MochiPageTransition.MochiCardLift, from = "album-${album.id}")
                                                    },
                                                )
                                            }
                                        }

                                        if (library.isNotEmpty() && !wide) {
                                            MiniPlayerAccessory(
                                                song = currentSong,
                                                bitmap = bitmaps[currentSong.id],
                                                accentColor = currentAccent,
                                                isPlaying = player.isPlaying,
                                                onExpand = ::openPlayer,
                                                onToggle = { playback.toggle() },
                                                onNext = { playback.skipNext() },
                                                onPrevious = { playback.skipPrevious() },
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                                    .padding(start = 12.dp, end = 12.dp, bottom = 68.dp),
                                            )
                                        }
                                    }
                                }
                            }

                        }
                        if (wide && nav.current != RouteSettings) {
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                when {
                                    detailSong != null -> SongDetailScreen(
                                        song = detailSong!!,
                                        bitmap = bitmaps[detailSong!!.id],
                                        onBack = { detailSong = null },
                                        onPlay = { playSongs(library, detailSong!!) },
                                        onSaveTags = { updated ->
                                            scope.launch {
                                                repository.updateTags(updated)
                                                library = repository.allSongs()
                                                detailSong = library.firstOrNull { it.id == updated.id } ?: updated
                                            }
                                        },
                                        onPickCover = {
                                            coverSong = detailSong
                                            coverLauncher.launch("image/*")
                                        },
                                    )
                                    artistDetail != null -> ArtistDetailScreen(
                                        artist = artistDetail!!,
                                        songs = library.filter { it.displayAlbumArtist == artistDetail || it.artist == artistDetail },
                                        onPlay = { playSongs(library, it) },
                                        onPlayAll = { songs -> songs.firstOrNull()?.let { playSongs(songs, it) } },
                                        onShuffle = { songs ->
                                            val shuffled = songs.shuffled()
                                            shuffled.firstOrNull()?.let { playSongs(shuffled, it) }
                                        },
                                        onBack = { artistDetail = null },
                                    )
                                    detailAlbum != null -> AlbumDetailScreen(
                                        album = detailAlbum!!,
                                        bitmaps = bitmaps,
                                        onPlayTrack = { selected, albumTracks -> playSongs(albumTracks, selected) },
                                        onShuffle = { tracks ->
                                            val shuffled = tracks.shuffled()
                                            shuffled.firstOrNull()?.let { playSongs(shuffled, it) }
                                        },
                                        onBack = { detailAlbum = null },
                                    )
                                    queue.isNotEmpty() -> playerScreen {}()
                                }
                            }
                        }
                    }
                }

                if (renamePlaylistId != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(MochiTheme.colorScheme.surfaceContainerHigh)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("重命名播放列表")
                        BasicTextField(
                            value = renamePlaylistDraft,
                            onValueChange = { renamePlaylistDraft = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MochiTheme.colorScheme.surface)
                                .padding(12.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("取消", modifier = Modifier.clickable { renamePlaylistId = null })
                            Text(
                                "保存",
                                modifier = Modifier.clickable {
                                    val id = renamePlaylistId ?: return@clickable
                                    val name = renamePlaylistDraft.trim()
                                    if (name.isBlank()) {
                                        toast.show("名称不能为空")
                                        return@clickable
                                    }
                                    scope.launch {
                                        if (repository.playlistNameTaken(name, id)) {
                                            toast.show("已有同名播放列表")
                                        } else {
                                            repository.renamePlaylist(id, name)
                                            playlistPairs = repository.playlists().map { it.id to it.name }
                                            renamePlaylistId = null
                                            toast.show("已重命名")
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
                if (musicBrainzChoices.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(MochiTheme.colorScheme.surfaceContainerHigh)
                            .padding(20.dp),
                    ) {
                        Text("选择 MusicBrainz 候选")
                        musicBrainzChoices.forEach { candidate ->
                            Text(
                                "${candidate.title} · ${candidate.artist} · ${candidate.album} ${candidate.year}",
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .clickable {
                                        val song = detailSong ?: return@clickable
                                        scope.launch {
                                            val updated = song.copy(
                                                title = candidate.title.ifBlank { song.title },
                                                artist = candidate.artist.ifBlank { song.artist },
                                                album = candidate.album.ifBlank { song.album },
                                                year = candidate.year.ifBlank { song.year },
                                            )
                                            repository.updateTags(updated)
                                            library = repository.allSongs()
                                            detailSong = library.firstOrNull { it.id == song.id } ?: updated
                                            musicBrainzChoices = emptyList()
                                            toast.show("已写入曲库。文件标签需在编辑页保存。")
                                        }
                                    },
                            )
                        }
                        Text("取消", modifier = Modifier.clickable { musicBrainzChoices = emptyList() })
                    }
                }
                MochiToastHost(toast)
            }
        }
    }
}

@Composable
private fun PinGate(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    error: String? = null,
    title: String = "输入 PIN 解锁",
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A1612))
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Color.White)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .padding(top = 16.dp)
                .background(Color.White.copy(alpha = 0.12f))
                .padding(12.dp),
        )
        if (!error.isNullOrBlank()) {
            Text(error, color = Color(0xFFE8B4A0), modifier = Modifier.padding(top = 12.dp))
        }
        Text(
            "确认",
            color = Color.White,
            modifier = Modifier
                .padding(top = 16.dp)
                .clickable(onClick = onSubmit),
        )
    }
}

@Composable
private fun NasForm(
    url: String,
    user: String,
    password: String,
    onUrlChange: (String) -> Unit,
    onUserChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onBack: () -> Unit,
    onScan: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("返回", modifier = Modifier.clickable(onClick = onBack), color = MochiTheme.colorScheme.primary)
        Text("添加 NAS 源", style = MochiTheme.textStyles.titleLarge)
        Text("填写 smb:// 或 http(s):// WebDAV 地址。默认不访问网络曲库。", color = MochiTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = url,
            onValueChange = onUrlChange,
            modifier = Modifier
                .fillMaxWidth()
                .background(MochiTheme.colorScheme.surfaceContainerHigh)
                .padding(12.dp),
        )
        BasicTextField(
            value = user,
            onValueChange = onUserChange,
            modifier = Modifier
                .fillMaxWidth()
                .background(MochiTheme.colorScheme.surfaceContainerHigh)
                .padding(12.dp),
        )
        BasicTextField(
            value = password,
            onValueChange = onPasswordChange,
            modifier = Modifier
                .fillMaxWidth()
                .background(MochiTheme.colorScheme.surfaceContainerHigh)
                .padding(12.dp),
        )
        Text("扫描并加入曲库", modifier = Modifier.clickable(onClick = onScan), color = MochiTheme.colorScheme.primary)
    }
}

@Composable
private fun BrowseHome(
    onBack: () -> Unit,
    onArtists: () -> Unit,
    onFolders: () -> Unit,
    onPlaylists: () -> Unit,
    onSaveQueue: () -> Unit,
    onExport: () -> Unit,
) {
    ui.feice.mochi.navigation.MochiLargeTitleScaffold(title = "浏览") {
        ui.feice.mochi.list.MochiListSection {
            ui.feice.mochi.list.MochiListRow(title = "返回", onClick = onBack)
            ui.feice.mochi.list.MochiListRow(title = "艺人", onClick = onArtists)
            ui.feice.mochi.list.MochiListRow(title = "文件夹", onClick = onFolders)
            ui.feice.mochi.list.MochiListRow(title = "播放列表与智能列表", onClick = onPlaylists)
            ui.feice.mochi.list.MochiListRow(title = "保存当前播放队列", onClick = onSaveQueue)
            ui.feice.mochi.list.MochiListRow(title = "导出 M3U", onClick = onExport)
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
    onPrevious: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(colors.surfaceContainerHigh, MochiCapsule)
            .mochiNavSource(SourceNowPlaying, cornerRadius = 24.dp, color = colors.surfaceContainerHigh)
            .mochiPressDeform()
            .semantics {
                role = Role.Button
                contentDescription = "打开播放页"
            }
            .pointerInput(song.id) {
                var totalX = 0f
                var totalY = 0f
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (totalX > 48f) onPrevious()
                        if (totalX < -48f) onNext()
                        totalX = 0f
                    },
                    onHorizontalDrag = { _, dragAmount -> totalX += dragAmount },
                )
            }
            .pointerInput(song.id) {
                var totalY = 0f
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (totalY < -48f) onExpand()
                        totalY = 0f
                    },
                    onVerticalDrag = { _, dragAmount -> totalY += dragAmount },
                )
            }
            .clickable(onClick = onExpand)
            .padding(start = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArtwork(
            bitmap = bitmap,
            seedColor = accentColor,
            cornerRadius = 8.dp,
            iconSize = 16.dp,
            modifier = Modifier
                .size(44.dp)
                .mochiNavSharedElement(
                    key = "now-art",
                    shape = ui.feice.mochi.shape.MochiRoundedRectangle(8.dp),
                ),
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

private fun loadNcsBookmarks(context: android.content.Context): List<com.example.music.providers.NcsBookmark> {
    val file = java.io.File(context.filesDir, "ncs-bookmarks.json")
    if (!file.exists()) return emptyList()
    return runCatching {
        val array = org.json.JSONArray(file.readText())
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                add(
                    com.example.music.providers.NcsBookmark(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        url = obj.optString("url"),
                        localTrackId = obj.optString("localTrackId").ifBlank { null },
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveNcsBookmarks(context: android.content.Context, bookmarks: List<com.example.music.providers.NcsBookmark>) {
    val array = org.json.JSONArray()
    bookmarks.forEach { bookmark ->
        array.put(
            org.json.JSONObject()
                .put("id", bookmark.id)
                .put("title", bookmark.title)
                .put("url", bookmark.url)
                .put("localTrackId", bookmark.localTrackId ?: ""),
        )
    }
    java.io.File(context.filesDir, "ncs-bookmarks.json").writeText(array.toString())
}

private fun loadRejectedRecommend(context: android.content.Context): Set<String> {
    val file = java.io.File(context.filesDir, "recommend-rejected.txt")
    if (!file.exists()) return emptySet()
    return file.readLines().filter { it.isNotBlank() }.toSet()
}

private fun saveRejectedRecommend(context: android.content.Context, ids: Set<String>) {
    java.io.File(context.filesDir, "recommend-rejected.txt").writeText(ids.joinToString("\n"))
}
