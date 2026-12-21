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
import com.acuimuestra.app.calculo.Indicadores
import com.acuimuestra.app.calculo.Metodologia
import com.acuimuestra.app.data.model.MuestraDetalle
import com.acuimuestra.app.vision.MedicionFoto
import java.util.Locale

fun MuestraDetalle.indicadores(): Indicadores = Metodologia.guardado(
    MedicionFoto.decodificar(medicionFoto).size,
    calibrePromedioMm, calibreDesvMm, enTallaPct, conteo, pesoGramos, individuosPesados, pesoIndividuosG, sueltos, tramoCm
)

fun numero(v: Double): String = String.format(Locale("es", "CL"), "%.1f", v)

fun lineasMetodologia(i: Indicadores): List<Pair<String, String>> = listOfNotNull(
    i.medidos?.let { "Individuos medidos" to "$it" },
    i.promedioMm?.let { p -> "Talla promedio" to (numero(p) + (i.desviacionMm?.let { " ± ${numero(it)}" } ?: "") + " mm") },
    i.variacionPct?.let { "Variación del calibre (CV)" to "$it %" },
    i.fueraCalibrePct?.let { "Bajo talla de cosecha" to "$it %" },
    i.pesoUnitarioG?.let { "Peso promedio por unidad" to "${numero(it)} g" },
    i.pesoEstimadoMuestraG?.let { e ->
        "Peso estimado de la muestra" to ("${numero(e)} g" + (i.diferenciaPesoPct?.let { d -> " (${if (d > 0) "+" else ""}$d % vs balanza)" } ?: ""))
    },
    i.desprendimientoPct?.let { "Desprendimiento" to "${numero(it)} %" },
    i.kgPorMetro?.let { "Rendimiento" to "${String.format(Locale("es", "CL"), "%.2f", it)} kg por metro de cuelga" },
    i.kgComercialPorMetro?.let { "Con calibre comercial" to "${String.format(Locale("es", "CL"), "%.2f", it)} kg por metro (aprox.)" }
)

fun avisosMetodologia(i: Indicadores): List<String> = listOfNotNull(
    if (i.pocosMedidos) "Solo ${i.medidos} medidos: se recomiendan al menos ${Metodologia.MIN_MEDIDOS} (30–50)." else null,
    if (i.pocosPesados) "Se recomienda pesar al menos ${Metodologia.MIN_PESADOS} individuos (10–20)." else null
)

@Composable
fun TarjetaMetodologia(i: Indicadores, modifier: Modifier = Modifier.fillMaxWidth()) {
    if (i.vacio) return
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Indicadores del muestreo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            lineasMetodologia(i).forEach { (etiqueta, valor) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(etiqueta, style = MaterialTheme.typography.bodyMedium)
                    Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            avisosMetodologia(i).forEach {
                Text("⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
