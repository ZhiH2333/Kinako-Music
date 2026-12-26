package com.example.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

@Composable
fun PlayerScreen(
    state: PlayerState,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
) {
    val song = state.song
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    MochiCompactTitleScaffold(title = "播放") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .fillMaxWidth(0.9f)
                    .aspectRatio(1f)
                    .background(colors.surfaceContainer, MochiRoundedRectangle(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon("disc-3", size = 84.dp, tint = colors.outline)
            }
            Text(song.title, modifier = Modifier.padding(top = 28.dp), style = styles.headlineMedium)
            Text(song.artist, modifier = Modifier.padding(top = 6.dp), color = colors.onSurfaceVariant)

            MochiSlider(
                value = state.progress,
                onValueChange = onSeek,
                gel = 0f,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp)
                    .semantics { contentDescription = "播放进度" },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime((song.durationSeconds * state.progress).toInt()), style = styles.footnote)
                Text(formatTime(song.durationSeconds), style = styles.footnote)
            }

            Row(
                modifier = Modifier.padding(top = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MochiIconButton(onClick = onPrevious) {
                    MochiLucideIcon("skip-back", contentDescription = "上一首")
                }
                MochiIconButton(onClick = onToggle, style = MochiButtonStyle.Filled, size = 64.dp) {
                    MochiLucideIcon(
                        name = if (state.isPlaying) "pause" else "play",
                        style = MochiIconStyle.Filled,
                        size = 28.dp,
                        contentDescription = if (state.isPlaying) "暂停" else "播放歌曲",
                    )
                }
                MochiIconButton(onClick = onNext) {
                    MochiLucideIcon("skip-forward", contentDescription = "下一首")
                }
            }
        }
    }
}
