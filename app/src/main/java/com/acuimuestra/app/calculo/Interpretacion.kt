package com.acuimuestra.app.calculo

import com.acuimuestra.app.data.model.MuestraResumen
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EstadoTalla(val etiqueta: String) {
    EN_TALLA("En talla de cosecha"),
    BAJO_TALLA("Bajo talla de cosecha"),
    SIN_CALIBRE("Sin calibre medido")
}

data class Diagnostico(
    val estado: EstadoTalla,
    val titulo: String,
    val frases: List<String>,
    val avisos: List<String>
)

object Interpretacion {
    const val MUESTRAS_RECOMENDADAS = 6
    const val DIFERENCIA_PESO_MAX_PCT = 10

    private val local = Locale.forLanguageTag("es-CL")
    private fun d(v: Double) = String.format(local, "%.1f", v)
    private fun d2(v: Double) = String.format(local, "%.2f", v)
    fun cm(mm: Double) = String.format(local, "%.1f cm", mm / 10.0)

    fun estado(calibreMm: Double?, tallaMm: Int): EstadoTalla = when {
        calibreMm == null -> EstadoTalla.SIN_CALIBRE
        calibreMm >= tallaMm -> EstadoTalla.EN_TALLA
        else -> EstadoTalla.BAJO_TALLA
    }

    fun fraseCalibre(calibreMm: Double?, tallaMm: Int): String? {
        calibreMm ?: return null
        val dif = calibreMm - tallaMm
        val cierre = when {
            abs(dif) < 0.05 -> "justo en la talla de cosecha"
            dif < 0 -> "le faltan ${d(-dif)} mm en promedio para la talla de cosecha"
            else -> "supera la talla de cosecha por ${d(dif)} mm en promedio"
        }
        return "Calibre promedio ${cm(calibreMm)} (${d(calibreMm)} mm); con talla de cosecha de ${cm(tallaMm.toDouble())}, $cierre."
    }

    fun muestra(
        tallaMm: Int,
        calibreMm: Double?,
        enTallaPct: Int?,
        medidos: Int?,
        conteo: Int,
        porKg: Int?,
        indicadores: Indicadores
    ): Diagnostico {
        val estado = estado(calibreMm, tallaMm)
        val frases = listOfNotNull(
            fraseCalibre(calibreMm, tallaMm),
            if (enTallaPct != null && medidos != null && medidos > 0)
                "${(medidos * enTallaPct / 100.0).roundToInt()} de $medidos choritos medidos ($enTallaPct %) alcanzan los $tallaMm mm." else null,
            porKg?.takeIf { it > 0 }?.let { "Cada chorito pesa en promedio ${d(1000.0 / it)} g ($it choritos por kg)." },
            indicadores.variacionPct?.let { v ->
                "Variación del calibre: $v % (± ${indicadores.desviacionMm?.let { d(it) } ?: "—"} mm). Mientras más bajo, más parejo el calibre."
            },
            indicadores.kgPorMetro?.let { kg ->
                "Rendimiento: ${d2(kg)} kg por metro de cuelga" +
                    (indicadores.kgComercialPorMetro?.let { c -> ", de los cuales ~${d2(c)} kg/m tienen calibre comercial." } ?: ".")
            },
            indicadores.desprendimientoPct?.let { p ->
                "${d(p)} % venía suelto (${(conteo * p / 100.0).roundToInt()} de $conteo choritos)."
            }
        )
        return Diagnostico(estado, estado.etiqueta, frases, avisos(indicadores, null))
    }

    fun avisos(i: Indicadores, muestrasEnLinea: Int?): List<String> = listOfNotNull(
        if (i.pocosMedidos) "Solo se midieron ${i.medidos} choritos; se recomiendan entre ${Metodologia.MIN_MEDIDOS} y 50 por muestra." else null,
        if (i.pocosPesados) "Se pesaron menos de ${Metodologia.MIN_PESADOS} choritos; el peso por unidad es menos confiable." else null,
        i.diferenciaPesoPct?.takeIf { abs(it) > DIFERENCIA_PESO_MAX_PCT }?.let {
            "El peso estimado difiere ${abs(it)} % del peso en balanza; conviene revisar el pesaje."
        },
        muestrasEnLinea?.takeIf { it < MUESTRAS_RECOMENDADAS }?.let {
            "Solo $it muestra(s) en esta línea; se recomiendan $MUESTRAS_RECOMENDADAS para un resultado representativo."
        }
    )

    fun tallaPredominante(muestras: List<MuestraResumen>, porDefecto: Int): Int =
        muestras.mapNotNull { it.tallaCosechaMm }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: porDefecto

    fun linea(f: FilaLinea, tallaMm: Int): Diagnostico {
        val estado = estado(f.calibreMm, tallaMm)
        val frases = listOfNotNull(
            fraseCalibre(f.calibreMm, tallaMm),
            f.enTallaPct?.let { "En promedio, el $it % de los choritos alcanza la talla de cosecha." },
            f.porKg?.takeIf { it > 0 }?.let { "Cada chorito pesa en promedio ${d(1000.0 / it)} g (${it} choritos por kg)." },
            f.kgPorMetro?.let { kg ->
                "Rendimiento promedio: ${d2(kg)} kg por metro de cuelga" +
                    (f.enTallaPct?.let { p -> ", ~${d2(kg * p / 100.0)} kg/m con calibre comercial." } ?: ".")
            }
        )
        val avisos = listOfNotNull(
            f.muestras.takeIf { it < MUESTRAS_RECOMENDADAS }?.let {
                "Solo $it muestra(s); se recomiendan $MUESTRAS_RECOMENDADAS por línea."
            }
        )
        return Diagnostico(estado, "Línea ${f.linea} (${f.tren}) — ${estado.etiqueta}", frases, avisos)
    }
}
