package com.acuimuestra.app.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.acuimuestra.app.calculo.Jornada
import com.acuimuestra.app.calculo.ResumenJornada
import com.acuimuestra.app.calculo.duracionTexto
import com.acuimuestra.app.data.model.MuestraDetalle
import com.acuimuestra.app.data.model.MuestraResumen
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.vision.MedicionFoto
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReporteJornada {
    private const val ANCHO = 595
    private const val ALTO = 842
    private const val MARGEN = 36f
    private const val FILA = 18f
    private const val ALTO_FOTO = 520f
    private val AZUL = 0xFF0277BD.toInt()
    private val AZUL_PROFUNDO = 0xFF01344F.toInt()
    private val TEXTO = 0xFF1B1F23.toInt()
    private val GRIS = 0xFF5B6B78.toInt()
    private val FONDO = 0xFFEAF2F8.toInt()
    private val BLANCO = 0xFFFFFFFF.toInt()
    private val local = Locale.forLanguageTag("es-CL")

    fun indicadores(r: ResumenJornada): List<Pair<String, String>> = listOf(
        "Muestras" to "${r.muestras}",
        "Choritos contados" to "${r.choritos}",
        "Calibre promedio" to (r.calibreMm?.let { "${decimal(it)} mm" } ?: "—"),
        "En talla (50–60 mm)" to (r.enTallaPct?.let { "$it %" } ?: "—"),
        "Choritos por kg" to (r.porKg?.toString() ?: "—"),
        "Tiempo por muestra" to duracionTexto(r.tiempoSeg),
        "Muestras por hora" to (r.porHora?.toString() ?: "—"),
        "Horario" to if (r.inicio != null && r.fin != null) "${hora(r.inicio)} a ${hora(r.fin)}" else "—"
    )

    private fun decimal(v: Double) = String.format(local, "%.1f", v)
    private fun hora(m: Long) = SimpleDateFormat("HH:mm", local).format(Date(m))

    fun datosMuestra(m: MuestraDetalle): List<Pair<String, String>> {
        val medidas = MedicionFoto.decodificar(m.medicionFoto)
        val peso = m.pesoGramos?.let { "${it.toInt()} g" } ?: m.pesoEstimadoG?.let { "${it.toInt()} g (estimado por calibre)" }
        val porKg = (m.pesoGramos ?: m.pesoEstimadoG)?.takeIf { it > 0 && m.conteo > 0 }?.let { Math.round(m.conteo / (it / 1000.0)) }
        return listOfNotNull(
            "Conteo" to "${m.conteo} choritos",
            m.calibrePromedioMm?.let { c ->
                "Calibre" to "${decimal(c)} mm" +
                    if (m.calibreMinMm != null && m.calibreMaxMm != null) " (${decimal(m.calibreMinMm)}–${decimal(m.calibreMaxMm)} mm)" else ""
            },
            m.enTallaPct?.let { "En talla (50–60 mm)" to "$it %" },
            medidas.takeIf { it.isNotEmpty() }?.let { lista ->
                "Por rango (mm)" to AnalisisFoto.RANGOS.zip(MedicionFoto.distribucion(lista)).joinToString(" · ") { (r, n) -> "$r: $n" }
            },
            peso?.let { "Peso" to it },
            porKg?.let { "Choritos por kg" to "$it" },
            m.duracionSeg?.let { "Tiempo de registro" to duracionTexto(it) },
            "Operador" to m.operadorNombre,
            "Estado" to m.estado.etiqueta() + if (m.urgente) " · urgente" else "",
            m.observaciones.takeIf { it.isNotBlank() }?.let { "Observaciones" to it }
        )
    }

    fun generar(context: Context, dia: Long, muestras: List<MuestraResumen>, detalles: List<MuestraDetalle> = emptyList()): File {
        val r = Jornada.resumir(muestras)
        val documento = PdfDocument()
        var numero = 1
        var pagina = documento.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, numero).create())
        var lienzo = pagina.canvas
        val titulo = pincel(19f, AZUL_PROFUNDO, true)
        val sub = pincel(10f, GRIS)
        val seccion = pincel(12f, AZUL, true)
        val texto = pincel(9f, TEXTO)
        val enc = pincel(8.5f, BLANCO, true)
        val valorGrande = pincel(15f, AZUL_PROFUNDO, true)
        val ancho = ANCHO - 2 * MARGEN

        lienzo.drawText("AcuiMuestra · Resumen de la jornada", MARGEN, MARGEN + 18f, titulo)
        lienzo.drawText(
            SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", local).format(Date(dia)).replaceFirstChar { it.uppercase() },
            MARGEN, MARGEN + 36f, sub
        )
        var y = MARGEN + 56f
        val ind = indicadores(r)
        val col = ancho / 4
        ind.forEachIndexed { i, (e, v) ->
            val x = MARGEN + (i % 4) * col
            val yy = y + (i / 4) * 46f
            lienzo.drawRoundRect(x + 2f, yy, x + col - 4f, yy + 40f, 6f, 6f, Paint().apply { color = FONDO })
            lienzo.drawText(e, x + 8f, yy + 14f, sub)
            lienzo.drawText(v, x + 8f, yy + 33f, valorGrande)
        }
        y += 2 * 46f + 14f

        fun nuevaPagina() {
            documento.finishPage(pagina)
            numero++
            pagina = documento.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, numero).create())
            lienzo = pagina.canvas
            y = MARGEN
        }

        fun tabla(tituloTabla: String, columnas: List<Pair<String, Float>>, filas: List<List<String>>) {
            if (y > ALTO - MARGEN - 80f) nuevaPagina()
            lienzo.drawText(tituloTabla, MARGEN, y + 12f, seccion)
            y += 20f
            fun encabezado() {
                lienzo.drawRect(MARGEN, y, MARGEN + ancho, y + FILA, Paint().apply { color = AZUL })
                var x = MARGEN + 4f
                columnas.forEach { (t, w) -> lienzo.drawText(t, x, y + 12.5f, enc); x += w }
                y += FILA
            }
            encabezado()
            filas.forEachIndexed { n, valores ->
                if (y + FILA > ALTO - MARGEN) { nuevaPagina(); encabezado() }
                if (n % 2 == 1) lienzo.drawRect(MARGEN, y, MARGEN + ancho, y + FILA, Paint().apply { color = FONDO })
                var x = MARGEN + 4f
                valores.zip(columnas).forEach { (v, c) ->
                    val corto = TextUtils.ellipsize(v, texto, c.second - 6f, TextUtils.TruncateAt.END).toString()
                    lienzo.drawText(corto, x, y + 12.5f, texto)
                    x += c.second
                }
                y += FILA
            }
            y += 14f
        }

        tabla(
            "Por línea",
            listOf("Centro" to 110f, "Tren" to 60f, "Línea" to 70f, "Muestras" to 50f, "Choritos" to 50f,
                "Calibre" to 50f, "En talla" to 45f, "Por kg" to 40f, "Tiempo" to 48f),
            r.lineas.map {
                listOf(it.centro, it.tren, it.linea, "${it.muestras}", "${it.choritos}",
                    it.calibreMm?.let { c -> "${decimal(c)} mm" } ?: "—", it.enTallaPct?.let { t -> "$t %" } ?: "—",
                    it.porKg?.toString() ?: "—", duracionTexto(it.tiempoSeg))
            }
        )
        tabla(
            "Muestras",
            listOf("Hora" to 40f, "Tren" to 60f, "Línea" to 70f, "Conteo" to 45f, "Calibre" to 55f,
                "En talla" to 45f, "Peso" to 70f, "Por kg" to 40f, "Tiempo" to 48f, "Estado" to 50f),
            muestras.sortedBy { it.fechaHora }.map { m ->
                listOf(hora(m.fechaHora), m.trenNombre, m.lineaNombre, "${m.conteo}",
                    m.calibrePromedioMm?.let { "${decimal(it)} mm" } ?: "—", m.enTallaPct?.let { "$it %" } ?: "—",
                    m.pesoGramos?.let { "${it.toInt()} g" } ?: m.pesoEstimadoG?.let { "~${it.toInt()} g (est.)" } ?: "—",
                    Jornada.porKg(m)?.let { "${Math.round(it)}" } ?: "—", duracionTexto(m.duracionSeg), m.estado.etiqueta())
            }
        )
        lienzo.drawText("Generado el ${System.currentTimeMillis().comoFechaHora()} con AcuiMuestra", MARGEN, ALTO - 18f, sub)

        val etiqueta = pincel(9.5f, GRIS)
        val valor = pincel(10f, TEXTO)
        val orden = detalles.sortedBy { it.fechaHora }
        orden.forEachIndexed { i, m ->
            nuevaPagina()
            lienzo.drawText("Muestra ${i + 1} de ${orden.size} · ${hora(m.fechaHora)}", MARGEN, y + 18f, titulo)
            lienzo.drawText("${m.centroNombre} · ${m.trenNombre} · ${m.lineaNombre}", MARGEN, y + 36f, sub)
            y += 50f
            val foto = ReporteMuestra.cargarFoto(context, m.fotoUri)
            if (foto != null) {
                val escala = minOf(ancho / foto.width, ALTO_FOTO / foto.height)
                val w = foto.width * escala
                val h = foto.height * escala
                val izquierda = MARGEN + (ancho - w) / 2
                lienzo.drawRect(MARGEN, y, MARGEN + ancho, y + h, Paint().apply { color = FONDO })
                lienzo.drawBitmap(foto, null, RectF(izquierda, y, izquierda + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG))
                foto.recycle()
                ReporteMuestra.dibujarCalibres(lienzo, RectF(izquierda, y, izquierda + w, y + h), MedicionFoto.decodificar(m.medicionFoto))
                y += h + 16f
            } else {
                lienzo.drawText("Sin fotografía", MARGEN, y + 12f, sub)
                y += 26f
            }
            datosMuestra(m).forEach { (e, v) ->
                if (y + FILA > ALTO - MARGEN) return@forEach
                lienzo.drawText(e, MARGEN, y + 12f, etiqueta)
                val corto = TextUtils.ellipsize(v, valor, ancho - 140f, TextUtils.TruncateAt.END).toString()
                lienzo.drawText(corto, MARGEN + 140f, y + 12f, valor)
                y += FILA
            }
        }
        documento.finishPage(pagina)

        val carpeta = File(context.cacheDir, "exportes").apply { mkdirs() }
        val archivo = File(carpeta, "jornada_${SimpleDateFormat("yyyy-MM-dd", local).format(Date(dia))}.pdf")
        try {
            archivo.outputStream().use { documento.writeTo(it) }
        } finally {
            documento.close()
        }
        return archivo
    }

    private fun pincel(tamano: Float, colorTexto: Int, negrita: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamano
            color = colorTexto
            if (negrita) typeface = Typeface.DEFAULT_BOLD
        }
}
