# Kinako Android 測試版

基於 GitHub main 的 9856afe。此版本使用 Debug 簽名，未修改 GitHub Actions。不同環境可能使用不同簽名，安裝前先備份曲庫資料。沒有原有簽名時不能直接覆蓋舊版。

## 全局圓體版

Mochi 的 20 種文字樣式、歌詞與翻譯、懸浮歌詞使用同一字族。Regular 400 與 Bold 700 各含 9,370 個字元，涵蓋 GB2312 漢字、Big5 第一級漢字、應用現有中英文資源。罕見字及 emoji 可回退到系統字型，Android 系統控制的通知等介面仍使用系統字型。並未翻譯所有硬編碼的字串。

字型來源為 [Chiron GoRound TC v1.012](https://github.com/chiron-fonts/chiron-go-round-tc/tree/v1.012/STATIC_TTF)。使用 fonttools 執行以下命令重建子集。

```sh
python tools/round_fonts.py ChironGoRoundTC-400R.ttf ChironGoRoundTC-700B.ttf
```

## 建置

使用 JDK 21、Android SDK 36、Build Tools 36.0.0。兩種建置會寫入同一輸出路徑。

```sh
bash gradlew :app:assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk Kinako-debug.apk
bash gradlew :app:assembleDebug -PkinakoArm64Only=true
cp app/build/outputs/apk/debug/app-debug.apk Kinako-compact.apk
```

以下是上一版僅標題套用圓體的基準數據。

| 版本 | APK bytes | 備註 |
|---|---:|---|
| 通用 | 82,354,141 | ARM64、ARMv7、x86、x86_64 |
| ARM64 未壓縮原生庫 | 37,601,710 | 體積對照 |
| ARM64 壓縮原生庫 | 30,590,806 | 僅 arm64-v8a，安裝時解壓 |

9 個 ARM64 原生庫內容與通用版逐一比對相同。下載量減少 62.9%，未量度安裝後佔用。語言資源保留。標題採用 Chiron GoRound TC 的介面字集子集 Kinako Round，字型授權位於 app/src/main/assets/licenses。

## 驗證

```sh
bash gradlew :app:testDebugUnitTest :shared:jvmTest :app:lintDebug :app:assembleDebugAndroidTest
```

App 92 項及共享核心 14 項測試通過。包含半音換算及 Robolectric API 34 畫面測試。輸出在 app/build/screens。測試以正式 Compose 元件配合合成資料，從播放頁點擊打開隊列和書籤，並操作設定搜尋。檢查 390 dp 的 15 個畫面及 320 dp、840 dp、130% 字體的 9 個對照畫面，另有香港繁中與英文的 6 個畫面。截圖不含完整外層導航，畫面以軟件繪製，模糊和動態效果可能與實機不同。

本輪修正播放選單標籤、淺色模式按鈕對比、寬屏封面溢出、設定項目堆疊、書籤刷新、A–B 練習起點和停止操作、頻譜頁離開後的捕獲請求。新增半音控制、搜尋別名、頻譜峰值及探索推薦快捷操作。探索關閉時停止統一搜尋。

仍需裝置驗證實際解碼與出聲、暫停恢復、鎖屏、交叉淡化、長時間播放、Hero 轉場及幀率。未測試線上帳戶，未新增 Spotify 或 Cast。測試 APK 已建置，無連接裝置，未執行 connectedDebugAndroidTest。
