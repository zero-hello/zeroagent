package me.rerere.zeroagent.data.ai.tools

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart

/** Only named public Settings actions. Some OEMs or OS versions do not resolve every page. */
internal object AndroidActions {
    private val pages = """
ACCESSIBILITY_SETTINGS 無障礙服務
ADD_ACCOUNT 新增帳戶
ADVANCED_MEMORY_PROTECTION_SETTINGS 進階記憶體防護
AIRPLANE_MODE_SETTINGS 飛航模式
ALL_APPS_NOTIFICATION_SETTINGS 所有應用程式通知
APN_SETTINGS 行動網路存取點
APPLICATION_DETAILS_SETTINGS 應用程式詳細資料
APPLICATION_DEVELOPMENT_SETTINGS 開發人員選項
APPLICATION_SETTINGS 應用程式
APP_LOCALE_SETTINGS 個別應用程式語言
APP_NOTIFICATION_BUBBLE_SETTINGS 應用程式通知泡泡
APP_NOTIFICATION_PROMOTION_SETTINGS 即時動態通知
APP_NOTIFICATION_SETTINGS 應用程式通知
APP_OPEN_BY_DEFAULT_SETTINGS 預設開啟連結
APP_SEARCH_SETTINGS 應用程式搜尋
APP_USAGE_SETTINGS 應用程式用量
AUTOMATIC_ZEN_RULE_SETTINGS 自動勿擾規則
AUTO_ROTATE_SETTINGS 螢幕自動旋轉
BATTERY_SAVER_SETTINGS 省電模式
BIOMETRIC_ENROLL 生物辨識登錄
BLUETOOTH_SETTINGS 藍牙裝置連線
CAPTIONING_SETTINGS 輔助字幕
CAST_SETTINGS 畫面投放
CHANNEL_NOTIFICATION_SETTINGS 通知頻道
CONDITION_PROVIDER_SETTINGS 勿擾條件提供者
CREDENTIAL_PROVIDER 憑證提供者
DATA_ROAMING_SETTINGS 數據漫遊
DATA_USAGE_SETTINGS 數據使用量
DATE_SETTINGS 日期時間和時區
DEVICE_INFO_SETTINGS 關於手機與版本資訊
DISPLAY_SETTINGS 顯示、螢幕亮度和深色模式
DREAM_SETTINGS 螢幕保護程式
FINGERPRINT_ENROLL 指紋登錄
FIRST_DAY_OF_WEEK_SETTINGS 每週起始日
HARD_KEYBOARD_SETTINGS 實體鍵盤
HOME_SETTINGS 預設桌面
IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS 應用程式背景數據限制
IGNORE_BATTERY_OPTIMIZATION_SETTINGS 電池最佳化清單
INPUT_METHOD_SETTINGS 輸入法與螢幕鍵盤
INPUT_METHOD_SUBTYPE_SETTINGS 輸入法語言與子類型
INTERNAL_STORAGE_SETTINGS 內部儲存空間
LOCALE_SETTINGS 系統語言和地區
LOCATION_SOURCE_SETTINGS 定位服務
MANAGE_ALL_APPLICATIONS_SETTINGS 所有應用程式管理
MANAGE_ALL_FILES_ACCESS_PERMISSION 所有檔案存取權管理
MANAGE_ALL_SIM_PROFILES_SETTINGS SIM 卡設定檔管理
MANAGE_APPLICATIONS_SETTINGS 已安裝應用程式管理
MANAGE_APP_ALL_FILES_ACCESS_PERMISSION 個別應用程式所有檔案存取權
MANAGE_APP_USE_FULL_SCREEN_INTENT 全螢幕通知權限
MANAGE_DEFAULT_APPS_SETTINGS 預設應用程式
MANAGE_OVERLAY_PERMISSION 顯示在其他應用程式上層
MANAGE_UNKNOWN_APP_SOURCES 安裝未知來源應用程式
MANAGE_WRITE_SETTINGS 修改系統設定權限
MEASUREMENT_SYSTEM_SETTINGS 度量衡制度
MEMORY_CARD_SETTINGS 外部儲存卡
NETWORK_OPERATOR_SETTINGS 行動電信業者
NFCSHARING_SETTINGS NFC 分享
NFC_PAYMENT_SETTINGS 感應付款
NFC_SETTINGS NFC 近距離通訊
NIGHT_DISPLAY_SETTINGS 護眼夜間顯示
NOTIFICATION_ASSISTANT_SETTINGS 通知助理
NOTIFICATION_LISTENER_DETAIL_SETTINGS 通知存取服務細節
NOTIFICATION_LISTENER_SETTINGS 通知讀取權限
NOTIFICATION_POLICY_ACCESS_SETTINGS 勿擾模式存取權
PRINT_SETTINGS 列印服務
PRIVACY_SETTINGS 隱私權控制
QUICK_ACCESS_WALLET_SETTINGS 快速存取錢包
QUICK_LAUNCH_SETTINGS 快速啟動捷徑
REGIONAL_PREFERENCES_SETTINGS 地區偏好
REGION_SETTINGS 地區選擇
REQUEST_SCHEDULE_EXACT_ALARM 精確鬧鐘與提醒權限
SATELLITE_SETTING 衛星連線
SEARCH_SETTINGS 系統搜尋
SECURITY_SETTINGS 裝置安全性
SETTINGS Android系統總覽
SHOW_REGULATORY_INFO 法規與認證資訊
SHOW_WORK_POLICY_INFO 工作裝置政策資訊
SOUND_SETTINGS 聲音和震動
STORAGE_VOLUME_ACCESS_SETTINGS 儲存卷存取權
SUPERVISION_SETTINGS 家長監護
SYNC_SETTINGS 帳戶同步
SYSTEM_UPDATE_SETTINGS 系統更新
TEMPERATURE_UNIT_SETTINGS 溫度單位
USAGE_ACCESS_SETTINGS 使用情況存取權
USER_DICTIONARY_SETTINGS 使用者字典
VOICE_INPUT_SETTINGS 語音輸入
VPN_APP_EXCLUSION_SETTINGS VPN應用程式排除清單
VPN_SETTINGS 虛擬私人網路
VR_LISTENER_SETTINGS 虛擬實境監聽服務
WEBVIEW_SETTINGS WebView實作
WIFI_SETTINGS Wi-Fi網路
WIFI_IP_SETTINGS Wi-Fi進階IP設定
WIRELESS_SETTINGS 無線網路連線
ZEN_MODE_PRIORITY_SETTINGS 勿擾模式優先通知
""".trim().lines().associate { it.substringBefore(' ') to it.substringAfter(' ') }

