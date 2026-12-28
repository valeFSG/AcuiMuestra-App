package com.acuimuestra.app.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicionFotoTest {

    private val foto = FotoAnalizada(1000, 500, listOf(Caja(100f, 50f, 350f, 150f), Caja(500f, 200f, 900f, 300f)))

    @Test
    fun codificarYDecodificar_conservaCajasYLargos() {
        val medidas = AnalisisFoto.mediciones(foto, 50.0, emptySet())
        val texto = MedicionFoto.codificar(foto, medidas)!!
        val leidas = MedicionFoto.decodificar(texto)
        assertEquals(2, leidas.size)
        assertEquals(0.1f, leidas[0].x1, 0.0001f)
        assertEquals(0.3f, leidas[0].y2, 0.0001f)
        assertEquals(50.0, leidas[0].largoMm, 0.0)
        assertEquals(Rango.EN_TALLA, leidas[0].rango(50))
        assertEquals(Rango.CHICO, leidas[0].rango(55))
        assertEquals(80.0, leidas[1].largoMm, 0.0)
        assertEquals(Rango.EN_TALLA, leidas[1].rango(55))
        assertEquals(listOf(0, 1, 0, 1), MedicionFoto.distribucion(leidas, 55))
        assertEquals(listOf("< 35", "35–45", "45–55", "≥ 55"), AnalisisFoto.etiquetasRango(45))
        assertEquals(50, AnalisisFoto.tallaGuardada(null))
    }

    @Test
    fun codificar_sinMedicionesEsNulo_yTextoMaloSeIgnora() {
        assertNull(MedicionFoto.codificar(foto, emptyList()))
        assertTrue(MedicionFoto.decodificar(null).isEmpty())
        assertTrue(MedicionFoto.decodificar("  ").isEmpty())
        assertEquals(1, MedicionFoto.decodificar("0.1,0.1,0.2,0.2,30.0;malo;1,2").size)
    }

    @Test
    fun mediciones_respetaExcluidasYRangos() {
        assertEquals(1, AnalisisFoto.mediciones(foto, 50.0, setOf(0)).size)
        assertTrue(AnalisisFoto.mediciones(foto, 0.0, emptySet()).isEmpty())
        assertEquals(Rango.CHICO, AnalisisFoto.rango(49.9, 50))
        assertEquals(0, AnalisisFoto.indiceRango(39.9, 50))
        assertEquals(3, AnalisisFoto.indiceRango(60.1, 50))
        assertNull(AnalisisFoto.resumir(emptyList()))
    }

    @Test
    fun estimar_porKiloTotalYEnTalla() {
        val e = MedicionFoto.estimar(52, 1000.0, 300.0, 40)!!
        assertEquals(52, e.porKg)
        assertEquals(15_600, e.total)
        assertEquals(6_240, e.enTalla)
        assertEquals(104, MedicionFoto.estimar(52, 500.0, null, 40)!!.porKg)
        assertNull(MedicionFoto.estimar(52, 1000.0, 300.0, null)!!.enTalla)
        assertNull(MedicionFoto.estimar(null, 1000.0, 1.0, 1))
        assertNull(MedicionFoto.estimar(10, 0.0, 1.0, 1))
    }

    @Test
    fun codificar_conEje_loConserva() {
        val conEje = FotoAnalizada(1000, 500, listOf(Caja(100f, 50f, 350f, 150f, eje = Eje(110f, 60f, 340f, 140f))))
        val leidas = MedicionFoto.decodificar(MedicionFoto.codificar(conEje, AnalisisFoto.mediciones(conEje, 50.0, emptySet())))
        val e = leidas.single().eje!!
        assertEquals(0.11f, e.ax, 0.0001f)
        assertEquals(0.28f, e.by, 0.0001f)
        assertEquals(48.7, leidas.single().largoMm, 0.05)
    }

    @Test
    fun ancho_seMideSeGuardaYSePromedia() {
        val conEje = FotoAnalizada(1000, 500, listOf(
            Caja(100f, 50f, 350f, 150f, eje = Eje(100f, 100f, 350f, 100f, 125f)),
            Caja(500f, 200f, 900f, 300f, eje = Eje(500f, 250f, 900f, 250f))
        ))
        val medidas = AnalisisFoto.mediciones(conEje, 50.0, emptySet())
        assertEquals(25.0, medidas[0].anchoMm!!, 0.0)
        assertNull(medidas[1].anchoMm)
        assertEquals(25.0, AnalisisFoto.resumir(medidas)!!.anchoPromedioMm!!, 0.0)
        val leidas = MedicionFoto.decodificar(MedicionFoto.codificar(conEje, medidas))
        assertEquals(25.0, leidas[0].anchoMm!!, 0.0)
        assertNull(leidas[1].anchoMm)
        assertNull(AnalisisFoto.resumir(AnalisisFoto.mediciones(foto, 50.0, emptySet()))!!.anchoPromedioMm)
    }

    @Test
    fun segmentoAncho_esPerpendicularYProporcional() {
        val m = MedidaGuardada(0f, 0f, 1f, 1f, 50.0, Eje(0.1f, 0.5f, 0.6f, 0.5f), 25.0)
        val s = m.segmentoAncho(200f, 100f)!!
        assertEquals(70f, s[0], 0.01f)
        assertEquals(70f, s[2], 0.01f)
        assertEquals(50f, kotlin.math.abs(s[3] - s[1]), 0.01f)
        assertEquals(50f, (s[1] + s[3]) / 2f, 0.01f)
        assertNull(m.copy(anchoMm = null).segmentoAncho(200f, 100f))
        assertNull(m.copy(eje = null).segmentoAncho(200f, 100f))
        assertNull(m.copy(eje = Eje(0.5f, 0.5f, 0.5f, 0.5f)).segmentoAncho(200f, 100f))
    }
}
