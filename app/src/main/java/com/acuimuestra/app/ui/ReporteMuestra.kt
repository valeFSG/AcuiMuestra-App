package com.acuimuestra.app.ui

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

    private const val ANCHO = 595
    private const val ALTO = 842
    private const val MARGEN = 40f
    private const val ALTO_FOTO = 300f
    private val AZUL = 0xFF0277BD.toInt()
    private val AZUL_PROFUNDO = 0xFF01344F.toInt()
    private val TEXTO = 0xFF1B1F23.toInt()
    private val GRIS = 0xFF5B6B78.toInt()
    private val FONDO = 0xFFEAF2F8.toInt()
    private val ROJO = 0xFFC62828.toInt()

    fun generar(context: Context, m: MuestraDetalle): File {
        val documento = PdfDocument()
        var numero = 1
        var pagina = documento.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, numero).create())
        var lienzo = pagina.canvas
        val ancho = ANCHO - 2 * MARGEN
        val columna = 150f

        val titulo = pincel(20f, AZUL_PROFUNDO, true)
        val sub = pincel(10f, GRIS)
        val seccion = pincel(12f, AZUL, true)
        val etiqueta = pincel(9.5f, GRIS)
        val valor = pincel(10f, TEXTO)
        val chip = pincel(9f, 0xFFFFFFFF.toInt(), true)

        lienzo.drawText("AcuiMuestra · Reporte de muestra", MARGEN, MARGEN + 20f, titulo)
        lienzo.drawText(
            "Muestra ${codigoMuestra(m.uuid)} · ${m.centroNombre} · ${m.trenNombre} · ${m.lineaNombre}",
            MARGEN, MARGEN + 38f, sub
        )
        var x = MARGEN
        listOfNotNull(m.estado.etiqueta() to AZUL, if (m.urgente) "URGENTE" to ROJO else null).forEach { (t, c) ->
            val w = chip.measureText(t) + 16f
            lienzo.drawRoundRect(RectF(x, MARGEN + 46f, x + w, MARGEN + 62f), 8f, 8f, Paint().apply { color = c })
            lienzo.drawText(t, x + 8f, MARGEN + 58f, chip)
            x += w + 6f
        }
        var y = MARGEN + 76f

        val foto = cargarFoto(context, m.fotoUri)
        if (foto != null) {
            val escala = minOf(ancho / foto.width, ALTO_FOTO / foto.height)
            val w = foto.width * escala
            val h = foto.height * escala
            val izquierda = MARGEN + (ancho - w) / 2
            lienzo.drawRect(MARGEN, y, MARGEN + ancho, y + h, Paint().apply { color = FONDO })
            lienzo.drawBitmap(foto, null, RectF(izquierda, y, izquierda + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG))
            foto.recycle()
            dibujarCalibres(lienzo, RectF(izquierda, y, izquierda + w, y + h), MedicionFoto.decodificar(m.medicionFoto))
            y += h + 18f
        } else {
            lienzo.drawText("Fotografía no disponible en este dispositivo", MARGEN, y + 12f, sub)
            y += 30f
        }

        for (s in secciones(m)) {
            if (y > ALTO - MARGEN - 60f) {
                documento.finishPage(pagina)
                numero++
                pagina = documento.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, numero).create())
                lienzo = pagina.canvas
                y = MARGEN
            }
            lienzo.drawText(s.titulo, MARGEN, y + 12f, seccion)
            lienzo.drawLine(MARGEN, y + 17f, MARGEN + ancho, y + 17f, Paint().apply { color = FONDO; strokeWidth = 1.5f })
            y += 26f
            for ((e, v) in s.datos) {
                val bloque = StaticLayout.Builder.obtain(v, 0, v.length, valor, (ancho - columna).toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                if (y + bloque.height > ALTO - MARGEN - 20f) {
                    documento.finishPage(pagina)
                    numero++
                    pagina = documento.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, numero).create())
                    lienzo = pagina.canvas
                    y = MARGEN
                }
                lienzo.drawText(e, MARGEN, y + 10f, etiqueta)
                lienzo.save()
                lienzo.translate(MARGEN + columna, y)
                bloque.draw(lienzo)
                lienzo.restore()
                y += maxOf(bloque.height.toFloat(), 14f) + 6f
            }
            y += 8f
        }
        val pie = "Generado el ${System.currentTimeMillis().comoFechaHora()} con AcuiMuestra"
        lienzo.drawText(pie, MARGEN, ALTO - 20f, sub)
        documento.finishPage(pagina)

        val carpeta = File(context.cacheDir, "exportes").apply { mkdirs() }
        val archivo = File(carpeta, "muestra_${codigoMuestra(m.uuid)}.pdf")
        try {
            archivo.outputStream().use { documento.writeTo(it) }
        } finally {
            documento.close()
        }
        return archivo
    }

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
