package com.example.music

import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.basic.MochiLazySheetScaffold
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.mochiReorderable
import ui.feice.mochi.list.rememberMochiReorderState
import ui.feice.mochi.navigation.mochiNavSharedElement
import ui.feice.mochi.theme.MochiTheme

private val VisualModeLabels = persistentListOf("封面", "歌词", "频谱")

@Composable
fun PlayerScreen(
    state: PlayerState,
    queue: List<Song>,
    enrichment: SongEnrichment,
    bitmap: Bitmap?,
    accentColor: Color,
    visualMode: PlayerVisualMode,
    onVisualModeChange: (PlayerVisualMode) -> Unit,
    onCollapse: () -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectFromQueue: (Int) -> Unit,
    onRefetchMetadata: () -> Unit,
    bitmaps: Map<String, Bitmap>,
    onPlayNext: () -> Unit = {},
    onAppend: () -> Unit = {},
    onRate: (Int) -> Unit = {},
    onBookmark: () -> Unit = {},
    onToggleAb: () -> Unit = {},
    onCycleSpeed: () -> Unit = {},
    onRemoveFromQueue: (Int) -> Unit = {},
    onClearQueue: () -> Unit = {},
    onMoveQueue: (Int, Int) -> Unit = { _, _ -> },
    onSaveQueue: () -> Unit = {},
    onPickLyrics: () -> Unit = {},
    onImportLyrics: () -> Unit = {},
    onEditLyrics: () -> Unit = {},
    bookmarks: List<Pair<Long, String>> = emptyList(),
    onSeekBookmark: (Long) -> Unit = {},
    onSeekMs: (Long) -> Unit = {},
    artistLabel: String = "",
    onOpenArtist: () -> Unit = {},
    outputLabel: String = "输出未知",
    onOpenAudioInfo: () -> Unit = {},
    globalOffsetMs: Long = 0L,
    trackOffsetMs: Long = 0L,
    sourceLabel: String = stringResource(R.string.now_playing),
    onOpenLyricsTools: () -> Unit = {},
    spectrumCapturing: Boolean = false,
    spectrumReason: String = "",
    reduceMotion: Boolean = false,
) {
    val song = state.currentSong(queue)
    val favorite = state.isFavorite(song.id)
    val styles = MochiTheme.textStyles
    val queueSheet = rememberMochiSheetState(detents = listOf(MochiSheetDetent.Medium))
    val practiceSheet = rememberMochiSheetState(detents = listOf(MochiSheetDetent.Medium))
    var menuOpen by remember { mutableStateOf(false) }
    var ratingOpen by remember { mutableStateOf(false) }
    val labels = listOf(
        stringResource(R.string.player_append), stringResource(R.string.player_next),
        stringResource(R.string.player_practice), stringResource(R.string.player_speed),
        stringResource(R.string.player_rate),
    )
    val menuItems = remember(labels) {
        persistentListOf(
            MochiItem(labels[0], icon = { tint -> MochiLucideIcon("list-music", tint = tint) }),
            MochiItem(labels[1], icon = { tint -> MochiLucideIcon("list-plus", tint = tint) }),
            MochiItem(labels[2], icon = { tint -> MochiLucideIcon("bookmark", tint = tint) }),
            MochiItem(labels[3], icon = { tint -> MochiLucideIcon("timer", tint = tint) }),
            MochiItem(labels[4], icon = { tint -> MochiLucideIcon("star", tint = tint) }),
        )
    }

    val durationMs = state.durationMs.takeIf { it > 0L } ?: (song.durationSeconds * 1000L)
    val sampledMs = if (state.durationMs > 0L) state.positionMs else (durationMs * state.progress).toLong()
    val currentMs = rememberSmoothPositionMs(sampledMs, state.isPlaying, state.speed, durationMs)
    val currentSeconds = (currentMs / 1000L).toInt()
    val lyrics = enrichment.lyrics
    val lyricClockMs = com.example.music.shared.LyricsTimeline.effectivePositionMs(
        currentMs,
        globalOffsetMs,
        trackOffsetMs,
    )
    val activeLineIdx = remember(lyrics, lyricClockMs) { activeLyricIndex(lyrics, lyricClockMs) }

    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.92f,
        label = "artScale",
    )
    val lyricsMode = visualMode == PlayerVisualMode.Lyrics
    var lyricsChromeVisible by remember { mutableStateOf(true) }
    var chromeEpoch by remember { mutableIntStateOf(0) }

    LaunchedEffect(lyricsMode, chromeEpoch) {
        if (lyricsMode) {
            lyricsChromeVisible = true
            delay(LyricsPresentation.ChromeHideDelayMs)
            lyricsChromeVisible = false
        } else {
            delay(LyricsPresentation.ChromeShowDelayMs)
            lyricsChromeVisible = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= 31) Modifier.blur(48.dp) else Modifier,
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.47f),
                                Color.Black.copy(alpha = if (lyricsMode) 0.68f else 0.52f),
                                Color(0xED0D1017),
                            ),
                        ),
                    ),
            )
        } else {
            FluidGradientBackground(
                primaryAccent = accentColor,
                secondaryAccent = MochiTheme.colorScheme.tertiary,
                isPlaying = state.isPlaying,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = if (lyricsMode) LyricsPresentation.LeadingInsetDp.dp else 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MochiIconButton(
                    onClick = onCollapse,
                    size = 44.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                        container = Color.White.copy(alpha = 0.14f),
                        content = Color.White,
                    ),
                ) {
                    MochiLucideIcon("chevron-down", size = 20.dp, contentDescription = stringResource(R.string.player_collapse))
                }

                Text(
                    text = sourceLabel,
                    style = styles.footnote,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                        .clickable(onClick = onCollapse),
                )

                MochiIconDropdown(
                    modifier = Modifier.background(Color.White.copy(alpha = 0.14f), CircleShape),
                    colors = ui.feice.mochi.basic.MochiDropdownDefaults.iconDropdownColors(
                        buttonColor = Color.Transparent,
                        buttonContentColor = Color.White,
                    ),
                    expanded = menuOpen,
                    onExpandedChange = { menuOpen = it },
                    items = menuItems,
                    onItemClick = { index ->
                        menuOpen = false
                        when (index) {
                            0 -> onAppend()
                            1 -> onPlayNext()
                            2 -> practiceSheet.show()
                            3 -> onCycleSpeed()
                            4 -> ratingOpen = true
                        }
                    },
                    size = 44.dp,
                ) {
                    MochiLucideIcon("ellipsis", size = 20.dp, tint = Color.White, contentDescription = stringResource(R.string.player_more))
                }
            }

            AnimatedVisibility(
                visible = visualMode == PlayerVisualMode.Lyrics,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlbumArtwork(
                        bitmap = bitmap,
                        seedColor = accentColor,
                        cornerRadius = 10.dp,
                        iconSize = 18.dp,
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { onVisualModeChange(PlayerVisualMode.Cover) },
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = styles.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.artist,
                            style = styles.subhead,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FavoriteButton(favorite = favorite, onClick = onToggleFavorite)
                }
            }

            AnimatedContent(
                targetState = visualMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "playerVisualStage",
            ) { mode ->
                when (mode) {
                    PlayerVisualMode.Cover -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                                AlbumArtwork(
                                    bitmap = bitmap,
                                    seedColor = accentColor,
                                    cornerRadius = 16.dp,
                                    iconSize = 84.dp,
                                    modifier = Modifier
                                        .padding(vertical = 8.dp)
                                        .aspectRatio(1f)
                                        .graphicsLayerScale(artScale)
                                        .mochiNavSharedElement(
                                            key = "now-art",
                                            shape = ui.feice.mochi.shape.MochiRoundedRectangle(16.dp),
                                        ),
                                )
                        }
                    }

                    PlayerVisualMode.Spectrum -> {
                        SpectrumStage(capturing = spectrumCapturing, reason = spectrumReason)
                    }

                    PlayerVisualMode.Lyrics -> {
                        LyricsStage(
                            lines = lyrics,
                            activeIndex = activeLineIdx,
                            currentMs = lyricClockMs,
                            durationMs = durationMs,
                            searching = enrichment.lyricsSource == LyricsSource.Searching,
                            isPlaying = state.isPlaying,
                            onRetry = onRefetchMetadata,
                            onSeekToLine = { line ->
                                if (durationMs > 0L) {
                                    val mediaMs = line.timeMs + globalOffsetMs + trackOffsetMs
                                    onSeek((mediaMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
                                }
                            },
                            onRevealChrome = {
                                lyricsChromeVisible = true
                                chromeEpoch += 1
                            },
                        )
                    }
                }
            }

            if (visualMode != PlayerVisualMode.Lyrics) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = styles.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = artistLabel.ifBlank { song.artist },
                            style = styles.body,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(onClick = onOpenArtist),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    FavoriteButton(favorite = favorite, onClick = onToggleFavorite)
                }
            }

            AnimatedVisibility(
                visible = !lyricsMode || lyricsChromeVisible,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    WavyPlayerSlider(
                        value = if (durationMs > 0L) currentMs.toFloat() / durationMs.toFloat() else state.progress,
                        onValueChange = onSeek,
                        isPlaying = state.isPlaying,
                        activeColor = Color.White.copy(alpha = 0.94f),
                        trackColor = Color.White.copy(alpha = 0.24f),
                        thumbColor = Color.White,
                        modifier = Modifier.semantics { contentDescription = "播放进度" },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatTime(currentSeconds),
                            style = styles.footnote,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                        Text(
                            text = enrichment.album ?: song.album,
                            style = styles.footnote,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        )
                        Text(
                            text = if (durationMs > 0L) "-${formatTime(((durationMs - currentMs).coerceAtLeast(0L) / 1000L).toInt())}" else "直播",
                            style = styles.footnote,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TransportButton(icon = "skip-back", label = "上一首", onClick = onPrevious)
                        MochiIconButton(
                            onClick = onToggle,
                            size = 72.dp,
                            colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled).copy(
                                container = Color.White.copy(alpha = 0.94f),
                                content = Color(0xFF1C1720),
                            ),
                        ) {
                            AnimatedContent(
                                targetState = state.isPlaying,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "playPauseMorph",
                            ) { playing ->
                                MochiLucideIcon(
                                    name = if (playing) "pause" else "play",
                                    size = 30.dp,
                                    tint = Color(0xFF1C1720),
                                    style = MochiIconStyle.Filled,
                                    contentDescription = if (playing) "暂停" else "播放歌曲",
                                )
                            }
                        }
                        TransportButton(icon = "skip-forward", label = "下一首", onClick = onNext)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val lyricsActive = visualMode == PlayerVisualMode.Lyrics
                        MochiIconButton(
                            onClick = {
                                onVisualModeChange(if (lyricsActive) PlayerVisualMode.Cover else PlayerVisualMode.Lyrics)
                            },
                            size = 44.dp,
                            colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                                container = if (lyricsActive) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                                content = if (lyricsActive) Color.White else Color.White.copy(alpha = 0.72f),
                            ),
                        ) {
                            MochiLucideIcon("message-square-quote", size = 20.dp, contentDescription = stringResource(R.string.player_lyrics))
                        }

                        val spectrumActive = visualMode == PlayerVisualMode.Spectrum
                        MochiIconButton(
                            onClick = {
                                onVisualModeChange(if (spectrumActive) PlayerVisualMode.Cover else PlayerVisualMode.Spectrum)
                            },
                            size = 48.dp,
                            colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                                container = if (spectrumActive) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                                content = if (spectrumActive) Color.White else Color.White.copy(alpha = 0.72f),
                            ),
                        ) {
                            MochiLucideIcon("audio-lines", size = 20.dp, contentDescription = stringResource(R.string.player_spectrum))
                        }

                        MochiIconButton(
                            onClick = { queueSheet.show() },
                            size = 44.dp,
                            colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                                container = Color.Transparent,
                                content = Color.White.copy(alpha = 0.72f),
                            ),
                        ) {
                            MochiLucideIcon("list-music", size = 20.dp, contentDescription = stringResource(R.string.player_queue))
                        }
                    }
                    Text(
                        text = outputLabel,
                        style = styles.footnote,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clickable(onClick = onOpenAudioInfo)
                            .padding(bottom = 8.dp),
                    )
                    if (lyricsMode) {
                        Text(
                            text = stringResource(R.string.lyrics_tools),
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier
                                .clickable(onClick = onOpenLyricsTools)
                                .padding(bottom = 8.dp),
                        )
                    }
                }
            }

            if (lyricsMode && !lyricsChromeVisible) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clickable {
                            lyricsChromeVisible = true
                            chromeEpoch += 1
                        },
                )
            }
        }

        MochiSheet(state = queueSheet) {
            MochiLazySheetScaffold(
                header = {
                    MochiSheetHeader(
                        title = stringResource(R.string.player_queue),
                        actions = {
                            MochiIconButton(onClick = onSaveQueue, size = 44.dp) {
                                MochiLucideIcon("save", size = 18.dp, contentDescription = "保存队列为播放列表")
                            }
                            MochiIconButton(onClick = onClearQueue, size = 44.dp) {
                                MochiLucideIcon("trash-2", size = 18.dp, contentDescription = "清空队列")
                            }
                            MochiIconButton(onClick = { queueSheet.hide() }, size = 44.dp) {
                                MochiLucideIcon("x", size = 18.dp, contentDescription = "关闭队列")
                            }
                        },
                    )
                },
            ) {
                item {
                    val reorder = rememberMochiReorderState { from, to -> onMoveQueue(from, to) }
                    MochiListSection {
                        queue.forEachIndexed { idx, track ->
                            val active = idx == state.index
                            key("${track.id}-$idx") {
                                MochiListRow(
                                    title = track.title,
                                    subtitle = track.artist,
                                    value = formatTime(track.durationSeconds),
                                    selected = active,
                                    onClick = {
                                        onSelectFromQueue(idx)
                                        queueSheet.hide()
                                    },
                                    modifier = Modifier.mochiReorderable(
                                        state = reorder,
                                        key = "${track.id}-$idx",
                                        index = idx,
                                        liftedColor = MochiListDefaults.colors().container,
                                    ),
                                    leadingStyle = MochiListLeadingStyle.Tile,
                                    leadingSize = 40.dp,
                                    leading = {
                                        AlbumArtwork(
                                            bitmap = bitmaps[track.id],
                                            seedColor = Color(track.seedColorArgb),
                                            cornerRadius = 8.dp,
                                            iconSize = 16.dp,
                                            modifier = Modifier.size(40.dp),
                                        )
                                    },
                                    trailing = {
                                        MochiIconButton(onClick = { onRemoveFromQueue(idx) }, size = 36.dp) {
                                            MochiLucideIcon("x", size = 16.dp, contentDescription = "从队列移除")
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        MochiSheet(state = practiceSheet) {
            MochiLazySheetScaffold(
                header = {
                    MochiSheetHeader(
                        title = stringResource(R.string.player_practice),
                        actions = {
                            MochiIconButton(onClick = { practiceSheet.hide() }, size = 44.dp) {
                                MochiLucideIcon("x", size = 18.dp, contentDescription = "关闭练习")
                            }
                        },
                    )
                },
            ) {
                item {
                    MochiListSection(footer = "点书签只跳转一次。A 点与 B 点必须按时间顺序。") {
                        MochiListRow(
                            title = stringResource(R.string.player_add_bookmark),
                            subtitle = formatTimeMs(currentMs),
                            onClick = onBookmark,
                        )
                        MochiListRow(
                            title = "A-B 练习",
                            subtitle = when {
                                state.abEndMs != null -> stringResource(R.string.player_stop_loop)
                                state.abStartMs != null -> stringResource(R.string.player_set_end, formatTimeMs(state.abStartMs))
                                else -> stringResource(R.string.player_set_start)
                            },
                            onClick = onToggleAb,
                        )
                    }
                    MochiListSection(header = stringResource(R.string.player_bookmarks)) {
                        if (bookmarks.isEmpty()) {
                            MochiListRow(title = "还没有书签", subtitle = "播放到想练的位置后添加")
                        } else {
                            bookmarks.forEach { (position, label) ->
                                MochiListRow(
                                    title = label.ifBlank { "书签" },
                                    subtitle = formatTimeMs(position),
                                    onClick = {
                                        onSeekBookmark(position)
                                        practiceSheet.hide()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (ratingOpen) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (1..5).forEach { star ->
                    MochiIconButton(onClick = {
                        onRate(star)
                        ratingOpen = false
                    }, size = 44.dp) {
                        MochiLucideIcon("star", size = 22.dp, tint = Color.White, contentDescription = "$star 星")
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteButton(favorite: Boolean, onClick: () -> Unit) {
    MochiIconButton(
        onClick = onClick,
        size = 44.dp,
        colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
            container = Color.White.copy(alpha = 0.14f),
            content = Color.White,
        ),
    ) {
        MochiLucideIcon(
            name = "star",
            size = 18.dp,
            style = if (favorite) MochiIconStyle.Filled else MochiIconStyle.Outline,
            contentDescription = if (favorite) "取消收藏" else "收藏歌曲",
        )
    }
}

@Composable
private fun TransportButton(icon: String, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f))
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(
            name = icon,
            size = 22.dp,
            tint = Color.White,
            style = MochiIconStyle.Filled,
        )
    }
}

private fun Modifier.graphicsLayerScale(scale: Float): Modifier =
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }

@Composable
private fun KaraokeLyricText(
    text: String,
    fontSize: Float,
    opacity: Float,
    filledChars: Float,
    focused: Boolean,
) {
    val style = TextStyle(
        fontFamily = kinakoRound,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = (fontSize * 1.22f).sp,
        textAlign = TextAlign.Start,
    )
    if (!focused) {
        Text(text = text, style = style, color = Color.White.copy(alpha = opacity))
        return
    }
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    Box {
        Text(text = text, style = style, color = Color.White.copy(alpha = 0.38f))
        BasicText(
            text = text,
            style = style.copy(color = Color.White),
            onTextLayout = { layout = it },
            modifier = Modifier.drawWithContent {
                val current = layout
                if (current == null) {
                    this@drawWithContent.drawContent()
                    return@drawWithContent
                }
                val clips = LyricGlyphClip.asComposeRects(current, filledChars)
                if (clips.isEmpty()) return@drawWithContent
                val path = Path()
                clips.forEach { rect -> path.addRect(rect) }
                clipPath(path) {
                    this@drawWithContent.drawContent()
                }
            },
        )
    }
}

private const val LyricCascadeSpringStiffness = 171.27f

@Composable
private fun animateLyricValue(
    target: Float,
    delayMs: Long,
    rapid: Boolean,
    reduceMotion: Boolean,
    manualMode: Boolean,
): Float {
    val anim = remember { Animatable(target) }
    LaunchedEffect(target, delayMs, rapid, reduceMotion, manualMode) {
        if (reduceMotion) {
            anim.snapTo(target)
            return@LaunchedEffect
        }
        if (!manualMode && delayMs > 0L) delay(delayMs)
        val spec = when {
            manualMode -> tween<Float>(180, easing = LinearOutSlowInEasing)
            rapid -> tween<Float>(140, easing = LinearOutSlowInEasing)
            else -> spring(
                dampingRatio = LyricsPresentation.FocusSpringDamping,
                stiffness = LyricsPresentation.FocusSpringStiffness,
            )
        }
        anim.animateTo(target, spec)
    }
    return anim.value
}

@Composable
private fun LyricLineRow(
    line: LyricLine,
    index: Int,
    focus: Int,
    hasActiveLine: Boolean,
    manualMode: Boolean,
    rapidFocus: Boolean,
    reduceMotion: Boolean,
    blurEnabled: Boolean,
    isWaiting: Boolean,
    showIntroDots: Boolean,
    interludeProgress: Float?,
    isPlaying: Boolean,
    fontSize: Float,
    translationSize: Float,
    contentWidth: Float,
    cascadeOffset: Float,
    karaokeFilledChars: Float = 0f,
    onClick: () -> Unit,
) {
    val distance = abs(index - focus)
    val isFocus = distance == 0 && hasActiveLine
    val visualDistance = if (hasActiveLine) distance else min(6, distance)
    val isPast = hasActiveLine && index < focus
    val opacityTarget = LyricsPresentation.rowOpacity(
        distance = visualDistance,
        hasActiveLine = hasActiveLine,
        isPast = isPast,
        isWaiting = isFocus && isWaiting,
        manualMode = manualMode,
    ).toFloat()
    val blurTarget = LyricsPresentation.rowBlurRadius(
        distance = visualDistance,
        hasActiveLine = hasActiveLine,
        isPast = isPast,
        manualMode = manualMode,
        blurEnabled = blurEnabled && !reduceMotion,
    ).toFloat()
    val scaleTarget = LyricsPresentation.rowScale(isFocused = isFocus, manualMode = manualMode).toFloat()
    val stagger = if (manualMode || rapidFocus || visualDistance > 6 || reduceMotion) {
        0L
    } else {
        LyricsPresentation.staggeredRowDelayMs(visualDistance)
    }
    val opacity = animateLyricValue(opacityTarget, stagger, rapidFocus, reduceMotion, manualMode)
    val scale = animateLyricValue(scaleTarget, stagger, rapidFocus, reduceMotion, manualMode)
    val blurRadius = animateLyricValue(blurTarget, stagger, rapidFocus, reduceMotion, manualMode)
    val translationOpacity = LyricsPresentation.translationOpacity(
        rowOpacity = opacity.toDouble(),
        isFocused = isFocus,
        isWaiting = isFocus && isWaiting,
        manualMode = manualMode,
    ).toFloat()
    val lineGap = max(5f, fontSize * 0.15f)
    val cascadeY = if (manualMode || reduceMotion || rapidFocus || isFocus || visualDistance > 6) {
        0f
    } else {
        cascadeOffset * min(visualDistance * 0.34f, 1.5f)
    }
    val canBlur = blurEnabled && Build.VERSION.SDK_INT >= 31 && blurRadius > 0.05f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0.5f)
                scaleX = scale
                scaleY = scale
                translationY = cascadeY
            }
            .then(if (canBlur) Modifier.blur(blurRadius.dp) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 1.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Column(
            modifier = Modifier.widthIn(max = contentWidth.dp),
            verticalArrangement = Arrangement.spacedBy(lineGap.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            if (showIntroDots) {
                LyricInterludeDots(
                    fontSize = fontSize,
                    animated = isPlaying && !reduceMotion && !manualMode,
                    progress = interludeProgress,
                    modifier = Modifier.padding(bottom = max(4f, lineGap * 0.35f).dp),
                )
            }
            KaraokeLyricText(
                text = line.text,
                fontSize = fontSize,
                opacity = if (isFocus) 1f else opacity,
                filledChars = if (isFocus) karaokeFilledChars else 0f,
                focused = isFocus,
            )
            val translation = line.translation
            if (!translation.isNullOrBlank()) {
                Text(
                    text = translation,
                    style = TextStyle(
                        fontFamily = kinakoRound,
                        fontSize = translationSize.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = (translationSize * 1.28f).sp,
                        textAlign = TextAlign.Start,
                    ),
                    color = Color.White.copy(alpha = translationOpacity),
                )
            }
            if (isFocus && isWaiting) {
                LyricInterludeDots(
                    fontSize = fontSize,
                    animated = isPlaying && !reduceMotion && !manualMode,
                    progress = interludeProgress,
                    modifier = Modifier.padding(top = max(2f, lineGap * 0.2f).dp),
                )
            }
        }
    }
}

@Composable
private fun LyricInterludeDots(
    fontSize: Float,
    animated: Boolean,
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    val dotSize = (fontSize * 0.20f).coerceIn(6f, 12f)
    val spacing = dotSize * 1.30f
    if (!animated) {
        Row(
            modifier = modifier.height((dotSize * 1.9f).dp),
            horizontalArrangement = Arrangement.spacedBy(spacing.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(dotSize.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.50f)),
                )
            }
        }
        return
    }

    var elapsed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                elapsed = (now - start) / 1_000_000_000f
            }
        }
    }
    val anticipation = if (progress != null && progress > 0.82f) {
        val normalized = ((progress - 0.82f) / 0.18f).coerceIn(0f, 1f)
        1f + 0.14f * sin(normalized * Math.PI.toFloat())
    } else {
        1f
    }
    Row(
        modifier = modifier
            .height((dotSize * 1.9f).dp)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0.5f)
                scaleX = anticipation
                scaleY = anticipation
            },
        horizontalArrangement = Arrangement.spacedBy(spacing.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val phase = lyricDotPhase(elapsed, index)
            Box(
                modifier = Modifier
                    .size(dotSize.dp)
                    .graphicsLayer {
                        alpha = 0.32f + 0.68f * phase
                        val dotScale = 0.88f + 0.22f * phase
                        scaleX = dotScale
                        scaleY = dotScale
                        translationY = -dotSize.dp.toPx() * 0.85f * phase
                    }
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

private fun lyricDotPhase(elapsed: Float, index: Int): Float {
    val cycle = elapsed / 1.2f - index * 0.16f
    if (cycle < 0f) return 0f
    val normalized = cycle % 1f
    if (normalized >= 0.8f) return 0f
    return sin(normalized / 0.8f * Math.PI.toFloat())
}

@Composable
private fun LyricsStage(
    lines: List<LyricLine>,
    activeIndex: Int,
    currentMs: Long,
    durationMs: Long,
    searching: Boolean,
    isPlaying: Boolean,
    onRetry: () -> Unit,
    onSeekToLine: (LyricLine) -> Unit,
    onRevealChrome: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var userBrowsing by remember(lines) { mutableStateOf(false) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var lastFocusAt by remember(lines) { mutableLongStateOf(0L) }
    var previousFocus by remember(lines) { mutableIntStateOf(-1) }
    var rapidFocus by remember(lines) { mutableStateOf(false) }
    val cascade = remember { Animatable(0f) }
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val windowWidth = LocalConfiguration.current.screenWidthDp.toFloat()
    val fontSize = LyricsPresentation.activeFontSize(windowWidth)
    val translationSize = LyricsPresentation.translationFontSize(fontSize)
    val rowGap = LyricsPresentation.effectiveRowGap(fontSize)
    val focusIndex = if (lines.isEmpty()) 0 else activeIndex.coerceIn(0, lines.lastIndex).let {
        if (activeIndex < 0) 0 else it
    }
    val hasActiveLine = activeIndex >= 0
    val introWait = LyricsPresentation.isIntroWait(lines, currentMs)
    val waiting = hasActiveLine && LyricsPresentation.isInterlude(lines, activeIndex, currentMs)
    val waitProgress = LyricsPresentation.interludeProgress(lines, activeIndex, currentMs)

    LaunchedEffect(isDragged, listState.isScrollInProgress, userBrowsing) {
        if (isDragged) {
            userBrowsing = true
        } else if (userBrowsing && !listState.isScrollInProgress) {
            delay(LyricsPresentation.ManualResumeMs)
            userBrowsing = false
        }
    }

    LaunchedEffect(lines, focusIndex, userBrowsing, viewportHeightPx, reduceMotion, rapidFocus) {
        if (userBrowsing || lines.isEmpty() || viewportHeightPx <= 0) return@LaunchedEffect
        val focusTop = (viewportHeightPx * LyricsPresentation.FocusFraction).toInt()
        if (reduceMotion) {
            listState.scrollToItem(index = focusIndex + 1, scrollOffset = -focusTop)
        } else {
            listState.animateScrollToItem(index = focusIndex + 1, scrollOffset = -focusTop)
        }
    }

    LaunchedEffect(focusIndex, userBrowsing, reduceMotion) {
        val now = SystemClock.uptimeMillis()
        val dt = if (lastFocusAt == 0L) Long.MAX_VALUE else now - lastFocusAt
        lastFocusAt = now
        val rapid = dt < 240L
        rapidFocus = rapid
        val oldFocus = previousFocus
        previousFocus = focusIndex
        if (reduceMotion || userBrowsing || rapid || oldFocus < 0 || oldFocus == focusIndex) {
            cascade.snapTo(0f)
            return@LaunchedEffect
        }
        val direction = if (focusIndex > oldFocus) 1f else -1f
        cascade.snapTo(direction * 14f)
        cascade.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = LyricCascadeSpringStiffness))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewportHeightPx = it.height },
    ) {
        val contentWidth = LyricsPresentation.contentWidth(maxWidth.value)
        val focusTopDp = maxHeight * LyricsPresentation.FocusFraction
        if (lines.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (searching) {
                    MochiWavyProgressBar(
                        progress = null,
                        color = Color.White,
                        modifier = Modifier.width(72.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("正在搜寻歌词", style = MochiTheme.textStyles.body, color = Color.White)
                } else {
                    Text("没有找到歌词", style = MochiTheme.textStyles.titleMedium, color = Color.White)
                    Spacer(Modifier.height(16.dp))
                    MochiButton(onClick = onRetry) { Text("重新搜寻歌词") }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.13f to Color.White,
                                0.83f to Color.White,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(rowGap.dp),
            ) {
                item(key = "lyric-top-spacer") {
                    Spacer(Modifier.height(focusTopDp.coerceAtLeast(0.dp)))
                }
                itemsIndexed(lines, key = { i, item -> "${item.timeMs}-$i" }) { index, line ->
                    LyricLineRow(
                        line = line,
                        index = index,
                        focus = focusIndex,
                        hasActiveLine = hasActiveLine,
                        manualMode = userBrowsing,
                        rapidFocus = rapidFocus,
                        reduceMotion = reduceMotion,
                        blurEnabled = !userBrowsing,
                        isWaiting = waiting && index == focusIndex,
                        showIntroDots = introWait && !hasActiveLine && index == 0 && !userBrowsing,
                        interludeProgress = waitProgress,
                        isPlaying = isPlaying,
                        fontSize = fontSize,
                        translationSize = translationSize,
                        contentWidth = contentWidth,
                        cascadeOffset = cascade.value,
                        karaokeFilledChars = lines.getOrNull(index)?.let { current ->
                            if (current.words.isEmpty()) {
                                if (index == activeIndex) current.text.length.toFloat() else 0f
                            } else {
                                val next = lines.getOrNull(index + 1)?.timeMs ?: durationMs.coerceAtLeast(current.timeMs + 4_000L)
                                karaokeFilledChars(current, lyricFillEndMs(current, next), currentMs)
                            }
                        } ?: 0f,
                        onClick = {
                            onSeekToLine(line)
                            scope.launch {
                                delay(LyricsPresentation.SeekResumeMs)
                                userBrowsing = false
                            }
                        },
                    )
                }
                item(key = "lyric-bottom-spacer") {
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .height((maxHeight - focusTopDp).coerceAtLeast(0.dp))
                            .clickable(onClick = onRevealChrome),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = userBrowsing && lines.isNotEmpty(),
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                    .clickable {
                        userBrowsing = false
                    }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("回到当前歌词", style = MochiTheme.textStyles.labelMedium, color = Color.White.copy(alpha = 0.94f))
            }
        }
    }
}

@Composable
private fun SpectrumStage(capturing: Boolean, reason: String) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(capturing) {
        while (capturing) {
            delay(33L)
            tick += 1
        }
    }
    val frame = remember(tick, capturing) { if (capturing) com.example.music.playback.SpectrumStore.latest else null }
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        val bands = frame?.bandsDb
        if (bands == null || frame.silent) {
            return@Canvas
        }
        if (bands.isEmpty()) return@Canvas
        val gap = minOf(4.dp.toPx(), size.width / (bands.size * 3f))
        val width = ((size.width - gap * (bands.size - 1)) / bands.size).coerceAtLeast(2f)
        bands.forEachIndexed { index, db ->
            val norm = ((db - com.example.music.audio.SpectrumAnalyzer.FLOOR_DB) /
                (0f - com.example.music.audio.SpectrumAnalyzer.FLOOR_DB)).coerceIn(0f, 1f)
            val barHeight = size.height * norm
            val peak = frame.peaksDb.getOrNull(index) ?: db
            if (peak > db + 1f) {
                val peakY = size.height * (peak / com.example.music.audio.SpectrumAnalyzer.FLOOR_DB).coerceIn(0f, 1f)
                drawRect(
                    color = Color.White.copy(alpha = .64f),
                    topLeft = androidx.compose.ui.geometry.Offset(index * (width + gap), peakY),
                    size = androidx.compose.ui.geometry.Size(width, 2.dp.toPx()),
                )
            }
            drawRoundRect(
                color = Color.White.copy(alpha = 0.88f),
                topLeft = androidx.compose.ui.geometry.Offset(index * (width + gap), size.height - barHeight),
                size = androidx.compose.ui.geometry.Size(width, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
        }
    }
    if (frame == null) {
        Text(
            if (capturing) stringResource(R.string.spectrum_reading) else reason.ifBlank { stringResource(R.string.spectrum_unavailable) },
            color = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.padding(16.dp),
        )
    }
}
