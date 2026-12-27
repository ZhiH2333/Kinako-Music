# 设置项追踪

状态：已实现待验证 / 验证通过 / 受阻。开关颜色或 Toast 不能单独判定通过。本环境无真机，下列“验证通过”仅覆盖 JVM 可测逻辑；设备相关项标为受阻或已实现待验证。

| 字段 | 入口 | 持久化 | 实际消费者 | 生效时机 | 可验证结果 | 失败行为 | 测试 | 状态 |
|---|---|---|---|---|---|---|---|---|
| dynamicAlbumColor | 设置/外观 | DataStore | MainActivity 取色 | 立即 | 关闭后使用固定色 | 无封面用种子色 | 无设备截图 | 已实现待验证 |
| pureBlackDark | 设置/外观 | DataStore | 主题 | 立即 | 深色纯黑背景 | 浅色忽略 | 无设备 | 已实现待验证 |
| palette | 设置/外观 | DataStore | Mochi 色板 | 立即 | 风格变化 | 非法值回退 Expressive | 无设备 | 已实现待验证 |
| autoFetchMetadata | 设置/歌词 | DataStore | enrichSong | 当前曲/曲库循环 | 关闭后不自动联网补封面 | 失败保持本地 | 无网络对照 | 已实现待验证 |
| autoFetchLyrics | 设置/歌词 | DataStore | loadLyrics | 当前曲 | 关闭后只读本地 | 失败保留来源 | LyricsLookupTest | 已实现待验证 |
| defaultVisualMode | 设置/外观 | DataStore | 首次进入播放页 | 首次 | 之后改 EQ 不切回封面 | 非法值回封面 | 代码路径 | 已实现待验证 |
| glassMaterials | 设置/外观 | DataStore | materials | 立即 | 关闭玻璃 | 无 | 无设备 | 已实现待验证 |
| themeMode | 设置/外观 | DataStore | 主题 | 立即 | 深浅/跟随系统 | 回退深色 | 无设备 | 已实现待验证 |
| gapless | 设置/播放 | DataStore | 与 pauseAfterEachTrack 联动 | 下次曲目边界 | 连续播放 | 解码器不支持时仍可能有间隙 | 无设备听感 | 已实现待验证 |
| pauseAfterEachTrack | 设置/播放 | DataStore | ExoPlayer.pauseAtEndOfMediaItems | 立即 | 每首结束暂停 | 无 | 无设备 | 已实现待验证 |
| crossfadeMs | 设置/播放 | DataStore | PlaybackService 双播放器重叠 | 曲尾窗口 | 非同专辑重叠 | 预载失败保持单路 | 无设备听感 | 已实现待验证 |
| replayGain | 设置/音质 | DataStore | DspProcessor | 立即 | PCM 增益 | 无标签则 0 dB | DspMath 单测部分 | 已实现待验证 |
| replayGainAlbumMode | 设置/音质 | DataStore | DspProcessor | 立即 | 优先专辑增益 | 缺专辑值回退曲目 | 无设备 | 已实现待验证 |
| replayGainPreampDb | 内部/处理链 | DataStore | DspProcessor | 立即 | 预增益 | 峰值保护限制 | 无设备 | 已实现待验证 |
| peakProtect | 内部/处理链 | DataStore | DspProcessor | 立即 | 限制峰值 | 关闭后仍 clip 到 ±1 | 无设备 | 已实现待验证 |
| equalizerEnabled | 设置/音质 | DataStore | 系统 EQ 或参数 EQ | 立即 | 频段变化 | 创建失败保持关闭 | 无设备 | 已实现待验证 |
| parametricEq | 设置扩展 | DataStore | ParametricEq | 立即 | 中心频率增益 | 失败旁路 | SpectrumAnalyzerTest | 已实现待验证 |
| followSampleRate | 内部 | DataStore | 音讯信息文案 | 播放中 | 只报告实测/未知，不声称已匹配 | 未知 | 无设备 | 已实现待验证 |
| exclusiveUsb | 已撤下开关 | DataStore 保留 | 不再驱动独占文案 | — | 只显示偏好与实际路径 | 不能确认独占 | 无 USB 设备 | 已实现待验证 |
| dsdDop | 已撤下开关 | DataStore 保留 | 播放信息显示解码器 | 播放中 | 不标记原生 DSD | 未知 | 无 DSD 文件实测 | 受阻 |
| lyricsOffsetMs | 设置/歌词 | DataStore | 歌词时间 | 立即 | 全局偏移 | 单曲偏移另存 | PlayerStateTest | 验证通过（解析偏移） |
| playbackSpeed | 设置/播放 | DataStore | PlaybackService | 立即 | 速度变化 | 夹在 0.5–2 | 无设备计时 | 已实现待验证 |
| playbackPitch | 设置/播放 | DataStore | PlaybackService | 立即 | 音高变化 | 夹在 0.5–2 | 无设备 | 已实现待验证 |
| sleepTimerMinutes | 设置/播放 | DataStore | 仅作草稿；真正期限由服务 sleepEndsAtMs | 提交后 | 取消后不复活 | 失败提示 | 无设备 | 已实现待验证 |
| sleepEndsAtMs | 内部 | DataStore | 服务恢复未到期定时 | 重启 | 过期不重启 | 清除 | 无设备 | 已实现待验证 |
| httpApiEnabled | 设置/隐私 | DataStore | MusicApplication.startApiIfNeeded | 仅 API 字段变化 | 启停服务 | 无 token 先生成 | 无设备端口探测 | 已实现待验证 |
| httpApiLan | 设置/隐私 | DataStore | LocalApiServer 绑定地址 | API 重启 | 局域网可见 | 依赖 API 开启 | 无设备 | 已实现待验证 |
| httpApiToken | 内部 | DataStore | API 鉴权 | 启动前 | 无 token 拒绝 | 401 | 代码路径 | 已实现待验证 |
| visualizer | 设置/隐私 + 播放页频谱 | DataStore | 播放页 Spectrum + PCM tap | 打开频谱页 | 真 PCM 柱；静音无柱 | 无法观察时提示 | SpectrumAnalyzerTest | JVM 验证通过；真机受阻 |
| floatingLyrics | 设置/歌词 | DataStore | PlaybackService 按行发布 | 行变化 | 悬浮窗更新 | 无权限不反复弹（Activity 不再每进度请求） | 无设备 | 已实现待验证 |
| musicBrainz | 设置/网络 | DataStore | 歌曲详情候选 | 用户点击 | 候选列表，确认后写曲库 | 关闭时提示先打开 | 无网络对照 | 已实现待验证 |
| chromecast | 已改文案 | DataStore 保留 | 不再在扫描时投送 | — | Google Cast 标明不可用 | 无 Cast SDK | 无设备 | 受阻 |
| dlnaCast | 设置/网络 | DataStore | 仅作为投送许可，扫描不投送 | 用户选择接收器后 | 扫描 Toast 声明未投送 | 无接收器 | 无 DLNA 设备 | 已实现待验证 |
| pinEnabled | 设置/隐私 | PIN hash | MainActivity 锁 | 启动 | 需 PIN | 错误提示 | PinAndFocusTest | 验证通过（哈希） |
| pinRelockSeconds | 新增 | DataStore | 尚未在后台计时重锁 | — | — | — | 无 | 待做 |
| skipSilence | 设置/播放 | DataStore | ExoPlayer | 立即 | 跳过静音 | 无 | 无测试文件 | 已实现待验证 |
| channelMode | 设置/音质 | DataStore | DspProcessor 单声道下混 | 立即 | 左右相同 | 处理失败保持原声道 | SpectrumAnalyzerTest 下混 | JVM 验证通过；真机受阻 |
| eqBands | 设置/音质 | DataStore | EQ / 参数 EQ | 立即 | 频段值 | 夹紧硬件范围 | 无设备 | 已实现待验证 |
| dspOrder | 内部 | DataStore | DspProcessor 按序执行 | 立即 | 处理链顺序 | 未知阶段跳过 | 代码路径 | 已实现待验证 |
| preferredDeviceId | 设置/音质 | DataStore | setPreferredAudioDevice | 立即/插拔 | 偏好设备 | 听筒回退默认 | 无设备 | 已实现待验证 |
| resumeOnStart | 设置/播放 | DataStore | restoreState | 服务启动 | 恢复队列与进度 | 空队列不恢复 | 无设备 | 已实现待验证 |
| librarySort | 曲库 | DataStore | LibrarySortLogic | 立即 | 排序保持 | 回退标题 | LibraryLogicTest | 验证通过 |
| scanMinDurationSec | 设置/曲库 | DataStore | 下次扫描 | 重扫 | 过滤短音频 | 无 | 无设备扫描 | 已实现待验证 |
| hiddenFolders | 设置/曲库 | DataStore | ScanOptions | 重扫 | 隐藏不删文件 | 无 | 无设备 | 已实现待验证 |
| lockScreenLyrics | 设置/歌词 | DataStore | 服务按行改 subtitle，不 seek | 行变化 | 锁屏行更新 | 关闭只清一次 | 无设备 | 已实现待验证 |
| eqPreset | 设置/音质 | DataStore | 写入 eqBands | 立即 | 预设值 | Custom 保留手调 | 无设备 | 已实现待验证 |
| reduceMotion | 新增 | DataStore | 尚未全面接入动效开关 | — | — | — | 无 | 待做 |

改一项设置时，`SettingsStore.update` 只写入变化的键。`MainActivity` 不再在任意设置变化时重置歌词视图、重启 API 或申请悬浮窗权限。
