package com.example.music

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiLazySheetScaffold
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.navigation.mochiNavSharedElement
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.theme.MochiTheme

@Composable
fun AlbumsScreen(
    queue: List<Song>,
    enrichments: Map<String, SongEnrichment>,
    bitmaps: Map<String, Bitmap>,
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    onOpenAlbum: (Album) -> Unit,
) {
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
    val localAlbums = remember(enrichedSongs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        buildLocalAlbums(enrichedSongs).filter { album ->
            q.isEmpty() ||
                album.title.lowercase().contains(q) ||
                album.artist.lowercase().contains(q)
        }
    }
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    MochiLazyLargeTitleScaffold(
        title = "专辑",
        searchBar = {
            MochiSearchBar(
                query = searchQuery,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.albums_search),
            )
        },
    ) {
        if (localAlbums.isEmpty()) {
            item {
                MochiListSection {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (queue.isEmpty()) "还没有本地专辑" else "没有匹配的专辑",
                            style = styles.titleMedium,
                        )
                        Text(
                            text = if (queue.isEmpty()) {
                                "扫描到本机歌曲后，这里会按专辑归类。"
                            } else {
                                "换一个专辑名或艺人名再试。"
                            },
                            style = styles.footnote,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            localAlbums.chunked(2).forEach { pair ->
                item(key = pair.joinToString { it.id }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { album ->
                            val bmp = album.tracks.firstNotNullOfOrNull { bitmaps[it.id] }
                                ?: album.artworkUrl?.let { bitmaps[it] }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .mochiPressDeform()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { onOpenAlbum(album) },
                            ) {
                                AlbumArtwork(
                                    bitmap = bmp,
                                    seedColor = Color(album.seedColorArgb),
                                    cornerRadius = 18.dp,
                                    iconSize = 40.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .mochiNavSource("album-${album.id}", cornerRadius = 18.dp, color = colors.surface)
                                        .mochiNavSharedElement(
                                            key = "album-art-${album.id}",
                                            shape = ui.feice.mochi.shape.MochiRoundedRectangle(18.dp),
                                        ),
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
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun AlbumDetailScreen(
    album: Album,
    bitmaps: Map<String, Bitmap>,
    onPlayTrack: (Song, List<Song>) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onBack: () -> Unit,
) {
    val tracks = album.tracks
    val bmp = tracks.firstNotNullOfOrNull { bitmaps[it.id] } ?: album.artworkUrl?.let { bitmaps[it] }
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    ui.feice.mochi.navigation.MochiCompactTitleScaffold(
        title = album.title,
        navigationIcon = { ui.feice.mochi.navigation.MochiBackButton(onClick = onBack) },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AlbumArtwork(
                bitmap = bmp,
                seedColor = Color(album.seedColorArgb),
                cornerRadius = 16.dp,
                iconSize = 56.dp,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f)
                    .mochiNavSharedElement(
                        key = "album-art-${album.id}",
                        shape = ui.feice.mochi.shape.MochiRoundedRectangle(16.dp),
                    ),
            )
            Text(album.artist, style = styles.titleMedium, color = colors.onSurfaceVariant)
            if (album.year.isNotBlank() || album.genre.isNotBlank()) {
                Text(
                    listOf(album.genre, album.year).filter { it.isNotBlank() }.joinToString(" · "),
                    style = styles.footnote,
                    color = colors.outline,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MochiButton(onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } }) {
                    Text("播放")
                }
                MochiButton(onClick = { onShuffle(tracks) }) {
                    Text("随机播放")
                }
            }
        }
        MochiListSection(header = "曲目") {
            tracks.forEachIndexed { idx, track ->
                MochiListRow(
                    title = track.title,
                    subtitle = track.artist,
                    value = formatTime(track.durationSeconds),
                    onClick = { onPlayTrack(track, tracks) },
                    leading = {
                        Text((idx + 1).toString(), style = styles.footnote, color = colors.outline)
                    },
                )
            }
        }
    }
}

@Composable
fun AlbumDetailSheet(
    state: MochiSheetState,
    album: Album?,
    bitmaps: Map<String, Bitmap>,
    onPlayTrack: (Song, List<Song>) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
) {
    MochiSheet(state = state) {
        val current = album ?: return@MochiSheet
        val tracks = current.tracks
        val bmp = current.tracks.firstNotNullOfOrNull { bitmaps[it.id] }
            ?: current.artworkUrl?.let { bitmaps[it] }
        val colors = MochiTheme.colorScheme
        val styles = MochiTheme.textStyles

        MochiLazySheetScaffold(
            header = {
                MochiSheetHeader(
                    title = current.title,
                    actions = {
                        MochiIconButton(onClick = { state.hide() }, size = 44.dp) {
                            MochiLucideIcon("x", size = 18.dp, contentDescription = "关闭专辑")
                        }
                    },
                )
            },
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AlbumArtwork(
                        bitmap = bmp,
                        seedColor = Color(current.seedColorArgb),
                        cornerRadius = 16.dp,
                        iconSize = 36.dp,
                        modifier = Modifier.size(96.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = current.artist,
                            style = styles.body,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (current.year.isNotBlank() || current.genre.isNotBlank()) {
                            Text(
                                text = listOf(current.genre, current.year).filter { it.isNotBlank() }.joinToString(" "),
                                style = styles.footnote,
                                color = colors.outline,
                            )
                        }
                    }
                }
            }
            if (tracks.isNotEmpty()) {
                item {
                    MochiButton(
                        onClick = {
                            onPlayTrack(tracks.first(), tracks)
                            state.hide()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("播放全部")
                    }
                    MochiButton(
                        onClick = {
                            onShuffle(tracks)
                            state.hide()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("随机播放")
                    }
                }
            }
            item {
                if (tracks.isEmpty()) {
                    Text(
                        text = "这张专辑里还没有曲目",
                        style = styles.body,
                        color = colors.onSurfaceVariant,
                    )
                } else {
                    MochiListSection(header = "曲目") {
                        tracks.forEachIndexed { idx, track ->
                            MochiListRow(
                                title = track.title,
                                subtitle = track.artist,
                                value = formatTime(track.durationSeconds),
                                onClick = {
                                    onPlayTrack(track, tracks)
                                    state.hide()
                                },
                                leading = {
                                    Text(
                                        text = (idx + 1).toString(),
                                        style = styles.footnote,
                                        color = colors.outline,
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
