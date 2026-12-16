package me.rerere.zeroagent.data.ai.tools

/**
 * Contextual actions have no global executor: a chat binds these names to its current
 * Tool instances, retaining the assistant's deny list, credentials and approval callbacks.
 * A missing contextual binding is never routed to a fallback implementation.
 */
internal val sessionEntries: Map<String, RegistryTool> by lazy {
    val items = linkedMapOf<String, RegistryTool>()
    fun group(category: String, declarations: String) {
        for (row in declarations.trim().lines()) {
            val (id, title, body) = row.split(' ', limit = 3)
            val detail = body.substringBeforeLast(' ')
            val fields = body.substringAfterLast(' ')
            val risk = when {
                id in setOf("send_message", "search_tools", "invoke_tool", "tool_search", "tool_open", "get_time_info", "get_battery_status", "get_audio_info", "get_volume", "get_brightness", "get_android_platform", "get_device_memory", "get_network_health", "get_power_and_thermal_status", "get_display_configuration", "get_storage_info") -> "低・查詢"
                id.contains("delete") || id.contains("exec") || id.startsWith("run_") || id.contains("shell") || id.contains("install") || id.startsWith("send_") || id in setOf("termux_run_command", "eval_javascript", "mcp_set_tool_approval", "keyboard_type", "set_text", "notification_reply", "workflow_run", "workspace_run_background", "skill_get_content", "nfc_write_tag", "external_automation_add_trusted_package", "external_automation_set_enabled") -> "高・敏感操作"
                else -> "中・依授權執行"
            }
            check(items.put(id, RegistryTool(id, title, category, risk, "$detail。", fields, false)) == null)
        }
    }
    group("工具與對話", """
search_tools 工具搜尋 以繁中或英文檢索並掛載符合當前對話權限的工具 query、limit
invoke_tool 工具調用 依識別碼執行已掛載的純計算功能，受限動作需以原工具名稱另行呼叫 tool_id、arguments
tool_search 目錄查詢 查詢可載入的工具名稱、摘要與來源 query
tool_open 載入工具 將指定結構掛載至下一輪推理，可復原待審核動作 names
set_chat_theme 對話配色 套用目前聊天室可用的主題或恢復預設配色 theme*
send_message 對話進度 在目前聊天室顯示最多兩百八十字的進度更新 content*
ask_user 釐清需求 顯示提問卡片並等待使用者在對話回答 問題、選項
compact_context 壓縮上下文 只精簡後續推理使用的訊息內容，保留原始對話 焦點
get_time_info 現在時間 查詢裝置時區、當地日期及星期 無
memory_tool 記憶管理 依操作查詢或調整長期記憶 操作、內容、識別碼
memory_index 知識庫索引 列出已綁定的工作區知識文件 路徑
memory_read 知識庫讀取 讀取已授權目錄內的記憶文件 檔名
memory_write 知識庫更新 更新指定工作區的記憶文件 檔名、內容
update_agent_profile 編輯Agent 更新本角色的顯示名稱或指令 name、instructions
save_agent_memory 儲存角色記憶 將使用者指定的資訊存入本角色的私人記憶 content
delete_agent_memory 刪除角色記憶 依識別碼移除本角色的一筆記憶 記憶識別碼
create_agent_automation 建立角色排程 設定本角色定時執行的背景需求 提示、時間、標題
toggle_agent_automation 切換角色排程 啟用或暫停本角色的背景任務 任務識別碼、啟用狀態
delete_agent_automation 移除角色排程 刪除本角色的指定自動化任務 任務識別碼
""")
    group("無障礙與跨應用操作", """
tap 畫面點擊 透過無障礙服務點擊指定螢幕座標 x、y
long_press 畫面長按 在指定座標維持按壓手勢 座標、時長
swipe 畫面滑動 沿起點至終點執行多方向滑動 起點、終點、時長
read_window_tree 視窗結構 讀取目前視窗的無障礙節點樹以定位控制項 節點篩選、深度
find_node 尋找節點 依文字或識別碼定位畫面元素 文字、資源識別碼
click_node 點擊節點 對符合條件的無障礙元件執行點擊 節點識別碼
set_text 輸入文字 為可編輯節點設定指定文字 節點、文字
scroll 捲動頁面 使可捲動節點朝指定方向瀏覽 方向、節點
global_action 全域動作 執行返回、首頁、多工、通知欄、快捷設定、鎖定或電源選單 action
take_screenshot 擷取畫面 經裝置授權擷取可見且允許截圖的畫面 畫質
wake_screen 喚醒螢幕 請求點亮裝置螢幕而不繞過鎖定 無
launch_app 啟動應用 依名稱或套件啟動已安裝應用 應用名稱或套件
list_installed_apps 應用清單 列出系統允許查詢的應用程式 篩選條件
list_app_activities 活動清單 列出指定應用程式可用的活動入口 套件名稱
launch_activity 開啟活動 開啟目標應用程式的可用活動 套件、活動名稱
open_url 開啟連結 請系統用相容應用程式開啟網址 url
keyboard_type 鍵盤輸入 透過已授權輸入法在目前文字欄輸入文字 text
keyboard_read_field 鍵盤讀取 讀取目前允許輸出內容的編輯欄位 範圍
keyboard_press_key 鍵盤按鍵 模擬指定編輯按鍵 鍵碼
keyboard_delete 鍵盤刪字 刪除游標附近指定數量文字 字數
keyboard_clear 清空欄位 清除目前編輯欄位內容 無
keyboard_editor_info 編輯器資訊 查看焦點欄位的輸入類型與編輯設定 無
keyboard_set_cursor 設定游標 將文字游標移至指定字元位置 位置
keyboard_select_range 選取文字 設定編輯器的文字選取範圍 起點、終點
""")
    group("裝置診斷與硬體", """
get_android_platform 裝置平台 查詢 Android 版本、手機型號及支援的處理器架構 無
get_device_memory 記憶體 查看總量、可用記憶體和系統低記憶體旗標 無
get_power_and_thermal_status 電力與散熱 檢查省電模式與系統熱節流等級 無
get_network_health 網路健康 檢查網路是否通過驗證、按流量計費或須登入 無
get_display_configuration 顯示配置 查詢顯示尺寸、畫面密度與字型縮放 無
get_battery_status 電池診斷 讀取電量、充電狀態和電池資訊 無
get_audio_info 音訊診斷 列出目前音訊輸入、輸出及路由資訊 無
get_storage_info 儲存診斷 查詢儲存空間總量與剩餘容量 無
get_wifi_info 無線網路 查詢 Wi-Fi 連線及受權限保護的網路資訊 無
get_telephony_info 行動網路 讀取行動網路、電信業者與通話服務狀態 無
list_sensors 感測器清單 列出裝置支援的感測器與規格 無
read_sensor 讀取感測器 向指定感測器要求量測結果 感測器種類、等待時間
get_brightness 螢幕亮度 查詢亮度及自動調整模式 無
set_brightness 調整亮度 在已授權的裝置上調整螢幕亮度 亮度值
get_volume 讀取音量 查詢指定音訊通道的音量及範圍 通道
set_volume 調整音量 變更媒體、鬧鈴或指定通道的音量 通道、音量
set_torch 手電筒 控制相機閃光燈開關 開關狀態
vibrate 震動 依請求提供震動觸覺提示 時長
get_location 取得位置 在使用者允許下讀取目前裝置位置 精度、時限
verify_fingerprint 身分驗證 啟動系統生物辨識確認使用者身分 原因
nfc_read_tag 讀取NFC 感應 NFC 標籤並解析可讀資料 時限
nfc_write_tag 寫入NFC 將指定資料寫入鄰近可寫入的 NFC 標籤 資料
set_wallpaper 設定桌布 選取指定圖片作為裝置背景 圖片、目標
""")
    group("通訊與日常應用", """
clipboard_tool 剪貼簿 讀取剪貼簿或將文字寫入剪貼簿 操作、文字
text_to_speech 朗讀文字 使用語音合成朗讀指定內容 text
speech_to_text 語音轉錄 啟動語音辨識並回傳轉錄文字 語言
show_toast 畫面提示 在應用層顯示短訊息 文字
post_notification 建立通知 透過系統顯示一則通知 標題、內文
share 系統分享 透過 Android 分享選單選擇接收應用 文字或檔案
search_contacts 搜尋聯絡人 比對姓名或聯絡資訊尋找通訊錄項目 關鍵字
list_contacts 聯絡人清單 列出授權通訊錄中的聯絡人 筆數
list_call_log 通話紀錄 查詢已授權裝置的近期通話明細 筆數、類型
list_sms_inbox 簡訊收件匣 列出授權範圍內的近期簡訊 筆數
search_sms 搜尋簡訊 依關鍵字比對已授權簡訊 關鍵字、筆數
send_sms 傳送簡訊 在手機與系統允許下直接送出指定簡訊 號碼、內容
create_calendar_event 行事曆活動 將標題、時間及地點帶入系統行事曆 標題、起迄時間、地點
create_contact 新增聯絡人 將聯絡資訊帶入系統通訊錄 姓名、電話、電子郵件
send_email_intent 電郵草稿 開啟郵件應用並預填收件人與內文 收件人、主旨、內文
send_sms_intent 簡訊草稿 開啟簡訊編輯畫面預填收件號碼和內容 號碼、內容
open_wifi_settings Wi-Fi設定 開啟系統無線網路選擇與管理畫面 無
show_location_on_map 地圖導航 在地圖應用上定位指定地址或座標 地點或經緯度
take_photo 相機拍照 使用裝置相機擷取使用者確認的影像 拍攝設定
record_audio 錄製音訊 啟用麥克風錄製指定時間的音訊 時長
play_media 開始播放 開啟並播放指定媒體 來源
stop_media 停止播放 結束目前媒體播放工作 無
pause_media 暫停播放 暫停使用中的媒體播放器 無
resume_media 繼續播放 從暫停位置恢復媒體播放 無
seek_media 媒體定位 跳至媒體指定時間位置 位置
get_media_status 播放狀態 讀取目前播放進度與持續時間 無
scan_media 重新掃描媒體 請系統更新檔案在媒體庫中的索引 檔案路徑
list_recent_notifications 近期通知 列出通知監聽服務保留的近期通知 筆數
list_active_notifications 目前通知 列出仍顯示於通知面板的項目 篩選條件
dismiss_notification 關閉通知 移除可關閉的通知 通知識別碼
notification_action_click 通知動作 執行指定通知提供的動作 通知識別碼、動作
notification_reply 通知回覆 使用通知提供的直接回覆欄位送出文字 通知識別碼、文字
notification_status 通知權限 查詢通知監聽服務是否已授權及連線 無
""")
    group("檔案與壓縮", """
list_files 列出檔案 查詢允許目錄下的檔案與子目錄 目錄路徑
read_file 讀取檔案 從已授權檔案讀取內容 路徑、範圍
write_text_file 寫入文字 將指定文字寫入可存取的檔案 路徑、內容
write_binary_file 寫入二進位 將編碼資料還原並保存為二進位檔 路徑、資料
delete_file 刪除檔案 移除授權範圍內指定檔案 路徑
move_file 移動檔案 將檔案搬到指定位置 來源、目的
copy_file 複製檔案 在可存取範圍內複製檔案 來源、目的
create_directory 建立目錄 新增可寫入的檔案目錄 路徑
file_info 檔案資訊 查看檔案大小、更新時間與屬性 路徑
find_files 搜尋檔案 依名稱或條件尋找允許範圍內的檔案 路徑、關鍵字
show_image 顯示影像 將支援的本機圖片提供給可讀取影像的模型 路徑
open_file 開啟檔案 請系統用相容應用程式開啟授權檔案 路徑、類型
batch_copy 批次複製 按照清單或樣式批次複製檔案 檔案清單、目的地
batch_move 批次移動 按照清單或樣式批次搬移檔案 檔案清單、目的地
batch_delete 批次刪除 按照清單或樣式刪除指定檔案 檔案清單或樣式
list_storage_volumes 儲存卷清單 列出系統回報的儲存卷及掛載資訊 無
list_granted_directories 資料夾授權 列出使用者先前授權的目錄 無
grant_directory_access 要求資料夾存取 開啟系統選擇器請使用者授權目錄 目錄提示
zip_files 建立壓縮檔 將授權檔案封裝為 ZIP 檔 來源、目的地
unzip_file 解開壓縮檔 將 ZIP 檔內容安全解開至指定目錄 來源、目的地
list_zip_contents ZIP目錄 列出 ZIP 內項目而不解壓縮 路徑
""")
    group("網路與模型", """
search_web 網路搜尋 透過已設定搜尋服務查詢網頁 關鍵字
scrape_web 網頁內容 擷取搜尋結果中的網頁文字 網址
web_fetch HTTP請求 向允許的網址發出請求並讀取回應 網址、方法
web_extract 網頁解析 擷取公開網頁主要文字與標題 網址
download_file 下載檔案 將允許的下載內容保存到本機 網址、目的地
generate_image 圖片生成 使用支援的供應商依描述產生圖片 提示詞、模型
edit_image 圖片編輯 依指示修改來源圖片並回傳影像 來源圖片、修改描述
generate_video 影片生成 使用支援的模型依描述產生影片 提示詞、模型
model_list 模型列表 列出已設定的供應商和模型 篩選條件
model_add 新增模型 將指定模型加入供應商清單 供應商、模型識別碼
model_update 更新模型 調整已加入模型的名稱與設定 模型識別碼、設定
model_delete 刪除模型 移除已設定的指定模型 模型識別碼
usage_export 匯出用量 整理使用紀錄與消耗量以供比較 範圍
usage_get_prices 讀取定價 查看模型目前設定的計價方式 模型
usage_set_prices 設定價格 更新模型用量紀錄採用的價格 模型、單價
check_token_usage 用量預算 查看目前 Token 消耗與預算狀態 範圍
check_app_updates 檢查更新 查詢正式發布版本與可用的更新內容 無
generate_bug_report 診斷報告 整理應用執行環境以協助排除故障 報告選項
""")
    group("排程與工作流程", """
schedule_job 建立排程 設定定期或單次執行的任務 名稱、時間、動作
list_jobs 排程清單 查看目前背景任務及啟用狀態 篩選條件
delete_job 刪除任務 移除指定定時任務與排定執行 任務識別碼
pause_job 暫停任務 停止執行指定排程並保留設定 任務識別碼
resume_job 恢復任務 重新啟用暫停中的排程 任務識別碼
trigger_job_now 立即執行 排定指定任務立即執行 任務識別碼
get_job_history 執行歷史 查閱指定排程的近期結果 任務識別碼、筆數
workflow_create 建立工作流程 設定自動化步驟與觸發方式 名稱、步驟、觸發條件
workflow_list 流程清單 列出可用工作流程及啟用狀態 篩選條件
workflow_get 流程詳情 讀取一個工作流程的完整定義 流程識別碼
workflow_update 更新流程 修改既有流程的步驟或條件 流程識別碼、設定
workflow_delete 刪除流程 移除指定工作流程 流程識別碼
workflow_set_enabled 切換流程 啟用或停用已保存的流程 流程識別碼、啟用狀態
workflow_run 啟動流程 使用指定輸入執行工作流程 流程識別碼、輸入
external_automation_status 外部自動化狀態 查看跨應用自動化入口狀態 無
external_automation_set_enabled 外部自動化開關 修改跨應用自動化服務啟用狀態 啟用狀態
external_automation_add_trusted_package 新增信任來源 將指定套件加入受信任自動化來源 套件名稱
external_automation_remove_trusted_package 取消信任來源 從自動化來源移除指定套件 套件名稱
""")
    group("擴充與技能", """
subagent_dispatch 委派工作 將指定任務交給已啟用的專家角色 角色、任務
subagent_list 專家清單 查詢可用的專家角色及功能 無
subagent_get 取得專家任務 查閱指定專家工作狀態 工作識別碼
subagent_cancel 停止專家工作 要求取消指定專家工作 工作識別碼
subagent_create 建立專家 建立含指令與能力設定的專家角色 名稱、指令
subagent_update 更新專家 修改既有專家角色的設定 角色識別碼、設定
subagent_delete 刪除專家 移除指定專家角色 角色識別碼
use_skill 使用技能 載入已啟用的指定技能指令 技能名稱
skill_get_content 讀取技能 取得已授權的技能內容 技能名稱、檔案
skill_install_from_url 從網址安裝技能 將指定來源的技能加入本機程式 網址
skill_install_from_text 從文字安裝技能 將技能定義寫入本機技能庫 內容
run_js 執行技能腳本 透過已授權的技能執行 JavaScript 技能、參數
mcp_add 新增MCP 設定新的外部工具伺服器 名稱、連線資訊
mcp_delete 刪除MCP 移除指定工具伺服器設定 伺服器識別碼
mcp_get 取得MCP 讀取指定外部工具伺服器資訊 伺服器識別碼
mcp_list MCP清單 列出目前設定的工具伺服器 無
mcp_list_tools MCP工具清單 列出指定連線提供的工具名稱 伺服器識別碼
mcp_set_enabled 切換MCP 變更指定連線的啟用狀態 伺服器識別碼、啟用狀態
mcp_set_tool_approval MCP授權策略 修改指定外部工具的確認規則 伺服器、工具、規則
mcp_test 測試MCP 檢查指定服務的連線狀態 伺服器識別碼
mcp_update 更新MCP 修改既有工具伺服器設定 伺服器識別碼、設定
""")
    group("工作區與安全作業", """
workspace_background_kill 停止背景工作 結束工作區指定的背景程序 工作識別碼
workspace_background_status 背景工作狀態 取得已啟動工作區程序的狀態或輸出 工作識別碼
workspace_create_folder 建立工作資料夾 在已授權工作區建立目錄 路徑
workspace_edit_file 編輯工作檔案 在工作區替換指定的檔案內容 路徑、原文、新文
workspace_read_file 讀取工作檔案 讀取工作區內指定檔案 路徑
workspace_read_folder 瀏覽工作目錄 列出指定工作資料夾的內容 路徑
workspace_run_background 工作區背景執行 將指定工作區命令交由背景程序執行 指令
workspace_shell 工作區終端機 在已授權工作區執行指定命令 指令
workspace_write_file 寫入工作檔案 將指定內容寫入工作區檔案 路徑、內容
eval_javascript 本機運算腳本 使用內建 JavaScript 引擎執行受限計算 程式碼
termux_run_command 裝置終端機 使用 Android 內建終端機處理指定命令 指令
run_root_command 進階系統命令 依已驗證的本機授權執行管理作業 指令
shizuku_exec Shizuku作業 透過已連線與授權的 Shizuku 服務執行作業 指令
list_ssh_hosts 已存主機 列出使用者保存的遠端主機名稱 無
save_ssh_host 儲存主機 將指定遠端主機連線設定保存至本機 名稱、主機、連線選項
delete_ssh_host 刪除主機 移除已保存的遠端連線設定 主機識別碼
ssh_exec 遠端作業 透過使用者指定與授權的遠端連線執行工作 主機、指令
ssh_exec_saved 已存主機作業 使用保存的遠端主機設定執行工作 主機識別碼、指令
ssh_forget_host_key 清除主機記錄 移除指定遠端主機已保存的身分對照 主機、連接埠
ssh_download 遠端下載 從已授權遠端主機下載指定檔案 主機、來源、目的地
ssh_upload 遠端上傳 將指定本機檔案上傳到已授權主機 主機、來源、目的地
keystore_generate_key 建立裝置金鑰 在 Android 安全儲存區內建立金鑰 別名、種類
keystore_sign 裝置簽章 使用指定別名的本機金鑰簽署資料 別名、資料
keystore_verify 驗證簽章 比對資料與本機指定簽章 別名、資料、簽章
keystore_encrypt 資料加密 使用裝置安全儲存區中的金鑰加密資料 別名、資料
keystore_decrypt 資料解密 使用裝置安全儲存區中的金鑰解密已授權資料 別名、資料
keystore_delete_key 刪除裝置金鑰 移除指定別名的本機金鑰 別名
keystore_list_keys 金鑰別名 列出此應用安全儲存區的金鑰別名 無
""")
    (items.values + googleRegistryEntries()).associateBy { it.id }
}
