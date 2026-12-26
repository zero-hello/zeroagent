---
name: mochi-compose-ui-system
description: 修改 ZeroAgent Compose 介面、材質、手勢、主題、UI 依賴或驗收 APK 時使用；涵蓋上游對照、資料相容與發布前邊界檢查。
---

# ZeroAgent 介面契約

## 動工條件

- 先讀 AGENTS.md、WORK_RULES.md 和工作樹狀態。大規模重構或美化前先為完整起點建立並核實 backup/<基準> 分支與 <基準> 標籤，另保存未提交與未追蹤原始碼及子模組差異。不得覆寫備份或帶入秘密。
- ZeroFlowUI 永久退役，禁止重新引入、重建、改名包回。唯一預設來源是 [feice11/mochi-compose](https://github.com/feice11/mochi-compose)。嚴格排除 mochi-nothing 及專用素材。核對上游 SHA、來源清單、授權和原檔差異；先找原生實作，禁止猜測參數、重造同款元件或重寫光學、動效與拖曳物理。

## 原始碼地圖

- vendor/mochi-compose/mochi-compose/src/{commonMain,androidMain} → :mochi-android → app/src/main/java/me/rerere/zeroagent/ui/mochi。上游範例和其他平台不放入 APK。MochiAppTheme.kt 使用 MochiTheme、ThemeController 和 mochiGlassMaterials；啟用材質必須是 MochiGlassStyle.Frosted，停用則使用 MochiMaterials()。禁止恢復玻璃強度、百分比、預覽及診斷覆寫，舊鍵由 JsonInstant 安全略過。
- 需要自訂半徑時從 `:mochi-android` 匯入 `app.zeroagent.mochi.mochiRoundedShape`。它只把 `MochiRoundedRectangle(radius)` 原樣交回為 Compose `Shape`，避免具體底層型別出現在 app 的 JVM 方法描述符。不可內聯，也不可在 app 直接繞過。同步查驗 app 類別的型別、方法與欄位引用。
- basic/：所有按鈕直接使用 MochiButton 或 MochiIconButton；表單、進度、單選、多選、聊天使用 MochiTextField、MochiSlider、MochiProgressRing、MochiSegmentedControl、MochiChip、MochiMessageBubble。優先選 list/MochiListRow、MochiListCard；保留 IME、富文字插槽、狀態擁有者與正式服務回呼。
- navigation/MochiTitleBar 自帶狀態列間距。ActionDialog、ActionMenu、PageScaffold 接 MochiDialog、MochiPopoverBox、MochiReactionBar、MochiSheet。訊息提示由 MochiToastHost 呈現。避免新增獨立選單或取樣層。
- 只有 NavigationBindings.kt 的 GlasmioSwitch 和 GlasmioNavigationBar 可用 vendor/glasmio。導航 SfSymbol 及共用渲染後端只供這兩者。傳入空 label、非空本地化 contentDescription，圖標微放大置中。不能用 Glasmio 的按鈕、頂欄、選單、卡片、浮層或其他控制項。
- 庫內必要例外僅限 io.github.kyant0:backdrop:1.0.6、io.github.kyant0:capsule:2.1.3、io.github.kyant0:shapes:1.2.1 及相同版本的平台變體。ZeroAgent app 零直呼：不得直接 import、全名呼叫、反射使用或宣告 Kyant；禁用其他第三方或自製玻璃庫。不得為移除核准依賴篡改兩庫核心。

## 每次驗收

1. RouteLayers 和 RouteScaffold 只在需要時掛載 rememberMochiBarBackdrop；mochiBackdropSource 只包底層，LocalMochiBackdrop 只交給兄弟前景。切換視窗、退出頁面時斷開來源。拖曳讀取留在繪製或圖層階段；不得每幀配置 Shader、Brush 或啟動整頁重組。保存列表和頁籤狀態，不複製選取來源。
2. 深淺低眩光、大字體、窄屏、RTL、IME、手勢與三鍵安全區。對話框均勻深灰遮罩，內容型 Sheet 使用實底與拖曳條；下載中防誤關。檢查命中區、外緣裁剪、最後列留白和彈層定位。禁拖整張資訊卡、標題或彈窗。
3. 維持鈷藍 Z/0 圖示，不還原圖示切換或內建頭像；保留 Hey Zero、KWS、TTS、資料庫、串流、已讀、更新及 llama.cpp 差異。禁 App Designer Pro、產圖、截圖、影片、抽幀、拼圖和錄影。只用文字證據。
4. 版號末位 0–9 逢九進位、versionCode +1。執行 :app:verifyMochiBoundary、完整 testDebugUnitTest、兩次 :app:assembleRelease；一次只跑一個 Gradle，-Xmx3072m --no-daemon --max-workers=2。核對 arm64-v8a / x86_64 每個 .so（含 Sherpa JNI）去除除錯符號且 ZIP / ELF 16 KB 對齊、resources.arsc 儲存且 4-byte 對齊、原憑證 v2/v3、原始碼與 APK 敏感資訊。未通過不得發布。
5. 僅在本次獲明確授權時發布到 zero-hello/zeroagent，先比對 dev/main 來源樹；只新增新版 Release 和雙 APK、SHA256SUMS.txt，逐件回下載驗算，嚴禁變更歷史附件。
