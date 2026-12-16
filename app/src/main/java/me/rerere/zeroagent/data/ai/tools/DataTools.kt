package me.rerere.zeroagent.data.ai.tools

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import java.math.BigInteger
import java.security.MessageDigest
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.Adler32
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.constructor.SafeConstructor
import kotlin.math.*

/** A bounded, offline library. All functions read only the value in their argument. */
internal object DataTools {
    private fun value(any: Any?): JsonElement = when (any) {
        null -> JsonNull
        is JsonElement -> any
        is Number -> JsonPrimitive(any.also { require(it.toDouble().isFinite()) })
        is Boolean -> JsonPrimitive(any)
        is Map<*, *> -> JsonObject(any.entries.associate { it.key.toString() to value(it.value) })
        is Iterable<*> -> JsonArray(any.map(::value))
        else -> JsonPrimitive(any.toString())
    }

    private fun field(type: String): JsonObject = when (type) {
        "matrix" -> buildJsonObject { put("type", "array"); put("items", field("vector")) }
        "vector" -> buildJsonObject { put("type", "array"); put("items", field("number")) }
        else -> buildJsonObject { put("type", type) }
    }

    private class Input(private val args: JsonObject) {
        fun text(key: String = "text"): String = args.getValue(key).jsonPrimitive.also { require(it.isString) }.content
        fun int(key: String) = args.getValue(key).jsonPrimitive.int
        fun number(key: String = "value") = args.getValue(key).jsonPrimitive.double.also { require(it.isFinite()) }
        fun vector(key: String = "values"): List<Double> = doubles(args.getValue(key))
        private fun doubles(raw: JsonElement) = raw.jsonArray.also { require(it.size in 1..4096) }
            .map { it.jsonPrimitive.double.also { n -> require(n.isFinite()) } }
        fun matrix(key: String = "a"): List<List<Double>> = args.getValue(key).jsonArray.map(::doubles).also { rows ->
            require(rows.size in 1..64 && rows.first().size <= 64 && rows.all { it.size == rows.first().size })
        }
    }

    private fun op(id: String, label: String, vararg args: String, execute: Input.() -> Any?): ToolCatalogEntry {
        val props = args.associate { it.substringBefore(':') to field(it.substringAfter(':', "string")) }
        val tool = Tool(id, label, parameters = { InputSchema.Obj(JsonObject(props), props.keys.toList()) }, execute = { raw ->
            val result = try {
                require(raw is JsonObject && raw.keys == props.keys && raw.toString().length <= 32_768)
                val mapped = value(execute(Input(raw)))
                require(mapped.toString().length <= 65_536)
                buildJsonObject { put("result", mapped) }
            } catch (cancel: CancellationException) { throw cancel } catch (_: Exception) {
                buildJsonObject { put("error", "請檢查欄位、資料格式、數值範圍與輸入長度。") }
            }
            listOf(UIMessagePart.Text(result.toString()))
        })
        return ToolCatalogEntry(id, label, ToolCatalogSource.LOCAL, tool)
    }

