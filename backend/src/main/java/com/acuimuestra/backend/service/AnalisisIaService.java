package com.acuimuestra.backend.service;

import com.acuimuestra.backend.dto.AnalisisIaResponse;
import com.acuimuestra.backend.model.FotoMuestra;
import com.acuimuestra.backend.model.Muestra;
import com.acuimuestra.backend.model.Rol;
import com.acuimuestra.backend.repository.FotoMuestraRepository;
import com.acuimuestra.backend.repository.MuestraRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AnalisisIaService {

    public static final double UMBRAL_DIFERENCIA = 20.0;
    public static final double UMBRAL_CHOLGA = 10.0;

    private final MuestraRepository muestras;
    private final FotoMuestraRepository fotos;
    private final AccesoService acceso;
    private final AnalizadorIa analizador;
    private final DetectorChoritos detectorChoritos;

    public AnalisisIaService(MuestraRepository muestras, FotoMuestraRepository fotos,
                             AccesoService acceso, AnalizadorIa analizador, DetectorChoritos detectorChoritos) {
        this.muestras = muestras;
        this.fotos = fotos;
        this.acceso = acceso;
        this.analizador = analizador;
        this.detectorChoritos = detectorChoritos;
    }

    public AnalisisIaResponse analizar(String usuario, String id) {
        acceso.requerir(usuario, Rol.SUPERVISOR, Rol.ANALISTA);
        Muestra muestra = muestras.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No existe la muestra " + id));
        byte[] foto = fotos.findById(id)
                .map(FotoMuestra::getDatos)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "La muestra " + id + " no tiene foto en el servidor"));
        if (!analizador.configurado()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "El análisis con IA no está configurado en el servidor (GEMINI_API_KEY)");
        }
        Integer detector = detectorChoritos.contar(foto);
        ResultadoIa resultado = analizador.analizar(foto);
        String modelo = resultado.modelo() != null ? resultado.modelo() : analizador.modelo();
        long ahora = System.currentTimeMillis();
        muestra.registrarAnalisisIa(resultado.conteoChoritos(), resultado.conteoCholgas(), resultado.porcentajeCholga(),
                resultado.confianza(), resultado.calidadFoto(), recortar(resultado.motivoCalidad()),
                recortar(resultado.recomendacion()), modelo, usuario, ahora, detector);
        muestras.save(muestra);
        return armar(resultado, muestra.getConteo(), modelo, usuario, ahora, detector);
    }

    private static String recortar(String texto) {
        return texto == null || texto.length() <= 300 ? texto : texto.substring(0, 297) + "...";
    }

    static AnalisisIaResponse armar(ResultadoIa ia, int conteoOperador, String modelo, String usuario, long fecha,
                                    Integer detector) {
        Double diferencia = conteoOperador > 0
                ? Math.round(Math.abs(ia.conteoEstimado() - conteoOperador) * 1000.0 / conteoOperador) / 10.0
                : null;
        boolean revisar = (diferencia != null && diferencia > UMBRAL_DIFERENCIA)
                || ia.porcentajeCholga() >= UMBRAL_CHOLGA
                || "mala".equals(ia.calidadFoto())
                || "baja".equals(ia.confianza());
        return new AnalisisIaResponse(ia.conteoEstimado(), ia.hayCholgas(), ia.calidadFoto(), ia.comentario(),
                conteoOperador, diferencia, revisar, modelo,
                ia.conteoChoritos(), ia.conteoCholgas(), ia.porcentajeCholga(), ia.confianza(),
                ia.motivoCalidad(), ia.recomendacion(), usuario, fecha, detector);
    }
}
