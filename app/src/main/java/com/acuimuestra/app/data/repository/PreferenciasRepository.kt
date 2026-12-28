package com.acuimuestra.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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

interface MemoriaTrabajador {
    suspend fun ultimoTrabajador(): String?
    suspend fun recordarTrabajador(nombre: String)
}

interface MemoriaUbicacion {
    suspend fun ultimaUbicacion(): Ubicacion?
    suspend fun recordarUbicacion(ubicacion: Ubicacion)
    suspend fun tallaCosecha(): Int? = null
    suspend fun recordarTallaCosecha(mm: Int) {}
}

class PreferenciasRepository(private val dataStore: DataStore<Preferences>) : MemoriaUbicacion, MemoriaTrabajador {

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

    override suspend fun tallaCosecha(): Int? = dataStore.data.first()[CLAVE_TALLA]

    override suspend fun recordarTallaCosecha(mm: Int) {
        dataStore.edit { it[CLAVE_TALLA] = mm }
    }

    override suspend fun ultimoTrabajador(): String? = dataStore.data.first()[CLAVE_TRABAJADOR]

    override suspend fun recordarTrabajador(nombre: String) {
        dataStore.edit { it[CLAVE_TRABAJADOR] = nombre }
    }

    companion object {
        internal val CLAVE_TRABAJADOR = stringPreferencesKey("trabajador_del_dia")
        internal val CLAVE_TALLA = intPreferencesKey("talla_cosecha_mm")
        internal val CLAVE_MODO_TEMA = stringPreferencesKey("modo_tema")
        internal val CLAVE_CENTRO = longPreferencesKey("ultimo_centro")
        internal val CLAVE_TREN = longPreferencesKey("ultimo_tren")
        internal val CLAVE_LINEA = longPreferencesKey("ultima_linea")
    }
}
