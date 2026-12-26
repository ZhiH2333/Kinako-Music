package com.example.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.music.ArtistGroup
import com.example.music.FolderGroup
import com.example.music.Song
import com.example.music.buildArtists
import com.example.music.buildFolders
import com.example.music.formatTime
import com.example.music.library.SmartPlaylistKind
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun ArtistsScreen(
    songs: List<Song>,
    onOpenArtist: (String) -> Unit,
) {
    val artists = buildArtists(songs)
    MochiLargeTitleScaffold(title = "艺人") {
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
) {
    val folders = buildFolders(songs)
    MochiLargeTitleScaffold(title = "文件夹") {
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
) {
    MochiLargeTitleScaffold(title = "播放列表") {
        MochiListSection(header = "智能列表") {
            SmartPlaylistKind.entries.forEach { kind ->
                MochiListRow(title = kind.title, onClick = { onOpenSmart(kind) })
            }
        }
        MochiListSection(header = "我的列表") {
            if (playlists.isEmpty()) {
                Text(
                    "还没有自建播放列表",
                    modifier = Modifier.padding(16.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                playlists.forEach { (id, name) ->
                    MochiListRow(title = name, onClick = { onOpen(id) })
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
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = "返回",
            modifier = Modifier
                .clickable(onClick = onBack)
                .padding(16.dp),
            color = MochiTheme.colorScheme.primary,
        )
        MochiLargeTitleScaffold(title = title) {
            MochiListSection {
                songs.forEach { song ->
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
fun StatsScreen(report: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("返回", modifier = Modifier.clickable(onClick = onBack), color = MochiTheme.colorScheme.primary)
        MochiLargeTitleScaffold(title = "统计") {
            Text(report, modifier = Modifier.padding(16.dp))
        }
    }
}
