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
            val ubicaciones = mutableListOf<Triple<Long, Long, Long>>()
            listOf("Centro Ficticio Norte", "Centro Ficticio Sur").forEach { nombreCentro ->
                val centroId = catalogo.insertarCentro(Centro(nombre = nombreCentro))
                (1..2).forEach { t ->
                    val trenId = catalogo.insertarTren(Tren(centroId = centroId, nombre = "Tren $t"))
                    (1..3).forEach { l ->
                        val lineaId = catalogo.insertarLinea(Linea(trenId = trenId, nombre = "Línea $l"))
                        ubicaciones += Triple(centroId, trenId, lineaId)
                    }
                }
            }

            val ahora = System.currentTimeMillis()
            val unDia = 86_400_000L
            listOf(
                EstadoRevision.PENDIENTE,
                EstadoRevision.OBSERVADO,
                EstadoRevision.VALIDADO,
                EstadoRevision.DESCARTADO
            ).forEachIndexed { i, estado ->
                val (centroId, trenId, lineaId) = ubicaciones[i * 3]
                db.muestraDao().insertar(
                    Muestra(
                        uuid = "semilla-${i + 1}",
                        centroId = centroId,
                        trenId = trenId,
                        lineaId = lineaId,
                        operadorId = 1,
                        fechaHora = ahora - i * unDia,
                        tramoCm = 20,
                        conteo = 150 + i * 12,
                        observaciones = "Muestra de prueba ${i + 1}",
                        estado = estado,
                        comentarioSupervisor = when (estado) {
                            EstadoRevision.OBSERVADO -> "Conteo dudoso, repetir el tramo"
                            EstadoRevision.DESCARTADO -> "Muestra duplicada por error de registro"
                            else -> null
                        },
                        revisadoPor = if (estado == EstadoRevision.PENDIENTE) null else "supervisor"

                    )
                )
            }
        }
    }
}