package me.rerere.zeroagent.data.ai.tools

import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import me.rerere.zeroagent.data.google.GoogleConnectorAccess
import me.rerere.zeroagent.data.google.GoogleConnectorPermission
import me.rerere.zeroagent.data.google.selectConnectorAccount

/** All hosts and paths are app owned. Model arguments can only fill documented parameters. */
internal class GoogleServiceTools(
    private val enabled: (String) -> Boolean,
    private val accessToken: suspend (String) -> String?,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(30, TimeUnit.SECONDS).build(),
    private val accountIdentity: () -> String? = { null },
    private val registry: GoogleConnectorAccess? = null,
) {
    /** Do not apply an outstanding tool call to an account linked during the same run. */
    suspend fun initialize() { registry?.initialize() }

    fun bind(): () -> List<Tool> {
        val initialIdentity = accountIdentity()
        val initialAccounts = registry?.accounts?.value.orEmpty()
        return { active().filter { tool ->
            if (tool.name in connectorNames) initialAccounts == registry?.accounts?.value
            else initialIdentity == accountIdentity()
        } }
    }

    fun active(): List<Tool> = operations.filter { spec ->
        val permission = spec.connectorPermission
        if (permission == null) enabled(spec.service) else registry?.accounts?.value.orEmpty().any { it.permits(permission) }
    }.map { spec ->
        val identity = accountIdentity()
        val permission = spec.connectorPermission
        val accounts = registry?.accounts?.value.orEmpty()
        val allowedAccounts = accounts.filter { permission != null && it.permits(permission) }
        val fields = if (permission == null) spec.fields else spec.fields + Field(
            "account_email", "Authorized accounts: ${allowedAccounts.joinToString { it.email }}. Specify the intended account.",
            required = true,
        )
        Tool(
            name = spec.name,
            description = spec.description,
            systemPrompt = { _, _ ->
                if (permission == null) "" else "${spec.name} uses the ${permission.service} connector. Authorized account addresses: ${allowedAccounts.joinToString { it.email }}. Always specify account_email. If the intended account is unclear, ask the user."
            },
            parameters = {
                InputSchema.Obj(buildJsonObject {
                    fields.forEach { field -> put(field.name, buildJsonObject {
                        put("type", field.type)
                        put("description", field.description)
                        if (field.type == "array") {
                            put("items", buildJsonObject {
                                put("type", "array")
                                put("items", buildJsonObject {
                                    put("anyOf", buildJsonArray {
                                        for (scalarType in listOf("string", "number", "boolean")) {
                                            add(buildJsonObject { put("type", scalarType) })
                                        }
                                    })
                                })
                            })
                        }
                    }) }
                }, fields.filter(Field::required).map(Field::name))
            },
            needsApproval = { spec.writes },
            execute = execute@{ input ->
                if (permission == null && (!enabled(spec.service) || identity != accountIdentity())) return@execute failure("google_service_disabled")
                if (permission != null && accounts != registry?.accounts?.value) return@execute failure("google_accounts_changed")
                val args = input as? JsonObject ?: return@execute failure("invalid_arguments")
                val request = try {
                    fields.filter { field ->
                        field.required && (field.name != "account_email" || allowedAccounts.size > 1)
                    }.forEach { field ->
                        require(args[field.name] != null) { "Missing ${field.name}" }
                    }
                    spec.request(args)
                } catch (error: IllegalArgumentException) {
                    return@execute failure("invalid_arguments", error.message.orEmpty())
                }
                val connectorAccount = if (permission == null) null else {
                    val requested = args.text("account_email")
                    if (args["account_email"] != null && requested == null) return@execute failure("invalid_arguments", "Expected an account email")
                    selectConnectorAccount(accounts, requested, permission)
                        ?: return@execute failure("google_account_required", "Choose an authorized account for this action.")
                }
                val token = try {
                    if (permission != null && connectorAccount != null) registry?.tokenFor(connectorAccount, permission)
                    else accessToken(spec.service)
                }
                catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { return@execute failure("google_authorization_required") }
                if (token.isNullOrBlank()) return@execute failure("google_authorization_required")
                if (permission == null && (!enabled(spec.service) || identity != accountIdentity())) return@execute failure("google_service_disabled")
                if (permission != null && accounts != registry?.accounts?.value) return@execute failure("google_accounts_changed")
                val authorized = request.newBuilder().header("Authorization", "Bearer $token").build()
                try {
                    val output = client.newCall(authorized).awaitOutput(spec.decode)
                    if (permission != null && connectorAccount != null && output.isAuthorizationFailure()) {
                        val retryToken = registry?.tokenFor(connectorAccount, permission, forceRefresh = true)
                        if (retryToken == null || accounts != registry?.accounts?.value) return@execute output
                        client.newCall(request.newBuilder().header("Authorization", "Bearer $retryToken").build()).awaitOutput(spec.decode)
                    } else output
                } catch (error: IOException) {
                    failure("google_request_failed", "Check the connection or Google service status.")
                }
            },
        )
    }

    companion object {
        val names: Set<String> get() = operations.filter { it.connectorPermission == null }.mapTo(linkedSetOf()) { it.name }
        val connectorNames: Set<String> get() = operations.filter { it.connectorPermission != null }.mapTo(linkedSetOf()) { it.name }
        val headlessReadNames: Set<String> get() = operations.filter { it.connectorPermission != null && !it.writes }.mapTo(linkedSetOf()) { it.name }
        val writeNames: Set<String> get() = operations.filter { it.writes && it.connectorPermission == null }.mapTo(linkedSetOf()) { it.name }
    }
}