    private val packageData = setOf("APPLICATION_DETAILS_SETTINGS", "APP_LOCALE_SETTINGS", "APP_OPEN_BY_DEFAULT_SETTINGS",
        "IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS", "MANAGE_APP_ALL_FILES_ACCESS_PERMISSION", "MANAGE_APP_USE_FULL_SCREEN_INTENT",
        "MANAGE_OVERLAY_PERMISSION", "MANAGE_UNKNOWN_APP_SOURCES", "MANAGE_WRITE_SETTINGS", "REQUEST_SCHEDULE_EXACT_ALARM")
    private val packageExtra = setOf("APP_NOTIFICATION_SETTINGS", "APP_NOTIFICATION_BUBBLE_SETTINGS", "APP_NOTIFICATION_PROMOTION_SETTINGS",
        "CHANNEL_NOTIFICATION_SETTINGS", "APP_USAGE_SETTINGS", "STORAGE_VOLUME_ACCESS_SETTINGS")
    private val pageDetails = mapOf("CHANNEL_NOTIFICATION_SETTINGS" to "channel_id", "AUTOMATIC_ZEN_RULE_SETTINGS" to "rule_id",
        "NOTIFICATION_LISTENER_DETAIL_SETTINGS" to "component", "INPUT_METHOD_SUBTYPE_SETTINGS" to "input_method_id")

