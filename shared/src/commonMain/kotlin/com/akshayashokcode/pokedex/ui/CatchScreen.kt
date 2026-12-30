package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import com.akshayashokcode.pokedex.AppContainer
import com.akshayashokcode.pokedex.LocalDevice
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.domain.Catching
import com.akshayashokcode.pokedex.domain.Daily
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** A wild Pokémon: flick the ball at it. [daily] starts with the Pokémon of the day. */
@Composable
fun CatchScreen(container: AppContainer, pokedex: Pokedex, daily: Boolean, onOpen: (Int) -> Unit, onClose: () -> Unit) {
    val device = LocalDevice.current
    val today = rememberSaveable { device.today() }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val isDaily = daily && round == 0
    val id = rememberSaveable(round) { if (isDaily) Daily.speciesId(today) else Catching.wild(pokedex).id }
    val shiny = rememberSaveable(round) { Catching.isShiny() }
    val pokemon = pokedex.byId[id] ?: return
    key(round) {
        Encounter(
            container, pokemon, shiny, isDaily,
            onCaught = { container.repository.addCaught(pokemon.id, shiny, today.takeIf { isDaily }) },
            onOpen = { onOpen(pokemon.id) },
            onNext = { round++ },
            onClose = onClose,
        )
    }
}

private enum class Phase { Ready, Busy, Caught }

