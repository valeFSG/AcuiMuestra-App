package com.acuimuestra.app.ui

import com.acuimuestra.app.ui.components.lineasForma
import com.acuimuestra.app.ui.components.forma
import com.acuimuestra.app.ui.documento.Alineacion
import com.acuimuestra.app.ui.documento.Columna
import com.acuimuestra.app.ui.components.filasEvolucion
import com.acuimuestra.app.ui.components.lineasBalance
import com.acuimuestra.app.ui.components.balance
import com.acuimuestra.app.calculo.Rendimiento
import com.acuimuestra.app.calculo.PuntoEvolucion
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
import com.acuimuestra.app.calculo.EstadoTalla
import com.acuimuestra.app.calculo.Interpretacion
import com.acuimuestra.app.calculo.Metodologia
import com.acuimuestra.app.ui.documento.Paleta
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
        val estimacion = MedicionFoto.estimar(
            m.conteo, Metodologia.pesoEfectivo(m.pesoGramos, m.pesoEstimadoG, m.individuosPesados, m.pesoIndividuosG, m.conteo), m.pesoTotalKg, m.enTallaPct
        )
        val talla = AnalisisFoto.tallaGuardada(m.tallaCosechaMm)
        return listOfNotNull(
            SeccionReporte(
                "Identificación", listOf(
                    "Código" to codigoMuestra(m.uuid),
                    "Tipo de muestreo" to Rendimiento.tipoNormalizado(m.tipoMuestreo) + (m.cuelgaPatron?.let { " · cuelga $it" } ?: ""),
                    "Estado" to m.estado.etiqueta(),
                    "Prioridad" to if (m.urgente) "Urgente" else "Normal",
                    "Fecha y hora" to m.fechaHora.comoFechaHora() +
                        if (m.horaVerificada) " (hora de red)" else " (hora del dispositivo, no verificada)"
                )
            ),
            SeccionReporte(
                "Ubicación", listOf(
                    "Centro de cultivo" to m.centroNombre,
                    "Línea" to m.lineaNombre,
                    "Coordenadas GPS" to if (lat != null && lon != null)
                        textoPosicion(PosicionGps(lat, lon, m.precisionGpsM)) else "Sin GPS",
                ) + if (lat != null && lon != null) listOf("Mapa" to enlaceMapa(lat, lon)) else emptyList()
            ),
            SeccionReporte(
                "Medición", listOfNotNull(
                    "Tramo muestreado" to "${m.tramoCm} cm",
                    "Conteo" to "${m.conteo} individuos",
                    (m.medidos ?: medidas.size.takeIf { it > 0 })?.let { "Medidos para calibre" to "$it individuos" },
                    m.conteoMarcado?.let { "Conteo asistido" to "$it marcas sobre la foto" },
                    "Densidad" to densidadTexto(m.conteo, m.tramoCm),
                    "Calibre promedio" to (m.calibrePromedioMm?.let { "${decimal(it)} mm" } ?: "No registrado"),
                    if (m.calibreMinMm != null && m.calibreMaxMm != null)
                        "Calibre mín – máx" to "${decimal(m.calibreMinMm)} – ${decimal(m.calibreMaxMm)} mm" else null,
                    "Talla de cosecha" to "${decimal(talla / 10.0)} cm ($talla mm, según cliente)",
                    m.enTallaPct?.let { "En talla (≥ $talla mm)" to "$it %" },
                    m.calibreDesvMm?.let { "Desviación estándar" to "${decimal(it)} mm" },
                    *lineasForma(m.forma()).toTypedArray(),
                    "Peso muestra" to (m.pesoGramos?.let { "${decimal(it)} g" } ?: "No registrado"),
                    m.pesoEstimadoG?.let { "Peso estimado por calibre" to "${decimal(it)} g" },
                    (if (m.pesoGramos == null && m.pesoEstimadoG == null)
                        Metodologia.pesoEfectivo(null, null, m.individuosPesados, m.pesoIndividuosG, m.conteo) else null)
                        ?.let { "Peso estimado (peso unitario × conteo)" to "${decimal(it)} g" },
                    m.duracionSeg?.let { "Tiempo de registro" to duracionTexto(it) },
                    m.fotosExtra?.let { extra -> "Fotografías" to "${extra.lines().size + 1} fotos" },
                    "Observaciones" to m.observaciones.ifBlank { "Sin observaciones" }
                )
            ),
            m.balance().takeUnless { it.vacio }?.let { lineasBalance(it, m.mermaRotos, m.mermaVacios, m.mermaOtros) }?.takeIf { it.isNotEmpty() }?.let {
                SeccionReporte("Balance de la malla y merma (cuelga de ${decimal(m.balance().largoCuelgaM)} m)", it)
            },
            m.indicadores().let { i ->
                val lineas = lineasMetodologia(i).filter { it.first != "Talla promedio" && it.first != "Individuos medidos" }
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

    fun leyendaCalibre(tallaMm: Int) =
        "Recuadro verde: alcanza la talla de cosecha (≥ $tallaMm mm); amarillo: bajo talla. La línea a lo largo marca el largo (la cifra, en mm) y la línea morada, el ancho."

    val GLOSARIO = listOf(
        "Talla de cosecha" to "Largo mínimo que pide el cliente. Los choritos de ese largo o más cuentan como \"en talla\".",
        "Calibre promedio" to "Largo promedio de los choritos medidos en la foto, en milímetros.",
        "% en talla" to "Porcentaje de choritos medidos que alcanzan la talla de cosecha.",
        "Desviación estándar" to "Cuánto varían los largos entre sí. Un valor bajo indica una línea pareja.",
        "Choritos por kg" to "Cuántos choritos hay en un kilo. Mientras menor es el número, más grandes son.",
        "Desprendimiento" to "Porcentaje de choritos que venían sueltos en la muestra.",
        "Variación del calibre (CV)" to "Desviación dividida por el promedio. Mientras más bajo, más parejo es el calibre de la cuelga.",
        "Rendimiento" to "Kilos de chorito por metro de cuelga, calculado con el peso de la muestra y el tramo muestreado.",
        "Densidad" to "Choritos por metro de cuelga, según el tramo muestreado.",
        "Relación ancho/largo" to "Ancho dividido por el largo de la concha. Sobre 60 % el chorito es más redondeado (más gordito) y suele tener más carne; bajo 50 % es alargado.",
        "Índice peso/tamaño" to "Peso unitario dividido por largo × ancho² (en cm). Más alto = más peso para el mismo tamaño de concha. Es referencial hasta calibrarlo con rendimiento de carne cocida.",
        "Merma" to "Choritos desechados al procesar la malla (rotos, vacíos u otros). Se lleva a metro y a cuelga completa.",
        "Medidos para calibre" to "Choritos medidos uno por uno en las fotos. Es una submuestra de los contados: los amontonados o cortados se cuentan, pero no se miden.",
        "Sin procesar / diferencia" to "Peso de la malla menos submuestras y merma. Si se procesó todo, debería ser cercano a cero (agua, biso)."
    )

    fun maquetar(
        m: MuestraDetalle,
        medir: (String, Estilo) -> Float,
        generado: String,
        foto: Pair<Int, Int>?,
        evolucion: List<PuntoEvolucion> = emptyList()
    ): List<List<Op>> {
        val d = Documento(
            "Reporte de muestra",
            "N° ${codigoMuestra(m.uuid)} · ${m.fechaHora.comoFechaHora()}",
            generado, medir
        )
        val talla = AnalisisFoto.tallaGuardada(m.tallaCosechaMm)
        val medidas = MedicionFoto.decodificar(m.medicionFoto)
        val i = m.indicadores()
        val porKg = Metodologia.porKg(Metodologia.pesoEfectivo(m.pesoGramos, m.pesoEstimadoG, m.individuosPesados, m.pesoIndividuosG, m.conteo), m.conteo)
        val diag = Interpretacion.muestra(talla, m.calibrePromedioMm, m.enTallaPct, medidas.size.takeIf { it > 0 }, m.conteo, porKg, i)
        val (color, fondo) = coloresEstado(diag.estado)
        d.conclusion("Línea ${m.lineaNombre} — ${diag.titulo}", color, fondo, diag.frases, diag.avisos)
        val forma = m.forma()
        d.kpis(listOf(
            Kpi("Conteo", "${m.conteo}", "choritos"),
            Kpi("Calibre promedio", m.calibrePromedioMm?.let { decimal(it / 10) } ?: "—", "cm"),
            Kpi("En talla ≥ ${decimal(talla / 10.0)} cm", m.enTallaPct?.toString() ?: "—", "%"),
            Kpi("Choritos por kg", porKg?.toString() ?: "—"),
            Kpi("Ancho promedio", m.anchoPromedioMm?.let { decimal(it / 10) } ?: "—", "cm"),
            Kpi("Ancho / largo", forma?.let { "${it.relacionPct}" } ?: "—", forma?.let { "% · ${it.tipo.lowercase()}" } ?: "")
        ), porFila = 3)
        if (medidas.isNotEmpty()) {
            d.seccion("Distribución de tallas", 120f)
            d.barras(AnalisisFoto.etiquetasRango(talla).map { "$it mm" }, MedicionFoto.distribucion(medidas, talla), COLORES_RANGO)
        }
        if (foto != null) {
            d.figura(1, foto.first, foto.second, ALTO_FOTO, "Fotografía de la muestra con el largo de cada chorito. ${leyendaCalibre(talla)}")
        }
        secciones(m).forEach { s ->
            d.seccion(s.titulo, minOf(40f + s.datos.size * 22f, 260f))
            d.datos(s.datos)
        }
        if (m.cuelgaPatron != null && evolucion.isNotEmpty()) {
            d.seccion("Evolución de la cuelga patrón ${m.cuelgaPatron}", 100f)
            d.tabla(
                listOf(Columna("Fecha", 70f), Columna("Calibre mm", 60f, Alineacion.DERECHA), Columna("Crecimiento mm", 70f, Alineacion.DERECHA),
                    Columna("mm/mes", 55f, Alineacion.DERECHA), Columna("% en talla", 60f, Alineacion.DERECHA), Columna("Ch./kg", 55f, Alineacion.DERECHA)),
                filasEvolucion(evolucion)
            )
        }
        d.seccion("Cómo leer este informe", 120f)
        d.datos(GLOSARIO)
        d.firmas(listOf("Operador de muestreo" to m.operadorNombre, "Supervisor" to (m.revisorNombre ?: " ")))
        return d.cerrar()
    }

    val COLORES_RANGO = listOf(Paleta.BAJO, Paleta.BAJO, Paleta.BIEN, Paleta.BIEN)

    fun coloresEstado(e: EstadoTalla): Pair<Int, Int> = when (e) {
        EstadoTalla.EN_TALLA -> Paleta.BIEN to Paleta.FONDO_BIEN
        EstadoTalla.BAJO_TALLA -> Paleta.BAJO to Paleta.FONDO_BAJO
        EstadoTalla.SIN_CALIBRE -> Paleta.NEUTRO to Paleta.FONDO_NEUTRO
    }

    fun generar(context: Context, m: MuestraDetalle, evolucion: List<PuntoEvolucion> = emptyList()): File {
        val foto = cargarFoto(context, m.fotoUri)
        val paginas = maquetar(m, PdfAndroid.medir, System.currentTimeMillis().comoFechaHora(), foto?.let { it.width to it.height }, evolucion)
        val archivo = File(File(context.cacheDir, "exportes"), "muestra_${codigoMuestra(m.uuid)}.pdf")
        try {
            return PdfAndroid.escribir(context, paginas, archivo, mapOf(1 to { c: Canvas, r: RectF ->
                foto?.let { c.drawBitmap(it, null, r, Paint(Paint.FILTER_BITMAP_FLAG)) }
                dibujarCalibres(c, r, MedicionFoto.decodificar(m.medicionFoto), AnalisisFoto.tallaGuardada(m.tallaCosechaMm))
            }))
        } finally {
            foto?.recycle()
        }
    }

    private const val ALTO_FOTO = 330f
    const val COLOR_ANCHO = 0xFFB15CFF.toInt()

    internal fun dibujarCalibres(lienzo: Canvas, area: RectF, medidas: List<MedidaGuardada>, tallaMm: Int) {
        val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f }
        val fondo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC05131F.toInt() }
        val texto = pincel(6.5f, 0, true)
        medidas.forEach { m ->
            val color = if (m.rango(tallaMm) == Rango.EN_TALLA) 0xFF2EE6C5.toInt() else 0xFFFFC857.toInt()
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
            m.segmentoAncho(area.width(), area.height())?.let { s ->
                lienzo.drawLine(
                    area.left + s[0], area.top + s[1], area.left + s[2], area.top + s[3],
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = COLOR_ANCHO; strokeWidth = 1.8f }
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
