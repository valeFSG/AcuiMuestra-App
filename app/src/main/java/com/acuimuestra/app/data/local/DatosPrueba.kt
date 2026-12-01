package com.acuimuestra.app.data.local

import androidx.room.withTransaction
import com.acuimuestra.app.data.model.*

object DatosPrueba {

    private val CENTROS = listOf("Centro Ficticio Norte", "Centro Ficticio Sur", "Centro Ficticio Estero")
    private const val TRENES_POR_CENTRO = 8
    private const val LINEAS_POR_TREN = 20

    suspend fun asegurarCatalogo(db: AcuiMuestraDatabase) {
        val catalogo = db.catalogoDao()
        if (catalogo.contarLineas() >= CENTROS.size * TRENES_POR_CENTRO * LINEAS_POR_TREN) return
        db.withTransaction {
            CENTROS.forEach { nombreCentro ->
                val centroId = catalogo.idCentro(nombreCentro) ?: catalogo.insertarCentro(Centro(nombre = nombreCentro))
                (1..TRENES_POR_CENTRO).forEach { t ->
                    val nombreTren = "Tren $t"
                    val trenId = catalogo.idTren(centroId, nombreTren)
                        ?: catalogo.insertarTren(Tren(centroId = centroId, nombre = nombreTren))
                    (1..LINEAS_POR_TREN).forEach { l ->
                        val nombreLinea = "Línea $l"
                        if (catalogo.idLinea(trenId, nombreLinea) == null) {
                            catalogo.insertarLinea(Linea(trenId = trenId, nombre = nombreLinea))
                        }
                    }
                }
            }
        }
    }

    suspend fun cargarSiVacia(db: AcuiMuestraDatabase) {
        if (db.usuarioDao().contar() > 0) return
        db.withTransaction {
            db.usuarioDao().insertarTodos(
                listOf(
                    Usuario(id = 1, usuario = "operador", clave = "1234", nombreVisible = "Camila Rojas", rol = Rol.OPERADOR),
                    Usuario(id = 2, usuario = "supervisor", clave = "1234", nombreVisible = "Andrea Soto", rol = Rol.SUPERVISOR),
                    Usuario(id = 3, usuario = "analista", clave = "1234", nombreVisible = "Felipe Vargas", rol = Rol.ANALISTA),
                    Usuario(id = 4, usuario = "operador2", clave = "1234", nombreVisible = "Diego Muñoz", rol = Rol.OPERADOR)
                )
            )

            val catalogo = db.catalogoDao()
            listOf("Centro Ficticio Norte", "Centro Ficticio Sur").forEach { nombreCentro ->
                val centroId = catalogo.insertarCentro(Centro(nombre = nombreCentro))
                (1..2).forEach { t ->
                    val trenId = catalogo.insertarTren(Tren(centroId = centroId, nombre = "Tren $t"))
                    (1..3).forEach { l ->
                        catalogo.insertarLinea(Linea(trenId = trenId, nombre = "Línea $l"))
                    }
                }
            }
        }
    }
}