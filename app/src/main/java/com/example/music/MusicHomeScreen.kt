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
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.theme.MochiTheme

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
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val shelves = remember(queue, records) {
        ListenStats.shelves(records, queue, System.currentTimeMillis())
    }

    MochiLargeTitleScaffold(
        title = "音乐",
        actions = {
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
                        text = "扫描本机歌曲后，这里会按收听记录排出继续聆听和常听。",
                        style = styles.footnote,
                        color = colors.onSurfaceVariant,
                    )
                    MochiButton(onClick = if (permissionGranted) onRescan else onRequestPermission) {
                        Text(if (permissionGranted) "重新扫描本地音乐" else "允许访问音乐")
                    }
                }
            }
        } else if (shelves.isEmpty()) {
            MochiListSection(footer = "播放几首歌曲后，推荐会按收听时长和最近播放出现。") {
                Text(
                    text = "先从曲库选一首开始听",
                    style = styles.body,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                )
            }
        } else {
            shelves.forEach { shelf ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = shelf.title,
                        style = styles.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    if (shelf.albums.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                        ) {
                            items(shelf.albums, key = { it.id }) { album ->
                                val cover = album.tracks.firstNotNullOfOrNull { bitmaps[it.id] }
                                Column(
                                    modifier = Modifier
                                        .width(132.dp)
                                        .mochiPressDeform()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) { onOpenAlbum(album) },
                                ) {
                                    AlbumArtwork(
                                        bitmap = cover,
                                        seedColor = Color(album.seedColorArgb),
                                        cornerRadius = 16.dp,
                                        iconSize = 36.dp,
                                        modifier = Modifier.size(132.dp),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = album.title,
                                        style = styles.body,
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
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                        ) {
                            items(shelf.songs, key = { "${shelf.title}-${it.id}" }) { song ->
                                Column(
                                    modifier = Modifier
                                        .width(132.dp)
                                        .mochiPressDeform()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) { onPlaySong(song) },
                                ) {
                                    AlbumArtwork(
                                        bitmap = bitmaps[song.id],
                                        seedColor = Color(song.seedColorArgb),
                                        cornerRadius = 16.dp,
                                        iconSize = 36.dp,
                                        modifier = Modifier.size(132.dp),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = song.title,
                                        style = styles.body,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = song.artist,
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
            }
        }
        Spacer(Modifier.height(72.dp))
    }
}
