# 音乐 · M3E × iOS 混血音乐播放器

基于 Kotlin / Jetpack Compose 与 [Mochi Compose 0.7.0](https://github.com/feice11/mochi-compose/tree/v0.7.0) 构建的 Android 音乐播放器 UI，融合 Material 3 Expressive（M3E）动态取色、形态变形与波浪进度条，以及 iOS 26 悬浮胶囊底栏、迷你播放条与苹果风逐行同步歌词体验。

## 功能亮点

- **沉浸式播放页**：随封面主色实时变化的动态流体渐变背景，支持在「封面」「旋转彩胶唱片」「苹果风同步滚动歌词（点击歌词跳转进度）」三种视图间切换。
- **M3E 交互细节**：播放时呈正弦波浪、暂停时平滑拉直的波浪进度条（竖向胶囊滑块），以及播放/暂停圆角形态变形的主播控按钮；底部支持切换循环/单曲/随机模式与拉起播放队列 `MochiSheet`。
- **悬浮迷你播放条**：通过 `MochiTabBar` 附属槽位悬浮于底部胶囊导航栏上方，随时切歌、暂停或一键展开全屏播放页。
- **自动搜寻歌词、专辑与高清封面**：
  - 自动通过 [LRCLIB](https://lrclib.net/) 搜寻带 `[mm:ss.xx]` 时间戳的同步歌词。
  - 自动通过 iTunes Search / Lookup API 补全曲目专辑名、年份、风格与 600px 高清封面，并提取主色驱动全局 `animateMochiColorScheme` 动态配色。
  - 在「专辑」页可直接在线搜索任意艺人或专辑、浏览曲目详情并加入队列播放。
- **M3E 外观设置**：支持切换动态封面取色、纯黑深色画布、灵动/鲜明/克制三种 M3E 色彩风格、默认播放视图与自动搜寻开关。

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

- `MainActivity.kt`：根导航（`音乐库` / `专辑` / `设置`）、悬浮迷你播放条、模拟播放时钟、全屏播放页过渡动画与全局 M3E 动态主题。
- `Songs.kt`、`PlayerState.kt`：8 首默认 NCS 精选曲目、LRC 同步歌词解析、专辑分组以及播放器状态与设置模型。
- `MetadataRepository.kt`：免 Key 协程网络层，负责 LRCLIB 歌词搜寻、iTunes 专辑/封面/曲目查询、封面位图内存缓存与主色提取。
- `Artwork.kt`：封面组件、`FluidGradientBackground`、旋转彩胶唱片 `VinylDisc` 与 M3E `WavyPlayerSlider`。
- `PlayerScreen.kt`：沉浸式播放页、播放队列与曲目元信息底部表单。
- `LibraryScreen.kt`、`AlbumsScreen.kt`、`SettingsScreen.kt`：音乐库、专辑浏览与在线搜寻、M3E 外观与刮削设置页。
