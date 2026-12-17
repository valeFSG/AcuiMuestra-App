package com.acuimuestra.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Linea
import com.acuimuestra.app.data.model.Tren
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogoDao {
    @Query("SELECT * FROM centros ORDER BY nombre")
    fun centros(): Flow<List<Centro>>

    @Query("SELECT * FROM trenes WHERE centroId = :centroId ORDER BY LENGTH(nombre), nombre")
    fun trenesDeCentro(centroId: Long): Flow<List<Tren>>

    @Query("SELECT * FROM lineas WHERE trenId = :trenId ORDER BY LENGTH(nombre), nombre")
    fun lineasDeTren(trenId: Long): Flow<List<Linea>>

    @Query("SELECT COUNT(*) FROM centros")
    suspend fun contarCentros(): Int

    @Query("SELECT COUNT(*) FROM lineas")
    suspend fun contarLineas(): Int

    @Query("SELECT id FROM centros WHERE LOWER(nombre) = LOWER(:nombre) LIMIT 1")
    suspend fun idCentro(nombre: String): Long?

    @Query("SELECT id FROM trenes WHERE centroId = :centroId AND LOWER(nombre) = LOWER(:nombre) LIMIT 1")
    suspend fun idTren(centroId: Long, nombre: String): Long?

    @Query("SELECT id FROM lineas WHERE trenId = :trenId AND LOWER(nombre) = LOWER(:nombre) LIMIT 1")
    suspend fun idLinea(trenId: Long, nombre: String): Long?

    @Query("SELECT nombre FROM centros WHERE id = :id")
    suspend fun nombreCentro(id: Long): String?

    @Query("SELECT nombre FROM trenes WHERE id = :id")
    suspend fun nombreTren(id: Long): String?

    @Query("SELECT nombre FROM lineas WHERE id = :id")
    suspend fun nombreLinea(id: Long): String?

    @Insert suspend fun insertarCentro(centro: Centro): Long
    @Insert suspend fun insertarTren(tren: Tren): Long
    @Insert suspend fun insertarLinea(linea: Linea): Long
}