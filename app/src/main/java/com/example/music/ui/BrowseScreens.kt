package com.example.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.music.ArtistGroup
import com.example.music.FolderGroup
import com.example.music.Song
import com.example.music.analysis.ListenReport
import com.example.music.buildArtists
import com.example.music.buildFolders
import com.example.music.buildGenres
import com.example.music.buildLocalAlbums
import com.example.music.buildYears
import com.example.music.formatTime
import com.example.music.library.SmartPlaylistKind
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun ArtistsScreen(
    songs: List<Song>,
    onOpenArtist: (String) -> Unit,
    onBack: () -> Unit = {},
) {
    val artists = buildArtists(songs)
    MochiCompactTitleScaffold(title = "艺人", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection {
            artists.forEach { artist: ArtistGroup ->
                MochiListRow(
                    title = artist.name,
                    subtitle = "${artist.albumCount} 张专辑 · ${artist.trackCount} 首",
                    onClick = { onOpenArtist(artist.name) },
                )
            }
        }
    }
}

@Composable
fun FoldersScreen(
    songs: List<Song>,
    onOpenFolder: (String) -> Unit,
    onBack: () -> Unit = {},
) {
    val folders = buildFolders(songs)
    MochiCompactTitleScaffold(title = "文件夹", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection {
            folders.forEach { folder: FolderGroup ->
                MochiListRow(
                    title = folder.name,
                    subtitle = folder.path,
                    value = "${folder.trackCount}",
                    onClick = { onOpenFolder(folder.path) },
                )
            }
        }
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<Pair<String, String>>,
    onOpen: (String) -> Unit,
    onOpenSmart: (SmartPlaylistKind) -> Unit,
    onBack: () -> Unit = {},
    onCreate: () -> Unit = {},
    onDelete: (String) -> Unit = {},
    onRename: (String) -> Unit = {},
    onImport: () -> Unit = {},
) {
    MochiCompactTitleScaffold(title = "播放列表", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection(header = "智能列表") {
            SmartPlaylistKind.entries.forEach { kind ->
                MochiListRow(title = kind.title, onClick = { onOpenSmart(kind) })
            }
        }
        MochiListSection(header = "我的列表") {
            MochiListRow(title = "新建播放列表", onClick = onCreate)
            MochiListRow(title = "导入播放列表", onClick = onImport)
            if (playlists.isEmpty()) {
                Text(
                    "还没有自建播放列表",
                    modifier = Modifier.padding(16.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                playlists.forEach { (id, name) ->
                    MochiListRow(
                        title = name,
                        onClick = { onOpen(id) },
                    )
                    MochiListRow(title = "重命名 $name", onClick = { onRename(id) })
                    MochiListRow(title = "删除 $name", onClick = { onDelete(id) })
                }
            }
        }
    }
}

@Composable
fun GenreScreen(
    songs: List<Song>,
    onOpenGenre: (String) -> Unit,
    onBack: () -> Unit,
) {
    val genres = buildGenres(songs)
    MochiCompactTitleScaffold(title = "流派", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection {
            genres.forEach { (name, count) ->
                MochiListRow(title = name, value = "$count", onClick = { onOpenGenre(name) })
            }
        }
    }
}

@Composable
fun YearScreen(
    songs: List<Song>,
    onOpenYear: (String) -> Unit,
    onBack: () -> Unit,
) {
    val years = buildYears(songs)
    MochiCompactTitleScaffold(title = "年份", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection {
            years.forEach { (name, count) ->
                MochiListRow(title = name, value = "$count", onClick = { onOpenYear(name) })
            }
        }
    }
}

@Composable
fun ArtistDetailScreen(
    artist: String,
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onBack: () -> Unit,
) {
    val albums = buildLocalAlbums(songs)
    MochiCompactTitleScaffold(title = artist, navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection {
            MochiListRow(title = "播放全部", onClick = { onPlayAll(songs) })
            MochiListRow(title = "随机播放", onClick = { onShuffle(songs) })
        }
        albums.forEach { album ->
            MochiListSection(header = album.title) {
                album.tracks.forEach { song ->
                    MochiListRow(
                        title = song.title,
                        subtitle = song.artist,
                        value = formatTime(song.durationSeconds),
                        onClick = { onPlay(song) },
                    )
                }
            }
        }
    }
}

@Composable
fun SongCollectionScreen(
    title: String,
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    onBack: () -> Unit,
    onPlayAll: (List<Song>) -> Unit = {},
    onShuffle: (List<Song>) -> Unit = {},
    onRelocate: ((Song) -> Unit)? = null,
) {
    MochiCompactTitleScaffold(title = title, navigationIcon = { MochiBackButton(onClick = onBack) }) {
        if (songs.isNotEmpty()) {
            MochiListSection {
                MochiListRow(title = "播放全部", onClick = { onPlayAll(songs) })
                MochiListRow(title = "随机播放", onClick = { onShuffle(songs) })
            }
        }
        MochiListSection {
            songs.forEach { song ->
                MochiListRow(
                    title = song.title,
                    subtitle = song.artist,
                    value = formatTime(song.durationSeconds),
                    onClick = { onPlay(song) },
                    trailing = if (onRelocate != null) {
                        {
                            Text(
                                "定位",
                                color = MochiTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .clickable { onRelocate(song) },
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
fun StatsScreen(
    report: ListenReport,
    onBack: () -> Unit,
    onExportCsv: () -> Unit = {},
) {
    MochiCompactTitleScaffold(title = "统计", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection(header = "总览") {
            MochiListRow(title = "收听时长", value = formatListen(report.totalListenMs))
            MochiListRow(title = "播放次数", value = "${report.totalPlays}")
            MochiListRow(title = "听过的歌", value = "${report.uniqueSongs}")
            MochiListRow(title = "导出 CSV", onClick = onExportCsv)
        }
        MochiListSection(header = "近 7 日") {
            report.lastSevenDays.forEach { day ->
                MochiListRow(title = day.day, value = formatListen(day.listenMs))
            }
        }
        MochiListSection(header = "常听歌曲") {
            report.topSongs.forEach { row ->
                MochiListRow(title = row.name, value = formatListen(row.listenMs))
            }
        }
        MochiListSection(header = "常听艺人") {
            report.topArtists.forEach { row ->
                MochiListRow(title = row.name, value = formatListen(row.listenMs))
            }
        }
        MochiListSection(header = "常听专辑") {
            report.topAlbums.forEach { row ->
                MochiListRow(title = row.name, value = formatListen(row.listenMs))
            }
        }
    }
}

private fun formatListen(ms: Long): String {
    val minutes = (ms / 60_000L).coerceAtLeast(0L)
    return if (minutes >= 60) "${minutes / 60} 小时 ${minutes % 60} 分" else "$minutes 分钟"
}
