# ZeroAgent 原始碼與授權聲明

ZeroAgent 由 Zero 維護。本產品修改自既有 AGPL-3.0 原始碼，匯入基準 commit 為 c6525a3b4f7611fca2ab965c9537d326ee4d8f9c。

原始著作權聲明與第三方授權仍保留在各自的來源檔和授權文件中。LICENSE 是未修改的 GNU AGPL 第 3 版原文。產品名稱與維護者資訊不代表原始著作權轉移，也不宣稱 Zero 是所有原始程式碼的作者。此文件不主張另有書面授權或權利轉讓協議。

本次產品版本為 v3.3.9（versionCode 81）。第三方依賴的下載座標與舊資料辨識碼可能保留原有識別字，以確保可重現建置與資料相容；它們不是 ZeroAgent 的產品品牌或官方雲端服務。

## 產品功能與第三方邊界

系統數位助理與選用的本機「Hey Zero」待機隨 v3.3.9 發布。產品 Web 伺服器已退役。一般原生語音通話、TTS、AI API 網路連線及 OAuth 本機回呼仍有各自用途。

內建終端機使用 Android 系統 Shell，畫面沿用 Termux terminal-view／terminal-emulator 元件，不要求安裝 Termux App，也不將其描述為 Termux 官方產品。保留其 GPL 與既有第三方授權檔案；基本資訊工具 sysinfo 是本專案的 Shell 函式，並非 neofetch／fastfetch。模型權重與其他元件保留各自來源與授權。歷史 PRoot 來源查核資料保留於下方，不代表目前終端機使用 Linux rootfs。


## 數位助理的第三方元件

