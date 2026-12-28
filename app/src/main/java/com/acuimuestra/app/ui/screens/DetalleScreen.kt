package com.acuimuestra.app.ui.screens

import com.acuimuestra.app.ui.components.forma
import com.acuimuestra.app.ui.components.TarjetaForma
import com.acuimuestra.app.calculo.Rendimiento
import com.acuimuestra.app.calculo.PuntoEvolucion
import com.acuimuestra.app.ui.components.TarjetaEvolucion
import com.acuimuestra.app.ui.components.balance
import com.acuimuestra.app.ui.components.TarjetaBalance
import com.acuimuestra.app.ui.ReporteMuestra
import com.acuimuestra.app.ui.compartirReporte
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.acuimuestra.app.ui.abrirMapa
import com.acuimuestra.app.data.local.PosicionGps
import androidx.compose.material.icons.outlined.Map
import com.acuimuestra.app.ui.components.EtiquetaVolver
import com.acuimuestra.app.ui.components.VisorFoto
import com.acuimuestra.app.ui.components.TarjetaMetodologia
import com.acuimuestra.app.ui.components.indicadores
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.ZoomIn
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.data.model.MuestraDetalle
import com.acuimuestra.app.data.model.codigoMuestra
import com.acuimuestra.app.ui.comoFechaHora
import com.acuimuestra.app.ui.densidadTexto
import com.acuimuestra.app.ui.components.FotoMuestra
import com.acuimuestra.app.ui.components.FotoCalibrada
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.vision.MedicionFoto
import com.acuimuestra.app.calculo.duracionTexto
import com.acuimuestra.app.ui.theme.AzulPrincipal
import com.acuimuestra.app.ui.theme.AzulProfundo
import com.acuimuestra.app.viewmodel.DetalleUiState
import com.acuimuestra.app.viewmodel.EstadoAnalisisIa
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PostAdd
import com.acuimuestra.app.data.model.AnalisisGuardado
import java.util.Locale
import com.acuimuestra.app.viewmodel.DetalleViewModel
import com.acuimuestra.app.viewmodel.FormularioCorreccion
import androidx.compose.ui.platform.LocalContext
import com.acuimuestra.app.ui.compartirTexto
import com.acuimuestra.app.ui.resumenTexto
import com.acuimuestra.app.ui.components.SelectorFoto

