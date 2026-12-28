package com.acuimuestra.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.acuimuestra.app.calculo.PuntoEvolucion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val formatoMes = SimpleDateFormat("dd-MM-yyyy", Locale.forLanguageTag("es-CL"))

fun filasEvolucion(puntos: List<PuntoEvolucion>): List<List<String>> = puntos.map { p ->
    listOf(
        formatoMes.format(Date(p.fecha)),
        p.calibreMm?.let { numero(it) } ?: "—",
        p.crecimientoMm?.let { (if (it > 0) "+" else "") + numero(it) } ?: "—",
        p.mmPorMes?.let { numero(it) } ?: "—",
        p.enTallaPct?.toString() ?: "—",
        p.porKg?.toString() ?: "—"
    )
}

@Composable
fun TarjetaEvolucion(codigo: String, puntos: List<PuntoEvolucion>, modifier: Modifier = Modifier.fillMaxWidth()) {
    if (puntos.isEmpty()) return
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Evolución de la cuelga patrón $codigo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                if (puntos.size == 1) "Primera medición. Desde la próxima se verá cuánto creció."
                else "${puntos.size} mediciones",
                style = MaterialTheme.typography.bodySmall
            )
            val cab = listOf("Fecha", "Calibre", "Crec.", "mm/mes", "% talla", "Ch./kg")
            Row(Modifier.fillMaxWidth()) {
                cab.forEach { Text(it, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)) }
            }
            filasEvolucion(puntos).forEach { fila ->
                Row(Modifier.fillMaxWidth()) {
                    fila.forEach { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}
