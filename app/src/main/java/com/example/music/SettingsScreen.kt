package com.example.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.key
import kotlin.math.roundToInt
import ui.feice.mochi.list.MochiListDefaults
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.music.audio.AudioPathInfo
import com.example.music.audio.OutputDevice
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold

private val PaletteLabels = persistentListOf("灵动", "鲜明", "克制")
private val DefaultModeLabels = persistentListOf("封面", "歌词", "频谱")
private val ThemeLabels = persistentListOf("深色", "浅色", "跟随系统")
private val ChannelLabels = persistentListOf("立体声", "单声道")
private val EqPresetLabels = persistentListOf("平坦", "流行", "摇滚", "人声", "低音", "自定义")
private val ScanDurationLabels = persistentListOf("1 秒", "15 秒", "30 秒", "60 秒")

private enum class SettingsPage { Home, Appearance, Playback, Audio, Lyrics, Library, Network, Privacy, About }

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
    onSleepSongs: (Int) -> Unit = {},
    onScheduleAlarm: () -> Unit = {},
    onOpenMissing: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    onScanLoudness: () -> Unit = {},
    sleepRemainingMs: Long = 0L,
    initialPage: String = "Home",
) {
    var page by rememberSaveable {
        mutableIntStateOf(SettingsPage.entries.firstOrNull { it.name == initialPage }?.ordinal ?: SettingsPage.Home.ordinal)
    }
    val current = SettingsPage.entries.getOrElse(page) { SettingsPage.Home }
    val title = when (current) {
        SettingsPage.Home -> stringResource(R.string.settings_title)
        SettingsPage.Appearance -> stringResource(R.string.settings_appearance)
        SettingsPage.Playback -> stringResource(R.string.settings_playback)
        SettingsPage.Audio -> stringResource(R.string.settings_audio)
        SettingsPage.Lyrics -> stringResource(R.string.settings_lyrics)
        SettingsPage.Library -> stringResource(R.string.settings_library)
        SettingsPage.Network -> stringResource(R.string.settings_network)
        SettingsPage.Privacy -> stringResource(R.string.settings_privacy)
        SettingsPage.About -> stringResource(R.string.settings_about)
    }
    BackHandler(enabled = current != SettingsPage.Home) { page = SettingsPage.Home.ordinal }
    MochiCompactTitleScaffold(
        scrollState = key(current) { rememberScrollState() },
        title = title,
        navigationIcon = {
            MochiBackButton(onClick = {
                if (current == SettingsPage.Home) onBack() else page = SettingsPage.Home.ordinal
            })
        },
    ) {
        AnimatedContent(
            targetState = current,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                val enter = slideInHorizontally { if (forward) it / 6 else -it / 6 } + fadeIn()
                val exit = slideOutHorizontally { if (forward) -it / 8 else it / 8 } + fadeOut()
                enter togetherWith exit
            },
            label = "settingsPage",
        ) { pageState ->
            Column(verticalArrangement = Arrangement.spacedBy(MochiListDefaults.SectionSpacing)) {
                when (pageState) {
                    SettingsPage.Home -> SettingsHome(
                        onOpen = { page = it.ordinal },
                    )
                    SettingsPage.Appearance -> AppearancePage(settings, onSettingsChange)
                    SettingsPage.Playback -> PlaybackPage(settings, onSettingsChange, onSleep, onSleepSongs, onScheduleAlarm, sleepRemainingMs)
                    SettingsPage.Audio -> AudioPage(settings, onSettingsChange, outputs, audioPath, onScanLoudness)
                    SettingsPage.Lyrics -> LyricsPage(settings, onSettingsChange, enrichedCount, totalCount, fetchingAll, onRefreshAllMetadata)
                    SettingsPage.Library -> LibraryPage(
                        settings, onSettingsChange,
                        scanning, totalCount, missingCount, duplicateCount,
                        onRescanLibrary, onAddFolder, onOpenBrowse, onOpenMissing, onOpenDuplicates, onBackup, onRestore, onOpenTools,
                    )
                    SettingsPage.Network -> NetworkPage(settings, onSettingsChange, onAddNas, onScanDlna)
                    SettingsPage.Privacy -> PrivacyPage(settings, onSettingsChange, onOpenStats, onTogglePin)
                    SettingsPage.About -> AboutPage()
                }
            }
        }
    }
}

