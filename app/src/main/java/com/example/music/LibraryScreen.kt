package com.example.music

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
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
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun LibraryScreen(
    queue: List<Song>,
    player: PlayerState,
    enrichments: Map<String, SongEnrichment>,
    bitmaps: Map<String, Bitmap>,
    scanning: Boolean,
    permissionGranted: Boolean,
    onSelectSong: (Int) -> Unit,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onOpenArtists: () -> Unit = {},
    onOpenFolders: () -> Unit = {},
    onOpenPlaylists: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableIntStateOf(0) }
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    val visibleSongs = remember(queue, query, favoritesOnly, player.favorites, enrichments) {
        val q = query.trim().lowercase()
        queue.mapIndexed { index, song -> index to song }.filter { (_, song) ->
            val info = enrichments[song.id]
            val title = song.title
            val artist = song.artist
            val album = info?.album ?: song.album
            val lyrics = (info?.lyrics?.joinToString(" ") { it.text } ?: song.lyricsText).lowercase()
            val matchesFilter = favoritesOnly == 0 || player.isFavorite(song.id)
            val matchesQuery = q.isEmpty() ||
                title.lowercase().contains(q) ||
                artist.lowercase().contains(q) ||
                album.lowercase().contains(q) ||
                song.folder.lowercase().contains(q) ||
                song.genre.lowercase().contains(q) ||
                lyrics.contains(q)
            matchesFilter && matchesQuery
        }
    }

    MochiLazyLargeTitleScaffold(
        title = "曲库",
        searchBar = {
            MochiSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "搜索歌曲、歌手、专辑、文件夹或歌词",
            )
        },
    ) {
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    MochiChip(
                        label = "全部",
                        selected = favoritesOnly == 0,
                        onClick = { favoritesOnly = 0 },
                    )
                }
                item {
                    MochiChip(
                        label = "我喜欢",
                        selected = favoritesOnly == 1,
                        onClick = { favoritesOnly = 1 },
                        leadingIcon = {
                            MochiLucideIcon("star", size = 14.dp, style = MochiIconStyle.Filled)
                        },
                    )
                }
                item { MochiChip(label = "艺人", selected = false, onClick = onOpenArtists) }
                item { MochiChip(label = "文件夹", selected = false, onClick = onOpenFolders) }
                item { MochiChip(label = "播放列表", selected = false, onClick = onOpenPlaylists) }
            }
        }

        if (visibleSongs.isEmpty()) {
            item {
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
                                favoritesOnly == 1 -> "还没有收藏任何歌曲"
                                query.isNotBlank() -> "没有匹配的歌曲"
                                else -> "当前筛选下暂无歌曲"
                            },
                            style = styles.titleMedium,
                        )
                        Text(
                            text = when {
                                !permissionGranted -> "允许访问音频后，播放器会扫描设备上的歌曲。"
                                queue.isEmpty() -> "把音频放到设备的音乐文件夹，然后重新扫描。"
                                else -> "换一个关键词，或切回全部歌曲。"
                            },
                            style = styles.footnote,
                            color = colors.onSurfaceVariant,
                        )
                        MochiButton(onClick = if (permissionGranted) onRescan else onRequestPermission) {
                            Text(if (permissionGranted) "重新扫描本地音乐" else "允许访问音乐")
                        }
                    }
                }
            }
        } else {
            items(visibleSongs.size, key = { visibleSongs[it].second.id }) { index ->
                val (originalIndex, song) = visibleSongs[index]
                val current = originalIndex == player.index
                MochiListSection {
                    MochiListRow(
                        title = song.title,
                        subtitle = song.artist,
                        selected = current,
                        onClick = { onSelectSong(originalIndex) },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leadingSize = 40.dp,
                        leading = {
                            AlbumArtwork(
                                bitmap = bitmaps[song.id],
                                seedColor = Color(song.seedColorArgb),
                                cornerRadius = 8.dp,
                                iconSize = 16.dp,
                                modifier = Modifier.size(40.dp),
                            )
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (player.isFavorite(song.id)) {
                                    MochiLucideIcon(
                                        name = "star",
                                        size = 14.dp,
                                        tint = colors.primary,
                                        style = MochiIconStyle.Filled,
                                    )
                                }
                                Text(
                                    text = formatTime(song.durationSeconds),
                                    style = styles.footnote,
                                    color = if (current) colors.primary else colors.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
