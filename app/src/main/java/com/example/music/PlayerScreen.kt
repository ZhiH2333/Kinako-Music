package com.example.music

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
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
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    val styles = MochiTheme.textStyles
    val queueSheet = rememberMochiSheetState()
    val infoSheet = rememberMochiSheetState()

    val durationMs = song.durationSeconds * 1000L
    val currentSeconds = (song.durationSeconds * state.progress).toInt()
    val currentMs = (durationMs * state.progress).toLong()
    val lyrics = remember(song.id, enrichment.lyrics) {
        enrichment.lyrics.ifEmpty { fallbackLyricsFor(song) }
    }
    val activeLineIdx = remember(lyrics, currentMs) { activeLyricIndex(lyrics, currentMs) }
    val activeLineSweep = remember(lyrics, activeLineIdx, currentMs, durationMs) {
        lyricLineProgress(lyrics, activeLineIdx, currentMs, durationMs)
    }
    val interlude = remember(lyrics, activeLineIdx, currentMs) {
        interludeProgress(lyrics, activeLineIdx, currentMs)
    }

    // M3E expressive shape morph: rounded squircle when playing, pill when paused.
    val playCorner by animateDpAsState(
        targetValue = if (state.isPlaying) 22.dp else 36.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "playCorner",
    )
    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.90f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
        label = "artScale",
    )

    val softButtonFill = remember(accentColor) {
        lerp(Color.White, accentColor, 0.16f).copy(alpha = 0.90f)
    }
    val softButtonContent = remember(accentColor) {
        lerp(Color(0xFF141317), accentColor, 0.14f)
    }
    val heroButtonFill = remember(accentColor) {
        lerp(Color(0xFF1C1720), accentColor, 0.34f).copy(alpha = 0.94f)
    }
    val heroButtonContent = Color.White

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
            // Top bar: Collapse + Cover / Vinyl / Lyrics segmented pill + Metadata menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 10.dp),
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
                    modifier = Modifier.widthIn(min = 186.dp, max = 216.dp),
                    colors = MochiSegmentedDefaults.colors(
                        track = Color.Black.copy(alpha = 0.24f),
                        thumb = Color.White.copy(alpha = 0.24f),
                        selectedContent = Color.White,
                        content = Color.White.copy(alpha = 0.72f),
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
                    MochiLucideIcon("ellipsis", size = 20.dp, contentDescription = "歌曲元信息")
                }
            }

            // Apple Music–style Top Compact Header in Lyrics Mode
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
                        cornerRadius = 11.dp,
                        iconSize = 20.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onVisualModeChange(PlayerVisualMode.Cover) },
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = styles.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = song.artist,
                            style = styles.footnote.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.width(6.dp))
                    MochiIconButton(
                        onClick = onToggleFavorite,
                        size = 38.dp,
                        colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                            container = if (favorite) softButtonFill else Color.White.copy(alpha = 0.14f),
                            content = if (favorite) softButtonContent else Color.White,
                        ),
                    ) {
                        MochiLucideIcon(
                            name = "star",
                            size = 17.dp,
                            style = if (favorite) MochiIconStyle.Filled else MochiIconStyle.Outline,
                            contentDescription = if (favorite) "取消收藏" else "收藏歌曲",
                        )
                    }
                }
            }

            // Center Stage: Cover Artwork, Colored Vinyl Disc, or Apple Music Lyrics Theater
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
                                    .graphicsLayer {
                                        scaleX = artScale
                                        scaleY = artScale
                                    },
                            )
                        }
                    }

                    PlayerVisualMode.Vinyl -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            VinylDisc(
                                bitmap = bitmap,
                                seedColor = accentColor,
                                isPlaying = state.isPlaying,
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .aspectRatio(1f),
                            )
                        }
                    }

                    PlayerVisualMode.Lyrics -> {
                        AppleMusicLyricsStage(
                            lines = lyrics,
                            activeIndex = activeLineIdx,
                            lineSweep = activeLineSweep,
                            interlude = interlude,
                            source = enrichment.lyricsSource,
                            albumCredit = enrichment.album ?: song.album,
                            onSeekToLine = { line ->
                                if (durationMs > 0L) {
                                    onSeek((line.timeMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
                                }
                            },
                        )
                    }
                }
            }

            // Expressive 3-tier Track Header in Cover / Vinyl modes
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
                            style = styles.headlineSmall.copy(
                                fontSize = 27.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.6).sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = song.artist,
                            style = styles.bodyLarge.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(MochiCapsule)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (song.hasVocals) "NCS 人声" else "NCS 纯音乐",
                                    style = styles.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.3.sp,
                                    ),
                                    color = Color.White.copy(alpha = 0.92f),
                                )
                            }
                            Text(
                                text = enrichment.album ?: song.album,
                                style = styles.footnote.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Normal,
                                ),
                                color = Color.White.copy(alpha = 0.58f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    MochiIconButton(
                        onClick = onToggleFavorite,
                        size = 42.dp,
                        colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                            container = if (favorite) softButtonFill else Color.White.copy(alpha = 0.14f),
                            content = if (favorite) softButtonContent else Color.White,
                        ),
                    ) {
                        MochiLucideIcon(
                            name = "star",
                            size = 19.dp,
                            style = if (favorite) MochiIconStyle.Filled else MochiIconStyle.Outline,
                            contentDescription = if (favorite) "取消收藏" else "收藏歌曲",
                        )
                    }
                }
            }

            // M3E Wavy Progress Bar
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
                    style = styles.footnote.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White.copy(alpha = 0.78f),
                )
                Box(
                    modifier = Modifier
                        .clip(MochiCapsule)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (visualMode == PlayerVisualMode.Lyrics) {
                            enrichment.lyricsSource.label
                        } else {
                            enrichment.genre ?: song.genre
                        },
                        style = styles.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Color.White.copy(alpha = 0.86f),
                    )
                }
                Text(
                    text = formatTime(song.durationSeconds),
                    style = styles.footnote.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White.copy(alpha = 0.78f),
                )
            }

            // Signature M3E Expressive Playback Controls
            val compactControls = visualMode == PlayerVisualMode.Lyrics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (compactControls) 12.dp else 18.dp,
                        bottom = if (compactControls) 8.dp else 14.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compactControls) 56.dp else 66.dp)
                        .clip(CircleShape)
                        .background(softButtonFill)
                        .semantics {
                            role = Role.Button
                            contentDescription = "上一首"
                        }
                        .clickable(onClick = onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiLucideIcon(
                        name = "skip-back",
                        size = if (compactControls) 21.dp else 24.dp,
                        tint = softButtonContent,
                        style = MochiIconStyle.Filled,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(
                            width = if (compactControls) 94.dp else 108.dp,
                            height = if (compactControls) 58.dp else 70.dp,
                        )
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
                        size = if (compactControls) 26.dp else 30.dp,
                        tint = heroButtonContent,
                        style = MochiIconStyle.Filled,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(if (compactControls) 56.dp else 66.dp)
                        .clip(CircleShape)
                        .background(softButtonFill)
                        .semantics {
                            role = Role.Button
                            contentDescription = "下一首"
                        }
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiLucideIcon(
                        name = "skip-forward",
                        size = if (compactControls) 21.dp else 24.dp,
                        tint = softButtonContent,
                        style = MochiIconStyle.Filled,
                    )
                }
            }

            // Bottom utility row: Lyrics, Repeat/Shuffle, Queue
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
                    size = 42.dp,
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
                    size = 42.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                        container = if (state.repeatMode != RepeatMode.All) Color.White.copy(alpha = 0.20f) else Color.Transparent,
                        content = Color.White.copy(alpha = if (state.repeatMode != RepeatMode.All) 1f else 0.72f),
                    ),
                ) {
                    MochiLucideIcon(repeatIcon, size = 20.dp, contentDescription = state.repeatMode.label)
                }

                MochiIconButton(
                    onClick = { queueSheet.show() },
                    size = 42.dp,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Text).copy(
                        container = Color.Transparent,
                        content = Color.White.copy(alpha = 0.72f),
                    ),
                ) {
                    MochiLucideIcon("list-music", size = 20.dp, contentDescription = "播放队列")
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = "播放队列",
                        style = styles.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    )
                    Text(
                        text = "共 ${queue.size} 首",
                        style = styles.footnote.copy(fontWeight = FontWeight.Medium),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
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
                                    checked = active,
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

        // Track Metadata & Auto-Search Sheet
        MochiSheet(state = infoSheet) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "NCS 曲目与歌词",
                    style = styles.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                MochiListSection {
                    MochiListRow(title = "曲名", value = song.title)
                    MochiListRow(title = "艺人", value = song.artist)
                    MochiListRow(title = "专辑", value = enrichment.album ?: song.album)
                    MochiListRow(title = "来源", value = song.sourceTag)
                    MochiListRow(title = "流派", value = enrichment.genre ?: song.genre)
                    MochiListRow(title = "发行年份", value = (enrichment.year ?: song.year).ifBlank { "未知" })
                    MochiListRow(title = "歌词来源", value = enrichment.lyricsSource.label)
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
private fun AppleMusicLyricsStage(
    lines: List<LyricLine>,
    activeIndex: Int,
    lineSweep: Float,
    interlude: Float?,
    source: LyricsSource,
    albumCredit: String,
    onSeekToLine: (LyricLine) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var userBrowsing by remember(lines) { mutableStateOf(false) }

    // Only treat genuine user touch dragging (not programmatic auto-scroll) as manual browsing.
    LaunchedEffect(isDragged) {
        if (isDragged) {
            userBrowsing = true
        } else if (userBrowsing) {
            delay(3_200L)
            userBrowsing = false
        }
    }

    // Smooth auto-follow keeping the active line in Apple Music's upper-third sweet spot.
    LaunchedEffect(lines, activeIndex, userBrowsing) {
        if (!userBrowsing && activeIndex >= 0 && activeIndex < lines.size) {
            val targetItem = (activeIndex - 1).coerceAtLeast(0)
            listState.animateScrollToItem(index = targetItem, scrollOffset = 0)
        }
    }

    val activeOutOfSight = remember(listState.firstVisibleItemIndex, activeIndex, userBrowsing) {
        userBrowsing && activeIndex >= 0 && abs(listState.firstVisibleItemIndex - activeIndex) > 3
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                        text = "正在搜寻 LRCLIB 同步歌词",
                        style = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.80f),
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
                                0.08f to Color.Black,
                                0.86f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                contentPadding = PaddingValues(top = 28.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                // Intro instrumental dots before first vocal line
                if (activeIndex < 0 && interlude != null) {
                    item(key = "intro-dots") {
                        InterludeDots(
                            progress = interlude,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                }

                itemsIndexed(lines, key = { i, item -> "${item.timeMs}-$i" }) { index, line ->
                    val active = index == activeIndex
                    val passed = activeIndex >= 0 && index < activeIndex
                    val distance = if (activeIndex < 0) index + 1 else abs(index - activeIndex)

                    val targetAlpha = when {
                        active -> 1f
                        userBrowsing -> 0.72f
                        distance == 1 && !passed -> 0.50f
                        distance == 1 && passed -> 0.30f
                        distance == 2 -> 0.28f
                        else -> 0.18f
                    }
                    val alpha by animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "lyricAlpha",
                    )

                    val targetScale = when {
                        active -> 1.03f
                        distance == 1 -> 0.99f
                        else -> 0.96f
                    }
                    val scale by animateFloatAsState(
                        targetValue = targetScale,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                        label = "lyricScale",
                    )

                    val targetBlur = when {
                        active || userBrowsing || Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> 0.dp
                        distance == 1 -> 0.5.dp
                        distance == 2 -> 1.6.dp
                        else -> 2.6.dp
                    }
                    val blurRadius by animateDpAsState(
                        targetValue = targetBlur,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "lyricBlur",
                    )

                    val primaryFontSize = when {
                        active -> 29.sp
                        distance == 1 -> 23.sp
                        else -> 20.sp
                    }
                    val primaryLineHeight = when {
                        active -> 37.sp
                        distance == 1 -> 30.sp
                        else -> 27.sp
                    }
                    val primaryWeight = when {
                        active -> FontWeight.Black
                        distance == 1 -> FontWeight.Bold
                        else -> FontWeight.SemiBold
                    }

                    val sweepBrush = remember(active, lineSweep) {
                        if (!active) null
                        else {
                            val edge = lineSweep.coerceIn(0.06f, 0.96f)
                            val feather = (edge + 0.16f).coerceAtMost(1f)
                            Brush.horizontalGradient(
                                0f to Color.White,
                                edge to Color.White,
                                feather to Color.White.copy(alpha = 0.56f),
                                1f to Color.White.copy(alpha = 0.52f),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MochiRoundedRectangle(14.dp))
                            .clickable {
                                userBrowsing = false
                                onSeekToLine(line)
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier),
                    ) {
                        val baseStyle = MochiTheme.textStyles.headlineSmall.copy(
                            fontSize = primaryFontSize,
                            lineHeight = primaryLineHeight,
                            fontWeight = primaryWeight,
                            letterSpacing = if (active) (-0.5).sp else (-0.2).sp,
                            shadow = if (active) {
                                Shadow(
                                    color = Color.White.copy(alpha = 0.24f),
                                    offset = Offset.Zero,
                                    blurRadius = 16f,
                                )
                            } else {
                                null
                            },
                        )

                        if (sweepBrush != null) {
                            Text(
                                text = line.text,
                                style = baseStyle.copy(brush = sweepBrush),
                            )
                        } else {
                            Text(
                                text = line.text,
                                style = baseStyle,
                                color = Color.White.copy(alpha = alpha),
                            )
                        }

                        // Mid-song instrumental interlude dots after active line
                        if (active && interlude != null) {
                            InterludeDots(
                                progress = interlude,
                                modifier = Modifier.padding(top = 18.dp),
                            )
                        }
                    }
                }

                // Apple Music–style subtle editorial credit footer
                item(key = "lyrics-footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = source.label,
                            style = MochiTheme.textStyles.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp,
                            ),
                            color = Color.White.copy(alpha = 0.42f),
                        )
                        Text(
                            text = albumCredit,
                            style = MochiTheme.textStyles.footnote.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = Color.White.copy(alpha = 0.30f),
                        )
                    }
                }
            }
        }

        // Floating "回到当前句" glass pill when user scrolls away
        AnimatedVisibility(
            visible = activeOutOfSight,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(MochiCapsule)
                    .background(Color.White.copy(alpha = 0.22f))
                    .semantics {
                        role = Role.Button
                        contentDescription = "回到当前歌词"
                    }
                    .clickable {
                        userBrowsing = false
                        if (activeIndex >= 0) {
                            scope.launch {
                                listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "回到当前句",
                    style = MochiTheme.textStyles.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun InterludeDots(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val threshold = index / 3f
            val local = ((progress - threshold) * 3f).coerceIn(0f, 1f)
            val dotScale by animateFloatAsState(
                targetValue = 0.78f + 0.34f * local,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "dotScale$index",
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.26f + 0.68f * local)),
            )
        }
    }
}
