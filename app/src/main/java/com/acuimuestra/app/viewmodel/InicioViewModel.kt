package com.acuimuestra.app.viewmodel

import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.data.model.Rol
import com.acuimuestra.app.data.repository.MuestraRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.acuimuestra.app.data.model.Usuario
import com.acuimuestra.app.data.repository.CondicionMarina
import com.acuimuestra.app.data.repository.MarinaRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EstadoMarina {
    data object Cargando : EstadoMarina
    data class Listo(val condicion: CondicionMarina) : EstadoMarina
    data object SinDatos : EstadoMarina
}

data class AvisoInicio(val titulo: String, val texto: String, val estado: EstadoRevision)

@OptIn(ExperimentalCoroutinesApi::class)
class InicioViewModel(
    private val usuarioRepository: UsuarioRepository,
    private val marinaRepository: MarinaRepository,
    private val muestraRepository: MuestraRepository? = null
) : ViewModel() {

    val usuario: StateFlow<Usuario?> = usuarioRepository.usuarioActual
    val trabajador: StateFlow<String?> = usuarioRepository.trabajador

    val aviso: StateFlow<AvisoInicio?> = usuario.flatMapLatest { actual ->
        val repositorio = muestraRepository
        when {
            actual == null || repositorio == null -> flowOf(null)
            actual.rol == Rol.OPERADOR ->
                repositorio.contarPorEstado(EstadoRevision.OBSERVADO, actual.id).map(::avisoOperador)
            actual.rol == Rol.SUPERVISOR -> combine(
                repositorio.contarPorEstado(EstadoRevision.PENDIENTE),
                repositorio.contarPorEstado(EstadoRevision.CORREGIDO),
                ::avisoSupervisor
            )
            else -> flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _marina = MutableStateFlow<EstadoMarina>(EstadoMarina.Cargando)
    val marina: StateFlow<EstadoMarina> = _marina.asStateFlow()

    init {
        cargarMarina()
    }

    fun cargarMarina() {
        _marina.value = EstadoMarina.Cargando
        viewModelScope.launch {
            _marina.value = marinaRepository.condicionesActuales().fold(
                onSuccess = { EstadoMarina.Listo(it) },
                onFailure = { EstadoMarina.SinDatos }
            )
        }
    }

    fun cerrarSesion() = usuarioRepository.cerrarSesion()

    companion object {
        fun avisoOperador(observadas: Int): AvisoInicio? = when (observadas) {
            0 -> null
            1 -> AvisoInicio(
                "1 muestra observada",
                "El supervisor pidió revisar una muestra tuya. Corrígela para que vuelva a revisión.",
                EstadoRevision.OBSERVADO
            )
            else -> AvisoInicio(
                "$observadas muestras observadas",
                "El supervisor pidió revisar $observadas muestras tuyas. Corrígelas para que vuelvan a revisión.",
                EstadoRevision.OBSERVADO
            )
        }

        fun avisoSupervisor(pendientes: Int, corregidas: Int): AvisoInicio? {
            val total = pendientes + corregidas
            if (total == 0) return null
            val partes = listOfNotNull(
                pendientes.takeIf { it > 0 }?.let { if (it == 1) "1 pendiente" else "$it pendientes" },
                corregidas.takeIf { it > 0 }?.let { if (it == 1) "1 corregida" else "$it corregidas" }
            )
            return AvisoInicio(
                if (total == 1) "1 muestra por revisar" else "$total muestras por revisar",
                partes.joinToString(" y ") + " " + (if (total == 1) "espera" else "esperan") + " tu revisión.",
                if (pendientes > 0) EstadoRevision.PENDIENTE else EstadoRevision.CORREGIDO
            )
        }

        val Factory = viewModelFactory {
            initializer {
                val contenedor = contenedor()
                InicioViewModel(contenedor.usuarioRepository, contenedor.marinaRepository, contenedor.muestraRepository)
            }
        }
    }
}