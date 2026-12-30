package com.akshayashokcode.pokedex.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Small choices and scores that outlive the app. */
class Settings(private val dao: PokedexDao, private val scope: CoroutineScope) {
    private val all = dao.settings().map { rows -> rows.associate { it.key to it.value } }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val muted: StateFlow<Boolean> = flag("muted")
    val retroCries: StateFlow<Boolean> = flag("retro_cries")
    val bestSilhouette: StateFlow<Int> = number(BEST_SILHOUETTE)
    val bestCry: StateFlow<Int> = number(BEST_CRY)

    fun setMuted(value: Boolean) = save("muted", if (value) 1 else 0)
    fun setRetroCries(value: Boolean) = save("retro_cries", if (value) 1 else 0)
    fun best(cryOnly: Boolean): StateFlow<Int> = if (cryOnly) bestCry else bestSilhouette
    fun setBest(cryOnly: Boolean, value: Int) = save(if (cryOnly) BEST_CRY else BEST_SILHOUETTE, value)

    private fun flag(key: String) = all.map { it[key] == 1 }.stateIn(scope, SharingStarted.Eagerly, false)
    private fun number(key: String) = all.map { it[key] ?: 0 }.stateIn(scope, SharingStarted.Eagerly, 0)
    private fun save(key: String, value: Int) {
        scope.launch { dao.saveSetting(SettingEntity(key, value)) }
    }

    private companion object {
        const val BEST_SILHOUETTE = "best_silhouette"
        const val BEST_CRY = "best_cry"
    }
}
