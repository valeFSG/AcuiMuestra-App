package com.acuimuestra.app.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.SuggestionChip
import com.acuimuestra.app.calculo.Rendimiento
import com.acuimuestra.app.vision.AnalisisFoto
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.LocationOff
import com.acuimuestra.app.data.local.PosicionGps
import com.acuimuestra.app.viewmodel.EstadoGps
import kotlin.math.roundToInt
import com.acuimuestra.app.ui.components.EtiquetaVolver
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as itemsGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acuimuestra.app.viewmodel.CampoRegistro
import com.acuimuestra.app.viewmodel.RegistroViewModel

@Composable
fun NuevaMuestraScreen(
    viewModel: RegistroViewModel,
    onSiguiente: () -> Unit,
    onCancelar: () -> Unit
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val f = estado.formulario
    val context = LocalContext.current
    val pedirUbicacion = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permisos ->
        if (permisos.values.any { it }) viewModel.capturarGps() else viewModel.gpsSinPermiso()
    }
    LaunchedEffect(f.estadoGps) {
        if (f.estadoGps != EstadoGps.INACTIVO) return@LaunchedEffect
        val concedido = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (concedido) viewModel.capturarGps()
        else pedirUbicacion.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        TextButton(onClick = onCancelar, contentPadding = PaddingValues(0.dp)) { EtiquetaVolver("Cancelar") }
        Column {
            Text("Paso 1 de 4", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Nueva muestra", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "¿Dónde y cuándo se tomó la muestra?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(progress = { 0.25f }, modifier = Modifier.fillMaxWidth())

        if (f.ubicacionRecordada) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.History, contentDescription = null)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Se completó con la última ubicación que usaste. Puedes cambiarla si es otra.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tipo de muestreo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (Rendimiento.TIPOS + Rendimiento.TIPO_OTRO).forEach { tipo ->
                        FilterChip(
                            selected = f.tipoMuestreo == tipo,
                            onClick = { viewModel.onTipoMuestreoChange(tipo) },
                            label = { Text(tipo) }
                        )
                    }
                }
                if (f.tipoMuestreo == Rendimiento.TIPO_OTRO) {
                    CampoNombre(f.tipoOtro, viewModel::onTipoOtroChange, "¿Qué tipo de muestreo?", "Ej: Precosecha", f.errores[CampoRegistro.TIPO_OTRO])
                }
                if (f.esCuelgaPatron) {
                    Text(
                        "Se mide la misma cuelga cada mes. Elige una que ya existe o escribe un código nuevo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CampoNombre(f.cuelgaPatron, viewModel::onCuelgaPatronChange, "Código de la cuelga patrón *", "Ej: CP-1", f.errores[CampoRegistro.CUELGA_PATRON])
                    if (estado.cuelgas.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            estado.cuelgas.take(MAX_CHIPS).forEach { c ->
                                SuggestionChip(
                                    onClick = { viewModel.elegirCuelgaPatron(c) },
                                    label = { Text("${c.codigo} · ${c.linea} (${c.muestras})") }
                                )
                            }
                        }
                    }
                }
            }
        }

        CampoNombre(
            valor = f.centroNombre.ifBlank { estado.centros.find { it.id == f.centroId }?.nombre.orEmpty() },
            onCambio = viewModel::onCentroChange,
            etiqueta = "Centro de cultivo *",
            ejemplo = "Escribe el nombre del centro",
            error = f.errores[CampoRegistro.CENTRO]
        )
        val texto = f.centroNombre.trim()
        val sugerencias = estado.centros
            .filter { c -> c.id != f.centroId && (texto.isBlank() || c.nombre.contains(texto, ignoreCase = true)) }
            .take(MAX_CHIPS)
        if (sugerencias.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sugerencias.forEach { c ->
                    SuggestionChip(onClick = { viewModel.seleccionarCentro(c.id, c.nombre) }, label = { Text(c.nombre) })
                }
            }
        }
        CampoNombre(
            valor = f.linea,
            onCambio = viewModel::onLineaChange,
            etiqueta = "Línea *",
            ejemplo = "Por ejemplo: py403",
            error = f.errores[CampoRegistro.LINEA]
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Muestras por línea", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (f.linea.isBlank()) "Meta de la jornada"
                        else "Esta será la muestra ${f.numeroEnLinea} de ${f.metaPorLinea} en ${f.linea.trim()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.onMetaChange(f.metaPorLinea - 1) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(40.dp)
                ) { Text("−") }
                Text(
                    "${f.metaPorLinea}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
                OutlinedButton(
                    onClick = { viewModel.onMetaChange(f.metaPorLinea + 1) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(40.dp)
                ) { Text("+") }
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Talla de cosecha del cliente", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "Los choritos de ${f.tallaCosechaMm} mm o más cuentan como \"en talla\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnalisisFoto.TALLAS_CLIENTE.forEach { mm ->
                        FilterChip(
                            selected = f.tallaCosechaMm == mm,
                            onClick = { viewModel.onTallaCosechaChange(mm) },
                            label = { Text("${"%.1f".format(java.util.Locale.forLanguageTag("es-CL"), mm / 10.0)} cm") }
                        )
                    }
                    if (f.tallaCosechaMm !in AnalisisFoto.TALLAS_CLIENTE) {
                        FilterChip(selected = true, onClick = {}, label = { Text("${f.tallaCosechaMm} mm") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ajustar", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { viewModel.onTallaCosechaChange(f.tallaCosechaMm - 1) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(36.dp)
                    ) { Text("−") }
                    Text("${f.tallaCosechaMm} mm", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp))
                    OutlinedButton(
                        onClick = { viewModel.onTallaCosechaChange(f.tallaCosechaMm + 1) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(36.dp)
                    ) { Text("+") }
                }
            }
        }

        TarjetaGps(
            estado = f.estadoGps,
            posicion = f.posicion,
            onReintentar = {
                if (f.estadoGps == EstadoGps.SIN_PERMISO) {
                    pedirUbicacion.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                } else viewModel.capturarGps()
            }
        )

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Fecha y hora", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "Se registra automáticamente al guardar, usando la hora de red. No se puede modificar.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        OutlinedTextField(
            value = f.tramoCm,
            onValueChange = viewModel::onTramoChange,
            label = { Text("Tramo muestreado (cm) *") },
            singleLine = true,
            isError = f.errores[CampoRegistro.TRAMO] != null,
            supportingText = f.errores[CampoRegistro.TRAMO]?.let { mensaje -> { Text(mensaje) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = f.pesoMallaG,
                onValueChange = viewModel::onPesoMallaChange,
                label = { Text("Peso total malla (g)") },
                singleLine = true,
                isError = f.errores[CampoRegistro.PESO_MALLA] != null,
                supportingText = { Text(f.errores[CampoRegistro.PESO_MALLA] ?: "Se pesa todo primero") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = f.largoCuelgaM,
                onValueChange = viewModel::onLargoCuelgaChange,
                label = { Text("Largo cuelga (m)") },
                singleLine = true,
                isError = f.errores[CampoRegistro.LARGO_CUELGA] != null,
                supportingText = { Text(f.errores[CampoRegistro.LARGO_CUELGA] ?: "Para extrapolar") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.8f)
            )
        }

        Button(
            onClick = { if (viewModel.validarUbicacion()) onSiguiente() },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Siguiente: fotografía", fontWeight = FontWeight.SemiBold)
        }
    }
}

