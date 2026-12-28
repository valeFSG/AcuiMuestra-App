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

enum class Rango { CHICO, EN_TALLA, GRANDE }

data class Medicion(val indice: Int, val caja: Caja, val largoMm: Double, val anchoMm: Double? = null) {
    fun rango(tallaMm: Int) = AnalisisFoto.rango(largoMm, tallaMm)
}

data class Calibre(
    val promedioMm: Double,
    val minimoMm: Double,
    val maximoMm: Double,
    val enTallaPct: Int,
    val medidos: Int,
    val mediciones: List<Medicion> = emptyList(),
    val distribucion: List<Int> = emptyList(),
    val tallaMm: Int = AnalisisFoto.TALLA_COSECHA_MM,
    val anchoPromedioMm: Double? = null
)

object AnalisisFoto {
    const val CM_CUADRO = 5.0
    const val TALLA_COSECHA_MM = 55
    const val TALLA_ANTERIOR_MM = 50
    val TALLAS_CLIENTE = listOf(45, 50, 55, 60)
    private const val PASO_RANGO = 10

    fun tallaGuardada(mm: Int?): Int = mm ?: TALLA_ANTERIOR_MM

    fun etiquetasRango(tallaMm: Int): List<String> = listOf(
        "< ${tallaMm - PASO_RANGO}", "${tallaMm - PASO_RANGO}–$tallaMm", "$tallaMm–${tallaMm + PASO_RANGO}", "≥ ${tallaMm + PASO_RANGO}"
    )
    private const val FACTOR_JUNTOS = 1.8f
    private const val SOLAPE_JUNTOS = 0.12f
    private const val MARGEN_BORDE = 0.01f
    private const val FRACCION_CERCA = 0.35f

    fun avisos(foto: FotoAnalizada): List<AvisoFoto> {
        val cajas = foto.cajas
        if (cajas.isEmpty()) return listOf(AvisoFoto.SIN_CHORITOS)
        val avisos = mutableListOf<AvisoFoto>()
        if (sospechosas(cajas).isNotEmpty() || haySolape(cajas) || cajas.any { it.grupo > 1 }) avisos += AvisoFoto.JUNTOS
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

    fun indicesSospechosos(cajas: List<Caja>): Set<Int> {
        val dudosas = sospechosas(cajas).toSet()
        return cajas.indices.filter { cajas[it] in dudosas || cajas[it].grupo > 1 }.toSet()
    }

    fun rango(largoMm: Double, tallaMm: Int = TALLA_COSECHA_MM): Rango =
        if (largoMm < tallaMm) Rango.CHICO else Rango.EN_TALLA

    fun indiceRango(largoMm: Double, tallaMm: Int = TALLA_COSECHA_MM): Int = when {
        largoMm < tallaMm - PASO_RANGO -> 0
        largoMm < tallaMm -> 1
        largoMm < tallaMm + PASO_RANGO -> 2
        else -> 3
    }

    fun mediciones(foto: FotoAnalizada, pixelesPorCm: Double, excluidas: Set<Int>): List<Medicion> {
        if (pixelesPorCm <= 0.0) return emptyList()
        return foto.cajas.mapIndexedNotNull { i, caja ->
            if (i in excluidas) null else Medicion(i, caja, redondear(caja.largoPx / pixelesPorCm * 10.0), caja.anchoChoritoPx?.let { redondear(it / pixelesPorCm * 10.0) })
        }
    }

    fun calibre(
        foto: FotoAnalizada,
        pixelesPorCm: Double,
        excluidas: Set<Int> = indicesSospechosos(foto.cajas),
        tallaMm: Int = TALLA_COSECHA_MM
    ): Calibre? = resumir(mediciones(foto, pixelesPorCm, excluidas), tallaMm)

    fun resumir(mediciones: List<Medicion>, tallaMm: Int = TALLA_COSECHA_MM): Calibre? {
        if (mediciones.isEmpty()) return null
        val largos = mediciones.map { it.largoMm }
        val enTalla = mediciones.count { it.rango(tallaMm) == Rango.EN_TALLA }
        val distribucion = IntArray(4).also { conteo -> largos.forEach { conteo[indiceRango(it, tallaMm)]++ } }
        return Calibre(
            promedioMm = redondear(largos.average()),
            minimoMm = redondear(largos.min()),
            maximoMm = redondear(largos.max()),
            enTallaPct = (enTalla * 100.0 / largos.size).roundToInt(),
            medidos = largos.size,
            mediciones = mediciones,
            distribucion = distribucion.toList(),
            tallaMm = tallaMm,
            anchoPromedioMm = mediciones.mapNotNull { it.anchoMm }.takeIf { it.isNotEmpty() }?.let { redondear(it.average()) }
        )
    }

    private fun redondear(valor: Double) = Math.round(valor * 10.0) / 10.0

    private fun mediana(valores: List<Float>): Float {
        val orden = valores.sorted()
        val medio = orden.size / 2
        return if (orden.size % 2 == 1) orden[medio] else (orden[medio - 1] + orden[medio]) / 2f
    }
}
