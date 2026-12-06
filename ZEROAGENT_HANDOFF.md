# ZeroAgent v1.9.9 交接

使用者已於 2026-11-19 授權開始此版。1.9.9／code 32／minSdk 31。

- 正式 checkout F:/ZeroAgent；大型快取／隔離建置仍復用 E:/ZeroAgentBuildTemp/source-v198 與 gradle-output-v198，路徑尾碼不代表 APK 版本。
- 不更改普通 HEAD／index。發布以當前私人 main 為基底，限定本輪變更檔案，使用 repo 外專用 index／objects。
- 簽章與 GitHub 憑證從 repo 外載入，禁止列印或提交。不得誤用 origin。
- GitHub 分段附件清理已完成；收據在 E:/ZeroAgentBuildTemp/v199-release-cleanup/receipt.json。保留既有正式版本，不補造不存在的歷史版。
- 本輪修正記憶路由、目前供應商圖片生成、Root 共用授權、終端縮放與共用 M3E 動畫；詳見 docs/V1_9_9_DELIVERY.md。
- 單一 Gradle、單 worker；同步完成後才建置。禁止對實體手機安裝，禁止真實付費帳戶驗收。
- 建置／測試／發布狀態以 PROGRESS.md 及本版交付報告為準。尚未驗收的實機視覺、Root、GPU 與供應商帳戶不宣稱完成。

## 最終建置與交付
- 最終正式雙 ABI APK、必要 lint、簽章、版本與資源驗證通過；96 項聚焦測試全部通過。
- 最終主要輸入指紋：b9b16ff16699ed214035863fd70992a7a3bf56baaa9926b3697893dbff44b47d。
- 交付位置 E:/ZeroAgent/deliverables/v1.9.9；私人 main 與標籤使用隔離來源樹發布，已正式發布到私人倉庫 v1.9.9，Release ID `450817845`；來源 commit `fdae8c27eb0b629078c7ddf015e8ec331b184ff0`。八個遠端附件的大小與 SHA-256 均與本機一致，`SHA256SUMS` 已逐筆核對。發布網址：https://github.com/zero-hello/zeroagent-private/releases/tag/v1.9.9。v1.9.9 標籤保留於 APK 對應來源；此後只更新發布狀態文件。
- 仍無裝置／實帳戶驗收，不宣稱所有畫面與外部服務已驗收。
