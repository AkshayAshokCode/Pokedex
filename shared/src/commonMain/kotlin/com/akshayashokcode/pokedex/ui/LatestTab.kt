package com.akshayashokcode.pokedex.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akshayashokcode.pokedex.domain.Additions
import com.akshayashokcode.pokedex.domain.Names
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon

/** What the newest games added, newest first. The biggest cards go to the newest game. */
@Composable
fun LatestTab(
    pokedex: Pokedex,
    favourites: List<Int>,
    state: LazyListState,
    onToggleFavourite: (Int) -> Unit,
    onOpen: OpenPokemon,
) {
    val additions = remember(pokedex) { pokedex.additions(limit = 10) }
    LazyColumn(state = state, contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "title") {
            ScreenTitle("Latest", "New Pokémon and forms, game by game", Modifier.padding(horizontal = 16.dp))
        }
        items(additions, key = { it.game.id }) { group ->
            val ids = remember(group) { group.pokemon.map { it.id } }
            Column(Modifier.padding(top = 16.dp)) {
                GroupHeader(group)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(group.pokemon, key = { it.id }) { pokemon ->
                        if (group === additions.first()) {
                            FeatureCard(pokemon) { onOpen(pokemon.id, ids) }
                        } else {
                            PokemonCard(
                                pokemon,
                                favourite = pokemon.id in favourites,
                                onClick = { onOpen(pokemon.id, ids) },
                                onLongClick = { onToggleFavourite(pokemon.id) },
                                modifier = Modifier.width(156.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(group: Additions) {
    val counts = listOfNotNull(
        group.newSpecies.takeIf { it > 0 }?.let { "$it new Pokémon" },
        group.newForms.takeIf { it > 0 }?.let { if (it == 1) "1 new form" else "$it new forms" },
    ).joinToString(", ")
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp)) {
        Text(group.game.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Gen ${Names.generation(group.game.generation)}: $counts",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FeatureCard(pokemon: Pokemon, onClick: () -> Unit) {
    Box(
        Modifier
            .width(290.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(typeBrush(pokemon))
            .clickable(onClick = onClick)
            .padding(20.dp),
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            PokemonImage(pokemon, Modifier.fillMaxWidth().height(230.dp).sharedArtwork(pokemon.id))
            Text(
                pokemon.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                modifier = Modifier.padding(top = 12.dp),
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pokemon.types.forEach { TypeChip(it) }
            }
        }
    }
}
