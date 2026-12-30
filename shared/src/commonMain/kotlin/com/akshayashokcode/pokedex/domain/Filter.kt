package com.akshayashokcode.pokedex.domain

enum class SortBy(val label: String) {
    Number("Number"),
    Name("Name"),
    Total("Total stats"),
    Hp("HP"),
    Attack("Attack"),
    Defense("Defense"),
    SpAttack("Sp. Atk"),
    SpDefense("Sp. Def"),
    Speed("Speed"),
    Height("Height"),
    Weight("Weight");

    /** The value to show on a card when sorting by it, or null when the card already shows it. */
    fun value(pokemon: Pokemon): String? = when (this) {
        Number, Name -> null
        Total -> "${pokemon.total} total"
        Hp -> "${pokemon.stat(Stat.Hp)} HP"
        Attack -> "${pokemon.stat(Stat.Attack)} Atk"
        Defense -> "${pokemon.stat(Stat.Defense)} Def"
        SpAttack -> "${pokemon.stat(Stat.SpAttack)} SpA"
        SpDefense -> "${pokemon.stat(Stat.SpDefense)} SpD"
        Speed -> "${pokemon.stat(Stat.Speed)} Spe"
        Height -> Units.metres(pokemon.height)
        Weight -> Units.kilograms(pokemon.weight)
    }
}

enum class Category(val label: String) {
    Legendary("Legendary"),
    Mythical("Mythical"),
    Baby("Baby"),
    Mega("Mega"),
    Gigantamax("Gigantamax"),
    Regional("Regional"),
}

data class Filter(
    val query: String = "",
    val generation: Int? = null,
    /** Pokémon must have all of these, so at most two make sense. */
    val types: Set<PokeType> = emptySet(),
    val category: Category? = null,
    val sort: SortBy = SortBy.Number,
    val showForms: Boolean = false,
) {
    /** How many choices the filter sheet holds, for the badge on its button. */
    val sheetCount: Int
        get() = types.size + listOf(category != null, sort != SortBy.Number, showForms).count { it }

    fun apply(pokedex: Pokedex): List<Pokemon> {
        val needle = fold(query)
        val formCategory = when (category) {
            Category.Mega -> FormKind.Mega
            Category.Gigantamax -> FormKind.Gigantamax
            Category.Regional -> FormKind.Regional
            else -> null
        }
        val matches = pokedex.all.filter { pokemon ->
            (showForms || formCategory != null || !pokemon.isForm) &&
                (formCategory == null || pokemon.kind == formCategory) &&
                (generation == null || pokemon.generation == generation) &&
                pokemon.types.containsAll(types) &&
                when (category) {
                    Category.Legendary -> pokemon.legendary
                    Category.Mythical -> pokemon.mythical
                    Category.Baby -> pokemon.baby
                    else -> true
                } &&
                matchesQuery(pokemon, needle)
        }
        // Every order falls back to dex order, with a species ahead of its forms.
        val byNumber = compareBy<Pokemon>({ it.speciesId }, { it.isForm }, { it.id })
        val order = when (sort) {
            SortBy.Number -> byNumber
            SortBy.Name -> compareBy<Pokemon> { fold(it.name) }.then(byNumber)
            SortBy.Total -> descending(byNumber) { it.total }
            SortBy.Hp -> descending(byNumber) { it.stat(Stat.Hp) }
            SortBy.Attack -> descending(byNumber) { it.stat(Stat.Attack) }
            SortBy.Defense -> descending(byNumber) { it.stat(Stat.Defense) }
            SortBy.SpAttack -> descending(byNumber) { it.stat(Stat.SpAttack) }
            SortBy.SpDefense -> descending(byNumber) { it.stat(Stat.SpDefense) }
            SortBy.Speed -> descending(byNumber) { it.stat(Stat.Speed) }
            SortBy.Height -> descending(byNumber) { it.height }
            SortBy.Weight -> descending(byNumber) { it.weight }
        }
        return matches.sortedWith(order)
    }

    private fun matchesQuery(pokemon: Pokemon, needle: String): Boolean {
        if (needle.isEmpty()) return true
        val number = needle.removePrefix("#")
        if (number.isNotEmpty() && number.all { it.isDigit() }) {
            return pokemon.speciesId.toString().startsWith(number.trimStart('0').ifEmpty { return false })
        }
        return fold(pokemon.name).contains(needle) ||
            fold(pokemon.speciesName).contains(needle) ||
            pokemon.slug.replace('-', ' ').contains(needle)
    }

    companion object {
        private fun descending(tie: Comparator<Pokemon>, value: (Pokemon) -> Int): Comparator<Pokemon> =
            compareByDescending(value).then(tie)

        /** Lets "flabebe" find Flabébé and "farfetchd" find Farfetch’d. */
        fun fold(text: String): String = buildString {
            text.trim().lowercase().forEach { char ->
                when (char) {
                    'é', 'è' -> append('e')
                    '’', '\'', '.', ':' -> Unit
                    '-' -> append(' ')
                    else -> append(char)
                }
            }
        }
    }
}

object Units {
    fun metres(decimetres: Int): String = "${tenths(decimetres)} m"

    fun kilograms(hectograms: Int): String = "${tenths(hectograms)} kg"

    fun feet(decimetres: Int): String {
        val inches = (decimetres * 3.93701 + 0.5).toInt()
        return "${inches / 12}′${(inches % 12).toString().padStart(2, '0')}″"
    }

    fun pounds(hectograms: Int): String = "${tenths((hectograms * 2.20462 + 0.5).toInt())} lb"

    private fun tenths(value: Int): String = "${value / 10}.${value % 10}"
}
