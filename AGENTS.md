# ZeroAgent 開發入口

## 範圍與導航

先確認 `git status --short`、目前分支及 repository root。父目錄可能有多個 worktree，搜尋及編輯限本 checkout。

- 文件索引：`docs/README.md`
- 模組與擴充：`docs/architecture/OVERVIEW.md`
- 聊天修改入口：`docs/engineering/CHAT-ARCHITECTURE.md`
- 狀態、鎖、取消及保存：`docs/architecture/CHAT-LIFECYCLE.md`
- Agent 搜尋與修改：`docs/engineering/AGENT-GUIDE.md`
- 測試層級：`docs/engineering/TESTING.md`
- 權限與獨立審查：`docs/engineering/PERMISSION-REVIEW.md`

只讀任務相關章節及實作／測試。日常程式搜尋限相關模組 `src/main` 與測試，避免讀入 vendor、字典、壓縮 JS、lockfile、build 產物或含圖片的巨大 trace。

## 技術與命令

Android／Kotlin／Compose、Koin、Room、DataStore。產品 Web 伺服器與前端已退役；實際工具版本以 Gradle 設定為準。

使用 JDK 21、已設定的 Android SDK 與專案 wrapper。聚焦測試：

```powershell
.\scripts\verify_chat_architecture.ps1 -Mode Focused
.\gradlew.bat :app:testDebugUnitTest --tests '*StreamingConversationPersistenceTest' --no-daemon --max-workers=2 -PzeroAgentAbi=x86_64
```

完整驗證見 TESTING.md；不要同時啟動多個 Gradle。裝置驗證先確認專用序號；不能以歷史報告當成本次結果。

## 修改契約

保持 ChatService 的公開入口、資料庫／備份兼容及 coroutine 生命週期。先理解狀態擁有者，再抽出責任；避免新增第二份會話、持久化鎖或核准收據。

工具執行保留執行前重查、hardline／headless 限制及 executionStartedAt 的先保存後執行順序；取消繼續傳遞。壓縮只修改送給模型的 view，不刪原始歷史。

改動附上相關行為測試並更新架構導航。不要把重構混入產品版本、依賴升級或正式發布；不得提交憑證、簽章私鑰、使用者資料及建置產物。

## 目前產品與交付規則

本輪工作範圍以 WORK_RULES.md 為準，實際驗證結果記於 PROGRESS.md。

- 使用者與維護者為 Zero；正式 checkout 是 E:\ZeroAgent，工具、快取、暫存、簽章與來源備份放在 E:\AndroidTools。所有工作寫入限 E 槽。保護使用者既有工具、私人資料與未提交變更。
- 本輪起點是 v2.2.6、versionCode 41，minSdk 固定 31。後續版本由使用者指定，versionCode 必須遞增；不要沿用上游版本。
- App 名稱為 ZeroAgent。Jetpack Compose 介面使用 ZeroFlow UI，採用 Zero Design System。共用元件、語意色彩、圓角和動態以 WORK_RULES.md 為準。
- 系統預設語音助理與選用的 Hey Zero 離線喚醒由 `voice/` 維護，待機預設關閉。產品 Web 伺服器、子代理設定檔及設定中的翻譯／圖片／影片入口已退役。保留一般通話、TTS、Agent 核心、對話圖片生成、AI API 與 OAuth 回呼。
- 模型提示詞與生成參數屬於模型設定；ZeroAgent 是顯示品牌，不自動注入模型身分。能力依實際協定、端點、模型與裝置提供，未知能力不當成支援。
- 保存工具存取模式與使用者授權；Root 必須重新確認實際權限有效。保留撤銷、執行前重查、headless 限制及先保存再執行的順序。
- 內建終端機與 Agent 指令使用 Android 系統 Shell，不要求安裝外部 Termux App；保留第三方授權與來源證據，缺口如實標示。
- 保留原始版權、AGPL 與第三方聲明，來源記於 SOURCE_NOTICE.md。產品維護者資訊不取代原著作權。

## UI／UX

**永久鎖定**　`v3.3.2` 液態玻璃 AGSL 著色器與光學參數已定案封存（公開提交 `4180e75f`，本機等價提交 `172dd2444`）。除非使用者明確點名要求，未來任何版本更新嚴禁自行調整、重校或重寫折射、強度映射、透色、模糊、高光、邊框、底色透明度與透鏡取樣。新增玻璃元件直接共用原版材質。

**互動原碼規則**　凡需新增或修正液態玻璃互動功能，一律直接查閱並移植 `Glasmio` 倉庫原碼，嚴禁模型自行猜測重寫。記錄所用提交、檔案及函式。`GlassSurface.kt`、`NativeControlLens.kt`、`NativeControlLensOptics.kt`、`NavigationGlassFilter.kt`、`NavigationGlassGeometry.kt`、`NativeGlassRefraction.kt`、`GlassBottomBar.kt` 須維持 `4180e75f` 原檔，介面相容調整放在呼叫端。

延續現有 ZeroFlow 排版、字體、動效及 Android 安全區。依使用者指定的裝置、驗收方式與輪數執行。

## 驗證與發布

- 每次修改交付都需相關測試、新建正式簽署且不可偵錯的 Release APK；arm64-v8a 與 x86_64 分開交付，核對版本、ABI、簽章、SHA-256、Manifest 及資源。
- 一次只跑一個 Gradle。所有本機 wrapper 指令加上 `--no-daemon --max-workers=2`，沿用 `gradle.properties` 的 3072 MB heap 與 384 MB metaspace 上限。用 `-PzeroAgentAbi=arm64-v8a` 或 `-PzeroAgentAbi=x86_64` 逐一建置，上一個程序退出後再啟動下一個。啟動前確認既有程序與日誌。
- 另有裝置驗證需求時，使用既有 Android13_API33／API 33／x86_64 AVD；不得新建、wipe、覆寫 recovery snapshot 或安裝實體手機。測試前停建置，測後還原原狀態。缺少 Windows 工具或硬體時如實記錄。
- 不使用真實 API 金鑰或付費服務進行測試；fixture、編譯與 APK 驗證不代表實帳戶、音訊、Root、GPU 或實機 UI 已驗收。
- 多人分工僅依使用者當輪明確指示安排。主代理負責核心整合、測試、建置與發布。
- 發布完整對應來源到唯一授權倉庫 `https://github.com/zero-hello/zeroagent`，正式 Release：draft=false、prerelease=false、make_latest=true；標題僅用 ZeroAgent vX.Y.Z，說明使用繁體中文，附 APK、校驗檔與真實交付報告。
- 發布一律明確指定 `https://github.com/zero-hello/zeroagent.git`，不得操作其他倉庫。維持正式倉庫的既有可見性。發布不含提交商店或安裝實體手機。
- 憑證、token、.env、簽章私鑰、模型、使用者資料、快取與建置產物不得提交來源或放進 Release；GitHub token 與簽章設定只從 repo 外載入，不列印。
- 每次實際進展與限制更新 PROGRESS.md；逐項驗收與本輪交接一併記於 PROGRESS.md。未執行或未通過的驗證不能標示完成。
