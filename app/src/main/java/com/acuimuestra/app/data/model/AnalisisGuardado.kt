package com.acuimuestra.app.data.model

import com.google.gson.Gson
import java.util.Locale
import kotlin.math.abs

data class AnalisisGuardado(
    val choritos: Int = 0,
    val cholgas: Int = 0,
    val porcentajeCholga: Double = 0.0,
    val confianza: String? = null,
    val calidadFoto: String? = null,
    val motivoCalidad: String? = null,
    val recomendacion: String? = null,
    val modelo: String? = null,
    val analizadoPor: String? = null,
    val fecha: Long = 0,
    val detector: Int? = null
) {
    val conteoReferencia: Int get() = detector ?: choritos

    fun diferenciaPorcentaje(conteoOperador: Int): Double? =
        if (conteoOperador <= 0) null
        else Math.round(abs(conteoReferencia - conteoOperador) * 1000.0 / conteoOperador) / 10.0

    fun motivosRevision(conteoOperador: Int): List<String> = buildList {
        if ((diferenciaPorcentaje(conteoOperador) ?: 0.0) > UMBRAL_DIFERENCIA) add("el conteo difiere más de ${UMBRAL_DIFERENCIA.toInt()} %")
        if (porcentajeCholga >= UMBRAL_CHOLGA) add("hay ${porcentajeTexto()} de cholga")
        if (calidadFoto == "mala") add("la foto no permite contar bien")
        if (confianza == "baja") add("la IA tiene baja confianza")
    }

    fun requiereRevision(conteoOperador: Int): Boolean = motivosRevision(conteoOperador).isNotEmpty()

    fun porcentajeTexto(): String = String.format(Locale.forLanguageTag("es-CL"), "%.1f %%", porcentajeCholga)

    fun textoComentario(): String = buildString {
        append("Análisis IA: $choritos choritos y $cholgas cholgas (${porcentajeTexto()} cholga)")
        confianza?.let { append(", confianza $it") }
        calidadFoto?.let { append(", foto $it") }
        append(".")
        detector?.let { append(" Detector YOLO (modelo Aldemar): $it choritos.") }
        recomendacion?.takeIf { it.isNotBlank() }?.let { append(" ").append(it.trim().removeSuffix(".")).append(".") }
    }

    fun aJson(): String = gson.toJson(this)

    companion object {
        const val UMBRAL_DIFERENCIA = 20.0
        const val UMBRAL_CHOLGA = 10.0
        private val gson = Gson()

        fun desdeJson(json: String?): AnalisisGuardado? =
            if (json.isNullOrBlank()) null
            else runCatching { gson.fromJson(json, AnalisisGuardado::class.java) }.getOrNull()

        fun porcentaje(choritos: Int, cholgas: Int): Double {
            val total = choritos + cholgas
            return if (total == 0) 0.0 else Math.round(cholgas * 1000.0 / total) / 10.0
        }
    }
}

val MuestraDetalle.analisis: AnalisisGuardado? get() = AnalisisGuardado.desdeJson(analisisIa)

val MuestraResumen.analisis: AnalisisGuardado? get() = AnalisisGuardado.desdeJson(analisisIa)
