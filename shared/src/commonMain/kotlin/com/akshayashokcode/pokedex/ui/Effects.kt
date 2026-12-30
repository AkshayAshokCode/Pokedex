package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.akshayashokcode.pokedex.LocalDevice
import com.akshayashokcode.pokedex.domain.PokeType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Seconds of animation so far. Read it only while drawing, so nothing recomposes every frame. */
@Composable
fun rememberSeconds(running: Boolean): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val before = seconds.floatValue
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = before + (it - start) / 1e9f }
    }
    return seconds
}

/** How far the phone is tilted from how it is usually held, about -1 to 1 each way. */
@Composable
fun rememberTilt(running: Boolean): State<Offset> {
    val device = LocalDevice.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(running, device) {
        if (!running) return@LaunchedEffect
        var rest: Offset? = null
        device.gravity.collect { gravity ->
            // "Level" drifts towards however the phone is being held, so it works lying down too.
            val centre = rest?.let { it + (gravity - it) * 0.01f } ?: gravity
            rest = centre
            val target = (gravity - centre) * 2f
            val limited = Offset(target.x.coerceIn(-1f, 1f), target.y.coerceIn(-1f, 1f))
            tilt.value += (limited - tilt.value) * 0.15f
        }
    }
    return tilt
}

private enum class Effect(val count: Int) {
    Embers(26), Bubbles(20), Sparks(9), Leaves(14), Snow(30), Dust(22), Wisps(12), Stars(18), Wind(12), Glints(12)
}

private val PokeType.effect: Effect
    get() = when (this) {
        PokeType.Fire, PokeType.Dragon -> Effect.Embers
        PokeType.Water, PokeType.Poison -> Effect.Bubbles
        PokeType.Electric -> Effect.Sparks
        PokeType.Grass, PokeType.Bug -> Effect.Leaves
        PokeType.Ice -> Effect.Snow
        PokeType.Ground, PokeType.Rock, PokeType.Fighting -> Effect.Dust
        PokeType.Ghost, PokeType.Dark -> Effect.Wisps
        PokeType.Psychic, PokeType.Fairy -> Effect.Stars
        PokeType.Flying, PokeType.Normal -> Effect.Wind
        PokeType.Steel -> Effect.Glints
    }

/** One drifting thing. Its place is worked out from the time, so there is nothing to simulate. */
private class Mote(random: Random) {
    val x = random.nextFloat()
    val y = random.nextFloat()
    val size = 0.5f + random.nextFloat()
    val speed = 0.6f + random.nextFloat() * 0.8f
    val phase = random.nextFloat()

    /** 0 to 1, over and over. */
    fun life(seconds: Float, period: Float) = (seconds * speed / period + phase).mod(1f)
}

/** Embers for Fire, bubbles for Water, sparks for Electric and so on. */
@Composable
fun TypeEffects(type: PokeType, seconds: State<Float>, modifier: Modifier = Modifier) {
    val effect = type.effect
    val motes = remember(effect) { Random(effect.ordinal).let { random -> List(effect.count) { Mote(random) } } }
    val color = type.color
    val path = remember { Path() }
    Canvas(modifier.clipToBounds()) {
        val now = seconds.value
        motes.forEach { mote ->
            when (effect) {
                Effect.Embers -> ember(mote, now, color)
                Effect.Bubbles -> bubble(mote, now, color)
                Effect.Sparks -> spark(mote, now, color, path)
                Effect.Leaves -> leaf(mote, now, color, path)
                Effect.Snow -> snow(mote, now)
                Effect.Dust -> dust(mote, now, color)
                Effect.Wisps -> wisp(mote, now, color)
                Effect.Stars, Effect.Glints -> twinkle(mote, now, color, path)
                Effect.Wind -> wind(mote, now, color)
            }
        }
    }
}

private const val TURN = 2 * PI.toFloat()

/** Fades in and out over a life. */
private fun fade(life: Float) = sin(life * PI.toFloat())

private fun DrawScope.ember(mote: Mote, now: Float, color: Color) {
    val life = mote.life(now, 4f)
    val at = Offset(size.width * mote.x + 14.dp.toPx() * sin(now * 1.5f + mote.phase * TURN), size.height * (1.05f - life))
    val radius = 3.5.dp.toPx() * mote.size * (1f - life * 0.6f)
    drawCircle(color, radius * 2.4f, at, alpha = 0.18f * fade(life))
    drawCircle(color, radius, at, alpha = 0.85f * fade(life))
}

private fun DrawScope.bubble(mote: Mote, now: Float, color: Color) {
    val life = mote.life(now, 7f)
    val at = Offset(size.width * mote.x + 10.dp.toPx() * sin(now + mote.phase * TURN), size.height * (1.1f - life * 1.2f))
    val radius = 8.dp.toPx() * mote.size
    drawCircle(color, radius, at, alpha = 0.2f * fade(life))
    drawCircle(color, radius, at, alpha = 0.6f * fade(life), style = Stroke(1.5.dp.toPx()))
    drawCircle(Color.White, radius * 0.22f, at + Offset(-radius * 0.35f, -radius * 0.35f), alpha = 0.8f * fade(life))
}

