package com.acuimuestra.app.ui.components

import com.acuimuestra.app.calculo.IndiceForma
import com.acuimuestra.app.calculo.Forma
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
import com.acuimuestra.app.calculo.Balance
import com.acuimuestra.app.calculo.Rendimiento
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

fun MuestraDetalle.balance(): Balance = Rendimiento.calcular(
    conteo, tramoCm, largoCuelgaM, pesoMallaG, Rendimiento.pesos(pesosSubmuestras), pesoGramos, mermaPesoG,
    listOfNotNull(mermaRotos, mermaVacios, mermaOtros).takeIf { it.isNotEmpty() }?.sum()
)

private fun kg(v: Double) = String.format(Locale("es", "CL"), "%.2f", v)
private fun entero(v: Number) = String.format(Locale("es", "CL"), "%,d", v.toLong()).replace(',', '.')

fun lineasBalance(b: Balance, rotos: Int? = null, vacios: Int? = null, otros: Int? = null): List<Pair<String, String>> = listOfNotNull(
    b.pesoMallaG?.let { "Peso total de la malla" to "${entero(it.toInt())} g" },
    b.sumaSubmuestrasG?.let { "Submuestras pesadas" to "${b.submuestras} · ${entero(it.toInt())} g" },
    b.mermaG?.let { m -> "Merma" to ("${entero(m.toInt())} g" + (b.mermaPct?.let { " (${numero(it)} %)" } ?: "")) },
    if (rotos != null || vacios != null || otros != null)
        "Merma por tipo" to "Rotos: ${rotos ?: 0} · Vacíos: ${vacios ?: 0} · Otros: ${otros ?: 0}" else null,
    b.diferenciaG?.let { d ->
        (if (d >= 0) "Sin procesar / diferencia" else "Diferencia (exceso)") to "${entero(kotlin.math.abs(d).toInt())} g" +
            (b.avancePct?.let { " · procesado $it %" } ?: "")
    },
    b.choritosEstimadosMalla?.let { "Choritos estimados en la malla" to "${entero(it)} (por peso)" },
    b.choritosPorMetro?.let { c -> "Choritos por metro / por cuelga" to "${entero(c)} / ${b.choritosPorCuelga?.let(::entero) ?: "—"}" },
    b.kgPorMetro?.let { k -> "Rendimiento por metro / por cuelga" to "${kg(k)} kg / ${b.kgPorCuelga?.let(::kg) ?: "—"} kg" },
    b.mermaGPorMetro?.let { m -> "Merma por metro / por cuelga" to "${entero(m.toInt())} g / ${b.mermaKgPorCuelga?.let(::kg) ?: "—"} kg" }
)

@Composable
fun TarjetaBalance(b: Balance, modifier: Modifier = Modifier.fillMaxWidth()) {
    val lineas = lineasBalance(b)
    if (lineas.isEmpty()) return
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = modifier
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Balance de la malla (cuelga de ${numero(b.largoCuelgaM)} m)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            lineas.forEach { (etiqueta, valor) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(etiqueta, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

fun MuestraDetalle.forma(): Forma? = IndiceForma.calcular(
    calibrePromedioMm, anchoPromedioMm,
    IndiceForma.pesoUnitario(individuosPesados, pesoIndividuosG, Metodologia.pesoEfectivo(pesoGramos, pesoEstimadoG, individuosPesados, pesoIndividuosG, conteo), conteo)
)

fun lineasForma(f: Forma?): List<Pair<String, String>> = if (f == null) emptyList() else listOfNotNull(
    "Ancho promedio" to "${numero(f.anchoMm)} mm",
    "Relación ancho/largo" to "${f.relacionPct} % · ${f.tipo}",
    f.pesoUnitarioG?.let { "Peso unitario" to "${numero(it)} g" },
    f.indicePeso?.let { "Índice peso/tamaño" to "${String.format(Locale("es", "CL"), "%.2f", it)} (referencial)" }
)

@Composable
fun TarjetaForma(f: Forma?, modifier: Modifier = Modifier.fillMaxWidth()) {
    val lineas = lineasForma(f)
    if (lineas.isEmpty()) return
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Forma de la concha", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            lineas.forEach { (etiqueta, valor) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(etiqueta, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                "Más ancho y más peso para el mismo largo = chorito más lleno. Referencial hasta calibrarlo con rendimiento de carne.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
