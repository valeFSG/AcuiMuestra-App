package com.acuimuestra.app.calculo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormaTest {

    @Test
    fun forma_relacionTipoEIndice() {
        val f = IndiceForma.calcular(50.0, 28.0, 10.0)!!
        assertEquals(56, f.relacionPct)
        assertEquals("Normal", f.tipo)
        assertEquals(0.26, f.indicePeso!!, 0.01)
        assertEquals("Alargado", IndiceForma.calcular(60.0, 27.0, null)!!.tipo)
        assertEquals("Redondeado", IndiceForma.calcular(50.0, 32.0, 0.0)!!.tipo)
        assertNull(IndiceForma.calcular(50.0, 32.0, 0.0)!!.indicePeso)
        assertNull(IndiceForma.calcular(null, 30.0, 10.0))
        assertNull(IndiceForma.calcular(50.0, 0.0, 10.0))
    }

    @Test
    fun pesoUnitario_usaIndividuosPesadosOMuestra() {
        assertEquals(12.5, IndiceForma.pesoUnitario(4, 50.0, 900.0, 100)!!, 0.01)
        assertEquals(9.0, IndiceForma.pesoUnitario(null, null, 900.0, 100)!!, 0.01)
        assertNull(IndiceForma.pesoUnitario(null, null, null, 100))
        assertNull(IndiceForma.pesoUnitario(null, null, 900.0, 0))
    }
}
