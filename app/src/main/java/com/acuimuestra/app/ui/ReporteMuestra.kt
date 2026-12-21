package com.acuimuestra.app.ui

import com.acuimuestra.app.ui.components.avisosMetodologia
import com.acuimuestra.app.ui.components.indicadores
import com.acuimuestra.app.ui.components.lineasMetodologia
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.data.model.MuestraDetalle
import com.acuimuestra.app.data.model.analisis
import com.acuimuestra.app.data.model.codigoMuestra
import com.acuimuestra.app.data.local.PosicionGps
import com.acuimuestra.app.ui.screens.textoPosicion
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.vision.MedicionFoto
import com.acuimuestra.app.vision.MedidaGuardada
import com.acuimuestra.app.vision.Rango
import com.acuimuestra.app.calculo.duracionTexto
import java.io.File
import com.acuimuestra.app.ui.documento.Documento
import com.acuimuestra.app.ui.documento.Estilo
import com.acuimuestra.app.ui.documento.Kpi
import com.acuimuestra.app.ui.documento.Op
import com.acuimuestra.app.ui.documento.PdfAndroid
import java.util.Locale
import kotlin.math.roundToInt

data class SeccionReporte(val titulo: String, val datos: List<Pair<String, String>>)

object ReporteMuestra {

    fun secciones(m: MuestraDetalle): List<SeccionReporte> {
        val lat = m.latitud
        val lon = m.longitud
        val ia = m.analisis
        val medidas = MedicionFoto.decodificar(m.medicionFoto)
        val estimacion = MedicionFoto.estimar(m.conteo, m.pesoGramos ?: m.pesoEstimadoG, m.pesoTotalKg, m.enTallaPct)
        return listOfNotNull(
            SeccionReporte(
                "Identificación", listOf(
                    "Código" to codigoMuestra(m.uuid),
                    "Estado" to m.estado.etiqueta(),
                    "Prioridad" to if (m.urgente) "Urgente" else "Normal",
                    "Fecha y hora" to m.fechaHora.comoFechaHora() +
                        if (m.horaVerificada) " (hora de red)" else " (hora del dispositivo, no verificada)"
                )
            ),
            SeccionReporte(
                "Ubicación", listOf(
                    "Centro de cultivo" to m.centroNombre,
                    "Tren · Línea" to "${m.trenNombre} · ${m.lineaNombre}",
                    "Coordenadas GPS" to if (lat != null && lon != null)
                        textoPosicion(PosicionGps(lat, lon, m.precisionGpsM)) else "Sin GPS",
                ) + if (lat != null && lon != null) listOf("Mapa" to enlaceMapa(lat, lon)) else emptyList()
            ),
            SeccionReporte(
                "Medición", listOfNotNull(
                    "Tramo muestreado" to "${m.tramoCm} cm",
                    "Conteo" to "${m.conteo} individuos",
                    m.conteoMarcado?.let { "Conteo asistido" to "$it marcas sobre la foto" },
                    "Densidad" to densidadTexto(m.conteo, m.tramoCm),
                    "Calibre promedio" to (m.calibrePromedioMm?.let { "${decimal(it)} mm" } ?: "No registrado"),
                    if (m.calibreMinMm != null && m.calibreMaxMm != null)
                        "Calibre mín – máx" to "${decimal(m.calibreMinMm)} – ${decimal(m.calibreMaxMm)} mm" else null,
                    m.enTallaPct?.let { "En talla (50–60 mm)" to "$it %" },
                    medidas.takeIf { it.isNotEmpty() }?.let { lista ->
                        "Calibre por rango (mm)" to AnalisisFoto.RANGOS.zip(MedicionFoto.distribucion(lista))
                            .joinToString(" · ") { (rango, n) -> "$rango: $n" } + " (${lista.size} medidos)"
                    },
                    "Peso muestra" to (m.pesoGramos?.let { "${decimal(it)} g" } ?: "No registrado"),
                    m.pesoEstimadoG?.let { "Peso estimado por calibre" to "${decimal(it)} g" },
                    m.duracionSeg?.let { "Tiempo de registro" to duracionTexto(it) },
                    m.fotosExtra?.let { extra -> "Fotografías" to "${extra.lines().size + 1} fotos" },
                    "Observaciones" to m.observaciones.ifBlank { "Sin observaciones" }
                )
            ),
            m.indicadores().let { i ->
                val lineas = lineasMetodologia(i) + avisosMetodologia(i).map { "Aviso" to it }
                if (lineas.isEmpty()) null else SeccionReporte("Indicadores del muestreo", lineas)
            },
            estimacion?.let { e ->
                SeccionReporte(
                    "Estimación por peso", listOfNotNull(
                        "Choritos por kg" to "${e.porKg}",
                        e.total?.let { "Total estimado" to "$it choritos en ${decimal(m.pesoTotalKg ?: 0.0)} kg" },
                        e.enTalla?.let { "En talla estimados" to "$it choritos" }
                    )
                )
            },
            SeccionReporte(
                "Responsables", listOfNotNull(
                    "Registrada por" to m.operadorNombre,
                    "Revisada por" to (m.revisorNombre ?: "Pendiente de revisión"),
                    "Resultado" to resultado(m.estado),
                    m.comentarioSupervisor?.let { "Comentario del supervisor" to it }
                )
            ),
            ia?.let { a ->
                SeccionReporte(
                    "Verificación automática", listOfNotNull(
                        "Conteo del detector" to "${a.conteoReferencia} choritos",
                        a.diferenciaPorcentaje(m.conteo)?.let { "Diferencia con el operador" to "${decimal(it)} %" },
                        a.recomendacion?.let { "Recomendación" to it },
                        "Analizado" to listOfNotNull(a.analizadoPor, a.fecha.takeIf { it > 0 }?.comoFechaHora(), a.modelo)
                            .joinToString(" · ")
                    )
                )
            }
        )
    }

