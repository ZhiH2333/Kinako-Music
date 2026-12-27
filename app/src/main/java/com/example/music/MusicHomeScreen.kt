package com.example.music

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.navigation.mochiNavSharedElement
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.theme.MochiTheme

enum class HomeLibraryShortcut { Playlists, Artists, Albums, Songs, RecentlyAdded }

@Composable
fun MusicHomeScreen(
    queue: List<Song>,
    records: Collection<ListenRecord>,
    bitmaps: Map<String, Bitmap>,
    scanning: Boolean,
    permissionGranted: Boolean,
    onPlaySong: (Song) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenSettings: () -> Unit,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onResumeSong: (Song, Long) -> Unit = { song, _ -> onPlaySong(song) },
    onShuffleAll: () -> Unit = {},
    onOpenLibraryShortcut: (HomeLibraryShortcut) -> Unit = {},
    onOpenRecent: () -> Unit = {},
    onOpenDiscovery: () -> Unit = {},
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val shelves = remember(queue, records) {
        ListenStats.shelves(records, queue, System.currentTimeMillis())
            .filterNot { it.title == "继续聆听" }
    }
    val continueRecord = remember(records) { ListenStats.continueRecord(records) }
    val continueSong = continueRecord?.let { record -> queue.firstOrNull { it.id == record.songId } }

    MochiLargeTitleScaffold(
        title = "音乐",
        actions = {
            MochiBarIconButton(onClick = onOpenDiscovery) {
                MochiLucideIcon("compass", size = 20.dp, contentDescription = "探索")
            }
            MochiBarIconButton(
                onClick = onOpenSettings,
                modifier = Modifier.mochiNavSource(
                    key = "settings",
                    cornerRadius = 22.dp,
                    color = colors.surfaceContainerHigh,
                ),
            ) {
                MochiLucideIcon("settings", size = 20.dp, contentDescription = "设置")
            }
        },
    ) {
        if (queue.isEmpty()) {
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
                            else -> "还没有可推荐的歌曲"
                        },
                        style = styles.titleMedium,
                    )
                    Text(
                        text = "扫描本机歌曲后，这里会显示最近添加、收藏和继续播放。",
                        style = styles.footnote,
                        color = colors.onSurfaceVariant,
                    )
                    MochiButton(onClick = if (permissionGranted) onRescan else onRequestPermission) {
                        Text(if (permissionGranted) "重新扫描本地音乐" else "允许访问音乐")
                    }
                }
            }
        } else {
            if (continueSong != null && continueRecord != null) {
                val progress = if (continueRecord.durationMs > 0L) {
                    continueRecord.furthestMs.toFloat() / continueRecord.durationMs.toFloat()
                } else {
                    0f
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mochiPressDeform()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onResumeSong(continueSong, continueRecord.furthestMs) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AlbumArtwork(
                        bitmap = bitmaps[continueSong.id],
                        seedColor = Color(continueSong.seedColorArgb),
                        cornerRadius = 18.dp,
                        iconSize = 40.dp,
                        modifier = Modifier.size(96.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("继续播放", style = styles.footnote, color = colors.onSurfaceVariant)
                        Text(
                            continueSong.title,
                            style = styles.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            continueSong.artist,
                            style = styles.body,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "已听到 ${formatTimeMs(continueRecord.furthestMs)} · ${(progress * 100).toInt()}%",
                            style = styles.footnote,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MochiButton(onClick = onShuffleAll) { Text(stringResource(R.string.home_shuffle_all)) }
            }

            MochiListSection(header = "资料库") {
                MochiListRow(title = "播放列表", chevron = true, onClick = { onOpenLibraryShortcut(HomeLibraryShortcut.Playlists) })
                MochiListRow(title = "艺人", chevron = true, onClick = { onOpenLibraryShortcut(HomeLibraryShortcut.Artists) })
                MochiListRow(title = "专辑", chevron = true, onClick = { onOpenLibraryShortcut(HomeLibraryShortcut.Albums) })
                MochiListRow(title = "歌曲", chevron = true, onClick = { onOpenLibraryShortcut(HomeLibraryShortcut.Songs) })
                MochiListRow(title = "最近添加", chevron = true, onClick = onOpenRecent)
            }

            shelves.forEach { shelf ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = shelf.title,
                        style = styles.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    if (shelf.albums.isNotEmpty()) {
                        AlbumShelf(shelf.albums, bitmaps, onOpenAlbum)
                    } else {
                        SongShelf(shelf.title, shelf.songs, bitmaps, onPlaySong)
                    }
                }
            }
        }
        Spacer(Modifier.height(72.dp))
    }
}

@Composable
private fun AlbumShelf(
    albums: List<Album>,
    bitmaps: Map<String, Bitmap>,
    onOpenAlbum: (Album) -> Unit,
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
        items(albums, key = { it.id }) { album ->
            val cover = album.tracks.firstNotNullOfOrNull { bitmaps[it.id] }
            Column(
                modifier = Modifier
                    .width(156.dp)
                    .mochiPressDeform()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onOpenAlbum(album) },
            ) {
                AlbumArtwork(
                    bitmap = cover,
                    seedColor = Color(album.seedColorArgb),
                    cornerRadius = 18.dp,
                    iconSize = 40.dp,
                    modifier = Modifier
                        .size(156.dp)
                        .mochiNavSource("album-${album.id}", cornerRadius = 18.dp, color = colors.surface)
                        .mochiNavSharedElement(
                            key = "album-art-${album.id}",
                            shape = ui.feice.mochi.shape.MochiRoundedRectangle(18.dp),
                        ),
                )
                Spacer(Modifier.height(8.dp))
                Text(album.title, style = styles.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    album.artist,
                    style = styles.footnote,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SongShelf(
    title: String,
    songs: List<Song>,
    bitmaps: Map<String, Bitmap>,
    onPlaySong: (Song) -> Unit,
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
        items(songs, key = { "$title-${it.id}" }) { song ->
            Column(
                modifier = Modifier
                    .width(156.dp)
                    .mochiPressDeform()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onPlaySong(song) },
            ) {
                AlbumArtwork(
                    bitmap = bitmaps[song.id],
                    seedColor = Color(song.seedColorArgb),
                    cornerRadius = 18.dp,
                    iconSize = 40.dp,
                    modifier = Modifier.size(156.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(song.title, style = styles.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    song.artist,
                    style = styles.footnote,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
