# 專案架構

## v3.4.3 玻璃與控制項

- `4180e75f` 的七個鎖定檔由 AGENTS.md 列管。ZeroGlassPipeline 直接委派 GlassSurface，CapturedPress 只負責點擊介面與指標橋接。ZeroLiquidBottomBar 和 PageDocks 共用 GlasmioNavigationBar。NavigationTabMotion、InteractiveHighlight 和 HorizontalControlGesture 取自 Glasmio v0.1.6，來源及介面差異見 SOURCE_NOTICE.md。
- ZeroGlassCustomizer 和 ComposerEffortCard 共用 GlasmioSlider。ZeroLiquidActionMenu 的按鈕選單不取得來源形變，面板與文字同層呈現。SettingProviderDetailPage 排除實際 ActionDock 範圍，RouteActivity 只在 GettingStarted 頁向 ZeroAgentToaster 和引導內容提供共用通知高度。

## v3.4.2 回覆與控制項

- GenerationRequestExecutor 將 GenerationAccepted 當作請求的本機標記。AIRequestInterceptor 只在收到成功回應後通知，離線推論則由已就緒的 provider 通知。未經攔截器的輸出可由首個回傳事件接手。
- AgentReply 的暫時節點只在 ChatVM 的顯示資料流存在。ReplyReceipt 將有效文字或思考內容對應的使用者 ID 寫入 UIMessage.receivedUserId，ChatList 依目前分支讀取。舊訊息缺少欄位時不補推已讀。
- ZeroGlassPipeline 將命中區保留在外層，TetheredControl 只移動繪製面。對話、彈窗及選單不再使用整面拖曳。首頁的排程訂閱與三份捲動狀態由 AgentHubPage 持有。

## v3.4.1 控制項、返回與離線喚醒

- 介面材質接入由 `ZeroGlassPipeline.kt` 的 GlassRole 管理。FrostedChrome.kt 只向 ModalControlPlane 提供不含前景的底板。Glasmio 的 GlassRelief.kt 和 PanelDrag.kt 負責邊緣光及浮動面板上緣拖曳。
- RouteActivity.kt 透過 NavDisplay 處理原生返回。AgentHubPage.kt 的分頁進場只保留當前內容。單聊排序讀 Room 的 isPinned，未建檔時使用 Assistant.pendingHubPin，群組使用 AgentGroupStore。
- DisplaySetting 為通知 UI 和 ChatService 的共同資料來源。WakeModelStore.kt 接受 AppScope 下載任務，SherpaWakeEngine.kt 在暫存目錄建立實際串流驗證模型。

## v3.4.0 介面、對話與更新

- 頂欄與內容底板由 `ZeroAgentContainers.kt`、`FrostedChrome.kt`、`ZeroAgentAlertDialog.kt` 統一管理。首頁固定三項導覽使用 `ZeroLiquidBottomBar.kt`，HDR 顯示輸出位於 `ui/display/HdrOutput.kt`。Glasmio 透鏡與光學基準見 AGENTS.md。
- `PrimaryAgentChat.kt` 綁定聊天室識別碼。未設定模型時延後新增空白資料列，`ChatService.kt` 依綁定的 Agent 還原會話，`ChatPage.kt` 在進入時引導選模。
- `UpdateChecker.kt` 送出唯一的 WorkManager 工作並在前台監看完成狀態。`UpdateDownloadWorker.kt` 管理前景通知及暫停重試，`SignedUpdateInstaller.kt` 和 `VerifiedUpdateCache.kt` 負責續傳、檔案與簽章查驗。
- `ZeroAgentLanguagePolicy.kt` 與 `locales_config.xml` 一起維護語言標籤。修改顯示文字時保留各語系相同的格式參數。

## v3.3.9 數位助理與光學

