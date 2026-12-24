---
name: glasmio-full-system
description: 修改 ZeroAgent 的介面、材質、互動、手勢、佈局、效能或發版時必讀。提供 Glasmio 全倉原樣匯入、元件索引、圖層隔離、備份及驗收規則。
---

# ZeroAgent 介面維護

## 動工前

先讀專案 AGENTS.md。大規模 UI 重構或美化前，確認分支、工作樹、未提交資料及來源樹。為該次基準建立永久 Git 備份分支與標籤，另存尚未提交的工作，核對能還原後才改動。保留 backup/pre-glasmio-full-migration 及 pre-glasmio-full-migration。

## 唯一原始碼來源

液態玻璃、AGSL、Backdrop、UI 元件與對應手勢、觸覺、物理和設計 Token 全部直接使用 https://github.com/NEORUAA/Glasmio 。凡有原生實作，必須查閱並原封不動導入，禁止手寫替代品、猜測、估算或重造輪子。不得修改光學、配色算式、取樣、回彈或形變。應用端僅適配資料、生命週期、可讀性、品牌與平台相容性。缺少等價功能時記錄差距，禁止假冒上游實作。

- 原始碼完整放在 vendor/glasmio/。本次上游提交為 07832192ffc83ca268d17aa97f5efbde59a4ae33，子樹為 c90f4179ed44a6004014800da5c9722257c84d6f。更新時核對 Git ls-tree 的全部路徑、模式、blob 和授權。執行本目錄的 verify.py 比對索引和工作樹。同步更新本檔與檢查器基準。
- settings.gradle.kts 掛載六個模組。根 build.gradle.kts 與 gradle/glasmio/ 僅處理 SDK、ABI、NDK、Python 和符號封裝。sample 供查閱，禁止把示範應用程式、測試或工作流程當產品入口。

## 呼叫地圖

| 模組 | 先查檔案和 API | 使用位置 |
| --- | --- | --- |
| glasmio-core | GlasmioTheme、GlassTokens、GlasmioTypography、GlasmioMotion.spring | ZeroTheme、Theme、GlassPreferences、ZeroMotion |
| glasmio-glass | GlassBackdrop、GlasmioBackdropHost、GlasmioBackdropProvider、GlassSurface、InteractiveHighlight、HorizontalControlGesture、DampedDragAnimation、render/ | ZeroGlassPipeline、FrostedChrome、ZeroAgentContainers、VoicePanel |
| glasmio-ui | GlassButtons、GlassControls、GlasmioSliderTrackConfiguration、GlassBottomBar、IosMenus、IosAlerts、IosSheets、IosTextSelection、GlasmioMessageBubble | ZeroControls、ZeroFields、PageDocks、ZeroLiquidBottomBar、ZeroLiquidActionMenu、ZeroAgentAlertDialog、聊天與設定 |
| glasmio-scaffold | GlasmioScaffold、GlasmioNavigationScaffold、navigation/IosNavigationMotion | 頂底欄與 RouteActivity 的進出及預覽 |
| glasmio-preference | Preference、PreferenceDialogs | 設定項與偏好彈窗 |
| glasmio-icons | SfSymbol、GlasmioIcons、SfComposeIcon | 介面符號。保留 ZeroAgent 鈷藍 Z/0 品牌資產 |

## 圖層、手勢與驗收

- 將可捲動底圖放 sampledContent，按鈕、文字與欄位放兄弟 overlayContent。控制項不可取樣正在繪製它的圖層。使用官方 CanvasBackdrop 隔離內嵌控制項。跨視窗只傳遞官方相容的來源。離頁移除輸入、焦點和取樣註冊。
- 只傳遞語意值與點擊回呼。GlasmioNavigationBar、GlasmioSwitch、GlasmioSlider、GlasmioSegmentedControl 和 GlasmioIconButton 自行處理拖曳、震動與回彈。禁止再加縮放或拖曳控制器。位置、進度下沉至 draw 或 graphicsLayer，不讓整頁逐幀重組。不逐幀建立 Shader、Brush 或 RenderEffect。禁止降畫質換效能。
- Dialog 有固定深灰遮罩及高可讀底板。內容 Sheet 使用不透字底板和原生拖曳條。選單不可蓋住觸發鈕。展示標題、彈窗或大卡片不自由漂移。
- 核對圓形父層裁剪、鍵盤、安全區、實測浮欄高度及末項留白。分頁共用一個選取來源並保存個別狀態。檢查快切、取消返回、深淺模式、窄屏與大字。
- 保留雙低眩光、鈷藍 Z/0 內外一致、Hey Zero、模型和 llama.cpp 原有差異。禁用 App Designer Pro，禁止生成圖片、截圖、影片、錄影、拼圖與抽幀。只用程式、文字日誌及效能資料驗證。
- versionCode 遞增一，版本末位 0–9 逢九進位。以 -Xmx3072m --no-daemon --max-workers=2 依序跑完整單元測試及 arm64-v8a、x86_64 Release。逐庫核對 ZIP 與 ELF 16 KB、移除除錯符號、resources.arsc 未壓縮且 4-byte 對齊、原憑證 v2/v3、來源和 APK 敏感掃描。核對 main 與 dev 來源樹、SHA256SUMS.txt 及回下載，禁止變動歷史附件。
