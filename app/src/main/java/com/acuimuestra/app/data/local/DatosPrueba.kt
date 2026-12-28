package com.acuimuestra.app.data.local

import androidx.room.withTransaction
import com.acuimuestra.app.data.model.*

object DatosPrueba {

    suspend fun cargarSiVacia(db: AcuiMuestraDatabase) {
        if (db.usuarioDao().contar() > 0) return
        db.withTransaction {
            db.usuarioDao().insertarTodos(
                listOf(
                    Usuario(id = 1, usuario = "operador", clave = "1234", nombreVisible = "Operador", rol = Rol.OPERADOR),
                    Usuario(id = 2, usuario = "supervisor", clave = "1234", nombreVisible = "Supervisor", rol = Rol.SUPERVISOR),
                    Usuario(id = 3, usuario = "analista", clave = "1234", nombreVisible = "Analista", rol = Rol.ANALISTA),
                    Usuario(id = 4, usuario = "operador2", clave = "1234", nombreVisible = "Operador 2", rol = Rol.OPERADOR)
                )
            )
        }
    }
}