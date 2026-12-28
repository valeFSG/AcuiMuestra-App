package com.acuimuestra.app.ui.screens

import com.acuimuestra.app.ui.components.TarjetaBalance
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import com.acuimuestra.app.ui.components.EtiquetaVolver
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acuimuestra.app.ui.components.ConteoAsistido
import com.acuimuestra.app.ui.components.FotoMuestra
import com.acuimuestra.app.ui.components.LeyendaCalibre
import com.acuimuestra.app.ui.components.MedirCalibre
import com.acuimuestra.app.ui.components.TarjetaMetodologia
import com.acuimuestra.app.vision.Estimacion
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.viewmodel.CampoRegistro
import com.acuimuestra.app.viewmodel.RegistroViewModel
import com.acuimuestra.app.viewmodel.ReglasRegistro

@Composable
fun ConteoScreen(
    viewModel: RegistroViewModel,
    onSiguiente: () -> Unit,
    onVolver: () -> Unit,
    onOtraFoto: () -> Unit = {}
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val f = estado.formulario
    var mostrarConteo by remember { mutableStateOf(false) }
    var mostrarCalibre by remember { mutableStateOf(false) }
    val foto = f.fotoUri
    val analizada = f.fotoAnalizada

    if (mostrarCalibre && foto != null && analizada != null) {
        MedirCalibre(
            fotoUri = foto,
            foto = analizada,
            puntos = f.puntosEscala,
            calibre = f.calibreFoto,
            excluidas = f.excluidas,
            cm = f.cmEscala,
            onCm = viewModel::onCmEscalaChange,
            onPunto = viewModel::tocarFotoCalibre,
            onLimpiar = viewModel::limpiarEscala,
            onUsar = {
                viewModel.usarCalibre()
                mostrarCalibre = false
            },
            onCerrar = { mostrarCalibre = false }
        )
    }

    if (mostrarConteo && foto != null) {
        ConteoAsistido(
            fotoUri = foto,
            marcas = f.marcas,
            onAgregar = viewModel::agregarMarca,
            onDeshacer = viewModel::deshacerMarca,
            onLimpiar = viewModel::limpiarMarcas,
            onUsar = {
                viewModel.usarConteoAsistido()
                mostrarConteo = false
            },
            onCerrar = { mostrarConteo = false }
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onVolver, contentPadding = PaddingValues(0.dp)) { EtiquetaVolver() }
        Column {
            Text("Paso 3 de 4", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Conteo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Marca los individuos sobre la foto o ingresa el conteo a mano",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(progress = { 0.75f }, modifier = Modifier.fillMaxWidth())

        if (foto != null) {
            Card(
                onClick = { mostrarConteo = true },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FotoMuestra(fotoUri = foto, modifier = Modifier.size(72.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("Conteo asistido", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (f.marcas.isEmpty()) "Toca para marcar cada chorito sobre la foto"
                            else "${f.marcas.size} marcas · toca para seguir marcando",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                }
            }
        }

        if (foto != null) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Conteo automático · YOLO", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    when {
                        f.detectando -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Detectando choritos en la foto…", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
                        }
                        analizada == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("No se pudo analizar la foto en el celular.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = viewModel::detectarDeNuevo) { Text("Reintentar") }
                        }
                        else -> {
                            Text(
                                "${analizada.conteo} choritos detectados",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            AnalisisFoto.avisos(analizada).forEach { aviso ->
                                Text(aviso.texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            (f.calibreAplicado ?: f.calibreFoto)?.let { c ->
                                Text(
                                    "Calibre de ${c.medidos} choritos: ${c.promedioMm} mm promedio (${c.minimoMm}–${c.maximoMm} mm) · ${c.enTallaPct} % en talla (≥ ${c.tallaMm} mm)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                LeyendaCalibre(c.distribucion, c.tallaMm)
                            }
                            Text(
                                "Revisa las marcas en el conteo asistido: agrega los que falten o quita los que sobren.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = viewModel::usarConteoDetector,
                                    enabled = analizada.conteo > 0,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Usar ${analizada.conteo}") }
                                OutlinedButton(
                                    onClick = { mostrarCalibre = true },
                                    enabled = analizada.conteo > 0,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Medir calibre") }
                            }
                        }
                    }
                }
            }
        }

        if (foto != null) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Submuestra ${f.partes.size + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (f.partes.isEmpty()) "Separa 50 a 70 choritos, toma la foto y mide el calibre. Pesa esta submuestra y anótalo. Después agrega la siguiente: la app suma todo."
                        else "Submuestras anteriores: ${f.partes.size} · ${f.conteoPartes} choritos. El conteo y el calibre ya suman todas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CampoNumero(
                        valor = f.pesoSubmuestra,
                        onCambio = viewModel::onPesoSubmuestraChange,
                        etiqueta = "Peso de esta submuestra (g)",
                        error = f.errores[CampoRegistro.PESO_SUBMUESTRA],
                        decimal = true
                    )
                    f.balance.let { b ->
                        val avance = b.avancePct
                        if (b.pesoMallaG != null && b.procesadoG != null && avance != null) {
                            LinearProgressIndicator(
                                progress = { (avance / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                            Text(
                                "Procesado: ${b.procesadoG.toInt()} g de ${b.pesoMallaG.toInt()} g ($avance %) · ${f.conteo.ifBlank { "0" }} choritos",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { if (viewModel.agregarOtraFoto()) onOtraFoto() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("+ Agregar submuestra") }
                        if (f.partes.isNotEmpty()) {
                            TextButton(onClick = viewModel::quitarUltimaParte) { Text("Quitar anterior") }
                        }
                    }
                }
            }
        }

        CampoNumero(
            valor = f.conteo,
            onCambio = viewModel::onConteoChange,
            etiqueta = "Conteo de individuos *",
            error = f.errores[CampoRegistro.CONTEO],
            decimal = false
        )
        f.conteoMarcado?.let { marcadas ->
            Text(
                if (f.conteo.trim() == marcadas.toString()) "Conteo asistido: $marcadas marcas sobre la foto"
                else "Conteo asistido: $marcadas marcas · ajustado a mano",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        OutlinedTextField(
            value = f.observaciones,
            onValueChange = viewModel::onObservacionesChange,
            label = { Text("Observaciones (opcional)") },
            minLines = 3,
            isError = f.errores[CampoRegistro.OBSERVACIONES] != null,
            supportingText = {
                Text(f.errores[CampoRegistro.OBSERVACIONES] ?: "${f.observaciones.length}/${ReglasRegistro.MAX_OBSERVACIONES}")
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Text("Datos opcionales", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CampoNumero(
                valor = f.calibrePromedioMm,
                onCambio = viewModel::onCalibreChange,
                etiqueta = "Calibre promedio (mm)",
                error = f.errores[CampoRegistro.CALIBRE],
                decimal = true,
                modifier = Modifier.weight(1f)
            )
            CampoNumero(
                valor = f.pesoGramos,
                onCambio = viewModel::onPesoChange,
                etiqueta = "Peso muestra completa (g)",
                error = f.errores[CampoRegistro.PESO],
                decimal = true,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            "Si pesas los choritos de la foto (por ejemplo 1000 g = 1 kg), la app calcula cuántos hay por kilo. Si no tienes balanza, déjalo vacío.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        f.pesoEstimadoG?.let { peso ->
            val ajuste = f.ajustePeso
            Text(
                "Peso estimado por calibre: ${miles(peso.toInt())} g" +
                    (ajuste?.let { " (error de ±${it.errorPct} %, aprendido de ${it.muestras} muestras pesadas)" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (f.ajustePeso == null && f.pesoGramos.isBlank()) {
            Text(
                "Para que la app estime el peso sin balanza, pesa al menos 5 muestras de este centro con foto y calibre medido.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        f.estimacion?.let { e -> TarjetaEstimacion(e, f.calibreAplicado?.enTallaPct, f.tallaCosechaMm) }

        Text("Peso por unidad y desprendimiento", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CampoNumero(
                valor = f.individuosPesados,
                onCambio = viewModel::onIndividuosChange,
                etiqueta = "Choritos pesados",
                error = f.errores[CampoRegistro.INDIVIDUOS],
                decimal = false,
                modifier = Modifier.weight(1f)
            )
            CampoNumero(
                valor = f.pesoIndividuosG,
                onCambio = viewModel::onPesoIndividuosChange,
                etiqueta = "Peso de esos (g)",
                error = f.errores[CampoRegistro.PESO_INDIVIDUOS],
                decimal = true,
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            "Pesa juntos 10 a 20 choritos y escribe cuántos eran y cuánto pesaron. La app calcula el peso por unidad y estima el peso de toda la muestra.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CampoNumero(
            valor = f.sueltos,
            onCambio = viewModel::onSueltosChange,
            etiqueta = "Choritos sueltos (desprendidos)",
            error = f.errores[CampoRegistro.SUELTOS],
            decimal = false
        )
        TarjetaMetodologia(f.indicadores)

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Merma", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Choritos que se desechan al procesar la malla. Pésalos juntos y anota cuántos hay de cada tipo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CampoNumero(f.mermaPesoG, viewModel::onMermaPesoChange, "Peso total merma (g)", f.errores[CampoRegistro.MERMA_PESO], decimal = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoNumero(f.mermaRotos, viewModel::onMermaRotosChange, "Rotos", f.errores[CampoRegistro.MERMA_ROTOS], decimal = false, modifier = Modifier.weight(1f))
                    CampoNumero(f.mermaVacios, viewModel::onMermaVaciosChange, "Vacíos", f.errores[CampoRegistro.MERMA_VACIOS], decimal = false, modifier = Modifier.weight(1f))
                    CampoNumero(f.mermaOtros, viewModel::onMermaOtrosChange, "Otros", f.errores[CampoRegistro.MERMA_OTROS], decimal = false, modifier = Modifier.weight(1f))
                }
            }
        }

        TarjetaBalance(f.balance)

        Button(
            onClick = { if (viewModel.validarConteo()) onSiguiente() },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Siguiente: resumen", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CampoNumero(
    valor: String,
    onCambio: (String) -> Unit,
    etiqueta: String,
    error: String?,
    decimal: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { mensaje -> { Text(mensaje) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Next
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    )
}
@Composable
fun TarjetaEstimacion(e: Estimacion, enTallaPct: Int?, tallaMm: Int) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${e.porKg} choritos por kg", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            e.total?.let {
                Text("Total estimado: ${miles(it)} choritos", style = MaterialTheme.typography.bodyMedium)
            }
            when {
                e.enTalla != null -> Text(
                    "En talla (≥ $tallaMm mm): ${miles(e.enTalla)} choritos · $enTallaPct %",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                e.total != null -> Text(
                    "Mide el calibre en la foto para estimar cuántos están en talla.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

fun miles(valor: Int): String = String.format(java.util.Locale.US, "%,d", valor).replace(',', '.')
