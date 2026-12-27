# Kinako Music #15 ｜ 合併後複查

已確認 [3a8358e3](https://github.com/ZhiH2333/Kinako-Music/commit/3a8358e3fad9cdb7c64ff3b808cf188e039c1b60) 在 main。相對 ce2e6db 共 46 個檔案改動，包括審查材料。下文位置相對於 [Kotlin 源碼目錄](https://github.com/ZhiH2333/Kinako-Music/tree/3a8358e3fad9cdb7c64ff3b808cf188e039c1b60/app/src/main/java/com/example/music)。本報告取代上一份研究嘅版本判定及已修項，上一份字體、設計、跨平台建議仍可參考。

## 獨立驗證

JDK 21、Kotlin 2.1.20、JUnit 4.13.2，單獨編譯本版 QueueEngine、QueueCommandMap、SpectrumAnalyzer、DspMath、PcmRingBuffer、Songs、LyricsPresentation 同由 PlayerState 原樣抽取嘅 RepeatMode。QueueMatrixTest、SpectrumAnalyzerTest、EnhancedLrcTest、LyricsPresentationTest 四組合共 **28 項通過**，當中包含 264 個排列操作案例。呢個數字係測試方法數，唔應再加 264。倉庫 docs/kinako-progress.md 記錄全套 75 項及 lint、APK build 通過，本輪無重跑完整 Android build。未實測 APK、硬件、網上來源或 UI 幀率。

## 上版要更正嘅結論

- MainActivity.kt 696–699 已改成只對當前曲目 loadLyrics。之前「先掃全庫先聯網」已移除。689 附近仍有獨立全庫封面補全，開啟時可能競爭資源，不能當成同一條阻塞鏈。
- playback/PlaybackService.kt 116–120、658–675 將進度保存改為 10 秒定時加事件觸發，隊列按版本保存。歌詞不再靠 Activity 每 250ms 發空字或為更新元資料 seek。呢個改動值得保留，另需要獨立處理歌詞同淡化時鐘。
- MainActivity 410–428 將速度、音效、HTTP 設定分流。迷你條及大封面有 now-art 共享鍵，AlbumsScreen 134、193 亦有共享元素。播放頁加入頻譜、藝人及輸出入口。源碼有實作，但未證實動畫和硬件效果。
- 有 PCM tap、FFT 及測試，已不能再稱頻譜完全無實作。設定是否真正控制捕獲同畫面生命週期仍有問題。

## 最高優先　歌詞

**1．偏移方向錯誤，已用實際 Kotlin 函式驗證。** MainActivity 541、560 對歌詞時間加偏移，Songs.kt 16–21 同時移動詞時間。PlaybackService 735–737 反而對播放時間加偏移。附件 Offset15.java 使用兩行測試文字，第二行原始時間 5000 ms，逐毫秒比較兩條計算式。

|偏移|播放頁切行|服務邏輯切行|絕對差|
|---|---:|---:|---:|
|−500 ms|4500|5500|1000 ms|
|0|5000|5000|0|
|+500 ms|5500|4500|1000 ms|

此表只量時間判定，未包含排程及真實鎖屏延遲。建議正值統一定義為延後歌詞，保留未偏移原文，兩端共用 effectiveTime = position − globalOffset − trackOffset。MainActivity 539 已解析會提早返回，調偏移時未必重新運算；改為純時間投影，毋須重查來源。

**2．服務同畫面取不同資料，而且更新頻率過低。** 服務只 parseLrc(song.lyricsText)，畫面另讀 sidecar、快取及網絡。一般連續播放缺乏按句觸發，publishLyrics 掛喺 persistProgress 及換曲等事件。兩次定時保存相隔 10 秒，短句可能被跳過。改成一份 LyricsTimeline，按曲目及歌詞版本解析一次。用下一句時間排程，seek、變速、暫停、恢復、換歌、偏移或新資料時重排。鎖屏及浮窗各自處理開關。測每 2 秒換句、連續 30 秒無人操作，逐行核對三處結果。

**3．自動搜尋仍等最慢來源。** MetadataRepository.kt 95–115 三路 async 最終全數 await，122–184 手動候選仍順次取回。540–543 單請求連線及讀取逾時分別為 3.5／4.5 秒，不能直接相加當實測。應分批展示、首個高可信命中優先，取消多餘請求。用 150ms 快源、4 秒慢源、第三路失敗驗證，目標 250ms 內有第一個可用結果。

**4．重開後逐字時間遺失。** MetadataRepository 494–531 快取只保存行時間、文字及翻譯。需保存 words、原始時間軸及版本，為舊快取設降級。MainActivity 542 在 localOnly 模式繞過快取，若允許離線重用已存歌詞，應將讀快取同網絡授權分開。Missing 狀態唔應阻止手動重試。避免主執行緒同步 file.readText。

**5．Live Lyrics 視覺核心未換。** PlayerScreen 744–745 仍按整塊文字寬度裁切，多行會同步橫掃。1035–1053 同時有列表滾動及彈簧位移。Songs、LyricsPresentation、MetadataRepository 與 #13 無差異。先按字形、分行及真實詞時間繪製，普通 LRC 整句高亮，純文字閱讀。只用一個控制器管理滾動，固定行高、焦點約 1/3、快速段縮短動畫。測中英折行、長句、變速及手動捲動。現有測試檢查參數，唔代表實機動態流暢。

## 播放與效能風險

|優先|證據|建議及驗收|
|---|---|---|
|高|PlaybackService 658–709 交叉淡化掛在保存進度，正常定時相隔 10 秒。雖然有第二個 ExoPlayer，短窗口可能完全錯過，未見完整接管及同步暫停。兩個 buildPlayer 又共用 PcmAudioEngine 的處理器實例|例，歌曲 64 秒、淡化 3 秒，60 秒檢查仍餘 4 秒。改獨立時鐘、分離有狀態處理器、明確交接主播放器。測暫停、換歌、來電及雙音重疊，未通過前標實驗性|
|高|SettingsScreen 473 的 visualizer 只見讀寫，MainActivity 758 依視圖切換發捕獲指令。PlaybackService 333 暫停或緩衝時強制關，恢復未自動重開。PlayerScreen 1186 將 capturing 寫死 true，無法顯示不可用分支|將可見性、生命週期、實際播放及 PCM 能力合成狀態。刪除多餘開關或真正控制功能。離開、換歌、超時清舊 frame，重開毋須手動切視圖。測退背景、鎖屏、恢復及無 PCM|
|中高|audio/PcmAudioEngine.kt 64 起每個音訊緩衝建立 ArrayList<Float>，存在逐樣本裝箱。PlaybackService 679 在主執行緒路徑 runBlocking 讀設定|使用預分配 primitive buffer，直接寫 ring，音訊設定只讀記憶體快照。量 GC、underrun 及幀時間|
|中|PlayerScreen 567 同時呼叫兩個書籤回調；MainActivity 794–795 兩個都去 playback.seekToMs|只保留一條命令。點一次只執行一次 seek。移除 take(3) 造成嘅播放頁入口限制，改完整管理面板|

## UI 判斷及下輪修改

#15 有增加功能，主畫面仍維持「音樂／曲庫／專輯」。MainActivity 共 1,804 行。PlayerScreen 165 起仍有十二項選單、頂部三段切換及底部歌詞按鈕。新增輸出文字及最多三行書籤又佔用垂直空間。輸出文字按偏好選擇，點擊去設定首頁，未直接開音訊詳情。倉庫未見內置 TTF／OTF 或新版真機截圖，故無法判斷實際美觀程度。

1. **下一個 PR 先修動態行為**。統一詞時間軸、按句排程、首個高可信結果先顯示、快取完整、頻譜恢復、書籤單次 seek。保留現有已通過隊列引擎。
2. **第二個 PR 集中視覺**。MochiTheme 統一字級及顏色。播放頁頂部只留來源、收起及更多。歌詞、頻譜及隊列固定底部。書籤與音效各用獨立 Sheet，輸出顯示區分偏好與實際。中文試昭源環方 700／800，拉丁用 Nunito。按 320、390、840dp，大字體及明暗封面錄屏驗收。
3. **第三個 PR 抽出可共用核心**。先將 LyricsTimeline、快取模型及排程決策改成純 Kotlin，JVM 測試同時作日後 KMP 測試向量。UI、Media3 及平台背景服務保持獨立。暫時唔好同一輪引入新網絡音樂來源，以免難以判斷性能變化。

本輪無修改 GitHub 或產品程式碼。附件 Java 檔係診斷工具，需以包含本版 Songs.kt 的已編譯類別及 Kotlin stdlib 作 classpath 執行。
