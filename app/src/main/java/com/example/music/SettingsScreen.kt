package com.example.music

import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold

private val PaletteLabels = persistentListOf("灵动", "鲜明", "克制")
private val DefaultModeLabels = persistentListOf("封面", "歌词")

@Composable
fun SettingsScreen(
    settings: AppSettings,
    enrichedCount: Int,
    totalCount: Int,
    fetchingAll: Boolean,
    scanning: Boolean,
    onSettingsChange: (AppSettings) -> Unit,
    onRefreshAllMetadata: () -> Unit,
    onRescanLibrary: () -> Unit,
    onBack: () -> Unit,
) {
    MochiCompactTitleScaffold(
        title = "设置",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiListSection(
            header = "外观",
            footer = "封面取色会跟着当前歌曲变化。玻璃材质在较旧的系统上会退回毛玻璃或实色。",
        ) {
            MochiListRow(
                title = "动态封面取色",
                trailing = {
                    MochiSwitch(
                        checked = settings.dynamicAlbumColor,
                        onCheckedChange = { onSettingsChange(settings.copy(dynamicAlbumColor = it)) },
                    )
                },
            )
            MochiListRow(
                title = "纯黑背景",
                trailing = {
                    MochiSwitch(
                        checked = settings.pureBlackDark,
                        onCheckedChange = { onSettingsChange(settings.copy(pureBlackDark = it)) },
                    )
                },
            )
            MochiListRow(
                title = "玻璃材质",
                trailing = {
                    MochiSwitch(
                        checked = settings.glassMaterials,
                        onCheckedChange = { onSettingsChange(settings.copy(glassMaterials = it)) },
                    )
                },
            )
            MochiListPickerRow(
                title = "色彩风格",
                options = PaletteLabels,
                selectedIndex = settings.palette.ordinal,
                onSelect = { onSettingsChange(settings.copy(palette = PaletteChoice.entries[it])) },
            )
            MochiListPickerRow(
                title = "默认播放视图",
                options = DefaultModeLabels,
                selectedIndex = settings.defaultVisualMode.ordinal.coerceIn(0, DefaultModeLabels.lastIndex),
                onSelect = { onSettingsChange(settings.copy(defaultVisualMode = PlayerVisualMode.entries[it])) },
            )
        }

        MochiListSection(header = "曲库", footer = "重新读取设备上的音频文件。") {
            MochiListRow(
                title = "重新扫描",
                value = if (scanning) "扫描中" else "$totalCount 首",
                loading = scanning,
                onClick = if (scanning) null else onRescanLibrary,
            )
        }

        MochiListSection(
            header = "歌词与封面",
            footer = "歌词按本地文件、LRCLIB、QQ 音乐、网易云的顺序查找，只用于本机播放。",
        ) {
            MochiListRow(
                title = "自动补全封面",
                trailing = {
                    MochiSwitch(
                        checked = settings.autoFetchMetadata,
                        onCheckedChange = { onSettingsChange(settings.copy(autoFetchMetadata = it)) },
                    )
                },
            )
            MochiListRow(
                title = "自动搜寻歌词",
                trailing = {
                    MochiSwitch(
                        checked = settings.autoFetchLyrics,
                        onCheckedChange = { onSettingsChange(settings.copy(autoFetchLyrics = it)) },
                    )
                },
            )
            MochiListRow(
                title = "同步全部曲目",
                value = if (fetchingAll) "进行中" else "$enrichedCount/$totalCount",
                loading = fetchingAll,
                onClick = if (fetchingAll) null else onRefreshAllMetadata,
            )
        }

        MochiListSection(header = "关于") {
            MochiListRow(title = "界面组件", value = "Mochi Compose 0.7.0")
            MochiListRow(title = "歌词来源", value = "本地、LRCLIB、QQ、网易云")
            MochiListRow(title = "播放引擎", value = "Media3")
        }
    }
}
