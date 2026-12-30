package com.akshayashokcode.pokedex.domain

import kotlin.math.floor
import kotlin.math.sqrt

/** How a Pokémon works in Pokémon GO, from community data. */
data class GoPokemon(
    val attack: Int,
    val defense: Int,
    val stamina: Int,
    val types: List<PokeType>,
    val fast: List<GoMove>,
    val charged: List<GoMove>,
) {
    fun maxCp(level: GoLevel): Int = floor(
        (attack + 15) * sqrt(defense + 15.0) * sqrt(stamina + 15.0) * level.multiplier * level.multiplier / 10,
    ).toInt().coerceAtLeast(10)

    /** Move pairs by damage per second in raids, best first. Ignores the opponent. */
    fun bestMoves(limit: Int = 3): List<GoPair> = fast
        .flatMap { quick -> charged.map { GoPair(quick, it, damage(quick, it)) } }
        .sortedByDescending { it.damagePerSecond }
        .take(limit)

    private fun damage(quick: GoMove, big: GoMove): Double {
        if (quick.energy <= 0 || big.energy == 0) return 0.0
        // How many quick moves it takes to charge the big one.
        val hits = -big.energy.toDouble() / quick.energy
        return (hits * power(quick) + power(big)) / (hits * quick.seconds + big.seconds)
    }

    /** Moves of the Pokémon's own type do 20% more. */
    private fun power(move: GoMove) = move.power * if (move.type in types) 1.2 else 1.0
}

enum class GoLevel(val label: String, val multiplier: Double) {
    Research("Level 15", 0.51739395),
    Raid("Level 20", 0.5974),
    Forty("Level 40", 0.7903),
    Fifty("Level 50", 0.84029999),
}

data class GoMove(
    val name: String,
    val type: PokeType?,
    val power: Int,
    /** Gained by quick moves, spent (negative) by charged ones. */
    val energy: Int,
    val seconds: Double,
    /** Needs an Elite TM or a special event. */
    val elite: Boolean,
)

data class GoPair(val fast: GoMove, val charged: GoMove, val damagePerSecond: Double)

/** Which species have had a shiny released, and how old that list is. */
data class GoShinies(val species: Set<Int>, val asOf: String?)
