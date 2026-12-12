package com.acuimuestra.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.acuimuestra.app.calculo.duracionTexto
import com.acuimuestra.app.ui.ExportadorCsv
import com.acuimuestra.app.ui.ReporteJornada
import com.acuimuestra.app.ui.compartirCsv
import com.acuimuestra.app.ui.compartirReporte
import com.acuimuestra.app.ui.components.EtiquetaVolver
import com.acuimuestra.app.viewmodel.JornadaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JornadaScreen(onVolver: () -> Unit, viewModel: JornadaViewModel = viewModel(factory = JornadaViewModel.Factory)) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val r = estado.resumen
    val context = LocalContext.current
    val alcance = rememberCoroutineScope()
    var generando by remember { mutableStateOf(false) }
    val local = Locale.forLanguageTag("es-CL")

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onVolver, contentPadding = PaddingValues(0.dp)) { EtiquetaVolver() }
        Text("Jornada", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = viewModel::diaAnterior) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Día anterior")
            }
            Text(
                if (estado.esHoy) "Hoy" else SimpleDateFormat("EEEE d 'de' MMMM", local).format(Date(estado.dia)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = viewModel::diaSiguiente, enabled = !estado.esHoy) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Día siguiente")
            }
        }

        if (r.muestras == 0) {
            Text(
                "No hay muestras registradas este día.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            ReporteJornada.indicadores(r).chunked(2).forEach { par ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    par.forEach { (etiqueta, valor) ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(valor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Text("Por línea", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            r.lineas.forEach { l ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${l.tren} · ${l.linea}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${l.muestras} muestras · ${l.choritos} choritos" +
                                (l.calibreMm?.let { " · ${String.format(local, "%.1f", it)} mm" } ?: "") +
                                (l.enTallaPct?.let { " · $it % en talla" } ?: "") +
                                (l.porKg?.let { " · $it por kg" } ?: "") +
                                (l.tiempoSeg?.let { " · ${duracionTexto(it)} por muestra" } ?: ""),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Button(
                onClick = {
                    generando = true
                    alcance.launch {
                        runCatching {
                            val detalles = viewModel.detalles()
                            withContext(Dispatchers.IO) { ReporteJornada.generar(context, estado.dia, estado.muestras, detalles) }
                        }
                            .onSuccess { compartirReporte(context, it) }
                        generando = false
                    }
                },
                enabled = !generando,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (generando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text("Descargar PDF de la jornada (con fotos)", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { compartirCsv(context, ExportadorCsv.generar(estado.muestras)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Exportar a Excel (CSV)") }
        }
    }
}
