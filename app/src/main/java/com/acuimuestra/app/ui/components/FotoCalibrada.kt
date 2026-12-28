package com.acuimuestra.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.vision.MedidaGuardada
import com.acuimuestra.app.vision.MedicionFoto
import com.acuimuestra.app.vision.Rango
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import kotlin.math.roundToInt

object ColoresCalibre {
    val enTalla = Color(0xFF2EE6C5)
    val chico = Color(0xFFFFC857)
    val grande = Color(0xFFFF6B6B)
    val quitado = Color(0xFF9AA5B1)
    val ancho = Color(0xFFB15CFF)
    private val porRango = listOf(chico, chico, enTalla, enTalla)

    fun de(rango: Rango) = when (rango) {
        Rango.CHICO -> chico
        Rango.EN_TALLA -> enTalla
        Rango.GRANDE -> grande
    }

    fun deIndice(indice: Int) = porRango.getOrElse(indice) { quitado }
}

private val FondoEtiqueta = Color(0xCC05131F)

fun DrawScope.dibujarMedidas(
    limites: Rect,
    medidas: List<MedidaGuardada>,
    medidor: TextMeasurer,
    quitadas: List<MedidaGuardada> = emptyList(),
    tallaMm: Int = AnalisisFoto.TALLA_COSECHA_MM
) {
    if (limites.width <= 0f) return
    fun rect(m: MedidaGuardada) = Rect(
        limites.left + m.x1 * limites.width, limites.top + m.y1 * limites.height,
        limites.left + m.x2 * limites.width, limites.top + m.y2 * limites.height
    )
    quitadas.forEach { m ->
        val r = rect(m)
        drawRect(
            ColoresCalibre.quitado, r.topLeft, r.size,
            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        )
    }
    val estilo = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold)
    medidas.forEach { m ->
        val r = rect(m)
        val color = ColoresCalibre.de(m.rango(tallaMm))
        drawRect(color, r.topLeft, r.size, style = Stroke(1.dp.toPx()))
        m.eje?.let { e ->
            drawLine(
                color,
                Offset(limites.left + e.ax * limites.width, limites.top + e.ay * limites.height),
                Offset(limites.left + e.bx * limites.width, limites.top + e.by * limites.height),
                strokeWidth = 2.5.dp.toPx()
            )
        }
        m.segmentoAncho(limites.width, limites.height)?.let { s ->
            drawLine(
                ColoresCalibre.ancho,
                Offset(limites.left + s[0], limites.top + s[1]),
                Offset(limites.left + s[2], limites.top + s[3]),
                strokeWidth = 2.5.dp.toPx()
            )
        }
        val texto = medidor.measure("${m.largoMm.roundToInt()}", estilo.copy(color = color))
        val ancho = texto.size.width + 8.dp.toPx()
        val alto = texto.size.height.toFloat()
        val y = if (r.top - alto >= limites.top) r.top - alto else r.top
        drawRoundRect(FondoEtiqueta, Offset(r.left, y), Size(ancho, alto), CornerRadius(4.dp.toPx()))
        drawText(texto, topLeft = Offset(r.left + 4.dp.toPx(), y))
    }
}

@Composable
fun LeyendaCalibre(distribucion: List<Int>, tallaMm: Int, modifier: Modifier = Modifier, colorTexto: Color = Color.Unspecified) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        AnalisisFoto.etiquetasRango(tallaMm).forEachIndexed { i, etiqueta ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(ColoresCalibre.deIndice(i)))
                Text(
                    " $etiqueta: ${distribucion.getOrElse(i) { 0 }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorTexto
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 12.dp, height = 3.dp).background(ColoresCalibre.ancho))
            Text(" ancho", style = MaterialTheme.typography.labelSmall, color = colorTexto)
        }
    }
}

@Composable
fun FotoCalibrada(fotoUri: String, medicionFoto: String?, tallaMm: Int, modifier: Modifier = Modifier) {
    val medidas = MedicionFoto.decodificar(medicionFoto)
    val medidor = rememberTextMeasurer()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.fillMaxWidth().weight(1f, fill = true)
                .clip(RoundedCornerShape(16.dp)).background(Color(0xFF05131F))
        ) {
            val zoom = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 6f))
            ZoomableAsyncImage(
                model = fotoUri,
                contentDescription = "Foto con el calibre de cada chorito",
                state = rememberZoomableImageState(zoom),
                modifier = Modifier.fillMaxSize()
            )
            Canvas(Modifier.fillMaxSize()) { dibujarMedidas(zoom.transformedContentBounds, medidas, medidor, tallaMm = tallaMm) }
        }
        if (medidas.isNotEmpty()) {
            LeyendaCalibre(MedicionFoto.distribucion(medidas, tallaMm), tallaMm, Modifier.padding(horizontal = 4.dp))
        }
    }
}
