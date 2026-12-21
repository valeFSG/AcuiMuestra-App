package com.acuimuestra.app.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalisisFotoTest {

    private fun fila(n: Int, ancho: Float = 100f, alto: Float = 50f) =
        (0 until n).map { i -> Caja(200f + i * 150f, 400f, 200f + i * 150f + ancho, 400f + alto) }

    @Test
    fun sinCajas_avisaQueNoHayChoritos() {
        assertEquals(listOf(AvisoFoto.SIN_CHORITOS), AnalisisFoto.avisos(FotoAnalizada(1000, 1000, emptyList())))
    }

    @Test
    fun fotoLimpia_noTieneAvisos() {
        assertTrue(AnalisisFoto.avisos(FotoAnalizada(1000, 1000, fila(4))).isEmpty())
    }

    @Test
    fun cajaMuchoMasGrande_avisaChoritosJuntos() {
        val cajas = fila(4) + Caja(100f, 600f, 300f, 700f)
        assertEquals(listOf(AvisoFoto.JUNTOS), AnalisisFoto.avisos(FotoAnalizada(1000, 1000, cajas)))
        assertEquals(1, AnalisisFoto.sospechosas(cajas).size)
    }

    @Test
    fun cajasSuperpuestas_avisaChoritosJuntos() {
        val cajas = listOf(Caja(200f, 200f, 300f, 250f), Caja(260f, 210f, 360f, 260f))
        assertTrue(AvisoFoto.JUNTOS in AnalisisFoto.avisos(FotoAnalizada(1000, 1000, cajas)))
        assertTrue(AnalisisFoto.sospechosas(cajas).isEmpty())
    }

    @Test
    fun cajaEnElBorde_avisaCorte() {
        val cajas = listOf(Caja(0f, 400f, 100f, 450f), Caja(500f, 995f, 600f, 1000f))
        assertTrue(AvisoFoto.BORDE in AnalisisFoto.avisos(FotoAnalizada(1000, 1000, cajas)))
    }

    @Test
    fun choritosEnormes_avisaFotoMuyCerca() {
        val cajas = listOf(Caja(100f, 100f, 500f, 300f), Caja(100f, 500f, 500f, 700f))
        assertTrue(AvisoFoto.CERCA in AnalisisFoto.avisos(FotoAnalizada(1000, 1000, cajas)))
    }

    @Test
    fun pixelesPorCm_usaLaDistanciaEntreLineas() {
        assertEquals(50.0, AnalisisFoto.pixelesPorCm(0f, 0f, 150f, 200f)!!, 0.001)
        assertNull(AnalisisFoto.pixelesPorCm(10f, 10f, 10f, 10f))
        assertNull(AnalisisFoto.pixelesPorCm(0f, 0f, 100f, 0f, cm = 0.0))
    }

    @Test
    fun calibre_ignoraCajasDudosasYCalculaTalla() {
        val cajas = listOf(
            Caja(0f, 0f, 250f, 100f), Caja(0f, 200f, 150f, 260f),
            Caja(0f, 300f, 100f, 350f), Caja(0f, 400f, 400f, 700f)
        )
        val c = AnalisisFoto.calibre(FotoAnalizada(1000, 1000, cajas), 50.0, tallaMm = 50)!!
        assertEquals(3, c.medidos)
        assertEquals(33.3, c.promedioMm, 0.01)
        assertEquals(20.0, c.minimoMm, 0.01)
        assertEquals(50.0, c.maximoMm, 0.01)
        assertEquals(33, c.enTallaPct)
    }

    @Test
    fun calibre_sinEscalaOSinCajas_esNulo() {
        assertNull(AnalisisFoto.calibre(FotoAnalizada(10, 10, fila(2)), 0.0))
        assertNull(AnalisisFoto.calibre(FotoAnalizada(10, 10, emptyList()), 10.0))
    }
}
