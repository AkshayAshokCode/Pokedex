package com.akshayashokcode.pokedex.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akshayashokcode.pokedex.data.Load
import com.akshayashokcode.pokedex.domain.GoLevel
import com.akshayashokcode.pokedex.domain.GoMove
import com.akshayashokcode.pokedex.domain.GoPokemon
import com.akshayashokcode.pokedex.domain.GoShinies
import com.akshayashokcode.pokedex.domain.Pokemon
import kotlin.math.roundToInt

fun LazyListScope.goTab(pokemon: Pokemon, go: GoPokemon?, shinies: Load<GoShinies>) {
    if (go == null) {
        item(key = "go-none") { Message("Not in Pokémon GO’s data", "This Pokémon or form isn’t in the data yet.") }
        return
    }
    item(key = "go-cp") {
        Section("Max CP") {
            GoLevel.entries.asReversed().forEach { level ->
                val use = when (level) {
                    GoLevel.Raid -> " (raid catch)"
                    GoLevel.Research -> " (research reward)"
                    else -> ""
                }
                Fact(level.label + use, go.maxCp(level).toString())
            }
        }
    }
    item(key = "go-stats") {
        Section("GO stats") {
            Fact("Attack", go.attack.toString())
            Fact("Defense", go.defense.toString())
            Fact("Stamina", go.stamina.toString())
        }
    }
    val best = go.bestMoves()
    if (best.isNotEmpty()) {
        item(key = "go-best") {
            Section("Best moves in raids") {
                best.forEachIndexed { index, pair ->
                    Fact(
                        "${index + 1}. ${pair.fast.label} + ${pair.charged.label}",
                        "${(pair.damagePerSecond * 10).roundToInt() / 10.0}/s",
                    )
                }
                Note("Estimated damage per second, before the opponent’s defence and type. * needs an Elite TM or an event.")
            }
        }
        item(key = "go-fast") { Section("Fast moves") { go.fast.forEach { MoveRow(it) } } }
        item(key = "go-charged") { Section("Charged moves") { go.charged.forEach { MoveRow(it) } } }
    }
    item(key = "go-shiny") {
        Section("Shiny") {
            when (shinies) {
                Load.Loading -> Text("Checking…")
                Load.Failed -> Text("Couldn’t load the shiny list.")
                is Load.Ready -> {
                    val released = pokemon.speciesId in shinies.value.species
                    Text(
                        if (released) "Released in Pokémon GO" else "Not released yet, going by this list",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val asOf = shinies.value.asOf?.let { "List last updated $it. " }.orEmpty()
                    Note(asOf + "It covers the species, not each form.")
                }
            }
        }
    }
    item(key = "go-source") {
        Note("Unofficial data from pokemon-go-api and pogoapi.net.", Modifier.padding(horizontal = 32.dp, vertical = 8.dp))
    }
}

private val GoMove.label get() = if (elite) "$name*" else name

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.padding(top = 6.dp),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun MoveRow(move: GoMove) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(move.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "${move.power} power",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        move.type?.let { TypeChip(it, small = true) }
    }
}
