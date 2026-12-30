package com.akshayashokcode.pokedex.domain

enum class Stat(val label: String, val short: String) {
    Hp("HP", "HP"),
    Attack("Attack", "ATK"),
    Defense("Defense", "DEF"),
    SpAttack("Sp. Atk", "SPA"),
    SpDefense("Sp. Def", "SPD"),
    Speed("Speed", "SPE"),
}

enum class FormKind(val label: String) {
    Base("Base"),
    Mega("Mega"),
    Gigantamax("Gigantamax"),
    Regional("Regional"),
    Other("Other"),
}

/** One Pokémon or one of its forms, with everything the grid needs. */
data class Pokemon(
    val id: Int,
    val speciesId: Int,
    val slug: String,
    val name: String,
    val speciesName: String,
    val genus: String,
    /** The generation this form first appeared in, which can be later than the species. */
    val generation: Int,
    val gameId: Int,
    val kind: FormKind,
    val legendary: Boolean,
    val mythical: Boolean,
    val baby: Boolean,
    val types: List<PokeType>,
    /** In [Stat] order. */
    val stats: List<Int>,
    /** Decimetres. */
    val height: Int,
    /** Hectograms. */
    val weight: Int,
    val evolvesFrom: Int?,
    val chainId: Int?,
) {
    val isForm: Boolean get() = kind != FormKind.Base
    val total: Int get() = stats.sum()
    val number: String get() = "#" + speciesId.toString().padStart(4, '0')
    val primaryType: PokeType get() = types.firstOrNull() ?: PokeType.Normal
    fun stat(stat: Stat): Int = stats.getOrElse(stat.ordinal) { 0 }
}

data class Game(val id: Int, val slug: String, val generation: Int) {
    val name: String get() = Names.game(slug)
}

/** The whole index in memory. About 1,350 rows, so searching and sorting it is instant. */
class Pokedex(val all: List<Pokemon>, val games: List<Game>) {
    val byId: Map<Int, Pokemon> = all.associateBy { it.id }
    val bySpecies: Map<Int, List<Pokemon>> = all.groupBy { it.speciesId }
    val species: List<Pokemon> = all.filter { !it.isForm }
    val generations: List<Int> = all.map { it.generation }.distinct().sorted()

    fun forms(speciesId: Int): List<Pokemon> = bySpecies[speciesId].orEmpty()

    /** What each game added, newest game first, with new species ahead of new forms. */
    fun additions(limit: Int): List<Additions> {
        val byGame = all.groupBy { it.gameId }
        return games
            // Not by ID alone: the Japanese Red/Green entry was added to PokeAPI late, so its ID is high.
            .sortedWith(compareByDescending<Game> { it.generation }.thenByDescending { it.id })
            .mapNotNull { game -> byGame[game.id]?.let { new -> Additions(game, new.sortedBy { it.isForm }) } }
            .take(limit)
    }

    /** The species in an evolution family, parents before children. */
    fun family(chainId: Int?): List<Pokemon> {
        if (chainId == null) return emptyList()
        val members = species.filter { it.chainId == chainId }
        val ids = members.map { it.speciesId }.toSet()
        val children = members.groupBy { it.evolvesFrom }
        val ordered = mutableListOf<Pokemon>()
        fun visit(pokemon: Pokemon) {
            ordered += pokemon
            children[pokemon.speciesId]?.forEach(::visit)
        }
        members.filter { it.evolvesFrom !in ids }.forEach(::visit)
        return ordered
    }
}

data class Additions(val game: Game, val pokemon: List<Pokemon>) {
    val newSpecies: Int get() = pokemon.count { !it.isForm }
    val newForms: Int get() = pokemon.size - newSpecies
}

/** Everything about a species beyond the index, covering all of its forms. */
data class SpeciesDetail(
    val captureRate: Int?,
    val happiness: Int?,
    /** Eighths that are female, or null when genderless. */
    val femaleEighths: Int?,
    val hatchCycles: Int?,
    val growth: String?,
    val habitat: String?,
    val eggGroups: List<String>,
    val entries: List<DexEntry>,
    val evolutions: Map<Int, List<EvolutionMethod>>,
    val forms: Map<Int, FormDetail>,
)

data class DexEntry(val text: String, val versions: List<String>)

data class FormDetail(val baseExp: Int?, val effort: List<Int>, val abilities: List<Ability>)

data class Ability(val name: String, val hidden: Boolean, val description: String)

data class EvolutionMethod(val description: String, val fromForm: String?, val toForm: String?)

data class MoveSet(val game: String, val groups: List<Pair<String, List<Move>>>)

data class Move(
    val name: String,
    val level: Int,
    val type: PokeType?,
    val category: String,
    val power: Int?,
    val accuracy: Int?,
    val pp: Int?,
)
