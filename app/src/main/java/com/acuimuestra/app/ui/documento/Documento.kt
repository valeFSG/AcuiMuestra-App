package com.acuimuestra.app.ui.documento

enum class Alineacion { IZQUIERDA, CENTRO, DERECHA }

data class Estilo(
    val tamano: Float,
    val color: Int = Paleta.TEXTO,
    val negrita: Boolean = false,
    val cursiva: Boolean = false
)

sealed class Op {
    data class Texto(val texto: String, val x: Float, val y: Float, val estilo: Estilo) : Op()
    data class Rect(val l: Float, val t: Float, val r: Float, val b: Float, val relleno: Int?, val borde: Int?, val grosor: Float = 0.5f) : Op()
    data class Linea(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val color: Int, val grosor: Float) : Op()
    data class Imagen(val id: Int, val l: Float, val t: Float, val r: Float, val b: Float) : Op()
    data class Logo(val l: Float, val t: Float, val lado: Float) : Op()
}

object Paleta {
    const val TINTA = 0xFF0B2545.toInt()
    const val TEXTO = 0xFF1F2933.toInt()
    const val GRIS = 0xFF5F6B76.toInt()
    const val BORDE = 0xFFCBD2D9.toInt()
    const val SOMBRA = 0xFFF2F4F6.toInt()
    const val ACENTO = 0xFF13689E.toInt()
    const val ALERTA = 0xFFB42318.toInt()
    const val BAJO = 0xFFC98A00.toInt()
    const val BIEN = 0xFF1F8A63.toInt()
    const val NEUTRO = 0xFF5F6B76.toInt()
    const val FONDO_BAJO = 0xFFFFF7E6.toInt()
    const val FONDO_BIEN = 0xFFEAF6F1.toInt()
    const val FONDO_NEUTRO = 0xFFF2F4F6.toInt()
    const val BLANCO = 0xFFFFFFFF.toInt()
}

data class Columna(val titulo: String, val ancho: Float, val alineacion: Alineacion = Alineacion.IZQUIERDA)

data class Kpi(val etiqueta: String, val valor: String, val unidad: String = "")

