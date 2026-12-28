package com.acuimuestra.app.vision

import java.util.Locale
import kotlin.math.roundToInt

data class MedidaGuardada(
    val x1: Float, val y1: Float, val x2: Float, val y2: Float,
    val largoMm: Double,
    val eje: Eje? = null,
    val anchoMm: Double? = null
) {
    fun rango(tallaMm: Int) = AnalisisFoto.rango(largoMm, tallaMm)

    fun segmentoAncho(w: Float, h: Float): FloatArray? {
        val e = eje ?: return null
        val mm = anchoMm ?: return null
        if (largoMm <= 0.0 || mm <= 0.0) return null
        val dx = (e.bx - e.ax) * w
        val dy = (e.by - e.ay) * h
        val largoPx = kotlin.math.hypot(dx, dy)
        if (largoPx < 1f) return null
        val mitad = (largoPx * mm / largoMm).toFloat() / 2f
        val px = -dy / largoPx
        val py = dx / largoPx
        val cx = (e.ax + e.bx) / 2f * w
        val cy = (e.ay + e.by) / 2f * h
        return floatArrayOf(cx - px * mitad, cy - py * mitad, cx + px * mitad, cy + py * mitad)
    }
}

data class Estimacion(val porKg: Int, val total: Int?, val enTalla: Int?)

object MedicionFoto {
    private const val SEPARADOR = ";"

    fun codificar(foto: FotoAnalizada, mediciones: List<Medicion>): String? {
        if (mediciones.isEmpty() || foto.ancho <= 0 || foto.alto <= 0) return null
        return mediciones.joinToString(SEPARADOR) { m ->
            val c = m.caja
            val base = String.format(
                Locale.US, "%.4f,%.4f,%.4f,%.4f,%.1f",
                c.x1 / foto.ancho, c.y1 / foto.alto, c.x2 / foto.ancho, c.y2 / foto.alto, m.largoMm
            )
            val e = c.eje ?: return@joinToString base
            base + String.format(
                Locale.US, ",%.4f,%.4f,%.4f,%.4f",
                e.ax / foto.ancho, e.ay / foto.alto, e.bx / foto.ancho, e.by / foto.alto
            ) + (m.anchoMm?.let { String.format(Locale.US, ",%.1f", it) } ?: "")
        }
    }

    fun decodificar(texto: String?): List<MedidaGuardada> {
        if (texto.isNullOrBlank()) return emptyList()
        return texto.split(SEPARADOR).mapNotNull { parte ->
            val v = parte.split(',').mapNotNull { it.trim().toDoubleOrNull() }
            when (v.size) {
                5 -> MedidaGuardada(v[0].toFloat(), v[1].toFloat(), v[2].toFloat(), v[3].toFloat(), v[4])
                9, 10 -> MedidaGuardada(
                    v[0].toFloat(), v[1].toFloat(), v[2].toFloat(), v[3].toFloat(), v[4],
                    Eje(v[5].toFloat(), v[6].toFloat(), v[7].toFloat(), v[8].toFloat()),
                    v.getOrNull(9)
                )
                else -> null
            }
        }
    }

    fun distribucion(medidas: List<MedidaGuardada>, tallaMm: Int): List<Int> {
        val conteo = IntArray(4)
        medidas.forEach { conteo[AnalisisFoto.indiceRango(it.largoMm, tallaMm)]++ }
        return conteo.toList()
    }

    fun estimar(conteo: Int?, pesoMuestraG: Double?, pesoTotalKg: Double?, enTallaPct: Int?): Estimacion? {
        if (conteo == null || conteo <= 0 || pesoMuestraG == null || pesoMuestraG <= 0.0) return null
        val porKg = conteo / (pesoMuestraG / 1000.0)
        val total = pesoTotalKg?.takeIf { it > 0.0 }?.let { (porKg * it).roundToInt() }
        val enTalla = if (total != null && enTallaPct != null) (total * enTallaPct / 100.0).roundToInt() else null
        return Estimacion(porKg.roundToInt(), total, enTalla)
    }
}
