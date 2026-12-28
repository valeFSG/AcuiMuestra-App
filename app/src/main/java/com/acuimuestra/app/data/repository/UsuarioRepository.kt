package com.acuimuestra.app.data.repository

import com.acuimuestra.app.data.local.UsuarioDao
import com.acuimuestra.app.data.model.Usuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class UsuarioRepository(private val dao: UsuarioDao) {

    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual.asStateFlow()

    private val _trabajador = MutableStateFlow<String?>(null)
    val trabajador: StateFlow<String?> = _trabajador.asStateFlow()

    val nombreActual: String? get() = _trabajador.value ?: _usuarioActual.value?.nombreVisible

    suspend fun iniciarSesion(usuario: String, clave: String): Usuario? =
        dao.autenticar(usuario.trim(), clave).also { _usuarioActual.value = it }

    fun definirTrabajador(nombre: String) {
        _trabajador.value = limpiarNombre(nombre).ifBlank { null }
    }

    fun cerrarSesion() {
        _usuarioActual.value = null
        _trabajador.value = null
    }

    companion object {
        fun limpiarNombre(nombre: String): String =
            nombre.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                .joinToString(" ") { p -> p.lowercase().replaceFirstChar { it.titlecase() } }
    }
}