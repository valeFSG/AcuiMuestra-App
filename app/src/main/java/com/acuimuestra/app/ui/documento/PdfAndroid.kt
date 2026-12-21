package com.acuimuestra.app.ui.documento

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import com.acuimuestra.app.R
import java.io.File

object PdfAndroid {
    private val cache = HashMap<Estilo, TextPaint>()

    private fun pincel(e: Estilo): TextPaint = cache.getOrPut(e) {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = e.tamano
            color = e.color
            typeface = Typeface.create(
                Typeface.SANS_SERIF,
                when {
                    e.negrita && e.cursiva -> Typeface.BOLD_ITALIC
                    e.negrita -> Typeface.BOLD
                    e.cursiva -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
            )
        }
    }

    val medir: (String, Estilo) -> Float = { s, e -> pincel(e).measureText(s) }

    fun escribir(
        context: Context,
        paginas: List<List<Op>>,
        archivo: File,
        imagenes: Map<Int, (Canvas, RectF) -> Unit> = emptyMap()
    ): File {
        val logo: Bitmap? = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.logo_acuimuestra) }.getOrNull()
        val documento = PdfDocument()
        val relleno = Paint()
        val trazo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        try {
            paginas.forEachIndexed { i, ops ->
                val pagina = documento.startPage(
                    PdfDocument.PageInfo.Builder(Documento.ANCHO.toInt(), Documento.ALTO.toInt(), i + 1).create()
                )
                val c = pagina.canvas
                ops.forEach { op ->
                    when (op) {
                        is Op.Texto -> c.drawText(op.texto, op.x, op.y, pincel(op.estilo))
                        is Op.Rect -> {
                            op.relleno?.let { relleno.color = it; c.drawRect(op.l, op.t, op.r, op.b, relleno) }
                            op.borde?.let { trazo.color = it; trazo.strokeWidth = op.grosor; c.drawRect(op.l, op.t, op.r, op.b, trazo) }
                        }
                        is Op.Linea -> {
                            trazo.color = op.color; trazo.strokeWidth = op.grosor
                            c.drawLine(op.x1, op.y1, op.x2, op.y2, trazo)
                        }
                        is Op.Imagen -> imagenes[op.id]?.invoke(c, RectF(op.l, op.t, op.r, op.b))
                        is Op.Logo -> logo?.let {
                            c.drawBitmap(it, null, RectF(op.l, op.t, op.l + op.lado, op.t + op.lado), Paint(Paint.FILTER_BITMAP_FLAG))
                        }
                    }
                }
                documento.finishPage(pagina)
            }
            archivo.parentFile?.mkdirs()
            archivo.outputStream().use { documento.writeTo(it) }
        } finally {
            documento.close()
            logo?.recycle()
        }
        return archivo
    }
}
