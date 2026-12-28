package com.acuimuestra.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.acuimuestra.app.data.repository.MemoriaTrabajador
import com.acuimuestra.app.data.repository.UsuarioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val usuario: String = "",
    val clave: String = "",
    val trabajador: String = "",
    val cargando: Boolean = false,
    val error: String? = null,
    val ingresoExitoso: Boolean = false
)

class LoginViewModel(
    private val usuarioRepository: UsuarioRepository,
    private val memoria: MemoriaTrabajador? = null
) : ViewModel() {

    private val _estado = MutableStateFlow(LoginUiState())
    val estado: StateFlow<LoginUiState> = _estado.asStateFlow()

    init {
        memoria?.let { m ->
            viewModelScope.launch {
                val ultimo = runCatching { m.ultimoTrabajador() }.getOrNull().orEmpty()
                _estado.update { if (it.trabajador.isBlank()) it.copy(trabajador = ultimo) else it }
            }
        }
    }

    fun onTrabajadorChange(valor: String) = _estado.update { it.copy(trabajador = valor, error = null) }

    fun onUsuarioChange(valor: String) = _estado.update { it.copy(usuario = valor, error = null) }

    fun onClaveChange(valor: String) = _estado.update { it.copy(clave = valor, error = null) }

    fun ingresar() {
        val actual = _estado.value
        if (actual.usuario.isBlank() || actual.clave.isBlank()) {
            _estado.update { it.copy(error = "Ingresa usuario y contraseña") }
            return
        }
        val nombre = UsuarioRepository.limpiarNombre(actual.trabajador)
        if (nombre.length < MIN_NOMBRE || nombre.none { it.isLetter() }) {
            _estado.update { it.copy(error = "Escribe tu nombre en \"¿Quién trabaja hoy?\"") }
            return
        }
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }
            val usuario = usuarioRepository.iniciarSesion(actual.usuario, actual.clave)
            _estado.update {
                if (usuario != null) it.copy(cargando = false, ingresoExitoso = true, trabajador = nombre)
                else it.copy(cargando = false, error = "Usuario o contraseña incorrectos")
            }
            if (usuario != null) {
                usuarioRepository.definirTrabajador(nombre)
                memoria?.let { m -> runCatching { m.recordarTrabajador(nombre) } }
            }
        }
    }

    fun navegacionRealizada() = _estado.update { it.copy(ingresoExitoso = false) }

    companion object {
        const val MIN_NOMBRE = 3
        val Factory = viewModelFactory {
            initializer { LoginViewModel(contenedor().usuarioRepository, contenedor().preferenciasRepository) }
        }
    }
}