    private fun resultado(estado: EstadoRevision) = when (estado) {
        EstadoRevision.VALIDADO -> "Validada"
        EstadoRevision.OBSERVADO -> "Observada: debe corregirse"
        EstadoRevision.DESCARTADO -> "Descartada"
        EstadoRevision.CORREGIDO -> "Corregida, en espera de revisión"
        else -> "En espera de revisión"
    }

    private fun decimal(valor: Double) = String.format(Locale.forLanguageTag("es-CL"), "%.1f", valor)

    const val LEYENDA_CALIBRE = "Recuadro verde: en talla (50–60 mm); amarillo: bajo talla (< 50 mm); rojo: sobre talla (> 60 mm). La cifra indica el largo en mm."

    fun maquetar(m: MuestraDetalle, medir: (String, Estilo) -> Float, generado: String, foto: Pair<Int, Int>?): List<List<Op>> {
        val d = Documento(
            "Reporte de muestra",
            "N° ${codigoMuestra(m.uuid)} · ${m.fechaHora.comoFechaHora()}",
            generado, medir
        )
        val i = m.indicadores()
        d.kpis(listOfNotNull(
            Kpi("Conteo", "${m.conteo}", "ind."),
            Kpi("Densidad", densidadTexto(m.conteo, m.tramoCm).removeSuffix(" ind/m"), "ind/m"),
            Kpi("Calibre promedio", m.calibrePromedioMm?.let { decimal(it) } ?: "—", "mm"),
            Kpi("En talla", m.enTallaPct?.toString() ?: "—", "%")
        ))
        if (foto != null) {
            d.figura(1, foto.first, foto.second, ALTO_FOTO, "Fotografía de la muestra con el calibre de cada individuo. $LEYENDA_CALIBRE")
        }
        secciones(m).forEach { s ->
            d.seccion(s.titulo, minOf(40f + s.datos.size * 22f, 260f))
            d.datos(s.datos.filter { it.first != "Aviso" })
            s.datos.filter { it.first == "Aviso" }.forEach { d.alerta(it.second) }
        }
        if (i.vacio && m.pesoGramos == null) d.nota("Sin datos de peso ni desprendimiento registrados para esta muestra.")
        d.firmas(listOf("Operador de muestreo" to m.operadorNombre, "Supervisor" to (m.revisorNombre ?: " ")))
        return d.cerrar()
    }

