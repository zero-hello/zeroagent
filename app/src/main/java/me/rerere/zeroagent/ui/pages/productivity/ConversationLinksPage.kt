package me.rerere.zeroagent.ui.pages.productivity

import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiCheckbox
import me.rerere.zeroagent.ui.mochi.PreferenceField
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import me.rerere.zeroagent.ui.mochi.ContentCard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.productivity.*
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.sync.s3.S3Client
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import org.koin.compose.koinInject
import java.time.Instant
import kotlin.uuid.Uuid

@Composable
fun ConversationLinksPage(conversationId: String? = null) {
    val context = LocalContext.current
    val nav = LocalNavController.current
    val settings = LocalSettings.current
    val repository: ConversationRepository = koinInject()
    val http: HttpClient = koinInject()
    val store = remember { ProjectStore.get(context) }
    val config = remember(settings.s3Config) { runCatching { ConversationLinks.checkedConfig(settings.s3Config) } }
    var messages by remember { mutableStateOf<List<UIMessage>>(emptyList()) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var title by remember { mutableStateOf("分享對話") }
    var preview by remember { mutableStateOf("") }
    var prepared by remember { mutableStateOf(false) }
    var privateBucket by remember { mutableStateOf(false) }
    var expires by remember { mutableIntStateOf(3600) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var records by remember { mutableStateOf(store.shareLinks()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(conversationId) {
        try {
            val conversation = conversationId?.let { repository.getConversationById(Uuid.parse(it)) }
            title = conversation?.title?.ifBlank { "分享對話" } ?: "分享對話"
            messages = conversation?.currentMessages.orEmpty().filter {
                it.role in listOf(MessageRole.USER, MessageRole.ASSISTANT) && it.toText().isNotBlank()
            }
            selected = messages.map { it.id.toString() }.toSet()
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { notice = "對話讀取失敗，未上傳內容。" }
    }
    fun copyUrl(link: ConversationLink) {
        try {
            val url = ConversationLinks.url(config.getOrThrow(), link)
            val clip = ClipData.newPlainText("ZeroAgent 分享連結", url)
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
            notice = "連結已複製；持有連結的人可在到期前閱讀。"
        } catch (_: Exception) { notice = "無法複製：請確認連結未到期，且目前 S3 設定對應原儲存位置。" }
    }
    Scaffold(topBar = { MochiTitleBar(
        title = androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_chat_sharing_links),
        navigationIcon = { BackButton() },
        backdrop = LocalMochiBackdrop.current,
    ) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_the_message_and_preview_before_uploading))
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_private_storage_buckets_are_required_the_period))
            if (config.isFailure) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_go_to_the_backup_page_to_set), color = MaterialTheme.colorScheme.error)
            MochiButton(
                onClick = { nav.navigate(Screen.Backup) },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_configure_the_s3_storage_service)) }
            if (messages.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_open_the_tools_menu_from_a_conversation))
            messages.forEach { message ->
                Row(Modifier.fillMaxWidth()) {
                    MochiCheckbox(checked = message.id.toString() in selected, enabled = !busy, onCheckedChange = { checked ->
                        selected = if (checked) selected + message.id.toString() else selected - message.id.toString()
                        prepared = false
                    })
                    Text((if (message.role == MessageRole.USER) "你：" else "AI：") + message.toText().take(160), Modifier.weight(1f).padding(top = 12.dp))
                }
            }
            MochiButton(
                enabled = !busy && selected.isNotEmpty(),
                onClick = {
                preview = messages.filter { it.id.toString() in selected }.joinToString("\n\n") {
                    (if (it.role == MessageRole.USER) "你：\n" else "AI：\n") + it.toText()
                }
                prepared = true
            },
                style = MochiButtonStyle.Tonal,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_preview_selection)) }
            if (prepared) {
                PreferenceField(title, { title = it }, enabled = !busy, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_share_the_title)) }, modifier = Modifier.fillMaxWidth())
                PreferenceField(preview, { preview = it }, enabled = !busy, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_content_can_be_posted_first_to_delete)) }, minLines = 6, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(900 to "15 分鐘", 3600 to "1 小時", 86400 to "1 天", 604800 to "7 天").forEach { (seconds, label) ->
                        MochiButton(
                            onClick = { expires = seconds },
                            modifier = Modifier.semantics { this.selected = expires == seconds },
                            style = if (expires == seconds) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                            enabled = !busy,
                            minHeight = MochiButtonDefaults.IconSizeSmall,
                            contentPadding = MochiButtonDefaults.BarContentPadding,
                        ) { Text(label) }
                    }
                }
                Row {
                    MochiCheckbox(privateBucket, enabled = !busy, onCheckedChange = { privateBucket = it })
                    Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_the_bucket_has_been_confirmed_to_be), Modifier.weight(1f).padding(top = 12.dp))
                }
                MochiButton(
                    style = MochiButtonStyle.Filled,
                    enabled = !busy && config.isSuccess && privateBucket && preview.isNotBlank(),
                    onClick = {
                    busy = true; notice = null
                    val selectedConfig = config.getOrThrow()
                    val now = Instant.now().epochSecond
                    val record = ConversationLink(title = title, endpoint = selectedConfig.endpoint, bucket = selectedConfig.bucket,
                        region = selectedConfig.region, pathStyle = selectedConfig.pathStyle, createdAt = now, expiresAt = now + expires)
                    val payload = ConversationLinks.html(title, preview)
                    scope.launch {
                        val client = S3Client(selectedConfig, http)
                        var recorded = false
                        try {
                            client.putObject(record.objectKey, payload, "text/html; charset=utf-8").getOrThrow()
                            withContext(NonCancellable + Dispatchers.IO) { store.saveLink(record); recorded = true }
                            records = store.shareLinks(); copyUrl(record)
                        } catch (cancel: CancellationException) { throw cancel }
                        catch (_: Exception) { notice = "上傳或紀錄保存失敗，請檢查 S3 連線和權限；請到儲存桶檢查 zeroagent-shares 下是否留下檔案。" }
                        finally {
                            if (!recorded) withContext(NonCancellable) { client.deleteObject(record.objectKey) }
                            busy = false
                        }
                    }
                },
                ) { Text(if (busy) "處理中…" else "確認上傳並建立連結") }
            }
            notice?.let { Text(it) }
            MochiHorizontalDivider()
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_shares_that_have_been_created), style = MaterialTheme.typography.titleLarge)
            records.sortedByDescending { it.createdAt }.forEach { link ->
                ContentCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(link.title, style = MaterialTheme.typography.titleMedium)
                        Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_expires, Instant.ofEpochSecond(link.expiresAt)))
                        Text("${link.endpoint} / ${link.bucket}", style = MaterialTheme.typography.bodySmall)
                        val sameLocation = config.getOrNull()?.let { ConversationLinks.matches(it, link) } == true
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MochiButton(
                                enabled = !busy && sameLocation && link.expiresAt > Instant.now().epochSecond,
                                onClick = { copyUrl(link) },
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_copy_link)) }
                            MochiButton(
                                enabled = !busy && sameLocation,
                                onClick = {
                                busy = true
                                val current = config.getOrThrow()
                                scope.launch {
                                    try {
                                        S3Client(current, http).deleteObject(link.objectKey).getOrThrow()
                                        withContext(NonCancellable + Dispatchers.IO) { store.removeLink(link.id) }
                                        records = store.shareLinks(); notice = "已撤回並刪除遠端分享檔案。"
                                    } catch (cancel: CancellationException) { throw cancel }
                                    catch (_: Exception) { notice = "撤回失敗，連結紀錄已保留，請檢查原儲存桶與刪除權限後重試。" }
                                    finally { busy = false }
                                }
                            },
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_revoke_link_and_delete_file)) }
                        }
                        if (!sameLocation) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_restore_the_original_s3_configuration_of_this))
                    }
                }
            }
        }
    }
}
