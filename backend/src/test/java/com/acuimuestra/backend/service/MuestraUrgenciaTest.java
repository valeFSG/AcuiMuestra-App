package com.acuimuestra.backend.service;

import com.acuimuestra.backend.dto.MuestraRequest;
import com.acuimuestra.backend.model.EstadoRevision;
import com.acuimuestra.backend.model.Muestra;
import com.acuimuestra.backend.model.Rol;
import com.acuimuestra.backend.model.Usuario;
import com.acuimuestra.backend.repository.FotoMuestraRepository;
import com.acuimuestra.backend.repository.MuestraRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MuestraUrgenciaTest {

    private MuestraRepository muestras;
    private NotificacionService notificaciones;
    private MuestraService servicio;

    @BeforeEach
    void preparar() {
        muestras = mock(MuestraRepository.class);
        notificaciones = mock(NotificacionService.class);
        AccesoService acceso = mock(AccesoService.class);
        when(acceso.requerir(eq("camila"), any(Rol[].class))).thenReturn(new Usuario("camila", "Camila", Rol.OPERADOR));
        when(muestras.findById(any())).thenReturn(Optional.empty());
        when(muestras.save(any(Muestra.class))).thenAnswer(i -> i.getArgument(0));
        servicio = new MuestraService(muestras, mock(FotoMuestraRepository.class), acceso, notificaciones);
    }

    private static MuestraRequest pedido(Boolean urgente) {
        return new MuestraRequest("m-1", "Centro Norte", "Tren 1", "Línea 1", 20, 30, null, null, null,
                1_000L, true, null, null, null, null, null, urgente, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test
    void muestraUrgente_notificaAlSupervisor() {
        var creacion = servicio.crear("camila", pedido(true));
        assertTrue(creacion.muestra().isUrgente());
        verify(notificaciones).muestraPorRevisar(creacion.muestra(), false);
    }

    @Test
    void muestraNormalOSinDato_noNotifica() {
        assertFalse(servicio.crear("camila", pedido(false)).muestra().isUrgente());
        assertFalse(servicio.crear("camila", pedido(null)).muestra().isUrgente());
        verify(notificaciones, never()).muestraPorRevisar(any(), anyBoolean());
    }

    @Test
    void correccion_notificaSoloSiEsUrgente() {
        Muestra observada = new Muestra("m-1");
        observada.setEstado(EstadoRevision.OBSERVADO);
        when(muestras.findById("m-1")).thenReturn(Optional.of(observada));

        servicio.corregir("camila", "m-1", pedido(false));
        verify(notificaciones, never()).muestraPorRevisar(any(), anyBoolean());

        observada.setEstado(EstadoRevision.OBSERVADO);
        servicio.corregir("camila", "m-1", pedido(true));
        verify(notificaciones).muestraPorRevisar(observada, true);
    }
}
