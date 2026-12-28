package com.acuimuestra.backend.service;

import com.acuimuestra.backend.dto.MuestraRequest;
import com.acuimuestra.backend.model.Muestra;
import com.acuimuestra.backend.model.Rol;
import com.acuimuestra.backend.model.Usuario;
import com.acuimuestra.backend.repository.FotoMuestraRepository;
import com.acuimuestra.backend.repository.MuestraRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MuestraCalibreTest {

    private MuestraService servicio() {
        MuestraRepository muestras = mock(MuestraRepository.class);
        AccesoService acceso = mock(AccesoService.class);
        when(acceso.requerir(eq("camila"), any(Rol[].class))).thenReturn(new Usuario("camila", "Camila", Rol.OPERADOR));
        when(muestras.findById(any())).thenReturn(Optional.empty());
        when(muestras.save(any(Muestra.class))).thenAnswer(i -> i.getArgument(0));
        return new MuestraService(muestras, mock(FotoMuestraRepository.class), acceso, mock(NotificacionService.class));
    }

    private static MuestraRequest pedido(Double min, Double max, Integer talla, Double totalKg, String medicion) {
        return new MuestraRequest("m-1", "Centro Norte", "Tren 1", "Línea 1", 20, 30, null, 52.4, 1000.0,
                1_000L, true, null, null, null, null, null, false, min, max, talla, totalKg, medicion, 75, 980.0, 3, 20, 240.5, 4.2, 55, "Valentina Santana", "Cuelga patrón", "CP-1", 8.0, 5200.0, "480;520", 300.0, 5, 3, 2, 120, 24.5);
    }

    @Test
    void guardaCalibreCompletoYEstimacion() {
        Muestra m = servicio().crear("camila", pedido(41.0, 63.5, 47, 2500.0, "0.1,0.1,0.2,0.2,52.0")).muestra();
        assertEquals(41.0, m.getCalibreMinMm());
        assertEquals(63.5, m.getCalibreMaxMm());
        assertEquals(3, m.getSueltos());
        assertEquals(20, m.getIndividuosPesados());
        assertEquals(240.5, m.getPesoIndividuosG());
        assertEquals(4.2, m.getCalibreDesvMm());
        assertEquals(55, m.getTallaCosechaMm());
        assertEquals("Valentina Santana", m.getNombreTrabajador());
        assertEquals("CP-1", m.getCuelgaPatron());
        assertEquals(5200.0, m.getPesoMallaG());
        assertEquals("480;520", m.getPesosSubmuestras());
        assertEquals(300.0, m.getMermaPesoG());
        assertEquals(2, m.getMermaOtros());
        assertEquals(120, m.getMedidos());
        assertEquals(24.5, m.getAnchoPromedioMm());
        assertEquals(47, m.getEnTallaPct());
        assertEquals(2500.0, m.getPesoTotalKg());
        assertEquals("0.1,0.1,0.2,0.2,52.0", m.getMedicionFoto());
        assertEquals(75, m.getDuracionSeg());
        assertEquals(980.0, m.getPesoEstimadoG());
    }

    @Test
    void sinMedicion_quedaVacio() {
        Muestra m = servicio().crear("camila", pedido(null, null, null, null, "  ")).muestra();
        assertNull(m.getEnTallaPct());
        assertNull(m.getMedicionFoto());
    }
}
