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
- 獨立語音助理、Hey Zero 背景喚醒、產品 Web 伺服器、子代理設定檔及設定中的翻譯／圖片／影片入口已退役。保留一般通話、TTS、Agent 核心、對話圖片生成、AI API 與 OAuth 回呼。
- 模型提示詞與生成參數屬於模型設定；ZeroAgent 是顯示品牌，不自動注入模型身分。能力依實際協定、端點、模型與裝置提供，未知能力不當成支援。
- 保存工具存取模式與使用者授權；Root 必須重新確認實際權限有效。保留撤銷、執行前重查、headless 限制及先保存再執行的順序。
- 內建終端機與 Agent 指令使用 Android 系統 Shell，不要求安裝外部 Termux App；保留第三方授權與來源證據，缺口如實標示。
- 保留原始版權、AGPL 與第三方聲明，來源記於 SOURCE_NOTICE.md。產品維護者資訊不取代原著作權。

## UI／UX 必用技能：App Designer Pro

凡涉及 ZeroAgent 的 UI／UX（畫面、共用元件、排版、文案、導覽、動效及互動），開工前必須讀取本機 App Designer Pro 的 `SKILL.md` 與該步驟相關的 `references/` 檔案。套用下列 Android 轉譯規則，這些規則優先於技能原文的預設工具與視覺建議。

技能入口：`E:\AndroidTools\private-skills\app-designer-pro\original\App Designer Pro\app-designer-pro\SKILL.md`。完整原件與 ZIP 備份留在 Git 倉庫外，禁止將付費套件內容納入提交或發行附件。

1. **Android 實作與驗收**：使用既有 Jetpack Compose 與 Roborazzi／Robolectric 純 JVM 截圖測試渲染設計方向及成品。跳過 Mac／iOS 專屬指令、字體設定及原技能的 Chrome／Playwright 與模擬器渲染流程。全程沿用 ZeroFlow Typography：Manrope 用於拉丁字母、數字與標題，Noto Sans TC 用於中文，JetBrains Mono 用於程式碼、終端機與 Token 數據。
2. **維持 ZeroFlow UI**：沿用 Zero Design System 的黑白灰階、低對比細線、淡橄欖綠狀態點、共用元件與彈簧過渡。深色表面以 `#0B0B0B`、`#141414`、`#1C1C1C` 分層，一般細線維持白色約 8%–12% 的透明度，避免疊套有框容器。保留 Android 導覽與安全區等原生行為，略過原技能的彩色主題、花俏插畫、Liquid Glass、動態取色與 Material 3 Expressive 預設外觀。
3. **三方向比較與獨立視覺審查**：先用相同的真實情境或代表性測試資料，渲染核心受影響畫面的三個設計方向，在品牌規範內比較版面、資訊密度、主要焦點與互動，於 `DIRECTION.md` 記錄取捨後再正式實作。重設既有畫面時先保留改版前截圖及必須保留的功能清單。指派一位未參與設計或實作的 Visual Critic 子代理，沿用同一位完成各輪審查。評論員必須依 `references/slop.md` 與 `references/critique.md` 逐張開啟實際 PNG，查核資訊階層、對齊、裁切、對比、排版與文案，並用 ZeroFlow 品牌規範及 Android 原生行為解讀評分。保留各輪截圖，在 `CRITIQUE.md` 記錄評分、問題及修正結果。依 `critique.md` 進行至少兩輪審查。未達門檻或仍有缺陷時打回修正、重拍並重審。若達到技能的迭代上限，記錄未通過項目，不得標示已驗收。

## 驗證與發布

- 每次修改交付都需相關測試、新建正式簽署且不可偵錯的 Release APK；arm64-v8a 與 x86_64 分開交付，核對版本、ABI、簽章、SHA-256、Manifest 及資源。
- 一次只跑一個 Gradle。所有本機 wrapper 指令加上 `--no-daemon --max-workers=2`，沿用 `gradle.properties` 的 1536 MB heap 與 384 MB metaspace 上限。用 `-PzeroAgentAbi=arm64-v8a` 或 `-PzeroAgentAbi=x86_64` 逐一建置，上一個程序退出後再啟動下一個。啟動前確認既有程序與日誌。
- 依上方規則以純 JVM 完成 UI／UX 截圖驗收。另有裝置驗證需求時，使用既有 Android13_API33／API 33／x86_64 AVD；不得新建、wipe、覆寫 recovery snapshot 或安裝實體手機。測試前停建置，測後還原原狀態。缺少 Windows 工具或硬體時如實記錄。
- 不使用真實 API 金鑰或付費服務進行測試；fixture、編譯與 APK 驗證不代表實帳戶、音訊、Root、GPU 或實機 UI 已驗收。
- UI／UX 的 Visual Critic 依上方規則指派。其他多人分工僅依使用者當輪明確指示安排。主代理負責核心整合、測試、建置與發布。
- 發布完整對應來源到唯一授權倉庫 `https://github.com/zero-hello/zeroagent`，正式 Release：draft=false、prerelease=false、make_latest=true；標題僅用 ZeroAgent vX.Y.Z，說明使用繁體中文，附 APK、校驗檔與真實交付報告。
- 發布一律明確指定 `https://github.com/zero-hello/zeroagent.git`，不得操作其他倉庫。維持正式倉庫的既有可見性。發布不含提交商店或安裝實體手機。
- 憑證、token、.env、簽章私鑰、模型、使用者資料、快取與建置產物不得提交來源或放進 Release；GitHub token 與簽章設定只從 repo 外載入，不列印。
- 每次實際進展與限制更新 PROGRESS.md；逐項驗收與本輪交接一併記於 PROGRESS.md。未執行或未通過的驗證不能標示完成。
