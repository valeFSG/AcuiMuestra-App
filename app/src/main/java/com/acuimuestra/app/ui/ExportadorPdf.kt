package com.acuimuestra.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.acuimuestra.app.data.model.analisis
import com.acuimuestra.app.data.model.codigoMuestra
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.data.model.MuestraResumen
import java.io.File
import com.acuimuestra.app.ui.screens.miles
import com.acuimuestra.app.ui.documento.Alineacion
import com.acuimuestra.app.ui.documento.Columna
import com.acuimuestra.app.ui.documento.Documento
import com.acuimuestra.app.ui.documento.Estilo
import com.acuimuestra.app.ui.documento.Kpi
import com.acuimuestra.app.ui.documento.Op
import com.acuimuestra.app.ui.documento.PdfAndroid

data class ResumenPdf(
    val muestras: List<MuestraResumen>,
    val totalIndividuos: Int,
    val promedioConteo: Int,
    val porEstado: Map<EstadoRevision, Int> = emptyMap(),
    val conAnalisisIa: Int = 0,
    val cholgaPromedio: Double? = null
)

object ExportadorPdf {
    fun resumen(muestras: List<MuestraResumen>): ResumenPdf {
        val ordenadas = muestras.sortedBy { it.fechaHora }
        val analisis = ordenadas.mapNotNull { it.analisis }
        val total = ordenadas.sumOf { it.conteo }
        return ResumenPdf(
            muestras = ordenadas,
            totalIndividuos = total,
            promedioConteo = if (ordenadas.isEmpty()) 0 else total / ordenadas.size,
            porEstado = ordenadas.groupingBy { it.estado }.eachCount(),
            conAnalisisIa = analisis.size,
            cholgaPromedio = if (analisis.isEmpty()) null
            else Math.round(analisis.map { it.porcentajeCholga }.average() * 10) / 10.0
        )
    }

    fun maquetar(muestras: List<MuestraResumen>, medir: (String, Estilo) -> Float, generado: String): List<List<Op>> {
        val datos = resumen(muestras)
        val periodo = if (datos.muestras.isEmpty()) "Sin muestras"
        else "${datos.muestras.first().fechaHora.comoFechaHora().substringBefore(' ')} a ${datos.muestras.last().fechaHora.comoFechaHora().substringBefore(' ')}"
        val d = Documento("Registro de muestras", "Período: $periodo", generado, medir)
        d.kpis(listOf(
            Kpi("Muestras", "${datos.muestras.size}"),
            Kpi("Individuos contados", miles(datos.totalIndividuos)),
            Kpi("Promedio por muestra", "${datos.promedioConteo}", "ind."),
            Kpi("Validadas", "${datos.porEstado[EstadoRevision.VALIDADO] ?: 0}")
        ))
        d.datos(listOfNotNull(
            "Estado de revisión" to EstadoRevision.entries.filter { (datos.porEstado[it] ?: 0) > 0 }
                .joinToString(", ") { "${it.etiqueta()}: ${datos.porEstado[it]}" }.ifBlank { "—" },
            datos.cholgaPromedio?.let {
                "Verificación automática" to "${datos.conAnalisisIa} muestras analizadas; cholga promedio " +
                    String.format(java.util.Locale.forLanguageTag("es-CL"), "%.1f", it) + " %"
            }
        ))
        d.seccion("Muestras registradas")
        d.tabla(
            listOf(Columna("Código", 58f), Columna("Fecha y hora", 78f), Columna("Centro", 84f), Columna("Tren", 40f),
                Columna("Línea", 50f), Columna("Tramo cm", 46f, Alineacion.DERECHA), Columna("Conteo", 42f, Alineacion.DERECHA),
                Columna("Ind./m", 42f, Alineacion.DERECHA), Columna("Estado", 62f)),
            datos.muestras.map { m ->
                listOf(codigoMuestra(m.uuid), m.fechaHora.comoFechaHora(), m.centroNombre, m.trenNombre, m.lineaNombre,
                    "${m.tramoCm}", "${m.conteo}", densidadTexto(m.conteo, m.tramoCm).removeSuffix(" ind/m"), m.estado.etiqueta())
            },
            total = listOf("Total", "", "", "", "", "", miles(datos.totalIndividuos), "", "")
        )
        val conObs = datos.muestras.filter { it.observaciones.isNotBlank() }
        if (conObs.isNotEmpty()) {
            d.seccion("Observaciones")
            d.datos(conObs.map { "${codigoMuestra(it.uuid)} · ${it.lineaNombre}" to it.observaciones.trim() })
        }
        return d.cerrar()
    }

    fun generar(context: Context, muestras: List<MuestraResumen>): File {
        val paginas = maquetar(muestras, PdfAndroid.medir, System.currentTimeMillis().comoFechaHora())
        return PdfAndroid.escribir(context, paginas, File(File(context.cacheDir, "exportes"), "muestras_${System.currentTimeMillis()}.pdf"))
    }
}

fun compartirPdf(context: Context, archivo: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Muestras validadas AcuiMuestra")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Exportar PDF"))
}