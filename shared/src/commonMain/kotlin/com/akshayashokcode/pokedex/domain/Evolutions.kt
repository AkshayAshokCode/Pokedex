package com.akshayashokcode.pokedex.domain

data class EvolutionStep(val from: Pokemon, val to: Pokemon, val methods: List<String>)

object Evolutions {
    /** One step per arrow in the family. Regional forms with their own evolution get their own arrow. */
    fun steps(pokedex: Pokedex, chainId: Int?, detail: SpeciesDetail?): List<EvolutionStep> =
        pokedex.family(chainId).flatMap { child ->
            val parent = pokedex.forms(child.evolvesFrom ?: return@flatMap emptyList()).firstOrNull { !it.isForm }
                ?: return@flatMap emptyList()
            val methods = detail?.evolutions?.get(child.speciesId).orEmpty()
            if (methods.isEmpty()) return@flatMap listOf(EvolutionStep(parent, child, emptyList()))
            methods
                .groupBy { method -> form(pokedex, parent, method.fromForm) to form(pokedex, child, method.toForm) }
                .map { (ends, group) -> EvolutionStep(ends.first, ends.second, group.map { it.description }.distinct()) }
        }

    private fun form(pokedex: Pokedex, base: Pokemon, form: String?): Pokemon {
        if (form == null) return base
        val forms = pokedex.forms(base.speciesId)
        return forms.firstOrNull { it.slug.endsWith("-$form") }
            ?: forms.firstOrNull { "-$form-" in it.slug }
            ?: base
    }
}

object Level100 {
    /** From no training and a bad nature to full training and a good one, by the Gen 3+ formula. */
    fun range(stat: Stat, base: Int): IntRange {
        if (stat == Stat.Hp) {
            // Shedinja: always 1 HP.
            return if (base == 1) 1..1 else (2 * base + 110)..(2 * base + 204)
        }
        return (2 * base + 5) * 9 / 10..(2 * base + 99) * 11 / 10
    }
}
