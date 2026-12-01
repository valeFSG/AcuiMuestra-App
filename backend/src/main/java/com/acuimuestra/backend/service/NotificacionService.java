package com.acuimuestra.backend.service;

import com.acuimuestra.backend.model.Muestra;
import com.acuimuestra.backend.model.Rol;
import com.acuimuestra.backend.model.TokenPush;
import com.acuimuestra.backend.model.Usuario;
import com.acuimuestra.backend.repository.TokenPushRepository;
import com.acuimuestra.backend.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class NotificacionService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionService.class);

    private final TokenPushRepository tokens;
    private final UsuarioRepository usuarios;
    private final AccesoService acceso;
    private final EnviadorPush enviador;

    public NotificacionService(TokenPushRepository tokens, UsuarioRepository usuarios,
                               AccesoService acceso, EnviadorPush enviador) {
        this.tokens = tokens;
        this.usuarios = usuarios;
        this.acceso = acceso;
        this.enviador = enviador;
    }

    @Transactional
    public void registrarToken(String usuario, String token) {
        Usuario u = acceso.requerir(usuario);
        String limpio = token.strip();
        TokenPush registro = tokens.findById(limpio).orElseGet(() -> new TokenPush(limpio, u.getNombreUsuario()));
        registro.asignar(u.getNombreUsuario());
        tokens.save(registro);
    }

    public void muestraObservada(Muestra m) {
        avisar(List.of(m.getOperador()),
                "Muestra observada",
                "El supervisor observó la muestra " + codigo(m.getId()) + ". Revísala y corrígela.",
                m.getId());
    }

    public void muestraPorRevisar(Muestra m, boolean corregida) {
        try {
            List<String> supervisores = usuarios.findByRol(Rol.SUPERVISOR).stream()
                    .map(Usuario::getNombreUsuario)
                    .toList();
            avisar(supervisores,
                    corregida ? "Muestra corregida por revisar" : "Nueva muestra por revisar",
                    "Muestra " + codigo(m.getId()) + " de " + m.getCentro() + ", " + m.getLinea() + ".",
                    m.getId());
        } catch (RuntimeException e) {
            log.warn("No se pudo preparar la notificación: {}", e.getMessage());
        }
    }

    private void avisar(List<String> destinatarios, String titulo, String cuerpo, String muestraId) {
        try {
            List<String> destino = tokens.findByUsuarioIn(destinatarios).stream()
                    .map(TokenPush::getToken)
                    .toList();
            if (destino.isEmpty()) return;
            enviador.enviar(destino, Map.of("titulo", titulo, "cuerpo", cuerpo, "muestraId", muestraId));
        } catch (RuntimeException e) {
            log.warn("No se pudo enviar la notificación: {}", e.getMessage());
        }
    }

    static String codigo(String id) {
        String limpio = id == null ? "" : id.replace("-", "").toUpperCase();
        boolean esHex = limpio.length() >= 8 && limpio.substring(0, 8).chars()
                .allMatch(c -> Character.isDigit(c) || (c >= 'A' && c <= 'F'));
        return esHex ? limpio.substring(0, 4) + "-" + limpio.substring(4, 8) : String.valueOf(id).toUpperCase();
    }
}
