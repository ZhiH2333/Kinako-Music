# APK 体积对照

量测工具：`python3 tools/size-report.py`。
比较范围：同一台机器、同一 SDK 36、同一 debug 变体。debug 与 release 差额不当作优化。
`resources.arsc` 是编译资源表，不归类为语言文件。

## 基线（改打包前，HEAD `64fc314`）

| 产物 | bytes | SHA-256 | 命令 |
|---|---:|---|---|
| debug APK `app/build/outputs/apk/debug/app-debug.apk` | 81429831 | `b5f1dea44313898a3098419ed730a2c5650f1c09b127bcba0260e18be26c96b9` | `./gradlew :app:assembleDebug` 后 `python3 tools/size-report.py --apk ... --out docs/evidence/size-baseline.json` |

源字符串：`values/strings.xml` 208 bytes + `values-en/strings.xml` 220 bytes = 428 bytes。这不是 APK 语言占用。

基线分类（压缩后 bytes）：

| 分类 | compress bytes |
|---|---:|
| native lib | 57112008 |
| dex | 21938156 |
| resources.arsc | 363520 |
| assets | 308545 |
| res | 66166 |

ABI 压缩后：x86_64 17348400，x86 14681284，arm64-v8a 13173648，armeabi-v7a 11908676。
前 20 大条目以 `lib/*/libavcodec.so` 与 `classes*.dex` 为主。

## 修改后

| 产物 | 原 bytes | 现 bytes | 差值 | 百分比 | 命令 |
|---|---:|---:|---:|---:|---|
| debug APK | 81429831 | 81534614 | +104783 | +0.13% | 同 debug `assembleDebug` + `size-report.py` |
| release unsigned APK | 未在改前生成 | 75428863 | 未知 | 未知 | `assembleRelease`。不可与 debug 基线相减当优化 |
| release AAB | 未在改前生成 | 42525156 | 未知 | 未知 | `bundleRelease`。AAB 不是单机下载量 |

功能代价：新增 shared/KMP、Discovery、歌词协调与设置项，debug 净增 104783 bytes。未删除解码库或现有功能。
回归：`:app:testDebugUnitTest` 79 通过；`:shared:jvmTest` 9 通过；lint 0 error。

release APK 不含 `NeteaseExperimentalProvider`。debug APK 含该默认停用实验类。设计附件 `kinako-grok/` 与 HTML 试样未进入 APK。未打包整包中文字体。

无法量到的项：单设备 Play 下载量、安装后容量、真机歌词/封面缓存、运行内存。标未知。
