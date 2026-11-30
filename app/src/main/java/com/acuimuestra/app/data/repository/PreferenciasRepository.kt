package com.acuimuestra.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.acuimuestra.app.data.model.Ubicacion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ModoTema {
    SISTEMA, CLARO, OSCURO;

    fun siguiente(): ModoTema = entries[(ordinal + 1) % entries.size]
}

interface MemoriaUbicacion {
    suspend fun ultimaUbicacion(): Ubicacion?
    suspend fun recordarUbicacion(ubicacion: Ubicacion)
}

class PreferenciasRepository(private val dataStore: DataStore<Preferences>) : MemoriaUbicacion {

    val modoTema: Flow<ModoTema> = dataStore.data.map { preferencias ->
        preferencias[CLAVE_MODO_TEMA]
            ?.let { guardado -> ModoTema.entries.firstOrNull { it.name == guardado } }
            ?: ModoTema.SISTEMA
    }

    suspend fun guardarModoTema(modo: ModoTema) {
        dataStore.edit { it[CLAVE_MODO_TEMA] = modo.name }
    }

    override suspend fun ultimaUbicacion(): Ubicacion? {
        val p = dataStore.data.first()
        val centro = p[CLAVE_CENTRO] ?: return null
        val tren = p[CLAVE_TREN] ?: return null
        val linea = p[CLAVE_LINEA] ?: return null
        return Ubicacion(centro, tren, linea)
    }

    override suspend fun recordarUbicacion(ubicacion: Ubicacion) {
        dataStore.edit {
            it[CLAVE_CENTRO] = ubicacion.centroId
            it[CLAVE_TREN] = ubicacion.trenId
            it[CLAVE_LINEA] = ubicacion.lineaId
        }
    }

    companion object {
        internal val CLAVE_MODO_TEMA = stringPreferencesKey("modo_tema")
        internal val CLAVE_CENTRO = longPreferencesKey("ultimo_centro")
        internal val CLAVE_TREN = longPreferencesKey("ultimo_tren")
        internal val CLAVE_LINEA = longPreferencesKey("ultima_linea")
    }
}
