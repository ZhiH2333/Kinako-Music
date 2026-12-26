# 音乐 · 本地播放器

基于 Kotlin / Jetpack Compose 与 [Mochi Compose 0.7.0](https://github.com/feice11/mochi-compose/tree/v0.7.0) 构建的 Android 本地音乐播放器。根界面使用 `MochiNavHost` 和 `MochiTabScaffold`，底栏为音乐、曲库、专辑。曲库来自设备上的音频文件，使用 Media3 直接播放。

## 功能亮点

- **音乐**：按收听记录展示继续聆听、最近播放、常听、为你推荐和精选专辑。没有数据的架子不会出现。设置从音乐页右上角以卡片抬升打开。
- **曲库与专辑**：曲库是可搜索的歌曲列表，收藏筛选会保留下来。专辑页按专辑浏览，详情用带标题栏的面板打开。
- **播放页**：迷你播放条以卡片抬升打开播放页。页面只保留封面和歌词，播放、切歌和收藏按钮在两种视图里尺寸一致。
- **歌词**：先读同目录 `.lrc` 和文件内歌词，再查 [LRCLIB](https://lrclib.net/)，仍未命中时通过公开 Meting 接口查 QQ 音乐和网易云。艺人明显不符的结果会丢弃。歌词来源只显示在播放页右上角菜单，在线歌词只用于本机播放。
- **真实播放**：播放、暂停、拖动进度、上一首、下一首、列表循环、单曲循环和随机播放都接到本地音频。收听时长和收藏写在应用私有目录。

## 把音乐放到设备上

将 MP3 等音频复制到设备的 `Music` 文件夹，打开应用并允许读取音乐。如果列表是空的，在音乐页或设置里重新扫描。同名 `.lrc` 放在音频旁边时会优先使用。

本仓库不附带音频文件。开发验证可以使用 [SoundHelix](https://www.soundhelix.com/audio-examples) 示例曲，署名 SoundHelix 与艺人 T. Schürger。

## 本地运行

使用 JDK 21、Android SDK Platform 36 和 Build Tools 36.0.0。在 Android Studio 中打开项目根目录，或设置 `ANDROID_HOME` 指向本地 SDK 后运行：

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。连接 Android 6.0（API 23）或更高版本的设备，确保 `adb` 可用：

```sh
./gradlew :app:installDebug
adb shell am start -W -n com.example.music/.MainActivity
```

## 模块说明

代码位于 `app/src/main/java/com/example/music/`：

- `MainActivity.kt`：根导航、三页底栏、迷你播放条、卡片抬升、权限、扫描和播放同步。
- `MusicHomeScreen.kt`、`LibraryScreen.kt`、`AlbumsScreen.kt`、`PlayerScreen.kt`、`SettingsScreen.kt`：音乐、曲库、专辑、播放页与设置。
- `LocalLibrary.kt`：读取本机音频、内嵌封面和本地歌词。
- `PlaybackController.kt`：Media3 ExoPlayer 播放控制。
- `ListenStore.kt`：收听统计、推荐排序和收藏持久化。
- `MetadataRepository.kt`、`LyricsMatch.kt`：歌词来源、匹配规则与封面补全。
- `Songs.kt`、`PlayerState.kt`：曲目模型、LRC 解析与播放状态。