class Documento(
    private val titulo: String,
    private val referencia: String,
    private val generado: String,
    private val medir: (String, Estilo) -> Float
) {
    companion object {
        const val ANCHO = 595f
        const val ALTO = 842f
        const val MARGEN = 42f
        private const val INICIO = 92f
        private const val LIMITE = ALTO - 58f
        private const val INTERLINEA = 1.32f
    }

    val anchoUtil = ANCHO - 2 * MARGEN
    private val paginas = mutableListOf<MutableList<Op>>()
    private val ops get() = paginas.last()
    private var y = 0f
    private var numeroSeccion = 0
    private var numeroFigura = 0

    private val eTitulo = Estilo(13f, Paleta.TINTA, negrita = true)
    private val eMarca = Estilo(11f, Paleta.TINTA, negrita = true)
    private val eChico = Estilo(7.5f, Paleta.GRIS)
    private val eSeccion = Estilo(9.5f, Paleta.TINTA, negrita = true)
    private val eEtiqueta = Estilo(8.5f, Paleta.GRIS)
    private val eValor = Estilo(9f, Paleta.TEXTO)
    private val eCabecera = Estilo(8f, Paleta.TINTA, negrita = true)
    private val eCelda = Estilo(8.5f, Paleta.TEXTO)

    init { nuevaPagina() }

    val paginasGeneradas: List<List<Op>> get() = paginas

    fun nuevaPagina() {
        paginas += mutableListOf<Op>()
        y = INICIO
        encabezado()
    }

    private fun encabezado() {
        ops += Op.Logo(MARGEN, 30f, 30f)
        texto("AcuiMuestra", MARGEN + 38f, 44f, eMarca)
        texto("Registro y trazabilidad de muestras", MARGEN + 38f, 56f, eChico)
        texto(titulo, ANCHO - MARGEN, 44f, eTitulo, Alineacion.DERECHA)
        texto(referencia, ANCHO - MARGEN, 56f, eChico, Alineacion.DERECHA)
        ops += Op.Linea(MARGEN, 70f, ANCHO - MARGEN, 70f, Paleta.TINTA, 1.2f)
    }

    private fun texto(s: String, x: Float, base: Float, e: Estilo, a: Alineacion = Alineacion.IZQUIERDA) {
        val ancho = medir(s, e)
        val xx = when (a) {
            Alineacion.IZQUIERDA -> x
            Alineacion.CENTRO -> x - ancho / 2
            Alineacion.DERECHA -> x - ancho
        }
        ops += Op.Texto(s, xx, base, e)
    }

    fun recortar(s: String, e: Estilo, max: Float): String {
        if (medir(s, e) <= max) return s
        var corte = s.length
        while (corte > 0 && medir(s.take(corte) + "…", e) > max) corte--
        return s.take(corte).trimEnd() + "…"
    }

    fun envolver(s: String, e: Estilo, max: Float): List<String> {
        val lineas = mutableListOf<String>()
        s.split('\n').forEach { parrafo ->
            var actual = ""
            parrafo.split(' ').filter { it.isNotEmpty() }.forEach { palabra ->
                val prueba = if (actual.isEmpty()) palabra else "$actual $palabra"
                if (medir(prueba, e) <= max || actual.isEmpty()) actual = prueba
                else { lineas += actual; actual = palabra }
            }
            lineas += actual
        }
        return lineas.map { recortar(it, e, max) }
    }

    private fun alto(e: Estilo) = e.tamano * INTERLINEA

    fun asegurar(espacio: Float) {
        if (y + espacio > LIMITE) nuevaPagina()
    }

    fun espacio(alto: Float) { y += alto }

    fun seccion(nombre: String, reservar: Float = 60f) {
        asegurar(reservar)
        numeroSeccion++
        y += 6f
        texto("$numeroSeccion.", MARGEN, y + 10f, eSeccion)
        texto(nombre.uppercase(), MARGEN + 16f, y + 10f, eSeccion)
        ops += Op.Linea(MARGEN, y + 15f, ANCHO - MARGEN, y + 15f, Paleta.BORDE, 0.6f)
        y += 24f
    }

    fun parrafo(s: String, e: Estilo = eValor) {
        envolver(s, e, anchoUtil).forEach { l ->
            asegurar(alto(e))
            texto(l, MARGEN, y + e.tamano, e)
            y += alto(e)
        }
        y += 4f
    }

    fun nota(s: String) = parrafo(s, eChico)

    fun alerta(s: String) = parrafo(s, Estilo(8f, Paleta.ALERTA, negrita = true))

    fun datos(filas: List<Pair<String, String>>, anchoEtiqueta: Float = 168f) {
        val pad = 5f
        filas.forEach { (etiqueta, valor) ->
            val lineas = envolver(valor, eValor, anchoUtil - anchoEtiqueta - 2 * pad)
            val h = maxOf(lineas.size * alto(eValor), alto(eEtiqueta)) + 2 * pad
            asegurar(h)
            ops += Op.Rect(MARGEN, y, MARGEN + anchoEtiqueta, y + h, Paleta.SOMBRA, null)
            ops += Op.Rect(MARGEN, y, ANCHO - MARGEN, y + h, null, Paleta.BORDE)
            ops += Op.Linea(MARGEN + anchoEtiqueta, y, MARGEN + anchoEtiqueta, y + h, Paleta.BORDE, 0.5f)
            texto(recortar(etiqueta, eEtiqueta, anchoEtiqueta - 2 * pad), MARGEN + pad, y + pad + eEtiqueta.tamano, eEtiqueta)
            lineas.forEachIndexed { i, l ->
                texto(l, MARGEN + anchoEtiqueta + pad, y + pad + eValor.tamano + i * alto(eValor), eValor)
            }
            y += h
        }
        y += 10f
    }

    fun kpis(lista: List<Kpi>, porFila: Int = 4) {
        val sep = 6f
        val w = (anchoUtil - sep * (porFila - 1)) / porFila
        val h = 46f
        lista.chunked(porFila).forEach { fila ->
            asegurar(h + sep)
            fila.forEachIndexed { i, k ->
                val x = MARGEN + i * (w + sep)
                ops += Op.Rect(x, y, x + w, y + h, null, Paleta.BORDE)
                ops += Op.Linea(x, y, x + w, y, Paleta.ACENTO, 1.6f)
                texto(recortar(k.etiqueta.uppercase(), eChico, w - 14f), x + 7f, y + 14f, eChico)
                val eNum = Estilo(15f, Paleta.TINTA, negrita = true)
                val valor = recortar(k.valor, eNum, w - 14f)
                texto(valor, x + 7f, y + 35f, eNum)
                if (k.unidad.isNotEmpty()) texto(k.unidad, x + 10f + medir(valor, eNum), y + 35f, eChico)
            }
            y += h + sep
        }
        y += 6f
    }

    fun tabla(columnas: List<Columna>, filas: List<List<String>>, total: List<String>? = null) {
        val escala = anchoUtil / columnas.sumOf { it.ancho.toDouble() }.toFloat()
        val cols = columnas.map { it.copy(ancho = it.ancho * escala) }
        val h = 17f
        fun fila(valores: List<String>, e: Estilo, fondo: Int?) {
            if (fondo != null) ops += Op.Rect(MARGEN, y, ANCHO - MARGEN, y + h, fondo, null)
            var x = MARGEN
            valores.zip(cols).forEach { (v, c) ->
                val t = recortar(v, e, c.ancho - 8f)
                when (c.alineacion) {
                    Alineacion.IZQUIERDA -> texto(t, x + 4f, y + 11.5f, e)
                    Alineacion.CENTRO -> texto(t, x + c.ancho / 2, y + 11.5f, e, Alineacion.CENTRO)
                    Alineacion.DERECHA -> texto(t, x + c.ancho - 4f, y + 11.5f, e, Alineacion.DERECHA)
                }
                x += c.ancho
            }
        }
        fun cabecera() {
            fila(cols.map { it.titulo }, eCabecera, Paleta.SOMBRA)
            ops += Op.Linea(MARGEN, y + h, ANCHO - MARGEN, y + h, Paleta.TINTA, 0.9f)
            y += h
        }
        asegurar(h * 3)
        cabecera()
        filas.forEach { valores ->
            if (y + h > LIMITE) { nuevaPagina(); cabecera() }
            fila(valores, eCelda, null)
            ops += Op.Linea(MARGEN, y + h, ANCHO - MARGEN, y + h, Paleta.BORDE, 0.5f)
            y += h
        }
        if (filas.isEmpty()) {
            texto("Sin registros para el período seleccionado.", MARGEN + 4f, y + 11.5f, eChico)
            y += h
        }
        total?.let {
            asegurar(h)
            fila(it, eCabecera, null)
            ops += Op.Linea(MARGEN, y, ANCHO - MARGEN, y, Paleta.TINTA, 0.9f)
            y += h
        }
        y += 12f
    }

    fun conclusion(titulo: String, color: Int, fondo: Int, frases: List<String>, avisos: List<String> = emptyList()) {
        val eTit = Estilo(11.5f, color, negrita = true)
        val eFrase = Estilo(9f, Paleta.TEXTO)
        val eAviso = Estilo(8.5f, Paleta.ALERTA)
        val ancho = anchoUtil - 28f
        val lineas = frases.flatMap { f -> envolver(f, eFrase, ancho - 10f).mapIndexed { i, l -> (if (i == 0) "•" else "") to l } }
        val lineasAviso = avisos.flatMap { a -> envolver(a, eAviso, ancho - 10f).mapIndexed { i, l -> (if (i == 0) "!" else "") to l } }
        val h = 14f + alto(eTit) + 4f + lineas.size * alto(eFrase) + (if (lineasAviso.isEmpty()) 0f else 6f + lineasAviso.size * alto(eAviso)) + 10f
        asegurar(h)
        ops += Op.Rect(MARGEN, y, ANCHO - MARGEN, y + h, fondo, null)
        ops += Op.Rect(MARGEN, y, MARGEN + 4f, y + h, color, null)
        var yy = y + 12f + eTit.tamano
        texto(titulo, MARGEN + 16f, yy, eTit)
        yy += 6f
        lineas.forEach { (marca, l) ->
            yy += alto(eFrase)
            if (marca.isNotEmpty()) texto(marca, MARGEN + 16f, yy - 2f, eFrase)
            texto(l, MARGEN + 26f, yy - 2f, eFrase)
        }
        if (lineasAviso.isNotEmpty()) yy += 6f
        lineasAviso.forEach { (marca, l) ->
            yy += alto(eAviso)
            if (marca.isNotEmpty()) texto("⚠", MARGEN + 15f, yy - 2f, eAviso)
            texto(l, MARGEN + 26f, yy - 2f, eAviso)
        }
        y += h + 12f
    }

    fun barras(etiquetas: List<String>, valores: List<Int>, colores: List<Int>, unidad: String = "choritos") {
        val total = valores.sum().coerceAtLeast(1)
        val maximo = valores.maxOrNull()?.coerceAtLeast(1) ?: 1
        val eEt = Estilo(8.5f, Paleta.TEXTO)
        val eVal = Estilo(8.5f, Paleta.TEXTO, negrita = true)
        val anchoEt = 70f
        val anchoVal = 92f
        val largo = anchoUtil - anchoEt - anchoVal - 8f
        val h = 16f
        asegurar(valores.size * (h + 4f) + 8f)
        etiquetas.zip(valores).forEachIndexed { i, (et, v) ->
            texto(et, MARGEN + anchoEt - 6f, y + 11.5f, eEt, Alineacion.DERECHA)
            ops += Op.Rect(MARGEN + anchoEt, y + 2f, MARGEN + anchoEt + largo, y + h - 2f, Paleta.SOMBRA, null)
            if (v > 0) ops += Op.Rect(MARGEN + anchoEt, y + 2f, MARGEN + anchoEt + largo * v / maximo, y + h - 2f, colores.getOrElse(i) { Paleta.ACENTO }, null)
            texto("$v $unidad (${Math.round(v * 100.0 / total)} %)", MARGEN + anchoEt + largo + 8f, y + 11.5f, eVal)
            y += h + 4f
        }
        y += 8f
    }

    fun figura(id: Int, anchoPx: Int, altoPx: Int, altoMax: Float, leyenda: String) {
        if (anchoPx <= 0 || altoPx <= 0) return
        val escala = minOf(anchoUtil / anchoPx, altoMax / altoPx)
        val w = anchoPx * escala
        val h = altoPx * escala
        asegurar(h + 22f)
        val l = MARGEN + (anchoUtil - w) / 2
        ops += Op.Imagen(id, l, y, l + w, y + h)
        ops += Op.Rect(l, y, l + w, y + h, null, Paleta.BORDE)
        numeroFigura++
        y += h + 4f
        val e = Estilo(7.5f, Paleta.GRIS, cursiva = true)
        envolver("Figura $numeroFigura. $leyenda", e, anchoUtil).forEach { linea ->
            texto(linea, ANCHO / 2, y + 8f, e, Alineacion.CENTRO)
            y += alto(e)
        }
        y += 10f
    }

    fun firmas(nombres: List<Pair<String, String>>) {
        asegurar(70f)
        y += 30f
        val w = (anchoUtil - 30f) / nombres.size
        nombres.forEachIndexed { i, (rol, nombre) ->
            val x = MARGEN + i * (w + 30f)
            ops += Op.Linea(x, y, x + w, y, Paleta.TEXTO, 0.6f)
            texto(nombre, x + w / 2, y + 11f, Estilo(8.5f, Paleta.TEXTO, negrita = true), Alineacion.CENTRO)
            texto(rol, x + w / 2, y + 21f, eChico, Alineacion.CENTRO)
        }
        y += 32f
    }

    fun cerrar(): List<List<Op>> {
        val total = paginas.size
        paginas.forEachIndexed { i, p ->
            p += Op.Linea(MARGEN, ALTO - 40f, ANCHO - MARGEN, ALTO - 40f, Paleta.BORDE, 0.6f)
            val pie = "AcuiMuestra · Documento generado el $generado"
            p += Op.Texto(pie, MARGEN, ALTO - 28f, eChico)
            val numero = "Página ${i + 1} de $total"
            p += Op.Texto(numero, ANCHO - MARGEN - medir(numero, eChico), ALTO - 28f, eChico)
        }
        return paginas
    }
}
