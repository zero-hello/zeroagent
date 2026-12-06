package me.rerere.zeroagent.ui.components.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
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
private data class CharacterArt(val silhouette: String, val paper: Long, val ink: Long)

private val characters = listOf(
    CharacterArt("M9,25 C6,19 11,7 21,8 C26,8 25,15 30,17 C37,19 32,32 22,33 C16,34 10,31 9,25 Z", 0xFF423442, 0xFFFFB9D4),
    CharacterArt("M20,6 Q22,6 25,14 L33,16 Q37,17 34,20 L28,25 L29,32 Q30,36 26,34 L20,30 L13,34 Q9,36 10,32 L12,25 L6,20 Q3,17 7,16 L15,14 Q18,6 20,6 Z", 0xFF47382E, 0xFFFBD387),
    CharacterArt("M8,29 C1,27 5,18 11,18 C10,11 21,7 25,14 C31,11 38,18 34,23 C39,30 31,32 26,31 L12,31 Q9,31 8,29 Z", 0xFF2E4050, 0xFFB7DDFF),
    CharacterArt("M8,20 L8,9 Q8,6 11,8 L17,14 Q20,13 24,14 L31,8 Q34,6 34,10 L33,23 Q36,33 20,34 C9,34 5,29 8,20 Z", 0xFF493741, 0xFFF4C4AA),
    CharacterArt("M16,8 Q20,4 24,8 L34,17 Q37,20 34,23 L24,33 Q20,37 16,33 L6,23 Q3,20 6,17 Z", 0xFF34483F, 0xFFB1E4CE),
    CharacterArt("M20,16 C13,17 9,12 9,6 C17,5 21,9 21,14 C22,8 26,5 32,6 C32,12 28,16 23,17 C36,18 36,34 21,34 C7,34 5,20 20,16 Z", 0xFF384331, 0xFFC6DC91),
    CharacterArt("M16,10 Q20,4 25,12 L33,26 Q37,34 28,35 L12,35 Q3,35 7,27 Z", 0xFF413932, 0xFFF5E2C8),
    CharacterArt("M7,8 H11 V11 H14 V14 H26 V11 H29 V8 H33 V23 H30 V28 H26 V32 H14 V28 H10 V23 H7 Z", 0xFF4B352B, 0xFFFFB488),
    CharacterArt("M8,22 C8,6 33,6 33,22 L33,32 Q33,35 29,32 L26,29 L22,34 Q20,36 17,33 L14,29 L11,32 Q8,35 8,32 Z", 0xFF40364F, 0xFFDAD0FF),
    CharacterArt("M23,7 C15,4 7,11 7,21 C7,31 16,36 25,33 C30,32 34,28 34,24 C22,28 14,18 23,7 Z", 0xFF393B55, 0xFFD1D5FF),
    CharacterArt("M5,20 C6,4 33,4 36,20 Q36,24 27,24 L28,31 Q28,35 20,35 Q13,35 13,31 L14,24 Q4,24 5,20 Z", 0xFF4E333A, 0xFFF1B3BC),
    CharacterArt("M9,15 C13,3 28,3 32,15 L35,26 Q35,35 20,35 Q6,35 5,27 Z", 0xFF303E49, 0xFFB1D5E8),
)

internal fun agentAvatarColors(index: Int): Pair<Color, Color> =
    characters[index.mod(characters.size)].let { Color(it.paper) to Color(it.ink) }

@Composable
internal fun AgentCharacter(index: Int, modifier: Modifier = Modifier) {
    val art = characters[index.mod(characters.size)]
    val path = remember(art) { PathParser().parsePathString(art.silhouette).toPath() }
    val (paper, ink) = agentAvatarColors(index)
    Canvas(modifier.background(paper)) {
        scale(size.width / 40f, size.height / 40f, pivot = Offset.Zero) {
            drawPath(path, ink)
            val faceX = if (index.mod(characters.size) == 9) 17f else 20f
            drawCircle(paper, 1.05f, Offset(faceX - 3.3f, 23f))
            drawCircle(paper, 1.05f, Offset(faceX + 3.3f, 23f))
            drawLine(paper, Offset(faceX - 1f, 26.4f), Offset(faceX + 1f, 26.4f), 1f, StrokeCap.Round)
        }
    }
}

@Composable
internal fun AgentAvatarBadge(name: String, avatar: Avatar, modifier: Modifier) {
    Surface(modifier.then(Modifier.size(32.dp)), shape = avatarShape, color = MaterialTheme.colorScheme.surfaceVariant) {
        when (avatar) {
            Avatar.Dummy -> ZeroFlowAvatarMark()
            is Avatar.Character -> AgentCharacter(avatar.index, Modifier.fillMaxSize())
            is Avatar.Emoji -> Box(
                Modifier.fillMaxSize().then(avatar.colorIndex?.let { Modifier.background(agentAvatarColors(it).first) } ?: Modifier),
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
internal fun EditableAgentAvatar(name: String, avatar: Avatar, modifier: Modifier = Modifier, onUpdate: (Avatar) -> Unit) {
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
    if (!open) return
    ModalBottomSheet(onDismissRequest = { open = false }) {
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
                0 -> (0..11).chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { index ->
                            val label = stringResource(R.string.agent_avatar_choice, index + 1)
                            val border = if (avatar == Avatar.Character(index)) MaterialTheme.colorScheme.onSurface else Color.Transparent
                            AgentCharacter(index, Modifier.size(52.dp).border(1.dp, border, avatarShape).clip(avatarShape)
                                .semantics { contentDescription = label }.clickable(role = Role.Button) {
                                    onUpdate(Avatar.Character(index)); open = false
                                })
                        }
                    }
                }
                1 -> {
                    OutlinedTextField(emoji, { emoji = it.take(24) }, label = { Text(stringResource(R.string.agent_avatar_emoji)) }, singleLine = true)
                    (0..11).chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            row.forEach { index ->
                                val label = stringResource(R.string.agent_avatar_color, index + 1)
                                val stroke = if (tint == index) MaterialTheme.colorScheme.onSurface else Color.Transparent
                                Box(Modifier.size(48.dp).semantics { contentDescription = label }
                                    .clickable(role = Role.Button) { tint = index }, contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(40.dp).border(2.dp, stroke, CircleShape).clip(CircleShape)
                                        .background(agentAvatarColors(index).first))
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
