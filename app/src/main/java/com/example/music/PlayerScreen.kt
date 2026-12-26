package com.example.music

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

private val VisualModeLabels = persistentListOf("封面", "彩胶", "歌词")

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
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val queueSheet = rememberMochiSheetState()
    val infoSheet = rememberMochiSheetState()

    val currentSeconds = (song.durationSeconds * state.progress).toInt()
    val currentMs = (song.durationSeconds * 1000L * state.progress).toLong()
    val lyrics = remember(song.id, enrichment.lyrics) {
        enrichment.lyrics.ifEmpty { fallbackLyricsFor(song) }
    }
    val activeLine = remember(lyrics, currentMs) { activeLyricIndex(lyrics, currentMs) }

    val softButtonFill = remember(accentColor) {
        lerp(accentColor, Color.White, 0.72f).copy(alpha = 0.88f)
    }
    val softButtonContent = remember(accentColor) {
        lerp(accentColor, Color(0xFF1A1412), 0.74f)
    }
    val heroButtonFill = remember(accentColor) {
        lerp(accentColor, Color(0xFF171110), 0.68f)
    }
    val heroButtonContent = remember(accentColor) {
        lerp(accentColor, Color.White, 0.82f)
    }
    val playCorner by animateDpAsState(
        targetValue = if (state.isPlaying) 22.dp else 36.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "playCorner",
    )

    Box(Modifier.fillMaxSize()) {
        FluidGradientBackground(
            primaryAccent = accentColor,
            secondaryAccent = colors.tertiary,
            isPlaying = state.isPlaying,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: collapse, mode switcher (Cover / Vinyl / Lyrics), track info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MochiIconButton(
                    onClick = onCollapse,
                    size = 40.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                        container = Color.White.copy(alpha = 0.14f),
                        content = Color.White,
                    ),
                ) {
                    MochiLucideIcon("chevron-down", size = 20.dp, contentDescription = "收起播放页")
                }

                MochiSegmentedControl(
                    selectedIndex = visualMode.ordinal,
                    onSelect = { onVisualModeChange(PlayerVisualMode.entries[it]) },
                    items = VisualModeLabels,
                    modifier = Modifier.width(196.dp),
                    colors = MochiSegmentedDefaults.colors(
                        track = Color.Black.copy(alpha = 0.28f),
                        thumb = Color.White.copy(alpha = 0.20f),
                        selectedContent = Color.White,
                        content = Color.White.copy(alpha = 0.68f),
                    ),
                )

                MochiIconButton(
                    onClick = { infoSheet.show() },
                    size = 40.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                        container = Color.White.copy(alpha = 0.14f),
                        content = Color.White,
                    ),
                ) {
                    MochiLucideIcon("ellipsis", size = 20.dp, contentDescription = "歌曲详情与刮削")
                }
            }

            // Main stage: Cover, Vinyl, or Apple Music-style synced Lyrics
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = visualMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "playerVisualMode",
                ) { mode ->
                    when (mode) {
                        PlayerVisualMode.Cover -> {
                            val coverScale by animateFloatAsState(
                                targetValue = if (state.isPlaying) 1f else 0.91f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
                                label = "coverScale",
                            )
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                AlbumArtwork(
                                    bitmap = bitmap,
                                    seedColor = accentColor,
                                    cornerRadius = 24.dp,
                                    iconSize = 84.dp,
                                    modifier = Modifier
                                        .widthIn(max = 316.dp)
                                        .fillMaxWidth(0.92f)
                                        .aspectRatio(1f)
                                        .graphicsLayer {
                                            scaleX = coverScale
                                            scaleY = coverScale
                                        },
                                )
                            }
                        }

                        PlayerVisualMode.Vinyl -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                VinylDisc(
                                    bitmap = bitmap,
                                    seedColor = accentColor,
                                    isPlaying = state.isPlaying,
                                    modifier = Modifier
                                        .widthIn(max = 304.dp)
                                        .fillMaxWidth(0.88f)
                                        .aspectRatio(1f),
                                )
                            }
                        }

                        PlayerVisualMode.Lyrics -> {
                            LyricsStage(
                                lines = lyrics,
                                activeIndex = activeLine,
                                source = enrichment.lyricsSource,
                                durationSeconds = song.durationSeconds,
                                onSeekToLine = { line ->
                                    val totalMs = (song.durationSeconds * 1000L).coerceAtLeast(1L)
                                    onSeek((line.timeMs.toFloat() / totalMs).coerceIn(0f, 1f))
                                },
                            )
                        }
                    }
                }
            }

            // Track header row (compact with mini artwork in Lyrics mode, matching the reference video)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (visualMode == PlayerVisualMode.Lyrics) {
                    AlbumArtwork(
                        bitmap = bitmap,
                        seedColor = accentColor,
                        cornerRadius = 10.dp,
                        iconSize = 20.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onVisualModeChange(PlayerVisualMode.Cover) },
                    )
                    Spacer(Modifier.width(12.dp))
                }

                Column(Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = if (visualMode == PlayerVisualMode.Lyrics) styles.titleMedium else styles.headlineSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = enrichment.album?.let { "${song.artist} — $it" } ?: song.artist,
                        style = styles.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(10.dp))

                MochiIconButton(
                    onClick = onToggleFavorite,
                    size = 40.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                        container = if (favorite) softButtonFill else Color.White.copy(alpha = 0.14f),
                        content = if (favorite) softButtonContent else Color.White,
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

            // M3E Wavy Progress Bar
            WavyPlayerSlider(
                value = state.progress,
                onValueChange = onSeek,
                isPlaying = state.isPlaying,
                activeColor = Color.White.copy(alpha = 0.92f),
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
                    color = Color.White.copy(alpha = 0.76f),
                )
                Box(
                    modifier = Modifier
                        .clip(MochiCapsule)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = enrichment.genre ?: song.genre,
                        style = styles.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
                Text(
                    text = formatTime(song.durationSeconds),
                    style = styles.footnote,
                    color = Color.White.copy(alpha = 0.76f),
                )
            }

            // Signature M3E Expressive Playback Controls: circular prev/next + morphing wide squircle Play/Pause
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(softButtonFill)
                        .semantics {
                            role = Role.Button
                            contentDescription = "上一首"
                        }
                        .clickable(onClick = onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiLucideIcon("skip-back", size = 24.dp, tint = softButtonContent, style = MochiIconStyle.Filled)
                }

                Box(
                    modifier = Modifier
                        .size(width = 108.dp, height = 70.dp)
                        .clip(MochiRoundedRectangle(playCorner))
                        .background(heroButtonFill)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (state.isPlaying) "暂停" else "播放歌曲"
                        }
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiLucideIcon(
                        name = if (state.isPlaying) "pause" else "play",
                        size = 30.dp,
                        tint = heroButtonContent,
                        style = MochiIconStyle.Filled,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(softButtonFill)
                        .semantics {
                            role = Role.Button
                            contentDescription = "下一首"
                        }
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiLucideIcon("skip-forward", size = 24.dp, tint = softButtonContent, style = MochiIconStyle.Filled)
                }
            }

            // Bottom utility row: Lyrics, Repeat/Shuffle, Queue (matching reference layout)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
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
                    MochiLucideIcon("message-square-quote", size = 21.dp, contentDescription = "切换歌词视图")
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
                    MochiLucideIcon(repeatIcon, size = 21.dp, contentDescription = state.repeatMode.label)
                }

                MochiIconButton(
                    onClick = { queueSheet.show() },
                    size = 44.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                        container = Color.Transparent,
                        content = Color.White.copy(alpha = 0.72f),
                    ),
                ) {
                    MochiLucideIcon("list-music", size = 21.dp, contentDescription = "播放队列")
                }
            }
        }

        // Up Next Queue Sheet
        MochiSheet(state = queueSheet) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "播放队列",
                    style = styles.titleLarge,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item {
                        MochiListSection {
                            queue.forEachIndexed { idx, track ->
                                val isCurrent = idx == state.index
                                MochiListRow(
                                    title = track.title,
                                    subtitle = track.artist,
                                    value = formatTime(track.durationSeconds),
                                    selected = isCurrent,
                                    onClick = {
                                        onSelectFromQueue(idx)
                                        queueSheet.hide()
                                    },
                                    leadingStyle = MochiListLeadingStyle.Tile,
                                    leadingSize = 42.dp,
                                    leading = {
                                        AlbumArtwork(
                                            bitmap = bitmaps[track.id],
                                            seedColor = Color(track.seedColorArgb),
                                            cornerRadius = 8.dp,
                                            iconSize = 18.dp,
                                            modifier = Modifier.size(42.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Metadata & Auto-Search Sheet
        MochiSheet(state = infoSheet) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "曲目元信息",
                    style = styles.titleLarge,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                MochiListSection {
                    MochiListRow(title = "歌曲", value = song.title)
                    MochiListRow(title = "艺人", value = song.artist)
                    MochiListRow(title = "专辑", value = enrichment.album ?: song.album)
                    MochiListRow(title = "发行年份", value = (enrichment.year ?: song.year).ifBlank { "未知" })
                    MochiListRow(title = "风格", value = enrichment.genre ?: song.genre)
                    MochiListRow(title = "歌词来源", value = enrichment.lyricsSource.label)
                    MochiListRow(title = "封面来源", value = if (bitmap != null) "iTunes 高清封面" else "内置色板")
                }
                MochiButton(
                    onClick = {
                        onRefetchMetadata()
                        infoSheet.hide()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                ) {
                    Text("重新搜寻歌词与专辑封面")
                }
            }
        }
    }
}

@Composable
private fun LyricsStage(
    lines: List<LyricLine>,
    activeIndex: Int,
    source: LyricsSource,
    durationSeconds: Int,
    onSeekToLine: (LyricLine) -> Unit,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && activeIndex < lines.size) {
            listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (source == LyricsSource.Searching) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MochiWavyProgressBar(
                    progress = null,
                    color = Color.White,
                    modifier = Modifier.width(64.dp),
                )
                Text(
                    text = "正在通过 LRCLIB 自动搜寻同步歌词",
                    style = MochiTheme.textStyles.footnote,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.10f to Color.Black,
                            0.88f to Color.Black,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
            contentPadding = PaddingValues(top = 34.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            itemsIndexed(lines, key = { i, item -> "${item.timeMs}-$i" }) { index, line ->
                val active = index == activeIndex
                val passed = index < activeIndex
                val alpha by animateFloatAsState(
                    targetValue = when {
                        active -> 1f
                        passed -> 0.30f
                        else -> 0.48f
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "lyricAlpha",
                )
                Text(
                    text = line.text,
                    style = MochiTheme.textStyles.headlineSmall.copy(
                        fontSize = if (active) 25.sp else 20.sp,
                        lineHeight = if (active) 33.sp else 27.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = Color.White.copy(alpha = alpha),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MochiRoundedRectangle(12.dp))
                        .clickable(enabled = durationSeconds > 0) { onSeekToLine(line) }
                        .padding(vertical = 2.dp),
                )
            }
        }
    }
}