    fun generar(context: Context, m: MuestraDetalle): File {
        val foto = cargarFoto(context, m.fotoUri)
        val paginas = maquetar(m, PdfAndroid.medir, System.currentTimeMillis().comoFechaHora(), foto?.let { it.width to it.height })
        val archivo = File(File(context.cacheDir, "exportes"), "muestra_${codigoMuestra(m.uuid)}.pdf")
        try {
            return PdfAndroid.escribir(context, paginas, archivo, mapOf(1 to { c: Canvas, r: RectF ->
                foto?.let { c.drawBitmap(it, null, r, Paint(Paint.FILTER_BITMAP_FLAG)) }
                dibujarCalibres(c, r, MedicionFoto.decodificar(m.medicionFoto))
            }))
        } finally {
            foto?.recycle()
        }
    }

    private const val ALTO_FOTO = 300f

    internal fun dibujarCalibres(lienzo: Canvas, area: RectF, medidas: List<MedidaGuardada>) {
        val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f }
        val fondo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC05131F.toInt() }
        val texto = pincel(6.5f, 0, true)
        medidas.forEach { m ->
            val color = when (m.rango) {
                Rango.CHICO -> 0xFFFFC857.toInt()
                Rango.EN_TALLA -> 0xFF2EE6C5.toInt()
                Rango.GRANDE -> 0xFFFF6B6B.toInt()
            }
            val caja = RectF(
                area.left + m.x1 * area.width(), area.top + m.y1 * area.height(),
                area.left + m.x2 * area.width(), area.top + m.y2 * area.height()
            )
            borde.color = color
            lienzo.drawRect(caja, borde)
            m.eje?.let { e ->
                lienzo.drawLine(
                    area.left + e.ax * area.width(), area.top + e.ay * area.height(),
                    area.left + e.bx * area.width(), area.top + e.by * area.height(),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeWidth = 1.8f }
                )
            }
            val etiqueta = "${m.largoMm.roundToInt()}"
            val w = texto.measureText(etiqueta) + 4f
            val top = if (caja.top - 9f >= area.top) caja.top - 9f else caja.top
            lienzo.drawRoundRect(RectF(caja.left, top, caja.left + w, top + 9f), 2f, 2f, fondo)
            texto.color = color
            lienzo.drawText(etiqueta, caja.left + 2f, top + 7f, texto)
        }
    }

    internal fun cargarFoto(context: Context, fotoUri: String?): Bitmap? = runCatching {
        if (fotoUri.isNullOrBlank()) return null
        val uri = Uri.parse(fotoUri)
        val abrir = {
            if (uri.scheme.isNullOrEmpty()) File(fotoUri).inputStream()
            else context.contentResolver.openInputStream(uri)
        }
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        abrir()?.use { BitmapFactory.decodeStream(it, null, limites) }
        var muestreo = 1
        while (maxOf(limites.outWidth, limites.outHeight) / (muestreo * 2) >= 1400) muestreo *= 2
        val bitmap = abrir()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestreo }) }
            ?: return null
        val grados = abrir()?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (grados == 0f) bitmap
        else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(grados) }, true)
            .also { if (it !== bitmap) bitmap.recycle() }
    }.getOrNull()

    private fun pincel(tamano: Float, colorTexto: Int, negrita: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamano
            color = colorTexto
            if (negrita) typeface = Typeface.DEFAULT_BOLD
        }
}

fun compartirReporte(context: Context, archivo: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Reporte de muestra AcuiMuestra")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Descargar o compartir reporte"))
}
