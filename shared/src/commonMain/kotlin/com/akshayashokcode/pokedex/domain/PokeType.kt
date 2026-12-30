package com.akshayashokcode.pokedex.domain

enum class PokeType {
    Normal, Fire, Water, Electric, Grass, Ice, Fighting, Poison, Ground,
    Flying, Psychic, Bug, Rock, Ghost, Dragon, Dark, Steel, Fairy;

    val slug: String get() = name.lowercase()

    companion object {
        /** Null for types that aren't part of the normal chart, such as "stellar". */
        fun from(slug: String): PokeType? = entries.firstOrNull { it.slug == slug }
    }
}

/** The Gen 6+ type chart. */
object TypeChart {
    private class Attack(
        val strong: Set<PokeType>,
        val weak: Set<PokeType>,
        val none: Set<PokeType> = emptySet(),
    )

    private val chart: Map<PokeType, Attack> =
        mapOf(
            PokeType.Normal to Attack(setOf(), setOf(PokeType.Rock, PokeType.Steel), setOf(PokeType.Ghost)),
            PokeType.Fire to Attack(
                setOf(PokeType.Grass, PokeType.Ice, PokeType.Bug, PokeType.Steel),
                setOf(PokeType.Fire, PokeType.Water, PokeType.Rock, PokeType.Dragon),
            ),
            PokeType.Water to Attack(
                setOf(PokeType.Fire, PokeType.Ground, PokeType.Rock),
                setOf(PokeType.Water, PokeType.Grass, PokeType.Dragon),
            ),
            PokeType.Electric to Attack(
                setOf(PokeType.Water, PokeType.Flying),
                setOf(PokeType.Electric, PokeType.Grass, PokeType.Dragon),
                setOf(PokeType.Ground),
            ),
            PokeType.Grass to Attack(
                setOf(PokeType.Water, PokeType.Ground, PokeType.Rock),
                setOf(
                    PokeType.Fire, PokeType.Grass, PokeType.Poison, PokeType.Flying,
                    PokeType.Bug, PokeType.Dragon, PokeType.Steel,
                ),
            ),
            PokeType.Ice to Attack(
                setOf(PokeType.Grass, PokeType.Ground, PokeType.Flying, PokeType.Dragon),
                setOf(PokeType.Fire, PokeType.Water, PokeType.Ice, PokeType.Steel),
            ),
            PokeType.Fighting to Attack(
                setOf(PokeType.Normal, PokeType.Ice, PokeType.Rock, PokeType.Dark, PokeType.Steel),
                setOf(PokeType.Poison, PokeType.Flying, PokeType.Psychic, PokeType.Bug, PokeType.Fairy),
                setOf(PokeType.Ghost),
            ),
            PokeType.Poison to Attack(
                setOf(PokeType.Grass, PokeType.Fairy),
                setOf(PokeType.Poison, PokeType.Ground, PokeType.Rock, PokeType.Ghost),
                setOf(PokeType.Steel),
            ),
            PokeType.Ground to Attack(
                setOf(PokeType.Fire, PokeType.Electric, PokeType.Poison, PokeType.Rock, PokeType.Steel),
                setOf(PokeType.Grass, PokeType.Bug),
                setOf(PokeType.Flying),
            ),
            PokeType.Flying to Attack(
                setOf(PokeType.Grass, PokeType.Fighting, PokeType.Bug),
                setOf(PokeType.Electric, PokeType.Rock, PokeType.Steel),
            ),
            PokeType.Psychic to Attack(
                setOf(PokeType.Fighting, PokeType.Poison),
                setOf(PokeType.Psychic, PokeType.Steel),
                setOf(PokeType.Dark),
            ),
            PokeType.Bug to Attack(
                setOf(PokeType.Grass, PokeType.Psychic, PokeType.Dark),
                setOf(
                    PokeType.Fire, PokeType.Fighting, PokeType.Poison, PokeType.Flying,
                    PokeType.Ghost, PokeType.Steel, PokeType.Fairy,
                ),
            ),
            PokeType.Rock to Attack(
                setOf(PokeType.Fire, PokeType.Ice, PokeType.Flying, PokeType.Bug),
                setOf(PokeType.Fighting, PokeType.Ground, PokeType.Steel),
            ),
            PokeType.Ghost to Attack(
                setOf(PokeType.Psychic, PokeType.Ghost),
                setOf(PokeType.Dark),
                setOf(PokeType.Normal),
            ),
            PokeType.Dragon to Attack(
                setOf(PokeType.Dragon),
                setOf(PokeType.Steel),
                setOf(PokeType.Fairy),
            ),
            PokeType.Dark to Attack(
                setOf(PokeType.Psychic, PokeType.Ghost),
                setOf(PokeType.Fighting, PokeType.Dark, PokeType.Fairy),
            ),
            PokeType.Steel to Attack(
                setOf(PokeType.Ice, PokeType.Rock, PokeType.Fairy),
                setOf(PokeType.Fire, PokeType.Water, PokeType.Electric, PokeType.Steel),
            ),
            PokeType.Fairy to Attack(
                setOf(PokeType.Fighting, PokeType.Dragon, PokeType.Dark),
                setOf(PokeType.Fire, PokeType.Poison, PokeType.Steel),
            ),
        )

    fun multiplier(attacker: PokeType, defenders: List<PokeType>): Double {
        val attack = chart.getValue(attacker)
        return defenders.fold(1.0) { total, defender ->
            total * when (defender) {
                in attack.none -> 0.0
                in attack.strong -> 2.0
                in attack.weak -> 0.5
                else -> 1.0
            }
        }
    }

    /** Damage taken from every attacking type, grouped by multiplier, worst first. Neutral hits are left out. */
    fun matchups(defenders: List<PokeType>): List<Pair<Double, List<PokeType>>> =
        PokeType.entries
            .groupBy { multiplier(it, defenders) }
            .filterKeys { it != 1.0 }
            .toList()
            .sortedByDescending { it.first }
}
