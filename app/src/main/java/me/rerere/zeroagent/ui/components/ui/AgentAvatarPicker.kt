package me.rerere.zeroagent.ui.components.ui

import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiSuperellipse
import me.rerere.zeroagent.ui.mochi.ContentSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.ui.components.ai.useCropLauncher
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import org.koin.compose.koinInject

private val avatarShape = MochiSuperellipse()
@Composable
internal fun AgentAvatarBadge(name: String, avatar: Avatar, modifier: Modifier) {
    MochiSurface(modifier.then(Modifier.size(32.dp)), shape = avatarShape, color = MaterialTheme.colorScheme.surfaceVariant) {
        when (avatar) {
            is Avatar.Image -> AsyncImage(avatar.url, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else -> AgentAvatarContentMark()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditableAgentAvatar(name: String, avatar: Avatar, modifier: Modifier = Modifier, onUpdate: (Avatar) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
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
        MochiSurface(Modifier.size(24.dp).align(Alignment.BottomEnd), shape = MochiCapsule,
            color = MaterialTheme.colorScheme.surface) {
            Box(contentAlignment = Alignment.Center) { Icon(ZeroIcons.Edit, null, Modifier.size(13.dp)) }
        }
    }
    if (!open) return
    ContentSheet(
        onDismissRequest = { open = false },
        sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large)),
    ) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(editLabel, style = MaterialTheme.typography.titleLarge)
            MochiButton(
                style = MochiButtonStyle.Filled,
                onClick = {
                importFailed = false
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.agent_avatar_photo)) }
            MochiButton(
                onClick = {
                onUpdate(Avatar.Dummy)
                open = false
            },
                modifier = Modifier.fillMaxWidth(),
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(R.string.agent_avatar_restore)) }
            if (importFailed) Text(stringResource(R.string.agent_hub_save_error), color = MaterialTheme.colorScheme.error)
        }
    }
}
