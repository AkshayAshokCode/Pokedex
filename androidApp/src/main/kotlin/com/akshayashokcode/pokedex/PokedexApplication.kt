package com.akshayashokcode.pokedex

import android.app.Application

class PokedexApplication : Application() {
    val container by lazy { createContainer(this) }
}
