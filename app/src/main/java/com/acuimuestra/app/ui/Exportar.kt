package com.acuimuestra.app.ui

import com.acuimuestra.app.calculo.Metodologia
import android.net.Uri
import com.acuimuestra.app.data.model.analisis
import java.util.Locale
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.acuimuestra.app.data.model.MuestraDetalle
import com.acuimuestra.app.data.model.MuestraResumen
import com.acuimuestra.app.data.model.codigoMuestra
import java.io.File

object ExportadorCsv {
    private val encabezado = listOf("codigo", "fecha_hora", "centro", "tren", "linea", "operador", "conteo", "tramo_cm", "densidad_ind_m", "estado",
        "ia_choritos", "ia_cholgas", "ia_porcentaje_cholga", "ia_confianza", "ia_analizado_por", "ia_fecha", "ia_modelo",
        "latitud", "longitud", "calibre_mm", "en_talla_pct", "peso_muestra_g", "peso_estimado_g", "peso_total_kg", "duracion_s",
        "desviacion_mm", "fuera_calibre_pct", "individuos_pesados", "peso_individuos_g", "peso_unitario_g", "sueltos", "desprendimiento_pct"
    )

    fun generar(muestras: List<MuestraResumen>): String = buildString {
        appendLine(encabezado.joinToString(";"))
        muestras.forEach { m ->
            val ia = m.analisis
            val fila = listOf(
                codigoMuestra(m.uuid), m.fechaHora.comoFechaHora(), m.centroNombre, m.trenNombre,
                m.lineaNombre, m.operadorNombre, m.conteo, m.tramoCm,
                densidadTexto(m.conteo, m.tramoCm).removeSuffix(" ind/m"), m.estado.etiqueta(),
                ia?.choritos ?: "", ia?.cholgas ?: "",
                ia?.let { String.format(Locale.forLanguageTag("es-CL"), "%.1f", it.porcentajeCholga) } ?: "",
                ia?.confianza ?: "", ia?.analizadoPor ?: "",
                ia?.fecha?.takeIf { it > 0 }?.comoFechaHora() ?: "", ia?.modelo ?: "",
                m.latitud?.let { String.format(Locale.forLanguageTag("es-CL"), "%.6f", it) } ?: "",
                m.longitud?.let { String.format(Locale.forLanguageTag("es-CL"), "%.6f", it) } ?: "",
                m.calibrePromedioMm?.let { String.format(Locale.forLanguageTag("es-CL"), "%.1f", it) } ?: "",
                m.enTallaPct ?: "", m.pesoGramos?.toInt() ?: "", m.pesoEstimadoG?.toInt() ?: "",
                m.pesoTotalKg?.let { String.format(Locale.forLanguageTag("es-CL"), "%.1f", it) } ?: "",
                m.duracionSeg ?: "",
                m.calibreDesvMm?.let { String.format(Locale.forLanguageTag("es-CL"), "%.1f", it) } ?: "",
                m.enTallaPct?.let { 100 - it } ?: "",
                m.individuosPesados ?: "",
                m.pesoIndividuosG?.let { String.format(Locale.forLanguageTag("es-CL"), "%.1f", it) } ?: "",
                Metodologia.pesoUnitario(m.individuosPesados, m.pesoIndividuosG)?.let { String.format(Locale.forLanguageTag("es-CL"), "%.1f", it) } ?: "",
                m.sueltos ?: "",
                Metodologia.desprendimiento(m.sueltos, m.conteo)?.let { String.format(Locale.forLanguageTag("es-CL"), "%.1f", it) } ?: ""
            )
            appendLine(fila.joinToString(";") { escapar(it.toString()) })
        }
    }

    private fun escapar(valor: String): String =
        if (valor.any { it == ';' || it == '"' || it == '\n' }) "\"${valor.replace("\"", "\"\"")}\"" else valor
}

fun MuestraDetalle.resumenTexto(): String = buildString {
    appendLine("AcuiMuestra – Muestra ${codigoMuestra(uuid)} (${estado.etiqueta()})")
    appendLine("Centro: $centroNombre")
    appendLine("Tren / Línea: $trenNombre · $lineaNombre")
    if (latitud != null && longitud != null) appendLine("GPS: ${enlaceMapa(latitud, longitud)}")
    appendLine("Fecha y hora: ${fechaHora.comoFechaHora()}")
    appendLine("Operador: $operadorNombre")
    appendLine("Tramo: $tramoCm cm")
    appendLine("Conteo: $conteo individuos")
    appendLine("Densidad: ${densidadTexto(conteo, tramoCm)}")
    calibrePromedioMm?.let { appendLine("Calibre promedio: $it mm") }
    pesoGramos?.let { appendLine("Peso: $it g") }
    appendLine("Observaciones: ${observaciones.ifBlank { "Sin observaciones" }}")
    comentarioSupervisor?.let { appendLine("Comentario del supervisor: $it") }
    analisis?.let { appendLine(it.textoComentario()) }
}

fun enlaceMapa(latitud: Double, longitud: Double): String =
    "https://maps.google.com/?q=" + String.format(Locale.US, "%.6f,%.6f", latitud, longitud)

fun abrirMapa(context: Context, latitud: Double, longitud: Double, etiqueta: String) {
    val coordenadas = String.format(Locale.US, "%.6f,%.6f", latitud, longitud)
    val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coordenadas?q=$coordenadas(${Uri.encode(etiqueta)})"))
    runCatching { context.startActivity(geo) }
        .onFailure { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(enlaceMapa(latitud, longitud)))) } }
}

fun compartirTexto(context: Context, texto: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, texto)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir resumen"))
}

fun compartirCsv(context: Context, contenido: String) {
    val carpeta = File(context.cacheDir, "exportes").apply { mkdirs() }
    val archivo = File(carpeta, "muestras_${System.currentTimeMillis()}.csv")
    archivo.writeText("\uFEFF$contenido")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Muestras AcuiMuestra")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Exportar muestras"))
}