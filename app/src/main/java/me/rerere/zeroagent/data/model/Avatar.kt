package me.rerere.zeroagent.data.model

import kotlinx.serialization.Serializable

@Serializable
sealed class Avatar {
    @Serializable
    data object Dummy : Avatar()

    @Serializable
    data class Emoji(val content: String, val colorIndex: Int? = null) : Avatar()

    @Serializable
    data class Character(val index: Int) : Avatar()

    @Serializable
    data class Image(val url: String) : Avatar()
}
