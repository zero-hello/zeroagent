package me.rerere.zeroagent.ui.pages.setting

import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.random.Random

internal class OrbitTapWindow {
    private val taps = ArrayDeque<Long>()
    fun tap(at: Long): Int {
        while (taps.isNotEmpty() && at - taps.first() > 2_000L) taps.removeFirst()
        taps.addLast(at)
        val n = taps.size
        if (n == 6) taps.clear()
        return n
    }
}

internal data class World(val name: String, val x: Float, val y: Float, val radius: Float)

internal fun orbitWorlds(seed: Int): List<World> {
    val random = Random(seed)
    return listOf("ZeroFlow", "Glasmio", "Prism", "Astra", "Core").mapIndexed { i, name ->
        val a = i * 2.39996f - 1.5708f
        val r = 120f + 62f * i + random.nextFloat() * 14f
        World(name, r * kotlin.math.cos(a), r * kotlin.math.sin(a), 19f + random.nextFloat() * 12f)
    }
}

internal data class OrbitFlight(
    val charge: Float = 0f, val x: Float = 0f, val y: Float = 0f,
    val vx: Float = 0f, val vy: Float = 0f, val visited: Set<String> = emptySet(),
    val docked: String? = null,
) {
    val flying get() = charge >= 1f
    val speed get() = hypot(vx, vy)
    fun step(dt: Float, held: Boolean, tx: Float, ty: Float, worlds: List<World>): OrbitFlight {
        val t = dt.coerceIn(0f, .05f)
        if (!flying) return copy(charge = (charge + t * if (held) .475f else -1.8f).coerceIn(0f, 1f))
        val moving = hypot(tx, ty) > .06f
        if (docked != null && !moving) return this
        val nearest = worlds.minByOrNull { hypot(it.x - x, it.y - y) - it.radius }
        val dx = (nearest?.x ?: x) - x
        val dy = (nearest?.y ?: y) - y
        val distance = hypot(dx, dy).coerceAtLeast(.01f)
        if (!moving && nearest != null && distance <= nearest.radius + 7f) {
            return copy(x = nearest.x, y = nearest.y - nearest.radius - 5f, vx = 0f, vy = 0f,
                visited = visited + nearest.name, docked = nearest.name)
        }
        val pull = if (moving) 0f else min(145f, 15000f / distance)
        val decay = exp(-t * if (moving) 1.45f else 2.55f)
        val u = (vx + (tx * 340f + dx / distance * pull) * t) * decay
        val v = (vy + (ty * 340f + dy / distance * pull) * t) * decay
        return copy(x = x + u * t, y = y + v * t, vx = u, vy = v, docked = null)
    }
}
