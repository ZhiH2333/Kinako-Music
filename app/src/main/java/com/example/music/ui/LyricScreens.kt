package com.example.music.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.music.lyrics.LyricCandidate
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun LyricCandidateScreen(
    candidates: List<LyricCandidate>,
    searching: Boolean,
    onPick: (LyricCandidate) -> Unit,
    onBack: () -> Unit,
) {
    MochiCompactTitleScaffold(title = "挑选歌词", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection(footer = if (searching) "正在搜索可用歌词" else "选中后会保存为这首歌的歌词。") {
            if (candidates.isEmpty()) {
                MochiListRow(title = if (searching) "搜寻中" else "没有找到候选歌词", loading = searching)
            } else {
                candidates.forEach { candidate ->
                    MochiListRow(
                        title = candidate.title,
                        subtitle = "${candidate.artist} · ${candidate.source.label}",
                        value = if (candidate.synced) "同步" else "文本",
                        onClick = { onPick(candidate) },
                    )
                }
            }
        }
    }
}

@Composable
fun LyricEditorScreen(
    initialText: String,
    offsetMs: Long,
    onSave: (String, Long) -> Unit,
    onBack: () -> Unit,
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    var offset by remember(offsetMs) { mutableLongStateOf(offsetMs) }
    MochiCompactTitleScaffold(title = "编辑歌词", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection(header = "单曲偏移", footer = "正值延后，负值提前。会叠在全局偏移上。") {
            MochiListSliderRow(
                value = ((offset + 2_000L) / 4_000f).coerceIn(0f, 1f),
                onValueChange = { offset = (it * 4_000f).toLong() - 2_000L },
                title = "偏移",
                valueText = "$offset ms",
            )
        }
        MochiTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .padding(top = 12.dp),
            placeholder = "粘贴或修改 LRC / 文本歌词",
        )
        MochiButton(
            onClick = { onSave(text, offset) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        ) { Text("保存歌词") }
        Text(
            text = "保存后立即用于当前播放。",
            style = MochiTheme.textStyles.footnote,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
