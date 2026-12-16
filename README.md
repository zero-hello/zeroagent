# ZeroAgent

ZeroAgent 是由 Zero 維護的 Android AI 助理。你可以使用自己的模型服務，或下載相容的本機模型。支援文字聊天、附件、即時語音、記憶管理與內建終端機。

**原始碼版本 v3.3.0 · versionCode 72 · Android 12 以上**

[下載最新正式版 APK](https://github.com/zero-hello/zeroagent/releases/latest) · [AGPL-3.0 授權](LICENSE) · [來源與第三方聲明](SOURCE_NOTICE.md)

## 開始使用

1. 從發行頁選擇 `arm64-v8a` 或 `x86_64` APK，依 Android 指示安裝。
2. 在「設定 → 供應商」連線到模型服務，或在本機模型頁瀏覽 Hugging Face 的公開 GGUF 模型。
3. 回到聊天選擇模型。你可以貼上文字或圖片、加入相容附件，或使用 Android 的分享選單。

## 外觀

新安裝與首次升級到 v3.3.0 時，液態玻璃強度預設為 85%。在「設定 → 外觀與高級材質」調整 0% 柔和至 100% 極致強效，透鏡與高光會即時變化。Android 13 以上使用 AGSL，Android 12 使用 RenderEffect。

底欄支援輕點選頁，按住拖曳時只預覽，放開才切換。「對話」、「團隊」和「我的」各自保留位置。個人頭像預設為人像剪影，Agent 預設為鈷藍 ZeroAgent 圖示。兩者都可從系統相簿選擇圖片。

## 介面與模型

- 調整返回預覽、分頁與彈出視窗的轉場，根分頁仍可按住預覽、放開切換。依 Android 版本與硬體能力啟用顯示與即時進度功能。
- 聊天室「＋」可調整模型和推理等級。在供應商的個別模型設定中勾選可用等級及預設值。沒有可用等級時顯示「無」。
- Rambler 可清理混合語音中的贅詞。Shell 指令依風險分色呈現。
- 本機模型載入前會檢查可用記憶體、電池溫度與熱節流。選擇忽略玻璃提醒後，可在開發者選項重置。

## 工具與快速問答

- 從快速設定加入「ZeroAgent 視覺問答」。授權擷取後圈選或框選範圍，按「詢問」才會把選區傳給畫面列出的模型。畫面與回答只保留在這次浮窗中，與聊天紀錄和記憶隔離。
- 內建工具清冊收錄 1,407 項，包含 945 項世界銀行公開指標查詢與 462 項其他功能。每次搜尋最多掛載 6 項，實際可用範圍取決於裝置、權限及帳戶。
- 可從系統助理入口打開精簡面板。透過搜尋掛載工具，涉及權限的操作沿用對話核准流程。
- 開發者選項分成五區，加入資源監測、光學調整、工具檢視、推理與工具追蹤。

## 聊天與記憶

- AI 回覆逐段浮現。可在「設定 → 趣味功能」開啟貓咪掌印。Android 移除動畫時，文字直接顯示。
- ZeroAgent Lab 提供記憶抽屜。啟用後可查看、修改或刪除記憶。關閉抽屜會保留既有資料。
- 可選的情境記憶使用本機 Embedding 模型。下載時會顯示已下載大小與總大小。相關記憶片段可能隨聊天請求交給你選擇的模型服務。

## 模型與工具

- 支援多家模型服務與自訂 API。可用模型、費用、推理與圖片功能依供應商、帳戶以及模型而異。
- 公開網頁可排版後讀取，支援圖片的模型可查看首屏預覽。需要登入或由頁面腳本產生的內容可能無法讀取。
- 裝置診斷工具可讀取 Android 版本、記憶體、省電與溫度等級、網路狀態和顯示設定。精簡裝置狀態只在相關聊天中使用。詳見 [對話規範與 Gemini 安全設定](docs/CHAT_POLICY.md)。
- 本機模型頁可搜尋 Hugging Face 的 GGUF 目錄並逐頁瀏覽。相容檔案、記憶體與裝置架構會影響安裝與執行。
- 內建終端機使用 Android 系統 Shell。Root、Shizuku 與手機工具須依 Android 或對應權限管理程式授權。

## 更新與安裝

下載更新時可在 App 內查看進度。允許通知後，也可在通知列查看。ZeroAgent 會驗證更新的套件與簽章，再交給 Android 安裝。發行頁提供完整 APK 與 SHA-256 校驗檔。

## 從原始碼建置

在 GitHub 選擇 **Fork**，下載你的副本。使用 JDK 21、Gradle Wrapper 和專案指定的 Android SDK 與 NDK r28c（28.2.13676358）。本地 Glasmio 模組會從 C++ 原始碼建置選單距離場。一般開發可先建置可偵錯版本。

```sh
./gradlew :app:assembleDebug --no-daemon --max-workers=2
```

建置前先執行 `git submodule update --init --recursive`。發行自己的 APK 時，請使用自己的簽章，並透過 `ZEROAGENT_SIGNING_PROPERTIES` 指向倉庫外的簽章設定。不同簽章無法直接覆蓋安裝，切換前請先備份資料。

如需自行建置 OAuth 功能，請在未納入版控的 `local.properties` 設定自己的相容 OAuth 用戶端。Google 連接器使用 `GOOGLE_OAUTH_CLIENT_ID`，其他登入分別使用 `CODEX_OAUTH_CLIENT_ID`、`GROK_OAUTH_CLIENT_ID`、`GEMINI_OAUTH_CLIENT_ID` 與 `GEMINI_OAUTH_CLIENT_SECRET`。GitHub 發行版不會內嵌 Gemini OAuth client secret，請使用 Gemini API Key。舊的 Gemini OAuth 登入與更新權杖需要本機開發版及自備憑證。Gmail／Calendar 的 Google 連接器使用獨立的授權流程。

ZeroAgent 採 [GNU Affero General Public License v3.0](LICENSE)。第三方元件沿用各自的授權。
