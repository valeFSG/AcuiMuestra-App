package com.acuimuestra.app.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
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

private val ColorCaja = Color(0xFFB06CFF)
private val ColorEscala = Color(0xFFFFD54F)
private val ColorDudosa = Color(0xFFFF8A65)

@Composable
fun MedirCalibre(
    fotoUri: String,
    foto: FotoAnalizada,
    puntos: List<Marca>,
    calibre: Calibre?,
    excluidas: Set<Int>,
    cuadros: Int,
    onCuadros: (Int) -> Unit,
    onPunto: (Float, Float) -> Unit,
    onLimpiar: () -> Unit,
    onUsar: () -> Unit,
    onCerrar: () -> Unit
) {
    val medidor = rememberTextMeasurer()
    fun normalizada(caja: Caja, mm: Double = 0.0) = MedidaGuardada(
        caja.x1 / foto.ancho, caja.y1 / foto.alto, caja.x2 / foto.ancho, caja.y2 / foto.alto, mm,
        caja.eje?.let { Eje(it.ax / foto.ancho, it.ay / foto.alto, it.bx / foto.ancho, it.by / foto.alto) }
    )
    val medidas = calibre?.mediciones?.map { normalizada(it.caja, it.largoMm) }.orEmpty()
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

                Text(
                    when (puntos.size) {
                        0 -> "Toca una línea de la cuadrícula y luego la línea paralela que está a ${cuadros * 5} cm. Pellizca para ampliar."
                        1 -> "Ahora toca la línea paralela que está a ${cuadros * 5} cm de la primera."
                        else -> calibre?.let {
                            "${it.medidos} medidos · Mín ${it.minimoMm} · Máx ${it.maximoMm} mm · ${it.enTallaPct} % en talla 50–60 mm. " +
                                "Toca un chorito para quitarlo o devolverlo; toca fuera para repetir la escala."
                        } ?: "No se pudo calcular: toca dos líneas separadas ${cuadros * 5} cm."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Entre toques:", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                    (1..4).forEach { n ->
                        val elegido = n == cuadros
                        OutlinedButton(
                            onClick = { onCuadros(n) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (elegido) ColorEscala else Color.Transparent,
                                contentColor = if (elegido) Color(0xFF05131F) else Color.White
                            ),
                            modifier = Modifier.height(32.dp)
                        ) { Text("${n * 5} cm", style = MaterialTheme.typography.labelMedium) }
                    }
                }
                Text(
                    "Mientras más separados los toques, más exacta la escala. Toma la foto desde arriba, con el celular paralelo a la placa.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                calibre?.let {
                    LeyendaCalibre(
                        it.distribucion,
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
                            dibujarMedidas(limites, medidas, medidor, quitadas)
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
