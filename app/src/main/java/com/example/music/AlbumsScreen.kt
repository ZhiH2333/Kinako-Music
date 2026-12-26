package com.example.music

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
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

    MochiLargeTitleScaffold(
        title = "专辑",
        searchBar = {
            MochiSearchBar(
                query = searchQuery,
                onQueryChange = onQueryChange,
                placeholder = "搜索本机专辑或艺人",
                onSearch = {},
            )
        },
    ) {
        if (localAlbums.isEmpty()) {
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
                        style = styles.titleMedium.copy(fontWeight = FontWeight.Bold),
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
        } else {
            AlbumGridSection(
                header = "本地专辑",
                albums = localAlbums,
                bitmaps = bitmaps,
                onOpenAlbum = onOpenAlbum,
            )
        }
    }
}

@Composable
private fun AlbumGridSection(
    header: String,
    albums: List<Album>,
    bitmaps: Map<String, Bitmap>,
    onOpenAlbum: (Album) -> Unit,
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EditorialSectionHeader(
            title = header,
            trailing = "${albums.size} 张专辑",
        )
        albums.chunked(2).forEach { pair ->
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
                            .clip(MochiRoundedRectangle(20.dp))
                            .clickable { onOpenAlbum(album) }
                            .padding(bottom = 4.dp),
                    ) {
                        AlbumArtwork(
                            bitmap = bmp,
                            seedColor = Color(album.seedColorArgb),
                            cornerRadius = 20.dp,
                            iconSize = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = album.title,
                            style = styles.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = album.artist,
                            style = styles.footnote.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (album.year.isNotBlank()) {
                            Text(
                                text = album.year,
                                style = styles.footnote.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colors.outline,
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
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
) {
    MochiSheet(state = state) {
        val current = album ?: return@MochiSheet
        val tracks = current.tracks
        val bmp = current.tracks.firstNotNullOfOrNull { bitmaps[it.id] }
            ?: current.artworkUrl?.let { bitmaps[it] }
        val colors = MochiTheme.colorScheme
        val styles = MochiTheme.textStyles

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                        cornerRadius = 20.dp,
                        iconSize = 44.dp,
                        modifier = Modifier.size(116.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = current.title,
                            style = styles.titleLarge.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.4).sp,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = current.artist,
                            style = styles.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
                        Text("播放此专辑")
                    }
                }
            }

            item {
                if (tracks.isEmpty()) {
                    Text(
                        text = "这张专辑里还没有曲目",
                        style = styles.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    MochiListSection(header = "曲目列表") {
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
                                        text = (idx + 1).toString().padStart(2, '0'),
                                        style = styles.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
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
