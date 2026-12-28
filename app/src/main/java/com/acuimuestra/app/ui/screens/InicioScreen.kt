package com.acuimuestra.app.ui.screens

import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.viewmodel.AvisoInicio
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.graphics.vector.ImageVector
import com.acuimuestra.app.ui.components.BotonTema
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Water
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.acuimuestra.app.R
import com.acuimuestra.app.data.model.Rol
import com.acuimuestra.app.data.repository.MarinaRepository
import com.acuimuestra.app.ui.theme.AzulPrincipal
import com.acuimuestra.app.ui.theme.AzulProfundo
import com.acuimuestra.app.ui.theme.VerdeOscuro
import com.acuimuestra.app.ui.theme.VerdeSecundario
import com.acuimuestra.app.viewmodel.EstadoMarina
import com.acuimuestra.app.viewmodel.InicioViewModel
import java.util.Locale

@Composable
fun InicioScreen(
    onNuevaMuestra: () -> Unit,
    onHistorial: () -> Unit,
    onJornada: () -> Unit = {},
    onCerrarSesion: () -> Unit,
    onAviso: (EstadoRevision) -> Unit = { onHistorial() },
    viewModel: InicioViewModel = viewModel(factory = InicioViewModel.Factory)
) {
    val usuario by viewModel.usuario.collectAsStateWithLifecycle()
    val trabajador by viewModel.trabajador.collectAsStateWithLifecycle()
    val marina by viewModel.marina.collectAsStateWithLifecycle()
    val aviso by viewModel.aviso.collectAsStateWithLifecycle()

    LaunchedEffect(usuario) {
        if (usuario == null) onCerrarSesion()
    }

    val actual = usuario ?: return

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(Brush.verticalGradient(listOf(AzulProfundo, AzulPrincipal)))
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "AcuiMuestra",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f)
                    )
                    BotonTema()
                    TextButton(onClick = viewModel::cerrarSesion) {
                        Text("Cerrar sesión", color = Color.White)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text("Hola,", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.8f))
                Text(
                    trabajador ?: actual.nombreVisible,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(12.dp))
                Surface(color = Color.White.copy(alpha = 0.18f), shape = CircleShape) {
                    Text(
                        when (actual.rol) {
                            Rol.SUPERVISOR -> "Supervisor técnico"
                            Rol.ANALISTA -> "Analista de datos"
                            Rol.OPERADOR -> "Operador de muestreo"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Column(
            Modifier.padding(24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            aviso?.let { TarjetaAviso(it, esObservacion = actual.rol == Rol.OPERADOR, onClick = { onAviso(it.estado) }) }

            TarjetaMarina(marina, onReintentar = viewModel::cargarMarina)

            Text("¿Qué quieres hacer hoy?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            when (actual.rol) {
                Rol.SUPERVISOR -> CardAccion(
                    titulo = "Revisar muestras",
                    descripcion = "Valida, observa o descarta los registros",
                    icono = Icons.Outlined.Check,
                    colores = listOf(VerdeOscuro, VerdeSecundario),
                    onClick = onHistorial,
                    imagen = R.drawable.inicio_revisar
                )
                Rol.ANALISTA -> CardAccion(
                    titulo = "Consultar muestras",
                    descripcion = "Revisa el historial, el panel y exporta reportes",
                    icono = Icons.AutoMirrored.Outlined.List,
                    colores = listOf(VerdeOscuro, VerdeSecundario),
                    onClick = onHistorial,
                    imagen = R.drawable.inicio_historial
                )
                Rol.OPERADOR -> {
                    CardAccion(
                        titulo = "Nueva muestra",
                        descripcion = "Registra una muestra de chorito en terreno",
                        icono = Icons.Outlined.Add,
                        colores = listOf(AzulProfundo, AzulPrincipal),
                        onClick = onNuevaMuestra,
                        imagen = R.drawable.inicio_nueva_muestra
                    )
                    CardAccion(
                        titulo = "Historial",
                        descripcion = "Consulta y filtra las muestras registradas",
                        icono = Icons.AutoMirrored.Outlined.List,
                        colores = listOf(VerdeOscuro, VerdeSecundario),
                        onClick = onHistorial,
                        imagen = R.drawable.inicio_historial
                    )
                }
            }
            OutlinedButton(
                onClick = onJornada,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text("Jornada de hoy: resumen y PDF del día", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CardAccion(
    titulo: String,
    descripcion: String,
    icono: ImageVector,
    colores: List<Color>,
    onClick: () -> Unit,
    @DrawableRes imagen: Int? = null
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(170.dp)
            .shadow(10.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(colores))
            .clickable(onClick = onClick)
    ) {
        if (imagen != null) {
            Image(
                painter = painterResource(imagen),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icono, contentDescription = null, tint = Color.White)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
            Text(descripcion, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        }
    }
}

@Composable
private fun TarjetaMarina(estado: EstadoMarina, onReintentar: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Water, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Condiciones del mar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                    Text(
                        "Referencial",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            when (estado) {
                EstadoMarina.Cargando -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Consultando pronóstico…", style = MaterialTheme.typography.bodyMedium)
                }
                is EstadoMarina.Listo -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DatoMarino("Oleaje", estado.condicion.alturaOlaM.formatear("m"), Modifier.weight(1f))
                    DatoMarino("Temp. del mar", estado.condicion.temperaturaMarC.formatear("°C"), Modifier.weight(1f))
                }
                EstadoMarina.SinDatos -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "No se pudo obtener el pronóstico. Revisa la conexión.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onReintentar) { Text("Reintentar") }
                }
            }

            Text(
                "Pronóstico de Open-Meteo para el ${MarinaRepository.NOMBRE_REFERENCIA}. " +
                        "Es un dato referencial, no una medición del centro de cultivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DatoMarino(etiqueta: String, valor: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(etiqueta, style = MaterialTheme.typography.labelMedium)
            Text(valor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

private fun Double?.formatear(unidad: String): String =
    this?.let { String.format(Locale.forLanguageTag("es-CL"), "%.1f %s", it, unidad) } ?: "—"

@Composable
private fun TarjetaAviso(aviso: AvisoInicio, esObservacion: Boolean, onClick: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = if (esObservacion) colores.errorContainer else colores.tertiaryContainer,
        contentColor = if (esObservacion) colores.onErrorContainer else colores.onTertiaryContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = LocalContentColor.current.copy(alpha = 0.12f),
                contentColor = LocalContentColor.current,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (esObservacion) Icons.Outlined.ReportProblem else Icons.Outlined.NotificationsActive,
                        contentDescription = null
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(aviso.titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(aviso.texto, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Ver muestras")
        }
    }
}
