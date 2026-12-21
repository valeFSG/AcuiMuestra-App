package com.acuimuestra.app.ui.documento

import com.acuimuestra.app.Datos
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.ui.ExportadorExcel
import com.acuimuestra.app.ui.ExportadorPdf
import com.acuimuestra.app.ui.ReporteJornada
import com.acuimuestra.app.ui.ReporteMuestra
import com.acuimuestra.app.vision.MedicionFoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Base64

class DocumentoTest {

    private val medir: (String, Estilo) -> Float = AnchosRoboto::medir

    private fun textos(paginas: List<List<Op>>) = paginas.flatten().filterIsInstance<Op.Texto>().map { it.texto }

    private val medicion = System.getenv("PREVIEW_MEDICION")?.let { File(it).readText() }
        ?: "0.1,0.1,0.2,0.2,50.0;0.3,0.1,0.4,0.2,45.0;0.5,0.5,0.6,0.62,63.0"

    private fun detalle(n: Int) = Datos.detalle(EstadoRevision.VALIDADO).copy(
        id = n.toLong(), uuid = "9f3a2c$n-aa", fechaHora = 1_766_070_000_000 + n * 1_200_000L,
        conteo = 40, tallaCosechaMm = 55, calibrePromedioMm = 52.6, calibreMinMm = 41.0, calibreMaxMm = 63.5, enTallaPct = 72,
        pesoGramos = 480.0, sueltos = 3, individuosPesados = 20, pesoIndividuosG = 250.0, calibreDesvMm = 4.8,
        medicionFoto = medicion, duracionSeg = 95, operadorNombre = "Valentina Santana", revisorNombre = "Carlos Delgado",
        centroNombre = "Centro Camanchaca Pilpilehue", trenNombre = "T4", lineaNombre = "PT40$n",
        observaciones = "Cuelga con buena fijación, algunos individuos con epibiontes."
    )

    private fun resumen(n: Int) = Datos.resumen(n.toLong(), EstadoRevision.VALIDADO, "Centro Camanchaca Pilpilehue").copy(
        uuid = "%08x".format(0x7c1e0000 + n), fechaHora = 1_766_070_000_000 + n * 1_200_000L, trenNombre = "T4", lineaNombre = "PT40${(n + 1) / 2}",
        calibrePromedioMm = 50.0 + n, enTallaPct = 60 + n, tallaCosechaMm = 55, pesoGramos = 480.0 + n * 10, duracionSeg = 80 + n * 5,
        operadorNombre = "Valentina Santana", observaciones = if (n == 2) "Línea con desprendimiento visible" else ""
    )

    @Test
    fun muestra_tieneEncabezadoPieYSecciones() {
        val p = ReporteMuestra.maquetar(detalle(1), medir, "18-12-2026 13:00", 1200 to 1600)
        val t = textos(p)
        assertTrue(t.contains("Reporte de muestra"))
        assertTrue(t.contains("Página 1 de ${p.size}"))
        assertTrue(t.contains("1."))
        assertTrue(t.any { it.startsWith("Figura 1.") })
        assertTrue(t.contains("Supervisor"))
        guardar("muestra", p)
    }

    @Test
    fun jornada_tablaPorLineaConTotalYFotos() {
        val resumenes = (1..6).map(::resumen)
        val detalles = (1..2).map(::detalle)
        val p = ReporteJornada.maquetar(1_766_070_000_000, resumenes, detalles, medir, "18-12-2026 13:00",
            detalles.associate { it.id to (1200 to 1600) })
        val t = textos(p)
        assertTrue(t.contains("Total"))
        assertTrue(t.any { it.contains("Bajo talla de cosecha") || it.contains("En talla de cosecha") })
        assertTrue(t.contains("REGISTRO FOTOGRÁFICO POR MUESTRA"))
        assertEquals(1, t.count { it == "Página ${p.size} de ${p.size}" })
        guardar("jornada", p)
    }

    @Test
    fun listado_paginaYRecortaTextosLargos() {
        val muchas = (1..70).map(::resumen)
        val p = ExportadorPdf.maquetar(muchas, medir, "18-12-2026 13:00")
        assertTrue(p.size >= 2)
        assertTrue(textos(p).contains("OBSERVACIONES"))
        val vacio = ExportadorPdf.maquetar(emptyList(), medir, "18-12-2026 13:00")
        assertTrue(textos(vacio).contains("Sin registros para el período seleccionado."))
        guardar("listado", p)
    }

