package com.example.music

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

@Composable
fun LibraryScreen(
    queue: List<Song>,
    player: PlayerState,
    enrichments: Map<String, SongEnrichment>,
    bitmaps: Map<String, Bitmap>,
    fetchingAll: Boolean,
    scanning: Boolean,
    permissionGranted: Boolean,
    onSelectSong: (Int) -> Unit,
    onOpenLyricsNow: () -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onRefreshAllMetadata: () -> Unit,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    val enrichedSongs = remember(queue, enrichments) {
        queue.map { song ->
            val info = enrichments[song.id]
            song.copy(
                album = info?.album ?: song.album,
                year = info?.year ?: song.year,
                genre = info?.genre ?: song.genre,
                artworkUrl = info?.artworkUrl ?: song.artworkUrl,
            )
        }
    }
    val featuredAlbums = remember(enrichedSongs) { buildLocalAlbums(enrichedSongs) }
    val currentSong = player.currentSong(enrichedSongs)
    val currentEnrichment = enrichments[currentSong.id]

    val visibleSongs = remember(enrichedSongs, query, filterIndex, player.favorites, enrichments) {
        val q = query.trim().lowercase()
        enrichedSongs.mapIndexed { index, song -> index to song }.filter { (_, song) ->
            val matchesFilter = when (filterIndex) {
                1 -> song.hasVocals
                2 -> !song.hasVocals
                3 -> player.isFavorite(song.id)
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                song.title.lowercase().contains(q) ||
                song.artist.lowercase().contains(q) ||
                song.album.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    MochiLargeTitleScaffold(
        title = "音乐",
        searchBar = {
            MochiSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "搜索本机歌曲、歌手或专辑",
                onSearch = {},
            )
        },
    ) {
        if (query.isBlank() && queue.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MochiRoundedRectangle(24.dp))
                    .background(colors.surfaceContainerHigh)
                    .clickable(onClick = onOpenLyricsNow)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlbumArtwork(
                        bitmap = bitmaps[currentSong.id],
                        seedColor = Color(currentSong.seedColorArgb),
                        cornerRadius = 16.dp,
                        iconSize = 28.dp,
                        modifier = Modifier.size(72.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = when {
                                currentEnrichment?.lyricsSource == LyricsSource.OnlineSynced -> "NOW PLAYING  同步歌词"
                                player.isPlaying -> "NOW PLAYING  正在播放"
                                else -> "SPOTLIGHT  本地曲库"
                            },
                            style = styles.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.1.sp,
                            ),
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = currentSong.title,
                            style = styles.titleLarge.copy(
                                fontSize = 22.sp,
                                lineHeight = 26.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.5).sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = currentSong.artist,
                            style = styles.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MochiCapsule)
                            .background(colors.primary)
                            .semantics { role = Role.Button }
                            .clickable(onClick = onOpenLyricsNow)
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "打开苹果风歌词",
                            style = styles.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.onPrimary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MochiCapsule)
                            .background(colors.surfaceContainerHighest)
                            .semantics { role = Role.Button }
                            .clickable(onClick = onRescan)
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (scanning) "正在扫描" else "重新扫描",
                            style = styles.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.onSurface,
                        )
                    }
                }
            }
        }

        if (query.isBlank() && featuredAlbums.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EditorialSectionHeader(
                    title = "精选专辑",
                    trailing = "${featuredAlbums.size} 张收录",
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(featuredAlbums, key = { it.id }) { album ->
                        val coverBitmap = album.tracks.firstNotNullOfOrNull { bitmaps[it.id] }
                            ?: album.artworkUrl?.let { bitmaps[it] }
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .clip(MochiRoundedRectangle(18.dp))
                                .clickable { onOpenAlbum(album) }
                                .padding(bottom = 4.dp),
                        ) {
                            AlbumArtwork(
                                bitmap = coverBitmap,
                                seedColor = Color(album.seedColorArgb),
                                cornerRadius = 18.dp,
                                iconSize = 40.dp,
                                modifier = Modifier.size(136.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = album.title,
                                style = styles.titleSmall.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.2).sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = album.artist,
                                style = styles.footnote.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Normal,
                                ),
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                MochiChip(
                    label = "全部",
                    selected = filterIndex == 0,
                    onClick = { filterIndex = 0 },
                )
            }
            item {
                MochiChip(
                    label = "人声单曲",
                    selected = filterIndex == 1,
                    onClick = { filterIndex = 1 },
                )
            }
            item {
                MochiChip(
                    label = "纯音乐",
                    selected = filterIndex == 2,
                    onClick = { filterIndex = 2 },
                )
            }
            item {
                MochiChip(
                    label = "我喜欢",
                    selected = filterIndex == 3,
                    onClick = { filterIndex = 3 },
                    leadingIcon = {
                        MochiLucideIcon("star", size = 14.dp, style = MochiIconStyle.Filled)
                    },
                )
            }
            item {
                MochiChip(
                    label = if (fetchingAll) "正在同步歌词" else "刷新封面歌词",
                    selected = fetchingAll,
                    onClick = onRefreshAllMetadata,
                    leadingIcon = {
                        MochiLucideIcon("sparkles", size = 14.dp)
                    },
                )
            }
        }

        EditorialSectionHeader(
            title = when (filterIndex) {
                1 -> "人声单曲"
                2 -> "纯音乐"
                3 -> "收藏歌曲"
                else -> "本地曲库"
            },
            trailing = "共 ${visibleSongs.size} 首",
        )

        if (visibleSongs.isEmpty()) {
            MochiListSection {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = when {
                            !permissionGranted -> "需要读取本机音乐"
                            scanning -> "正在扫描本地音乐"
                            queue.isEmpty() -> "曲库里还没有歌曲"
                            filterIndex == 3 -> "还没有收藏任何歌曲"
                            query.isNotBlank() -> "没有匹配「$query」的歌曲"
                            else -> "当前筛选下暂无歌曲"
                        },
                        style = styles.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = when {
                            !permissionGranted -> "允许访问音频后，播放器会扫描设备上的歌曲并直接播放。"
                            queue.isEmpty() -> "把音频文件放到设备的音乐文件夹，然后重新扫描。"
                            else -> "换一个关键词，或切回全部歌曲。"
                        },
                        style = styles.footnote,
                        color = colors.onSurfaceVariant,
                    )
                    MochiButton(
                        onClick = if (permissionGranted) onRescan else onRequestPermission,
                    ) {
                        Text(if (permissionGranted) "重新扫描本地音乐" else "允许访问音乐")
                    }
                }
            }
        } else {
            MochiListSection {
                visibleSongs.forEach { (originalIndex, song) ->
                    val current = originalIndex == player.index
                    val info = enrichments[song.id]
                    val hasSynced = info?.lyricsSource == LyricsSource.OnlineSynced

                    MochiListRow(
                        title = song.title,
                        subtitle = song.artist,
                        selected = current,
                        onClick = { onSelectSong(originalIndex) },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leadingSize = 48.dp,
                        leading = {
                            Box(contentAlignment = Alignment.Center) {
                                AlbumArtwork(
                                    bitmap = bitmaps[song.id],
                                    seedColor = Color(song.seedColorArgb),
                                    cornerRadius = 11.dp,
                                    iconSize = 20.dp,
                                    modifier = Modifier.size(48.dp),
                                )
                                if (current) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(MochiRoundedRectangle(11.dp))
                                            .background(Color.Black.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MochiLucideIcon(
                                            name = "audio-lines",
                                            size = 20.dp,
                                            tint = Color.White,
                                            contentDescription = "当前歌曲",
                                        )
                                    }
                                }
                            }
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (hasSynced) {
                                    Box(
                                        modifier = Modifier
                                            .clip(MochiCapsule)
                                            .background(colors.primaryContainer)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "歌词",
                                            style = styles.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = colors.onPrimaryContainer,
                                        )
                                    }
                                }
                                if (player.isFavorite(song.id)) {
                                    MochiLucideIcon(
                                        name = "star",
                                        size = 13.dp,
                                        tint = colors.primary,
                                        style = MochiIconStyle.Filled,
                                    )
                                }
                                Text(
                                    text = formatTime(song.durationSeconds),
                                    style = styles.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (current) colors.primary else colors.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun EditorialSectionHeader(
    title: String,
    trailing: String,
    modifier: Modifier = Modifier,
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            style = styles.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
            ),
        )
        Text(
            text = trailing,
            style = styles.footnote.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = colors.onSurfaceVariant,
        )
    }
}
