package me.rerere.zeroagent.ui.components.ui

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.model.Avatar

@Immutable
private data class CharacterArt(
    val body: String,
    val accessory: String,
    val background: Long,
    val color: Long,
    val accent: Long,
    val faceX: Float = 20f,
    val faceY: Float = 23f,
)

// IDs 0–11 are retained in backups and existing profiles. Display order is independent of them.
private val characterArt = listOf(
    CharacterArt("M8 19C8 9 14 7 20 7C26 7 32 10 32 19V31H8Z", "M9 17Q20 24 31 17V29Q20 38 9 29Z", 0xFF8DA9C1, 0xFF334A64, 0xFFF4E6D3),
    CharacterArt("M20 5Q22 5 25 14L34 16Q38 17 34 21L28 25L30 33Q30 37 26 34L20 30L13 34Q9 36 10 32L12 25L6 21Q2 17 7 16L15 14Q18 5 20 5Z", "M9 10L10 7L11 10L14 11L11 12L10 15L9 12L6 11Z", 0xFFAD9AC6, 0xFFFFCB7E, 0xFFF5E8FF),
    CharacterArt("M8 29C1 27 5 18 11 18C11 9 22 8 26 15C32 11 38 18 34 23C38 30 31 32 26 31L12 31Q9 31 8 29Z", "M16 14L14 7L19 9L22 5L25 10L30 9L27 15Z", 0xFF8DAEC7, 0xFFD9EEFF, 0xFFF5C879),
    CharacterArt("M8 20L8 8Q8 6 11 8L17 14Q20 13 24 14L31 8Q34 6 34 10L33 23Q36 33 20 34C9 34 5 29 8 20Z", "M11 10L15 14L11 15ZM31 10L27 14L31 15ZM15 26Q20 30 25 26Q25 34 20 34Q15 34 15 26Z", 0xFF9D8FB7, 0xFFEADAC8, 0xFFB6C4EE),
    CharacterArt("M10 16L20 9L31 14L34 26L25 34L12 31L7 23Z", "M10 16L19 18L31 14L24 24L12 31ZM20 9L19 18L24 24L25 34L34 26L31 14Z", 0xFF83ABAD, 0xFF79D0C9, 0xFFCBF5E7),
    CharacterArt("M11 18H29L27 32Q20 37 13 32Z", "M20 18Q11 15 12 7Q20 7 22 15Q23 8 31 6Q32 14 24 18Z", 0xFF88A78D, 0xFFF1BB9B, 0xFF6CD1AC, 20f, 26f),
    CharacterArt("M16 9Q20 3 25 12L33 25Q39 34 28 35H12Q3 35 7 26Z", "M13 27Q20 25 27 27V35H13Z", 0xFFAC9D78, 0xFFF7E9C8, 0xFF507471, 20f, 21f),
    CharacterArt("M8 19L7 8L17 14Q20 12 24 14L34 8L32 22Q35 33 20 34Q5 33 8 19Z", "M7 17Q6 6 19 5Q32 4 34 16L31 17Q31 7 19 8Q8 9 10 18ZM5 18Q3 21 6 26L11 25L10 18ZM31 17L30 25L35 26Q38 21 35 18Z", 0xFFAA8E9C, 0xFFF2A170, 0xFF695779),
    CharacterArt("M8 22C8 6 33 6 33 22L33 32Q33 35 29 32L26 29L22 34Q20 36 17 33L14 29L11 32Q8 35 8 32Z", "M29 10L30 6L32 10L35 12L32 13L30 17L29 13L26 12Z", 0xFF9A8CB7, 0xFFDDD0FF, 0xFFF3DAA6),
    CharacterArt("M23 7C15 4 7 11 7 21C7 31 16 36 25 33C30 32 34 28 34 24C22 28 14 18 23 7Z", "M29 10L31 7L32 10L36 12L32 13L31 17L29 13L26 12Z", 0xFF8597BC, 0xFFE0D5FD, 0xFFF6CA83, 16f, 23f),
    CharacterArt("M13 19Q20 14 27 19L29 31Q29 35 20 35Q11 35 11 31Z", "M5 20C6 4 33 4 36 20Q31 24 20 22Q9 24 5 20ZM11 13A2 2 0 1 0 15 13A2 2 0 1 0 11 13ZM27 13A2 2 0 1 0 31 13A2 2 0 1 0 27 13Z", 0xFFC28F99, 0xFFEAD9C1, 0xFFF28B99, 20f, 27f),
    CharacterArt("M9 15C13 3 28 3 32 15L35 26Q35 35 20 35Q6 35 5 27Z", "M11 20Q11 16 16 17Q19 17 20 20Q22 16 27 18Q32 21 31 28Q31 34 20 34Q9 34 9 28Q9 23 11 20Z", 0xFF83ABBF, 0xFF4B627E, 0xFFEAF4F5),
    CharacterArt("M8 19L7 8Q10 5 15 14Q20 11 25 14Q30 5 33 8L32 19Q37 33 20 34Q3 33 8 19Z", "M10 25Q13 19 20 22Q27 19 31 25Q32 33 20 34Q8 33 10 25Z", 0xFFC79889, 0xFFDC8E61, 0xFFFFE4C3),
    CharacterArt("M10 17C6 20 2 15 4 10Q7 4 14 10Q20 7 26 10Q33 4 36 10Q38 15 30 17C36 27 32 35 20 35Q8 35 8 27Z", "M29 27Q26 22 30 18Q34 16 36 17Q35 22 30 25L28 34L26 33Z", 0xFF84AAA2, 0xFF514A58, 0xFF92C993),
    CharacterArt("M13 14Q13 5 16 5Q20 5 20 14Q22 14 24 15Q23 4 28 5Q31 6 30 17Q36 23 33 30Q29 36 20 35Q6 35 7 26Q7 19 13 14Z", "M14 13Q9 9 8 16Q7 23 13 22L17 17ZM28 18Q35 14 36 19L35 27Q31 28 27 24Z", 0xFFC492AB, 0xFFF5D0E2, 0xFFE888AE),
    CharacterArt("M6 18Q6 5 20 5Q34 5 34 18V29Q31 35 20 35Q9 35 6 29Z", "M11 13Q15 8 20 11Q25 8 29 13L30 25Q20 31 10 25Z", 0xFF8991B7, 0xFFDAE3F6, 0xFF91B9DC, 20f, 21f),
    CharacterArt("M9 17L9 9Q12 8 17 14Q20 12 24 14L29 8Q32 8 32 19Q39 32 20 35Q1 33 9 17Z", "M26 13L27 7L31 6L34 10L31 15ZM9 25L5 18L12 20ZM23 31Q29 22 35 26Q32 35 24 35Z", 0xFF80A598, 0xFF8CD4B3, 0xFFCAF5DD),
    CharacterArt("M6 25Q3 17 11 14Q12 7 20 10Q27 6 29 13Q38 13 35 24Q40 33 29 34H12Q3 33 6 25Z", "M9 27Q16 16 30 28Q31 32 28 34H12Z", 0xFFBB9CBC, 0xFFF9C5DB, 0xFFC7E7F2),
    CharacterArt("M6 23Q7 13 20 13Q33 13 35 23Q36 34 20 34Q4 34 6 23Z", "M15 16Q13 10 19 7Q23 4 25 10Q27 15 23 17ZM16 10L14 7L19 8L20 5L22 8L26 7L23 11Z", 0xFFC58F96, 0xFFFFDDBE, 0xFFF27890, 20f, 25f),
    CharacterArt("M8 13H29L27 30Q23 35 17 34Q11 34 10 29ZM28 16Q37 13 36 21Q35 28 27 27L28 24Q34 25 34 20Q33 17 28 19Z", "M8 14Q8 9 19 9Q30 9 30 14Q30 17 19 17Q8 17 8 14ZM19 15Q13 12 17 12Q19 12 19 13Q21 10 23 12Q24 13 19 15Z", 0xFFAB9188, 0xFFDFAD8C, 0xFFF7E7CB, 19f, 23f),
    CharacterArt("M4 17L36 7L29 34L20 27L14 34L14 24Z", "M14 24L36 7L20 27L14 34ZM25 12L36 7L29 34L25 31Z", 0xFF95AFC9, 0xFFDCEAFF, 0xFFAAC6EA, 24f, 22f),
    CharacterArt("M8 20L8 8Q10 6 17 13Q20 11 24 13L32 7L32 23Q35 34 20 35Q6 34 8 20Z", "M4 18Q4 15 8 15H11V27H8Q4 27 4 24ZM29 15H33Q36 15 36 19V23Q36 27 33 27H29Z", 0xFFA096BC, 0xFFF1CDD8, 0xFF8499BD),
    CharacterArt("M20 5C25 10 34 18 34 26C34 33 28 36 20 36C12 36 6 32 6 26C6 18 16 10 20 5Z", "M13 19Q11 21 11 25Q12 27 13 24L17 17Q16 15 13 19ZM27 16L28 13L29 16L32 17L29 18L28 21L27 18L24 17Z", 0xFF83A5BC, 0xFF83C9F2, 0xFFD6F1FF, 20f, 26f),
    CharacterArt("M9 19Q9 8 20 8Q31 8 31 19V29Q27 35 20 35Q13 35 9 29Z", "M4 18Q4 12 8 10L12 12L10 25L6 26ZM15 29H25V35H15ZM12 16Q20 10 28 16L27 24Q20 28 13 24Z", 0xFF9D9AC0, 0xFFE0D5F0, 0xFF91B4CC, 20f, 20f),
)

