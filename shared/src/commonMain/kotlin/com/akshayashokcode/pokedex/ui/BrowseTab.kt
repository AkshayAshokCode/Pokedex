package com.akshayashokcode.pokedex.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.akshayashokcode.pokedex.data.PokedexRepository
import com.akshayashokcode.pokedex.domain.Category
import com.akshayashokcode.pokedex.domain.Filter
import com.akshayashokcode.pokedex.domain.Names
import com.akshayashokcode.pokedex.domain.PokeType
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon
import com.akshayashokcode.pokedex.domain.SortBy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BrowseViewModel(repository: PokedexRepository) : ViewModel() {
    /** Holds the text and cursor together, so fast typing can't scramble the letters. */
    val search = TextFieldState()

    /** Everything except the search text. */
    var filter by mutableStateOf(Filter())

    /** Null until the first result. */
    val results: StateFlow<List<Pokemon>?> =
        combine(repository.pokedex.filterNotNull(), snapshotFlow { filter.copy(query = search.text.toString()) }) { pokedex, filter -> filter.apply(pokedex) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@Composable
fun BrowseTab(
    viewModel: BrowseViewModel,
    pokedex: Pokedex,
    favourites: List<Int>,
    state: LazyGridState,
    onToggleFavourite: (Int) -> Unit,
    onOpen: OpenPokemon,
) {
    val filter = viewModel.filter
    val results by viewModel.results.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var showSheet by remember { mutableStateOf(false) }

    fun change(new: Filter) {
        viewModel.filter = new
        scope.launch { state.scrollToItem(0) }
    }

    // Show the top of the new results as the search changes, but not when coming back to this screen.
    LaunchedEffect(viewModel) {
        snapshotFlow { viewModel.search.text.toString() }.drop(1).collect { state.scrollToItem(0) }
    }

    val dragged by state.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) focus.clearFocus() }

    val list = results ?: return Loading()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(156.dp),
        state = state,
        contentPadding = GridPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
            ScreenTitle("Pokédex", "${pokedex.species.size} Pokémon, ${pokedex.all.size - pokedex.species.size} more forms")
        }
        stickyHeader(key = "search") {
            Column(Modifier.background(MaterialTheme.colorScheme.background).padding(bottom = 4.dp)) {
                SearchField(
                    search = viewModel.search,
                    filterCount = filter.sheetCount,
                    onFilter = {
                        focus.clearFocus()
                        showSheet = true
                    },
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChoiceChip("All", filter.generation == null, { change(viewModel.filter.copy(generation = null)) })
                    pokedex.generations.asReversed().forEach { generation ->
                        ChoiceChip(
                            "Gen ${Names.generation(generation)}",
                            selected = filter.generation == generation,
                            onClick = { change(viewModel.filter.copy(generation = generation)) },
                        )
                    }
                }
            }
        }
        if (list.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Message("No Pokémon found", "Try another name or number, or fewer filters.", "Clear all", {
                    viewModel.search.clearText()
                    change(Filter())
                })
            }
        }
        items(list, key = { it.id }) { pokemon ->
            PokemonCard(
                pokemon,
                favourite = pokemon.id in favourites,
                detail = filter.sort.value(pokemon),
                onClick = {
                    focus.clearFocus()
                    onOpen(pokemon.id, list.map { it.id })
                },
                onLongClick = { onToggleFavourite(pokemon.id) },
            )
        }
    }

    if (showSheet) FilterSheet(filter, list.size, ::change) { showSheet = false }
}

@Composable
private fun SearchField(search: TextFieldState, filterCount: Int, onFilter: () -> Unit) {
    val focus = LocalFocusManager.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextField(
            state = search,
            placeholder = { Text("Name or number") },
            leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
            trailingIcon = {
                if (search.text.isNotEmpty()) IconButton({ search.clearText() }) { Icon(AppIcons.Close, "Clear search") }
            },
            lineLimits = TextFieldLineLimits.SingleLine,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
            onKeyboardAction = { focus.clearFocus() },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f),
        )
        IconButton(onFilter, Modifier.padding(start = 8.dp)) {
            BadgedBox(badge = { if (filterCount > 0) Badge { Text("$filterCount") } }) {
                Icon(AppIcons.Tune, "Filter and sort")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(filter: Filter, count: Int, onChange: (Filter) -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismiss, sheetState = sheet) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            SheetSection("Type", "Pick up to two")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PokeType.entries.forEach { type ->
                    val selected = type in filter.types
                    ChoiceChip(type.name, selected, color = type.color, onClick = {
                        // A third pick replaces the oldest, since nothing has three types.
                        val types = if (selected) filter.types - type else (filter.types + type).toList().takeLast(2).toSet()
                        onChange(filter.copy(types = types))
                    })
                }
            }
            SheetSection("Group")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Category.entries.forEach { category ->
                    val selected = filter.category == category
                    ChoiceChip(category.label, selected, { onChange(filter.copy(category = category.takeIf { !selected })) })
                }
            }
            SheetSection("Sort by")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SortBy.entries.forEach { sort ->
                    ChoiceChip(sort.label, filter.sort == sort, { onChange(filter.copy(sort = sort)) })
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 56.dp)
                    .toggleable(filter.showForms, role = Role.Switch) { onChange(filter.copy(showForms = it)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Include other forms", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Mega, Gigantamax, regional and more",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(filter.showForms, onCheckedChange = null)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton({ onChange(Filter(generation = filter.generation)) }) { Text("Reset") }
            Button({ scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }, Modifier.weight(1f)) {
                Text("Show $count Pokémon")
            }
        }
    }
}

@Composable
private fun SheetSection(title: String, hint: String? = null) {
    Row(Modifier.padding(top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (hint != null) {
            Text(
                hint,
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