@Composable
private fun SettingsHome(onOpen: (SettingsPage) -> Unit) {
    var query by rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val keywords = mapOf(
        SettingsPage.Appearance to "主题 主題 外观 外觀 语言 語言 封面 动态 動態 深色 浅色 玻璃 theme language cover motion",
        SettingsPage.Playback to "睡眠 定时 定時 速度 倍速 变调 變調 半音 交叉淡化 跳过静音 断点续播 sleep timer pitch speed crossfade",
        SettingsPage.Audio to "均衡器 声道 聲道 响度 響度 单声道 單聲道 EQ USB DSD replaygain mono",
        SettingsPage.Lyrics to "偏移 搜索 搜尋 同步 锁屏 鎖屏 悬浮 浮動 省流量 歌词 歌詞 offset sync lyrics",
        SettingsPage.Library to "扫描 掃描 重复 重複 备份 備份 文件夹 資料夾 scan duplicate backup",
        SettingsPage.Network to "发现 探索 NAS DLNA cast musicbrainz discovery",
        SettingsPage.Privacy to "频谱 頻譜 可视化 視覺化 统计 統計 应用锁 應用鎖 PIN HTTP API spectrum visualizer",
    )
    val term = query.trim()
    val rows = listOf(
        stringResource(R.string.settings_appearance) to SettingsPage.Appearance,
        stringResource(R.string.settings_playback) to SettingsPage.Playback,
        stringResource(R.string.settings_audio) to SettingsPage.Audio,
        stringResource(R.string.settings_lyrics) to SettingsPage.Lyrics,
        stringResource(R.string.settings_library) to SettingsPage.Library,
        stringResource(R.string.settings_network) to SettingsPage.Network,
        stringResource(R.string.settings_privacy) to SettingsPage.Privacy,
        stringResource(R.string.settings_about) to SettingsPage.About,
    ).filter { term.isEmpty() || it.first.contains(term, ignoreCase = true) ||
        keywords[it.second].orEmpty().contains(term, ignoreCase = true) }
    ui.feice.mochi.basic.MochiTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = stringResource(R.string.settings_search),
    )
    MochiListSection {
        if (rows.isEmpty()) MochiListRow(title = stringResource(R.string.settings_no_matches))
        rows.forEach { (title, page) ->
            MochiListRow(title = title, chevron = true, onClick = { onOpen(page) })
        }
    }
}

@Composable
private fun AppearancePage(settings: AppSettings, onSettingsChange: (AppSettings) -> Unit) {
    MochiListSection(header = stringResource(R.string.theme_section), footer = stringResource(R.string.theme_footer)) {
        MochiListPickerRow(
            title = stringResource(R.string.settings_language),
            options = persistentListOf("跟随系统", "简体中文", "繁體中文", "English"),
            selectedIndex = when (settings.uiLanguage) {
                "zh-CN" -> 1
                "zh-TW", "zh-HK" -> 2
                "en" -> 3
                else -> 0
            },
            onSelect = { index ->
                val language = listOf("system", "zh-CN", "zh-TW", "en")[index]
                onSettingsChange(settings.copy(uiLanguage = language))
            },
        )
        MochiListRow(
            title = stringResource(R.string.settings_reduce_motion),
            trailing = { MochiSwitch(checked = settings.reduceMotion, onCheckedChange = { onSettingsChange(settings.copy(reduceMotion = it)) } ) },
        )
        MochiListPickerRow(
            title = stringResource(R.string.settings_theme),
            options = ThemeLabels,
            selectedIndex = settings.themeMode.ordinal,
            onSelect = { onSettingsChange(settings.copy(themeMode = ThemeMode.entries[it])) },
        )
        MochiListRow(
            title = stringResource(R.string.settings_dynamic_color),
            trailing = { MochiSwitch(checked = settings.dynamicAlbumColor, onCheckedChange = { onSettingsChange(settings.copy(dynamicAlbumColor = it)) } ) },
        )
        MochiListRow(
            title = stringResource(R.string.settings_pure_black),
            trailing = { MochiSwitch(checked = settings.pureBlackDark, onCheckedChange = { onSettingsChange(settings.copy(pureBlackDark = it)) } ) },
        )
        MochiListRow(
            title = stringResource(R.string.settings_glass),
            trailing = { MochiSwitch(checked = settings.glassMaterials, onCheckedChange = { onSettingsChange(settings.copy(glassMaterials = it)) } ) },
        )
        MochiListPickerRow(
            title = stringResource(R.string.settings_palette),
            options = PaletteLabels,
            selectedIndex = settings.palette.ordinal,
            onSelect = { onSettingsChange(settings.copy(palette = PaletteChoice.entries[it])) },
        )
        MochiListPickerRow(
            title = stringResource(R.string.settings_default_view),
            options = DefaultModeLabels,
            selectedIndex = settings.defaultVisualMode.ordinal.coerceIn(0, DefaultModeLabels.lastIndex),
            onSelect = { onSettingsChange(settings.copy(defaultVisualMode = PlayerVisualMode.entries[it])) },
        )
    }
}