private fun List<UIMessagePart>.isAuthorizationFailure(): Boolean {
    val text = (singleOrNull() as? UIMessagePart.Text)?.text ?: return false
    return text == "{\"error\":\"google_authorization_required\"}"
}

private const val RESPONSE_LIMIT_BYTES = 96 * 1024L
private val jsonType = "application/json; charset=utf-8".toMediaType()
private val textType = "text/plain; charset=utf-8".toMediaType()
private val relatedType = "multipart/related".toMediaType()

private typealias GoogleResponseTransform = (String) -> String

private suspend fun Call.awaitOutput(decode: GoogleResponseTransform): List<UIMessagePart> =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { continuation.resumeWithException(e) }
            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        if (!it.isSuccessful) {
                            val status = it.code
                            return@runCatching failure(
                                if (status == 401) "google_authorization_required" else "google_http_$status"
                            )
                        }
                        val source = it.body.source()
                        val truncated = source.request(RESPONSE_LIMIT_BYTES + 1)
                        val text = source.readUtf8(minOf(RESPONSE_LIMIT_BYTES, source.buffer.size))
                        output(buildJsonObject {
                            put("ok", true)
                            if (truncated) put("truncated", true)
                            put("data", try { Json.parseToJsonElement(if (truncated) text else decode(text)) }
                            catch (_: IllegalArgumentException) { JsonPrimitive(if (truncated) text else decode(text)) })
                        })
                    }
                }
                continuation.resumeWith(result)
            }
        })
    }

private fun output(value: JsonObject): List<UIMessagePart> = listOf(UIMessagePart.Text(value.toString()))

private fun failure(code: String, detail: String = "") = output(buildJsonObject {
    put("error", code)
    if (detail.isNotBlank()) put("detail", detail)
})

