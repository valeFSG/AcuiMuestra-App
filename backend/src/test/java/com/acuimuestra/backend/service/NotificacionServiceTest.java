package com.acuimuestra.backend.service;

import com.acuimuestra.backend.model.Muestra;
import com.acuimuestra.backend.model.Rol;
import com.acuimuestra.backend.model.TokenPush;
import com.acuimuestra.backend.model.Usuario;
import com.acuimuestra.backend.repository.TokenPushRepository;
import com.acuimuestra.backend.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.*;

class NotificacionServiceTest {

    private TokenPushRepository tokens;
    private UsuarioRepository usuarios;
    private AccesoService acceso;
    private EnviadorPush enviador;
    private NotificacionService servicio;

    @BeforeEach
    void preparar() {
        tokens = mock(TokenPushRepository.class);
        usuarios = mock(UsuarioRepository.class);
        acceso = mock(AccesoService.class);
        enviador = mock(EnviadorPush.class);
        servicio = new NotificacionService(tokens, usuarios, acceso, enviador);
    }

    private Muestra muestra() {
        Muestra m = new Muestra("a1b2c3d4-0000-0000-0000-000000000000");
        m.setOperador("operador");
        m.setCentro("Centro Chauquear");
        m.setLinea("Línea 3");
        return m;
    }

    @Test
    void observada_avisaSoloAlOperadorDueno() {
        when(tokens.findByUsuarioIn(List.of("operador"))).thenReturn(List.of(new TokenPush("tok-op", "operador")));

        servicio.muestraObservada(muestra());

        verify(enviador).enviar(eq(List.of("tok-op")), argThat((Map<String, String> d) ->
                d.get("titulo").equals("Muestra observada") && d.get("cuerpo").contains("A1B2-C3D4")));
    }

    @Test
    void porRevisar_avisaATodosLosSupervisores() {
        when(usuarios.findByRol(Rol.SUPERVISOR)).thenReturn(List.of(new Usuario("supervisor", "Andrea Soto", Rol.SUPERVISOR)));
        when(tokens.findByUsuarioIn(List.of("supervisor"))).thenReturn(List.of(new TokenPush("tok-sup", "supervisor")));

        servicio.muestraPorRevisar(muestra(), false);

        verify(enviador).enviar(eq(List.of("tok-sup")), argThat((Map<String, String> d) ->
                d.get("titulo").equals("Muestra urgente por revisar")));
    }

    @Test
    void sinTokens_noEnvia() {
        when(tokens.findByUsuarioIn(anyList())).thenReturn(List.of());

        servicio.muestraObservada(muestra());

        verify(enviador, never()).enviar(anyList(), anyMap());
    }

    @Test
    void siFirebaseFalla_noRompeLaPeticion() {
        when(tokens.findByUsuarioIn(anyList())).thenReturn(List.of(new TokenPush("tok-op", "operador")));
        doThrow(new IllegalStateException("Firebase caído")).when(enviador).enviar(anyList(), anyMap());

        assertDoesNotThrow(() -> servicio.muestraObservada(muestra()));
    }

    @Test
    void registrarToken_asociaElTokenAlUsuario() {
        when(acceso.requerir("supervisor")).thenReturn(new Usuario("supervisor", "Andrea Soto", Rol.SUPERVISOR));
        when(tokens.findById("tok-1")).thenReturn(Optional.of(new TokenPush("tok-1", "operador")));

        servicio.registrarToken("supervisor", " tok-1 ");

        verify(tokens).save(argThat(t -> t.getToken().equals("tok-1") && t.getUsuario().equals("supervisor")));
    }

    @Test
    void codigo_tomaLosPrimerosOchoHex() {
        assertEquals("A1B2-C3D4", NotificacionService.codigo("a1b2c3d4-0000-0000-0000-000000000000"));
        assertEquals("XYZ", NotificacionService.codigo("xyz"));
    }
}