@Composable
private fun PlaybackPage(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onSleep: (Int) -> Unit,
    onSleepSongs: (Int) -> Unit,
    onScheduleAlarm: () -> Unit,
    sleepRemainingMs: Long,
) {
    MochiListSection(header = "衔接") {
        MochiListRow(
            title = "连续播放",
            subtitle = "关闭后改为每首播完暂停。无缝取决于文件与解码器。",
            trailing = { MochiSwitch(checked = settings.gapless, onCheckedChange = { onSettingsChange(settings.copy(gapless = it, pauseAfterEachTrack = !it)) } ) },
        )
        MochiListRow(
            title = "每首播完暂停",
            trailing = { MochiSwitch(checked = settings.pauseAfterEachTrack, onCheckedChange = { onSettingsChange(settings.copy(pauseAfterEachTrack = it, gapless = !it)) } ) },
        )
        MochiListSliderRow(
            value = settings.crossfadeMs / 12_000f,
            onValueChange = { onSettingsChange(settings.copy(crossfadeMs = (it * 12_000f).toInt())) },
            title = "交叉淡化",
            valueText = if (settings.crossfadeMs == 0) "关闭" else "${settings.crossfadeMs / 1000} 秒",
            supportingText = "非同专辑曲目在结尾重叠播放。同专辑默认连续衔接。",
        )
        MochiListRow(
            title = "跳过静音",
            trailing = { MochiSwitch(checked = settings.skipSilence, onCheckedChange = { onSettingsChange(settings.copy(skipSilence = it)) } ) },
        )
        MochiListRow(
            title = "断点续播",
            trailing = { MochiSwitch(checked = settings.resumeOnStart, onCheckedChange = { onSettingsChange(settings.copy(resumeOnStart = it)) } ) },
        )
    }
    MochiListSection(header = "速度") {
        MochiListSliderRow(
            value = ((settings.playbackSpeed - 0.5f) / 1.5f).coerceIn(0f, 1f),
            onValueChange = { onSettingsChange(settings.copy(playbackSpeed = 0.5f + it * 1.5f)) },
            title = "播放速度",
            valueText = "${"%.2f".format(settings.playbackSpeed)}x",
        )
        MochiListSliderRow(
            value = (pitchSteps(settings.playbackPitch) + 12) / 24f,
            onValueChange = { onSettingsChange(settings.copy(playbackPitch = pitchRatio((it * 24).roundToInt() - 12))) },
            title = stringResource(R.string.settings_pitch),
            valueText = stringResource(R.string.settings_steps, pitchSteps(settings.playbackPitch)),
        )
    }
    MochiListSection(header = "睡眠定时", footer = if (sleepRemainingMs > 0) "剩余 ${sleepRemainingMs / 60_000} 分钟" else "到时暂停播放。") {
        MochiListSliderRow(
            value = (settings.sleepTimerMinutes / 90f).coerceIn(0f, 1f),
            onValueChange = {
                val minutes = (it * 90f).toInt()
                onSettingsChange(settings.copy(sleepTimerMinutes = minutes))
                onSleep(minutes)
            },
            title = "分钟",
            valueText = if (settings.sleepTimerMinutes == 0) "关闭" else "${settings.sleepTimerMinutes} 分钟",
        )
        MochiListRow(title = "播完 3 首后暂停", onClick = { onSleepSongs(3) })
        MochiListRow(title = "关闭睡眠定时", onClick = { onSleep(0); onSleepSongs(0) })
        MochiListRow(title = "10 分钟后开始播放", onClick = onScheduleAlarm)
    }
}

