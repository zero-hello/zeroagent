package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.Magnifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import me.rerere.zeroagent.service.withWaitingReply
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.room.Room
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.pebbletemplates.pebble.PebbleEngine
import me.rerere.zeroagent.ui.components.ui.AgentAvatarBadge
import me.rerere.zeroagent.data.model.Avatar
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.tts.model.PlaybackState
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.ui.components.ai.ChatInput
import me.rerere.zeroagent.ui.components.richtext.MarkdownBlock
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalTTSState
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroAppearance
import me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard
import me.rerere.zeroagent.ui.designsystem.ZeroQuotePreviewCard
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost
import me.rerere.zeroagent.ui.hooks.ChatInputState
import me.rerere.zeroagent.ui.hooks.CustomTtsState
import me.rerere.zeroagent.service.AgentAppDisplay
import me.rerere.zeroagent.ui.pages.chat.ChatList
import me.rerere.zeroagent.ui.pages.chat.ChatModelSetupCard
import me.rerere.zeroagent.ui.pages.chat.ChatRoomHeader
import me.rerere.zeroagent.ui.pages.chat.ZeroChatModelSelector
import me.rerere.zeroagent.ui.pages.developer.ZeroUiTestScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowChatSurfacesScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun firstModelSetupChoosesACloudProviderOnANarrowWindow() {
        RuntimeEnvironment.setFontScale(1.3f)
        val provider = ProviderSetting.OpenAI(name = "範例供應商")
        var selected: ProviderSetting? = null
        compose.setZeroFlowContent {
            ZeroTheme.Provide(isDark = false) {
                Box(
                    Modifier.fillMaxSize().background(ZeroTheme.colors.background),
                    contentAlignment = Alignment.Center,
                ) {
                    ChatModelSetupCard(
                        providers = listOf(provider),
                        onProviderClick = { selected = it },
                        onAllProvidersClick = {},
                        canOfferLocal = false,
                    )
                }
            }
        }
        val activity = compose.activity
        compose.onNodeWithText(activity.getString(R.string.chat_setup_title)).assertIsDisplayed()
        capture("first-model-setup-light-narrow")
        compose.onNodeWithText(activity.getString(R.string.chat_setup_provider)).assertIsDisplayed().performClick()
        val providerOption = compose.onNodeWithText(provider.name).assertIsDisplayed()
        capture("first-model-provider-menu-light-narrow", includePopup = true)
        providerOption.performClick()
        compose.runOnIdle { check(selected == provider) }
    }

    @Test
    fun markdownReplyKeepsTheHeadingQuoteAndTableReadable() {
        compose.setZeroFlowContent {
            ChatSurface(isDark = true) {
                ZeroHairlineCard(Modifier.fillMaxWidth()) {
                    MarkdownBlock(
                        content = """
                            # 旅行規劃

                            先保留兩小時給博物館。**交通時間**請另外估算。

                            > 建議先確認週末開館時間。

                            | 行程 | 時間 |
                            | --- | --- |
                            | 博物館 | 10:00 |
                            | 午餐 | 12:30 |
                        """.trimIndent(),
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
        }
        compose.onNodeWithText("旅行規劃", substring = true).assertIsDisplayed()
        compose.onNodeWithText("建議先確認週末開館時間。", substring = true).assertIsDisplayed()
        capture("markdown-reply-dark")
    }

    @Test
    fun developerShowcaseDisplaysItsSemanticColorPalette() {
        compose.setZeroFlowContent { ZeroUiTestScreen(onBack = {}) }
        compose.onNodeWithText(compose.activity.getString(R.string.zero_v6_showcase)).assertIsDisplayed()
        compose.onNodeWithText("surfaceElevated").assertIsDisplayed()
        compose.onNodeWithText("accentOlive").assertIsDisplayed()
        capture("developer-showcase-palette-light")
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun chatModelSelectorSeparatesCloudAndLocalModels() {
        RuntimeEnvironment.setFontScale(1.3f)
        val cloudModel = Model(modelId = "cloud-fixture", displayName = "Cloud Chat")
        val localModel = Model(modelId = "local-fixture", displayName = "Local Chat")
        val cloud = ProviderSetting.OpenAI(name = "Cloud", models = listOf(cloudModel))
        val local = ProviderSetting.LiteRtLocal(enabled = true, models = listOf(localModel))
        var selected by mutableStateOf(cloudModel)
        compose.activityRule.scenario.onActivity { ZeroAppearance.get(it.applicationContext).updateSoundPreference(false) }
        compose.setZeroFlowContent {
            ChatSurface(isDark = true) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    ZeroChatModelSelector(selected, listOf(cloud, local), onSelect = { selected = it })
                }
            }
        }
        val activity = compose.activity
        val currentModel = compose.onNodeWithText("Cloud: Cloud Chat")
        currentModel.assertIsDisplayed()
        capture("chat-model-selector-dark-narrow")
        currentModel.performClick()
        compose.onNodeWithText(activity.getString(R.string.zero_v6_model_cloud)).assertIsDisplayed()
        compose.onNodeWithText(activity.getString(R.string.zero_v6_model_local)).assertIsDisplayed()
        val localOption = compose.onNodeWithText(localModel.displayName).assertIsDisplayed()
        capture("chat-model-menu-dark-narrow", includePopup = true)
        localOption.performClick()
        compose.onNodeWithText("${local.name}: ${localModel.displayName}").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun quickAskSelectedTextPreviewCanBeDismissedAtLargeTextSize() {
        RuntimeEnvironment.setFontScale(1.3f)
        val quote = "先搭車到市中心，再沿河散步。這段選取文字保留在引用預覽內，方便針對原文繼續提問。"
        val closeDescription = compose.activity.getString(R.string.quick_chat_close)
        compose.setZeroFlowContent {
            ChatSurface(isDark = false) {
                var showQuote by remember { mutableStateOf(true) }
                if (showQuote) ZeroQuotePreviewCard(quote, closeDescription, onClose = { showQuote = false })
            }
        }
        val preview = compose.onNodeWithText(quote)
        preview.assertIsDisplayed()
        capture("quick-ask-quote-light-narrow")
        compose.onNodeWithContentDescription(closeDescription).assertIsDisplayed().performClick()
        preview.assertDoesNotExist()
    }

    @Composable
    private fun ChatSurface(isDark: Boolean, content: @Composable () -> Unit) {
        ZeroTheme.Provide(isDark = isDark) {
            CompositionLocalProvider(LocalSettings provides Settings()) {
                Box(
                    Modifier.fillMaxSize()
                        .background(ZeroTheme.colors.background)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) { content() }
            }
        }
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun longChatNameClearsAvatarAndBackAtLargeFontScale() {
        val name = "跨語言行動研究團隊 · ZeroAgent International Research & Collaboration"
        compose.setZeroFlowContent {
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density, 1.5f),
            ) {
                ZeroTheme.Provide(isDark = false) {
                    Box(Modifier.fillMaxSize()) {
                        ChatRoomHeader(name, {}, {}) {
                            Box(Modifier.size(44.dp).testTag("large-font-avatar"))
                        }
                    }
                }
            }
        }
        val title = compose.onNodeWithText(name, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val avatar = compose.onNodeWithTag("large-font-avatar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val backLabel = RuntimeEnvironment.getApplication().getString(R.string.back)
        val back = compose.onNodeWithContentDescription(backLabel).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val viewport = compose.onRoot().fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(title.top > avatar.bottom)
        org.junit.Assert.assertTrue(title.left > back.right)
        org.junit.Assert.assertTrue(title.right < viewport.right && title.width > 0f)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun chatRoomKeepsCenteredAgentAndBackReachableOnSmallWindow() {
        var backPressed = false
        var settingsOpened = false
        compose.setZeroFlowContent {
            ZeroTheme.Provide(isDark = true) {
                Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background)) {
                    ChatRoomHeader("行動研究助理", { backPressed = true }, { settingsOpened = true }) {
                        AgentAvatarBadge("ZeroAgent", Avatar.Dummy, Modifier.size(44.dp))
                    }
                }
            }
        }
        compose.onNodeWithText("行動研究助理").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription(RuntimeEnvironment.getApplication().getString(R.string.back)).performClick()
        compose.runOnIdle {
            org.junit.Assert.assertTrue(settingsOpened)
            org.junit.Assert.assertTrue(backPressed)
        }
        capture("chat-room-agent-header-dark-narrow")
    }
    @Test
    @Config(qualifiers = "zh-rTW-w393dp-h873dp-mdpi", shadows = [ChatScreenshotMagnifierShadow::class])
    fun chatRoomShowsIcebreakerReceiptsWorkingReplyingAndComposerStates() {
        val app = RuntimeEnvironment.getApplication()
        val scope = AppScope()
        val database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val files = FilesManager(app, FilesRepository(database.managedFileDao()), scope)
        startKoin {
            modules(module {
                single { files }
                single { PebbleEngine.Builder().build() }
                single { SettingsStore(app, scope) }
            })
        }
        try {
            val agent = Assistant(name = "行動研究助理", isChatAgent = true)
            val settings = Settings(assistants = listOf(agent), assistantId = agent.id)
            val greeting = UIMessage.assistant("早安，Zero。今天先從哪件事開始？")
            val request = UIMessage.user("幫我整理三個露營燈選項。")
            val working = UIMessage.assistant("我先看看現有選項。 ").copy(receivedUserId = request.id, parts = listOf(
                UIMessagePart.Text("我先看看現有選項。"),
                UIMessagePart.Tool("fixture-search", "search_web", "{}", executionStartedAt = 1L),
            ))
            val conversation = Conversation(assistantId = agent.id, messageNodes = emptyList())
            var messages by mutableStateOf(listOf(greeting))
            var turn by mutableStateOf<me.rerere.zeroagent.service.AgentReply?>(null)
            val transcript = androidx.compose.foundation.lazy.LazyListState()
            var loading by mutableStateOf(false)
            val appPreviewState = MutableStateFlow<AgentAppDisplay.Preview?>(null)
            val appPreview = AgentAppDisplay.Preview(
                owner = conversation.id.toString(),
                packageName = "me.rerere.zeroagent.fixture.shopping",
                label = "購物清單",
                frame = externalAppFixtureFrame(),
            )
            compose.setZeroFlowContent {
                ZeroTheme.Provide(isDark = true) {
                    CompositionLocalProvider(
                        LocalSettings provides settings,
                        LocalNavController provides remember { Navigator(mutableListOf(Screen.AgentHub)) },
                        LocalToaster provides rememberToasterState(),
                        LocalTTSState provides IdleTts,
                    ) {
                        val focus = LocalFocusManager.current
                        ZeroGlassHost(Modifier.fillMaxSize().background(ZeroTheme.colors.background), sampledContent = {
                            ChatList(
                                innerPadding = PaddingValues(top = 100.dp, bottom = 75.dp),
                                conversation = remember(messages, turn) { conversation.updateCurrentMessages(messages).withWaitingReply(turn) },
                                state = transcript,
                                loading = loading,
                                previewMode = false,
                                settings = settings,
                                appPreviewState = appPreviewState,
                            )
                        }) {
                            ChatRoomHeader(agent, onBack = {}, onSettings = { focus.clearFocus() })
                            Box(Modifier.align(Alignment.BottomCenter).testTag("chat-screenshot-composer")) {
                                ChatInput(
                                    state = remember { ChatInputState() },
                                    loading = loading,
                                    settings = settings,
                                    assistant = agent,
                                    model = null,
                                    onPickPhotos = {}, onPickFiles = {},
                                    onCancelClick = {},
                                    onSendClick = {},
                                    onLongSendClick = {},
                                    onStartVoiceMode = {},
                                    onUpdateChatModel = {},
                                )
                            }

                        }
                    }
                }
            }
            compose.onNodeWithText(greeting.toText()).assertIsDisplayed()
            compose.onNodeWithText(compose.activity.getString(R.string.chat_room_voice_or_type)).assertIsDisplayed()
            val headerBounds = compose.onNodeWithText(agent.name).fetchSemanticsNode().boundsInRoot
            val composerBounds = compose.onNodeWithTag("chat-screenshot-composer").fetchSemanticsNode().boundsInRoot
            val roomBounds = compose.onRoot().fetchSemanticsNode().boundsInRoot
            check(composerBounds.top >= headerBounds.bottom && composerBounds.bottom == roomBounds.bottom) {
                "Chat composer must dock below the header. Header=$headerBounds, composer=$composerBounds, room=$roomBounds"
            }
            compose.onNodeWithTag("composer_voice").assertIsDisplayed()
            capture("chat-room-icebreaker-composer-idle")

            compose.onNode(hasSetTextAction()).performClick()
            compose.onNodeWithText(compose.activity.getString(R.string.chat_room_send_to, agent.name)).assertIsDisplayed()
            capture("chat-room-composer-focused")
            compose.onNode(hasSetTextAction()).performTextReplacement("順便列出使用時間")
            compose.onNodeWithText("順便列出使用時間").assertIsDisplayed()
            capture("chat-room-composer-draft")
            compose.onNodeWithText(agent.name).performClick()

            // The preview pulse and the waiting dots do not become idle. Capture them at a fixed frame.
            compose.mainClock.autoAdvance = false
            try {
                compose.runOnIdle {
                    messages = listOf(greeting, request, working)
                    loading = true
                    appPreviewState.value = appPreview
                }
                compose.mainClock.advanceTimeBy(500)
                compose.mainClock.advanceTimeByFrame()
                capture("chat-room-working-external-app-card")
                val readReceipt = compose.onNodeWithText(compose.activity.getString(R.string.chat_room_read)).assertIsDisplayed()
                compose.onNodeWithText(compose.activity.getString(R.string.chat_room_working)).assertIsDisplayed()
                val expand = compose.onNodeWithTag("agent_app_preview_expand").assertIsDisplayed()
                val requestBounds = compose.onNodeWithText(request.toText()).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                val previewButtonBounds = expand.fetchSemanticsNode().boundsInRoot
                val receiptBounds = readReceipt.fetchSemanticsNode().boundsInRoot
                val greetingBounds = compose.onNodeWithText(greeting.toText())
                    .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                check(greetingBounds.top >= previewButtonBounds.bottom + 12f) {
                    "The first visible bubble needs room for its top inset. Preview button=$previewButtonBounds, greeting=$greetingBounds"
                }
                check(receiptBounds.top >= requestBounds.bottom) {
                    "The read receipt must appear below the user bubble. Request=$requestBounds, receipt=$receiptBounds"
                }
                check(previewButtonBounds.bottom <= minOf(requestBounds.top, receiptBounds.top)) {
                    "The external app preview must dock above the message and its read receipt. " +
                        "Preview button=$previewButtonBounds, request=$requestBounds, read receipt=$receiptBounds"
                }
                expand.performClick()
                compose.mainClock.advanceTimeByFrame()
                val collapse = compose.onNodeWithContentDescription(
                    compose.activity.getString(R.string.zeroflow_browser_collapse_view),
                ).assertIsDisplayed()
                collapse.performClick()
                compose.mainClock.advanceTimeByFrame()
                collapse.assertDoesNotExist()
                expand.assertIsDisplayed()
                compose.runOnIdle {
                    appPreviewState.value = null
                    messages = listOf(greeting, request)
                }
                compose.mainClock.advanceTimeBy(500)
                val waiting = compose.activity.getString(R.string.chat_room_replying, agent.name)
                compose.onNodeWithContentDescription(waiting).assertDoesNotExist()
                compose.onNodeWithText(compose.activity.getString(R.string.chat_room_read)).assertDoesNotExist()
                compose.runOnIdle {
                    turn = me.rerere.zeroagent.service.AgentReply(request.id, null, null, kotlin.uuid.Uuid.random())
                }
                compose.mainClock.advanceTimeBy(500)
                compose.waitForIdle()
                compose.mainClock.advanceTimeByFrame()
                try {
                    compose.onNodeWithContentDescription(waiting, useUnmergedTree = true).assertIsDisplayed()
                } catch (failure: AssertionError) {
                    throw AssertionError(transcript.layoutInfo.visibleItemsInfo.joinToString { "${it.key}=${it.size}" } + "\n" + compose.onRoot(useUnmergedTree = true).printToString(), failure)
                }
                compose.onNodeWithText(compose.activity.getString(R.string.chat_room_read)).assertDoesNotExist()
            } finally {
                compose.runOnUiThread {
                    appPreviewState.value = null
                    loading = false
                }
                compose.mainClock.advanceTimeByFrame()
                compose.mainClock.autoAdvance = true
            }

            val completed = UIMessage.assistant("已整理三個選項。").copy(parts = listOf(
                UIMessagePart.Reasoning("先找露營燈，再查規格。"),
                UIMessagePart.Tool(
                    "fixture-search", "search_web", "{}",
                    output = listOf(UIMessagePart.Text("三個結果")),
                    metadata = JsonObject(mapOf("zeroagent.execution_ms" to JsonPrimitive(1200))),
                    executionStartedAt = 1L,
                ),
                UIMessagePart.Tool(
                    "fixture-fetch", "web_fetch", "{}",
                    output = listOf(UIMessagePart.Text("已讀取規格")),
                    metadata = JsonObject(mapOf("zeroagent.execution_ms" to JsonPrimitive(3000))),
                    executionStartedAt = 2L,
                ),
                UIMessagePart.Text("已整理三個選項。"),
            ))
            compose.runOnIdle { messages = listOf(greeting, request, completed) }
            compose.onNodeWithText(compose.activity.getString(R.string.chat_tool_timeline_duration, 2, 4.2)).assertIsDisplayed()
            capture("chat-room-tool-summary")
        } finally {
            scope.cancel()
            stopKoin()
            database.close()
        }
    }

    private object IdleTts : CustomTtsState {
        override val isAvailable = MutableStateFlow(false)
        override val isSpeaking = MutableStateFlow(false)
        override val error = MutableStateFlow<String?>(null)
        override val currentChunk = MutableStateFlow(0)
        override val totalChunks = MutableStateFlow(0)
        override val playbackState = MutableStateFlow(PlaybackState())
        override fun speak(text: String, flushCalled: Boolean) = Unit
        override fun stop() = Unit
        override fun pause() = Unit
        override fun resume() = Unit
        override fun skipNext() = Unit
        override fun fastForward(ms: Long) = Unit
        override fun setSpeed(speed: Float) = Unit
        override fun cleanup() = Unit
    }

    private fun externalAppFixtureFrame(): Bitmap = Bitmap.createBitmap(180, 290, Bitmap.Config.ARGB_8888).apply {
        val canvas = Canvas(this)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xfff2f2f2.toInt())
        paint.color = 0xff1e1e1e.toInt()
        paint.textSize = 18f
        canvas.drawText("露營燈", 14f, 30f, paint)
        repeat(3) { index ->
            val top = 49f + index * 76f
            paint.color = 0xffdddddd.toInt()
            canvas.drawRoundRect(14f, top, 67f, top + 51f, 6f, 6f, paint)
            paint.color = 0xff4c4c4c.toInt()
            paint.textSize = 13f
            canvas.drawText("暖光 ${index + 1}", 76f, top + 18f, paint)
            canvas.drawText("NT$ ${590 + index * 100}", 76f, top + 39f, paint)
        }
    }

    private fun capture(name: String, includePopup: Boolean = false) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        if (includePopup) captureScreenRoboImage(target.absolutePath)
        else compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}

/** The screenshot runner does not allocate the native magnifier popup surface. */
@Implements(Magnifier::class)
class ChatScreenshotMagnifierShadow {
    @Implementation
    protected fun show(sourceCenterX: Float, sourceCenterY: Float) = Unit

    @Implementation
    protected fun show(sourceCenterX: Float, sourceCenterY: Float, magnifierCenterX: Float, magnifierCenterY: Float) = Unit

    @Implementation
    protected fun update() = Unit

    @Implementation
    protected fun dismiss() = Unit
}
