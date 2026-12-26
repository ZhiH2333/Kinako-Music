# 音乐 · 本地播放器

基于 Kotlin / Jetpack Compose 与 [Mochi Compose 0.7.0](https://github.com/feice11/mochi-compose/tree/v0.7.0) 构建的 Android 本地音乐播放器。界面融合 Material 3 Expressive 动态取色、形态变形与波浪进度条，以及悬浮胶囊底栏、迷你播放条和逐行同步歌词。曲库来自设备上的音频文件，使用 Media3 直接播放。

## 功能亮点

- **本地曲库**：启动后申请音频读取权限，扫描 `MediaStore` 中的本机歌曲，按歌曲、艺人和专辑浏览。
- **真实播放**：播放、暂停、拖动进度、上一首、下一首、列表循环、单曲循环和随机播放都接到本地音频。
- **沉浸式播放页**：随封面主色变化的动态背景，可在封面、旋转彩胶和同步歌词之间切换。
- **歌词与封面**：优先读取文件内嵌封面；没有封面时用 iTunes 按歌名和艺人补全。歌词通过 [LRCLIB](https://lrclib.net/) 搜寻并缓存到本地。
- **悬浮迷你播放条**：悬浮于底部导航栏上方，可随时切歌、暂停或展开全屏播放页。

## 把音乐放到设备上

将 MP3 等音频复制到设备的 `Music` 文件夹，打开应用并允许读取音乐。如果列表是空的，在音乐库或设置页点「重新扫描本地音乐」。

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

- `MainActivity.kt`：根导航、权限申请、本地扫描、Media3 播放同步与全局动态主题。
- `LocalLibrary.kt`：读取本机音频与内嵌封面。
- `PlaybackController.kt`：Media3 ExoPlayer 播放控制。
- `Songs.kt`、`PlayerState.kt`：曲目模型、LRC 解析与播放状态。
- `MetadataRepository.kt`：LRCLIB 歌词、iTunes 封面补全与本地缓存。
- `LibraryScreen.kt`、`AlbumsScreen.kt`、`PlayerScreen.kt`、`SettingsScreen.kt`：音乐库、本地专辑、播放页与设置。