    /** The same declarations supply the JVM export and the Android-bound actions. */
    fun tools(context: Context?): List<ToolCatalogEntry> = buildList {
        fun action(id: String, label: String, vararg args: String, run: Context.(JsonObject) -> String) {
            val props = args.associate { it.substringBefore(':') to buildJsonObject { put("type", it.substringAfter(':', "string")) } }
            val tool = Tool(id, label, parameters = { InputSchema.Obj(JsonObject(props), props.keys.toList()) }, needsApproval = { true }, execute = { raw ->
                val response = try {
                    require(raw is JsonObject && raw.keys == props.keys && raw.toString().length <= 2048)
                    val ctx = checkNotNull(context) { "裝置服務未連接" }
                    buildJsonObject { put("result", run(ctx, raw)) }
                } catch (cancel: CancellationException) { throw cancel } catch (_: SecurityException) {
                    buildJsonObject { put("error", "缺少 Android 權限，請在系統設定確認。") }
                } catch (_: IllegalArgumentException) {
                    buildJsonObject { put("error", "請確認參數與允許的範圍。") }
                } catch (_: Exception) {
                    buildJsonObject { put("error", "此裝置沒有可處理該操作的服務，或系統版本不支援。") }
                }
                listOf(UIMessagePart.Text(response.toString()))
            })
            add(ToolCatalogEntry(id, label, ToolCatalogSource.LOCAL, tool))
        }
        pages.forEach { (key, name) ->
            val params = buildList {
                if (key in packageData || key in packageExtra) add("package_name")
                pageDetails[key]?.let { add(it) }
            }
            action("android_open_" + key.lowercase(), "開啟$name：前往 Android 的${name}頁面，讓使用者檢查或自行調整選項。", *params.toTypedArray()) { input ->
                val actionName = Settings::class.java.getField("ACTION_$key").get(null) as String
                val intent = Intent(actionName)
                input["package_name"]?.jsonPrimitive?.content?.let { pkg ->
                    require(pkg.matches(Regex("[a-zA-Z][a-zA-Z0-9_.]{0,199}")))
                    if (key in packageData) intent.data = Uri.fromParts("package", pkg, null)
                    else intent.putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                }
                when (key) {
                    "CHANNEL_NOTIFICATION_SETTINGS" -> intent.putExtra(Settings.EXTRA_CHANNEL_ID, input.getValue("channel_id").jsonPrimitive.content)
                    "AUTOMATIC_ZEN_RULE_SETTINGS" -> intent.putExtra(Settings.EXTRA_AUTOMATIC_ZEN_RULE_ID, input.getValue("rule_id").jsonPrimitive.content)
                    "NOTIFICATION_LISTENER_DETAIL_SETTINGS" -> intent.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, input.getValue("component").jsonPrimitive.content)
                    "INPUT_METHOD_SUBTYPE_SETTINGS" -> intent.putExtra(Settings.EXTRA_INPUT_METHOD_ID, input.getValue("input_method_id").jsonPrimitive.content)
                }
                launch(intent)
            }
        }
        action("android_dial", "撥號草稿：將指定號碼帶入系統電話，由使用者確認撥出。", "number") {
            val number = it.getValue("number").jsonPrimitive.content
            require(number.matches(Regex("[+0-9 ()-]{2,40}")))
            launch(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
        }
        action("android_set_alarm", "設定鬧鐘：將指定的當地時、分和標籤送到系統時鐘。", "hour:integer", "minute:integer", "label") {
            val hour = it.getValue("hour").jsonPrimitive.int; val minute = it.getValue("minute").jsonPrimitive.int
            require(hour in 0..23 && minute in 0..59)
            launch(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, hour).putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, it.getValue("label").jsonPrimitive.content).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        }
        action("android_set_timer", "啟動計時器：依指定秒數和標籤請系統時鐘倒數。", "seconds:integer", "label") {
            val seconds = it.getValue("seconds").jsonPrimitive.int; require(seconds in 1..86400)
            launch(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_MESSAGE, it.getValue("label").jsonPrimitive.content).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        }
        action("android_show_alarms", "查看鬧鐘：開啟系統時鐘的鬧鐘列表。") { launch(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
        action("android_show_timers", "查看計時器：開啟系統時鐘的計時列表。") { launch(Intent(AlarmClock.ACTION_SHOW_TIMERS)) }
        action("android_screen_timeout", "設定螢幕逾時：在具備修改設定權限時將閒置秒數設為 15 至 1800 秒。", "seconds:integer") {
            val seconds = it.getValue("seconds").jsonPrimitive.int; require(seconds in 15..1800)
            if (!Settings.System.canWrite(this)) throw SecurityException()
            check(Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, seconds * 1000))
            "螢幕逾時設定為 $seconds 秒"
        }
        action("android_do_not_disturb", "設定勿擾：啟用或停用 ZeroAgent 的優先通知規則，需使用者授予勿擾存取權。", "enabled:boolean") {
            val service = checkNotNull(getSystemService(NotificationManager::class.java))
            if (!service.isNotificationPolicyAccessGranted) throw SecurityException()
            service.setInterruptionFilter(if (it.getValue("enabled").jsonPrimitive.boolean) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
            "已向系統提交勿擾規則，其他應用程式設定仍可能生效。"
        }
    }

    private fun Context.launch(intent: Intent): String {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "已交給系統處理，請在裝置確認結果。"
    }
}
