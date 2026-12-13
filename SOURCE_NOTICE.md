# ZeroAgent 原始碼與授權聲明

ZeroAgent 由 Zero 維護。本產品修改自既有 AGPL-3.0 原始碼，匯入基準 commit 為 c6525a3b4f7611fca2ab965c9537d326ee4d8f9c。

原始著作權聲明與第三方授權仍保留在各自的來源檔和授權文件中。LICENSE 是未修改的 GNU AGPL 第 3 版原文。產品名稱與維護者資訊不代表原始著作權轉移，也不宣稱 Zero 是所有原始程式碼的作者。此文件不主張另有書面授權或權利轉讓協議。

目前產品版本為 ZeroAgent v3.1.10（versionCode 66）。第三方依賴的下載座標與舊資料辨識碼可能保留原有識別字，以確保可重現建置與資料相容；它們不是 ZeroAgent 的產品品牌或官方雲端服務。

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

- Glasmio 0.1.4（<https://github.com/NEORUAA/Glasmio>，Apache-2.0）提供 LayerBackdrop、drawBackdrop、原生材質與控制項透鏡。最高解析度取樣、圓角形狀覆蓋與標籤獨立取樣皆透過這些元件完成。另從 `4e40d2b5a7a8208653ff3920432d6e471f72fdc7` 移植 `Lens.kt`、`GlassSdf.kt` 與 `NativeGlassRefraction.kt` 的光學程式至 `glass/vendor`，調整套件名稱、互動參數和色散強度。原文隨 APK 收錄於 `assets/third-party/glasmio/LICENSE`。
- AndroidLiquidGlass（<https://github.com/Kyant0/AndroidLiquidGlass>，Apache-2.0）提供 Glasmio 內含的 LayerBackdrop、drawBackdrop、blur 與效果節點。另從 `28df770f7a7b4e5aec58b3a27e4e242c72739625` 的 `effects/ColorFilter.kt` 移植 Vibrancy 色彩矩陣至 `KyantVibrancy.kt`，供預模糊後提鮮並依程度連續調節。原文位於 `assets/third-party/androidliquidglass/LICENSE`。
- PrismalAGSL（<https://github.com/styropyr0/PrismalAGSL>，MIT）在 `a5d466c64b8b3195b083b6ef5630a27dcf9b3794` 的 `rect_refraction_dispersion.agsl` 與 `PrismalAdaptiveLuminance.kt` 提供色散角落權重和 Rec.709 係數。移植至 `SupplementalGlassFunctions.kt`，以已預濾的 GPU 取樣計算亮度權重。原文位於 `assets/third-party/prismalagsl/LICENSE`。
- LiquidGlass（<https://github.com/Abdullajon1881/LiquidGlass>，Apache-2.0）在 `72ad05c49628ea2270116b2943629cd81c0cc496` 的 `LiquidGlassShaders.kt` 提供平滑聯集、按壓位移和雜訊抖動。移植至 `SupplementalGlassFunctions.kt`，將按壓衰減改成尺寸相對，並縮小雜訊以保留透明細節。原文位於 `assets/third-party/liquidglass/LICENSE`。