    val entries: List<ToolCatalogEntry> by lazy {
        buildList {
            fun text(id: String, title: String, run: (String) -> Any?) = add(op(id, title, "text") { run(text()) })
            fun scalar(id: String, title: String, run: (Double) -> Double) = add(op("math_$id", title, "value:number") { run(number()) })
            fun stats(id: String, title: String, run: (List<Double>) -> Any) = add(op("stats_$id", title, "values:vector") { run(vector()) })
            add(op("number_convert_base", "進位換算：將整數從指定來源進位換為目標進位，兩者皆支援 2 至 36 進位。", "text", "from:integer", "to:integer") {
                require(text().length <= 2048 && int("from") in 2..36 && int("to") in 2..36)
                BigInteger(text(), int("from")).toString(int("to"))
            })
            add(op("number_gcd", "最大公因數：計算兩個整數的非負最大公因數。", "a:integer", "b:integer") { int("a").toBigInteger().gcd(int("b").toBigInteger()) })
            add(op("number_lcm", "最小公倍數：計算兩整數共同週期，任一為零時回傳零。", "a:integer", "b:integer") {
                val a = int("a").toBigInteger(); val b = int("b").toBigInteger()
                if (a.signum() == 0) BigInteger.ZERO else (a / a.gcd(b) * b).abs()
            })
            add(op("number_factorial", "整數階乘：使用任意精度整數計算 0 到 1000 的階乘。", "n:integer") {
                (2..int("n").also { require(it in 0..1000) }).fold(BigInteger.ONE) { n, k -> n * k.toBigInteger() }.toString()
            })
            add(op("number_prime_factors", "質因數分解：將大於一的整數拆成質數乘積。", "n:integer") {
                var n = int("n"); require(n > 1)
                buildList { var d = 2; while (d <= n / d) { while (n % d == 0) { add(d); n /= d }; d++ }; if (n > 1) add(n) }
            })
            scalar("sin", "正弦：依照弧度角計算正弦值。", ::sin)
            scalar("cos", "餘弦：依照弧度角計算餘弦值。", ::cos)
            scalar("tan", "正切：依照弧度角計算正切值。", ::tan)
            scalar("asin", "反正弦：傳回對應的主值弧度。", ::asin)
            scalar("acos", "反餘弦：傳回對應的主值弧度。", ::acos)
            scalar("atan", "反正切：依斜率求主值弧度。", ::atan)
            scalar("ln", "自然對數：計算正數以自然常數為底的對數。", ::ln)
            scalar("log2", "二進對數：計算正數以 2 為底的對數。", ::log2)
            scalar("log10", "常用對數：計算正數以 10 為底的對數。", ::log10)
            scalar("sqrt", "平方根：計算非負實數的正平方根。", ::sqrt)
            scalar("cbrt", "立方根：計算含負數在內的實數立方根。", ::cbrt)
            scalar("exp", "指數函數：計算自然常數的指定次方。", ::exp)
            scalar("rad_to_deg", "弧度轉角度：將弧度換算為度數。", Math::toDegrees)
            scalar("deg_to_rad", "角度轉弧度：將度數換算為弧度。", Math::toRadians)
            add(op("math_power", "指數冪：計算底數的指定次方。", "base:number", "exponent:number") { number("base").pow(number("exponent")) })
            add(op("math_hypot", "直角三角形：依兩直角邊長推算斜邊。", "a:number", "b:number") { hypot(number("a"), number("b")) })
            stats("rms", "均方根：計算數值平方平均的平方根。") { v -> sqrt(v.map { it * it }.average()) }
            stats("geometric_mean", "幾何平均：計算正值序列的複合平均倍率。") { v -> exp(v.map(::ln).average()) }
            stats("harmonic_mean", "調和平均：計算正值序列的倒數平均再取倒數。") { v -> require(v.all { it > 0 }); 1 / v.map { 1 / it }.average() }
            stats("cumulative_sum", "累積總和：依資料原有順序傳回每步的累加值。") { it.runningReduce(Double::plus) }
            stats("difference", "相鄰差值：依序比較每一筆與前一筆數值的差。") { it.zipWithNext { a, b -> b - a } }
            stats("z_score", "標準分數：以母體平均及標準差標準化數列。") { v ->
                val d = v.average(); val sd = sqrt(v.map { (it - d).pow(2) }.average()); v.map { (it - d) / sd }
            }
            add(op("stats_pearson", "皮爾森相關：比較兩個等長向量的線性相關程度。", "x:vector", "y:vector") {
                val x = vector("x"); val y = vector("y"); require(x.size == y.size)
                val a = x.average(); val b = y.average()
                x.zip(y).sumOf { (u,v) -> (u-a) * (v-b) } / sqrt(x.sumOf { (it-a).pow(2) } * y.sumOf { (it-b).pow(2) })
            })
            add(op("stats_moving_average", "移動平均：指定視窗大小以平滑連續數值。", "values:vector", "window:integer") {
                val data = vector(); data.windowed(int("window").also { require(it in 1..data.size) }, transform = { it.average() })
            })
            add(op("matrix_multiply", "矩陣乘法：檢查列與欄是否相容後計算矩陣乘積。", "a:matrix", "b:matrix") {
                val a = matrix(); val b = matrix("b"); require(a.first().size == b.size)
                a.map { row -> b.first().indices.map { col -> row.indices.sumOf { k -> row[k] * b[k][col] } } }
            })
            add(op("matrix_transpose", "矩陣轉置：將列與欄對調。", "a:matrix") { val m = matrix(); m.first().indices.map { i -> m.map { it[i] } } })
            add(op("matrix_trace", "矩陣跡：計算方陣主對角線之和。", "a:matrix") { val a = matrix(); require(a.size == a[0].size); a.indices.sumOf { a[it][it] } })
            add(op("matrix_determinant", "矩陣行列式：以部分選主元高斯消去計算方陣行列式。", "a:matrix") { determinant(matrix()) })
            add(op("matrix_add", "矩陣加法：將相同尺寸的兩個矩陣逐項相加。", "a:matrix", "b:matrix") {
                val a = matrix(); val b = matrix("b"); require(a.size == b.size && a[0].size == b[0].size)
                a.mapIndexed { i, row -> row.mapIndexed { j, x -> x + b[i][j] } }
            })
            text("xml_outline", "XML 結構：停用外部實體後讀取根元素和子節點名稱。") { xmlOutline(it) }
            text("yaml_to_json", "YAML 轉 JSON：解析純資料欄位，禁止物件建構與別名展開。") {
                require(!Regex("""(?m)(^|\s)[*&][^\s]+""").containsMatchIn(it))
                val options = LoaderOptions().apply { maxAliasesForCollections = 0; nestingDepthLimit = 32; codePointLimit = 32768; isAllowDuplicateKeys = false }
                value(Yaml(SafeConstructor(options)).load<Any?>(it))
            }
            text("csv_to_json", "CSV 轉 JSON：解析逗號、換行及成對雙引號，依列回傳二維陣列。", ::csv)
            text("csv_summary", "CSV 欄位檢查：列出標題、列數與欄位數不符的列號。") { raw ->
                val rows = csv(raw); mapOf("rows" to rows.size, "headers" to rows.first(), "inconsistent" to rows.indices.filter { rows[it].size != rows.first().size }.map { it+1 })
            }
            text("markdown_links", "Markdown 連結：找出行內連結的標題與網址，不連線開啟。") { raw ->
                Regex("""\[([^\]\n]{0,300})]\(([^)\n]{1,2000})\)""").findAll(raw).map { it.groupValues.drop(1) }.take(250).toList()
            }
            text("jwt_inspect", "JWT 內容檢視：本機解碼標頭與宣告，不驗證簽章或傳送憑證。") { raw ->
                val segments = raw.split('.'); require(segments.size == 3)
                segments.take(2).map {
                    val json = Base64.getUrlDecoder().decode(it).decodeToString(throwOnInvalidSequence = true)
                    require(json.count { it == '{' || it == '[' } <= 128)
                    Json.parseToJsonElement(json).jsonObject
                }
            }
            text("hex_encode_utf8", "十六進位編碼：將 UTF-8 文字編為小寫十六進位。") { hex(it.toByteArray()) }
            text("hex_decode_utf8", "十六進位解碼：將連續的兩位十六進位字元轉回 UTF-8 文字。") { raw ->
                require(raw.length % 2 == 0); raw.chunked(2).map { it.toInt(16).toByte() }.toByteArray().decodeToString(throwOnInvalidSequence = true)
            }
            text("url_encode_form", "網址表單編碼：以 UTF-8 編碼單一查詢參數的值。") { java.net.URLEncoder.encode(it, "UTF-8") }
            text("url_decode_form", "網址表單解碼：還原百分比跳脫與加號空白。") { java.net.URLDecoder.decode(it, "UTF-8") }
            text("hash_crc32", "CRC32 校驗：計算文字的循環冗餘校驗碼以比對傳輸結果。") { CRC32().apply { update(it.toByteArray()) }.value }
            text("hash_adler32", "Adler32 校驗：計算文字的 Adler-32 校驗碼。") { Adler32().apply { update(it.toByteArray()) }.value }
            for (algo in listOf("SHA-384", "SHA-512", "SHA-224", "SHA-1", "MD5")) {
                text("hash_" + algo.replace("-", "").lowercase(), "$algo 摘要：計算 UTF-8 文字的 $algo 雜湊供既有格式比對。") {
                    hex(MessageDigest.getInstance(algo).digest(it.toByteArray()))
                }
            }
            text("log_level_summary", "日誌統計：按 Android 與常見伺服器日誌中的等級彙總行數。") { raw ->
                val pattern = Regex("""\b(VERBOSE|DEBUG|INFO|WARN(?:ING)?|ERROR|FATAL|[VDIWEF])\b""")
                raw.lineSequence().map { pattern.find(it)?.value?.first()?.toString() ?: "other" }.groupingBy { it }.eachCount()
            }
            text("stack_frames", "堆疊解析：擷取 JVM 例外堆疊內的類別、方法與來源檔案位置。") { raw ->
                raw.lineSequence().map(String::trim).filter { it.startsWith("at ") || it.startsWith("Caused by:") }.take(200).toList()
            }
            text("code_todo", "程式碼待辦：擷取 TODO、FIXME 與 HACK 註記及所在行號。") { raw ->
                val marker = Regex("\\b(TODO|FIXME|HACK)\\b")
                raw.lines().mapIndexedNotNull { i, s -> if (marker.containsMatchIn(s)) "${i+1}: $s" else null }.take(200)
            }
            text("code_whitespace", "縮排檢查：回報混用空白和定位字元的行號與行尾空白。") { raw ->
                raw.lines().mapIndexedNotNull { i, s -> val indent = s.takeWhile(Char::isWhitespace); if ((' ' in indent && '\t' in indent) || s.trimEnd() != s) i+1 else null }
            }
            add(op("regex_matches", "正則比對：搜尋有界字串中的字元類別、錨點與簡單量詞，最多回傳 100 筆。", "text", "pattern") {
                val pattern = text("pattern"); val src = text(); require(src.length <= 2048 && pattern.length in 1..96)
                require(pattern.none { it in "()|{}" } && pattern.count { it in "*+?" } <= 1 && !Regex("""\\[1-9]""").containsMatchIn(pattern))
                Regex(pattern).findAll(src).take(100).map { it.value }.toList()
            })
            add(op("time_next_offset_change", "時區變化：列出指定 IANA 時區在指定時間之後的下一次日光節約或時差變更。", "zone", "timestamp") {
                ZoneId.of(text("zone")).rules.nextTransition(Instant.parse(text("timestamp")))?.toString()
            })
            text("time_parse_http_date", "HTTP 日期：將 RFC 1123 的時間標頭轉為標準 UTC 時間。") { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant() }
        }
    }

