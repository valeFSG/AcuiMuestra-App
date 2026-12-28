package com.acuimuestra.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.acuimuestra.app.viewmodel.Marca
import com.acuimuestra.app.vision.Calibre
import com.acuimuestra.app.vision.Caja
import com.acuimuestra.app.vision.Eje
import com.acuimuestra.app.vision.FotoAnalizada
import com.acuimuestra.app.vision.MedidaGuardada
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import kotlin.math.abs

private val ColorCaja = Color(0xFFB06CFF)
private val ColorEscala = Color(0xFFFFD54F)
private val ColorDudosa = Color(0xFFFF8A65)
private val ColorReferencia = Color(0xFF4FC3F7)

private val OPCIONES_DISTANCIA = listOf(
    "4 cm (cuadrado)" to 4.0,
    "5 cm" to 5.0,
    "10 cm" to 10.0,
    "20 cm" to 20.0,
    "Tarjeta 8,56 cm" to 8.56
)

@Composable
fun MedirCalibre(
    fotoUri: String,
    foto: FotoAnalizada,
    puntos: List<Marca>,
    calibre: Calibre?,
    excluidas: Set<Int>,
    cm: Double,
    onCm: (Double) -> Unit,
    onPunto: (Float, Float) -> Unit,
    onLimpiar: () -> Unit,
    onUsar: () -> Unit,
    onCerrar: () -> Unit
) {
    val medidor = rememberTextMeasurer()
    fun normalizada(caja: Caja, mm: Double = 0.0, anchoMm: Double? = null) = MedidaGuardada(
        caja.x1 / foto.ancho, caja.y1 / foto.alto, caja.x2 / foto.ancho, caja.y2 / foto.alto, mm,
        caja.eje?.let { Eje(it.ax / foto.ancho, it.ay / foto.alto, it.bx / foto.ancho, it.by / foto.alto, it.anchoPx) },
        anchoMm
    )
    val medidas = calibre?.mediciones?.map { normalizada(it.caja, it.largoMm, it.anchoMm) }.orEmpty()
    val quitadas = foto.cajas.filterIndexed { i, _ -> i in excluidas }.map { normalizada(it) }
    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF05131F), contentColor = Color.White) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onCerrar) { EtiquetaVolver(color = Color.White) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text(
                            calibre?.let { "${it.promedioMm} mm" } ?: "—",
                            fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ColorEscala
                        )
                        Text("calibre promedio", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                    }
                }

                val automatica = puntos.isEmpty() && foto.pxPorCmReferencia != null
                Text(
                    when {
                        automatica -> calibre?.let {
                            "Escala automática con el cuadrado de 4 cm. ${it.medidos} medidos · Mín ${it.minimoMm} · Máx ${it.maximoMm} mm · " +
                                "${it.enTallaPct} % en talla. Toca un chorito para quitarlo o devolverlo."
                        } ?: "Escala automática con el cuadrado de 4 cm."
                        puntos.isEmpty() -> "Toca los dos extremos de algo cuyo largo conozcas: una regla, el cuadrado de 4 cm, " +
                            "dos líneas de la placa o una tarjeta. No toques un chorito. Pellizca para ampliar."
                        puntos.size == 1 -> "Ahora toca el otro extremo."
                        else -> calibre?.let {
                            "${it.medidos} medidos · Mín ${it.minimoMm} · Máx ${it.maximoMm} mm · ${it.enTallaPct} % en talla (≥ ${it.tallaMm} mm). " +
                                "Toca un chorito para quitarlo o devolverlo; toca fuera para marcar de nuevo."
                        } ?: "No se pudo calcular: marca dos puntos más separados."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )

                if (puntos.size >= 2) {
                    var otro by remember { mutableStateOf(false) }
                    var texto by remember { mutableStateOf("") }
                    Text(
                        "¿Cuánto mide lo que marcaste?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ColorEscala,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OPCIONES_DISTANCIA.forEach { (etiqueta, valor) ->
                            val elegido = !otro && abs(valor - cm) < 0.001
                            OutlinedButton(
                                onClick = { otro = false; onCm(valor) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (elegido) ColorEscala else Color.Transparent,
                                    contentColor = if (elegido) Color(0xFF05131F) else Color.White
                                ),
                                modifier = Modifier.height(34.dp)
                            ) { Text(etiqueta, style = MaterialTheme.typography.labelMedium) }
                        }
                        OutlinedButton(
                            onClick = { otro = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (otro) ColorEscala else Color.Transparent,
                                contentColor = if (otro) Color(0xFF05131F) else Color.White
                            ),
                            modifier = Modifier.height(34.dp)
                        ) { Text("Otro", style = MaterialTheme.typography.labelMedium) }
                    }
                    if (otro) {
                        OutlinedTextField(
                            value = texto,
                            onValueChange = { v ->
                                texto = v
                                v.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let(onCm)
                            },
                            label = { Text("Largo en cm") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                        )
                    }
                }

                calibre?.let {
                    LeyendaCalibre(
                        it.distribucion,
                        it.tallaMm,
                        Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                        colorTexto = Color.White
                    )
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val zoom = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 8f))
                    ZoomableAsyncImage(
                        model = fotoUri,
                        contentDescription = "Fotografía para medir el calibre",
                        state = rememberZoomableImageState(zoom),
                        modifier = Modifier.fillMaxSize(),
                        onClick = { toque ->
                            val limites = zoom.transformedContentBounds
                            if (limites.width > 0f && limites.contains(toque)) {
                                onPunto(
                                    (toque.x - limites.left) / limites.width,
                                    (toque.y - limites.top) / limites.height
                                )
                            }
                        }
                    )
                    Canvas(Modifier.fillMaxSize()) {
                        val limites = zoom.transformedContentBounds
                        if (limites.width <= 0f) return@Canvas
                        if (calibre != null) {
                            dibujarMedidas(limites, medidas, medidor, quitadas, calibre.tallaMm)
                        } else {
                            val ex = limites.width / foto.ancho
                            val ey = limites.height / foto.alto
                            foto.cajas.forEachIndexed { i, caja ->
                                drawRect(
                                    color = if (i in excluidas) ColorDudosa else ColorCaja,
                                    topLeft = Offset(limites.left + caja.x1 * ex, limites.top + caja.y1 * ey),
                                    size = Size(caja.ancho * ex, caja.alto * ey),
                                    style = Stroke(2.dp.toPx())
                                )
                            }
                        }
                        foto.referencia?.let { r ->
                            val ex = limites.width / foto.ancho
                            val ey = limites.height / foto.alto
                            drawRect(
                                ColorReferencia,
                                Offset(limites.left + r.x1 * ex, limites.top + r.y1 * ey),
                                Size(r.ancho * ex, r.alto * ey),
                                style = Stroke(2.5.dp.toPx())
                            )
                        }
                        val centros = puntos.map { Offset(limites.left + it.x * limites.width, limites.top + it.y * limites.height) }
                        if (centros.size == 2) drawLine(ColorEscala, centros[0], centros[1], strokeWidth = 3.dp.toPx())
                        centros.forEach {
                            drawCircle(ColorEscala, radius = 10.dp.toPx(), center = it, style = Stroke(3.dp.toPx()))
                            drawCircle(ColorEscala, radius = 3.dp.toPx(), center = it)
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onLimpiar,
                        enabled = puntos.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Repetir") }
                    Button(
                        onClick = onUsar,
                        enabled = calibre != null,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ColorEscala, contentColor = Color(0xFF05131F)),
                        modifier = Modifier.weight(1.4f).height(52.dp)
                    ) { Text("Usar calibre", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
