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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.music.library.LibrarySortLogic
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

@Composable
fun LibraryScreen(
    queue: List<Song>,
    player: PlayerState,
    enrichments: Map<String, SongEnrichment>,
    bitmaps: Map<String, Bitmap>,
    scanning: Boolean,
    permissionGranted: Boolean,
    sort: LibrarySort,
    onSortChange: (LibrarySort) -> Unit,
    onSelectSong: (Song) -> Unit,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onOpenArtists: () -> Unit = {},
    onOpenFolders: () -> Unit = {},
    onOpenPlaylists: () -> Unit = {},
    onOpenGenres: () -> Unit = {},
    onOpenYears: () -> Unit = {},
    onOpenAlbums: () -> Unit = {},
    onOpenRecent: () -> Unit = {},
    onOpenSongs: () -> Unit = {},
    onPlayNext: (Song) -> Unit = {},
    onAppend: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onToggleFavorite: (Song) -> Unit = {},
    onOpenInfo: (Song) -> Unit = {},
    onShare: (Song) -> Unit = {},
    onBatchFavorite: (List<Song>) -> Unit = {},
    onBatchQueue: (List<Song>) -> Unit = {},
    onBatchPlaylist: (List<Song>) -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableIntStateOf(0) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    val visibleSongs = remember(queue, query, favoritesOnly, player.favorites, enrichments, sort) {
        val q = com.example.music.library.SearchNorm.normalize(query)
        LibrarySortLogic.sort(queue, sort).filter { song ->
            val info = enrichments[song.id]
            val title = song.title
            val artist = song.artist
            val album = info?.album ?: song.album
            val lyrics = info?.lyrics?.joinToString(" ") { it.text } ?: song.lyricsText
            val matchesFilter = favoritesOnly == 0 || player.isFavorite(song.id)
            val matchesQuery = q.isEmpty() ||
                com.example.music.library.SearchNorm.score(query, title, artist, album, lyrics, song.folder + song.genre) > 0
            matchesFilter && matchesQuery
        }.sortedByDescending { song ->
            if (q.isEmpty()) 0 else com.example.music.library.SearchNorm.score(
                query,
                song.title,
                song.artist,
                enrichments[song.id]?.album ?: song.album,
                enrichments[song.id]?.lyrics?.joinToString(" ") { it.text } ?: song.lyricsText,
            )
        }
    }
    val selectedSongs = visibleSongs.filter { it.id in selectedIds }

    MochiLazyLargeTitleScaffold(
        title = "曲库",
        searchBar = {
            MochiSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(R.string.library_search),
            )
        },
    ) {
        item {
            MochiListSection(header = "资料库") {
                MochiListRow(title = "播放列表", chevron = true, onClick = onOpenPlaylists)
                MochiListRow(title = "艺人", chevron = true, onClick = onOpenArtists)
                MochiListRow(title = "专辑", chevron = true, onClick = onOpenAlbums)
                MochiListRow(title = "歌曲", chevron = true, onClick = onOpenSongs)
                MochiListRow(title = "最近添加", chevron = true, onClick = onOpenRecent)
                MochiListRow(title = "文件夹", chevron = true, onClick = onOpenFolders)
                MochiListRow(title = "流派", chevron = true, onClick = onOpenGenres)
                MochiListRow(title = "年份", chevron = true, onClick = onOpenYears)
            }
        }
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    MochiChip(label = "全部", selected = favoritesOnly == 0, onClick = { favoritesOnly = 0 })
                }
                item {
                    MochiChip(
                        label = "我喜欢",
                        selected = favoritesOnly == 1,
                        onClick = { favoritesOnly = 1 },
                        leadingIcon = { MochiLucideIcon("star", size = 14.dp, style = MochiIconStyle.Filled) },
                    )
                }
                LibrarySort.entries.forEach { option ->
                    item {
                        MochiChip(
                            label = option.label,
                            selected = sort == option,
                            onClick = { onSortChange(option) },
                        )
                    }
                }
                item {
                    MochiChip(
                        label = if (selecting) "完成" else "选择",
                        selected = selecting,
                        onClick = {
                            selecting = !selecting
                            if (!selecting) selectedIds = emptySet()
                        },
                    )
                }
            }
        }

        if (selecting && selectedSongs.isNotEmpty()) {
            item {
                MochiListSection(header = "已选 ${selectedSongs.size} 首") {
                    MochiListRow(title = "收藏所选", onClick = { onBatchFavorite(selectedSongs) })
                    MochiListRow(title = "加入队列", onClick = { onBatchQueue(selectedSongs) })
                    MochiListRow(title = "加入播放列表", onClick = { onBatchPlaylist(selectedSongs) })
                }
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
            item {
                MochiListSection(header = "歌曲") {
                    visibleSongs.forEach { song ->
                val current = song.id == player.currentTrackId
                val checked = song.id in selectedIds
                    MochiContextMenu(
                        items = persistentListOf(
                            MochiItem("播放", icon = { tint -> MochiLucideIcon("play", tint = tint) }),
                            MochiItem("下一首播放", icon = { tint -> MochiLucideIcon("list-plus", tint = tint) }),
                            MochiItem("加入播放队列", icon = { tint -> MochiLucideIcon("list-music", tint = tint) }),
                            MochiItem("加入播放列表", icon = { tint -> MochiLucideIcon("list", tint = tint) }),
                            MochiItem(if (player.isFavorite(song.id)) "取消收藏" else "收藏", icon = { tint -> MochiLucideIcon("star", tint = tint) }),
                            MochiItem("歌曲信息", icon = { tint -> MochiLucideIcon("info", tint = tint) }),
                            MochiItem("分享文件", icon = { tint -> MochiLucideIcon("share", tint = tint) }),
                        ),
                        onItemClick = { itemIndex ->
                            when (itemIndex) {
                                0 -> onSelectSong(song)
                                1 -> onPlayNext(song)
                                2 -> onAppend(song)
                                3 -> onAddToPlaylist(song)
                                4 -> onToggleFavorite(song)
                                5 -> onOpenInfo(song)
                                6 -> onShare(song)
                            }
                        },
                        enabled = !selecting,
                        shape = MochiRoundedRectangle(16.dp),
                        cornerRadius = 16.dp,
                    ) {
                        MochiListRow(
                            title = song.title,
                            subtitle = song.artist,
                            selected = current || checked,
                            onClick = {
                                if (selecting) {
                                    selectedIds = if (checked) selectedIds - song.id else selectedIds + song.id
                                } else {
                                    onSelectSong(song)
                                }
                            },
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
                                    if (player.isFavorite(song.id) || checked) {
                                        MochiLucideIcon(
                                            name = if (checked) "check" else "star",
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
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
