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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

@Composable
fun LibraryScreen(
    queue: List<Song>,
    player: PlayerState,
    enrichments: Map<String, SongEnrichment>,
    bitmaps: Map<String, Bitmap>,
    fetchingAll: Boolean,
    onSelectSong: (Int) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onSearchOnline: (String) -> Unit,
    onRefreshAllMetadata: () -> Unit,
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

    val visibleSongs = remember(enrichedSongs, query, filterIndex, player.favorites) {
        val q = query.trim().lowercase()
        enrichedSongs.mapIndexed { index, song -> index to song }.filter { (_, song) ->
            val matchesFilter = filterIndex == 0 || player.isFavorite(song.id)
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
                placeholder = "搜索曲库歌曲、歌手或专辑",
                onSearch = {
                    if (visibleSongs.isEmpty() && query.isNotBlank()) {
                        onSearchOnline(query.trim())
                    }
                },
            )
        },
    ) {
        // Horizontal album cards inspired by Apple Music / Cirro home screen
        if (query.isBlank() && featuredAlbums.isNotEmpty()) {
            Column(Modifier.fillMaxWidth()) {
                MochiListSectionHeader("专辑速览")
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(featuredAlbums, key = { it.id }) { album ->
                        val coverBitmap = album.tracks.firstNotNullOfOrNull { bitmaps[it.id] }
                            ?: album.artworkUrl?.let { bitmaps[it] }
                        Column(
                            modifier = Modifier
                                .width(138.dp)
                                .clip(MochiRoundedRectangle(18.dp))
                                .clickable { onOpenAlbum(album) }
                                .padding(bottom = 4.dp),
                        ) {
                            AlbumArtwork(
                                bitmap = coverBitmap,
                                seedColor = Color(album.seedColorArgb),
                                cornerRadius = 18.dp,
                                iconSize = 42.dp,
                                modifier = Modifier.size(138.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = album.title,
                                style = styles.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = album.artist,
                                style = styles.footnote,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // M3E Filter & Auto-Fetch Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                MochiChip(
                    label = "全部曲目",
                    selected = filterIndex == 0,
                    onClick = { filterIndex = 0 },
                )
            }
            item {
                MochiChip(
                    label = "我喜欢",
                    selected = filterIndex == 1,
                    onClick = { filterIndex = 1 },
                    leadingIcon = {
                        MochiLucideIcon("star", size = 14.dp, style = MochiIconStyle.Filled)
                    },
                )
            }
            item {
                MochiChip(
                    label = if (fetchingAll) "正在刮削封面与歌词" else "自动搜寻封面与歌词",
                    selected = fetchingAll,
                    onClick = onRefreshAllMetadata,
                    leadingIcon = {
                        MochiLucideIcon("sparkles", size = 14.dp)
                    },
                )
            }
        }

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
                        text = if (filterIndex == 1) "还没有收藏任何歌曲" else "本地曲库没有匹配结果",
                        style = styles.titleMedium,
                    )
                    Text(
                        text = if (query.isNotBlank()) "可以直接在线搜寻「$query」的相关专辑与曲目" else "点按歌曲播放页的星标即可加入收藏",
                        style = styles.footnote,
                        color = colors.onSurfaceVariant,
                    )
                    if (query.isNotBlank()) {
                        MochiButton(onClick = { onSearchOnline(query.trim()) }) {
                            Text("在线搜寻相关专辑")
                        }
                    }
                }
            }
        } else {
            MochiListSection(header = if (filterIndex == 1) "收藏歌曲" else "NCS 精选曲库") {
                visibleSongs.forEach { (originalIndex, song) ->
                    val current = originalIndex == player.index
                    val hasSynced = enrichments[song.id]?.lyricsSource == LyricsSource.OnlineSynced
                    MochiListRow(
                        title = song.title,
                        subtitle = song.artist,
                        selected = current,
                        onClick = { onSelectSong(originalIndex) },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leadingSize = 46.dp,
                        leading = {
                            Box(contentAlignment = Alignment.Center) {
                                AlbumArtwork(
                                    bitmap = bitmaps[song.id],
                                    seedColor = Color(song.seedColorArgb),
                                    cornerRadius = 10.dp,
                                    iconSize = 20.dp,
                                    modifier = Modifier.size(46.dp),
                                )
                                if (current) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(MochiRoundedRectangle(10.dp))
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (player.isFavorite(song.id)) {
                                    MochiLucideIcon(
                                        name = "star",
                                        size = 14.dp,
                                        tint = colors.primary,
                                        style = MochiIconStyle.Filled,
                                    )
                                }
                                if (hasSynced) {
                                    MochiLucideIcon(
                                        name = "message-square-quote",
                                        size = 14.dp,
                                        tint = colors.outline,
                                    )
                                }
                                Text(
                                    text = formatTime(song.durationSeconds),
                                    style = styles.bodyMedium,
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
