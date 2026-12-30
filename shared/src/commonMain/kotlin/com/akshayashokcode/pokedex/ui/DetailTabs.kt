package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akshayashokcode.pokedex.data.Load
import com.akshayashokcode.pokedex.domain.Evolutions
import com.akshayashokcode.pokedex.domain.EvolutionStep
import com.akshayashokcode.pokedex.domain.Level100
import com.akshayashokcode.pokedex.domain.Move
import com.akshayashokcode.pokedex.domain.MoveSet
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon
import com.akshayashokcode.pokedex.domain.SpeciesDetail
import com.akshayashokcode.pokedex.domain.Stat
import com.akshayashokcode.pokedex.domain.TypeChart
import com.akshayashokcode.pokedex.domain.Units

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .widthIn(max = ContentWidth)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
    }
}

// About

fun LazyListScope.aboutTab(pokemon: Pokemon, detail: SpeciesDetail) {
    val form = detail.forms[pokemon.id]
    if (detail.entries.isNotEmpty()) {
        item(key = "entries") {
            Section("Pokédex entries") {
                var expanded by rememberSaveable { mutableStateOf(false) }
                val shown = if (expanded) detail.entries else detail.entries.take(1)
                shown.forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Text(entry.text, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        entry.versions.joinToString(", "),
                        Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (detail.entries.size > 1) {
                    TextButton({ expanded = !expanded }) {
                        Text(if (expanded) "Show less" else "Show all ${detail.entries.size}")
                    }
                }
            }
        }
    }
    item(key = "size") {
        Section("Size") {
            Fact("Height", "${Units.metres(pokemon.height)} (${Units.feet(pokemon.height)})")
            Fact("Weight", "${Units.kilograms(pokemon.weight)} (${Units.pounds(pokemon.weight)})")
        }
    }
    if (!form?.abilities.isNullOrEmpty()) {
        item(key = "abilities") {
            Section("Abilities") {
                form.abilities.forEachIndexed { index, ability ->
                    if (index > 0) Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(ability.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (ability.hidden) {
                            Text(
                                "Hidden",
                                Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (ability.description.isNotEmpty()) {
                        Text(
                            ability.description,
                            Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    item(key = "training") {
        Section("Catching and training") {
            detail.captureRate?.let { Fact("Catch rate", "$it of 255") }
            detail.happiness?.let { Fact("Base friendship", "$it") }
            form?.baseExp?.let { Fact("Base experience", "$it") }
            detail.growth?.let { Fact("Growth rate", it) }
            val effort = Stat.entries.zip(form?.effort.orEmpty()).filter { it.second > 0 }
            if (effort.isNotEmpty()) Fact("Effort points", effort.joinToString { (stat, value) -> "$value ${stat.label}" })
            detail.habitat?.let { Fact("Habitat", it) }
        }
    }
    item(key = "breeding") {
        Section("Breeding") {
            Fact(
                "Gender",
                when (val female = detail.femaleEighths) {
                    null -> "Genderless"
                    0 -> "Always male"
                    8 -> "Always female"
                    else -> "${percent(8 - female)} male, ${percent(female)} female"
                },
            )
            if (detail.eggGroups.isNotEmpty()) Fact("Egg groups", detail.eggGroups.joinToString())
            detail.hatchCycles?.let { Fact("Hatch time", "$it cycles") }
        }
    }
}

private fun percent(eighths: Int): String {
    val tenths = eighths * 125
    return if (tenths % 10 == 0) "${tenths / 10}%" else "${tenths / 10}.${tenths % 10}%"
}

// Stats

fun LazyListScope.statsTab(pokedex: Pokedex, pokemon: Pokemon) {
    item(key = "stats") {
        Section("Base stats") {
            Stat.entries.forEach { stat -> StatBar(stat.label, pokemon.stat(stat), 255) }
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row {
                Text("Total", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.weight(1f))
                Text("${pokemon.total}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            val below = remember(pokedex, pokemon) {
                pokedex.species.count { it.total < pokemon.total } * 100 / pokedex.species.size
            }
            Text(
                "Higher than $below% of Pokémon",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    item(key = "matchups") {
        Section("Damage taken") {
            TypeChart.matchups(pokemon.types).forEach { (multiplier, types) ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    Text(
                        when (multiplier) {
                            0.25 -> "¼×"
                            0.5 -> "½×"
                            else -> "${multiplier.toInt()}×"
                        },
                        Modifier.width(44.dp).padding(top = 2.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                    )
                    Chips { types.forEach { TypeChip(it) } }
                }
            }
            Text(
                "From types only. Some abilities and items change this.",
                Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    item(key = "level100") {
        Section("At level 100") {
            Stat.entries.forEach { stat ->
                val range = Level100.range(stat, pokemon.stat(stat))
                Fact(stat.label, if (range.first == range.last) "${range.first}" else "${range.first} to ${range.last}")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun StatBar(label: String, value: Int, max: Int) {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(value) { fill.animateTo(value.toFloat() / max, tween(600)) }
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            Modifier.width(72.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "$value",
            Modifier.width(40.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
        )
        Box(
            Modifier
                .padding(start = 12.dp)
                .weight(1f)
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fill.value).clip(CircleShape).background(statColor(value)))
        }
    }
}

// Evolution

fun LazyListScope.evolutionTab(
    pokedex: Pokedex,
    pokemon: Pokemon,
    detail: Load<SpeciesDetail>,
    onRetry: () -> Unit,
    onOpen: (Int) -> Unit,
) {
    // The family tree is in the index, so it shows offline. Only the methods need the details.
    val steps = Evolutions.steps(pokedex, pokemon.chainId, (detail as? Load.Ready)?.value)
    if (steps.isEmpty()) {
        item(key = "none") { Message("No evolutions", "${pokemon.speciesName} doesn’t evolve.") }
        return
    }
    items(steps, key = { "${it.from.id}-${it.to.id}" }) { step -> EvolutionRow(step, pokemon.id, onOpen) }
    if (detail == Load.Failed) {
        item(key = "failed") {
            Message("Couldn’t load how they evolve", "Check your internet connection.", "Try again", onRetry)
        }
    }
}

@Composable
private fun EvolutionRow(step: EvolutionStep, currentId: Int, onOpen: (Int) -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .widthIn(max = ContentWidth)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EvolutionMember(step.from, step.from.id == currentId, onOpen, Modifier.weight(1f))
        Column(Modifier.weight(0.9f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(AppIcons.Forward, "evolves into", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            step.methods.forEachIndexed { index, method ->
                Text(
                    if (index == 0) method else "or $method",
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        EvolutionMember(step.to, step.to.id == currentId, onOpen, Modifier.weight(1f))
    }
}

@Composable
private fun EvolutionMember(pokemon: Pokemon, current: Boolean, onOpen: (Int) -> Unit, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !current) { onOpen(pokemon.id) }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PokemonImage(pokemon, Modifier.size(92.dp))
        Text(
            pokemon.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (current) FontWeight.Black else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(pokemon.number, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// Moves

fun LazyListScope.movesTab(moves: MoveSet?) {
    if (moves == null) {
        item(key = "none") { Message("No moves listed", "PokeAPI has no move list for this form yet. Try its base form.") }
        return
    }
    item(key = "game") {
        Text(
            "Moves in ${moves.game}",
            Modifier.padding(bottom = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    moves.groups.forEach { (title, group) ->
        item(key = title) {
            Text(
                title,
                Modifier.padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 4.dp).widthIn(max = ContentWidth).fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        items(group) { move -> MoveRow(move, showLevel = title == "By level") }
    }
}

@Composable
private fun MoveRow(move: Move, showLevel: Boolean) {
    Column(Modifier.padding(horizontal = 20.dp).widthIn(max = ContentWidth).fillMaxWidth()) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showLevel) {
                Text(
                    if (move.level > 1) "${move.level}" else "–",
                    Modifier.width(36.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(move.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                val facts = listOfNotNull(
                    move.category,
                    move.power?.let { "$it power" },
                    move.accuracy?.let { "$it% hit" },
                    move.pp?.let { "$it PP" },
                )
                Text(
                    facts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            move.type?.let { TypeChip(it, small = true) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
