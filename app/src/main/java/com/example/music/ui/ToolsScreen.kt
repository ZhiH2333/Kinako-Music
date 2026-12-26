package com.example.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.music.Song
import com.example.music.tools.FileTools
import java.io.File
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun ToolsScreen(
    songs: List<Song>,
    musicRoot: File,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    var pending by remember { mutableStateOf<String?>(null) }
    val preview = remember(songs, musicRoot, pending) {
        if (pending == "organize") FileTools.previewOrganize(musicRoot, songs).take(8) else emptyList()
    }
    MochiCompactTitleScaffold(title = "文件工具", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection(footer = "整理根目录：${musicRoot.absolutePath}") {
            MochiListRow(
                title = "按艺人/专辑整理目录",
                subtitle = "艺术家/专辑/曲目号 - 标题，执行前需确认",
                onClick = { pending = "organize" },
            )
            MochiListRow(
                title = "批量重命名",
                subtitle = "模板 {track} - {title}",
                onClick = { pending = "rename" },
            )
            MochiListRow(
                title = "删除重复文件",
                subtitle = "仅删除可写路径上的重复副本，需确认",
                onClick = { pending = "dupes" },
            )
            MochiListRow(
                title = "导出文件列表",
                onClick = {
                    musicRoot.resolve("file-list.txt").writeText(FileTools.exportFileList(songs))
                    onMessage("已导出 file-list.txt")
                },
            )
        }
        pending?.let { action ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("确认执行这项操作？会改动本地文件。", color = MochiTheme.colorScheme.onSurface)
                preview.forEach { (song, dest) ->
                    Text("${song.title} → ${dest.path}", color = MochiTheme.colorScheme.onSurfaceVariant)
                }
                MochiButton(onClick = {
                    val count = when (action) {
                        "organize" -> FileTools.organize(musicRoot, songs)
                        "rename" -> FileTools.batchRename(songs, "{track} - {title}")
                        else -> {
                            val extras = songs.groupBy { "${it.title}|${it.artist}|${it.durationSeconds}|${it.sizeBytes}" }
                                .values.filter { it.size > 1 }.flatMap { it.drop(1) }
                            FileTools.deleteFiles(extras)
                        }
                    }
                    onMessage("已处理 $count 个文件")
                    pending = null
                }) { Text("确认") }
                MochiButton(onClick = { pending = null }) { Text("取消") }
            }
        }
    }
}
