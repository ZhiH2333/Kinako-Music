package com.example.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

private val PaletteLabels = persistentListOf("灵动", "鲜明", "克制")
private val DefaultModeLabels = persistentListOf("封面", "彩胶", "歌词")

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
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles

    MochiLargeTitleScaffold(title = "设置") {
        MochiListSection(header = "外观与 M3E") {
            MochiListRow(
                title = "动态封面取色",
                subtitle = "随当前专辑封面主色平滑过渡全局色调",
                trailing = {
                    MochiSwitch(
                        checked = settings.dynamicAlbumColor,
                        onCheckedChange = { onSettingsChange(settings.copy(dynamicAlbumColor = it)) },
                    )
                },
            )
            MochiListRow(
                title = "纯黑深色画布",
                subtitle = "在深色外观下将背景设为纯黑，卡片保留色调分层",
                trailing = {
                    MochiSwitch(
                        checked = settings.pureBlackDark,
                        onCheckedChange = { onSettingsChange(settings.copy(pureBlackDark = it)) },
                    )
                },
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("色彩风格", style = styles.body)
                Text(
                    "切换 M3E 动态取色算法",
                    style = styles.footnote,
                    color = colors.onSurfaceVariant,
                )
                MochiSegmentedControl(
                    selectedIndex = settings.palette.ordinal,
                    onSelect = {
                        onSettingsChange(settings.copy(palette = PaletteChoice.entries[it]))
                    },
                    items = PaletteLabels,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("默认播放视图", style = styles.body)
                Text(
                    "进入全屏播放页时优先显示的视觉模式",
                    style = styles.footnote,
                    color = colors.onSurfaceVariant,
                )
                MochiSegmentedControl(
                    selectedIndex = settings.defaultVisualMode.ordinal,
                    onSelect = {
                        onSettingsChange(settings.copy(defaultVisualMode = PlayerVisualMode.entries[it]))
                    },
                    items = DefaultModeLabels,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        MochiListSection(header = "本地曲库") {
            MochiListRow(
                title = "重新扫描本地音乐",
                subtitle = "读取设备上的音频文件，并更新歌曲、专辑与时长",
                value = if (scanning) "扫描中" else "$totalCount 首",
                loading = scanning,
                onClick = if (scanning) null else onRescanLibrary,
            )
        }

        MochiListSection(header = "自动搜寻与歌词") {
            MochiListRow(
                title = "自动搜寻专辑与封面",
                subtitle = "通过 iTunes 自动补全专辑名、年份与高清封面",
                trailing = {
                    MochiSwitch(
                        checked = settings.autoFetchMetadata,
                        onCheckedChange = { onSettingsChange(settings.copy(autoFetchMetadata = it)) },
                    )
                },
            )
            MochiListRow(
                title = "自动搜寻同步歌词",
                subtitle = "通过 LRCLIB 按歌名和艺人拉取逐行时间戳歌词",
                trailing = {
                    MochiSwitch(
                        checked = settings.autoFetchLyrics,
                        onCheckedChange = { onSettingsChange(settings.copy(autoFetchLyrics = it)) },
                    )
                },
            )
            MochiListRow(
                title = "立即同步全部曲目",
                subtitle = "刷新并缓存曲库全部歌曲的封面与同步歌词",
                value = if (fetchingAll) "进行中" else "$enrichedCount/$totalCount",
                loading = fetchingAll,
                onClick = if (fetchingAll) null else onRefreshAllMetadata,
            )
        }

        MochiListSection(header = "关于") {
            MochiListRow(title = "界面组件", value = "Mochi Compose 0.7.0")
            MochiListRow(title = "歌词数据源", value = "LRCLIB")
            MochiListRow(title = "播放引擎", value = "Media3")
            MochiListRow(title = "曲库来源", value = "本机音频")
            MochiListRow(title = "封面补全", value = "内嵌封面，其次 iTunes")
        }
    }
}
