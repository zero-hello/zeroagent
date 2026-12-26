package me.rerere.zeroagent.ui.pages.productivity

import ui.feice.mochi.basic.MochiCheckbox
import me.rerere.zeroagent.ui.mochi.PreferenceField
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop


import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.rerere.ai.provider.*
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.utils.base64Encode
import org.koin.compose.koinInject
import kotlin.uuid.Uuid

@Composable
fun AutoModelPage() {
    val settings = LocalSettings.current
    val repository: ConversationRepository = koinInject()
    val nav = LocalNavController.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var vision by remember { mutableStateOf(false) }
    var localOnly by remember { mutableStateOf(false) }
    var longContext by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val candidates = settings.providers.filter { provider ->
        provider.enabled && (!localOnly || provider is ProviderSetting.LlamaCppLocal || provider is ProviderSetting.LiteRtLocal)
    }.flatMap { provider -> provider.models.filter {
        it.type == ModelType.CHAT && Modality.TEXT in it.outputModalities &&
            (!vision || Modality.IMAGE in it.inputModalities) &&
            (!longContext || (it.contextLength ?: 0) >= 32_000)
    }.map { provider to it } }
    // Unknown prices are never treated as free. Ties retain the user's provider/model order.
    val recommended = candidates.minByOrNull { (_, model) ->
        if (localOnly) 0.0 else (model.pricePromptPerToken?.plus(model.priceCompletionPerToken ?: Double.POSITIVE_INFINITY)
            ?: Double.POSITIVE_INFINITY)
    }
    Scaffold(topBar = { MochiTitleBar(
        title = androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_choose_a_model_by_task),
        navigationIcon = { BackButton() },
        backdrop = LocalMochiBackdrop.current,
    ) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_choose_based_on_your_specified_abilities_and))
            Row { MochiCheckbox(vision, { vision = it }); Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_requires_image_understanding), Modifier.padding(top = 12.dp)) }
            Row { MochiCheckbox(localOnly, { localOnly = it }); Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_use_local_models_only), Modifier.padding(top = 12.dp)) }
            Row { MochiCheckbox(longContext, { longContext = it }); Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_at_least_32k_context_has_been_confirmed), Modifier.padding(top = 12.dp)) }
            PreferenceField(prompt, { prompt = it }, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_task)) }, minLines = 3, modifier = Modifier.fillMaxWidth())
            if (recommended == null) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_no_models_meet_all_requirements))
            else {
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_recommended, recommended.first.name, recommended.second.displayName.ifBlank { recommended.second.modelId }),
                    style = MaterialTheme.typography.titleLarge)
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_after_opening_you_can_still_manually_change))
                MochiButton(
                    style = MochiButtonStyle.Filled,
                    enabled = !busy,
                    onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val model = recommended.second
                            val conversation = Conversation.ofId(Uuid.random(), settings.assistantId).copy(chatModelId = model.id)
                            repository.insertConversation(conversation)
                            nav.navigate(Screen.Chat(conversation.id.toString(), text = prompt.base64Encode()))
                        } catch (cancel: CancellationException) { throw cancel }
                        catch (_: Exception) { error = "無法建立對話，請重試。" }
                        finally { busy = false }
                    }
                },
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_start_a_chat_with_this_model)) }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
