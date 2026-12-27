# Kinako 下一轮进度

基线提交：`64fc314be76e1c6a60f83109135bdf875724042e`（`main`，含 PR #15 `3a8358e`）。
工作分支：`develop/kinako-next-c64a`。
状态用语：待做 / 进行中 / 已实作待验 / 通过 / 失败 / 受阻。
无实际命令、报告或画面证据的项目不得标为通过。

## 环境

- JDK 21.0.13，compile/target 36，minSdk 24。
- Android SDK：`/home/ubuntu/Android/Sdk`（platform 36、build-tools 36.0.0）。本轮开机时 SDK 缺失，已自行安装。
- `adb devices -l`：空列表。无 `/dev/kvm`。真机截图、锁屏、30 分钟连播、USB/蓝牙受阻。
- 依赖：Mochi 0.7.0、Media3 1.11.1、Kotlin 2.3.21、AGP 9.0.1。
- 本轮完全排除 Spotify。

## 基线（改打包配置前）

| 命令 | 结果 |
|---|---|
| `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` | 通过。75 tests, 0 failures, 0 skipped。lint 0 error。debug APK 81429831 bytes |
| `adb devices -l` | 无设备 |
| 历史 75 JVM / 264 队列排列 | 不计入本轮最终结果。本轮重跑后 app 79、shared 9 |

## 本轮命令

| 命令 | 结果 |
|---|---|
| `./gradlew :shared:jvmTest` | 9 tests, 0 failures, 0 skipped |
| `./gradlew :app:testDebugUnitTest` | 79 tests, 0 failures, 0 skipped |
| `./gradlew :app:lintDebug` | 0 error |
| `./gradlew :app:assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` 81534614 bytes |
| `./gradlew :app:assembleRelease` | `app/build/outputs/apk/release/app-release-unsigned.apk` 75428863 bytes |
| `./gradlew :app:bundleRelease` | `app/build/outputs/bundle/release/app-release.aab` 42525156 bytes |
| `./gradlew :app:assembleDebugAndroidTest` | 测试 APK 已生成；无设备，未执行 |
| `adb devices -l` | 空 |
| `git diff --check` | 无空白错误 |

## 阶段

| 阶段 | 状态 | 说明 |
|---|---|---|
| 基线 | 通过 | 见 `docs/evidence/size-baseline.json` |
| A 歌词 | 已实作待验 | 协调器、竞速、逐词缓存、统一偏移、按句排程。A3/A4/A5 JVM 通过 |
| B 播放 | 已实作待验 | 书签单 seek、频谱生命周期、独立交叉淡化时钟。无实听 |
| C UI | 已实作待验 | 播放页结构、Live Lyrics 参数、设置搜索。无截图 |
| D 体积 | 通过（量测） | debug 净增 104783 bytes。语言资源已补繁中，未宣称全量迁移完成 |
| E KMP | 已实作待验 | `:shared` 已被 Android 引用。无 macOS，未编译 Apple target |
| F Discovery | 已实作待验 | 来源中心、快照配对、NCS 书签、本机精选。网易云线上受阻 |
| G 交付 | 部分受阻 | 构建与 JVM 通过。完整演示受阻于无设备 |

## 阻塞

- 无真机 / 无模拟器 / 无 KVM：仪器测试、锁屏歌词、频谱实听、Hero 录屏、完整演示受阻。已提交 `androidTest` 并编出测试 APK。
- 无网易云开放平台授权：线上账户同步受阻。实验模块默认停用，release 不含该类。
- 无 100/1000/10000 真库设备测量：A6 只完成虚拟竞速。

## 未完成

- 真机 UI 截图与多尺寸录屏。
- 交叉淡化双音重叠实听。
- 全量硬编码字符串迁移。
- 可下载完整歌词字库包。
- MainActivity 仍未拆完。
- 歌词逐词裁切仍按字宽近似，不是完整 glyph layout。

## 续作入口

1. 接上 API 34+ 设备后安装 debug APK，跑演示路径并截图。
2. `./gradlew :app:connectedDebugAndroidTest`。
3. 用自备 100/1000/10000 合成曲库测歌词热缓存 P95。
4. 继续把剩余硬编码文案迁到 `stringResource`。
