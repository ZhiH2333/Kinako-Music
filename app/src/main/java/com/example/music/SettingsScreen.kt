package com.example.music

import androidx.compose.runtime.Composable
import com.example.music.audio.AudioPathInfo
import com.example.music.audio.OutputDevice
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold

private val PaletteLabels = persistentListOf("灵动", "鲜明", "克制")
private val DefaultModeLabels = persistentListOf("封面", "歌词")
private val ThemeLabels = persistentListOf("深色", "浅色", "跟随系统")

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
    outputs: List<OutputDevice> = emptyList(),
    audioPath: AudioPathInfo? = null,
    missingCount: Int = 0,
    duplicateCount: Int = 0,
    onAddFolder: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenTools: () -> Unit = {},
    onOpenBrowse: () -> Unit = {},
    onTogglePin: () -> Unit = {},
    onScanDlna: () -> Unit = {},
    onAddNas: () -> Unit = {},
    onBackup: () -> Unit = {},
    onRestore: () -> Unit = {},
    onSleep: (Int) -> Unit = {},
    onScheduleAlarm: () -> Unit = {},
) {
    MochiCompactTitleScaffold(
        title = "设置",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiListSection(
            header = "外观",
            footer = "封面取色会跟着当前歌曲变化。玻璃材质在较旧的系统上会退回毛玻璃或实色。",
        ) {
            MochiListPickerRow(
                title = "主题",
                options = ThemeLabels,
                selectedIndex = settings.themeMode.ordinal,
                onSelect = { onSettingsChange(settings.copy(themeMode = ThemeMode.entries[it])) },
            )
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

        MochiListSection(header = "曲库", footer = "重新读取设备上的音频文件，扫描在后台进行。") {
            MochiListRow(
                title = "重新扫描",
                value = if (scanning) "扫描中" else "$totalCount 首",
                loading = scanning,
                onClick = if (scanning) null else onRescanLibrary,
            )
            MochiListRow(title = "添加文件夹曲库", onClick = onAddFolder)
            MochiListRow(title = "艺人、文件夹与播放列表", onClick = onOpenBrowse)
            MochiListRow(title = "缺失文件", value = "$missingCount")
            MochiListRow(title = "疑似重复", value = "$duplicateCount")
            MochiListRow(title = "备份曲库数据库", onClick = onBackup)
            MochiListRow(title = "恢复曲库数据库", onClick = onRestore)
        }

        MochiListSection(header = "播放") {
            MochiListRow(
                title = "无缝播放",
                trailing = {
                    MochiSwitch(
                        checked = settings.gapless,
                        onCheckedChange = { onSettingsChange(settings.copy(gapless = it)) },
                    )
                },
            )
            MochiListRow(
                title = "交叉淡化",
                value = "${settings.crossfadeMs} ms",
                onClick = {
                    val next = when (settings.crossfadeMs) {
                        0 -> 2000
                        2000 -> 4000
                        else -> 0
                    }
                    onSettingsChange(settings.copy(crossfadeMs = next))
                },
            )
            MochiListRow(title = "睡眠定时 15 分钟", onClick = { onSleep(15) })
            MochiListRow(title = "睡眠定时 30 分钟", onClick = { onSleep(30) })
            MochiListRow(title = "关闭睡眠定时", onClick = { onSleep(0) })
            MochiListRow(title = "10 分钟后开始播放", onClick = onScheduleAlarm)
            MochiListRow(
                title = "断点续播",
                trailing = {
                    MochiSwitch(
                        checked = settings.resumeOnStart,
                        onCheckedChange = { onSettingsChange(settings.copy(resumeOnStart = it)) },
                    )
                },
            )
        }

        MochiListSection(header = "音质与输出", footer = "手机扬声器路径通常经过系统混音。USB 独占和 DSD DoP 仅在设备允许时尝试。") {
            MochiListRow(
                title = "ReplayGain",
                trailing = {
                    MochiSwitch(
                        checked = settings.replayGain,
                        onCheckedChange = { onSettingsChange(settings.copy(replayGain = it)) },
                    )
                },
            )
            MochiListRow(
                title = "均衡器",
                trailing = {
                    MochiSwitch(
                        checked = settings.equalizerEnabled,
                        onCheckedChange = { onSettingsChange(settings.copy(equalizerEnabled = it)) },
                    )
                },
            )
            MochiListRow(
                title = "跟随源采样率",
                trailing = {
                    MochiSwitch(
                        checked = settings.followSampleRate,
                        onCheckedChange = { onSettingsChange(settings.copy(followSampleRate = it)) },
                    )
                },
            )
            MochiListRow(
                title = "USB 独占优先",
                trailing = {
                    MochiSwitch(
                        checked = settings.exclusiveUsb,
                        onCheckedChange = { onSettingsChange(settings.copy(exclusiveUsb = it)) },
                    )
                },
            )
            MochiListRow(
                title = "DSD DoP 优先",
                trailing = {
                    MochiSwitch(
                        checked = settings.dsdDop,
                        onCheckedChange = { onSettingsChange(settings.copy(dsdDop = it)) },
                    )
                },
            )
            outputs.forEach { device ->
                MochiListRow(
                    title = device.name,
                    subtitle = device.typeLabel,
                    value = if (settings.preferredDeviceId == device.id) "当前" else "",
                    onClick = { onSettingsChange(settings.copy(preferredDeviceId = device.id)) },
                )
            }
            audioPath?.let { path ->
                MochiListRow(title = "输入", value = path.inputFormat)
                MochiListRow(title = "解码", value = path.decoder)
                MochiListRow(title = "DSP", value = path.dsp)
                MochiListRow(title = "输出", value = path.outputDevice)
                MochiListRow(title = "路径", value = path.mixerNote)
            }
        }

        MochiListSection(
            header = "歌词与封面",
            footer = "歌词按本地文件、LRCLIB、QQ 音乐、网易云的顺序查找，只用于本机播放。在线补全默认关闭。",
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
            MochiListRow(
                title = "悬浮歌词",
                trailing = {
                    MochiSwitch(
                        checked = settings.floatingLyrics,
                        onCheckedChange = { onSettingsChange(settings.copy(floatingLyrics = it)) },
                    )
                },
            )
            MochiListRow(
                title = "歌词偏移",
                value = "${settings.lyricsOffsetMs} ms",
                onClick = {
                    val next = if (settings.lyricsOffsetMs >= 1000L) 0L else settings.lyricsOffsetMs + 250L
                    onSettingsChange(settings.copy(lyricsOffsetMs = next))
                },
            )
        }

        MochiListSection(header = "隐私与扩展", footer = "离线优先，无遥测。局域网能力默认关闭。") {
            MochiListRow(
                title = "本地 HTTP API",
                subtitle = "默认仅本机 127.0.0.1:17890",
                trailing = {
                    MochiSwitch(
                        checked = settings.httpApiEnabled,
                        onCheckedChange = { onSettingsChange(settings.copy(httpApiEnabled = it)) },
                    )
                },
            )
            MochiListRow(
                title = "允许局域网访问 API",
                trailing = {
                    MochiSwitch(
                        checked = settings.httpApiLan,
                        onCheckedChange = { onSettingsChange(settings.copy(httpApiLan = it)) },
                    )
                },
            )
            MochiListRow(
                title = "MusicBrainz 标签",
                trailing = {
                    MochiSwitch(
                        checked = settings.musicBrainz,
                        onCheckedChange = { onSettingsChange(settings.copy(musicBrainz = it)) },
                    )
                },
            )
            MochiListRow(
                title = "频谱可视化",
                trailing = {
                    MochiSwitch(
                        checked = settings.visualizer,
                        onCheckedChange = { onSettingsChange(settings.copy(visualizer = it)) },
                    )
                },
            )
            MochiListRow(title = "统计报表", onClick = onOpenStats)
            MochiListRow(title = "文件整理工具", onClick = onOpenTools)
            MochiListRow(
                title = "应用锁 PIN",
                value = if (settings.pinEnabled) "已开启" else "关闭",
                onClick = onTogglePin,
            )
            MochiListRow(title = "添加 NAS 源", onClick = onAddNas)
            MochiListRow(title = "扫描局域网 DLNA", onClick = onScanDlna)
            MochiListRow(
                title = "Chromecast",
                subtitle = "可选投送，默认关闭",
                trailing = {
                    MochiSwitch(
                        checked = settings.chromecast,
                        onCheckedChange = { onSettingsChange(settings.copy(chromecast = it)) },
                    )
                },
            )
        }

        MochiListSection(header = "关于") {
            MochiListRow(title = "界面组件", value = "Mochi Compose 0.7.0")
            MochiListRow(title = "歌词来源", value = "本地、LRCLIB、QQ、网易云")
            MochiListRow(title = "播放引擎", value = "Media3 + FFmpeg 扩展")
            MochiListRow(title = "隐私", value = "离线优先，无遥测")
        }
    }
}