private fun DrawScope.spark(mote: Mote, now: Float, color: Color, path: Path) {
    val period = 2.6f
    val life = mote.life(now, period)
    if (life > 0.16f) return
    // A new bolt somewhere else each time round.
    val round = ((now * mote.speed / period + mote.phase).toInt() * 31 + mote.phase.hashCode())
    val random = Random(round)
    var at = Offset(size.width * random.nextFloat(), size.height * (0.1f + 0.6f * random.nextFloat()))
    path.rewind()
    path.moveTo(at.x, at.y)
    repeat(5) {
        at += Offset((random.nextFloat() - 0.5f) * 44.dp.toPx(), (6 + 16 * random.nextFloat()).dp.toPx())
        path.lineTo(at.x, at.y)
    }
    val alpha = 1f - life / 0.16f
    drawPath(path, color, alpha * 0.35f, Stroke(7.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, color, alpha, Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.leaf(mote: Mote, now: Float, color: Color, path: Path) {
    val life = mote.life(now, 8f)
    val sway = sin(now * 1.2f + mote.phase * TURN)
    val at = Offset(size.width * mote.x + 26.dp.toPx() * sway, size.height * (life * 1.2f - 0.1f))
    val length = 9.dp.toPx() * mote.size
    path.rewind()
    path.moveTo(at.x - length, at.y)
    path.quadraticTo(at.x, at.y - length * 0.8f, at.x + length, at.y)
    path.quadraticTo(at.x, at.y + length * 0.8f, at.x - length, at.y)
    rotate(sway * 50f + mote.phase * 360f, at) { drawPath(path, color, 0.7f * fade(life)) }
}

private fun DrawScope.snow(mote: Mote, now: Float) {
    val life = mote.life(now, 8f)
    val at = Offset(size.width * mote.x + 16.dp.toPx() * sin(now * 0.8f + mote.phase * TURN), size.height * (life * 1.1f - 0.05f))
    drawCircle(Color.White, 3.dp.toPx() * mote.size, at, alpha = 0.9f * fade(life))
}

private fun DrawScope.dust(mote: Mote, now: Float, color: Color) {
    val life = mote.life(now, 5f)
    val at = Offset(size.width * (mote.x + 0.08f * life), size.height * (1f - 0.45f * life * mote.size))
    val side = 6.dp.toPx() * mote.size
    rotate(mote.phase * 360f + now * 30f, at) {
        drawRect(color, at - Offset(side / 2, side / 2), Size(side, side), alpha = 0.55f * fade(life))
    }
}

private fun DrawScope.wisp(mote: Mote, now: Float, color: Color) {
    val life = mote.life(now, 9f)
    val at = Offset(size.width * mote.x + 30.dp.toPx() * sin(now * 0.6f + mote.phase * TURN), size.height * (1f - life * 0.9f))
    val radius = 20.dp.toPx() * mote.size
    drawCircle(color, radius, at, alpha = 0.14f * fade(life))
    drawCircle(color, radius * 0.5f, at, alpha = 0.22f * fade(life))
}

private fun DrawScope.twinkle(mote: Mote, now: Float, color: Color, path: Path) {
    val life = mote.life(now, 3.5f)
    val at = Offset(size.width * mote.x, size.height * (mote.y - 0.04f * life))
    star(path, at, 9.dp.toPx() * mote.size * fade(life))
    drawPath(path, color, 0.9f * fade(life))
}

private fun DrawScope.wind(mote: Mote, now: Float, color: Color) {
    val life = mote.life(now, 4f)
    val length = 50.dp.toPx() * mote.size
    val at = Offset((size.width + length * 2) * life - length, size.height * mote.y + 8.dp.toPx() * sin(life * TURN))
    drawLine(color, at, at + Offset(length, 0f), 2.5.dp.toPx(), StrokeCap.Round, alpha = 0.45f * fade(life))
}

/** A four-pointed star. */
private fun star(path: Path, centre: Offset, radius: Float) {
    path.rewind()
    repeat(8) { point ->
        val reach = if (point % 2 == 0) radius else radius * 0.3f
        val angle = point * TURN / 8
        val at = centre + Offset(cos(angle) * reach, sin(angle) * reach)
        if (point == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
    }
    path.close()
}

/** Stars flying out from the middle, once each time [trigger] goes up. */
@Composable
fun StarBurst(trigger: Int, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    val motes = remember { Random(7).let { random -> List(28) { Mote(random) } } }
    val path = remember { Path() }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1100, easing = LinearEasing))
    }
    Canvas(modifier) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val reach = size.minDimension * 0.62f * (1f - (1f - t) * (1f - t))
        drawCircle(Color.White, reach * 0.9f, alpha = 0.5f * (1f - t) * (1f - t))
        motes.forEachIndexed { index, mote ->
            val angle = index * TURN / motes.size + mote.phase
            val at = center + Offset(cos(angle), sin(angle)) * (reach * (0.6f + 0.5f * mote.y))
            star(path, at, 13.dp.toPx() * mote.size * (1f - t))
            drawPath(path, if (index % 3 == 0) Color.White else Color(0xFFFFD84A))
        }
    }
}
