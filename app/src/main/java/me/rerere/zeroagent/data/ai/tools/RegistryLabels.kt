package me.rerere.zeroagent.data.ai.tools

/** Locale labels for the app's existing offline functions. IDs are checked against their real factories. */
private val utilities = """
text_measure 字數統計 計算字元、單字、行數和 UTF-8 位元組數
text_unique_lines 文字去重 刪除重複行並維持第一次出現的順序
text_sort_lines 行文字排序 按字典順序重新排列輸入各行
text_remove_blank_lines 清理空行 移除空白行以整理文字段落
text_number_lines 行號標記 為每行加上連續編號以便引用
text_extract_lines 擷取文字 依起迄行號擷取需要的文字片段
text_word_frequencies 詞頻分析 統計各詞在文章內的出現次數
text_literal_replace 文字取代 按照指定字串搜尋並替換文字
text_collapse_spacing 整理空格 合併多餘的空白字元
text_normalize_unicode 正規化文字 將 Unicode 字串轉為標準化形式
text_split_paragraphs 段落切分 依空行將文章切成段落
markdown_headings Markdown大綱 擷取標題層級及行號並排除程式碼區塊
markdown_tasks Markdown待辦 擷取勾選清單與完成狀態
json_pretty_print JSON排版 將 JSON 資料縮排以方便閱讀
json_minify JSON壓縮 移除格式空白以縮小 JSON 體積
json_pointer JSON定位 依 JSON Pointer 取出巢狀值
json_describe_shape JSON結構分析 彙整 JSON 資料型別與欄位
json_compare_fields JSON欄位比較 比較兩個物件的鍵值差異
base64_encode Base64編碼 將 UTF-8 文字轉為 Base64
base64_decode_text Base64解碼 還原 Base64 內的 UTF-8 文字
sha256_text SHA256摘要 計算文字的 SHA-256 雜湊供完整性核對
url_components 網址解析 分解網址的協定、主機、路徑與查詢參數
set_compare 集合比較 列出兩組資料的交集和差集
list_duplicates 重複值查找 尋找清單中多次出現的值
sum 加總 計算數列內所有數值的總和
mean 平均值 計算算術平均數
median 中位數 排序後計算中間值，偶數筆取兩值平均
min_max 範圍 取得數列最大值、最小值和全距
variance 母體變異數 計算母體變異數與標準差
sample_variance 樣本變異數 由樣本估算變異數與標準差
quartiles 四分位數 列出四分位數與四分位距
numeric_modes 眾數 找出出現次數最多的數值並保留並列結果
weighted_average 加權平均 根據每筆非負權重計算平均
percent_of 百分比 計算金額乘上指定百分率的結果
percent_change 變動率 計算相對於起始值的百分比變化
discount_total 折扣試算 計算折扣後金額和節省額
tax_total 稅額試算 從未稅金額及稅率算出含稅合計
split_bill 費用均分 按人數平均分帳並處理零頭
round_decimal 小數捨入 用半偶數規則捨入到指定的小數位數
date_days_between 日期間隔 計算兩日期之間的天數差
date_add_days 日期加減 從指定日期增減天數
date_add_months 月份推算 推算加減月份後的有效日期
date_week_information 週次查詢 取得日期的星期、ISO 週數與週年
date_business_days 平日計算 計算兩日期間的週一至週五天數，未扣除假日
time_convert_zone 時區換算 依 IANA 時區與夏令時間換算指定時間
time_elapsed 經過時間 計算兩個含時差的時間戳相隔幾秒
time_to_epoch 轉為時間戳 將 ISO 時間轉為 Unix 秒數與毫秒數
time_from_epoch 還原時間戳 將 Unix 秒數還原為指定時區的時間
temperature_convert 溫度換算 互換攝氏、華氏與絕對溫度
date_weekday_occurrences 星期計數 統計日期範圍內指定星期出現次數
ratio_reduce 分數約分 將整數比值化成最簡分數
length_convert 長度換算 在公制、英制與海里間換算長度
mass_convert 質量換算 在公制與英制間換算重量
area_convert 面積換算 換算平方公尺、公頃與英畝
volume_convert 容積換算 換算公升、立方公尺與英美制容量
duration_convert 時長換算 換算毫秒至週的固定時間長度
data_size_convert 容量換算 換算十進位與二進位資料容量
energy_convert 能量換算 換算焦耳、瓦時與千卡
pressure_convert 壓力換算 換算帕斯卡、巴、大氣壓與磅力每平方英寸
speed_convert 速度換算 換算秒速、時速與航海速度
geo_distance 地理距離 依兩組經緯度估算大圓距離
""".trim().lines().associate { line ->
    val (id, name, detail) = line.split(' ', limit = 3)
    "util_$id" to "$name：$detail。"
}