@Composable
private fun Encounter(
    container: AppContainer,
    pokemon: Pokemon,
    shiny: Boolean,
    daily: Boolean,
    onCaught: () -> Unit,
    onOpen: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val device = LocalDevice.current
    val cries = container.cries
    val scope = rememberCoroutineScope()
    val seconds = rememberSeconds(!device.reduceMotion)
    var phase by rememberSaveable { mutableStateOf(Phase.Ready) }
    var message by remember { mutableStateOf("Flick the ball at it") }
    var stars by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        // Coming back from the Pokémon's page, it is already caught.
        if (phase == Phase.Caught) return@LaunchedEffect
        phase = Phase.Ready
        cries.play(pokemon.id)
        if (shiny) stars++
    }
    DisposableEffect(Unit) { onDispose { cries.stop() } }

    BoxWithConstraints(Modifier.fillMaxSize().background(typeBrush(pokemon))) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val ballSize = with(density) { 84.dp.toPx() }
        val home = Offset(width / 2, height * 0.82f)
        val target = Offset(width / 2, height * 0.36f)
        val ground = Offset(width / 2, height * 0.5f)

        var ball by remember(home) { mutableStateOf(home) }
        val ballScale = remember { Animatable(1f) }
        val spin = remember { Animatable(0f) }
        val size = remember { Animatable(if (phase == Phase.Caught) 0f else 1f) }
        val ring by rememberInfiniteTransition().animateFloat(
            1f, 0.1f, infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        )

        suspend fun moveBall(to: Offset, spec: AnimationSpec<Offset>) =
            animate(Offset.VectorConverter, ball, to, animationSpec = spec) { at, _ -> ball = at }

        suspend fun reset() {
            spin.snapTo(0f)
            ballScale.snapTo(0f)
            ball = home
            ballScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
            phase = Phase.Ready
        }

        suspend fun fly(to: Offset) {
            val from = ball
            scope.launch { ballScale.animateTo(0.5f, tween(520)) }
            scope.launch { spin.animateTo(720f, tween(520, easing = LinearEasing)) }
            animate(0f, 1f, animationSpec = tween(520, easing = LinearEasing)) { t, _ ->
                // Thrown in an arc rather than a straight line.
                ball = from + (to - from) * t - Offset(0f, height * 0.1f * sin(t * PI.toFloat()))
            }
        }

        fun release(velocity: Offset) {
            phase = Phase.Busy
            scope.launch {
                val up = with(density) { -velocity.y.toDp().value }
                if (up < 350) {
                    moveBall(home, spring(Spring.DampingRatioMediumBouncy))
                    message = "Flick upwards to throw"
                    phase = Phase.Ready
                    return@launch
                }
                // Forgiving on purpose: any firm flick goes far enough, so aiming sideways is what counts.
                val power = (up / 1300).coerceIn(0.4f, 1.1f)
                val reach = (home.y - target.y) * power
                val landing = Offset(home.x + velocity.x / -velocity.y * reach, home.y - reach)
                val closing = ring
                fly(landing)
                if (power < 0.7f || abs(landing.x - target.x) > width * 0.22f) {
                    message = if (power < 0.7f) "Too soft. Flick harder" else "Missed! Try again"
                    moveBall(landing + Offset(0f, height * 0.2f), tween(260, easing = FastOutLinearInEasing))
                    reset()
                    return@launch
                }
                device.pulse(1f)
                message = Catching.praise(closing)
                size.animateTo(0f, tween(260))
                moveBall(ground, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
                spin.snapTo(0f)
                val caught = Random.nextFloat() < Catching.chance(pokemon, closing)
                repeat(if (caught) 3 else Random.nextInt(1, 3)) {
                    delay(300)
                    device.pulse(0.5f)
                    spin.animateTo(-24f, tween(110))
                    spin.animateTo(24f, tween(180))
                    spin.animateTo(0f, tween(110))
                }
                delay(300)
                if (caught) {
                    message = "Gotcha!"
                    phase = Phase.Caught
                    onCaught()
                    stars++
                    device.pulse(1f)
                    cries.play(pokemon.id)
                } else {
                    message = "It broke free!"
                    device.pulse(1f)
                    size.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                    reset()
                }
            }
        }

        // The ground it stands on.
        Canvas(Modifier.fillMaxSize()) {
            drawOval(
                Brush.verticalGradient(
                    listOf(pokemon.primaryType.color.copy(alpha = 0.55f), Color.Transparent), height * 0.44f, height,
                ),
                Offset(-width * 0.4f, height * 0.44f), Size(width * 1.8f, height * 0.9f),
            )
            val shadow = Size(width * 0.42f * size.value, height * 0.035f * size.value)
            drawOval(Color.Black, Offset(width / 2 - shadow.width / 2, height * 0.5f - shadow.height / 2), shadow, alpha = 0.18f)
        }
        TypeEffects(pokemon.primaryType, seconds, Modifier.fillMaxSize())

        val art = with(density) { minOf(width * 0.72f, height * 0.36f).toDp() }
        PokemonImage(
            pokemon,
            artwork = if (shiny) Artwork.OfficialShiny else Artwork.Official,
            contentDescription = pokemon.name,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, (height * 0.51f - art.toPx()).roundToInt()) }
                .size(art)
                .graphicsLayer {
                    val hop = abs(sin(seconds.value * 1.7f))
                    translationY = -14.dp.toPx() * hop
                    scaleX = size.value
                    scaleY = size.value
                    alpha = size.value.coerceIn(0f, 1f)
                },
        )
        if (phase == Phase.Ready) {
            Canvas(Modifier.fillMaxSize()) {
                val full = width * 0.26f
                drawCircle(Color.White, full, target, alpha = 0.7f, style = Stroke(2.5.dp.toPx()))
                val color = if (ring < 0.3f) Color(0xFFFF7043) else if (ring < 0.6f) Color(0xFFFFCA28) else Color(0xFF66BB6A)
                drawCircle(color, full * ring, target, style = Stroke(4.dp.toPx()))
            }
        }
        StarBurst(stars, Modifier.fillMaxSize())

        Canvas(
            Modifier
                .offset { IntOffset((ball.x - ballSize / 2).roundToInt(), (ball.y - ballSize / 2).roundToInt()) }
                .size(84.dp)
                .graphicsLayer {
                    scaleX = ballScale.value
                    scaleY = ballScale.value
                    rotationZ = spin.value
                },
        ) { pokeBall() }
        // The whole lower part takes the flick, so the finger can miss the ball a little.
        if (phase == Phase.Ready) {
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .size(maxWidth, maxHeight * 0.4f)
                    .pointerInput(home) {
                        val tracker = VelocityTracker()
                        detectDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = { tracker.calculateVelocity().let { release(Offset(it.x, it.y)) } },
                            onDragCancel = { release(Offset.Zero) },
                        ) { change, drag ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            ball += drag
                        }
                    },
            )
        }

        Row(Modifier.statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(AppIcons.Close, "Close") }
            Column {
                Text(
                    if (shiny) "Shiny ${pokemon.name}!" else pokemon.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    if (daily) "Pokémon of the day" else "Wild Pokémon",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                )
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (phase == Phase.Caught) {
                Column(
                    Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Gotcha!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                    Text(
                        "${pokemon.name} was added to your collection.",
                        Modifier.padding(top = 4.dp, bottom = 16.dp),
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onOpen) { Text("See its page") }
                        Button(onNext) { Text("Find another") }
                    }
                }
            } else {
                Text(message, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
