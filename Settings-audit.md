# Kinako 0.2 ｜ 全部 AppSettings 欄位追蹤

ce2e6db · 共 38 項。接通表示找到消費路徑，未代表真機通過。部分代表有執行但結果或生命週期有限。錯接代表名稱與行為不同。缺執行指未找到開關到功能的連線。內部包括無獨立 UI 的欄位。

行號由主程式 Kotlin 同名詞搜尋生成，供回查，可能包含同名參數，亦可能漏別名。— 只表示該範圍未找到完整詞。檔名省略 .kt。

|欄位|判定|功能|修正或驗收|設定頁及讀寫位置|其餘命中位置|
|---|---|---|---|---|---|
|dynamicAlbumColor|接通|封面取色|切換淺、深、無封面，舊歌顏色不可遲到覆蓋新歌|SettingsScreen 143 · data/SettingsStore 26,72,124|MainActivity 423|
|pureBlackDark|接通|純黑|只影響深色主題，測背景及選中行對比|SettingsScreen 147 · data/SettingsStore 27,73,125|MainActivity 438,680|
|palette|接通|色彩風格|同一封面切風格，清楚顯示選中值|SettingsScreen 156,157 · data/SettingsStore 28,74,126|MainActivity 437,443,680 · Songs 339,349,350|
|autoFetchMetadata|部分|自動補封面|關閉自動下載後測全庫手動更新，分開本地掃描與網上查詢|SettingsScreen 329 · data/SettingsStore 29,76,127|MainActivity 469,638,642,643|
|autoFetchLyrics|部分|自動歌詞|手動強制搜尋可越過自動開關。批次前列明會聯網及曲目數|SettingsScreen 333 · data/SettingsStore 30,77,128|MainActivity 506,652,659|
|defaultVisualMode|部分|預設播放視圖|只在首次開頁套用，改 EQ 不可將歌詞切回封面|SettingsScreen 162,163 · data/SettingsStore 31,78,129|MainActivity 181,387,1103,1104|
|glassMaterials|接通|玻璃材質|關閉後再核對播放頁獨立的 blur，分開測 GPU 成本|SettingsScreen 151 · data/SettingsStore 33,83,131|MainActivity 677|
|themeMode|接通|主題|日夜及跟隨系統切換。播放頁保留沉浸配色但檢查文字對比|SettingsScreen 138,139 · data/SettingsStore 32,81,130|MainActivity 428|
|gapless|錯接|無縫|關閉會逐曲暫停。獨立命名逐曲暫停，另測真正無縫|SettingsScreen 180 · data/SettingsStore 34,84,132|playback/PlaybackService 375|
|crossfadeMs|錯接|交叉淡化|先改名曲尾淡出。雙音重疊測試通過才叫交叉淡化|SettingsScreen 183,184,186 · data/SettingsStore 35,85,133|playback/PlaybackService 464|
|replayGain|部分|ReplayGain|驗證正負增益、專輯模式及峰值保護|SettingsScreen 240 · data/SettingsStore 36,86,134|audio/AudioPipeline 92 · playback/PlaybackService 429,467|
|equalizerEnabled|部分|均衡器|建立失敗要回報不可用，切換音訊 session 要重新綁定|SettingsScreen 245,256 · data/SettingsStore 87,135|audio/AudioPipeline 93 · playback/PlaybackService 450|
|followSampleRate|內部|跟隨取樣率|未見執行端，唔好展示已匹配，顯示真實或未知|data/SettingsStore 38,88,136|—|
|exclusiveUsb|錯接|USB 首選|開關只影響路徑文案。保留真實裝置選擇，移除獨佔宣稱|SettingsScreen 283 · data/SettingsStore 39,89,137|audio/AudioPipeline 90|
|dsdDop|缺執行|DSD 解碼|未見此值切換解碼器。改為播放時讀取格式及實際解碼結果|SettingsScreen 288 · data/SettingsStore 40,90,138|—|
|lyricsOffsetMs|接通|歌詞偏移|全域與單曲各加 250 ms，驗證合計 500 ms，重新入頁不重複偏移|SettingsScreen 350,351,353 · data/SettingsStore 41,91,139|MainActivity 272,495,652,860,870,890 · Songs 66 · data/Entities 63,106 · data/MusicDao 83 · data/MusicDatabase 43 · library/ScanMerge 17|
|playbackSpeed|接通|速度|設定與播放頁共用即時值，0.5、1、2 倍各量播放時間|SettingsScreen 200,201,203 · data/SettingsStore 42,92,140|MainActivity 388,420,795,801 · playback/PlaybackService 356|
|playbackPitch|接通|音高|固定速度改音高，測試音頻率改變而長度不變|SettingsScreen 206,207,209 · data/SettingsStore 43,93,141|MainActivity 388,802 · playback/PlaybackService 356|
|sleepTimerMinutes|部分|睡眠分鐘|取消後清除期限，重開服務不應重啟完整倒數|SettingsScreen 214,217,221 · data/SettingsStore 44,94,142|playback/PlaybackService 367,368|
|httpApiEnabled|部分|HTTP API|開啟後改主題不應重啟服務，停止時顯示已停止|SettingsScreen 446 · data/SettingsStore 49,95,143|MainActivity 390,395|
|httpApiLan|部分|局域網 API|依賴 API 啟用，明示可見範圍。只喺設定改動時重建|SettingsScreen 450 · data/SettingsStore 50,96,144|MainActivity 395|
|httpApiToken|內部|API 憑證|先備妥再啟動，提供重設流程，報表不顯示內容|data/SettingsStore 51,97,145|MainActivity 390,392,395|
|visualizer|缺執行|頻譜|移到播放頁，實際 PCM 輸入，靜音及暫停無假動作|SettingsScreen 460 · data/SettingsStore 52,98,146|—|
|floatingLyrics|部分|懸浮歌詞|拒絕權限回復關閉，離開 Activity 仍跟歌|SettingsScreen 343 · data/SettingsStore 53,99,147|MainActivity 396,663,668|
|musicBrainz|缺執行|MusicBrainz|有 client 未見調用。先做手動候選與差異預覽|SettingsScreen 431 · data/SettingsStore 54,100,148|—|
|chromecast|錯接|Chromecast|實接 DLNA。禁止掃描自動投送，分協議及明確選裝置|SettingsScreen 427 · data/SettingsStore 55,101,149|MainActivity 1180|
|pinEnabled|部分|應用鎖|由已設 PIN 推導。設定背景重鎖時限，測旋轉、重新開啟、通知返回|SettingsScreen 455 · data/SettingsStore 102|MainActivity 679,1160|
|skipSilence|接通|跳過靜音|用有已知靜音段的測試檔，與無縫及歌詞對時聯測|SettingsScreen 191 · data/SettingsStore 57,103,150|playback/PlaybackService 357,374|
|channelMode|錯接|單聲道|只見路徑標示及輔助方法。左右分離訊號驗證實際下混|SettingsScreen 278,279 · data/SettingsStore 58,104,151|audio/AudioPipeline 94|
|eqBands|部分|EQ 頻段|按硬件中心頻率、數量、範圍生成控制，回讀實值|SettingsScreen 257,262,269 · data/SettingsStore 59,105,152|playback/PlaybackService 450|
|dspOrder|內部|DSP 順序|未見處理器鏈消費此值。固定順序就移除無效設定|data/SettingsStore 60,106,153|—|
|preferredDeviceId|部分|偏好裝置|已有 setPreferredAudioDevice，監聽插拔，分開偏好與目前路由|SettingsScreen 294,295,301,302 · data/SettingsStore 61,107,154|MainActivity 447,451 · playback/PlaybackService 358,376|
|resumeOnStart|接通|斷點續播|測終止進程、缺檔及暫停重開。恢復順序與模式|SettingsScreen 195 · data/SettingsStore 62,108,155|playback/PlaybackService 360|
|librarySort|接通|曲庫排序|重開保留排序，相同標題按穩定 ID 排，播放次序一致|data/SettingsStore 63,109,156|MainActivity 1295,1297|
|scanMinDurationSec|接通|最短時長|重掃 14、15、16 秒資料確認邊界，標示下次掃描生效|SettingsScreen 376,404 · data/SettingsStore 64,111,157|library/LibraryRepository 41|
|hiddenFolders|接通|隱藏資料夾|測子目錄及同名前綴，隱藏不刪檔，分清適用來源|SettingsScreen 408,409 · data/SettingsStore 65,112,158|library/LibraryRepository 41 · library/ScanOptions 5,8,10,17,19|
|lockScreenLyrics|部分|鎖屏歌詞|推送由 Activity 驅動。改服務端逐行更新，清空時還原標題|SettingsScreen 347 · data/SettingsStore 66,113,159|MainActivity 663,667|
|eqPreset|部分|EQ 預設|預設連動實際頻段，手動改後變自訂，跨裝置不得錯標|SettingsScreen 250,255 · data/SettingsStore 67,114,160|—|
