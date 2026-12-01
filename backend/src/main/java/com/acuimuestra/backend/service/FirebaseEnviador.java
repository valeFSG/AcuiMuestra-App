package com.acuimuestra.backend.service;

import com.acuimuestra.backend.repository.TokenPushRepository;
import com.google.api.core.ApiFutureCallback;
import com.google.api.core.ApiFutures;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.common.util.concurrent.MoreExecutors;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Component
public class FirebaseEnviador implements EnviadorPush {

    private static final Logger log = LoggerFactory.getLogger(FirebaseEnviador.class);
    private static final String NOMBRE_APP = "acuimuestra";

    private final FirebaseMessaging mensajeria;
    private final TokenPushRepository tokens;

    public FirebaseEnviador(@Value("${acuimuestra.firebase.credenciales:}") String credenciales,
                            TokenPushRepository tokens) {
        this.tokens = tokens;
        this.mensajeria = iniciar(credenciales);
    }

    static FirebaseMessaging iniciar(String credenciales) {
        String valor = credenciales == null ? "" : credenciales.strip();
        if (valor.isEmpty()) {
            log.info("Notificaciones push desactivadas: falta FIREBASE_CREDENTIALS");
            return null;
        }
        try {
            byte[] json = valor.startsWith("{")
                    ? valor.getBytes(StandardCharsets.UTF_8)
                    : Base64.getDecoder().decode(valor);
            FirebaseOptions opciones = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(new ByteArrayInputStream(json)))
                    .build();
            FirebaseApp app = FirebaseApp.getApps().stream()
                    .filter(a -> a.getName().equals(NOMBRE_APP))
                    .findFirst()
                    .orElseGet(() -> FirebaseApp.initializeApp(opciones, NOMBRE_APP));
            log.info("Notificaciones push activas");
            return FirebaseMessaging.getInstance(app);
        } catch (Exception e) {
            log.warn("No se pudo iniciar Firebase, las notificaciones quedan desactivadas: {}", e.getMessage());
            return null;
        }
    }

    public boolean activo() {
        return mensajeria != null;
    }

    @Override
    public void enviar(List<String> destino, Map<String, String> datos) {
        if (mensajeria == null || destino.isEmpty()) return;
        MulticastMessage mensaje = MulticastMessage.builder()
                .addAllTokens(destino)
                .putAllData(datos)
                .setAndroidConfig(AndroidConfig.builder().setPriority(AndroidConfig.Priority.HIGH).build())
                .build();
        ApiFutures.addCallback(mensajeria.sendEachForMulticastAsync(mensaje), new ApiFutureCallback<>() {
            @Override
            public void onSuccess(BatchResponse respuesta) {
                limpiarInvalidos(destino, respuesta);
            }

            @Override
            public void onFailure(Throwable error) {
                log.warn("No se pudo enviar la notificación push: {}", error.getMessage());
            }
        }, MoreExecutors.directExecutor());
    }

    private void limpiarInvalidos(List<String> destino, BatchResponse respuesta) {
        List<String> invalidos = new ArrayList<>();
        List<SendResponse> respuestas = respuesta.getResponses();
        for (int i = 0; i < respuestas.size(); i++) {
            SendResponse r = respuestas.get(i);
            if (r.isSuccessful()) continue;
            FirebaseMessagingException e = r.getException();
            if (e != null && e.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED) {
                invalidos.add(destino.get(i));
            } else {
                log.warn("Notificación push no entregada: {}", e == null ? "sin detalle" : e.getMessage());
            }
        }
        if (!invalidos.isEmpty()) {
            try {
                tokens.deleteAllById(invalidos);
            } catch (RuntimeException ex) {
                log.warn("No se pudieron borrar tokens inválidos: {}", ex.getMessage());
            }
        }
    }
}
