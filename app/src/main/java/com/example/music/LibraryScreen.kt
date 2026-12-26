package com.example.music

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun LibraryScreen(currentIndex: Int, onSelect: (Int) -> Unit) {
    MochiLargeTitleScaffold(title = "音乐") {
        MochiListSection(header = "NCS · ${songs.size} 首歌曲") {
            songs.forEachIndexed { index, song ->
                val current = index == currentIndex
                MochiListRow(
                    title = song.title,
                    subtitle = song.artist,
                    selected = current,
                    onClick = { onSelect(index) },
                    leading = {
                        if (current) {
                            MochiLucideIcon("audio-lines", size = 20.dp, contentDescription = "当前歌曲")
                        } else {
                            Text(
                                (index + 1).toString().padStart(2, '0'),
                                style = MochiTheme.textStyles.bodyMedium,
                                color = MochiTheme.colorScheme.outline,
                            )
                        }
                    },
                    trailing = {
                        Text(
                            formatTime(song.durationSeconds),
                            style = MochiTheme.textStyles.bodyMedium,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }
        }
    }
}
