# ZeroAgent 工作規則（使用者最新指示）

最後更新：2026-12-21
適用範圍：`E:\ZeroAgent` 這個 checkout。若與 `AGENTS.md` 的舊規則衝突，以本文件的使用者最新指示為準；其餘產品、建置、資料兼容與資安規則仍沿用 `AGENTS.md`。

## 一、Zero Agent UI 設計規則

1. 所有介面與發布工作先讀取並遵守 [.agents/skills/mochi-compose-ui-system/SKILL.md](.agents/skills/mochi-compose-ui-system/SKILL.md)。feice11/mochi-compose 是唯一預設元件庫，排除 mochi-nothing，材質僅允許 MochiGlassStyle.Frosted；不可恢復退役的 ZeroFlowUI 或玻璃強度設定。Glasmio 僅限原生開關及無文字、微放大置中圖標的導航欄，按鈕一律使用 Mochi。僅允許庫內必要的 backdrop:1.0.6、capsule:2.1.3、shapes:1.2.1；ZeroAgent app 層對 Kyant 零直呼，禁止直接 import、全名呼叫或宣告依賴。不可魔改上游核心或重建玻璃與互動物理。
2. UI 調整維持現有資料流。AI、Realtime、LiteRT、網路、Room、Repository、UseCase、ViewModel 核心流程和工具核准順序沿用原本設計。
3. Android 選字、桌面捷徑、磁貼和桌面小工具只負責開啟既有對話或語音。外部文字先顯示為引用，按送出後才進入對話流程。
4. 既有工具存取設定仍保存，授權撤銷、執行前重查和舊設定相容規則仍適用。
5. 驗收需記錄實際執行的測試、APK 檢查及裝置操作。缺少底層能力時，以現有功能為準並記錄差異。

## 二、每次修改的交付流程

1. 修改前先確認目前版本、branch、`git status` 與工作區狀態；不要覆蓋使用者未提交的變更。
2. 每次修改都要：
   - 執行相關單元測試與編譯。
   - 建置正式簽署、不可偵錯的 Release APK（arm64-v8a 與 x86_64 分開交付）。
   - 驗證 APK metadata、簽章、SHA-256、內含資源與版本號。
   - 將 APK、`SHA256SUMS`、交付報告放到 `E:\ZeroAgent\deliverables\vX.Y.Z\`。
3. 全部驗收後，只發布到 Zero 指定的正式倉庫 `https://github.com/zero-hello/zeroagent`：
   - 發布前核對上一版正式 Release 所在的倉庫、目標分支及公開範圍。
   - 每個版本建立 GitHub Release。
   - Release 標題只使用：`ZeroAgent vX.Y.Z`，不要加英文後綴。
   - Release 詳細描述使用繁體中文。
   - 上傳對應的已簽署 APK 與校驗檔。
4. 憑證、Token、簽章私鑰、`.env`、模型權重及快取不得提交、發布或列印。只上傳核對過的正式發行附件。
5. GitHub token 存放於 repo 外的 `E:\AndroidTools\secrets\zeroagent-github.env`；只在發布時讀取，不寫進專案。

## 三、版本規則

- 本輪起點為 `v2.2.6`，Android `versionCode` 為 41。全部變更通過驗收後才調整版本，以 `app/build.gradle.kts` 與 GitHub 正式發行紀錄為準。
- 依變更內容選擇版本，維持 Android `versionCode` 遞增。
- 不要沿用上游產品版本。

## 四、建置環境

- JDK 21：`E:\AndroidTools\jdk-21`
- Android SDK：`E:\AndroidTools\windows-sdk`
- Gradle：使用專案 wrapper，最多兩個 worker、`--no-daemon`、限制記憶體。
- 不要同時啟動多個 Gradle；建置前先確認沒有殘留進程。
- minSdk 固定 31，不要提高。

## 五、進度記錄

