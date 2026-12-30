package com.akshayashokcode.pokedex.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akshayashokcode.pokedex.AppContainer
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.domain.Daily
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon

class PlayActions(val onCatch: (daily: Boolean) -> Unit, val onQuiz: (cryOnly: Boolean) -> Unit)

/** The games, and everything caught so far. */
@Composable
fun PlayTab(container: AppContainer, pokedex: Pokedex, state: LazyGridState, actions: PlayActions, onOpen: OpenPokemon) {
    val caught by container.repository.caught.collectAsStateWithLifecycle()
    val bestSilhouette by container.settings.bestSilhouette.collectAsStateWithLifecycle()
    val bestCry by container.settings.bestCry.collectAsStateWithLifecycle()
    val today = container.device.today()
    val daily = pokedex.byId[Daily.speciesId(today)]
    val dailyDone = caught.any { it.day == today }
    val collection = remember(caught, pokedex) {
        caught.groupBy { it.pokemonId }.mapNotNull { (id, catches) ->
            pokedex.byId[id]?.let { Collected(it, catches.size, catches.any { c -> c.shiny }) }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        state = state,
        contentPadding = GridPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }) { ScreenTitle("Play", "Catch them, or guess them") }
        if (daily != null) {
            item(key = "daily", span = { GridItemSpan(maxLineSpan) }) {
                DailyCard(daily, dailyDone) { if (dailyDone) onOpen(daily.id, listOf(daily.id)) else actions.onCatch(true) }
            }
        }
        item(key = "wild", span = { GridItemSpan(maxLineSpan) }) {
            GameCard("Find a wild Pokémon", "Flick the ball to catch it. 1 in 20 is shiny.", Color(0xFF3FAE62), { actions.onCatch(false) }) {
                Canvas(Modifier.size(44.dp)) { pokeBall() }
            }
        }
        item(key = "quiz", span = { GridItemSpan(maxLineSpan) }) {
            GameCard("Who’s that Pokémon?", "Name the silhouette. Best streak: $bestSilhouette", Color(0xFFD6453D), { actions.onQuiz(false) }) {
                Text("?", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = Color.White)
            }
        }
        item(key = "cry-quiz", span = { GridItemSpan(maxLineSpan) }) {
            GameCard("Whose cry is that?", "Hard mode: sound only. Best streak: $bestCry", Color(0xFF6A5FAE), { actions.onQuiz(true) }) {
                Icon(AppIcons.Sound, contentDescription = null, Modifier.size(36.dp), tint = Color.White)
            }
        }
        item(key = "collection", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(top = 14.dp, bottom = 4.dp)) {
                Text("Your collection", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (collection.isEmpty()) "Nothing caught yet" else "${collection.size} of ${pokedex.species.size} caught",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { collection.size.toFloat() / pokedex.species.size },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            }
        }
        items(collection, key = { it.pokemon.id }) { entry ->
            CollectedCard(entry) { onOpen(entry.pokemon.id, collection.map { it.pokemon.id }) }
        }
    }
}

private data class Collected(val pokemon: Pokemon, val count: Int, val shiny: Boolean)

@Composable
private fun DailyCard(pokemon: Pokemon, done: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(typeBrush(pokemon))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Pokémon of the day", style = MaterialTheme.typography.labelLarge)
            Text(pokemon.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            Text(
                if (done) "Caught! A new one comes tomorrow." else "Tap to catch it",
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        PokemonImage(pokemon, Modifier.size(120.dp))
    }
}

@Composable
private fun GameCard(title: String, detail: String, color: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { icon() }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CollectedCard(entry: Collected, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(20.dp)).background(typeBrush(entry.pokemon)).clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().height(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (entry.shiny) Icon(AppIcons.Sparkle, "Shiny", Modifier.size(16.dp)) else Box(Modifier)
            if (entry.count > 1) Text("×${entry.count}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        PokemonImage(
            entry.pokemon,
            Modifier.fillMaxWidth().height(76.dp),
            artwork = if (entry.shiny) Artwork.OfficialShiny else Artwork.Official,
        )
        Text(
            entry.pokemon.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