- 系統從 `res/xml/voice_interaction_service.xml` 找到 `voice/ZeroVoiceInteractionService`。使用者選定預設助理、允許錄音、啟用待機並安裝模型後才開啟 `SherpaWakeEngine`。`VoiceGate` 互斥管理待機、互動與試聽。
- `ZeroVoiceInteractionSessionService` 建立 `ZeroVoiceInteractionSession`，由 Session 管理 Compose 視窗、生命週期與 `VoiceTurn`。隱藏時停止收音、回覆與朗讀，並依當前偏好恢復待機。
- `LiveRecognition` 和 `VoiceEndpoint` 處理系統逐字辨識與停頓。`VoiceTurn` 經 `ChatService.sendVoiceMessage` 使用既有預設模型與權限政策。`SystemSpeech` 使用系統引擎，`SmartSystemTtsVoiceSelector` 選擇同語言且品質達 HIGH 的已安裝語音。
- `WakeModelStore` 只接受符合 SHA-256 的 GigaSpeech 通用版壓縮包與指定檔案。來源與固定版本見 `SOURCE_NOTICE.md`。
- `ZeroGlassPipeline` 管理頁面取樣和控制項。`GlassSurface`、`NativeGlassRefraction`、`NavigationGlassFilter`、底欄透鏡與強度映射沿用 v3.3.2 原始碼。彈窗、模型 Sheet 與 `VoicePanel` 共用 `ZeroGlassSurface`，光學基準見 `AGENTS.md`。分頁內容由 `AgentHubPage` 選取單一可見頁。

## v3.3.0 系統入口與工具路由

- `VisualQuestionTile` 進入獨立的 `VisualQuestionActivity`。系統授權後，`VisualCaptureService.captureOnce` 交付一張畫面並停止投影。選區先換算回原圖座標，自由圈選只複製輪廓內的像素。這條路徑直接使用供應商的圖文請求，不建立對話、不掛載工具、不接觸記憶，也不把圖片寫入檔案。
- `SystemAssistActivity` 使用 `QuickChatPanel` 和既有的對話服務。工具仍經過使用者核准與執行前重查。外部啟動參數不會代使用者送出指令。
- `data/ai/tools/ToolRegistry.kt` 彙整本機工廠、公開指標、Android 動作及情境工具。`RegistryRouter.kt` 限制動態掛載數量。純運算可用 `invoke_tool` 執行，其餘工具依原名稱經由授權流程調用。執行 `ToolRegistryTest.exportEveryRegisteredToolAndVerifyRoundTrip` 可重新產生及讀回 UTF-8 清冊。
- `diagnostics/DeviceResources.kt` 提供資源讀值。前景視窗的 `LocalModelGuard.Host` 處理本機模型載入前的提醒，實際的載入門檻由注入 llama.cpp 供應商的策略檢查。
- 模型推理能力由 `ReasoningCapabilities.kt` 與個別供應商協定決定。語音清理見 `data/voice/Rambler.kt`。聊天指令分級見 `ShellRisk.kt`，卡片僅供檢視與複製。

## 浮動控制與診斷

- Glasmio 的 `CapturedPress` 管理按壓與放手容差，導覽與滑桿共用 `HorizontalControlGesture`。材質分流見 `ui/designsystem/glass/ZeroGlassPipeline.kt`。
- `ui/components/ui/UserContactAvatar.kt` 共用個人頭像，僅在引導及個人檔案開放選圖。`TopNotice.kt` 與 `ZeroAgentToaster.kt` 處理頂部通知。
- `ui/pages/developer/DiagnosticsPanel.kt` 管理監測、檢視和匯出。HUD 跟隨主視窗生命週期。`data/ai/AIRequestInterceptor.kt` 只在開發模式及請求記錄開啟時保留最多 32 筆記憶體摘要，停用時清空。

## 系統輪廓

ZeroAgent 是以 Jetpack Compose 與 Material 3 Expressive 建構的 Android 應用程式。聊天、設定、供應商管理及工作區都由 App 內的 Compose 畫面提供。OAuth 登入可短暫使用 loopback callback 接收授權回覆；App 不提供可由瀏覽器連線的產品 Web 伺服器。

```mermaid
flowchart TD
    UI[Compose / ChatVM] --> CHAT[ChatService]
    BG[排程 / 自動化 / 子代理] --> CHAT
    CHAT --> LOOP[GenerationLoop]
    LOOP --> PROVIDER[ai Provider]
    LOOP --> TOOLS[工具與核准]
    CHAT --> REPO[Repository / Room]
    LOOP --> MEMORY[情境記憶]
    PROVIDER --> REMOTE[遠端端點]
    PROVIDER --> LOCAL[local-llm / llama-cpp]
```

圖中是主要責任流向，不代表 Gradle 相依圖。實際 Gradle 邊界以 `settings.gradle.kts` 及各模組 `build.gradle.kts` 為準。

## 模組與修改位置

