# 音乐 · 本地播放器

基于 Kotlin / Jetpack Compose 与 [Mochi Compose 0.7.0](https://github.com/feice11/mochi-compose/tree/v0.7.0) 构建的 Android 本地音乐播放器。根界面使用 `MochiNavHost` 和 `MochiTabScaffold`，底栏为音乐、曲库、专辑。播放走 Media3 `MediaSessionService`，曲库落在本地 Room 数据库。

## 功能亮点

- **音乐**：按收听记录展示继续聆听、最近播放、常听、为你推荐和精选专辑。没有数据的架子不会出现。设置从音乐页右上角以卡片抬升打开。
- **曲库与专辑**：曲库是可搜索的歌曲列表，收藏筛选会保留下来。搜索覆盖标题、艺人、专辑、文件夹、流派和歌词。专辑页按专辑浏览，详情用带标题栏的面板打开。曲库页也可进入艺人、文件夹和播放列表。
- **播放页**：迷你播放条以卡片抬升打开播放页。页面只保留封面和歌词，播放、切歌和收藏按钮在两种视图里尺寸一致。右上角菜单带图标，可重新搜寻歌词、评分 1 到 5 星、添加书签、A-B 循环和变速。队列可移除单曲或清空。
- **后台播放**：前台媒体服务、通知栏/锁屏控制、媒体键、音频焦点和拔耳机暂停。队列独立于曲库，支持顺序、列表循环、单曲循环和随机。
- **歌词**：先读同目录 `.lrc` 和文件内歌词，再查 [LRCLIB](https://lrclib.net/)，仍未命中时通过公开 Meting 接口查 QQ 音乐和网易云。艺人明显不符的结果会丢弃。歌词来源只显示在播放页右上角菜单。在线歌词默认关闭，只用于本机播放。
- **曲库能力**：MediaStore 扫描与增量更新、文件夹监控、SAF 自选目录、Room 持久化、CUE 逻辑分轨、播放列表导入导出、缺失与重复检测。
- **设置**：按外观、播放、音质、歌词、曲库、网络、隐私分层。交叉淡化、睡眠定时、歌词偏移和均衡器频段用滑条调节。
- **音质选项**：输出设备选择、ReplayGain、均衡器、音频路径说明。USB 走首选设备。DSD 解码为 PCM。听筒不会出现在音乐输出列表里。
- **隐私**：离线优先，无遥测，无强制登录。在线补全、MusicBrainz、HTTP API、NAS、DLNA 和 Chromecast 均可关闭。

## 把音乐放到设备上

将 MP3 等音频复制到设备的 `Music` 文件夹，打开应用并允许读取音乐。如果列表是空的，在音乐页或设置里重新扫描。同名 `.lrc` 放在音频旁边时会优先使用。也可以在设置里添加自选文件夹或 NAS 源。

最低系统版本为 Android 7.0（API 24）。本仓库不附带音频文件。

## 本地运行

使用 JDK 21、Android SDK Platform 36 和 Build Tools 36.0.0。

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 权限

- 读取音频：扫描本机曲库。
- 通知：后台播放控制。
- 前台服务与唤醒锁：锁屏和后台继续播放。
- 悬浮窗：可选悬浮歌词。
- 录音：可选频谱可视化。

## 模块说明

- `MainActivity.kt`：根导航、三页底栏、迷你播放条、卡片抬升、权限、扫描和播放同步。
- `MusicHomeScreen.kt`、`LibraryScreen.kt`、`AlbumsScreen.kt`、`PlayerScreen.kt`、`SettingsScreen.kt`：音乐、曲库、专辑、播放页与设置。
- `LocalLibrary.kt`：封面与本地歌词读取。
- `ListenStore.kt`：收听统计、推荐排序和收藏持久化。
- `MetadataRepository.kt`、`LyricsMatch.kt`：歌词来源、匹配规则与封面补全。
- `playback/`：MediaSession 服务、播放队列与断点续播。
- `library/`：扫描、标签、CUE、播放列表与智能列表。
- `data/`：Room 曲库与 DataStore 设置。
- `audio/`：输出设备、ReplayGain、均衡器与音频路径。
- `network/`：可选 DLNA 发现、NAS 扫描入口与本地 HTTP API。
- `Songs.kt`、`PlayerState.kt`：曲目模型、LRC 解析与播放状态。

## 平台说明

Android 没有 WASAPI/ASIO、系统托盘或桌面全局快捷键，分别对应音频设备选择、通知栏控制和媒体键。AirPlay 发送不受支持。手机扬声器路径通常经过系统混音，不能视为 bit-perfect。

## 格式

Media3 原生覆盖 MP3、AAC/M4A、OGG、Opus、FLAC、WAV。FFmpeg 扩展用于 ALAC、AIFF、APE、WavPack、TAK 和 DSF/DFF 的解码回退。
