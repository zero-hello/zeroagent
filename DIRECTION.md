# ZeroFlow UI 設計取捨

## Google 生態

舊版對照為 `deliverables/v2.6.3/screenshots/google-workspace-select-services-dark.png`。保留七項服務說明、逐項授權、已綁定的帳號與解除連結動作。

用繁體中文與 393dp 視窗開啟比對 `google-workspace-explore-{1,2,3}-dark.png`。第一案用一張帳號卡集中說明與登入動作，服務以平面清單呈現。第二案把視覺重量移到服務清單，停用控制先搶走目光。第三案全部攤平，登入區和服務清單的邊界不夠清楚。

採用第一案。帳號卡承擔視覺焦點，服務維持原有的標題與說明。停用切換鈕與文字保有可辨識度，並保持整列可點以提示登入。窄窗放大字型時，切換帳號與解除連結可自然分行。

## 供應商與主題

比較 `brand-exploration-inline`、`brand-exploration-stacked`、`brand-exploration-trailing`。採用同列狀態與模型數量，兩者更容易一起讀取。三行版讓列表變長，右側獨立標籤則拆開了狀態與模型數量。主題頁保留色彩與互動音效設定，移除外部字體管理。方向圖在首批實作後才成功渲染。

## Agent 瀏覽器

比較 `agent-browser-direction-{1,2,3}-dark`。採用狀態置頂，完整保留手機寬度給預覽，並讓展開動作固定出現在網址旁。預覽優先版把網址與入口推到底部，雙欄版壓縮了網頁畫面。檢視器沿用同一個 WebView，收合時保留最終預覽與最後一步。