- [sherpa-onnx v2.0.4](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.4) 採用 Apache-2.0。Android AAR 靜態連結 ONNX Runtime（MIT）。建置時由 `app/build.gradle.kts` 核對 AAR 的 SHA-256，離線建置可用 `-PsherpaAar` 指向同版檔案。
- [GigaSpeech 離線關鍵字模型](https://github.com/k2-fsa/sherpa-onnx/releases/download/kws-models/sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2) 使用壓縮包內 README 所列的 Apache-2.0。模型由使用者選擇下載或匯入，未隨 APK 發送。`WakeModelStore.kt` 記錄來源、版本、壓縮包及各檔案 SHA-256。
- Apache Commons Compress 1.27.1（Apache-2.0）用於讀取官方模型包。語音轉文字與朗讀依設備上的 Android 系統服務提供。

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

ZeroAgent v3.2.2 的浮動控制項採用以下四個來源。完整授權隨 APK 存放於 `assets/third-party/` 的各專案目錄，改寫的渲染程式碼保留上游著作權與來源。先前版本的第三方紀錄保留於對應的 Git 版本。

### Glasmio

[NEORUAA/Glasmio v0.1.6](https://github.com/NEORUAA/Glasmio/tree/611819ef9d62a65ebe7cff01275d234a450bf958) 採 Apache-2.0，Copyright 2026 NEORUAA。授權與其他作者聲明見 [LICENSE](vendor/glasmio/LICENSE) 及 [THIRD_PARTY_NOTICES.md](vendor/glasmio/THIRD_PARTY_NOTICES.md)。APK 另附 `glasmio/LICENSE` 及 `glasmio/THIRD_PARTY_NOTICES.md`。

- v3.4.3 依上述 v0.1.6 提交直接取回 `InteractiveHighlight.kt`、`HorizontalControlGesture.kt` 與 `NavigationTabMotion.kt`。`GlassControls.kt` 的 `GlasmioSwitch`、`GlasmioSlider`、`GlasmioSegmentedControl` 使用上游的位移、按壓、透鏡與繪製順序。僅保留開關交由父列處理輸入的選項，並為滑桿提供既有推理色帶插槽。`CapturedPress.kt` 將鎖定表面的指標輸入接回 `gestureModifier`。`IosMenus.kt` 支援一般選單指定底板色。`GlassSurface.kt`、`GlassBottomBar.kt` 與其餘五個鎖定檔保留 ZeroAgent `4180e75f` 原檔。
- `vendor/glasmio/glasmio-core` 的 GlassAppearance 使用 ZeroAgent 主題，出廠霧化設為 0%。
- `glasmio-glass` 提供 GlasmioBackdropHost、GlassSurface、NativeGlassMipPyramid、NavigationGlassFilter、NativeGlassCompletion、NavigationNativeUnion、NativeControlLens 和液態選單距離場。ZeroAgent 調整共同錄製、霧化端點、Regular 文字區的原生 min/max 與局部 mip 採樣、手勢觀察與亮度節流。`NativeControlLens.kt` 對滑桿、開關和分頁分別調整既有 AIR 位移場的軌道取樣，Switch 和 Slider 仍使用零前景色散。
- `glasmio-ui` 提供導覽、Switch、Slider、分段控制和 V2 選單。ZeroAgent 改裝分頁提交時機、觸控動態、色彩、按壓與選單錨點。`glasmio-scaffold` 保留捲動縮合及尾端搜尋按鈕，另加固定欄位的背景宿主。`glasmio-preference` 保留偏好元件。Gradle 使用專案 SDK 與 Compose 版本。符號解析器獨立使用 `glasmio-icons:0.1.4`。
- `glasmio-glass/src/main/cpp/liquid_menu_sdf.cpp` 來自同一提交。兩種架構皆以 Android.mk 從 C++ 原始碼建置 `libglasmio_liquid_menu_sdf.so`，連結時指定 16 KB 頁面對齊。

### 互動與光學移植

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass/tree/28df770f7a7b4e5aec58b3a27e4e242c72739625) 採 Apache-2.0，Copyright 2025 Kyant。Glasmio 內含 Backdrop 2.0.1 的錄製與效果節點。比對 [2.0.1](https://github.com/Kyant0/AndroidLiquidGlass/tree/65ab177e90e5c1d8c62e70cf7755841982da65f6) 與 kmp 後，`render/RuntimeShader.kt` 採用 kmp 的 Android 色彩長整數與 Skia Extended sRGB 轉換。`InteractiveHighlight.kt`、`GlassSurface.kt`、`GlassBottomBar.kt` 和 `NavigationTabMotion.kt` 沿用上游標註的手勢來源，對照 LiquidButton、LiquidBottomTabs 和 DampedDragAnimation 的按壓、預覽和放手提交。授權見 `androidliquidglass/LICENSE`。
- [styropyr0/PrismalAGSL v1.0.7](https://github.com/styropyr0/PrismalAGSL/tree/43145e6d509b969536cce12e46a2fef153f81034) 採 MIT，Copyright (c) 2026 Saurav Sajeev。與 [master](https://github.com/styropyr0/PrismalAGSL/tree/a5d466c64b8b3195b083b6ef5630a27dcf9b3794) 對照，`render/DrawBackdropModifier.kt` 採用 PrismalAdaptiveLuminance 的 600 ms 取樣間隔，保留單次 16 × 16 背景探針。API 分級沿用無 RenderEffect、RenderEffect、RuntimeShader 三段能力界線，應用程式最低支援 API 31。`NavigationGlassGeometry.kt` 將內壁寬度限制在短邊半徑 39%。授權見 `prismalagsl/LICENSE`。
- [Abdullajon1881/LiquidGlass](https://github.com/Abdullajon1881/LiquidGlass/tree/72ad05c49628ea2270116b2943629cd81c0cc496) 採 Apache-2.0，版本依 gradle.properties 為 1.0.0。`NavigationNativeUnion.kt` 對照 liquidglass-core 的 GlassUniforms 和 GlassMath，限制八個形狀並保留 Glasmio 依夾角加權的平滑最小值。`NativeGlassCompletion.kt` 移植 LiquidGlassShaders 的觸控高斯隆起和漸層抖動，適配高密度採樣及預乘透明度。授權見 `liquidglass/LICENSE`。
