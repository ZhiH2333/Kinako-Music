# Grok Agent｜接續 PR #16，第一交付物是可直接打開的 Android 畫面

你在 ZhiH2333/Kinako-Music 工作樹繼續開發。基線 main 2d874119a5467c3249752fbffa6a19ae29887707，若有更新先核對差異。先讀 docs/kinako-next.md、docs/kinako-acceptance.tsv、docs/size-before-after.md。這是實作和驗收任務。不要重做舊計劃，不要把安裝模擬器、找測試資料、跑截圖、排查失敗交給我。macOS／Apple target 由我另行處理，本輪不納入阻塞。完全排除 Spotify。不得為了過關刪除功能、降低斷言、重設工作樹或虛報測試。

## 第一段　先取得畫面，交付後再繼續修

1. 在自己的 Cloud Computer 立即執行環境診斷。記錄 git rev-parse HEAD、git status、uname -m、nproc、df -h、free -h、java -version、SDK 路徑、sdkmanager --list_installed、emulator -list-avds、emulator -accel-check、ls -l /dev/kvm、adb devices -l。先檢查現有工具，沒有就在可寫目錄安裝官方 command-line tools、platform-tools、emulator、compileSdk 36 和對應 build-tools。只在有權同意的範圍內處理 SDK 授權。記錄網址、包版本、命令和錯誤，不要洩露環境密鑰。
2. Linux x86_64 優先使用 API 35 google_apis x86_64 系統映像及獨立空白 AVD。按主機架構、APK 原生 ABI 及實際 SDK 能力調整。不要動已有私人裝置。使用 headless、無快照、無開機動畫及支援的軟件 GPU 模式，保存啟動日誌。等 sys.boot_completed=1、Package Manager 可用後解鎖。adb 清單為空只代表此刻未連接。無 KVM 時核對加速檢查及版本是否支持軟件 CPU 模擬；若支持且資源許可，實際嘗試 -accel off，給合理開機時限並查看日誌。軟件 GPU 不會補足 CPU 虛擬化。若工具明示不支持，不要無限重試、改宿主安全策略或偽稱成功。
3. 執行 bash gradlew :app:assembleDebug :app:assembleDebugAndroidTest。安裝 debug APK。確認 applicationId、launcher Activity、實際裝置 serial，執行 python3 grok16/capture.py。腳本以 #16 的簡中語義標籤、空白 API 35 模擬器及 com.example.music 為基準，只是起點。它生成三段測試音及配對 LRC，嘗試七個畫面；不保證每一頁已導航成功。遇錯必須查 UI 樹、媒體索引、權限、logcat 及截圖，修正等待條件／語義／定位。不要把 diagnostic PNG 或空白頁當交付。若 scoped storage 讀不到旁掛 LRC，走正式匯入功能或測試專用資料準備。禁止為截圖硬改正式 UI 數據。
4. 在專用模擬器跑 :app:connectedDebugAndroidTest，查 XML 實際用例。#16 目前唯一的 LibraryMigrationInstrumentedTest 只核對已開啟資料庫版本。補充 Compose UI／UiAutomator 或等效導航測試，對頁面身份、看到的內容及點擊結果做斷言。補真實舊 schema 遷移測試，驗證資料保留。若同一頁只是重複截圖或應用崩潰，該案例失敗。
5. 若本機 AVD 不可用，立即並行推進可執行的後備方案。先檢查是否已有獲授權可用的 Android CI runner。附件 grok16/kinako-ui.yml 是手動 workflow_dispatch 範本，按環境核對並放到 .github/workflows/kinako-ui.yml。只在現有授權和預算內執行，未授權別擅自發佈、推送、開付費服務或上傳私人資料。workflow_dispatch 通常要求工作流程已存在預設分支。若有權執行，跟進實際 run 到結束並取回 artifact，不可只寫 YAML 就報完成。無 KVM 的 runner 亦須轉桌面渲染路徑。
6. 不等 CI 或使用者提供手機。若沒有可運行的 Android 裝置，立即採用與當前 AGP／Kotlin／Compose 相容的 Robolectric Native Graphics + Roborazzi、Paparazzi 或 Compose Preview Screenshot Testing 其中一種。先跑一張設定頁驗證渲染，失敗排查並換相容方案。抽出無狀態正式 Composable 注入測試狀態，沿用正式 MochiTheme、字體及真實組件。禁止 HTML、圖片生成、重新畫一個仿製 App 或拿舊原型冒充截圖。桌面渲染標為 host-rendered，無法驗證鎖屏、GPU、PCM 或動畫流暢度。即使後備也失敗，仍須交測試源碼、工具輸出、具體失敗步驟及可執行重試命令，並繼續第二段。
7. 首輪至少交首頁、曲庫、專輯詳情、Now Playing、雙語折行歌詞、頻譜開啟、待播、書籤、設定首頁、設定搜尋、探索。先交有代表性的 3 張，再補齊。至少播放、歌詞、設定三頁做 320dp、390dp、840dp 對照和大字體壓力測試。記錄實際尺寸、密度、字體比例及明暗主題。用 adb exec-out screencap -p 或正式截圖測試輸出 PNG，錄製迷你條展開、返回及換句 MP4，沒有動態執行環境就不聲稱錄屏。頻譜關閉或空白只能標成狀態畫面，必須另測啟用且確實變化。
8. 必須親自用圖像查看工具逐張看，列出每頁裁切、按鈕遮擋、字重、留白、對比及層級問題，修改後重新擷取相同狀態。對比改前和改後。輸出 evidence/index.html 或 Markdown 圖片索引、原始 PNG、測試結果、必要錄屏、SHA 及環境清單，打包 Kinako-UI-Evidence.zip 實際附在回覆。只給雲端內部路徑不算用戶收到。若平台不能附檔，明確說明並提供已授權可存取的產物位置。不可虛構網址。

