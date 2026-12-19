package me.rerere.zeroagent.data.groups

import kotlin.uuid.Uuid

internal enum class GroupMode { RELAY, CONSULT, DISPATCH }

internal data class GroupSpeaker(val id: Uuid, val name: String, val instructions: String = "")

internal object AgentGroupRouting {
    const val MAX_RELAY_ROUNDS = 4

    /** Existing rooms keep their mention/relevance order. The first selected member leads dispatch. */
    fun plan(mode: GroupMode, text: String, members: List<GroupSpeaker>): List<GroupSpeaker> {
        val distinct = members.distinctBy(GroupSpeaker::id)
        return when (mode) {
            GroupMode.RELAY -> selectSpeakers(text, distinct)
            GroupMode.CONSULT -> distinct
            GroupMode.DISPATCH -> if (distinct.size < 2) distinct else distinct + distinct.first()
        }
    }

    fun instruction(mode: GroupMode, index: Int, plan: List<GroupSpeaker>): String? = when (mode) {
        GroupMode.RELAY -> null
        GroupMode.CONSULT -> "針對同一問題獨立作答，列出依據與不確定處。此輪只提供建議，不執行操作。"
        GroupMode.DISPATCH -> when (index) {
            0 -> "你是主控。先拆解問題，向每名專家指派具體且不重複的工作：" +
                plan.drop(1).dropLast(1).joinToString("、") { it.name } + "。此步只規劃，不執行操作。"
            plan.lastIndex -> "你是主控。彙整各專家的實際回覆，明確標出分歧、未完成項目與最終建議。"
            else -> "依主控的分工，只完成指派給你的部分，回報可核對的結果。"
        }
    }

    fun selectSpeakers(message: String, members: List<GroupSpeaker>): List<GroupSpeaker> {
        val distinct = members.distinctBy(GroupSpeaker::id)
        val text = message.trim()
        val matched = distinct.mapNotNull { member ->
            val name = member.name.trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
            val escaped = Regex.escape(name)
            val explicit = Regex("(?<![\\p{L}\\p{N}_])@$escaped(?![\\p{L}\\p{N}_])", RegexOption.IGNORE_CASE)
            val direct = Regex("(?<![\\p{L}\\p{N}_@])$escaped(?![\\p{L}\\p{N}_])", RegexOption.IGNORE_CASE)
            val hanAdjacent = Regex("(?:^|[\\s，、。！？,:：])@?$escaped(?=[\\p{IsHan}，、。！？,:：]|$)", RegexOption.IGNORE_CASE)
            val mention = explicit.find(text) ?: direct.find(text) ?: hanAdjacent.find(text)
            mention?.let { member to it.range }
        }
        if (matched.isNotEmpty()) {
            // A whole display name takes precedence over a shorter name within the same mention.
            return matched.filter { (_, range) -> matched.none { (_, other) ->
                other.first <= range.first && other.last >= range.last && other != range
            } }.sortedBy { (_, range) -> range.first }.map { (member, _) -> member }.take(MAX_RELAY_ROUNDS)
        }
        val terms = Regex("[a-z0-9_]{2,}|[\\p{IsHan}]{2,}", RegexOption.IGNORE_CASE).findAll(text)
            .flatMap { match -> if (match.value.any { it in '\u4e00'..'\u9fff' }) match.value.windowed(2).asSequence() else sequenceOf(match.value) }
            .map(String::lowercase).toSet()
        val byRelevance = distinct.sortedByDescending { member -> terms.count { it in member.instructions.lowercase() } }
        return byRelevance.take(MAX_RELAY_ROUNDS)
    }
}
