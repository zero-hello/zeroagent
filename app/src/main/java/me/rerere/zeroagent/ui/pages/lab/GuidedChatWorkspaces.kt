package me.rerere.zeroagent.ui.pages.lab
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.context.LocalNavController
import kotlin.uuid.Uuid

@Composable
internal fun PracticeWorkspace() {
    val call = rememberLabModelCall()
    val modes = listOf("先給提示", "一起拆解", "完整解答")
    var mode by remember { mutableStateOf(modes.first()) }
    var topic by remember { mutableStateOf("") }
    var attempt by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    WorkspaceField(topic, { topic = it; feedback = "" }, "想練習的內容", minLines = 2, cap = 3_000)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEach { item -> MochiButton(
            onClick = { mode = item },
            modifier = Modifier.semantics { this.selected = item == mode },
            style = if (item == mode) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(item) } }
    }
    WorkspaceField(attempt, { attempt = it }, "目前的想法或作法（可留空）", minLines = 2, cap = 4_000)
    ConfirmModelAction("取得練習回覆", "會傳送練習主題、選擇的模式和你填寫的作法。",
        call != null && topic.isNotBlank()) {
        val current = Triple(topic, mode, attempt)
        val input = Json.encodeToString(mapOf("topic" to current.first, "mode" to current.second, "attempt" to current.third))
        val answer = call?.invoke("請當練習夥伴，依 mode 提供提示、一起拆解或完整解答。若有 attempt，先針對使用者寫的內容給具體回饋，再給一題短練習。不要評分，不要求揭露私人資訊。\n$input")
        if (current == Triple(topic, mode, attempt)) feedback = answer.orEmpty()
    }
    if (feedback.isNotBlank()) {
        WorkspaceResult("這一回的練習", feedback)
        Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_you_can_make_up_for_the_new))
    }
}

@Serializable
internal data class RequirementQuestion(val question: String, val suggestedAssumption: String)

internal fun decodeRequirementQuestions(text: String): List<RequirementQuestion> {
    val stripped = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    return Json.decodeFromString<List<RequirementQuestion>>(stripped)
        .also { result ->
            require(result.size <= 3 && result.all { it.question.isNotBlank() && it.suggestedAssumption.isNotBlank() }) {
                "模型沒有回傳有效的提問卡，請重試或直接開始。"
            }
        }
        .map { it.copy(question = it.question.take(300), suggestedAssumption = it.suggestedAssumption.take(600)) }
}

@Composable
internal fun RequirementsWorkspace() {
    val call = rememberLabModelCall()
    val nav = LocalNavController.current
    var task by remember { mutableStateOf("") }
    var questions by remember { mutableStateOf<List<RequirementQuestion>?>(null) }
    var answers by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var preview by remember { mutableStateOf("") }
    fun buildDraft(defaults: Boolean) = buildString {
        append(task.trim())
        questions.orEmpty().forEachIndexed { index, question ->
            val answer = answers[index]?.takeIf(String::isNotBlank)
            if (answer != null) append("\n\n").append(question.question).append("\n").append(answer.trim())
            else if (defaults) append("\n\n採用的假設：").append(question.suggestedAssumption)
        }
    }
    WorkspaceField(task, { task = it; questions = null; answers = emptyMap(); preview = "" }, "要完成的事", minLines = 3, cap = 6_000)
    ConfirmModelAction("檢查還需要哪些條件", "只會送出這裡提供的任務描述。", call != null && task.isNotBlank()) {
        val source = task
        val payload = Json.encodeToString(mapOf("task" to source))
        val text = call?.invoke("判斷 task 能否直接開始。只有缺少會改變結果的條件才回傳至多三小題。只回傳 JSON 陣列，每項為 {\"question\":\"問題\",\"suggestedAssumption\":\"合理預設\"}。條件充足時回傳 []。不可直接執行任務。\n$payload").orEmpty()
        if (source == task) {
            questions = decodeRequirementQuestions(text)
            answers = emptyMap()
            preview = ""
        }
    }
    val identified = questions
    if (identified != null) {
        if (identified.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_it_can_start_directly_now))
        identified.forEachIndexed { index, question ->
            WorkspaceField(answers[index].orEmpty(), { answers = answers + (index to it); preview = "" }, question.question, cap = 1_000)
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_suggested_assumption, question.suggestedAssumption))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MochiButton(
                enabled = identified.indices.all { !answers[it].isNullOrBlank() },
                onClick = { preview = buildDraft(false) },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_preview_the_task_draft)) }
            if (identified.isNotEmpty()) MochiButton(
                onClick = { preview = buildDraft(true) },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_do_it_as_recommended_first)) }
        }
    } else MochiButton(
        enabled = task.isNotBlank(),
        onClick = { preview = buildDraft(false) },
        style = MochiButtonStyle.Tonal,
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_preview_the_draft_directly)) }
    if (preview.isNotBlank()) {
        WorkspaceField(preview, { preview = it }, "任務草稿", minLines = 3, cap = 16_000)
        MochiButton(
            onClick = { nav.navigate(Screen.Chat(Uuid.random().toString(), text = preview)) },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_bringing_to_a_new_conversation)) }
    }
}
