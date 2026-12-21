package com.acuimuestra.app.ui

import com.acuimuestra.app.ui.components.avisosMetodologia
import com.acuimuestra.app.ui.components.indicadores
import com.acuimuestra.app.ui.components.lineasMetodologia
import android.content.Context
import android.graphics.Canvas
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
import com.acuimuestra.app.ui.screens.miles
import com.acuimuestra.app.ui.documento.Alineacion
import com.acuimuestra.app.ui.documento.Columna
import com.acuimuestra.app.ui.documento.Documento
import com.acuimuestra.app.ui.documento.Estilo
import com.acuimuestra.app.ui.documento.Kpi
import com.acuimuestra.app.ui.documento.Op
import com.acuimuestra.app.ui.documento.Paleta
import com.acuimuestra.app.ui.documento.PdfAndroid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReporteJornada {
    private const val ANCHO = 595
    private const val ALTO = 842
    private const val MARGEN = 36f
    private const val FILA = 18f
    private const val ALTO_FOTO = 470f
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
            *m.indicadores().let { i -> lineasMetodologia(i).filter { it.first != "Talla promedio" || i.desviacionMm != null } }.toTypedArray(),
            "Operador" to m.operadorNombre,
            "Estado" to m.estado.etiqueta() + if (m.urgente) " · urgente" else "",
            m.observaciones.takeIf { it.isNotBlank() }?.let { "Observaciones" to it }
        )
    }

    fun maquetar(
        dia: Long,
        muestras: List<MuestraResumen>,
        detalles: List<MuestraDetalle>,
        medir: (String, Estilo) -> Float,
        generado: String,
        fotos: Map<Long, Pair<Int, Int>>
    ): List<List<Op>> {
        val r = Jornada.resumir(muestras)
        val fecha = SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", local).format(Date(dia)).replaceFirstChar { it.uppercase() }
        val d = Documento("Informe de jornada de muestreo", fecha, generado, medir)
        val centros = muestras.map { it.centroNombre }.distinct()
        d.datos(listOf(
            "Centro de cultivo" to centros.joinToString(", ").ifBlank { "—" },
            "Operadores" to muestras.map { it.operadorNombre }.distinct().joinToString(", ").ifBlank { "—" },
            "Horario de muestreo" to if (r.inicio != null && r.fin != null) "${hora(r.inicio)} a ${hora(r.fin)} h" else "—"
        ))
        d.seccion("Resumen de resultados")
        d.kpis(listOf(
            Kpi("Muestras", "${r.muestras}"),
            Kpi("Individuos contados", miles(r.choritos)),
            Kpi("Calibre promedio", r.calibreMm?.let { decimal(it) } ?: "—", "mm"),
            Kpi("En talla 50–60 mm", r.enTallaPct?.toString() ?: "—", "%"),
            Kpi("Individuos por kg", r.porKg?.toString() ?: "—"),
            Kpi("Tiempo por muestra", duracionTexto(r.tiempoSeg)),
            Kpi("Muestras por hora", r.porHora?.toString() ?: "—"),
            Kpi("Líneas muestreadas", "${r.lineas.size}")
        ))
        d.seccion("Resultados por línea")
        d.tabla(
            listOf(Columna("Centro", 96f), Columna("Tren", 44f), Columna("Línea", 52f),
                Columna("Muestras", 48f, Alineacion.DERECHA), Columna("Individuos", 52f, Alineacion.DERECHA),
                Columna("Calibre (mm)", 56f, Alineacion.DERECHA), Columna("En talla (%)", 54f, Alineacion.DERECHA),
                Columna("Ind./kg", 42f, Alineacion.DERECHA), Columna("Tiempo", 62f, Alineacion.DERECHA)),
            r.lineas.map {
                listOf(it.centro, it.tren, it.linea, "${it.muestras}", "${it.choritos}",
                    it.calibreMm?.let { c -> decimal(c) } ?: "—", it.enTallaPct?.toString() ?: "—",
                    it.porKg?.toString() ?: "—", duracionTexto(it.tiempoSeg))
            },
            total = listOf("Total jornada", "", "", "${r.muestras}", "${r.choritos}",
                r.calibreMm?.let { decimal(it) } ?: "—", r.enTallaPct?.toString() ?: "—", r.porKg?.toString() ?: "—",
                duracionTexto(r.tiempoSeg))
        )
        d.seccion("Detalle de muestras")
        d.tabla(
            listOf(Columna("N°", 24f, Alineacion.DERECHA), Columna("Hora", 36f), Columna("Tren", 52f), Columna("Línea", 56f),
                Columna("Conteo", 42f, Alineacion.DERECHA), Columna("Calibre (mm)", 56f, Alineacion.DERECHA),
                Columna("En talla (%)", 54f, Alineacion.DERECHA), Columna("Peso (g)", 58f, Alineacion.DERECHA),
                Columna("Ind./kg", 42f, Alineacion.DERECHA), Columna("Estado", 62f)),
            muestras.sortedBy { it.fechaHora }.mapIndexed { n, m ->
                listOf("${n + 1}", hora(m.fechaHora), m.trenNombre, m.lineaNombre, "${m.conteo}",
                    m.calibrePromedioMm?.let { decimal(it) } ?: "—", m.enTallaPct?.toString() ?: "—",
                    m.pesoGramos?.let { "${it.toInt()}" } ?: m.pesoEstimadoG?.let { "${it.toInt()}*" } ?: "—",
                    Jornada.porKg(m)?.let { "${Math.round(it)}" } ?: "—", m.estado.etiqueta())
            }
        )
        if (muestras.any { it.pesoGramos == null && it.pesoEstimadoG != null }) {
            d.nota("* Peso estimado a partir del calibre (sin balanza).")
        }
        d.firmas(listOf("Responsable de muestreo" to " ", "Supervisor" to " "))

        val orden = detalles.sortedBy { it.fechaHora }
        if (orden.isNotEmpty()) {
            d.nuevaPagina()
            d.seccion("Registro fotográfico por muestra")
        }
        orden.forEachIndexed { n, m ->
            if (n > 0) d.nuevaPagina()
            d.parrafo("Muestra ${n + 1} de ${orden.size} — ${hora(m.fechaHora)} h · ${m.centroNombre} · ${m.trenNombre} · ${m.lineaNombre}",
                Estilo(10f, Paleta.TINTA, negrita = true))
            fotos[m.id]?.let { (w, h) -> d.figura(m.id.toInt(), w, h, ALTO_FOTO, "Muestra ${n + 1}. ${ReporteMuestra.LEYENDA_CALIBRE}") }
            d.datos(datosMuestra(m))
        }
        return d.cerrar()
    }

    fun generar(context: Context, dia: Long, muestras: List<MuestraResumen>, detalles: List<MuestraDetalle> = emptyList()): File {
        val tamanos = HashMap<Long, Pair<Int, Int>>()
        detalles.forEach { m ->
            ReporteMuestra.cargarFoto(context, m.fotoUri)?.let { tamanos[m.id] = it.width to it.height; it.recycle() }
        }
        val paginas = maquetar(dia, muestras, detalles, PdfAndroid.medir, System.currentTimeMillis().comoFechaHora(), tamanos)
        val imagenes = detalles.filter { it.id in tamanos }.associate { m ->
            m.id.toInt() to { c: Canvas, r: RectF ->
                ReporteMuestra.cargarFoto(context, m.fotoUri)?.let { b ->
                    c.drawBitmap(b, null, r, Paint(Paint.FILTER_BITMAP_FLAG)); b.recycle()
                }
                ReporteMuestra.dibujarCalibres(c, r, MedicionFoto.decodificar(m.medicionFoto))
            }
        }
        val archivo = File(File(context.cacheDir, "exportes"), "jornada_${SimpleDateFormat("yyyy-MM-dd", local).format(Date(dia))}.pdf")
        return PdfAndroid.escribir(context, paginas, archivo, imagenes)
    }

    private fun pincel(tamano: Float, colorTexto: Int, negrita: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamano
            color = colorTexto
            if (negrita) typeface = Typeface.DEFAULT_BOLD
        }
}
