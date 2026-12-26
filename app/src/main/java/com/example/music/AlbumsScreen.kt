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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

private val SuggestedAlbumQueries = listOf("NCS", "Cartoon", "Janji", "Egzod", "Sub Urban")
private val SuggestedNcsQueries = listOf("NCS", "Cartoon", "Elektronomia", "Lost Sky", "Jim Yosef", "Tobu", "Warriyo")

@Composable
fun AlbumsScreen(
    queue: List<Song>,
    enrichments: Map<String, SongEnrichment>,
    bitmaps: Map<String, Bitmap>,
    searchQuery: String,
    onlineAlbums: List<Album>,
    searchingAlbums: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenNcsDownload: (String) -> Unit,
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
    val localAlbums = remember(enrichedSongs) { buildLocalAlbums(enrichedSongs) }

    MochiLargeTitleScaffold(
        title = "专辑",
        searchBar = {
            MochiSearchBar(
                query = searchQuery,
                onQueryChange = onQueryChange,
                placeholder = "在线搜寻专辑或艺人，如 NCS、Janji",
                onSearch = { onSubmitSearch(searchQuery) },
            )
        },
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                MochiChip(
                    label = "下载更多 NCS",
                    selected = false,
                    onClick = { onOpenNcsDownload(searchQuery) },
                )
            }
            items(SuggestedAlbumQueries) { keyword ->
                MochiChip(
                    label = keyword,
                    selected = searchQuery.equals(keyword, ignoreCase = true),
                    onClick = {
                        onQueryChange(keyword)
                        onSubmitSearch(keyword)
                    },
                )
            }
        }

        if (searchingAlbums) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MochiWavyProgressBar(progress = null, modifier = Modifier.width(84.dp))
                Text(
                    text = "正在搜寻在线专辑与封面",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (onlineAlbums.isNotEmpty()) {
            AlbumGridSection(
                header = "在线搜寻结果",
                albums = onlineAlbums,
                bitmaps = bitmaps,
                onOpenAlbum = onOpenAlbum,
            )
        }

        AlbumGridSection(
            header = "当前曲库专辑",
            albums = localAlbums,
            bitmaps = bitmaps,
            onOpenAlbum = onOpenAlbum,
        )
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
    onLoadAlbumTracks: suspend (Album) -> List<Song>,
    onPlayTrack: (Song, List<Song>) -> Unit,
) {
    var tracks by remember(album?.id) { mutableStateOf(album?.tracks.orEmpty()) }
    var loadingTracks by remember(album?.id) { mutableStateOf(false) }

    LaunchedEffect(album?.id) {
        val current = album ?: return@LaunchedEffect
        if (current.tracks.isEmpty()) {
            loadingTracks = true
            tracks = onLoadAlbumTracks(current)
            loadingTracks = false
        } else {
            tracks = current.tracks
        }
    }

    MochiSheet(state = state) {
        val current = album ?: return@MochiSheet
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
                if (loadingTracks) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MochiWavyProgressBar(progress = null, modifier = Modifier.width(84.dp))
                        Text("正在获取专辑曲目列表", style = styles.footnote, color = colors.onSurfaceVariant)
                    }
                } else if (tracks.isEmpty()) {
                    Text(
                        text = "未获取到在线曲目，请检查网络连接后重试",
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

@Composable
fun NcsDownloadSheet(
    state: MochiSheetState,
    query: String,
    results: List<Song>,
    searching: Boolean,
    downloadingIds: Set<String>,
    existingIds: Set<String>,
    existingKeys: Set<String>,
    bitmaps: Map<String, Bitmap>,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onDownloadAndPlay: (Song) -> Unit,
    onDownloadBatch: (List<Song>) -> Unit,
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    MochiSheet(state = state) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "下载更多 NCS",
                    style = styles.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp,
                    ),
                )
                Text(
                    text = "搜寻并下载高清封面与 LRCLIB 同步歌词到本地",
                    style = styles.footnote,
                    color = colors.onSurfaceVariant,
                )
            }

            MochiSearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "输入 NCS 歌名或艺人，如 Cartoon、Tobu",
                onSearch = { onSearch(query) },
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SuggestedNcsQueries) { tag ->
                    MochiChip(
                        label = tag,
                        selected = query.equals(tag, ignoreCase = true),
                        onClick = {
                            onQueryChange(tag)
                            onSearch(tag)
                        },
                    )
                }
            }

            if (searching) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MochiWavyProgressBar(progress = null, modifier = Modifier.width(72.dp))
                    Text("正在搜寻 NCS 曲目", style = styles.footnote, color = colors.onSurfaceVariant)
                }
            }

            val downloadable = remember(results, existingIds, existingKeys) {
                results.filter {
                    it.id !in existingIds &&
                        "${it.title.lowercase()}|${it.primaryArtist.lowercase()}" !in existingKeys
                }.take(6)
            }
            if (downloadable.isNotEmpty() && !searching) {
                MochiButton(
                    onClick = { onDownloadBatch(downloadable) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("一键下载前 ${downloadable.size} 首到本地曲库")
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (results.isEmpty() && !searching) {
                    item {
                        Text(
                            text = "点选上方艺人标签，或输入歌名即可实时下载入库",
                            style = styles.footnote,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                        )
                    }
                } else {
                    item {
                        MochiListSection {
                            results.forEach { song ->
                                val alreadyIn = song.id in existingIds ||
                                    "${song.title.lowercase()}|${song.primaryArtist.lowercase()}" in existingKeys
                                val busy = song.id in downloadingIds
                                MochiListRow(
                                    title = song.title,
                                    subtitle = "${song.artist}  ${song.album}",
                                    loading = busy,
                                    onClick = {
                                        onDownloadAndPlay(song)
                                        state.hide()
                                    },
                                    leadingStyle = MochiListLeadingStyle.Tile,
                                    leadingSize = 44.dp,
                                    leading = {
                                        AlbumArtwork(
                                            bitmap = bitmaps[song.id] ?: song.artworkUrl?.let { bitmaps[it] },
                                            seedColor = Color(song.seedColorArgb),
                                            cornerRadius = 9.dp,
                                            iconSize = 18.dp,
                                            modifier = Modifier.size(44.dp),
                                        )
                                    },
                                    trailing = if (!busy) {
                                        {
                                            Box(
                                                modifier = Modifier
                                                    .clip(MochiCapsule)
                                                    .background(
                                                        if (alreadyIn) colors.surfaceContainerHighest
                                                        else colors.primaryContainer,
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = if (alreadyIn) "播放" else "下载",
                                                    style = styles.labelSmall.copy(
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                    color = if (alreadyIn) colors.onSurfaceVariant else colors.onPrimaryContainer,
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
