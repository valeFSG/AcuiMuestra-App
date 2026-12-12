package com.acuimuestra.app.navigation

import com.acuimuestra.app.data.model.EstadoRevision

sealed class Ruta(val ruta: String) {
    data object Login : Ruta("login")

    data object Registro : Ruta("registro")
    data object Inicio : Ruta("inicio")
    data object NuevaMuestra : Ruta("nueva_muestra")
    data object Conteo : Ruta("conteo")
    data object Fotografia : Ruta("fotografia")
    data object Resumen : Ruta("resumen")
    data object Historial : Ruta("historial") {
        const val CON_ESTADO = "historial?estado={estado}"
        fun conEstado(estado: EstadoRevision) = "historial?estado=${estado.name}"
    }

    data object Exportar : Ruta("exportar")
    data object Dashboard : Ruta("dashboard")
    data object Jornada : Ruta("jornada")
    data object Detalle : Ruta("detalle/{muestraId}") {
        fun crear(muestraId: Long) = "detalle/$muestraId"
    }
}