private const val MAX_CHIPS = 6

@Composable
private fun CampoNombre(valor: String, onCambio: (String) -> Unit, etiqueta: String, ejemplo: String, error: String?) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        placeholder = { Text(ejemplo) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { mensaje -> { Text(mensaje) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = androidx.compose.ui.text.input.ImeAction.Next),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun numeroDe(nombre: String): String = nombre.filter(Char::isDigit)

internal fun filtrarOpciones(opciones: List<Pair<Long, String>>, filtro: String): List<Pair<Long, String>> {
    val texto = filtro.trim().lowercase()
    if (texto.isEmpty()) return opciones
    return opciones
        .filter { (_, nombre) -> nombre.lowercase().contains(texto) }
        .sortedBy { (_, nombre) -> if (numeroDe(nombre) == texto) 0 else 1 }
}

@Composable
private fun Selector(
    titulo: String,
    opciones: List<Pair<Long, String>>,
    seleccionado: Long?,
    vacio: String,
    error: String?,
    onSeleccionar: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            titulo,
            style = MaterialTheme.typography.titleSmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
        if (opciones.isEmpty()) {
            Text(vacio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (opciones.size > MAX_CHIPS) {
            SelectorConBusqueda(titulo.removeSuffix(" *"), opciones, seleccionado, error != null, onSeleccionar)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(opciones) { (id, nombre) ->
                    FilterChip(
                        selected = id == seleccionado,
                        onClick = { onSeleccionar(id) },
                        label = { Text(nombre) },
                        shape = CircleShape
                    )
                }
            }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorConBusqueda(
    titulo: String,
    opciones: List<Pair<Long, String>>,
    seleccionado: Long?,
    conError: Boolean,
    onSeleccionar: (Long) -> Unit
) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    val nombreActual = opciones.firstOrNull { it.first == seleccionado }?.second
    Surface(
        onClick = { abierto = true },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            if (conError) 2.dp else 1.dp,
            if (conError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.fillMaxWidth().height(56.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                nombreActual ?: "Toca para elegir (${opciones.size} opciones)",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (nombreActual != null) FontWeight.SemiBold else FontWeight.Normal,
                color = if (nombreActual != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Outlined.ExpandMore, contentDescription = "Abrir lista de $titulo")
        }
    }

    if (abierto) {
        var filtro by rememberSaveable { mutableStateOf("") }
        val visibles = remember(filtro, opciones) { filtrarOpciones(opciones, filtro) }
        val numerico = remember(opciones) { opciones.all { (_, nombre) -> nombre.any(Char::isDigit) } }
        ModalBottomSheet(
            onDismissRequest = { abierto = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Elige $titulo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = filtro,
                    onValueChange = { filtro = it },
                    placeholder = { Text(if (numerico) "Escribe el número" else "Buscar") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = if (numerico) KeyboardType.Number else KeyboardType.Text),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (visibles.isEmpty()) {
                    Text(
                        "Sin resultados para \"$filtro\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
                    ) {
                        itemsGrid(visibles, key = { it.first }) { (id, nombre) ->
                            FilterChip(
                                selected = id == seleccionado,
                                onClick = {
                                    onSeleccionar(id)
                                    abierto = false
                                },
                                label = {
                                    Text(nombre, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun TarjetaGps(estado: EstadoGps, posicion: PosicionGps?, onReintentar: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (estado == EstadoGps.BUSCANDO || estado == EstadoGps.INACTIVO) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    if (estado == EstadoGps.LISTO) Icons.Outlined.MyLocation else Icons.Outlined.LocationOff,
                    contentDescription = null,
                    tint = if (estado == EstadoGps.LISTO) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Ubicación GPS", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    when (estado) {
                        EstadoGps.INACTIVO, EstadoGps.BUSCANDO -> "Buscando señal…"
                        EstadoGps.LISTO -> posicion?.let { textoPosicion(it) } ?: "Sin datos"
                        EstadoGps.SIN_SENAL -> "Sin señal o con la ubicación del teléfono apagada. La muestra se guarda igual."
                        EstadoGps.SIN_PERMISO -> "Sin permiso de ubicación. La muestra se guarda igual."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (estado == EstadoGps.SIN_SENAL || estado == EstadoGps.SIN_PERMISO) {
                TextButton(onClick = onReintentar) { Text("Reintentar") }
            }
        }
    }
}

internal fun textoPosicion(p: PosicionGps): String {
    val local = java.util.Locale.forLanguageTag("es-CL")
    val base = String.format(local, "%.5f, %.5f", p.latitud, p.longitud)
    return p.precisionM?.let { base + " · ±" + it.roundToInt() + " m" } ?: base
}