private val characterSections = listOf(
    R.string.agent_avatar_pets to listOf(12, 3, 7, 11, 13, 14),
    R.string.agent_avatar_celestial to listOf(2, 8, 15, 9, 16, 17),
    R.string.agent_avatar_daily to listOf(6, 18, 19, 10, 5, 20),
    R.string.agent_avatar_trendy to listOf(0, 21, 4, 22, 1, 23),
)

private val characterShape = RoundedCornerShape(percent = 27)
private val faceInk = Color(0xFF394258)
private val softHighlight = Color(0xFFF9F4EC)
private val cheeks = Color(0xFFEE93A0)
private val emojiTints = listOf(
    0xFFB2779A, 0xFFBD9560, 0xFF6C9EB9, 0xFFB98272, 0xFF69A487, 0xFF89A36F, 0xFFB3A07C, 0xFFC18264,
    0xFF9B86C1, 0xFF828FC2, 0xFFBF747C, 0xFF719EAE, 0xFF677E99, 0xFF74A7A4, 0xFF9F839E, 0xFFA49177,
)
internal val agentEmojiColorCount = emojiTints.size

internal fun agentEmojiBackground(index: Int): Brush {
    val base = Color(emojiTints[index.mod(emojiTints.size)])
    return Brush.verticalGradient(listOf(lerp(base, softHighlight, 0.46f), base).normalizeColorSpace())
}

