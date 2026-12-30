package com.akshayashokcode.pokedex.domain

/** Turns PokeAPI slugs into readable names. */
object Names {
    private val games = mapOf(
        "red-green-japan" to "Red & Green",
        "blue-japan" to "Blue (Japan)",
        "red-blue" to "Red & Blue",
        "gold-silver" to "Gold & Silver",
        "ruby-sapphire" to "Ruby & Sapphire",
        "firered-leafgreen" to "FireRed & LeafGreen",
        "diamond-pearl" to "Diamond & Pearl",
        "heartgold-soulsilver" to "HeartGold & SoulSilver",
        "black-white" to "Black & White",
        "black-2-white-2" to "Black 2 & White 2",
        "x-y" to "X & Y",
        "omega-ruby-alpha-sapphire" to "Omega Ruby & Alpha Sapphire",
        "sun-moon" to "Sun & Moon",
        "ultra-sun-ultra-moon" to "Ultra Sun & Ultra Moon",
        "lets-go-pikachu-lets-go-eevee" to "Let’s Go",
        "sword-shield" to "Sword & Shield",
        "brilliant-diamond-shining-pearl" to "Brilliant Diamond & Shining Pearl",
        "legends-arceus" to "Legends: Arceus",
        "scarlet-violet" to "Scarlet & Violet",
        "legends-za" to "Legends: Z-A",
        "mega-dimension" to "Z-A: Mega Dimension",
        "firered" to "FireRed",
        "leafgreen" to "LeafGreen",
        "heartgold" to "HeartGold",
        "soulsilver" to "SoulSilver",
        "lets-go-pikachu" to "Let’s Go Pikachu",
        "lets-go-eevee" to "Let’s Go Eevee",
    )

    fun game(slug: String): String = games[slug] ?: pretty(slug)

    fun pretty(slug: String): String =
        slug.split('-').joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

    private val roman = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII")

    fun generation(number: Int): String = roman.getOrElse(number - 1) { number.toString() }

    /** PokeAPI keeps the games' own line breaks, soft hyphens and form feeds. */
    fun cleanText(text: String): String = text
        .replace("\u00AD\n", "")
        .replace("\u00AD", "")
        .replace(Regex("\\s+"), " ")
        .trim()
}
