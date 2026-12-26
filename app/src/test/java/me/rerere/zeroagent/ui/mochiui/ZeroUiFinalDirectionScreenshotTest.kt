package me.rerere.zeroagent.ui.mochiui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.ui.mochi.AppPalette
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h780dp-mdpi")
class ZeroUiFinalDirectionScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    @Test fun conversationFirst() = capture("conversation-first", Direction.Conversation)
    @Test fun familiarContacts() = capture("familiar-contacts", Direction.Contacts)
    @Test fun dailyOverview() = capture("daily-overview", Direction.Overview)

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(file: String, direction: Direction) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        compose.setContent { me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) { Conversations(direction) } }
        val target = File(output, "direction-$file.png")
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.length() > 0)
    }
}

private enum class Direction { Conversation, Contacts, Overview }
private data class Contact(val initials: String, val title: String, val preview: String, val time: String, val tint: Color)
private val contacts = listOf(
    Contact("Z", "ZeroAgent", "我把你要看的行程整理好了。", "17:20", Color(0xFF94BDF0)),
    Contact("M", "米露", "週五的提醒已新增。", "16:03", Color(0xFFA9CFB7)),
    Contact("N", "日常小隊", "我們分頭確認了三件事。", "昨天", Color(0xFFC4B4E4)),
)
private val canvas = Color(0xFF16181D)
private val card = Color(0xFF232730)
private val ink = Color(0xFFEAECEF)
private val muted = Color(0xFFA1A9B7)
private val blue = Color(0xFF2F8CFF)

@Composable
private fun Conversations(direction: Direction) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1C2029), canvas)))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 26.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ZeroAgent", color = ink, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Box(Modifier.size(48.dp).background(card, CircleShape), contentAlignment = Alignment.Center) {
                    Text("+", color = ink, style = MaterialTheme.typography.headlineSmall)
                }
            }
            Spacer(Modifier.height(24.dp))
            when (direction) {
                Direction.Conversation -> ContactsList(highlightFirst = true)
                Direction.Contacts -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        contacts.forEach { contact ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Disc(contact, 56)
                                Text(contact.title, color = ink, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                    ContactsList(highlightFirst = false)
                }
                Direction.Overview -> {
                    Column(Modifier.fillMaxWidth().background(card, RoundedCornerShape(24.dp)).padding(18.dp)) {
                        Text("今天的對話", color = muted, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        Text("行程與提醒已更新", color = ink, style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(20.dp))
                    ContactsList(highlightFirst = false)
                }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).height(60.dp).background(card, CircleShape),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("對話", "團隊", "我的").forEachIndexed { i, label ->
                    Text(label, color = if (i == 0) blue else muted, style = MaterialTheme.typography.titleSmall)
                }
            }
            Box(Modifier.size(60.dp).background(card, CircleShape), contentAlignment = Alignment.Center) {
                Text("搜尋", color = ink, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ContactsList(highlightFirst: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        contacts.forEachIndexed { i, contact ->
            val background = if (i == 0 && highlightFirst) card else Color.Transparent
            Row(Modifier.fillMaxWidth().background(background, RoundedCornerShape(24.dp)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Disc(contact, 48)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(contact.title, color = ink, style = MaterialTheme.typography.titleMedium)
                    Text(contact.preview, color = muted, style = MaterialTheme.typography.bodySmall)
                }
                Text(contact.time, color = muted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Disc(contact: Contact, dimension: Int) {
    Box(Modifier.size(dimension.dp).background(contact.tint, CircleShape), contentAlignment = Alignment.Center) {
        Text(contact.initials, color = canvas, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}
