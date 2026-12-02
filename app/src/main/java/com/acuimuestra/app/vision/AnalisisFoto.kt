package com.acuimuestra.app.vision

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class AvisoFoto(val texto: String) {
    SIN_CHORITOS("No se detectaron choritos. Revisa la luz y que la placa se vea completa."),
    JUNTOS("Hay choritos juntos o encimados: sepáralos y toma otra foto para un conteo más exacto."),
    BORDE("Hay choritos cortados en el borde de la foto: aléjate un poco."),
    CERCA("La foto está muy cerca: aléjate para que se vean todos los choritos y la cuadrícula.")
}

data class Calibre(val promedioMm: Double, val minimoMm: Double, val maximoMm: Double, val enTallaPct: Int, val medidos: Int)

object AnalisisFoto {
    const val CM_CUADRO = 5.0
    const val TALLA_MIN_MM = 50.0
    const val TALLA_MAX_MM = 60.0
    private const val FACTOR_JUNTOS = 1.8f
    private const val SOLAPE_JUNTOS = 0.12f
    private const val MARGEN_BORDE = 0.01f
    private const val FRACCION_CERCA = 0.35f

    fun avisos(foto: FotoAnalizada): List<AvisoFoto> {
        val cajas = foto.cajas
        if (cajas.isEmpty()) return listOf(AvisoFoto.SIN_CHORITOS)
        val avisos = mutableListOf<AvisoFoto>()
        if (sospechosas(cajas).isNotEmpty() || haySolape(cajas)) avisos += AvisoFoto.JUNTOS
        val mx = foto.ancho * MARGEN_BORDE
        val my = foto.alto * MARGEN_BORDE
        if (cajas.any { it.x1 <= mx || it.y1 <= my || it.x2 >= foto.ancho - mx || it.y2 >= foto.alto - my }) {
            avisos += AvisoFoto.BORDE
        }
        val ladoMediano = mediana(cajas.map { max(it.ancho, it.alto) })
        if (ladoMediano > min(foto.ancho, foto.alto) * FRACCION_CERCA) avisos += AvisoFoto.CERCA
        return avisos
    }

    fun sospechosas(cajas: List<Caja>): List<Caja> {
        if (cajas.size < 3) return emptyList()
        val areaMediana = mediana(cajas.map { it.area })
        return cajas.filter { it.area > areaMediana * FACTOR_JUNTOS }
    }

    private fun haySolape(cajas: List<Caja>): Boolean =
        cajas.indices.any { i -> (i + 1 until cajas.size).any { j -> Yolo.solapamiento(cajas[i], cajas[j]) > SOLAPE_JUNTOS } }

    fun pixelesPorCm(x1: Float, y1: Float, x2: Float, y2: Float, cm: Double = CM_CUADRO): Double? {
        val distancia = hypot((x2 - x1).toDouble(), (y2 - y1).toDouble())
        return if (distancia < 1.0 || cm <= 0.0) null else distancia / cm
    }

    fun calibre(foto: FotoAnalizada, pixelesPorCm: Double): Calibre? {
        if (pixelesPorCm <= 0.0) return null
        val dudosas = sospechosas(foto.cajas).toSet()
        val largos = foto.cajas.filter { it !in dudosas }.map { max(it.ancho, it.alto) / pixelesPorCm * 10.0 }
        if (largos.isEmpty()) return null
        val enTalla = largos.count { it in TALLA_MIN_MM..TALLA_MAX_MM }
        return Calibre(
            promedioMm = redondear(largos.average()),
            minimoMm = redondear(largos.min()),
            maximoMm = redondear(largos.max()),
            enTallaPct = (enTalla * 100.0 / largos.size).roundToInt(),
            medidos = largos.size
        )
    }

    private fun redondear(valor: Double) = Math.round(valor * 10.0) / 10.0

    private fun mediana(valores: List<Float>): Float {
        val orden = valores.sorted()
        val medio = orden.size / 2
        return if (orden.size % 2 == 1) orden[medio] else (orden[medio - 1] + orden[medio]) / 2f
    }
}
