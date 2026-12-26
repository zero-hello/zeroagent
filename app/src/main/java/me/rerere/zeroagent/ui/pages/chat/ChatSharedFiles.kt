package me.rerere.zeroagent.ui.pages.chat

import ui.feice.mochi.basic.MochiSurface
import app.zeroagent.mochi.mochiRoundedShape
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toFile
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import me.rerere.zeroagent.ui.components.ui.ToastType
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.ui.components.ui.ImagePreviewDialog
import me.rerere.zeroagent.ui.mochi.ContentSheet
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.mochi.ZeroIcons

internal data class SharedChatFile(val url: String, val name: String, val mime: String) {
    val isImage: Boolean get() = mime.startsWith("image/")
}

internal fun Conversation.sharedChatFiles(): List<SharedChatFile> = messageNodes.asSequence()
    .flatMap { it.messages.asSequence() }
    .flatMap { it.parts.asSequence() }
    .flatMap(::sharedFilesIn)
    .filter { it.url.isNotBlank() }
    .distinctBy(SharedChatFile::url)
    .toList().asReversed()

private fun sharedFilesIn(part: UIMessagePart): Sequence<SharedChatFile> = when (part) {
    is UIMessagePart.Image -> sequenceOf(SharedChatFile(part.url, attachmentName(part.url, "圖片"), "image/*"))
    is UIMessagePart.Document -> sequenceOf(SharedChatFile(part.url, part.fileName, part.mime))
    is UIMessagePart.Audio -> sequenceOf(SharedChatFile(part.url, attachmentName(part.url, "音訊"), "audio/*"))
    is UIMessagePart.Video -> sequenceOf(SharedChatFile(part.url, attachmentName(part.url, "影片"), "video/*"))
    is UIMessagePart.Tool -> part.output.asSequence().flatMap(::sharedFilesIn)
    else -> emptySequence()
}

private fun attachmentName(url: String, fallback: String): String =
    if (url.startsWith("data:")) fallback else url.toUri().lastPathSegment?.takeIf(String::isNotBlank) ?: fallback

@Composable
internal fun ChatSharedFilesSheet(conversation: Conversation, onDismiss: () -> Unit) {
    ContentSheet(
        onDismissRequest = onDismiss,
        sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large)),
    ) {
        ChatSharedFilesContent(conversation)
    }
}

@Composable
internal fun ChatSharedFilesContent(conversation: Conversation) {
    var selected by remember { mutableStateOf(0) }
    var preview by remember { mutableStateOf<Int?>(null) }
    val files = remember(conversation.messageNodes) { conversation.sharedChatFiles() }
    val images = remember(files) { files.filter(SharedChatFile::isImage).map(SharedChatFile::url) }
    val visible = files.filter { selected == 0 || (selected == 1) == it.isImage }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "title") { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_shared_files), style = MaterialTheme.typography.titleLarge) }
        item(key = "filters") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("全部", "圖片", "文件").forEachIndexed { index, label ->
                    MochiButton(
                        onClick = { selected = index },
                        modifier = Modifier.semantics { this.selected = selected == index },
                        style = if (selected == index) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(label) }
                }
            }
        }
        if (visible.isEmpty()) item(key = "empty") {
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_no_files_to_show), Modifier.padding(vertical = 28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(visible, key = { "file:${it.url}" }) { file ->
            SharedChatFileRow(file) { preview = images.indexOf(file.url).takeIf { it >= 0 } }
        }
    }
    preview?.let { ImagePreviewDialog(images, initialPage = it) { preview = null } }
}

@Composable
private fun SharedChatFileRow(file: SharedChatFile, onPreview: () -> Unit) {
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val uri = remember(file.url) { file.url.toUri() }
    val bytes = remember(uri) { if (uri.scheme == "file") uri.toFile().length() else null }
    MochiSurface(
        onClick = {
            if (file.isImage) onPreview() else runCatching {
                val target = when (uri.scheme) {
                    "file" -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", uri.toFile())
                    "content", "https", "http" -> uri
                    else -> error("Unsupported attachment URI")
                }
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    if (target.scheme in setOf("http", "https")) data = target else setDataAndType(target, file.mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, file.name))
            }.onFailure { toaster.show("無法開啟這個檔案", type = ToastType.Error) }
        },
        shape = mochiRoundedShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (file.isImage) {
                    var thumbnailReady by remember(file.url) { mutableStateOf(false) }
                    if (!thumbnailReady) Icon(ZeroIcons.Image, null)
                    AsyncImage(
                        model = if (uri.scheme == "file") uri.toFile() else file.url,
                        contentDescription = if (thumbnailReady) "${file.name} 縮圖" else null,
                        modifier = Modifier.size(44.dp).clip(mochiRoundedShape(10.dp)),
                        contentScale = ContentScale.Crop,
                        onSuccess = { thumbnailReady = true },
                        onError = { thumbnailReady = false },
                    )
                } else Icon(ZeroIcons.File, null)
            }
            Column(Modifier.weight(1f)) {
                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val details = listOfNotNull(file.name.substringAfterLast('.', "").uppercase().takeIf(String::isNotBlank), bytes?.let { Formatter.formatShortFileSize(context, it) })
                if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.labelMedium)
            }
            Icon(ZeroIcons.Next, null, Modifier.size(16.dp))
        }
    }
}