private data class Field(val name: String, val description: String, val required: Boolean = true, val type: String = "string")
private data class Operation(
    val service: String,
    val id: String,
    val description: String,
    val fields: List<Field>,
    val writes: Boolean = false,
    val decode: GoogleResponseTransform = { it },
    val request: (JsonObject) -> Request,
    val connectorPermission: GoogleConnectorPermission? = null,
) {
    val name: String get() = if (connectorPermission == null) "google_${service}_$id" else "${service}_$id"
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
private fun JsonObject.required(key: String): String = text(key)?.also {
    require(it.isNotBlank()) { "$key may not be blank" }
} ?: throw IllegalArgumentException("Expected text for $key")

private fun JsonObject.payload(vararg fields: Pair<String, String>): JsonObject = buildJsonObject {
    for ((field, key) in fields) text(field)?.let { put(key, it) }
}

private fun Request.Builder.json(method: String, body: JsonObject) = method(method, body.toString().toRequestBody(jsonType)).build()
private fun endpoint(base: String, vararg path: String, query: Map<String, String?> = emptyMap()): Request.Builder {
    val url = base.toHttpUrl().newBuilder()
    path.forEach { segment ->
        require(segment.isNotBlank() && segment !in setOf(".", "..")) { "Invalid identifier" }
        url.addPathSegment(segment)
    }
    query.forEach { (key, value) -> value?.let { url.addQueryParameter(key, it) } }
    return Request.Builder().url(url.build())
}

private fun operation(service: String, id: String, description: String, vararg fields: Field,
                      writes: Boolean = false, decode: GoogleResponseTransform = { it }, request: (JsonObject) -> Request) =
    Operation(service, id, description, fields.toList(), writes, decode, request)

private val query = Field("query", "Search text")
private val page = Field("page_token", "Page token from the previous result", false)
private val fileId = Field("file_id", "Google Drive file ID")
private val messageId = Field("message_id", "Gmail message ID")
private val title = Field("title", "New title", false)
private val content = Field("content", "Plain text content")
private val to = Field("to", "Recipient email address (one address)")
private val subject = Field("subject", "Email subject")
private val text = Field("text", "Email body")
private val calendarId = Field("calendar_id", "Calendar ID. Omit for the primary calendar.", false)
private val eventId = Field("event_id", "Calendar event ID")
private val start = Field("start", "Start in RFC 3339 with timezone offset")
private val end = Field("end", "End in RFC 3339 with timezone offset")
private val taskList = Field("task_list_id", "Task list ID")
private val taskId = Field("task_id", "Task ID")
private val documentId = Field("document_id", "Document ID")
private val spreadsheetId = Field("spreadsheet_id", "Spreadsheet ID")
private val range = Field("range", "A1 range including the tab name")
private const val GMAIL = "https://gmail.googleapis.com/gmail/v1/users/me/"
private const val DRIVE = "https://www.googleapis.com/drive/v3/"
private const val DRIVE_UPLOAD = "https://www.googleapis.com/upload/drive/v3/"
private const val CALENDAR = "https://www.googleapis.com/calendar/v3/"
private const val TASKS = "https://tasks.googleapis.com/tasks/v1/"
private const val PEOPLE = "https://people.googleapis.com/v1/"
private const val DOCS = "https://docs.googleapis.com/v1/"
private const val SHEETS = "https://sheets.googleapis.com/v4/"
private const val YOUTUBE = "https://www.googleapis.com/youtube/v3/"

private val legacyOperations = listOf(
    operation("gmail", "search", "Search the signed-in user's Gmail using Gmail search syntax.", query, page) { a ->
        endpoint(GMAIL, "messages", query = mapOf("q" to a.required("query"), "maxResults" to "25", "pageToken" to a.text("page_token"))).get().build()
    },
    operation("gmail", "read", "Read a Gmail message, including headers and available plain text body.", messageId, decode = ::plainMail) { a ->
        endpoint(GMAIL, "messages", a.required("message_id"), query = mapOf("format" to "full")).get().build()
    },
    operation("gmail", "create_draft", "Create an unsent Gmail draft.", to, subject, text, writes = true) { a ->
        endpoint(GMAIL, "drafts").json("POST", buildJsonObject { put("message", mail(a)) })
    },
    operation("gmail", "send", "Send an email immediately from the signed-in account to the specified address.", to, subject, text, writes = true) { a ->
        endpoint(GMAIL, "messages", "send").json("POST", mail(a))
    },
    operation("drive", "search", "Search visible Drive files with Drive query syntax.", query.copy(required = false), page) { a ->
        endpoint(DRIVE, "files", query = mapOf("q" to (a.text("query")?.let { "trashed = false and ($it)" } ?: "trashed = false"),
            "pageSize" to "25", "pageToken" to a.text("page_token"), "fields" to "nextPageToken,files(id,name,mimeType,description,modifiedTime,webViewLink,size)")).get().build()
    },
    operation("drive", "metadata", "Read Drive file metadata.", fileId) { a ->
        endpoint(DRIVE, "files", a.required("file_id"), query = mapOf("fields" to "id,name,mimeType,description,modifiedTime,webViewLink,size,parents,trashed")).get().build()
    },
    operation("drive", "read_text", "Download an existing plain text file from Drive. Use Google Docs or Sheets tools for native documents.", fileId) { a ->
        endpoint(DRIVE, "files", a.required("file_id"), query = mapOf("alt" to "media")).header("Accept", "text/plain").get().build()
    },
    operation("drive", "create", "Create a plain text file in Drive.", Field("name", "File name"), content, Field("parent_id", "Destination folder ID", false), writes = true) { a ->
        val meta = buildJsonObject {
            put("name", a.required("name"))
            put("mimeType", "text/plain")
            a.text("parent_id")?.let { put("parents", buildJsonArray { add(JsonPrimitive(it)) }) }
        }
        driveUpload("POST", null, meta, a.text("content") ?: throw IllegalArgumentException("Expected text content"))
    },
    operation("drive", "update", "Rename or replace the text content of an existing plain text Drive file.", fileId,
        Field("name", "New file name", false), content.copy(required = false), writes = true) { a ->
        val id = a.required("file_id")
        val meta = a.payload("name" to "name")
        val replacement = a.text("content")
        require(meta.isNotEmpty() || replacement != null) { "Supply name or content" }
        if (replacement == null) endpoint(DRIVE, "files", id).json("PATCH", meta) else driveUpload("PATCH", id, meta, replacement)
    },
    operation("drive", "trash", "Move the specified Drive file to trash, where it can be restored.", fileId, writes = true) { a ->
        endpoint(DRIVE, "files", a.required("file_id")).json("PATCH", buildJsonObject { put("trashed", true) })
    },
    operation("calendar", "events", "List upcoming events or search for events in a calendar.", calendarId, query.copy(required = false),
        start.copy(required = false), end.copy(required = false), page) { a ->
        endpoint(CALENDAR, "calendars", a.calendar(), "events", query = mapOf("q" to a.text("query"), "timeMin" to a.text("start"),
            "timeMax" to a.text("end"), "maxResults" to "30", "singleEvents" to "true", "orderBy" to "startTime", "pageToken" to a.text("page_token"))).get().build()
    },
    operation("calendar", "free_busy", "Find busy intervals to calculate available time in a calendar.", calendarId, start, end) { a ->
        endpoint(CALENDAR, "freeBusy").json("POST", buildJsonObject {
            put("timeMin", a.required("start")); put("timeMax", a.required("end"))
            put("items", buildJsonArray { add(buildJsonObject { put("id", a.calendar()) }) })
        })
    },
    operation("calendar", "create_event", "Create an event on the selected calendar.", calendarId, title.copy(required = true), start, end,
        Field("description", "Event description", false), writes = true) { a ->
        endpoint(CALENDAR, "calendars", a.calendar(), "events").json("POST", calendarEvent(a))
    },
    operation("calendar", "update_event", "Update an existing event's title, description or times.", calendarId, eventId, title, start.copy(required = false), end.copy(required = false),
        Field("description", "Event description", false), writes = true) { a ->
        endpoint(CALENDAR, "calendars", a.calendar(), "events", a.required("event_id")).json("PATCH", calendarEvent(a))
    },
    operation("calendar", "delete_event", "Delete the specified calendar event.", calendarId, eventId, writes = true) { a ->
        endpoint(CALENDAR, "calendars", a.calendar(), "events", a.required("event_id")).delete().build()
    },
    operation("tasks", "lists", "List the Google Tasks lists for the signed-in user.", page) { a ->
        endpoint(TASKS, "users", "@me", "lists", query = mapOf("maxResults" to "30", "pageToken" to a.text("page_token"))).get().build()
    },
    operation("tasks", "list", "List tasks on a Google Tasks list.", taskList, page) { a ->
        endpoint(TASKS, "lists", a.required("task_list_id"), "tasks", query = mapOf("maxResults" to "30", "pageToken" to a.text("page_token"))).get().build()
    },
    operation("tasks", "create", "Add a task to a Google Tasks list.", taskList, title.copy(required = true),
        Field("notes", "Task notes", false), Field("due", "RFC 3339 due date", false), writes = true) { a ->
        endpoint(TASKS, "lists", a.required("task_list_id"), "tasks").json("POST", a.payload("title" to "title", "notes" to "notes", "due" to "due"))
    },
    operation("tasks", "complete", "Mark a Google Tasks task complete.", taskList, taskId, writes = true) { a ->
        endpoint(TASKS, "lists", a.required("task_list_id"), "tasks", a.required("task_id")).json("PATCH", buildJsonObject { put("status", "completed") })
    },
    operation("tasks", "delete", "Delete a task from the selected Google Tasks list.", taskList, taskId, writes = true) { a ->
        endpoint(TASKS, "lists", a.required("task_list_id"), "tasks", a.required("task_id")).delete().build()
    },
    operation("contacts", "search", "Search personal Google contacts for names and email addresses.", query) { a ->
        endpoint(PEOPLE, "people:searchContacts", query = mapOf("query" to a.required("query"), "readMask" to "names,emailAddresses", "pageSize" to "20")).get().build()
    },
    operation("docs_sheets", "get_document", "Read a Google document and its structured contents.", documentId) { a ->
        endpoint(DOCS, "documents", a.required("document_id"), query = mapOf("includeTabsContent" to "true")).get().build()
    },
    operation("docs_sheets", "append_document", "Append text to the end of a Google document.", documentId, content, writes = true) { a ->
        endpoint(DOCS, "documents", a.required("document_id") + ":batchUpdate").json("POST", buildJsonObject {
            put("requests", buildJsonArray { add(buildJsonObject { put("insertText", buildJsonObject {
                put("text", a.required("content")); put("endOfSegmentLocation", buildJsonObject {})
            }) }) })
        })
    },
    operation("docs_sheets", "get_cells", "Read cells in an A1 range of a spreadsheet.", spreadsheetId, range) { a ->
        endpoint(SHEETS, "spreadsheets", a.required("spreadsheet_id"), "values", a.required("range")).get().build()
    },
    operation("docs_sheets", "update_cells", "Replace cells in an A1 range with raw values. Values must be an array of rows.", spreadsheetId, range,
        Field("values", "Rows containing text, numerical or boolean cells", type = "array"), writes = true) { a ->
        val values = a["values"] as? JsonArray ?: throw IllegalArgumentException("Expected rows in values")
        require(values.isNotEmpty() && values.all { row -> row is JsonArray && row.all { it is JsonPrimitive } }) { "Expected scalar cells" }
        endpoint(SHEETS, "spreadsheets", a.required("spreadsheet_id"), "values", a.required("range"), query = mapOf("valueInputOption" to "RAW"))
            .json("PUT", buildJsonObject { put("majorDimension", "ROWS"); put("values", values) })
    },
    operation("youtube", "search", "Search YouTube for videos.", query, page) { a ->
        youtube(a, "search", "q" to a.required("query"), "type" to "video")
    },
    operation("youtube", "subscriptions", "List subscriptions on the signed-in YouTube account.", page) { a ->
        youtube(a, "subscriptions", "mine" to "true")
    },
    operation("youtube", "playlists", "List playlists on the signed-in YouTube account.", page) { a ->
        youtube(a, "playlists", "mine" to "true")
    },
    operation("youtube", "video", "Read video details including title, duration and statistics.", Field("video_id", "YouTube video ID")) { a ->
        endpoint(YOUTUBE, "videos", query = mapOf("part" to "snippet,contentDetails,statistics", "id" to a.required("video_id"))).get().build()
    },
)

private fun youtube(a: JsonObject, path: String, vararg query: Pair<String, String>): Request =
    endpoint(YOUTUBE, path, query = mapOf("part" to "snippet", "maxResults" to "25", "pageToken" to a.text("page_token"), *query)).get().build()

private val operations: List<Operation> = legacyOperations + listOf(
    operation("gmail", "list_messages", "List Gmail messages for an authorized account.", page) { args ->
        endpoint(GMAIL, "messages", query = mapOf("maxResults" to "25", "pageToken" to args.text("page_token"))).get().build()
    }.copy(connectorPermission = GoogleConnectorPermission.READ_MAIL),
    operation("gmail", "trash_message", "Move a Gmail message to trash.", messageId, writes = true) { args ->
        endpoint(GMAIL, "messages", args.required("message_id"), "trash").json("POST", buildJsonObject {})
    }.copy(connectorPermission = GoogleConnectorPermission.MANAGE_MAIL),
) + legacyOperations.mapNotNull { spec ->
    when (spec.name) {
        "google_gmail_search" -> spec.copy(id = "search_messages", connectorPermission = GoogleConnectorPermission.READ_MAIL)
        "google_gmail_read" -> spec.copy(id = "read_message", connectorPermission = GoogleConnectorPermission.READ_MAIL)
        "google_gmail_send" -> spec.copy(id = "send_message", connectorPermission = GoogleConnectorPermission.MANAGE_MAIL)
        "google_calendar_events" -> spec.copy(id = "list_events", connectorPermission = GoogleConnectorPermission.READ_CALENDAR)
        "google_calendar_create_event", "google_calendar_update_event", "google_calendar_delete_event" ->
            spec.copy(connectorPermission = GoogleConnectorPermission.MANAGE_CALENDAR)
        else -> null
    }
}

private fun JsonObject.calendar() = text("calendar_id") ?: "primary"

private fun calendarEvent(a: JsonObject) = buildJsonObject {
    a.text("title")?.let { put("summary", it) }
    a.text("description")?.let { put("description", it) }
    a.text("start")?.let { date -> put("start", buildJsonObject { put("dateTime", date) }) }
    a.text("end")?.let { date -> put("end", buildJsonObject { put("dateTime", date) }) }
}

private fun driveUpload(method: String, id: String?, meta: JsonObject, text: String): Request {
    val path = if (id == null) arrayOf("files") else arrayOf("files", id)
    val multipart: RequestBody = MultipartBody.Builder().setType(relatedType)
        .addPart(meta.toString().toRequestBody(jsonType)).addPart(text.toRequestBody(textType)).build()
    return endpoint(DRIVE_UPLOAD, *path, query = mapOf("uploadType" to "multipart")).method(method, multipart).build()
}

private fun mail(a: JsonObject): JsonObject {
    val address = a.required("to")
    require(address.matches(Regex("[A-Za-z0-9.!#%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z0-9-]+"))) { "Expected one recipient email address" }
    val encoder = Base64.getEncoder()
    val title = encoder.encodeToString(a.required("subject").toByteArray())
    val body = Base64.getMimeEncoder().encodeToString(a.required("text").toByteArray())
    val message = "To: $address\r\nSubject: =?UTF-8?B?$title?=\r\nMIME-Version: 1.0\r\n" +
        "Content-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n$body"
    return buildJsonObject { put("raw", Base64.getUrlEncoder().withoutPadding().encodeToString(message.toByteArray())) }
}

private fun plainMail(json: String): String {
    val message = Json.parseToJsonElement(json) as? JsonObject ?: return json
    val payload = message["payload"] as? JsonObject ?: return json
    fun plainParts(part: JsonObject, depth: Int): List<String> {
        if (depth > 10) return emptyList()
        val direct = if (part.text("mimeType") == "text/plain") {
            (part["body"] as? JsonObject)?.text("data")?.let {
                runCatching { String(Base64.getUrlDecoder().decode(it), Charsets.UTF_8) }.getOrNull()
            }
        } else null
        return listOfNotNull(direct) + (part["parts"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            .flatMap { plainParts(it, depth + 1) }
    }
    return buildJsonObject {
        for (key in listOf("id", "threadId", "snippet", "internalDate")) message[key]?.let { put(key, it) }
        payload["headers"]?.let { put("headers", it) }
        put("plainText", plainParts(payload, 0).joinToString("\n"))
    }.toString()
}

/** Same operations as the live connector, including per-account permission variants. */
internal fun googleRegistryEntries(): List<RegistryTool> {
    val services = mapOf("gmail" to "Gmail", "drive" to "雲端硬碟", "calendar" to "日曆", "tasks" to "工作清單", "contacts" to "聯絡人", "docs_sheets" to "雲端文件", "youtube" to "YouTube")
    val verbs = mapOf(
        "search" to "搜尋內容", "read" to "讀取信件", "create_draft" to "建立草稿", "send" to "傳送郵件",
        "metadata" to "取得檔案資訊", "read_text" to "讀取文字", "create" to "新增項目", "update" to "更新檔案",
        "trash" to "移到垃圾桶", "events" to "查詢行程", "free_busy" to "查詢忙碌時段", "create_event" to "建立活動",
        "update_event" to "修改活動", "delete_event" to "刪除活動", "lists" to "列出工作清單", "list" to "列出工作項目",
        "complete" to "完成工作", "delete" to "刪除工作", "get_document" to "讀取文件", "append_document" to "附加文字",
        "get_cells" to "讀取試算表儲存格", "update_cells" to "更新試算表儲存格", "subscriptions" to "查詢訂閱頻道",
        "playlists" to "查詢播放清單", "video" to "查詢影片資料", "list_messages" to "列出信件", "trash_message" to "將信件移到垃圾桶",
        "search_messages" to "搜尋信件", "read_message" to "讀取信件", "send_message" to "傳送信件", "list_events" to "列出行程",
    )
    return operations.map { spec ->
        val name = services.getValue(spec.service) + verbs.getValue(spec.id)
        val fields = spec.fields.map { it.name + if (it.required) "*" else "" } + if (spec.connectorPermission != null) listOf("account_email") else emptyList()
        RegistryTool(spec.name, name, "Google 連接服務", if (spec.writes) "高・修改帳戶" else "中・讀取帳戶",
            "使用${if (spec.connectorPermission == null) "已連結的 Google 服務" else "已個別授權的帳戶"}執行「$name」，受限於帳戶授權範圍。",
            fields.joinToString("、").ifBlank { "無" }, false)
    }
}