@Composable
internal fun AgentCharacter(index: Int, modifier: Modifier = Modifier) {
    val art = characterArt[index.mod(characterArt.size)]
    Box(modifier.drawWithCache {
        val body = PathParser().parsePathString(art.body).toPath()
        val detail = PathParser().parsePathString(art.accessory).toPath()
        val ground = Color(art.background)
        val base = Color(art.color)
        val ambience = Brush.radialGradient(listOf(lerp(ground, softHighlight, 0.63f), ground).normalizeColorSpace(), Offset(size.width * .32f, size.height * .23f), size.maxDimension * .85f)
        val clay = Brush.linearGradient(listOf(lerp(base, softHighlight, .45f), base, lerp(base, faceInk, .25f)).normalizeColorSpace(), Offset(10f, 5f), Offset(32f, 37f))
        onDrawBehind {
            drawRect(ambience)
            scale(size.width / 40f, size.height / 40f, pivot = Offset.Zero) {
                drawOval(faceInk.copy(alpha = .18f), Offset(8f, 32f), Size(24f, 4f))
                translate(top = 1.2f) { drawPath(body, faceInk.copy(alpha = .28f)) }
                drawPath(body, clay)
                drawPath(detail, Color(art.accent))
                val x = art.faceX
                val y = art.faceY
                drawOval(cheeks.copy(alpha = .48f), Offset(x - 7.1f, y + 1.2f), Size(3.1f, 1.7f))
                drawOval(cheeks.copy(alpha = .48f), Offset(x + 4f, y + 1.2f), Size(3.1f, 1.7f))
                repeat(2) { eye ->
                    val eyeX = x + if (eye == 0) -3.5f else 3.5f
                    drawOval(faceInk, Offset(eyeX - 1.18f, y - 1.33f), Size(2.36f, 3f))
                    drawCircle(softHighlight, .43f, Offset(eyeX - .25f, y - .58f))
                }
                drawArc(faceInk, 12f, 156f, false, Offset(x - 1.25f, y + 1.48f), Size(2.5f, 1.65f), style = Stroke(.77f, cap = StrokeCap.Round))
                drawCircle(softHighlight.copy(alpha = .64f), .72f, Offset(5.8f, 8.3f))
                drawCircle(softHighlight.copy(alpha = .48f), .49f, Offset(34.1f, 31.8f))
            }
        }
    })
}

@Composable
internal fun AgentCharacterSections(avatar: Avatar, onSelect: (Int) -> Unit) {
    characterSections.forEach { (label, ids) ->
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (row in ids.chunked(3)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { id ->
                    val title = stringResource(R.string.agent_avatar_choice, id + 1)
                    val selected = avatar == Avatar.Character(id)
                    val border = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                    AgentCharacter(
                        id,
                        Modifier.size(62.dp).clip(characterShape).border(2.dp, border, characterShape)
                            .semantics { contentDescription = title }
                            .selectable(selected = selected, role = Role.RadioButton) { onSelect(id) },
                    )
                }
            }
        }
    }
}
