package me.rerere.zeroagent.ui.components.ui

import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import org.koin.compose.koinInject

private val avatarShape = RoundedCornerShape(percent = 27)
@Composable
internal fun AgentAvatarBadge(name: String, avatar: Avatar, modifier: Modifier) {
    Surface(modifier.then(Modifier.size(32.dp)), shape = avatarShape, color = MaterialTheme.colorScheme.surfaceVariant) {
        when (avatar) {
            is Avatar.Image -> AsyncImage(avatar.url, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else -> ZeroFlowAvatarMark()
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
        Surface(Modifier.size(24.dp).align(Alignment.BottomEnd), CircleShape,
            color = MaterialTheme.colorScheme.surface) {
            Box(contentAlignment = Alignment.Center) { Icon(ZeroIcons.Edit, null, Modifier.size(13.dp)) }
        }
    }
    if (!open) return
    ZeroAgentModalBottomSheet(
        onDismissRequest = { open = false },
        sheetState = io.github.neoruaa.glasmio.ui.rememberGlasmioSheetState(dragEnabled = true),
    ) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(editLabel, style = MaterialTheme.typography.titleLarge)
            GlasmioButton(emphasis = GlassEmphasis.Prominent, onClick = {
                importFailed = false
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.agent_avatar_photo)) }
            GlasmioButton(size = GlasmioButtonSize.Small, onClick = {
                onUpdate(Avatar.Dummy)
                open = false
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.agent_avatar_restore)) }
            if (importFailed) Text(stringResource(R.string.agent_hub_save_error), color = MaterialTheme.colorScheme.error)
        }
    }
}
