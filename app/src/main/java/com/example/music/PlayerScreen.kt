package com.example.music

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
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
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme

private val VisualModeLabels = persistentListOf("封面", "歌词")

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
) {
    val song = state.currentSong(queue)
    val favorite = state.isFavorite(song.id)
    val styles = MochiTheme.textStyles
    val queueSheet = rememberMochiSheetState(detents = listOf(MochiSheetDetent.Medium))
    var menuOpen by remember { mutableStateOf(false) }
    val menuItems = remember(enrichment.lyricsSource) {
        persistentListOf(
            MochiItem(lyricsSourceMenuLabel(enrichment.lyricsSource)),
            MochiItem("查看歌词", divider = true),
            MochiItem("重新搜寻歌词"),
        )
    }

    val durationMs = song.durationSeconds * 1000L
    val currentSeconds = (song.durationSeconds * state.progress).toInt()
    val currentMs = (durationMs * state.progress).toLong()
    val lyrics = enrichment.lyrics
    val activeLineIdx = remember(lyrics, currentMs) { activeLyricIndex(lyrics, currentMs) }

    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.92f,
        label = "artScale",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        FluidGradientBackground(
            primaryAccent = accentColor,
            secondaryAccent = MochiTheme.colorScheme.tertiary,
            isPlaying = state.isPlaying,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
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
                    MochiLucideIcon("chevron-down", size = 20.dp, contentDescription = "收起播放页")
                }

                MochiSegmentedControl(
                    selectedIndex = visualMode.ordinal.coerceIn(0, VisualModeLabels.lastIndex),
                    onSelect = { onVisualModeChange(PlayerVisualMode.entries[it]) },
                    items = VisualModeLabels,
                    modifier = Modifier.width(168.dp),
                    colors = MochiSegmentedDefaults.colors(
                        track = Color.Black.copy(alpha = 0.24f),
                        thumb = Color.White.copy(alpha = 0.24f),
                        selectedContent = Color.White,
                        content = Color.White.copy(alpha = 0.72f),
                    ),
                )

                MochiIconDropdown(
                    expanded = menuOpen,
                    onExpandedChange = { menuOpen = it },
                    items = menuItems,
                    onItemClick = { index ->
                        menuOpen = false
                        when (index) {
                            1 -> onVisualModeChange(PlayerVisualMode.Lyrics)
                            2 -> onRefetchMetadata()
                        }
                    },
                    size = 44.dp,
                ) {
                    MochiLucideIcon("ellipsis", size = 20.dp, tint = Color.White, contentDescription = "更多")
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
                                cornerRadius = 26.dp,
                                iconSize = 84.dp,
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .aspectRatio(1f)
                                    .graphicsLayerScale(artScale),
                            )
                        }
                    }

                    PlayerVisualMode.Lyrics -> {
                        LyricsStage(
                            lines = lyrics,
                            activeIndex = activeLineIdx,
                            searching = enrichment.lyricsSource == LyricsSource.Searching,
                            onRetry = onRefetchMetadata,
                            onSeekToLine = { line ->
                                if (durationMs > 0L) {
                                    onSeek((line.timeMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
                                }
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
                            text = song.artist,
                            style = styles.body,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    FavoriteButton(favorite = favorite, onClick = onToggleFavorite)
                }
            }

            WavyPlayerSlider(
                value = state.progress,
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
                    text = formatTime(song.durationSeconds),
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
                Box(
                    modifier = Modifier
                        .size(width = 96.dp, height = 64.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .semantics {
                            role = Role.Button
                            contentDescription = if (state.isPlaying) "暂停" else "播放歌曲"
                        }
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiLucideIcon(
                        name = if (state.isPlaying) "pause" else "play",
                        size = 28.dp,
                        tint = Color(0xFF1C1720),
                        style = MochiIconStyle.Filled,
                    )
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
                    MochiLucideIcon("message-square-quote", size = 20.dp, contentDescription = "切换歌词视图")
                }

                val repeatIcon = when (state.repeatMode) {
                    RepeatMode.All -> "repeat"
                    RepeatMode.One -> "repeat-1"
                    RepeatMode.Shuffle -> "shuffle"
                }
                MochiIconButton(
                    onClick = onCycleRepeat,
                    size = 44.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                        container = if (state.repeatMode != RepeatMode.All) Color.White.copy(alpha = 0.20f) else Color.Transparent,
                        content = Color.White.copy(alpha = if (state.repeatMode != RepeatMode.All) 1f else 0.72f),
                    ),
                ) {
                    MochiLucideIcon(repeatIcon, size = 20.dp, contentDescription = state.repeatMode.label)
                }

                MochiIconButton(
                    onClick = { queueSheet.show() },
                    size = 44.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                        container = Color.Transparent,
                        content = Color.White.copy(alpha = 0.72f),
                    ),
                ) {
                    MochiLucideIcon("list-music", size = 20.dp, contentDescription = "播放队列")
                }
            }
        }

        MochiSheet(state = queueSheet) {
            MochiLazySheetScaffold(
                header = {
                    MochiSheetHeader(
                        title = "播放队列",
                        actions = {
                            MochiIconButton(onClick = { queueSheet.hide() }, size = 44.dp) {
                                MochiLucideIcon("x", size = 18.dp, contentDescription = "关闭队列")
                            }
                        },
                    )
                },
            ) {
                item {
                    MochiListSection {
                        queue.forEachIndexed { idx, track ->
                            val active = idx == state.index
                            MochiListRow(
                                title = track.title,
                                subtitle = track.artist,
                                value = formatTime(track.durationSeconds),
                                selected = active,
                                onClick = {
                                    onSelectFromQueue(idx)
                                    queueSheet.hide()
                                },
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
                            )
                        }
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
private fun LyricLineRow(
    line: LyricLine,
    active: Boolean,
    distance: Int,
    blurEnabled: Boolean,
    onClick: () -> Unit,
) {
    val motion = spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
    val targetScale = if (active) 1f else 0.94f
    val targetAlpha = when {
        active -> 1f
        distance <= 1 -> 0.55f
        distance == 2 -> 0.38f
        else -> 0.28f
    }
    val scale by animateFloatAsState(targetValue = targetScale, animationSpec = motion, label = "lyricScale")
    val alpha by animateFloatAsState(targetValue = targetAlpha, animationSpec = motion, label = "lyricAlpha")
    val blurRadius = when {
        !blurEnabled || active || Build.VERSION.SDK_INT < 31 -> 0.dp
        distance <= 1 -> 0.6.dp
        distance == 2 -> 1.8.dp
        else -> 3.dp
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = line.text,
            style = MochiTheme.textStyles.titleLarge.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = Color.White,
        )
        if (!line.translation.isNullOrBlank()) {
            Text(
                text = line.translation,
                style = MochiTheme.textStyles.subhead.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun LyricsStage(
    lines: List<LyricLine>,
    activeIndex: Int,
    searching: Boolean,
    onRetry: () -> Unit,
    onSeekToLine: (LyricLine) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var userBrowsing by remember(lines) { mutableStateOf(false) }

    LaunchedEffect(isDragged) {
        if (isDragged) {
            userBrowsing = true
        } else if (userBrowsing) {
            delay(3_200L)
            userBrowsing = false
        }
    }

    LaunchedEffect(lines, activeIndex, userBrowsing) {
        if (!userBrowsing && activeIndex in lines.indices) {
            listState.animateScrollToItem(index = (activeIndex - 1).coerceAtLeast(0))
        }
    }

    val activeOutOfSight = userBrowsing && activeIndex >= 0 && abs(listState.firstVisibleItemIndex - activeIndex) > 3

    Box(modifier = Modifier.fillMaxSize()) {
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 20.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(lines, key = { i, item -> "${item.timeMs}-$i" }) { index, line ->
                    LyricLineRow(
                        line = line,
                        active = index == activeIndex,
                        distance = if (activeIndex < 0) 3 else abs(index - activeIndex),
                        blurEnabled = !userBrowsing,
                        onClick = {
                            userBrowsing = false
                            onSeekToLine(line)
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = activeOutOfSight && lines.isNotEmpty(),
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.2f))
                    .clickable {
                        userBrowsing = false
                        if (activeIndex >= 0) {
                            scope.launch { listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0)) }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("回到当前句", style = MochiTheme.textStyles.labelLarge, color = Color.White)
            }
        }
    }
}
