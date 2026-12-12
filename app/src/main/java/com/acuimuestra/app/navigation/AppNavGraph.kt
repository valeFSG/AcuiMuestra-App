package com.acuimuestra.app.navigation

import com.acuimuestra.app.data.model.EstadoRevision
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.acuimuestra.app.ui.screens.*
import com.acuimuestra.app.viewmodel.RegistroViewModel

@Composable
fun AppNavGraph() {
    val nav = rememberNavController()
    val volverAlInicio = { nav.popBackStack(Ruta.Inicio.ruta, inclusive = false) }

    NavHost(navController = nav, startDestination = Ruta.Login.ruta) {
        composable(Ruta.Login.ruta) {
            LoginScreen(onLoginExitoso = {
                nav.navigate(Ruta.Inicio.ruta) { popUpTo(Ruta.Login.ruta) { inclusive = true } }
            })
        }
        composable(Ruta.Inicio.ruta) {
            InicioScreen(
                onNuevaMuestra = { nav.navigate(Ruta.Registro.ruta) },
                onHistorial = { nav.navigate(Ruta.Historial.ruta) },
                onJornada = { nav.navigate(Ruta.Jornada.ruta) },
                onAviso = { estado -> nav.navigate(Ruta.Historial.conEstado(estado)) },
                onCerrarSesion = {
                    nav.navigate(Ruta.Login.ruta) { popUpTo(nav.graph.id) { inclusive = true } }
                }
            )
        }

        navigation(startDestination = Ruta.NuevaMuestra.ruta, route = Ruta.Registro.ruta) {
            composable(Ruta.NuevaMuestra.ruta) { entry ->
                NuevaMuestraScreen(
                    viewModel = entry.registroViewModel(nav),
                    onSiguiente = { nav.navigate(Ruta.Fotografia.ruta) },
                    onCancelar = { volverAlInicio() }
                )
            }
            composable(Ruta.Conteo.ruta) { entry ->
                ConteoScreen(
                    viewModel = entry.registroViewModel(nav),
                    onSiguiente = { nav.navigate(Ruta.Resumen.ruta) },
                    onVolver = { nav.popBackStack() },
                    onOtraFoto = { nav.popBackStack(Ruta.Fotografia.ruta, inclusive = false) }
                )
            }
            composable(Ruta.Fotografia.ruta) { entry ->
                FotografiaScreen(
                    viewModel = entry.registroViewModel(nav),
                    onSiguiente = { nav.navigate(Ruta.Conteo.ruta) },
                    onVolver = { nav.popBackStack() }
                )
            }
            composable(Ruta.Resumen.ruta) { entry ->
                ResumenScreen(
                    viewModel = entry.registroViewModel(nav),
                    onGuardado = { volverAlInicio() },
                    onVolver = { nav.popBackStack() },
                    onOtraMuestra = { nav.popBackStack(Ruta.Fotografia.ruta, inclusive = false) },
                    onSiguienteLinea = { nav.popBackStack(Ruta.NuevaMuestra.ruta, inclusive = false) },
                    onVerJornada = {
                        nav.navigate(Ruta.Jornada.ruta) { popUpTo(Ruta.Inicio.ruta) { inclusive = false } }
                    }
                )
            }
        }
        composable(
            Ruta.Historial.CON_ESTADO,
            arguments = listOf(navArgument("estado") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { entry ->
            HistorialScreen(
                estadoInicial = entry.arguments?.getString("estado")
                    ?.let { nombre -> EstadoRevision.entries.firstOrNull { it.name == nombre } },
                onVerDetalle = { id -> nav.navigate(Ruta.Detalle.crear(id)) },
                onVolver = { nav.popBackStack() },
                onExportar = { nav.navigate(Ruta.Exportar.ruta) },
                onDashboard = { nav.navigate(Ruta.Dashboard.ruta) }
            )
        }
        composable(Ruta.Jornada.ruta) {
            JornadaScreen(onVolver = { nav.popBackStack() })
        }
        composable(Ruta.Dashboard.ruta) {
            DashboardScreen(onVolver = { nav.popBackStack() })
        }
        composable(Ruta.Exportar.ruta) {
            ExportarScreen(onVolver = { nav.popBackStack() })
        }

        composable(
            route = Ruta.Detalle.ruta,
            arguments = listOf(navArgument("muestraId") { type = NavType.LongType })
        ) { entry ->
            DetalleScreen(
                muestraId = entry.arguments?.getLong("muestraId") ?: 0L,
                onVolver = { nav.popBackStack() }
            )
        }
    }
}

@Composable
private fun NavBackStackEntry.registroViewModel(nav: NavHostController): RegistroViewModel {
    val padre = remember(this) { nav.getBackStackEntry(Ruta.Registro.ruta) }
    return viewModel(viewModelStoreOwner = padre, factory = RegistroViewModel.Factory)
}