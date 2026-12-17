package com.acuimuestra.app.data.repository

import com.acuimuestra.app.data.local.CatalogoDao
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Linea
import com.acuimuestra.app.data.model.Tren
import com.acuimuestra.app.data.model.Ubicacion
import kotlinx.coroutines.flow.Flow

class CatalogoRepository(private val dao: CatalogoDao) {
    fun centros(): Flow<List<Centro>> = dao.centros()
    fun trenes(centroId: Long): Flow<List<Tren>> = dao.trenesDeCentro(centroId)
    fun lineas(trenId: Long): Flow<List<Linea>> = dao.lineasDeTren(trenId)

    suspend fun resolver(centroId: Long, tren: String, linea: String): Ubicacion {
        val nombreTren = limpiar(tren)
        val nombreLinea = limpiar(linea)
        require(nombreTren.isNotEmpty() && nombreLinea.isNotEmpty())
        val trenId = dao.idTren(centroId, nombreTren) ?: dao.insertarTren(Tren(centroId = centroId, nombre = nombreTren))
        val lineaId = dao.idLinea(trenId, nombreLinea) ?: dao.insertarLinea(Linea(trenId = trenId, nombre = nombreLinea))
        return Ubicacion(centroId, trenId, lineaId)
    }

    suspend fun idCentro(nombre: String): Long {
        val limpio = limpiar(nombre)
        require(limpio.isNotEmpty())
        return dao.idCentro(limpio) ?: dao.insertarCentro(Centro(nombre = limpio))
    }

    suspend fun nombreCentro(id: Long): String? = dao.nombreCentro(id)

    suspend fun nombres(trenId: Long, lineaId: Long): Pair<String, String>? {
        val tren = dao.nombreTren(trenId) ?: return null
        val linea = dao.nombreLinea(lineaId) ?: return null
        return tren to linea
    }

    companion object {
        fun limpiar(nombre: String): String = nombre.trim().replace(Regex("\\s+"), " ")
    }
}
