package com.acuimuestra.app.push

import android.util.Log
import com.acuimuestra.app.data.remote.AcuiMuestraApi
import com.acuimuestra.app.data.remote.ApiCliente
import com.acuimuestra.app.data.remote.TokenEnvio
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object RegistroPush {

    private const val TAG = "RegistroPush"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val api: AcuiMuestraApi by lazy { ApiCliente.crear() }

    fun registrar(usuario: String) {
        if (usuario.isBlank()) return
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token -> enviar(usuario, token) }
                .addOnFailureListener { Log.w(TAG, "No se pudo obtener el token de Firebase", it) }
        }.onFailure { Log.w(TAG, "Firebase no está disponible", it) }
    }

    fun enviar(usuario: String, token: String) {
        scope.launch {
            runCatching { api.registrarToken(usuario.trim(), TokenEnvio(token)) }
                .onFailure { Log.w(TAG, "No se pudo registrar el token en el servidor", it) }
        }
    }
}
