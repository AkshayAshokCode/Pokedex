package com.akshayashokcode.pokedex.domain

import kotlin.random.Random

/** The Pokémon of the day. The home-screen widgets repeat this sum, so change them together. */
object Daily {
    private const val SPECIES = 1025L

    /** Shares no factor with [SPECIES], so every Pokémon gets a day before any repeats. */
    private const val STEP = 577L

    fun speciesId(day: Long): Int = ((day * STEP).mod(SPECIES) + 1).toInt()
}

/** The rules of catching. */
object Catching {
    const val SHINY_ODDS = 20

    fun isShiny(random: Random = Random): Boolean = random.nextInt(SHINY_ODDS) == 0

    /** How often a plain hit catches it. Strong and legendary Pokémon are harder. */
    fun baseChance(pokemon: Pokemon): Float = when {
        pokemon.legendary || pokemon.mythical -> 0.25f
        pokemon.total >= 500 -> 0.4f
        pokemon.total >= 400 -> 0.55f
        else -> 0.7f
    }

    /** [ring] is how big the closing ring was at the hit, from 0 to 1. Smaller is better. */
    fun chance(pokemon: Pokemon, ring: Float): Float =
        (baseChance(pokemon) + 0.35f * (1f - ring.coerceIn(0f, 1f))).coerceAtMost(0.95f)

    fun praise(ring: Float): String = when {
        ring < 0.3f -> "Excellent!"
        ring < 0.55f -> "Great!"
        ring < 0.8f -> "Nice!"
        else -> "Hit!"
    }

    /** Any species, with legendary and mythical ones turning up a quarter as often. */
    fun wild(pokedex: Pokedex, random: Random = Random): Pokemon {
        while (true) {
            val pokemon = pokedex.species.random(random)
            if (!(pokemon.legendary || pokemon.mythical) || random.nextInt(4) == 0) return pokemon
        }
    }
}

data class Question(val answer: Pokemon, val options: List<Pokemon>)

/** Who's that Pokémon? */
object Quiz {
    fun question(pokedex: Pokedex, recent: List<Int> = emptyList(), random: Random = Random): Question {
        val answer = pokedex.species.filter { it.id !in recent }.ifEmpty { pokedex.species }.random(random)
        // Wrong answers look plausible: same type first, then same generation. Never the same family.
        val others = pokedex.species
            .filter { it.id != answer.id && (it.chainId == null || it.chainId != answer.chainId) }
            .shuffled(random)
            .sortedByDescending { other ->
                (if (other.types.any { it in answer.types }) 2 else 0) + (if (other.generation == answer.generation) 1 else 0)
            }
            .take(3)
        return Question(answer, (others + answer).shuffled(random))
    }
}
