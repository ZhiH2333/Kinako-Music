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
import com.example.music.library.DuplicateGuard
import com.example.music.tools.FileTools
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun ToolsScreen(
    songs: List<Song>,
    musicRoot: java.io.File,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    onHideFromLibrary: (List<Song>) -> Unit = {},
) {
    var pending by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val organizePlan = remember(songs, musicRoot, pending) {
        if (pending == "organize") FileTools.planOrganize(musicRoot, songs) else null
    }
    val renamePlan = remember(songs, pending) {
        if (pending == "rename") FileTools.planRename(songs, "{track} - {title}") else null
    }
    val duplicatePlans = remember(songs, pending) {
        if (pending == "dupes") DuplicateGuard.plan(songs) else emptyList()
    }
    MochiCompactTitleScaffold(title = "文件工具", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        MochiListSection(footer = "整理根目录：${musicRoot.absolutePath}。删除原始文件已停用，无法安全恢复时只从曲库隐藏。") {
            MochiListRow(
                title = "按艺人/专辑整理目录",
                subtitle = "先预检冲突，默认不执行",
                onClick = { pending = "organize"; selected = emptySet() },
            )
            MochiListRow(
                title = "批量重命名",
                subtitle = "模板 {track} - {title}，冲突项会跳过",
                onClick = { pending = "rename"; selected = emptySet() },
            )
            MochiListRow(
                title = "核对疑似重复",
                subtitle = "先按标签分组，再比对文件内容。默认零勾选。",
                onClick = { pending = "dupes"; selected = emptySet() },
            )
        }
        pending?.let { action ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (action) {
                    "dupes" -> {
                        Text("保留与处理清单。未勾选的文件不会改动。", color = MochiTheme.colorScheme.onSurface)
                        if (duplicatePlans.isEmpty()) {
                            Text("没有通过内容校验的重复文件。同大小不同内容不会列入。", color = MochiTheme.colorScheme.onSurfaceVariant)
                        }
                        duplicatePlans.forEach { plan ->
                            MochiListSection(header = "保留：${plan.keep.song.title}") {
                                MochiListRow(title = plan.keep.song.title, subtitle = plan.keep.song.path, value = "保留")
                                plan.extras.forEach { extra ->
                                    MochiListRow(
                                        title = extra.song.title,
                                        subtitle = extra.song.path,
                                        trailing = {
                                            MochiSwitch(
                                                checked = extra.song.id in selected,
                                                onCheckedChange = { checked ->
                                                    selected = if (checked) selected + extra.song.id else selected - extra.song.id
                                                },
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        MochiButton(onClick = {
                            val hide = duplicatePlans.flatMap { it.extras }.map { it.song }.filter { it.id in selected }
                            onHideFromLibrary(hide)
                            onMessage(if (hide.isEmpty()) "未选择任何文件" else "已从曲库隐藏 ${hide.size} 首，原始文件未删除")
                            pending = null
                        }) { Text("隐藏所选") }
                    }
                    else -> {
                        val plan = if (action == "organize") organizePlan else renamePlan
                        Text("将处理 ${plan?.items?.size ?: 0} 项，冲突 ${plan?.conflicts?.size ?: 0} 项。", color = MochiTheme.colorScheme.onSurface)
                        plan?.items?.forEach { item ->
                            Text("${item.source} → ${item.dest}", color = MochiTheme.colorScheme.onSurfaceVariant)
                        }
                        plan?.conflicts?.forEach { item ->
                            Text("跳过 ${item.source}：${item.conflict}", color = MochiTheme.colorScheme.onSurfaceVariant)
                        }
                        MochiButton(onClick = {
                            val result = FileTools.executePlan(plan ?: return@MochiButton)
                            onMessage("成功 ${result.succeeded.size}，跳过 ${result.skipped.size}，失败 ${result.failed.size}")
                            pending = null
                        }) { Text("确认执行可移动项") }
                    }
                }
                MochiButton(onClick = { pending = null }) { Text("取消") }
            }
        }
    }
}
