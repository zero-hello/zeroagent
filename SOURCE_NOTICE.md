# ZeroAgent 原始碼與授權聲明

ZeroAgent 由 Zero 維護。本產品修改自既有 AGPL-3.0 原始碼，匯入基準 commit 為 c6525a3b4f7611fca2ab965c9537d326ee4d8f9c。

原始著作權聲明與第三方授權仍保留在各自的來源檔和授權文件中。LICENSE 是未修改的 GNU AGPL 第 3 版原文。產品名稱與維護者資訊不代表原始著作權轉移，也不宣稱 Zero 是所有原始程式碼的作者。此文件不主張另有書面授權或權利轉讓協議。

ZeroAgent v3.2.0（versionCode 66）後的本次產品版本為 v3.2.1（versionCode 67）。第三方依賴的下載座標與舊資料辨識碼可能保留原有識別字，以確保可重現建置與資料相容；它們不是 ZeroAgent 的產品品牌或官方雲端服務。

## 產品功能與第三方邊界

獨立系統語音助理、背景喚醒與產品 Web 伺服器已退役。一般原生語音通話、TTS、AI API 網路連線及 OAuth 本機回呼仍有各自用途；舊資料的相容處理不代表重新提供已移除功能。

內建終端機使用 Android 系統 Shell，畫面沿用 Termux terminal-view／terminal-emulator 元件，不要求安裝 Termux App，也不將其描述為 Termux 官方產品。保留其 GPL 與既有第三方授權檔案；基本資訊工具 sysinfo 是本專案的 Shell 函式，並非 neofetch／fastfetch。模型權重與其他元件保留各自來源與授權。歷史 PRoot 來源查核資料保留於下方，不代表目前終端機使用 Linux rootfs。


## 情境記憶的第三方元件

- SQLite 3.54.1 官方 amalgamation：<https://www.sqlite.org/2026/sqlite-amalgamation-3540100.zip>，公有領域；原始標頭保留於 native memory/vendor。
- sqlite-vec v0.1.9：<https://github.com/asg017/sqlite-vec>，MIT／Apache-2.0；MIT 授權附於 native memory/vendor。此處 VSS 代表 Vector Similarity Search，使用 vec0 進行真正 SQLite 餘弦 KNN。
- multilingual-e5-small：<https://huggingface.co/intfloat/multilingual-e5-small>，MIT；下載版為 TwinSunsLLC 的 Q8_0 GGUF，固定 revision 與 SHA-256 寫入 MemoryManager。模型權重獨立下載，不包含在 APK 或原始碼庫。


## PRoot 原生產物的來源證據

四個既有 PRoot exec／loader 原生檔案已逐 byte 核對上游 rikkahub commit `f4508dfac2255cf83e75859a8fe37dd7da6778a3` 的 raw 產物。逐檔 URL 與 SHA-256，以及同版本 Termux source tag／recipe 的查核資料保存在 `docs/licenses/proot-reference/`。目前只能確認二進位取得來源，尚不能確認該 binary 的完整對應原始碼、補丁、依賴及建置過程；本聲明和上游授權原文不代表已完成這部分授權封裝查核。


## 隨 APK 提供的介面字型

- Manrope、Noto Sans TC 與 JetBrains Mono 採用 SIL Open Font License 1.1，原文收錄於 `assets/licenses/`。
- Noto Sans TC 取自 Google Fonts `3be1884c48c3e45b52ecc725676a08f87776373e` 的 `ofl/notosanstc/`。`noto_sans_tc.ttf` 的 SHA-256 為 `864727D210D54F2537BBE23B3A839436C3992AF72DE9322AF5270897246BD44F`。


## Lottie 動畫元件

Lottie Android／Compose 6.7.1：<https://github.com/airbnb/lottie-android/tree/v6.7.1>，Apache-2.0。原始授權隨 APK 保存於 assets/third-party/lottie/LICENSE。
motion_empty、motion_success、motion_selection 是本次為專案建立的原創向量資源，沿用本專案 AGPL-3.0 授權；不是第三方插畫或模型生成影像。

## 高級材質

以下為本次對照的 Git commit。`glass/vendor` 代表 `app/src/main/java/me/rerere/zeroagent/ui/designsystem/glass/vendor`。標示「設計參考」的項目由 ZeroAgent 依既有 Compose 與 Glasmio 管線實作。其餘項目列出使用的依賴或改寫的來源檔，以及適用的授權。

### 依賴與移植

本次同步的九組來源共有十個倉庫。Glasmio 的工作樹更新至 `385758c3b526b30973e9b55d19663c006969b4d9`，核對了 `DrawBackdropModifier.kt`、`GlassShapeClip.kt` 與 `GlasmioMessageReactionBar.kt` 的變更。最後一項調整 Skia 路徑合併失敗時的輪廓保留方式，ZeroAgent 的選單使用 AGSL 平滑聯集。下列 Glasmio 提交保留實際移植基準，方便與 0.1.4 的編譯依賴對照。

