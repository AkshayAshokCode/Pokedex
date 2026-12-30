package com.akshayashokcode.pokedex.data

import com.akshayashokcode.pokedex.domain.Ability
import com.akshayashokcode.pokedex.domain.DexEntry
import com.akshayashokcode.pokedex.domain.EvolutionMethod
import com.akshayashokcode.pokedex.domain.FormDetail
import com.akshayashokcode.pokedex.domain.FormKind
import com.akshayashokcode.pokedex.domain.Game
import com.akshayashokcode.pokedex.domain.Move
import com.akshayashokcode.pokedex.domain.MoveSet
import com.akshayashokcode.pokedex.domain.Names
import com.akshayashokcode.pokedex.domain.PokeType
import com.akshayashokcode.pokedex.domain.Pokemon
import com.akshayashokcode.pokedex.domain.SpeciesDetail

private val regions = setOf("alola", "galar", "hisui", "paldea")

private fun formKind(pokemon: IndexPokemonDto): FormKind {
    val parts = pokemon.slug.split('-')
    return when {
        pokemon.main -> FormKind.Base
        pokemon.forms.firstOrNull()?.mega == true || "mega" in parts || "primal" in parts -> FormKind.Mega
        "gmax" in parts || "eternamax" in parts -> FormKind.Gigantamax
        // Not Pikachu's Alola Cap, which is a hat rather than a regional form.
        parts.any { it in regions } && "cap" !in parts -> FormKind.Regional
        else -> FormKind.Other
    }
}

/** Koraidon's and Miraidon's ride modes: same stats and types, no artwork, no name of their own. */
private fun isRideMode(species: IndexSpeciesDto, pokemon: IndexPokemonDto): Boolean =
    !pokemon.main && species.slug in setOf("koraidon", "miraidon")

fun IndexDto.toEntities(): List<PokemonEntity> = species.flatMap { species ->
    val speciesName = species.names.firstOrNull()?.name ?: Names.pretty(species.slug)
    species.pokemon.filterNot { isRideMode(species, it) }.map { pokemon ->
        val form = pokemon.forms.firstOrNull()
        val game = games.firstOrNull { it.id == form?.game }
        PokemonEntity(
            id = pokemon.id,
            speciesId = species.id,
            slug = pokemon.slug,
            name = if (pokemon.main) {
                speciesName
            } else {
                form?.names?.firstOrNull()?.full?.ifBlank { null } ?: Names.pretty(pokemon.slug)
            },
            speciesName = speciesName,
            genus = species.names.firstOrNull()?.genus.orEmpty(),
            generation = if (pokemon.main) species.gen else game?.gen ?: species.gen,
            gameId = game?.id ?: 0,
            kind = formKind(pokemon).name,
            legendary = species.legendary,
            mythical = species.mythical,
            baby = species.baby,
            types = pokemon.types.joinToString(",") { it.type.name },
            stats = pokemon.stats.joinToString(",") { it.v.toString() },
            height = pokemon.height ?: 0,
            weight = pokemon.weight ?: 0,
            evolvesFrom = species.from,
            chainId = species.chain,
        )
    }
}

fun GameDto.toEntity() = GameEntity(id, slug, gen)
fun GameEntity.toDomain() = Game(id, slug, generation)

fun PokemonEntity.toDomain() = Pokemon(
    id = id,
    speciesId = speciesId,
    slug = slug,
    name = name,
    speciesName = speciesName,
    genus = genus,
    generation = generation,
    gameId = gameId,
    kind = FormKind.valueOf(kind),
    legendary = legendary,
    mythical = mythical,
    baby = baby,
    types = types.split(',').mapNotNull { PokeType.from(it) },
    stats = stats.split(',').mapNotNull { it.toIntOrNull() },
    height = height,
    weight = weight,
    evolvesFrom = evolvesFrom,
    chainId = chainId,
)

fun SpeciesDto.toDomain() = SpeciesDetail(
    captureRate = captureRate,
    happiness = happiness,
    femaleEighths = genderRate?.takeIf { it >= 0 },
    hatchCycles = hatchCounter,
    growth = growth?.name?.let(::growthName),
    habitat = habitat?.name?.let(Names::pretty),
    eggGroups = eggGroups.map { eggGroupName(it.group.name) },
    entries = entries
        .groupBy({ Names.cleanText(it.text) }, { Names.game(it.version.name) })
        .map { (text, versions) -> DexEntry(text, versions) },
    evolutions = chain?.species.orEmpty().associate { species ->
        // PokeAPI lists every game's method. The main ones are how it works today.
        val current = species.evolutions.filter { it.main }.ifEmpty { species.evolutions }
        species.id to current.map { it.toMethod() }.distinct()
    },
    forms = pokemon.associate { it.id to it.toDomain() },
)

private fun FormDetailDto.toDomain() = FormDetail(
    baseExp = baseExp,
    effort = effort.map { it.v },
    abilities = abilities.mapNotNull { slot ->
        val ability = slot.ability ?: return@mapNotNull null
        Ability(
            name = ability.names.firstOrNull()?.name ?: Names.pretty(ability.slug),
            hidden = slot.hidden,
            // Newer abilities have only the in-game text so far.
            description = Names.cleanText(
                ability.effects.firstOrNull()?.text ?: ability.flavors.firstOrNull()?.text ?: "",
            ),
        )
    }.distinctBy { it.name },
)

