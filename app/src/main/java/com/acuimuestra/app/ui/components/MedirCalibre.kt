package com.acuimuestra.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.acuimuestra.app.viewmodel.Marca
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.vision.Calibre
import com.acuimuestra.app.vision.FotoAnalizada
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
    onPunto: (Float, Float) -> Unit,
    onLimpiar: () -> Unit,
    onUsar: () -> Unit,
    onCerrar: () -> Unit
) {
    val dudosas = AnalisisFoto.sospechosas(foto.cajas).toSet()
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
                        0 -> "Toca una línea de la cuadrícula y luego la línea paralela siguiente (5 cm). Pellizca para ampliar."
                        1 -> "Ahora toca la línea siguiente, a 5 cm de la primera."
                        else -> calibre?.let {
                            "Mín ${it.minimoMm} mm · Máx ${it.maximoMm} mm · ${it.enTallaPct} % en talla 50–60 mm · ${it.medidos} medidos"
                        } ?: "No se pudo calcular: toca dos líneas separadas 5 cm."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )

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
                        val ex = limites.width / foto.ancho
                        val ey = limites.height / foto.alto
                        foto.cajas.forEach { caja ->
                            drawRect(
                                color = if (caja in dudosas) ColorDudosa else ColorCaja,
                                topLeft = Offset(limites.left + caja.x1 * ex, limites.top + caja.y1 * ey),
                                size = Size(caja.ancho * ex, caja.alto * ey),
                                style = Stroke(2.dp.toPx())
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
