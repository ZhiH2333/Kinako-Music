# Kinako 改版进度

基线提交：`7874cc7`（`main`，审查文档基于 `ce2e6db`，已按当前源码复核）。
工作分支：`develop/kinako-r0-r5-redesign-1a47`。
状态用语：待做 / 已实现待验证 / 验证通过 / 受阻。未经实际命令验证的项不得标为验证通过。

## 环境

- JDK 21，compile/target 36，minSdk 24。
- Android SDK：`/home/ubuntu/Android/Sdk`（platform 36、build-tools 36.0.0）。
- `adb devices`：无设备。无 `/dev/kvm`。实机截图、Perfetto、30 分钟连播、USB/蓝牙/Cast 听感受阻。
- 仓库没有 `androidTest` 源码。`connectedDebugAndroidTest` 在 0 台设备上结束且未执行用例，不能当作仪器测试通过。
- 依赖：Mochi 0.7.0、Media3 1.11.1。

## 已执行命令

| 命令 | 结果 |
|---|---|
| 改代码前基线 `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` | 未完成干净基线：首次 `--offline` 失败；随后构建与改代码重叠，不能记为基线通过 |
| `./gradlew :app:testDebugUnitTest` | 通过。75 tests, 0 failures, 0 errors, 0 skipped |
| `./gradlew :app:lintDebug` | 通过。0 error |
| `./gradlew :app:assembleDebug` | 通过。APK：`app/build/outputs/apk/debug/app-debug.apk` |
| `adb devices` | 空列表 |
| `./gradlew :app:connectedDebugAndroidTest` | 任务成功结束，但无设备、无 androidTest 用例，未运行 |
| `git diff --check` | 无空白错误 |

## R0

| 项 | 状态 | 说明 |
|---|---|---|
| 停用直接删文件；内容哈希校验；默认零勾选；只隐藏 | 验证通过（JVM） | `DuplicateAndBackupTest`。真机 SAF/权限受阻 |
| 批量改名/移动预检、冲突跳过、回滚函数 | 已实现待验证 | `FileTools.planMoves/executePlan/rollback`。UI 尚未做取消进度条与关联数据逐项恢复 |
| 备份 checkpoint、SQLite 头校验、临时库、失败回滚 | 已实现待验证 | JVM 校验头/截断/版本。Room 真库还原受阻 |
| 非破坏性迁移 3→4 | 已实现待验证 | 导出 `schemas/.../4.json`。无仪器迁移测试 |
| 歌单事务、重命名输入、取消、重名、UUID | 已实现待验证 | 无 UI 仪器测试 |
| 加入歌单不再走空智能列表 callback | 已实现待验证 | 选择页仍复用 PlaylistsScreen，但 `onOpenSmart` 已接通 |
| 保存队列 UUID；导出改系统创建文件 | 已实现待验证 | 无设备文件选择器实测 |
| DLNA 扫描不自动投送 | 已实现待验证 | 扫描只入库。选择接收器后投送 UI 仍不完整 |
| MediaSession 自定义指令等执行结果 | 已实现待验证 | `SettableFuture`。无设备命令往返 |
| 设置追踪文档 | 验证通过（文档已写） | `docs/settings-verification.md` |
| 假开关接到执行或撤下宣称 | 已实现待验证 | 频谱/单声道有 JVM 测试。Cast SDK 未接入 |
| 改一项设置不整表覆盖 | 验证通过（代码路径） | `SettingsStore.update` 只写变化键。无并发仪器测试 |

## R1