private fun growthName(slug: String) = when (slug) {
    "medium" -> "Medium fast"
    "slow-then-very-fast" -> "Erratic"
    "fast-then-very-slow" -> "Fluctuating"
    else -> slug.replace('-', ' ').replaceFirstChar { it.uppercase() }
}

/** PokeAPI uses the Gen 2 internal names for a few egg groups. */
private fun eggGroupName(slug: String) = when (slug) {
    "plant" -> "Grass"
    "ground" -> "Field"
    "humanshape" -> "Human-Like"
    "indeterminate" -> "Amorphous"
    "no-eggs" -> "Undiscovered"
    "water1" -> "Water 1"
    "water2" -> "Water 2"
    "water3" -> "Water 3"
    else -> Names.pretty(slug)
}

fun EvolutionDto.toMethod() = EvolutionMethod(
    description = describe(),
    fromForm = fromForm?.name?.ifBlank { null },
    toForm = toForm?.name?.ifBlank { null },
)

private fun EvolutionDto.describe(): String {
    val main = when (trigger?.name) {
        "level-up" -> minLevel?.let { "Level $it" } ?: "Level up"
        "use-item" -> "Use ${item?.name?.let(Names::pretty) ?: "an item"}"
        "trade" -> tradeSpecies?.let { "Trade for ${Names.pretty(it.name)}" } ?: "Trade"
        "shed" -> "Level 20 with a free party slot and a spare Poké Ball"
        "spin" -> "Spin while it holds a Sweet"
        "tower-of-darkness" -> "Train in the Tower of Darkness"
        "tower-of-waters" -> "Train in the Tower of Waters"
        "three-critical-hits" -> "Land 3 critical hits in one battle"
        "take-damage" -> "Take ${minDamage ?: 49}+ damage without fainting"
        "recoil-damage" -> "Take ${minDamage ?: 294}+ recoil damage without fainting"
        "use-move", "agile-style-move", "strong-style-move" ->
            "Use ${usedMove?.name?.let(Names::pretty) ?: "a move"} ${minMoveCount ?: 20} times"
        "three-defeated-bisharp" -> "Defeat 3 Bisharp that hold a Leader’s Crest"
        "gimmighoul-coins" -> "Collect 999 Gimmighoul Coins"
        "meltan-candies" -> "400 Meltan Candy in Pokémon GO"
        null, "unclassified" -> "Special conditions"
        else -> Names.pretty(trigger.name)
    }
    val extras = buildList {
        if (trigger?.name != "level-up") minLevel?.let { add("from level $it") }
        heldItem?.let { add("holding ${Names.pretty(it.name)}") }
        if (minHappiness != null) add("with high friendship")
        if (minAffection != null) add("with high affection")
        if (minBeauty != null) add("with high Beauty")
        minSteps?.let { add("after $it steps in Let’s Go mode") }
        knownMove?.let { add("knowing ${Names.pretty(it.name)}") }
        moveType?.let { add("knowing a ${Names.pretty(it.name)} move") }
        partySpecies?.let { add("with ${Names.pretty(it.name)} in the party") }
        partyType?.let { add("with a ${Names.pretty(it.name)} type in the party") }
        when (physical) {
            1 -> add("if Attack is above Defense")
            0 -> add("if Attack equals Defense")
            -1 -> add("if Attack is below Defense")
        }
        gender?.let { add("if ${it.name}") }
        when (val at = time?.ifBlank { null }) {
            null -> Unit
            "day" -> add("during the day")
            "night" -> add("at night")
            "full-moon" -> add("under a full moon")
            else -> add("at $at")
        }
        if (rain == true) add("while it rains")
        if (upsideDown == true) add("with the console upside down")
        if (multiplayer == true) add("in the Union Circle")
        location?.let { add("at ${Names.pretty(it.name)}") }
        region?.let { add("in ${Names.pretty(it.name)}") }
    }
    return (listOf(main) + extras).joinToString(" ")
}

private val methodOrder = listOf("level-up", "machine", "egg", "tutor", "reminder")

fun GameMovesDto.toDomain() = MoveSet(
    game = Names.game(slug),
    groups = moves
        .filter { it.move != null }
        .groupBy { it.method?.name ?: "other" }
        .toList()
        .sortedBy { (method, _) -> methodOrder.indexOf(method).let { if (it < 0) methodOrder.size else it } }
        .map { (method, slots) ->
            val title = when (method) {
                "level-up" -> "By level"
                "machine" -> "By TM"
                "egg" -> "Egg moves"
                "tutor" -> "Move tutor"
                "reminder" -> "Move reminder"
                else -> Names.pretty(method)
            }
            title to slots.map { it.toDomain() }.distinct()
        },
)

private fun MoveSlotDto.toDomain(): Move {
    val move = move!!
    return Move(
        name = move.names.firstOrNull()?.name ?: Names.pretty(move.slug),
        level = level,
        type = move.type?.name?.let { PokeType.from(it) },
        category = move.category?.name?.let(Names::pretty).orEmpty(),
        power = move.power,
        accuracy = move.accuracy,
        pp = move.pp,
    )
}