@Composable
private fun AudioPage(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    outputs: List<OutputDevice>,
    audioPath: AudioPathInfo?,
    onScanLoudness: () -> Unit,
) {
    MochiListSection(header = "处理", footer = "手机扬声器经过系统混音，不能视为 bit-perfect。") {
        MochiListRow(
            title = "ReplayGain",
            trailing = { MochiSwitch(checked = settings.replayGain, onCheckedChange = { onSettingsChange(settings.copy(replayGain = it)) } ) },
        )
        MochiListRow(title = "扫描缺失响度", subtitle = "为没有 ReplayGain 的曲目估算增益", onClick = onScanLoudness)
        MochiListRow(
            title = "均衡器",
            trailing = { MochiSwitch(checked = settings.equalizerEnabled, onCheckedChange = { onSettingsChange(settings.copy(equalizerEnabled = it)) } ) },
        )
        MochiListPickerRow(
            title = "均衡器预设",
            options = EqPresetLabels,
            selectedIndex = settings.eqPreset.ordinal.coerceIn(0, EqPresetLabels.lastIndex),
            onSelect = { index ->
                val preset = EqPreset.entries[index]
                onSettingsChange(
                    settings.copy(
                        eqPreset = preset,
                        equalizerEnabled = preset != EqPreset.Flat,
                        eqBands = if (preset == EqPreset.Custom) settings.eqBands else preset.bands,
                    ),
                )
            },
        )
        val bands = settings.eqBands.split(',').map { it.trim().toFloatOrNull() ?: 0f }
        bands.forEachIndexed { index, level ->
            MochiListSliderRow(
                value = ((level + 12f) / 24f).coerceIn(0f, 1f),
                onValueChange = { next ->
                    val updated = bands.toMutableList()
                    updated[index] = next * 24f - 12f
                    onSettingsChange(settings.copy(eqBands = updated.joinToString(",") { "%.0f".format(it) }))
                },
                title = "频段 ${index + 1}",
                valueText = "${level.toInt()} dB",
            )
        }
        MochiListPickerRow(
            title = "声道",
            options = ChannelLabels,
            selectedIndex = if (settings.channelMode == "mono") 1 else 0,
            onSelect = { onSettingsChange(settings.copy(channelMode = if (it == 1) "mono" else "stereo")) },
        )
        MochiListRow(
            title = "USB 输出",
            subtitle = "在下方选择偏好设备。是否独占或 bit-perfect 以实际路径为准，当前不能确认。",
            value = if (settings.preferredDeviceId >= 0) "已选偏好" else "系统默认",
        )
        MochiListRow(
            title = "DSD 源",
            subtitle = "播放时显示来源格式与实际解码器。未实测前不标记原生 DSD 或 DoP。",
            value = "以播放信息为准",
        )
    }
    MochiListSection(header = "输出设备") {
        MochiListRow(
            title = "系统默认",
            value = if (settings.preferredDeviceId < 0) "当前" else "",
            onClick = { onSettingsChange(settings.copy(preferredDeviceId = -1)) },
        )
        outputs.forEach { device ->
            MochiListRow(
                title = device.name,
                subtitle = device.typeLabel,
                value = if (settings.preferredDeviceId == device.id) "当前" else "",
                onClick = { onSettingsChange(settings.copy(preferredDeviceId = device.id)) },
            )
        }
    }
    audioPath?.let { path ->
        MochiListSection(header = "音频路径") {
            MochiListRow(title = "输入", value = path.inputFormat)
            MochiListRow(title = "解码", value = path.decoder)
            MochiListRow(title = "处理", value = path.dsp)
            MochiListRow(title = "输出", value = path.outputDevice)
            MochiListRow(title = "路径", value = path.mixerNote)
        }
    }
}