- 專案根目錄的 `PROGRESS.md` 是本輪進度來源。
- 每次有實際進展、決策變更、測試結果或阻塞，都要更新 `PROGRESS.md`。
- 不要只在對話裡說完成；以實際 build、APK 與 Release 證據為準。

## 六、本輪五階段工作

1. 安全與隱私：用 Android Keystore 保護 Room 的 SSH 密碼與私鑰、Settings DataStore 的供應商金鑰。核對 Telegram 舊憑證的實際狀態，保留退役清理及備份排除。限制明文 HTTP，維持授權的本機連線。逐一核對敏感權限、使用時請求與授權狀態，加入權限總覽與風險說明。
2. 啟動、資料庫與維護：縮減 `ZeroAgentApp` 冷啟動負擔。把大筆附件及工具輸出移至應用程式私有檔案，以輕量查詢支援清單，驗證遷移和備份後移除 32 MB CursorWindow 依賴。匯出 AgentDefinition 與 UsageLedger 的 Room schema。整理退役路由、Web 程式、崩潰紀錄與舊產物，更新專案文件。補回 PR 和 push 的 JVM 測試與 Android Lint。
3. 資料與渲染重構：分離聊天佇列、排程、附件和重試邏輯；依類別拆分 Doctor 檢查；分離瀏覽器和本機工具的 schema 與 handler；依領域拆分偏好設定；共用依供應商能力決定的欄位定義；在保留 AST 與 HTML 解析路徑的前提下共用 Markdown 渲染元件。
4. 介面：使用 Mochi 主題的形狀與動態；工具時間軸摘要預設摺疊；設定、供應商、記憶抽屜加入大螢幕雙欄；新增初次設定卡和可收合的指令與工作區檔案快捷列。
5. 功能：子代理進度面板與單獨取消、訊息分支切換、Context 使用率與 `/compact`、工作區文字 Diff 與安全還原、可掃碼匯入與匯出供應商／MCP／角色 Prompt 結構。匯出範本必須排除金鑰、授權標頭與憑證。

## 七、所有工作留在 E 槽

- 專案、工具、快取、暫存、建置輸出、簽章與匯出皆使用 E 槽。建置前核對 Java、Gradle、Kotlin、Android SDK、原生工具與測試工具的實際讀寫目錄。遇到無法遵守的工具就停止該工具並記下原因。
- 空間不足時先盤點，再壓縮舊版建置與 APK，或清理已確認可重建的暫存。先核對解析後的路徑、符號連結與唯一副本。保護既有使用者資料、未提交變更、簽章及必要離線快取。記錄清理前後的磁碟空間。

## 八、修改與驗收底線

- 先讀 `AGENTS.md`、`docs/architecture/OVERVIEW.md`、`docs/engineering/CHAT-ARCHITECTURE.md`、`docs/engineering/UI-UX-POLISH.md`。先確認狀態擁有者與現有資料格式，再修改。沿用第一節的 Mochi 規則。
- 保持 `ChatService` 公開入口、現有資料庫與備份相容性，保留工具核准及 `ConversationToolApproval` 先保存再執行的順序。執行前重查權限。遷移要能重試，保留舊資料的讀取與錯誤處理。跨檔案寫入需要考慮中斷、回復及並行操作。
- 以小批次修改。每個階段或子任務先跑聚焦測試、編譯與 Lint，通過再進下一個階段。Gradle 同時只跑一個建置，使用 `--max-workers=2`。測試資料一律使用假憑證。
- 允許分派小範圍的子代理工作。共用的寫入位置和建置需依序執行。完成後核對最終變更、正式簽章、兩個 ABI、版本及校驗值，再發布並回讀遠端驗證。
- 進度與改進報告用簡單繁體中文。列出完成項目、主要檔案、實際測試、發布結果與未驗證項目。依實際結果更新 `PROGRESS.md`。保留授權聲明，不把測試、建置或歷史交付當成本輪實機驗收。
