package me.rerere.zeroagent.ui.components.ui

import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.rerere.zeroagent.ui.mochi.normalizeColorSpace

private object Portrait {
    var bitmap by mutableStateOf<Bitmap?>(null)
    var loaded = false
    val lock = Mutex()
}

@Composable
internal fun UserContactAvatar(modifier: Modifier = Modifier, contentDescription: String? = null, editable: Boolean = false) {
    val context = LocalContext.current.applicationContext
    val target = remember { File(context.filesDir, "personal-portrait.png") }
    LaunchedEffect(target) {
        Portrait.lock.withLock {
            if (!Portrait.loaded) {
                Portrait.bitmap = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(target.path) }
                Portrait.loaded = true
            }
        }
    }
    val photo = Portrait.bitmap
    val description = contentDescription ?: if (editable) "從相簿選擇大頭照" else "個人大頭照"
    val picker = if (editable) {
        val scope = rememberCoroutineScope()
        val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            if (uri != null) scope.launch {
                try {
                    Portrait.lock.withLock {
                        Portrait.bitmap = withContext(Dispatchers.IO) {
                            val image = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                                val scale = minOf(1f, 768f / maxOf(info.size.width, info.size.height))
                                decoder.setTargetSize(maxOf(1, (info.size.width * scale).toInt()), maxOf(1, (info.size.height * scale).toInt()))
                                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            }
                            val temp = File.createTempFile("portrait", ".tmp", context.filesDir)
                            try {
                                temp.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                                android.system.Os.rename(temp.path, target.path)
                            } finally { temp.delete() }
                            image
                        }
                        Portrait.loaded = true
                    }
                } catch (e: CancellationException) { throw e } catch (_: Exception) {
                    me.rerere.zeroagent.ui.components.ui.TopNotice.post("讀取圖片失敗，請選擇其他圖片")
                }
            }
        }
        Modifier.clickable(role = Role.Button) { launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
    } else Modifier
    val face = modifier.aspectRatio(1f).clip(MochiCapsule).then(picker).semantics { this.contentDescription = description }
    if (photo != null) Image(photo.asImageBitmap(), null, face, contentScale = ContentScale.Crop)
    else Canvas(face) {
        val unit = size.minDimension / 100f
        val ink = Color(0xFFF7FAFE)
        drawCircle(Brush.verticalGradient(listOf(Color(0xFFAFBECE), Color(0xFF71849D)).normalizeColorSpace()))
        drawCircle(ink, 17.5f * unit, Offset(50f * unit, 37f * unit))
        drawOval(ink, Offset(15f * unit, 61f * unit), Size(70f * unit, 57f * unit))
    }
    if (editable && photo != null) {
        val scope = rememberCoroutineScope()
        MochiButton(
            onClick = { scope.launch {
            Portrait.lock.withLock {
                if (withContext(Dispatchers.IO) { !target.exists() || target.delete() }) Portrait.bitmap = null
            }
        } },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_use_default_avatar)) }
    }
}
