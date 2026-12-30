package com.akshayashokcode.pokedex.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akshayashokcode.pokedex.AppContainer
import com.akshayashokcode.pokedex.domain.Pokedex

/** Opens a Pokémon, along with the list it was picked from. */
typealias OpenPokemon = (id: Int, list: List<Int>) -> Unit

private enum class Tab(val label: String, val icon: ImageVector) {
    Browse("Pokédex", AppIcons.Grid),
    Latest("Latest", AppIcons.Sparkle),
    Play("Play", AppIcons.Ball),
    Favourites("Favourites", AppIcons.Heart),
}

val GridPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)

@Composable
fun HomeScreen(container: AppContainer, pokedex: Pokedex, play: PlayActions, onOpen: OpenPokemon) {
    val repository = container.repository
    var tab by rememberSaveable { mutableStateOf(Tab.Browse) }
    val favourites by repository.favourites.collectAsStateWithLifecycle()
    val viewModel = viewModel { BrowseViewModel(repository) }
    // Held here so each tab keeps its place.
    val browseState = rememberLazyGridState()
    val latestState = rememberLazyListState()
    val playState = rememberLazyGridState()
    val favouritesState = rememberLazyGridState()

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().statusBarsPadding()) {
            when (tab) {
                Tab.Browse -> BrowseTab(viewModel, pokedex, favourites, browseState, repository::toggleFavourite, onOpen)
                Tab.Latest -> LatestTab(pokedex, favourites, latestState, repository::toggleFavourite, onOpen)
                Tab.Play -> PlayTab(container, pokedex, playState, play, onOpen)
                Tab.Favourites -> {
                    val saved = favourites.mapNotNull { pokedex.byId[it] }
                    if (saved.isEmpty()) {
                        Column {
                            ScreenTitle("Favourites", "None yet", Modifier.padding(horizontal = 16.dp))
                            Message("No favourites yet", "Tap the heart on a Pokémon, or hold its card, to keep it here.")
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(156.dp),
                            state = favouritesState,
                            contentPadding = GridPadding,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                                ScreenTitle("Favourites", "${saved.size} saved")
                            }
                            items(saved, key = { it.id }) { pokemon ->
                                PokemonCard(
                                    pokemon,
                                    favourite = true,
                                    onClick = { onOpen(pokemon.id, saved.map { it.id }) },
                                    onLongClick = { repository.toggleFavourite(pokemon.id) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().height(56.dp)) {
            Tab.entries.forEach { entry ->
                val selected = tab == entry
                val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier.weight(1f).fillMaxSize().selectable(selected, role = Role.Tab) { tab = entry },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(entry.icon, contentDescription = null, Modifier.size(24.dp), tint = color)
                    Text(
                        entry.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = color,
                    )
                }
            }
        }
    }
}
