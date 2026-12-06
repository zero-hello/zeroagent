# Google 生態的 Android OAuth 設定

## 多帳號連接器

「我的 → 應用程式 → Google 連接器」提供 Gmail 與 Google Calendar。每個服務先選讀取或管理權限，再由 Chrome Custom Tabs 開啟 Google 同意畫面。設定 Android OAuth 用戶端時，啟用它的自訂 URI 方案，在 Git 忽略的本機 `local.properties` 填入 `GOOGLE_OAUTH_CLIENT_ID`。若要在進階設定切換到第二個 Android 用戶端，在建置前以 `GOOGLE_OAUTH_OVERRIDE_CLIENT_ID` 登記其回呼方案。兩個用戶端都需對應安裝的套件名稱及簽章。

回呼驗證 URI、一次性 state 與 PKCE。每個服務和 Google 帳號的授權各自存放，登入身分及權杖以 Android Keystore 加密。連接器只列出權杖實際具有的權限。若同一個動作有多個可用帳號，工具呼叫需帶入 `account_email`。在既有的無前景核准模式下，排程可列出與讀取已授權的資料。寄信、垃圾桶及行事曆修改仍需使用前景聊天工具及其核准流程。

授權詳情可解除帳號在此裝置的 Gmail 與 Calendar 連線。如果 Google 撤銷失敗，頁面會告知使用者前往 Google 帳號管理授權。Google Cloud 未啟用 API、帳號不在測試名單、簽章不符或服務端拒絕回呼時，連線不會標示成功。

## 其他 Google 服務

在 ZeroAgent 開啟「設定 → 擴充服務 → Google 生態」，先選擇要使用的服務，再由 Android 的帳號選擇器和 Google 同意畫面完成授權。聊天室的「＋」與「擴充功能」會顯示目前啟用的服務數量。初次啟動時未連結任何帳號，Google 工具保持停用。

## Google Cloud 設定

1. 在 Google Cloud 專案配置 OAuth 同意畫面。測試階段先將測試帳號加入允許名單。
2. 建立類型為 **Android** 的 OAuth 用戶端。套件名稱填寫該 APK 的 `applicationId`，憑證指紋填寫該 APK 實際使用的簽章 SHA-1。Debug 和正式版簽章不同時，各自建立用戶端。
3. 依使用範圍啟用 Gmail API、Google Calendar API、Google Drive API、Google Tasks API、People API、Google Docs API、Google Sheets API 與 YouTube Data API v3。在 Google Auth Platform 設定已用到的資料範圍，並依實際使用者類型完成 Google 要求的驗證。
4. 在有 Google Play 服務的 Android 裝置使用已登記的 APK 進行同意及撤銷測試。若 Google 回傳開發者設定錯誤，核對套件名稱、簽章及同意畫面設定。

## 自訂 OAuth 用戶端

ZeroAgent 使用 Google Identity `AuthorizationClient` 取得即時權杖。Google Play 服務會依呼叫 App 的識別及簽章辨識 Android 註冊。自建或自簽版本可以在自己的 Google Cloud 專案登記該版本的套件與 SHA-1。`requestOfflineAccess(serverClientId)` 適用於另行部署的伺服器交換流程，使用 Web 用戶端 ID 和伺服器保存的憑證。APK 內的即時權杖流程使用 Android 註冊，也不會保存 OAuth 權杖或用戶端密鑰。
