package com.acuimuestra.app.ui

import com.acuimuestra.app.calculo.IndiceForma
import com.acuimuestra.app.calculo.Rendimiento
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.acuimuestra.app.calculo.Interpretacion
import com.acuimuestra.app.calculo.Jornada
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.calculo.Metodologia
import com.acuimuestra.app.data.model.MuestraResumen
import com.acuimuestra.app.data.model.analisis
import com.acuimuestra.app.data.model.codigoMuestra
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportadorExcel {

    enum class Formato(val estilo: Int, val totalEstilo: Int) {
        TEXTO(4, 8), ENTERO(5, 9), DECIMAL(6, 10), FECHA(7, 8)
    }

    data class Col(val titulo: String, val ancho: Double, val formato: Formato)

    sealed class Celda {
        data class Texto(val valor: String) : Celda()
        data class Numero(val valor: Double) : Celda()
        data object Vacia : Celda()
    }

    data class Hoja(val nombre: String, val titulo: String, val subtitulo: String, val columnas: List<Col>, val filas: List<List<Celda>>, val total: List<Celda>? = null)

    private fun t(s: String?) = if (s.isNullOrBlank()) Celda.Vacia else Celda.Texto(s)
    private fun n(v: Number?) = if (v == null) Celda.Vacia else Celda.Numero(v.toDouble())

    fun fechaExcel(millis: Long, zona: TimeZone = TimeZone.getDefault()): Double =
        (millis + zona.getOffset(millis)) / 86_400_000.0 + 25_569.0

    fun hojas(muestras: List<MuestraResumen>, generado: String, zona: TimeZone = TimeZone.getDefault()): List<Hoja> {
        val orden = muestras.sortedBy { it.fechaHora }
        val columnas = listOf(
            Col("Código", 11.0, Formato.TEXTO), Col("Fecha y hora", 16.0, Formato.FECHA), Col("Centro", 24.0, Formato.TEXTO),
            Col("Línea", 10.0, Formato.TEXTO), Col("Operador", 18.0, Formato.TEXTO),
            Col("Estado", 12.0, Formato.TEXTO), Col("Tramo (cm)", 9.0, Formato.ENTERO), Col("Conteo (ind.)", 10.0, Formato.ENTERO),
            Col("Densidad (ind/m)", 11.0, Formato.ENTERO), Col("Calibre prom. (mm)", 11.0, Formato.DECIMAL),
            Col("Desv. estándar (mm)", 11.0, Formato.DECIMAL), Col("Talla cosecha (mm)", 10.0, Formato.ENTERO),
            Col("Estado talla", 13.0, Formato.TEXTO), Col("En talla (%)", 9.0, Formato.ENTERO),
            Col("Fuera de calibre (%)", 10.0, Formato.ENTERO), Col("Peso muestra (g)", 11.0, Formato.DECIMAL),
            Col("Peso estimado (g)", 11.0, Formato.DECIMAL), Col("Ind./kg", 9.0, Formato.ENTERO),
            Col("Ind. pesados", 9.0, Formato.ENTERO), Col("Peso ind. pesados (g)", 12.0, Formato.DECIMAL),
            Col("Peso unitario (g)", 10.0, Formato.DECIMAL), Col("Sueltos (ind.)", 9.0, Formato.ENTERO),
            Col("Desprendimiento (%)", 12.0, Formato.DECIMAL), Col("Variación calibre CV (%)", 11.0, Formato.ENTERO),
            Col("Rendimiento (kg/m)", 11.0, Formato.DECIMAL), Col("Duración (s)", 9.0, Formato.ENTERO),
            Col("Latitud", 11.0, Formato.DECIMAL), Col("Longitud", 11.0, Formato.DECIMAL),
            Col("IA choritos", 9.0, Formato.ENTERO), Col("IA cholgas", 9.0, Formato.ENTERO),
            Col("Tipo de muestreo", 14.0, Formato.TEXTO), Col("Cuelga patrón", 11.0, Formato.TEXTO),
            Col("Medidos (ind.)", 9.0, Formato.ENTERO), Col("Peso malla (g)", 11.0, Formato.DECIMAL),
            Col("Submuestras", 9.0, Formato.ENTERO), Col("Pesos submuestras (g)", 18.0, Formato.TEXTO),
            Col("Merma (g)", 9.0, Formato.DECIMAL), Col("Rotos", 7.0, Formato.ENTERO), Col("Vacíos", 7.0, Formato.ENTERO),
            Col("Otros", 7.0, Formato.ENTERO), Col("Merma (%)", 9.0, Formato.DECIMAL), Col("Largo cuelga (m)", 9.0, Formato.DECIMAL),
            Col("Ancho prom. (mm)", 10.0, Formato.DECIMAL), Col("Relación ancho/largo (%)", 11.0, Formato.ENTERO),
            Col("Forma", 11.0, Formato.TEXTO), Col("Índice peso/tamaño", 10.0, Formato.DECIMAL),
            Col("Ind./cuelga", 10.0, Formato.ENTERO), Col("kg/cuelga", 9.0, Formato.DECIMAL), Col("Merma kg/cuelga", 10.0, Formato.DECIMAL),
            Col("Observaciones", 40.0, Formato.TEXTO)
        )
        val filas = orden.map { m ->
            val ia = m.analisisIa?.let { m.analisis }
            val b = Rendimiento.de(m)
            val forma = IndiceForma.calcular(m.calibrePromedioMm, m.anchoPromedioMm,
                IndiceForma.pesoUnitario(m.individuosPesados, m.pesoIndividuosG, Jornada.pesoMuestra(m), m.conteo))
            listOf(
                t(codigoMuestra(m.uuid)), n(fechaExcel(m.fechaHora, zona)), t(m.centroNombre), t(m.lineaNombre),
                t(m.operadorNombre), t(m.estado.etiqueta()), n(m.tramoCm), n(m.conteo),
                n(if (m.tramoCm > 0) Math.round(m.conteo * 100.0 / m.tramoCm) else null), n(m.calibrePromedioMm), n(m.calibreDesvMm),
                n(AnalisisFoto.tallaGuardada(m.tallaCosechaMm)),
                t(Interpretacion.estado(m.calibrePromedioMm, AnalisisFoto.tallaGuardada(m.tallaCosechaMm)).etiqueta),
                n(m.enTallaPct), n(m.enTallaPct?.let { 100 - it }), n(m.pesoGramos), n(m.pesoEstimadoG),
                n(Jornada.porKg(m)?.let { Math.round(it) }), n(m.individuosPesados), n(m.pesoIndividuosG),
                n(Metodologia.pesoUnitario(m.individuosPesados, m.pesoIndividuosG)), n(m.sueltos),
                n(Metodologia.desprendimiento(m.sueltos, m.conteo)), n(Metodologia.variacion(m.calibrePromedioMm, m.calibreDesvMm)),
                n(Metodologia.kgPorMetro(m.pesoGramos, m.tramoCm)), n(m.duracionSeg), n(m.latitud), n(m.longitud),
                n(ia?.choritos), n(ia?.cholgas),
                t(Rendimiento.tipoNormalizado(m.tipoMuestreo)), t(m.cuelgaPatron), n(m.medidos), n(m.pesoMallaG),
                n(b.submuestras.takeIf { it > 0 }), t(m.pesosSubmuestras?.replace(";", " + ")),
                n(m.mermaPesoG), n(m.mermaRotos), n(m.mermaVacios), n(m.mermaOtros), n(b.mermaPct), n(b.largoCuelgaM),
                n(m.anchoPromedioMm), n(forma?.relacionPct), t(forma?.tipo), n(forma?.indicePeso),
                n(b.choritosPorCuelga), n(b.kgPorCuelga), n(b.mermaKgPorCuelga),
                t(m.observaciones.trim())
            )
        }
        val r = Jornada.resumir(orden)
        val total = listOf(Celda.Texto("Total"), Celda.Vacia, Celda.Vacia, Celda.Vacia, Celda.Vacia, Celda.Vacia, Celda.Vacia,
            n(r.choritos), Celda.Vacia, n(r.calibreMm)) + List(columnas.size - 10) { Celda.Vacia }
        val talla = Interpretacion.tallaPredominante(orden, AnalisisFoto.TALLA_ANTERIOR_MM)
        val resumen = Hoja(
            "Resumen por línea", "AcuiMuestra — Resumen por línea", "Generado el $generado · ${r.muestras} muestras · talla de cosecha $talla mm",
            listOf(Col("Centro", 26.0, Formato.TEXTO), Col("Línea", 11.0, Formato.TEXTO), Col("Estado", 20.0, Formato.TEXTO),
                Col("Muestras", 10.0, Formato.ENTERO), Col("Individuos", 11.0, Formato.ENTERO), Col("Calibre prom. (mm)", 12.0, Formato.DECIMAL),
                Col("En talla (%)", 10.0, Formato.ENTERO), Col("Ind./kg", 9.0, Formato.ENTERO), Col("Tiempo prom. (s)", 11.0, Formato.ENTERO), Col("Rendimiento (kg/m)", 11.0, Formato.DECIMAL)),
            r.lineas.map { listOf(t(it.centro), t(it.linea), t(Interpretacion.estado(it.calibreMm, talla).etiqueta), n(it.muestras), n(it.choritos), n(it.calibreMm), n(it.enTallaPct), n(it.porKg), n(it.tiempoSeg), n(it.kgPorMetro)) },
            listOf(Celda.Texto("Total"), Celda.Vacia, Celda.Vacia, n(r.muestras), n(r.choritos), n(r.calibreMm), n(r.enTallaPct), n(r.porKg), n(r.tiempoSeg), n(r.lineas.mapNotNull { it.kgPorMetro }.takeIf { it.isNotEmpty() }?.average()))
        )
        return listOf(
            Hoja("Muestras", "AcuiMuestra — Registro de muestras", "Generado el $generado · ${orden.size} muestras", columnas, filas, total),
            resumen
        )
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it == '\t' || it == '\n' || it >= ' ' }

    fun letra(i: Int): String {
        var n = i + 1
        val sb = StringBuilder()
        while (n > 0) { val r = (n - 1) % 26; sb.insert(0, 'A' + r); n = (n - 1) / 26 }
        return sb.toString()
    }

    private fun celda(ref: String, c: Celda, estilo: Int): String = when (c) {
        is Celda.Texto -> "<c r=\"$ref\" s=\"$estilo\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${esc(c.valor)}</t></is></c>"
        is Celda.Numero -> "<c r=\"$ref\" s=\"$estilo\"><v>${c.valor}</v></c>"
        Celda.Vacia -> "<c r=\"$ref\" s=\"$estilo\"/>"
    }

    private fun hojaXml(h: Hoja): String {
        val ultima = letra(h.columnas.size - 1)
        val cab = 4
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">")
        sb.append("<sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>")
        sb.append("<sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\"><pane xSplit=\"1\" ySplit=\"$cab\" topLeftCell=\"B${cab + 1}\" activePane=\"bottomRight\" state=\"frozen\"/></sheetView></sheetViews>")
        sb.append("<sheetFormatPr defaultRowHeight=\"16\"/><cols>")
        h.columnas.forEachIndexed { i, c -> sb.append("<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"${c.ancho}\" customWidth=\"1\"/>") }
        sb.append("</cols><sheetData>")
        sb.append("<row r=\"1\" ht=\"24\" customHeight=\"1\">${celda("A1", Celda.Texto(h.titulo), 1)}</row>")
        sb.append("<row r=\"2\">${celda("A2", Celda.Texto(h.subtitulo), 2)}</row>")
        sb.append("<row r=\"$cab\" ht=\"32\" customHeight=\"1\">")
        h.columnas.forEachIndexed { i, c -> sb.append(celda("${letra(i)}$cab", Celda.Texto(c.titulo), 3)) }
        sb.append("</row>")
        var fila = cab
        h.filas.forEach { valores ->
            fila++
            sb.append("<row r=\"$fila\">")
            valores.forEachIndexed { i, v -> sb.append(celda("${letra(i)}$fila", v, h.columnas[i].formato.estilo)) }
            sb.append("</row>")
        }
        val ultimaDato = fila
        h.total?.let { valores ->
            fila++
            sb.append("<row r=\"$fila\">")
            valores.forEachIndexed { i, v -> sb.append(celda("${letra(i)}$fila", v, h.columnas[i].formato.totalEstilo)) }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        sb.append("<autoFilter ref=\"A$cab:$ultima${maxOf(ultimaDato, cab)}\"/>")
        sb.append("<pageMargins left=\"0.5\" right=\"0.5\" top=\"0.6\" bottom=\"0.6\" header=\"0.3\" footer=\"0.3\"/>")
        sb.append("<pageSetup orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private const val ESTILOS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="2"><numFmt numFmtId="164" formatCode="0.0"/><numFmt numFmtId="165" formatCode="dd-mm-yyyy hh:mm"/></numFmts>
<fonts count="5">
<font><sz val="10"/><color rgb="FF1F2933"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="14"/><color rgb="FF0B2545"/><name val="Calibri"/><family val="2"/></font>
<font><sz val="9"/><color rgb="FF5F6B76"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="10"/><color rgb="FF0B2545"/><name val="Calibri"/><family val="2"/></font>
</fonts>
<fills count="4"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FF0B2545"/><bgColor indexed="64"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFF2F4F6"/><bgColor indexed="64"/></patternFill></fill></fills>
<borders count="3"><border><left/><right/><top/><bottom/><diagonal/></border>
<border><left style="thin"><color rgb="FFCBD2D9"/></left><right style="thin"><color rgb="FFCBD2D9"/></right><top style="thin"><color rgb="FFCBD2D9"/></top><bottom style="thin"><color rgb="FFCBD2D9"/></bottom><diagonal/></border>
<border><left style="thin"><color rgb="FFCBD2D9"/></left><right style="thin"><color rgb="FFCBD2D9"/></right><top style="medium"><color rgb="FF0B2545"/></top><bottom style="thin"><color rgb="FFCBD2D9"/></bottom><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="11">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="3" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
<xf numFmtId="3" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
<xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
<xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left"/></xf>
<xf numFmtId="0" fontId="4" fillId="3" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
<xf numFmtId="3" fontId="4" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
<xf numFmtId="164" fontId="4" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
</cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>"""

    fun generar(muestras: List<MuestraResumen>, generado: String, zona: TimeZone = TimeZone.getDefault()): ByteArray {
        val hs = hojas(muestras, generado, zona)
        val salida = ByteArrayOutputStream()
        ZipOutputStream(salida).use { zip ->
            fun poner(nombre: String, contenido: String) {
                zip.putNextEntry(ZipEntry(nombre)); zip.write(contenido.toByteArray(Charsets.UTF_8)); zip.closeEntry()
            }
            poner("[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                hs.indices.joinToString("") { "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" } +
                "</Types>")
            poner("_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>")
            poner("xl/workbook.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>" +
                hs.mapIndexed { i, h -> "<sheet name=\"${esc(h.nombre)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("") +
                "</sheets><definedNames>" +
                hs.mapIndexed { i, h -> "<definedName name=\"_xlnm._FilterDatabase\" localSheetId=\"$i\" hidden=\"1\">'${esc(h.nombre)}'!\$A\$4:\$${letra(h.columnas.size - 1)}\$${maxOf(4 + h.filas.size, 4)}</definedName>" }.joinToString("") +
                "</definedNames></workbook>")
            poner("xl/_rels/workbook.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                hs.indices.joinToString("") { "<Relationship Id=\"rId${it + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>" } +
                "<Relationship Id=\"rId${hs.size + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>")
            poner("xl/styles.xml", ESTILOS)
            hs.forEachIndexed { i, h -> poner("xl/worksheets/sheet${i + 1}.xml", hojaXml(h)) }
        }
        return salida.toByteArray()
    }
}

fun compartirExcel(context: Context, muestras: List<MuestraResumen>) {
    val carpeta = File(context.cacheDir, "exportes").apply { mkdirs() }
    val archivo = File(carpeta, "AcuiMuestra_muestras_${java.text.SimpleDateFormat("yyyy-MM-dd_HHmm", java.util.Locale.US).format(java.util.Date())}.xlsx")
    archivo.writeBytes(ExportadorExcel.generar(muestras, System.currentTimeMillis().comoFechaHora()))
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Muestras AcuiMuestra")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Exportar a Excel"))
}
