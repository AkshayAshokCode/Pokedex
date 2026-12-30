package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshayashokcode.pokedex.AppContainer
import com.akshayashokcode.pokedex.LocalDevice
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.data.CryState
import com.akshayashokcode.pokedex.data.Settings
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon
import com.akshayashokcode.pokedex.domain.Quiz

class QuizViewModel(private val pokedex: Pokedex, private val settings: Settings, private val cryOnly: Boolean) : ViewModel() {
    private val recent = ArrayDeque<Int>()

    var question by mutableStateOf(Quiz.question(pokedex))
        private set
    var picked by mutableStateOf<Pokemon?>(null)
        private set
    var streak by mutableStateOf(0)
        private set

    val best = settings.best(cryOnly)
    val right: Boolean get() = picked == question.answer

    fun pick(pokemon: Pokemon) {
        if (picked != null) return
        picked = pokemon
        streak = if (right) streak + 1 else 0
        if (streak > best.value) settings.setBest(cryOnly, streak)
    }

    fun next() {
        recent += question.answer.id
        if (recent.size > 50) recent.removeFirst()
        question = Quiz.question(pokedex, recent)
        picked = null
    }
}

/** Who's that Pokémon? From its silhouette, or from its cry alone. */
@Composable
fun QuizScreen(container: AppContainer, pokedex: Pokedex, cryOnly: Boolean, onOpen: (Int) -> Unit, onClose: () -> Unit) {
    val game = viewModel { QuizViewModel(pokedex, container.settings, cryOnly) }
    val cries = container.cries
    val device = LocalDevice.current
    val best by game.best.collectAsState()
    val question = game.question
    val answer = question.answer
    val answered = game.picked != null
    val seconds = rememberSeconds(!device.reduceMotion)

    LaunchedEffect(question) { if (cryOnly && !answered) cries.play(answer.id, evenIfMuted = true) }
    DisposableEffect(Unit) { onDispose { cries.stop() } }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(AppIcons.Close, "Close") }
                Text(
                    if (cryOnly) "Whose cry is that?" else "Who’s that Pokémon?",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Streak ${game.streak} · Best $best",
                    Modifier.padding(end = 16.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Box(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .widthIn(max = ContentWidth)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(32.dp))
                    // The colour would give the type away.
                    .background(if (answered) typeBrush(answer) else SolidQuiz),
                contentAlignment = Alignment.Center,
            ) {
                if (answered) {
                    TypeEffects(answer.primaryType, seconds, Modifier.matchParentSize())
                    StarBurst(if (game.right) game.streak else 0, Modifier.matchParentSize())
                }
                if (cryOnly && !answered) CryButton(container, answer) else Silhouette(answer, answered)
            }
            Column(
                Modifier.widthIn(max = ContentWidth).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                question.options.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { option ->
                            Option(option, answered, option == answer, option == game.picked, Modifier.weight(1f)) {
                                game.pick(option)
                                device.pulse(if (option == answer) 1f else 0.4f)
                                cries.play(answer.id)
                            }
                        }
                    }
                }
                // Always takes its space, so the picture doesn't change size.
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).graphicsLayer { alpha = if (answered) 1f else 0f },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton({ onOpen(answer.id) }, enabled = answered) { Text("See its page") }
                    Button({ game.next() }, enabled = answered) { Text("Next") }
                }
            }
        }
    }
}

private val SolidQuiz = androidx.compose.ui.graphics.SolidColor(Color(0xFFD6453D))

@Composable
private fun Silhouette(pokemon: Pokemon, revealed: Boolean) {
    val shown by animateFloatAsState(if (revealed) 1f else 0f, tween(if (revealed) 450 else 0))
    Box(Modifier.fillMaxSize().padding(24.dp)) {
        PokemonImage(
            pokemon,
            Modifier.fillMaxSize().graphicsLayer { alpha = 1f - shown },
            colorFilter = ColorFilter.tint(Color(0xFF14151A), BlendMode.SrcIn),
            contentDescription = if (revealed) null else "Silhouette of a Pokémon",
        )
        if (revealed) {
            PokemonImage(
                pokemon,
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = shown
                    scaleX = 0.9f + 0.1f * shown
                    scaleY = 0.9f + 0.1f * shown
                },
                artwork = Artwork.Official,
                contentDescription = pokemon.name,
            )
        }
    }
}

@Composable
private fun CryButton(container: AppContainer, pokemon: Pokemon) {
    val cry by container.cries.current.collectAsState()
    val level = container.cries.level.collectAsState()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(150.dp)
                .graphicsLayer {
                    scaleX = 1f + level.value * 0.25f
                    scaleY = scaleX
                }
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(Color.White)
                .clickable(role = Role.Button) { container.cries.play(pokemon.id, evenIfMuted = true) },
            contentAlignment = Alignment.Center,
        ) { Icon(AppIcons.Sound, "Play the cry again", Modifier.size(64.dp), tint = Color(0xFFD6453D)) }
        Text(
            if (cry?.state == CryState.Failed) "Couldn’t load the cry. Check your internet and tap to try again."
            else "Tap to hear it again",
            Modifier.padding(24.dp),
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Option(
    pokemon: Pokemon,
    answered: Boolean,
    correct: Boolean,
    picked: Boolean,
    modifier: Modifier,
    onPick: () -> Unit,
) {
    val color = when {
        answered && correct -> Color(0xFF2E9E57)
        answered && picked -> Color(0xFFC8203A)
        else -> MaterialTheme.colorScheme.surface
    }
    Box(
        modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .clickable(enabled = !answered, role = Role.Button, onClick = onPick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            pokemon.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = if (answered && (correct || picked)) Color.White else MaterialTheme.colorScheme.onSurface,
        )
    }
}
