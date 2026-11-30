package com.acuimuestra.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class FiltroOpcionesTest {

    private val lineas = (1..20).map { it.toLong() to "Línea $it" }

    @Test
    fun sinFiltro_devuelveTodas() {
        assertEquals(20, filtrarOpciones(lineas, "  ").size)
    }

    @Test
    fun numeroExacto_quedaPrimero() {
        val resultado = filtrarOpciones(lineas, "1")
        assertEquals("Línea 1", resultado.first().second)
        assertEquals(11, resultado.size)
    }

    @Test
    fun sinCoincidencias_quedaVacio() {
        assertEquals(0, filtrarOpciones(lineas, "99").size)
    }
}