@Composable
private fun LyricsPage(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    enrichedCount: Int,
    totalCount: Int,
    fetchingAll: Boolean,
    onRefreshAllMetadata: () -> Unit,
) {
    MochiListSection(footer = stringResource(R.string.lyrics_footer)) {
        MochiListRow(
            title = stringResource(R.string.settings_auto_artwork),
            trailing = { MochiSwitch(checked = settings.autoFetchMetadata, onCheckedChange = { onSettingsChange(settings.copy(autoFetchMetadata = it)) } ) },
        )
        MochiListRow(
            title = stringResource(R.string.settings_auto_lyrics),
            trailing = { MochiSwitch(checked = settings.autoFetchLyrics, onCheckedChange = { onSettingsChange(settings.copy(autoFetchLyrics = it)) } ) },
        )
        MochiListRow(
            title = stringResource(R.string.settings_sync_all),
            value = if (fetchingAll) "进行中" else "$enrichedCount/$totalCount",
            loading = fetchingAll,
            onClick = if (fetchingAll) null else onRefreshAllMetadata,
        )
        MochiListRow(
            title = stringResource(R.string.settings_floating_lyrics),
            trailing = { MochiSwitch(checked = settings.floatingLyrics, onCheckedChange = { onSettingsChange(settings.copy(floatingLyrics = it)) } ) },
        )
        MochiListRow(
            title = stringResource(R.string.settings_lock_lyrics),
            trailing = { MochiSwitch(checked = settings.lockScreenLyrics, onCheckedChange = { onSettingsChange(settings.copy(lockScreenLyrics = it)) } ) },
        )
        MochiListRow(
            title = stringResource(R.string.settings_data_saver),
            subtitle = stringResource(R.string.settings_data_saver_sub),
            trailing = { MochiSwitch(checked = settings.dataSaver, onCheckedChange = { onSettingsChange(settings.copy(dataSaver = it)) } ) },
        )
        MochiListSliderRow(
            value = ((settings.lyricsOffsetMs + 2_000L) / 4_000f).coerceIn(0f, 1f),
            onValueChange = { onSettingsChange(settings.copy(lyricsOffsetMs = (it * 4_000f).toLong() - 2_000L)) },
            title = stringResource(R.string.settings_lyrics_offset),
            valueText = "${settings.lyricsOffsetMs} ms",
            supportingText = stringResource(R.string.settings_lyrics_offset_help),
        )
    }
}

@Composable
private fun LibraryPage(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    scanning: Boolean,
    totalCount: Int,
    missingCount: Int,
    duplicateCount: Int,
    onRescanLibrary: () -> Unit,
    onAddFolder: () -> Unit,
    onOpenBrowse: () -> Unit,
    onOpenMissing: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onOpenTools: () -> Unit,
) {
    val durationIndex = when (settings.scanMinDurationSec) {
        15 -> 1
        30 -> 2
        60 -> 3
        else -> 0
    }
    MochiListSection {
        MochiListRow(
            title = "重新扫描",
            value = if (scanning) "扫描中" else "$totalCount 首",
            loading = scanning,
            onClick = if (scanning) null else onRescanLibrary,
        )
        MochiListRow(title = "添加文件夹曲库", onClick = onAddFolder)
        MochiListRow(title = "艺人、文件夹与播放列表", chevron = true, onClick = onOpenBrowse)
        MochiListRow(title = "缺失文件", value = "$missingCount", onClick = onOpenMissing)
        MochiListRow(title = "疑似重复", value = "$duplicateCount", onClick = onOpenDuplicates)
        MochiListRow(title = "备份曲库数据库", onClick = onBackup)
        MochiListRow(title = "恢复曲库数据库", onClick = onRestore)
        MochiListRow(title = "文件整理工具", chevron = true, onClick = onOpenTools)
    }
    MochiListSection(header = "扫描过滤", footer = "隐藏文件夹每行一个路径。改完后重新扫描生效。") {
        MochiListPickerRow(
            title = "最短时长",
            options = ScanDurationLabels,
            selectedIndex = durationIndex,
            onSelect = { index ->
                val seconds = listOf(1, 15, 30, 60)[index]
                onSettingsChange(settings.copy(scanMinDurationSec = seconds))
            },
        )
        ui.feice.mochi.basic.MochiListTextFieldRow(
            value = settings.hiddenFolders,
            onValueChange = { onSettingsChange(settings.copy(hiddenFolders = it)) },
            label = "隐藏文件夹",
        )
    }
}

