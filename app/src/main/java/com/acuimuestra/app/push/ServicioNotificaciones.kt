package com.acuimuestra.app.push

import com.acuimuestra.app.AcuiMuestraApp
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ServicioNotificaciones : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        val usuario = (application as? AcuiMuestraApp)?.contenedor?.usuarioRepository?.usuarioActual?.value?.usuario
        if (usuario != null) RegistroPush.enviar(usuario, token)
    }

    override fun onMessageReceived(mensaje: RemoteMessage) {
        val titulo = mensaje.data["titulo"] ?: mensaje.notification?.title ?: return
        val cuerpo = mensaje.data["cuerpo"] ?: mensaje.notification?.body.orEmpty()
        Notificaciones.mostrar(this, titulo, cuerpo, mensaje.data["muestraId"])
    }
}