    private fun determinant(rows: List<List<Double>>): Double {
        require(rows.size == rows.first().size)
        val m = Array(rows.size) { rows[it].toDoubleArray() }; var result = 1.0
        for (i in m.indices) {
            val p = (i until m.size).maxBy { abs(m[it][i]) }
            if (m[p][i] == 0.0) return 0.0
            if (i != p) { val r = m[p]; m[p] = m[i]; m[i] = r; result = -result }
            result *= m[i][i]
            for (j in i+1 until m.size) {
                val factor = m[j][i] / m[i][i]
                for (k in i+1 until m.size) m[j][k] -= factor * m[i][k]
            }
        }
        return result
    }

    private fun hex(bytes: ByteArray) = buildString { for (b in bytes) append((b.toInt() and 255).toString(16).padStart(2, '0')) }

    private fun xmlOutline(input: String): Any {
        require(!input.contains("<!", ignoreCase = true) && input.count { it == '<' } <= 256)
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true; isExpandEntityReferences = false }
        val root = factory.newDocumentBuilder().parse(InputSource(input.reader())).documentElement
        return mapOf("root" to root.tagName, "children" to (0 until root.childNodes.length).mapNotNull { i ->
            root.childNodes.item(i).takeIf { it.nodeType == org.w3c.dom.Node.ELEMENT_NODE }?.nodeName
        })
    }

    private fun csv(raw: String): List<List<String>> {
        val rows = mutableListOf<List<String>>(); val row = mutableListOf<String>(); val cell = StringBuilder()
        var quoted = false; var index = 0
        fun push() { row.add(cell.toString()); cell.clear() }
        fun next() { push(); rows.add(row.toList()); row.clear(); require(rows.size <= 4096) }
        while (index < raw.length) {
            when (val c = raw[index++]) {
                '"' -> if (quoted && raw.getOrNull(index) == '"') { cell.append(c); index++ } else quoted = !quoted
                ',' -> if (quoted) cell.append(c) else push()
                '\r', '\n' -> if (quoted) cell.append(c) else { if (c == '\r' && raw.getOrNull(index) == '\n') index++; next() }
                else -> cell.append(c)
            }
        }
        require(!quoted)
        if (row.isNotEmpty() || cell.isNotEmpty() || rows.isEmpty()) next()
        return rows
    }
}