private val indicators = mapOf(
    "ag" to "農業與土地", "bg" to "國際收支", "bm" to "進口支出", "bn" to "跨境收支", "bx" to "出口收入",
    "cm" to "證券市場", "dc" to "開發融資", "dt" to "外債與援助", "eg" to "能源使用", "en" to "環境與排放",
    "er" to "自然資源", "fb" to "銀行服務", "fd" to "金融發展", "fi" to "外匯存底", "fm" to "貨幣供給",
    "fp" to "物價水準", "fr" to "利率與匯率", "fs" to "信貸市場", "fx" to "金融普及", "gb" to "研究支出",
    "gc" to "政府財政", "gd" to "性別與工作", "gf" to "公共部門", "gov" to "政府治理", "hd" to "人力資本",
    "ic" to "企業與營商環境", "ie" to "基礎建設", "ip" to "智慧財產與研究", "iq" to "制度品質", "is" to "交通運輸",
    "it" to "網路與通訊", "lp" to "物流績效", "ms" to "公共支出", "ne" to "國民支出", "nv" to "產業附加價值",
    "ny" to "國民所得與生產毛額", "pa" to "購買力與匯率", "per" to "社會保障", "px" to "出口價格", "se" to "教育",
    "sg" to "性別平等", "sh" to "醫療健康", "si" to "貧窮與所得分配", "sl" to "就業與勞動市場", "sm" to "移民與難民",
    "sn" to "國民儲蓄", "sp" to "人口結構", "st" to "觀光旅遊", "tg" to "貿易規模", "tm" to "進口貿易",
    "tt" to "貿易條件", "tx" to "出口貿易", "vc" to "社會安全"
)

internal fun localizedSummary(entry: ToolCatalogEntry): String {
    val id = entry.name
    utilities[id]?.let { return it }
    sessionEntries[id]?.let { return "${it.name}：${it.description}" }
    if (entry.source == ToolCatalogSource.PUBLIC_DATA && id.startsWith("wdi_")) {
        val topic = indicators[id.removePrefix("wdi_").substringBefore('_')] ?: "發展指標"
        val label = entry.summary.substringBefore(" · ")
        return "$topic • $label：按國家和年份查詢世界銀行「$label」年度數值，供跨地區或歷年比較。"
    }
    return entry.summary
}

internal fun registryRisk(id: String): String = when {
    id in pureIds -> "低・本機計算"
    id.startsWith("wdi_") -> "中・外部查詢"
    id.startsWith("android_open_") -> "中・開啟設定"
    id.startsWith("android_") -> "中・系統操作"
    else -> sessionEntries[id]?.risk ?: "高・依授權執行"
}

internal fun describe(entry: ToolCatalogEntry): RegistryTool {
    val id = entry.name
    val category = when {
        id.startsWith("wdi_") -> "世界銀行公開指標"
        id.startsWith("android_open_") -> "Android 設定"
        id.startsWith("android_") -> "系統與日常操作"
        id.startsWith("matrix_") || id.startsWith("stats_") || id.startsWith("number_") || id.startsWith("math_") -> "數學與矩陣"
        id.startsWith("util_date_") || id.startsWith("time_") || id.startsWith("util_time_") -> "日期與時間"
        id.endsWith("_convert") || id == "util_geo_distance" -> "單位與地理"
        id.startsWith("util_") && !Regex("^util_(text|json|base64|url|sha|markdown|set|list)").containsMatchIn(id) -> "統計與試算"
        else -> "文字與開發"
    }
    val title = localizedSummary(entry)
    return RegistryTool(id, title.substringBefore('：'), category, registryRisk(id), title.substringAfter('：'),
        (entry.tool.parameters() as? me.rerere.ai.core.InputSchema.Obj)?.summary() ?: "無", id in pureIds)
}