    @Test
    fun excel_dosHojasConFechasReales() {
        val muestras = (1..6).map(::resumen).map { it.copy(sueltos = 2, individuosPesados = 20, pesoIndividuosG = 240.0, calibreDesvMm = 4.1) }
        val hojas = ExportadorExcel.hojas(muestras, "18-12-2026 13:00", java.util.TimeZone.getTimeZone("UTC"))
        assertEquals(2, hojas.size)
        assertEquals(6, hojas[0].filas.size)
        assertEquals(hojas[0].columnas.size, hojas[0].filas[0].size)
        assertEquals(25569.0, ExportadorExcel.fechaExcel(0, java.util.TimeZone.getTimeZone("UTC")), 0.0)
        assertEquals("AB", ExportadorExcel.letra(27))
        val bytes = ExportadorExcel.generar(muestras, "18-12-2026 13:00")
        assertTrue(bytes.size > 1000)
        System.getenv("PREVIEW_DIR")?.let { File(it, "muestras.xlsx").writeBytes(bytes) }
    }

    @Test
    fun envolver_yRecortar() {
        val d = Documento("T", "R", "G", medir)
        val lineas = d.envolver("uno dos tres cuatro cinco seis siete ocho nueve diez", Estilo(9f), 60f)
        assertTrue(lineas.size > 1)
        assertTrue(d.recortar("Texto muy largo que no cabe", Estilo(9f), 40f).endsWith("…"))
    }

    private fun guardar(nombre: String, paginas: List<List<Op>>) {
        val carpeta = System.getenv("PREVIEW_DIR") ?: return
        val foto = System.getenv("PREVIEW_FOTO")?.let { Base64.getEncoder().encodeToString(File(it).readBytes()) }
        val logo = System.getenv("PREVIEW_LOGO")?.let { Base64.getEncoder().encodeToString(File(it).readBytes()) }
        paginas.forEachIndexed { i, ops ->
            val svg = StringBuilder("<svg xmlns='http://www.w3.org/2000/svg' width='595' height='842' viewBox='0 0 595 842'>")
            svg.append("<rect width='595' height='842' fill='white'/>")
            ops.forEach { op ->
                when (op) {
                    is Op.Texto -> svg.append(
                        "<text x='${op.x}' y='${op.y}' font-family='Roboto' font-size='${op.estilo.tamano}' " +
                            "font-weight='${if (op.estilo.negrita) "bold" else "normal"}' font-style='${if (op.estilo.cursiva) "italic" else "normal"}' " +
                            "fill='${hex(op.estilo.color)}'>${op.texto.replace("&", "&amp;").replace("<", "&lt;")}</text>"
                    )
                    is Op.Rect -> svg.append(
                        "<rect x='${op.l}' y='${op.t}' width='${op.r - op.l}' height='${op.b - op.t}' " +
                            "fill='${op.relleno?.let(::hex) ?: "none"}' stroke='${op.borde?.let(::hex) ?: "none"}' stroke-width='${op.grosor}'/>"
                    )
                    is Op.Linea -> svg.append("<line x1='${op.x1}' y1='${op.y1}' x2='${op.x2}' y2='${op.y2}' stroke='${hex(op.color)}' stroke-width='${op.grosor}'/>")
                    is Op.Logo -> logo?.let { svg.append("<image x='${op.l}' y='${op.t}' width='${op.lado}' height='${op.lado}' href='data:image/png;base64,$it'/>") }
                    is Op.Imagen -> {
                        val w = op.r - op.l
                        val h = op.b - op.t
                        foto?.let { svg.append("<image x='${op.l}' y='${op.t}' width='$w' height='$h' preserveAspectRatio='none' href='data:image/jpeg;base64,$it'/>") }
                        MedicionFoto.decodificar(medicion).forEach { m ->
                            val c = when { m.largoMm < 50 -> "#FFC857"; m.largoMm > 60 -> "#FF6B6B"; else -> "#2EE6C5" }
                            svg.append("<rect x='${op.l + m.x1 * w}' y='${op.t + m.y1 * h}' width='${(m.x2 - m.x1) * w}' height='${(m.y2 - m.y1) * h}' fill='none' stroke='$c' stroke-width='1.2'/>")
                            svg.append("<text x='${op.l + m.x1 * w + 2}' y='${op.t + m.y1 * h + 7}' font-size='6.5' font-weight='bold' fill='$c'>${m.largoMm.toInt()}</text>")
                        }
                    }
                }
            }
            svg.append("</svg>")
            File(carpeta, "${nombre}_${i + 1}.svg").writeText(svg.toString())
        }
    }

    private fun hex(c: Int) = String.format("#%06X", c and 0xFFFFFF)
}
