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

本版使用下列介面來源。完整授權隨 APK 存放於 `assets/third-party/` 的各專案目錄，改寫的渲染程式碼保留上游著作權與來源。先前版本的第三方紀錄保留於對應的 Git 版本。

### Glasmio

[NEORUAA/Glasmio](https://github.com/NEORUAA/Glasmio/tree/07832192ffc83ca268d17aa97f5efbde59a4ae33) 使用 Apache-2.0。Copyright 2026 NEORUAA。來源樹為 c90f4179ed44a6004014800da5c9722257c84d6f。開關、導航及共用後端的子集見 [vendor/glasmio](vendor/glasmio/)，包含原作者、第三方聲明與授權。APK 另附 third-party/glasmio/LICENSE 及 THIRD_PARTY_NOTICES.md。

- 保留 core、glass、icons、ui。從 GlassControls.kt 擷取開關及依賴，GlassBottomBar.kt 僅調整空標籤與置中圖標；底欄共用原生 SDF，未替換折射與彈簧。
- [建置適配](gradle/glasmio/) 使用宿主 SDK、NDK、官方 SFCompose 圖示封裝程式及上游 liquid_menu_sdf.cpp。兩個 ABI 都指定 16 KB 原生連結對齊。依賴 SFCompose 0.1.2，詳見上游圖示模組與 [第三方授權](vendor/glasmio/THIRD_PARTY_NOTICES.md)。
- 過往版本的獨立玻璃庫授權見對應版本；現用 Glasmio 衍生程式保留上游第三方聲明及捕捉管線授權。

### Mochi Compose

[feice11/mochi-compose，d26eb259807aa6c4154eec2c76f7cd193d2555c5](https://github.com/feice11/mochi-compose/tree/d26eb259807aa6c4154eec2c76f7cd193d2555c5)，Copyright 2026 mochi-compose contributors。採用 [Apache-2.0](vendor/mochi-compose/LICENSE)，保留 [第三方聲明](vendor/mochi-compose/THIRD_PARTY_NOTICES.md)。本地來源排除選用的點陣外觀模組及專用資產，並從範例、建置、測試與說明檔移除對應接入。Android 與共用元件實作依照上游保留。由 :mochi-android 直接編譯正式來源，作為應用程式預設元件庫。庫內底層依賴為 backdrop 1.0.6、capsule 2.1.3、shapes 1.2.1。