| 项 | 状态 | 说明 |
|---|---|---|
| 队列矩阵 72/144/24/24 | 验证通过 | `QueueMatrixTest` 全过 |
| 中间位置、重复曲目、空队列、恢复、退出随机、删末首 | 验证通过 | 同上 |
| UI 命令映射 | 验证通过 | `QueueCommandMap` 被矩阵测试调用 |
| entryId、独立 shuffle/repeat、持久化 | 已实现待验证 | 服务与 Room。无重连仪器测试 |
| 增量/重建队列、清空保持空 | 已实现待验证 | 清空后 UI 不再回退全库。删除非当前项仍重建时间线并 keepPosition |
| 睡眠、A-B、自然结束计数 | 已实现待验证 | 无设备 |
| 书签列表与跳转 | 已实现待验证 | 播放页显示最多 3 条。命名/删除入口仍不完整 |
| 去掉 250ms 刷新、全库 join、500ms 整表写队列 | 已实现待验证 | 进度约 10 秒保存。无 SQL 计数 |
| 歌词由服务按行发布、不再为歌词 seek | 已实现待验证 | 锁屏改 subtitle，保留艺人字段 |
| 拆 MainActivity、图片缓存上限 | 待做 | MainActivity 仍集中。封面仍进内存 Map |

## R2

| 项 | 状态 | 说明 |
|---|---|---|
| Now Playing 重排、剩余时间、艺人、输出行、频谱页 | 已实现待验证 | 无截图 |
| 迷你条 64dp / 封面 44dp | 已实现待验证 | 无截图 |
| Hero `mochiNavSharedElement` | 已实现待验证 | 迷你条与专辑封面。无转场录屏 |
| PCM 频谱 FFT | 验证通过（合成音 JVM） | 100Hz/1kHz/8kHz、-6dB、静音、反相、单侧。真机 PCM 通路受阻 |
| 音讯信息用 decoder 事件与实测采样率 | 已实现待验证 | 未知标未知。无设备路由实测 |

## R3

| 项 | 状态 | 说明 |
|---|---|---|
| 搜索繁简/全半形 | 验证通过 | `RecommendAndSearchTest` |
| 智能歌单全部/任一、上限、排序 | 验证通过 | 同上。编辑器 UI 仍是内置列表 |
| forYou 新排序与评测函数 | 验证通过（函数可运行） | 未做时间切分对照旧版 Recall，不声称提升 |
| MusicBrainz 候选 | 已实现待验证 | 需开关与网络。无实网对照 |
| 首页/底栏改为首页/曲库/搜索 | 待做 | 仍为音乐/曲库/专辑 |

## R4

| 项 | 状态 | 说明 |
|---|---|---|
| 单声道下混、参数 EQ、ReplayGain PCM 增益、峰值保护 | 验证通过（JVM DSP） | 真机频响受阻 |
| 快速 RMS 与整合响度分列 | 验证通过 | `LoudnessMeter` |
| 双路交叉淡化 | 已实现待验证 | 同专辑跳过。无连续波/双频实测 |
| 半音变调独立于速度 | 待做 | 仍用倍率 pitch |

## R5

| 项 | 状态 | 说明 |
|---|---|---|
| Google Cast 与 DLNA 分开 | 已实现待验证 | Cast 标明不可用。无接收器 |
| NAS/WebDAV/SMB 等协议逐项实测 | 受阻 | 无测试源 |
| 小工具刷新标题 | 已实现待验证 | 无桌面实测 |
| 闹钟由服务尝试自动播放 | 已实现待验证 | 后台启动限制未实测 |
| 后台 PIN 重锁、减少动态 | 待做 | 字段已加，执行未接完 |

## 未完成与原因

- 无真机：不能声称音质、帧率、Hero 流畅度、30 分钟 underrun、截图验收达标。
- Google Cast 未引入 Cast SDK，入口标明不可用。
- 完整演示路径（专辑→播放→频谱→插播→书签→锁屏）未在设备上跑通。
- MainActivity 尚未拆完。
- 队列拖动仍走重建时间线，不是全部 Media3 增量 API。

## 续作入口

1. 接上 API 34+ 设备后跑安装、T01–T22、截图。
2. 补 `androidTest` 与 Room migration 测试。
3. 完成 DLNA 接收器选择页、智能歌单编辑器、书签管理页。
4. 拆 MainActivity，给封面加尺寸解码与 LRU。