| 位置 | 責任 | 修改注意事項 |
| --- | --- | --- |
| `app` | Compose UI、聊天協調、Repository、Room、工具、排程、記憶與原生語音通話 | 多數產品功能仍在同一 module；先找 feature package，不要讀完整 app |
| `ai` | 共用訊息／串流型別、模型設定、provider 請求與解碼 | 協定處理放這裡；設定表單不應承擔協定差異 |
| `local-llm` | 本地模型目錄、下載、執行引擎契約與 LiteRT | 與平台 ABI、下載完整性及模型能力一起驗證 |
| `llama-cpp` | llama.cpp 適配、JNI、記憶 embedding／SQLite native 支援 | JNI 改動需重建對應 ABI；`native/llama.cpp` 是第三方子模組 |
| `search` | 搜尋與抓取服務適配 | 與手機瀏覽器自動化工具分開理解 |
| `speech` | 語音相關共用實作 | 原生通話與 TTS 另有 app 接線；獨立系統助理已移除 |
| `workspace` | shell、rootfs、工作區檔案操作 | 主機及 Android POSIX 語義有差異，見模組測試文件 |
| `oauth` | OAuth 流程與相關帳戶接線 | 勿把 token／使用者資料寫入日誌或 fixture |
| `common` | 跨模組基礎工具 | 不應反向依賴 app 功能 |
| `document`、`highlight` | 文件／富文字與語法高亮相關支援 | 修改訊息呈現仍需追到 app 的 richtext 元件 |
| `material3` | 主題／色彩支援 | `material-color-utilities` 是第三方子模組 |
| `locale-tui`、`trace-cli`、`scripts` | 本地化、協定 trace 與維護工具 | 不是手機上的主要執行路徑 |

`app` 依賴其餘 Android 模組；`ai` 依賴 `common`，`local-llm` 對外提供 `ai` 型別，`llama-cpp` 依賴 `ai`／`local-llm`。不要為縮短檔案，立即增加新的 Gradle module；先建立可獨立測試的 Kotlin 責任邊界。

## 聊天責任分工

- `ChatVM` 是 UI 的狀態及操作接線，不擁有背景生成生命週期。
- `ChatService` 協調會話、工作、佇列、對話更新、儲存與壓縮觸發；既有呼叫者沿用同一入口。
- `ConversationCompactionCoordinator` 使用服務提供的會話鎖管理 request view 與來源邊界；`ConversationCompactionGenerator` 負責摘要生成及保存前校驗。
- `ChatToolFactory`／`ChatToolSources` 組裝工具及來源。生成與重跑有刻意保留的差異，不能合成一個失去語義的旗標集合。
- `GenerationLoop` 管理單回合模型與工具的交替、訊息發送及核准等待；模型請求與工具執行元件承擔具體步驟。
- `ConversationToolApproval` 是初次提案、人工續跑與執行前重查的共同閘門；收據只在記憶體中存活。
- `GenerationPlatformEffects` 把 overlay、自動返回與截圖清理從核心流程隔開，但不改變 Flow 起訖或 run owner。

## 資料與設定

`SettingsStore` 使用 DataStore 保存設定，`Settings` 與 provider／model 型別提供執行時值。模型編輯規則在 `data/provider/ProviderSettingEditor.kt`，表單在 `ui/pages/setting`。編輯規則、序列化兼容與執行協定是三個不同責任。

對話由 Repository／Room 保存。完整歷史與壓縮摘要分別保存：摘要只替換送給模型的 request view，不能刪掉原訊息。手動記憶與情境向量記憶也有不同資料與生命週期，修改前先讀對應 repository／manager 及測試。

## 依賴注入與擴充

Koin 接線從 `app/.../di/AppModule.kt` 與 `DataSourceModule.kt` 開始。現有 `ChatService → LocalTools → SubAgentEngine → ChatService` 以子代理延遲解析服務打斷建構循環；新增依賴時應理解這個原因，不要用全域查找掩蓋更多循環。

新增 provider：先在 `ai` 實作協定與解碼測試，再接能力與設定 UI。新增手機工具：先定義名稱、schema、執行與核准政策，再接來源組裝、能力限制及 UI；子代理與 headless 不應自動取得互動使用者才有的權限。

網頁讀取由 `WebExtractTool` 接到 `RenderedWebReader`。讀取器只向公網取得內容，使用隔離的 WebView 在本機排版並擷取可見文字。支援圖片的模型可收到首屏預覽。站內樣式和圖片受讀取上限約束，網頁腳本和跨站素材不會載入。

## 已知待整理區域

供應商表單、DoctorChecks、PreferencesStore 與 Markdown／MarkdownNew 仍有較大檔案。Markdown 兩條路徑目前分別處理 AST 與含 HTML 的內容，不能僅依名稱刪除其一。本輪先處理聊天核心，後續依實際修改熱點逐項拆分。
