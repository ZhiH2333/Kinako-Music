package com.example.music.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.music.AlbumArtwork
import com.example.music.Song
import com.example.music.formatTime
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.MochiListTextFieldRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun SongDetailScreen(
    song: Song,
    bitmap: Bitmap?,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onSaveTags: (Song) -> Unit,
    onPickCover: () -> Unit,
    onRelocate: (() -> Unit)? = null,
    onLookupMusicBrainz: (() -> Unit)? = null,
    musicBrainzSummary: String? = null,
) {
    var editing by remember(song.id) { mutableStateOf(false) }
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }
    var albumArtist by remember(song.id) { mutableStateOf(song.albumArtist) }
    var trackNumber by remember(song.id) { mutableStateOf(song.trackNumber.takeIf { it > 0 }?.toString().orEmpty()) }
    var year by remember(song.id) { mutableStateOf(song.year) }
    var genre by remember(song.id) { mutableStateOf(song.genre) }
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    MochiCompactTitleScaffold(
        title = if (editing) "编辑标签" else "歌曲信息",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AlbumArtwork(
                bitmap = bitmap,
                seedColor = Color(song.seedColorArgb),
                cornerRadius = 16.dp,
                iconSize = 32.dp,
                modifier = Modifier.size(88.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(song.title, style = styles.titleMedium)
                Text(song.artist, style = styles.body, color = colors.onSurfaceVariant)
                Text(song.album, style = styles.footnote, color = colors.onSurfaceVariant)
            }
        }
        if (editing) {
            MochiListSection(header = "标签") {
                MochiListTextFieldRow(value = title, onValueChange = { title = it }, label = "标题")
                MochiListTextFieldRow(value = artist, onValueChange = { artist = it }, label = "艺人")
                MochiListTextFieldRow(value = album, onValueChange = { album = it }, label = "专辑")
                MochiListTextFieldRow(value = albumArtist, onValueChange = { albumArtist = it }, label = "专辑艺人")
                MochiListTextFieldRow(value = trackNumber, onValueChange = { trackNumber = it }, label = "曲序")
                MochiListTextFieldRow(value = year, onValueChange = { year = it }, label = "年份")
                MochiListTextFieldRow(value = genre, onValueChange = { genre = it }, label = "流派")
            }
            MochiButton(
                onClick = {
                    onSaveTags(
                        song.copy(
                            title = title.trim().ifBlank { song.title },
                            artist = artist.trim().ifBlank { song.artist },
                            album = album.trim().ifBlank { song.album },
                            albumArtist = albumArtist.trim(),
                            trackNumber = trackNumber.toIntOrNull() ?: 0,
                            year = year.trim(),
                            genre = genre.trim(),
                        ),
                    )
                    editing = false
                },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) { Text("保存标签") }
        } else {
            MochiListSection(header = "文件") {
                MochiListRow(title = "格式", value = song.formatLabel)
                MochiListRow(title = "时长", value = formatTime(song.durationSeconds))
                MochiListRow(title = "码率", value = if (song.bitrate > 0) "${song.bitrate} kbps" else "未知")
                MochiListRow(title = "采样率", value = if (song.sampleRate > 0) "${song.sampleRate} Hz" else "未知")
                MochiListRow(title = "位深", value = if (song.bitDepth > 0) "${song.bitDepth} bit" else "未知")
                MochiListRow(title = "路径", subtitle = song.path.ifBlank { song.mediaUri })
            }
            MochiListSection(header = "播放") {
                MochiListRow(title = "播放次数", value = "${song.playCount}")
                MochiListRow(title = "评分", value = if (song.rating > 0) "${song.rating} 星" else "未评分")
                MochiListRow(
                    title = "ReplayGain",
                    value = song.replayGainTrack?.let { "%.1f dB".format(it) }
                        ?: song.replayGainAlbum?.let { "%.1f dB".format(it) }
                        ?: "无",
                )
            }
            MochiListSection {
                MochiListRow(title = "播放", onClick = onPlay)
                MochiListRow(title = "编辑标签", chevron = true, onClick = { editing = true })
                MochiListRow(title = "更换封面", onClick = onPickCover)
                if (onLookupMusicBrainz != null) {
                    MochiListRow(
                        title = "MusicBrainz 候选",
                        subtitle = musicBrainzSummary ?: "查询后显示候选与字段差异，确认后才写入曲库",
                        onClick = onLookupMusicBrainz,
                    )
                }
                if (onRelocate != null) {
                    MochiListRow(title = "重新定位文件", onClick = onRelocate)
                }
            }
        }
    }
}