@Composable
fun DetalleScreen(
    muestraId: Long,
    onVolver: () -> Unit,
    viewModel: DetalleViewModel = viewModel(factory = DetalleViewModel.factory(muestraId))
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val evolucion by viewModel.evolucion.collectAsStateWithLifecycle()
    val muestra = estado.muestra

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        when {
            estado.cargando -> Box(
                Modifier.fillMaxWidth().statusBarsPadding().padding(48.dp),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            muestra == null -> Column(Modifier.statusBarsPadding().padding(24.dp)) {
                TextButton(onClick = onVolver, contentPadding = PaddingValues(0.dp)) { EtiquetaVolver() }
                Text("No se encontró la muestra", style = MaterialTheme.typography.bodyLarge)
            }

            else -> {
                Encabezado(muestra, onVolver)
                Column(
                    Modifier.padding(20.dp).navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Metricas(muestra, evolucion)
                    val fotoCalibre = muestra.fotoUri
                    if (fotoCalibre != null && !muestra.medicionFoto.isNullOrBlank()) {
                        Seccion("Calibre de cada chorito") {
                            FotoCalibrada(fotoCalibre, muestra.medicionFoto, AnalisisFoto.tallaGuardada(muestra.tallaCosechaMm), Modifier.fillMaxWidth().height(380.dp))
                        }
                    }

                    Seccion("Ubicación") {
                        Dato("Centro de cultivo", muestra.centroNombre)
                        Dato("Línea", muestra.lineaNombre)
                        val lat = muestra.latitud
                        val lon = muestra.longitud
                        if (lat != null && lon != null) {
                            val contexto = LocalContext.current
                            Dato("Coordenadas GPS", textoPosicion(PosicionGps(lat, lon, muestra.precisionGpsM)))
                            OutlinedButton(
                                onClick = { abrirMapa(contexto, lat, lon, "Muestra ${codigoMuestra(muestra.uuid)}") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            ) {
                                Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Ver en el mapa")
                            }
                        } else {
                            Dato("Coordenadas GPS", "No registradas")
                        }
                    }
                    Seccion("Registro") {
                        Dato(
                            "Fecha y hora",
                            muestra.fechaHora.comoFechaHora() +
                                    if (muestra.horaVerificada) " · hora de red" else " · no verificada (sin conexión)"
                        )
                        Dato("Operador", muestra.operadorNombre)
                        Dato("Tipo de muestreo", Rendimiento.tipoNormalizado(muestra.tipoMuestreo) + (muestra.cuelgaPatron?.let { " · $it" } ?: ""))
                        Dato("Prioridad", if (muestra.urgente) "Urgente" else "Normal")
                        muestra.duracionSeg?.let { Dato("Tiempo de registro", duracionTexto(it)) }
                        muestra.pesoEstimadoG?.let { Dato("Peso estimado por calibre", "${it.toInt()} g") }
                        muestra.revisorNombre?.let { Dato("Revisado por", it) }
                        Dato(
                            "Fotografía",
                            when {
                                muestra.fotosExtra != null -> "${muestra.fotosExtra.lines().size + 1} fotos (se muestra la primera)"
                                muestra.fotoUri != null -> "Adjunta"
                                else -> "Sin fotografía"
                            }
                        )
                        muestra.conteoMarcado?.let { marcadas ->
                            Dato(
                                "Conteo asistido",
                                "$marcadas marcas sobre la foto" +
                                        if (marcadas != muestra.conteo) " · ajustado a mano a ${muestra.conteo}" else ""
                            )
                        }
                        Dato("Sincronización", if (muestra.sincronizada) "Enviada al servidor" else "Pendiente de sincronización")
                    }
                    Seccion("Observaciones") {
                        Text(
                            muestra.observaciones.ifBlank { "Sin observaciones" },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (muestra.observaciones.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (estado.puedeAnalizar || estado.analisisVigente != null) {
                        TarjetaAnalisisIa(
                            estado = estado.analisis,
                            guardado = estado.analisisVigente,
                            conteoOperador = muestra.conteo,
                            puedeAnalizar = estado.puedeAnalizar,
                            puedeComentar = estado.puedeRevisar,
                            onAnalizar = viewModel::analizarConIa,
                            onAgregarComentario = viewModel::agregarAnalisisAlComentario
                        )
                    }
                    val context = LocalContext.current
                    val alcance = rememberCoroutineScope()
                    var generando by remember { mutableStateOf(false) }
                    Button(
                        onClick = {
                            generando = true
                            alcance.launch {
                                runCatching { withContext(Dispatchers.IO) { ReporteMuestra.generar(context, muestra, evolucion) } }
                                    .onSuccess { compartirReporte(context, it) }
                                generando = false
                            }
                        },
                        enabled = !generando,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        if (generando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text("Descargar reporte PDF", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { compartirTexto(context, muestra.resumenTexto()) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Compartir resumen")
                    }

                    muestra.comentarioSupervisor?.let { comentario ->
                        Aviso(
                            titulo = "Comentario del supervisor",
                            texto = comentario,
                            esAlerta = muestra.estado == EstadoRevision.OBSERVADO
                        )
                    }
                    estado.mensaje?.let { Aviso(titulo = "Listo", texto = it, esAlerta = false) }

                    Acciones(estado, viewModel)
                }
            }
        }
    }
}

@Composable
private fun Encabezado(muestra: MuestraDetalle, onVolver: () -> Unit) {
    val conFoto = muestra.fotoUri != null
    var verFoto by rememberSaveable { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (conFoto) 300.dp else 200.dp)
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.verticalGradient(listOf(AzulProfundo, AzulPrincipal)))
    ) {
        muestra.fotoUri?.let { uri ->
            FotoMuestra(fotoUri = uri, modifier = Modifier.matchParentSize())
        }
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.7f))
                    )
                )
                .then(if (conFoto) Modifier.clickable { verFoto = true } else Modifier)
        )
        if (conFoto) {
            Surface(
                onClick = { verFoto = true },
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.45f),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ver foto", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        TextButton(
            onClick = onVolver,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)
        ) {
            EtiquetaVolver(color = Color.White, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            EtiquetaEstado(muestra.estado)
            Spacer(Modifier.height(8.dp))
            Text(
                "Muestra ${codigoMuestra(muestra.uuid)}",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                "${muestra.centroNombre} · ${muestra.lineaNombre}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
    if (verFoto) {
        muestra.fotoUri?.let { uri -> VisorFoto(fotoUri = uri, onCerrar = { verFoto = false }) }
    }
}

@Composable
private fun Metricas(muestra: MuestraDetalle, evolucion: List<PuntoEvolucion> = emptyList()) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metrica("Conteo", "${muestra.conteo}", "individuos", destacada = true, modifier = Modifier.weight(1f))
            Metrica("Tramo", "${muestra.tramoCm}", "cm", modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metrica(
                "Densidad",
                densidadTexto(muestra.conteo, muestra.tramoCm).removeSuffix(" ind/m"),
                "ind/m",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metrica("Calibre", muestra.calibrePromedioMm?.toString() ?: "—", "mm", modifier = Modifier.weight(1f))
            Metrica("Peso muestra", muestra.pesoGramos?.toString() ?: "—", "g", modifier = Modifier.weight(1f))
        }
        val estimacion = MedicionFoto.estimar(muestra.conteo, muestra.pesoGramos ?: muestra.pesoEstimadoG, muestra.pesoTotalKg, muestra.enTallaPct)
        if (muestra.enTallaPct != null || estimacion != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metrica("En talla ≥ ${AnalisisFoto.tallaGuardada(muestra.tallaCosechaMm)} mm", muestra.enTallaPct?.toString() ?: "—", "%", modifier = Modifier.weight(1f))
                Metrica("Por kilo", estimacion?.porKg?.toString() ?: "—", "choritos", modifier = Modifier.weight(1f))
            }
        }
        estimacion?.total?.let { total ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metrica("Total estimado", miles(total), "en ${muestra.pesoTotalKg} kg", modifier = Modifier.weight(1f))
                Metrica("En talla estimados", estimacion.enTalla?.let { miles(it) } ?: "—", "choritos", modifier = Modifier.weight(1f))
            }
        }
        TarjetaMetodologia(muestra.indicadores())
        TarjetaForma(muestra.forma())
        TarjetaBalance(muestra.balance())
        muestra.cuelgaPatron?.let { TarjetaEvolucion(it, evolucion) }
    }
}

