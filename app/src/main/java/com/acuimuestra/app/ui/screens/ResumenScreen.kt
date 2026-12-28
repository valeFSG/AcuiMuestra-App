package com.acuimuestra.app.ui.screens

import com.acuimuestra.app.calculo.IndiceForma
import com.acuimuestra.app.ui.components.lineasBalance
import com.acuimuestra.app.ui.components.EtiquetaVolver
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acuimuestra.app.ui.comoFechaHora
import com.acuimuestra.app.ui.densidadTexto
import com.acuimuestra.app.ui.components.FotoMuestra
import com.acuimuestra.app.ui.components.avisosMetodologia
import com.acuimuestra.app.ui.components.lineasMetodologia
import com.acuimuestra.app.viewmodel.RegistroViewModel

@Composable
fun ResumenScreen(
    viewModel: RegistroViewModel,
    onGuardado: () -> Unit,
    onVolver: () -> Unit,
    onOtraMuestra: () -> Unit = {},
    onSiguienteLinea: () -> Unit = {},
    onVerJornada: () -> Unit = {}
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val f = estado.formulario

    val centro = f.centroNombre.trim().ifBlank { estado.centros.find { it.id == f.centroId }?.nombre ?: "—" }
    val linea = f.linea.trim().ifBlank { "—" }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onVolver, enabled = !f.guardando, contentPadding = PaddingValues(0.dp)) { EtiquetaVolver() }
        Column {
            Text("Paso 4 de 4", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Resumen", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Revisa los datos antes de guardar",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth())

        if (f.fotoUri != null) {
            FotoMuestra(fotoUri = f.fotoUri, modifier = Modifier.fillMaxWidth().height(180.dp))
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FilaResumen("Tipo de muestreo", f.tipoFinal + (f.cuelgaPatron.trim().takeIf { f.esCuelgaPatron && it.isNotEmpty() }?.let { " · ${it.uppercase()}" } ?: ""))
                FilaResumen("Centro", centro)
                FilaResumen("Línea", linea)
                FilaResumen("Fecha y hora", "Se asigna al guardar (hora de red)")
                FilaResumen("Tramo muestreado", "${f.tramoCm.trim()} cm")
                FilaResumen("Conteo", "${f.conteo.trim()} individuos")
                FilaResumen("Densidad", densidadTexto(f.conteo.trim().toIntOrNull(), f.tramoCm.trim().toIntOrNull()))
                f.conteoMarcado?.let { FilaResumen("Conteo asistido", "$it marcas sobre la foto") }
                if (f.calibrePromedioMm.isNotBlank()) FilaResumen("Calibre promedio", "${f.calibrePromedioMm.trim()} mm")
                f.calibreAplicado?.let { FilaResumen("Calibre medido", "${it.medidos} choritos · ${it.enTallaPct} % en talla") }
                f.calibreAplicado?.let { c -> IndiceForma.calcular(c.promedioMm, c.anchoPromedioMm, null) }?.let {
                    FilaResumen("Ancho promedio", "${it.anchoMm} mm · ${it.relacionPct} % del largo (${it.tipo})")
                }
                if (f.pesoGramos.isNotBlank()) FilaResumen("Peso muestra", "${f.pesoGramos.trim()} g")
                f.estimacion?.let { e ->
                    FilaResumen("Choritos por kg", "${e.porKg}")
                    e.total?.let { FilaResumen("Total estimado", "${miles(it)} en ${f.pesoTotalKg.trim()} kg") }
                    e.enTalla?.let { FilaResumen("En talla estimados", miles(it)) }
                }
                f.pesoEstimadoG?.let { FilaResumen("Peso estimado por calibre", "${miles(it.toInt())} g") }
                lineasBalance(f.balance, f.mermaRotos.trim().toIntOrNull(), f.mermaVacios.trim().toIntOrNull(), f.mermaOtros.trim().toIntOrNull())
                    .forEach { (etiqueta, valor) -> FilaResumen(etiqueta, valor) }
                f.indicadores.let { i ->
                    lineasMetodologia(i).forEach { (etiqueta, valor) -> FilaResumen(etiqueta, valor) }
                    avisosMetodologia(i).forEach {
                        Text("⚠ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                FilaResumen(
                    "Fotografía",
                    when {
                        f.partes.isNotEmpty() -> "${f.partes.size + 1} fotos"
                        f.fotoUri != null -> "Adjunta"
                        else -> "Sin fotografía"
                    }
                )
                FilaResumen("Observaciones", f.observaciones.trim().ifBlank { "Sin observaciones" })
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = if (f.urgente == null && f.errorGeneral != null) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("¿La muestra es urgente? *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Si es urgente, el supervisor recibe una notificación al instante. Si no, la verá en su panel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OpcionUrgencia("Sí, urgente", f.urgente == true, MaterialTheme.colorScheme.error, Modifier.weight(1f)) {
                        viewModel.onUrgenteChange(true)
                    }
                    OpcionUrgencia("No", f.urgente == false, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) {
                        viewModel.onUrgenteChange(false)
                    }
                }
            }
        }

        f.errorGeneral?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = viewModel::guardar,
            enabled = !f.guardando && f.urgente != null,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            if (f.guardando) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Guardar muestra", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    f.muestraGuardadaId?.let { id ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Muestra #$id guardada · ${f.muestrasEnLinea} de ${f.metaPorLinea} en ${f.linea.trim()}") },
            text = {
                Text(
                    "Fecha y hora: ${f.fechaGuardada?.comoFechaHora() ?: "—"}" +
                            (if (f.horaVerificada) " (hora de red)." else " (sin conexión: hora del dispositivo, no verificada).") +
                            "\nQuedó Pendiente de revisión por el supervisor." +
                            (if (f.urgente == true) "\nMarcada como urgente: se notificará al supervisor." else "\nEl supervisor la verá en su panel.")
                )
            },
            confirmButton = {
                Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                    val siguiente = com.acuimuestra.app.calculo.NombreLinea.siguiente(f.linea)
                    if (f.lineaCompleta) {
                        Button(onClick = { viewModel.siguienteMuestra(otraLinea = true); onSiguienteLinea() }) {
                            Text("Pasar a la línea $siguiente")
                        }
                        TextButton(onClick = { viewModel.siguienteMuestra(otraLinea = false); onOtraMuestra() }) {
                            Text("Otra muestra en ${f.linea.trim()}")
                        }
                    } else {
                        Button(onClick = { viewModel.siguienteMuestra(otraLinea = false); onOtraMuestra() }) {
                            Text("Siguiente muestra en ${f.linea.trim()}")
                        }
                        TextButton(onClick = { viewModel.siguienteMuestra(otraLinea = true); onSiguienteLinea() }) {
                            Text("Pasar a la línea $siguiente")
                        }
                    }
                    TextButton(onClick = { viewModel.reiniciar(); onVerJornada() }) { Text("Terminar y ver la jornada") }
                    TextButton(onClick = { viewModel.reiniciar(); onGuardado() }) { Text("Volver al inicio") }
                }
            }
        )
    }
}

@Composable
private fun OpcionUrgencia(texto: String, elegida: Boolean, color: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    if (elegida) {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = color),
            modifier = modifier.height(48.dp)
        ) { Text(texto, fontWeight = FontWeight.SemiBold) }
    } else {
        OutlinedButton(onClick = onClick, shape = RoundedCornerShape(12.dp), modifier = modifier.height(48.dp)) { Text(texto) }
    }
}

@Composable
private fun FilaResumen(etiqueta: String, valor: String) {
    Column {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.bodyLarge)
    }
}