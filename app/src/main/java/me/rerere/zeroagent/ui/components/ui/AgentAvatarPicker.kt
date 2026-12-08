package me.rerere.zeroagent.ui.components.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.ui.components.ai.useCropLauncher
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import org.koin.compose.koinInject

private val avatarShape = RoundedCornerShape(percent = 27)
@Composable
internal fun AgentAvatarBadge(name: String, avatar: Avatar, modifier: Modifier) {
    Surface(modifier.then(Modifier.size(32.dp)), shape = avatarShape, color = MaterialTheme.colorScheme.surfaceVariant) {
        when (avatar) {
            Avatar.Dummy -> ZeroFlowAvatarMark()
            is Avatar.Character -> AgentCharacter(avatar.index, Modifier.fillMaxSize())
            is Avatar.Emoji -> Box(
                Modifier.fillMaxSize().then(avatar.colorIndex?.let { Modifier.background(agentEmojiBackground(it)) } ?: Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(avatar.content, maxLines = 1, textAlign = TextAlign.Center,
                    autoSize = TextAutoSize.StepBased(9.sp, 40.sp), modifier = Modifier.padding(3.dp))
            }
            is Avatar.Image -> AsyncImage(avatar.url, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditableAgentAvatar(name: String, avatar: Avatar, modifier: Modifier = Modifier, showLabel: Boolean = false, onUpdate: (Avatar) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var emoji by rememberSaveable { mutableStateOf((avatar as? Avatar.Emoji)?.content.orEmpty()) }
    var tint by rememberSaveable { mutableIntStateOf((avatar as? Avatar.Emoji)?.colorIndex ?: 0) }
    var importFailed by rememberSaveable { mutableStateOf(false) }
    val files: FilesManager = koinInject()
    val (_, crop) = useCropLauncher(
        aspectRatio = 1f to 1f,
        freeStyleCropEnabled = false,
        onCroppedImageReady = { uri ->
            val copy = withContext(Dispatchers.IO) {
                files.createChatFilesByContents(listOf(uri), maxBytes = 16L * 1024 * 1024).firstOrNull()
            }
            if (copy == null) importFailed = true else {
                onUpdate(Avatar.Image(copy.toString()))
                open = false
            }
        },
    )
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) crop(uri)
    }
    val editLabel = stringResource(R.string.agent_avatar_edit)
    Box(modifier.then(Modifier.size(52.dp)).clip(avatarShape).semantics { contentDescription = editLabel }
        .clickable(role = Role.Button) { open = true }) {
        AgentAvatarBadge(name, avatar, Modifier.fillMaxSize())
        Surface(Modifier.size(24.dp).align(Alignment.BottomEnd), CircleShape,
            color = MaterialTheme.colorScheme.surface) {
            Box(contentAlignment = Alignment.Center) { Icon(ZeroIcons.Edit, null, Modifier.size(13.dp)) }
        }
    }
    if (showLabel) TextButton(onClick = { open = true }) { Text(editLabel) }
    if (!open) return
    ZeroAgentModalBottomSheet(
        onDismissRequest = { open = false },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(editLabel, style = MaterialTheme.typography.titleLarge)
            val tabs = listOf(R.string.agent_avatar_characters, R.string.agent_avatar_emoji, R.string.agent_avatar_photo)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { index, label ->
                    FilterChip(selected = tab == index, onClick = { tab = index },
                        label = { Text(stringResource(label)) }, modifier = Modifier.weight(1f))
                }
            }
            when (tab) {
                0 -> AgentCharacterSections(avatar) { index ->
                    onUpdate(Avatar.Character(index))
                    open = false
                }
                1 -> {
                    OutlinedTextField(emoji, { emoji = it.take(24) }, label = { Text(stringResource(R.string.agent_avatar_emoji)) }, singleLine = true)
                    (0 until agentEmojiColorCount).chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            row.forEach { index ->
                                val label = stringResource(R.string.agent_avatar_color, index + 1)
                                val stroke = if (tint == index) MaterialTheme.colorScheme.onSurface else Color.Transparent
                                Box(Modifier.size(48.dp).semantics { contentDescription = label }
                                    .selectable(selected = tint == index, role = Role.RadioButton) { tint = index }, contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(40.dp).border(2.dp, stroke, CircleShape).clip(CircleShape)
                                        .background(agentEmojiBackground(index)))
                                }
                            }
                        }
                    }
                    Button(enabled = emoji.isNotBlank(), onClick = { onUpdate(Avatar.Emoji(emoji.trim(), tint)); open = false }) {
                        Text(stringResource(R.string.agent_hub_save))
                    }
                }
                else -> {
                    Button(onClick = { importFailed = false; picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(stringResource(R.string.agent_avatar_photo))
                    }
                    if (importFailed) Text(stringResource(R.string.agent_hub_save_error), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