@Composable
private fun Metrica(
    etiqueta: String,
    valor: String,
    unidad: String,
    modifier: Modifier = Modifier,
    destacada: Boolean = false
) {
    val colores = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (destacada) colores.primary else colores.surfaceContainerLowest,
            contentColor = if (destacada) colores.onPrimary else colores.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = LocalContentColor.current.copy(alpha = 0.75f))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(valor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (valor != "—") {
                    Text(
                        " $unidad",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalContentColor.current.copy(alpha = 0.75f),
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaAnalisisIa(
    estado: EstadoAnalisisIa,
    guardado: AnalisisGuardado?,
    conteoOperador: Int,
    puedeAnalizar: Boolean,
    puedeComentar: Boolean,
    onAnalizar: () -> Unit,
    onAgregarComentario: () -> Unit
) {
    Seccion("Análisis con IA") {
        when {
            estado == EstadoAnalisisIa.Cargando -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text("Analizando la foto: choritos, cholgas y calidad…", style = MaterialTheme.typography.bodyMedium)
            }

            guardado != null -> ResultadoIa(guardado, conteoOperador)

            puedeAnalizar -> Text(
                "Segunda opinión sobre la foto: cuenta choritos y cholgas por separado, calcula el % de cholga, " +
                    "evalúa la calidad de la imagen y sugiere qué hacer. El resultado queda guardado en la muestra.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (estado is EstadoAnalisisIa.Error) {
            Text(estado.mensaje, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }

        if (estado != EstadoAnalisisIa.Cargando) {
            if (guardado != null && puedeComentar) {
                OutlinedButton(
                    onClick = onAgregarComentario,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Agregar análisis al comentario")
                }
            }
            if (puedeAnalizar) {
                if (guardado == null) {
                    Button(
                        onClick = onAnalizar,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (estado is EstadoAnalisisIa.Error) "Reintentar" else "Analizar con IA", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(onClick = onAnalizar) { Text("Analizar de nuevo") }
                }
            }
        }
    }
}

@Composable
private fun ResultadoIa(r: AnalisisGuardado, conteoOperador: Int) {
    val local = Locale.forLanguageTag("es-CL")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        CifraIa(if (r.detector != null) "Choritos · YOLO" else "Choritos", r.conteoReferencia.toString(), Modifier.weight(1f))
        CifraIa("Cholgas", r.cholgas.toString(), Modifier.weight(1f))
        CifraIa("% cholga", String.format(local, "%.1f", r.porcentajeCholga), Modifier.weight(1f))
    }
    if (r.detector != null) {
        Dato("Conteo principal", "Detector YOLO")
        Dato("Estimación de la IA generativa", "${r.choritos} choritos · se usa para cholgas, calidad y recomendación")
    }
    Dato(
        "Conteo registrado por el operador",
        conteoOperador.toString() + (r.diferenciaPorcentaje(conteoOperador)?.let {
            " · diferencia " + String.format(local, "%.1f", it) + " % con " +
                if (r.detector != null) "el detector" else "la IA"
        } ?: "")
    )
    r.confianza?.let { Dato("Confianza de la IA", it.replaceFirstChar { c -> c.uppercase() }) }
    r.calidadFoto?.let { calidad ->
        Dato(
            "Calidad de la foto",
            calidad.replaceFirstChar { it.uppercase() } + (r.motivoCalidad?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
        )
    }
    r.recomendacion?.takeIf { it.isNotBlank() }?.let { Dato("Recomendación", it) }
    val motivos = r.motivosRevision(conteoOperador)
    val revisar = motivos.isNotEmpty()
    Surface(
        color = if (revisar) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            if (revisar) "Conviene revisar: " + motivos.joinToString(", ") + "."
            else if ((r.diferenciaPorcentaje(conteoOperador) ?: 0.0) < 5.0) "Coincide con el registro del operador"
            else "Dentro del margen aceptado: la diferencia con el operador es menor a ${AnalisisGuardado.UMBRAL_DIFERENCIA.toInt()} %",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(12.dp)
        )
    }
    Text(
        buildString {
            append("Analizado")
            r.analizadoPor?.let { append(" por $it") }
            if (r.fecha > 0) append(" el ${r.fecha.comoFechaHora()}")
            r.modelo?.let { append(" con $it") }
            append(". Es una segunda opinión: no reemplaza el conteo del operador.")
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CifraIa(etiqueta: String, valor: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(Modifier.padding(vertical = 10.dp, horizontal = 12.dp)) {
            Text(valor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                titulo.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            contenido()
        }
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String) {
    Column {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Aviso(titulo: String, texto: String, esAlerta: Boolean) {
    val colores = MaterialTheme.colorScheme
    Surface(
        color = if (esAlerta) colores.errorContainer else colores.primaryContainer,
        contentColor = if (esAlerta) colores.onErrorContainer else colores.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titulo, style = MaterialTheme.typography.labelLarge)
            Text(texto, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private enum class AccionConfirmar { VALIDAR, DESCARTAR }

@Composable
private fun Acciones(estado: DetalleUiState, viewModel: DetalleViewModel) {
    var accionPendiente by rememberSaveable { mutableStateOf<AccionConfirmar?>(null) }

    when {
        estado.puedeRevisar -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Revisión", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = estado.comentario,
                onValueChange = viewModel::onComentarioChange,
                label = { Text("Comentario (obligatorio para observar o descartar)") },
                minLines = 3,
                isError = estado.errorComentario != null,
                supportingText = estado.errorComentario?.let { mensaje -> { Text(mensaje) } },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = viewModel::observar, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Observar")
                }
                Button(
                    onClick = { accionPendiente = AccionConfirmar.VALIDAR },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Validar")
                }
            }
            OutlinedButton(
                onClick = { if (viewModel.comentarioEsValido()) accionPendiente = AccionConfirmar.DESCARTAR },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Descartar muestra")
            }
        }
        estado.puedeCorregir -> {
            val correccion = estado.correccion
            if (correccion == null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "El supervisor pidió correcciones. Revisa su comentario y corrige los datos.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = viewModel::iniciarCorreccion, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Corregir datos")
                    }
                }
            } else {
                FormularioCorreccionUi(correccion, viewModel)
            }
        }
        estado.muestra?.estado == EstadoRevision.VALIDADO -> TextoCierre("Muestra validada: el registro está cerrado.")
        estado.muestra?.estado == EstadoRevision.DESCARTADO -> TextoCierre("Muestra descartada: el registro está cerrado.")
        estado.muestra?.estado == EstadoRevision.OBSERVADO -> TextoCierre("Esperando que el operador corrija la muestra.")
        else -> TextoCierre("Pendiente de revisión por el supervisor.")
    }

    accionPendiente?.let { accion ->
        val esValidar = accion == AccionConfirmar.VALIDAR
        AlertDialog(
            onDismissRequest = { accionPendiente = null },
            title = { Text(if (esValidar) "¿Validar muestra?" else "¿Descartar muestra?") },
            text = { Text("Esta acción cierra el registro y no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    if (esValidar) viewModel.validar() else viewModel.descartar()
                    accionPendiente = null
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { accionPendiente = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun TextoCierre(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun FormularioCorreccionUi(correccion: FormularioCorreccion, viewModel: DetalleViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Corregir datos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CampoCorreccion(correccion.conteo, viewModel::onConteoChange, "Conteo *", correccion.errorConteo, false, Modifier.weight(1f))
            CampoCorreccion(correccion.tramo, viewModel::onTramoChange, "Tramo (cm) *", correccion.errorTramo, false, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CampoCorreccion(correccion.calibre, viewModel::onCalibreChange, "Calibre (mm)", correccion.errorCalibre, true, Modifier.weight(1f))
            CampoCorreccion(correccion.peso, viewModel::onPesoChange, "Peso (g)", correccion.errorPeso, true, Modifier.weight(1f))
        }

        OutlinedTextField(
            value = correccion.observaciones,
            onValueChange = viewModel::onObservacionesChange,
            label = { Text("Observaciones") },
            minLines = 3,
            isError = correccion.errorObservaciones != null,
            supportingText = {
                Text(correccion.errorObservaciones ?: "${correccion.observaciones.length}/${DetalleViewModel.MAX_OBSERVACIONES}")
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        SelectorFoto(fotoUri = correccion.fotoUri, onFotoChange = viewModel::onFotoChange)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = viewModel::cancelarCorreccion, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Cancelar")
            }
            Button(onClick = viewModel::guardarCorreccion, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Guardar corrección")
            }
        }
    }
}

@Composable
private fun CampoCorreccion(
    valor: String,
    onCambio: (String) -> Unit,
    etiqueta: String,
    error: String?,
    decimal: Boolean,
    modifier: Modifier
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { mensaje -> { Text(mensaje) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    )
}