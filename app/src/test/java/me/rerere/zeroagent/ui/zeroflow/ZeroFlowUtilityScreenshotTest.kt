package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.encodeToString
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.dao.FavoriteDAO
import me.rerere.zeroagent.data.db.entity.FavoriteEntity
import me.rerere.zeroagent.data.favorite.NodeFavoriteAdapter
import me.rerere.zeroagent.data.model.FavoriteMeta
import me.rerere.zeroagent.data.model.FavoriteType
import me.rerere.zeroagent.data.model.NodeFavoriteRef
import me.rerere.zeroagent.data.repository.FavoriteRepository
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.extensions.PromptPage
import me.rerere.zeroagent.ui.pages.extensions.PromptVM
import me.rerere.zeroagent.ui.pages.favorite.FavoritePage
import me.rerere.zeroagent.ui.pages.favorite.FavoriteVM
import me.rerere.zeroagent.ui.pages.productivity.ProductivityPage
import me.rerere.zeroagent.ui.pages.share.handler.ShareHandlerPage
import me.rerere.zeroagent.ui.pages.share.handler.ShareHandlerVM
import me.rerere.zeroagent.ui.theme.LocalDarkMode
import me.rerere.zeroagent.utils.JsonInstant
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.uuid.Uuid

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowUtilityScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    private lateinit var scope: AppScope
    private lateinit var store: SettingsStore

    @Before
    fun setUp() {
        scope = AppScope()
        val app = RuntimeEnvironment.getApplication()
        val koin = startKoin {
            modules(module {
                single { PebbleEngine.Builder().build() }
                single { SettingsStore(app, scope) }
                viewModel<ShareHandlerVM> { params -> ShareHandlerVM(params.get(), get()) }
            })
        }.koin
        store = koin.get()
    }

    @After
    fun cleanUp() {
        scope.cancel()
        stopKoin()
    }

    @Test
    fun favoriteShowsTheStoredConversationTitleAndPreview() {
        val title = "週末小旅行"
        val preview = "博物館上午十點開門，先確認特展票券與交通時間。"
        val ref = NodeFavoriteRef(Uuid.random(), Uuid.random())
        val key = NodeFavoriteAdapter.buildRefKey(ref.conversationId.toString(), ref.nodeId.toString())
        val favorite = FavoriteEntity(
            id = key,
            type = FavoriteType.NODE.value,
            refKey = key,
            refJson = JsonInstant.encodeToString(ref),
            snapshotJson = "",
            metaJson = JsonInstant.encodeToString(FavoriteMeta(title = title, previewText = preview)),
            createdAt = 1_764_288_000_000,
            updatedAt = 1_764_288_000_000,
        )
        lateinit var vm: FavoriteVM
        compose.activityRule.scenario.onActivity { activity ->
            vm = ViewModelProvider.create(activity, viewModelFactory {
                initializer { FavoriteVM(FavoriteRepository(FavoriteFixture(favorite))) }
            })[FavoriteVM::class]
        }
        compose.setContent { UtilitySurface(Navigator(mutableListOf(Screen.Favorite))) { FavoritePage(vm) } }
        assertString(R.string.favorite_page_title)
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.onNodeWithText(preview).assertIsDisplayed()
        capture("utility-favorite-dark")
    }

    @Test
    fun promptLibraryHasDistinctPromptAndLorebookTabs() {
        lateinit var vm: PromptVM
        compose.activityRule.scenario.onActivity { activity ->
            vm = ViewModelProvider.create(activity, viewModelFactory {
                initializer { PromptVM(store) }
            })[PromptVM::class]
        }
        compose.setContent { UtilitySurface(Navigator(mutableListOf(Screen.Prompts))) { PromptPage(vm) } }
        assertString(R.string.prompt_page_title)
        assertString(R.string.prompt_page_mode_injection_tab)
        capture("utility-prompt-library-dark")
        compose.onNodeWithText(compose.activity.getString(R.string.prompt_page_lorebook_tab)).performClick()
        assertString(R.string.prompt_page_lorebook_empty)
        capture("utility-lorebook-dark")
    }

    @Test
    fun shareHandlerKeepsSharedTextAndAssistantChoiceVisible() {
        val incoming = "新竹一日遊。早上先到玻璃工藝博物館，下午再安排市區散步。"
        compose.setContent {
            UtilitySurface(Navigator(mutableListOf()), dark = false) {
                ShareHandlerPage(text = incoming, image = null)
            }
        }
        assertString(R.string.share_handler_page_title)
        compose.onNodeWithText(incoming).assertIsDisplayed()
        val configuredAssistants = compose.onAllNodesWithText("ZeroAgent")
        compose.waitUntil(timeoutMillis = 5_000) { configuredAssistants.fetchSemanticsNodes().isNotEmpty() }
        configuredAssistants[0].assertIsDisplayed()
        capture("utility-share-handler-light")
    }

    @Test
    fun productivityOpensTheSelectedUtilityRoute() {
        val stack = mutableListOf<NavKey>(Screen.Productivity())
        compose.setContent { UtilitySurface(Navigator(stack)) { ProductivityPage() } }
        compose.onNodeWithText("效率工具").assertIsDisplayed()
        val compare = compose.onNodeWithText("多模型比較").assertIsDisplayed()
        capture("utility-productivity-dark")
        compare.performClick()
        compose.runOnIdle { check(stack.last() == Screen.ModelCompare) }
    }

    @Composable
    private fun UtilitySurface(navigator: Navigator, dark: Boolean = true, content: @Composable () -> Unit) {
        ZeroTheme.Provide(dark) {
            CompositionLocalProvider(
                LocalNavController provides navigator,
                LocalDarkMode provides dark,
                LocalSettings provides Settings(),
                LocalToaster provides rememberToasterState(),
                content = content,
            )
        }
    }

    private fun assertString(id: Int) {
        compose.onNodeWithText(compose.activity.getString(id)).assertIsDisplayed()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}

private class FavoriteFixture(favorite: FavoriteEntity) : FavoriteDAO {
    private val entries = MutableStateFlow(listOf(favorite))

    override suspend fun upsert(favorite: FavoriteEntity) {
        entries.value = entries.value.filterNot { it.id == favorite.id } + favorite
    }

    override fun listAll() = entries
    override fun listByType(type: String) = entries
    override suspend fun getRefKeysByType(type: String) = entries.value.filter { it.type == type }.map { it.refKey }
    override suspend fun getFavoriteNodeIdsOfConversation(conversationId: String) = emptyList<String>()
    override suspend fun getByRefKey(refKey: String) = entries.value.firstOrNull { it.refKey == refKey }
    override suspend fun existsByRefKey(refKey: String) = getByRefKey(refKey) != null
    override suspend fun deleteByRefKey(refKey: String) = removeMatching { it.refKey == refKey }
    override suspend fun deleteById(id: String) = removeMatching { it.id == id }

    private fun removeMatching(predicate: (FavoriteEntity) -> Boolean): Int {
        val previous = entries.value.size
        entries.value = entries.value.filterNot(predicate)
        return previous - entries.value.size
    }
}