- [NEORUAA/Glasmio](https://github.com/NEORUAA/Glasmio/tree/4e40d2b5a7a8208653ff3920432d6e471f72fdc7) `4e40d2b5a7a8208653ff3920432d6e471f72fdc7`，Apache-2.0。使用 Glasmio 0.1.4 的 `LayerBackdrop`、`drawBackdrop`、`nativeControlGlass` 和文字選取元件。從 `glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/render/` 下的 `effects/Lens.kt`、`optics/GlassSdf.kt`、`optics/NativeGlassRefraction.kt` 移植著色器綁定、圓角解析與透明度處理到 `glass/vendor/Glasmio*.kt`。本次重寫輪廓、斜率、三色折射和手勢控制。導覽列也參考 `glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/NavigationTabMotion.kt` 與 `GlasmioTabBar.kt` 的逐幀速度濾波、透鏡中心定位及取樣。授權全文隨 APK 收錄於 `assets/third-party/glasmio/LICENSE`。
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass/tree/28df770f7a7b4e5aec58b3a27e4e242c72739625) `28df770f7a7b4e5aec58b3a27e4e242c72739625`，Apache-2.0。Glasmio 內含其背景擷取與效果節點。`glass/vendor/KyantVibrancy.kt` 移植 `backdrop/src/commonMain/kotlin/com/kyant/backdrop/effects/ColorFilter.kt` 的飽和度矩陣。導覽列參考 `app/src/commonMain/kotlin/com/kyant/backdrop/catalog/components/LiquidBottomTabs.kt` 的圖層位移與速度形變。授權全文收錄於 `assets/third-party/androidliquidglass/LICENSE`。
- [styropyr0/PrismalAGSL](https://github.com/styropyr0/PrismalAGSL/tree/a5d466c64b8b3195b083b6ef5630a27dcf9b3794) `a5d466c64b8b3195b083b6ef5630a27dcf9b3794`，MIT，Copyright (c) 2026 Saurav Sajeev。`glass/vendor/SupplementalGlassFunctions.kt` 改寫 `Prismal/src/commonMain/agsl/rect_refraction_dispersion.agsl` 的角落權重及 `Prismal/src/commonMain/kotlin/com/styropyr0/prismal/effects/PrismalAdaptiveLuminance.kt` 的 Rec.709 亮度計算，用於限制高亮區的折射率差。授權全文收錄於 `assets/third-party/prismalagsl/LICENSE`。
- [Abdullajon1881/LiquidGlass](https://github.com/Abdullajon1881/LiquidGlass/tree/72ad05c49628ea2270116b2943629cd81c0cc496) `72ad05c49628ea2270116b2943629cd81c0cc496`，Apache-2.0。`glass/vendor/SupplementalGlassFunctions.kt` 改寫 `liquidglass-core/src/main/kotlin/dev/liquidglass/core/LiquidGlassShaders.kt` 的平滑聯集、按壓衰減及抖動。聯集同步混合梯度，按壓依元件短邊、觸點和速度改變曲面。授權全文收錄於 `assets/third-party/liquidglass/LICENSE`。

### 設計參考

- [shayann07/liquidglass](https://github.com/shayann07/liquidglass/tree/9effb52bcb9d36e8048666b935f9d4ac46b99b47) `9effb52bcb9d36e8048666b935f9d4ac46b99b47`，Apache-2.0。參考 `liquidglass/src/commonMain/kotlin/com/wexpa/liquidglass/GlassShaderSource.kt` 的超橢圓斜率與 Snell 偏移，使用三次方曲面與向量折射公式。`GlassTabBar.kt` 與 `GlassTabBarV3.kt` 的共用像素座標、分頁取整和速度伸縮用於底部導覽。
- [QWEA0/Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android/tree/09006632f03cd07eb5341a27b16175eee0fcd1ab) `09006632f03cd07eb5341a27b16175eee0fcd1ab`，MIT，Copyright (c) 2025-2026 pandadog。參考 `liquidglass/src/main/cpp/chromatic_aberration.h` 的分色折射率次序和 `liquidglass/src/main/java/com/example/liquidglass/ChromaticDispersionEffect.kt` 的邊界法線處理。ZeroAgent 在 AGSL 逐像素計算三條折射光線。
- [6xingyv/gaze-glassy](https://github.com/6xingyv/gaze-glassy/tree/09abeafec40e39568b90bc647cbc31815f30e525) `09abeafec40e39568b90bc647cbc31815f30e525`。`liquid/effect/src/commonMain/kotlin/com/mocharealm/gaze/glassy/liquid/effect/Shaders.kt` 檔頭標示 Apache-2.0、Copyright 2025 Kyant。參考其四象限半徑、軸向梯度與局部座標，以及同目錄 `GlassTransitionModifier.kt` 的模糊邊界預留，在 `ZeroGlassPipeline.kt` 以整數像素為取樣區保留空間。
- [fletchmckee/liquid](https://github.com/fletchmckee/liquid/tree/0c4ff808385e7a2962c4b68a7c210aa989702284) `0c4ff808385e7a2962c4b68a7c210aa989702284`，Apache-2.0。參考 `liquid/src/commonMain/kotlin/io/github/fletchmckee/liquid/internal/LiquidShader.kt` 的透明通道保護、實體像素抗鋸齒與雙向反光。各色光線共用綠色光線的透明度，輪廓外輸出透明。
- [Kashif-E/KMPLiquidGlass](https://github.com/Kashif-E/KMPLiquidGlass/tree/e046366f2981dd6883fa3cc3d9d4cea59a7928e5) `e046366f2981dd6883fa3cc3d9d4cea59a7928e5`，Apache-2.0。參考 `backdrop/src/androidMain/kotlin/com/kashif_e/backdrop/effects/Lens.kt` 的 RTL 圓角對應、半徑上限和一次性扣除取樣內距。`GlasmioSdf.kt` 解析 Compose 形狀，`GlasmioLens.kt` 在完整解析度上修正取樣原點。
- [chrisbanes/haze](https://github.com/chrisbanes/haze/tree/04dea1c4b8c883213de4ff64b262387ba9ae5473) `04dea1c4b8c883213de4ff64b262387ba9ae5473`，Apache-2.0，Copyright 2024 Christopher Banes and the Haze project contributors。參考 `haze/src/commonMain/kotlin/dev/chrisbanes/haze/HazeEffectNode.kt` 的來源範圍與輸出圖層邊界管理。`ZeroGlassHost` 保存頁面座標，`clampGlassSource` 在模糊前將跨界取樣限制在來源的像素中心。