@Composable
private fun NetworkPage(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onAddNas: () -> Unit,
    onScanDlna: () -> Unit,
) {
    MochiListSection(footer = "没有填写地址或账号时，这些入口不会访问网络。") {
        MochiListRow(
            title = "打开探索",
            subtitle = "关闭后仍可播放本机，已保存的来源资料保留。",
            trailing = { MochiSwitch(checked = settings.discoveryEnabled, onCheckedChange = { onSettingsChange(settings.copy(discoveryEnabled = it)) } ) },
        )
        MochiListRow(title = "添加 NAS 源", onClick = onAddNas)
        MochiListRow(title = "扫描局域网 DLNA", onClick = onScanDlna)
        MochiListRow(
            title = "DLNA 投送",
            subtitle = "扫描只列出接收器，必须再选择设备并确认后才会投送。",
            trailing = { MochiSwitch(checked = settings.dlnaCast, onCheckedChange = { onSettingsChange(settings.copy(dlnaCast = it)) } ) },
        )
        MochiListRow(
            title = "Google Cast",
            subtitle = "与 DLNA 分开。当前构建未接入 Cast SDK，因此不提供投送。",
            value = "不可用",
        )
        MochiListRow(
            title = "MusicBrainz 标签",
            trailing = { MochiSwitch(checked = settings.musicBrainz, onCheckedChange = { onSettingsChange(settings.copy(musicBrainz = it)) } ) },
        )
    }
}

@Composable
private fun PrivacyPage(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onOpenStats: () -> Unit,
    onTogglePin: () -> Unit,
) {
    MochiListSection(footer = "离线优先，无遥测。局域网接口打开后必须设置令牌。") {
        MochiListRow(
            title = "本地 HTTP API",
            trailing = { MochiSwitch(checked = settings.httpApiEnabled, onCheckedChange = { onSettingsChange(settings.copy(httpApiEnabled = it)) } ) },
        )
        MochiListRow(
            title = "允许局域网访问 API",
            trailing = { MochiSwitch(checked = settings.httpApiLan, onCheckedChange = { onSettingsChange(settings.copy(httpApiLan = it)) } ) },
        )
        MochiListRow(title = "统计报表", onClick = onOpenStats)
        MochiListRow(
            title = "应用锁 PIN",
            value = if (settings.pinEnabled) "已开启" else "关闭",
            onClick = onTogglePin,
        )
        MochiListRow(
            title = stringResource(R.string.settings_visualizer),
            subtitle = stringResource(R.string.settings_visualizer_sub),
            trailing = { MochiSwitch(checked = settings.visualizer, onCheckedChange = { onSettingsChange(settings.copy(visualizer = it)) } ) },
        )
    }
}

@Composable
private fun AboutPage() {
    MochiListSection {
        MochiListRow(title = "界面组件", value = "Mochi Compose 0.7.0")
        MochiListRow(title = "歌词来源", value = "本地、LRCLIB、QQ、网易云")
        MochiListRow(title = "播放引擎", value = "Media3 + FFmpeg 扩展")
        MochiListRow(title = "隐私", value = "离线优先，无遥测")
    }
}
