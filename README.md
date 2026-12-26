# 音乐 · Android UI 原型

单 Activity 的 Kotlin / Jetpack Compose 应用。音乐库展示 8 首 [NCS](https://ncs.io/playlist/the-best-of-ncs) 曲目的名称、艺人和时长，仅使用本地静态元数据，不含音频、封面文件或网络请求。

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

## 实现与验收

代码位于 `app/src/main/java/com/example/music/`：

- `MainActivity.kt`：用 [Mochi Compose 0.7.0](https://github.com/feice11/mochi-compose/tree/v0.7.0) 的 `MochiTheme` 与 `MochiTabScaffold` 构建深色界面和固定底栏。`rememberSaveable` 在标签页之外保存唯一的 `PlayerState`。
- `Songs.kt`、`PlayerState.kt`：模拟歌单、时间格式及状态转换。切歌时进度归零，保留播放或暂停状态；首尾循环。进度仅由手动拖动改变。
- `LibraryScreen.kt`：`MochiListSection` 和 `MochiListRow` 展示曲目，波形图标指示当前项。
- `PlayerScreen.kt`：原生 Compose 的 `Box`、`Column`、`Row` 负责封面占位与布局；`MochiSlider` 和 `MochiIconButton` 负责交互。图标来自同版本 `mochi-icons`。
- `SettingsScreen.kt`：只有标题与空状态。

手动验收：在音乐库点选第二首《Heroes Tonight》，切到播放页，确认艺人为 Janji feat. Johnning。点击播放并拖动进度，切到设置后再回到播放页，确认歌曲、暂停按钮和进度未变。点下一首应显示《Sky High》且进度归零，再点上一首应回到《Heroes Tonight》。点击暂停后按钮应恢复为“播放”。全程不会发声。