## 第二段　無需 macOS 或真機也必須繼續

- PlayerScreen.kt 約 740 仍以整塊 size.width 乘 fill 裁切。使用 TextLayoutResult 的真實分行與文字範圍、字形方向和可見片段，按實際詞時間局部繪製，不要跨行同掃。加混排、長行、emoji、變速、seek、純文字、無詞碼、雙語及快取重開回歸測試。對比換句前中後三幀。
- PlaybackService.kt 約 344–357 恢復時已有 spectrumWanted 分支，但缺少 CMD_SPECTRUM 約 459–465 的 visualizer 檢查。統一偏好、可見性、前後台、可觀測 PCM 及播放狀態；測關閉設定再暫停恢復不會重新抓取、開啟設定恢復自動繼續、退頁及鎖屏停 FFT。確認服務與畫面狀態一致。
- 交叉淡化用兩段自製測試訊號離線檢查重疊、峰值和交接。補狀態機測試，驗證暫停、換歌、下一首不重頭、無雙計數、無殘音。保留真機聽感待驗，不能因此略過自動化。
- 合成 100、1000、10000 首測試曲庫，批量寫臨時資料庫，用合成文字及 sidecar 測快取、索引、搜尋，記錄暖機、樣本數及 P50/P95。JVM、模擬器與實機分開，不使用虛擬延時作實測。大量測試不要生成一萬段長音檔。
- 清點正式 UI 硬編碼文案並遷移到 stringResource 或平台資源，覆蓋簡中、繁中、英文、無障礙及複數。輸出遷移前後剩餘數和合理例外。檢查大字體和設定行佔位。保留字體授權及動態歌詞回退，補可選字體包的真實安裝／校驗／移除流程，無發布來源時先支援使用者自選本機字體。
- 原 debug 增加 104783 bytes，native libraries 57112008 bytes。用同一 release 配置及裝置規格比較 ABI 分包、原生庫、DEX、字體、資源及快取。先量再改，不刪編解碼器，不把 AAB 大小當安裝大小。交可重跑腳本和實際前後數值。
- 繼續拆 MainActivity，讓 shared 核心由正式路徑調用，保留已完成隊列和 KMP 測試。網易雲無授權只阻擋對應線上項，其餘做隔離、失敗、帳戶切換及 release 排除測試。逐項更新原 32 項驗收表，保留舊結果與新證據。
- 收尾重新跑 :app:testDebugUnitTest :shared:jvmTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest 及可用 release 任務。回覆第一部分放圖及 ZIP，第二部分列通過／失敗／受阻及證據。沒有設備不能當作全部工作的停止條件。現在開始，無需重新向我複述要求。
