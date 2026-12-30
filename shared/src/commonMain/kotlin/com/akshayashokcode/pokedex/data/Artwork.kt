package com.akshayashokcode.pokedex.data

enum class Artwork(val label: String, private val path: String) {
    Official("Official art", "other/official-artwork"),
    OfficialShiny("Shiny art", "other/official-artwork/shiny"),
    Home("3D render", "other/home"),
    HomeShiny("3D shiny", "other/home/shiny");

    /** This exact picture: GitHub first, then the same file on a CDN in case GitHub is limiting requests. */
    fun urls(id: Int): List<String> = listOf("$GITHUB/$path/$id.png", "$CDN/$path/$id.png")

    /** This picture, or the next best one. A few forms have no official or no shiny art. */
    fun urlsWithFallback(id: Int): List<String> = when (this) {
        Official -> urls(id) + Home.urls(id).first() + "$GITHUB/$id.png"
        OfficialShiny -> urls(id) + HomeShiny.urls(id).first() + "$GITHUB/shiny/$id.png" + Official.urls(id)
        Home -> urls(id) + Official.urls(id)
        HomeShiny -> urls(id) + OfficialShiny.urls(id)
    }

    private companion object {
        const val GITHUB = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon"
        const val CDN = "https://cdn.jsdelivr.net/gh/PokeAPI/sprites@master/sprites/pokemon"
    }
}
