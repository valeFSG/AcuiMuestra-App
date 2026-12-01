package com.acuimuestra.backend.service;

import org.springframework.http.HttpStatus;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class RespuestaIa {

    static final String INSTRUCCION = """
            Eres un asistente de control de calidad para muestras de chorito tomadas de líneas de cultivo \
            en el sur de Chile. Tu tarea es contar y diferenciar CHORITOS (Mytilus chilensis) de CHOLGAS (Aulacomya atra).

            Cómo diferenciarlos:
            - Chorito: concha lisa y brillante, SIN costillas; solo líneas de crecimiento finas y concéntricas. \
            Color negro azulado a café oscuro, a veces con zonas violáceas. Forma alargada, en punta hacia el umbo, \
            con el borde ventral casi recto.
            - Cholga: concha con costillas o estrías RADIALES gruesas que van del umbo al borde; superficie áspera y opaca. \
            Color negro mate o café violáceo. Forma más ancha, triangular y robusta, con el umbo más curvo.
            - Si una concha está cubierta de barro o epibiontes, se ve de canto o no se puede distinguir, \
            NO la cuentes como cholga: cuéntala como chorito y baja la confianza.
            - Cuenta solo individuos completos o claramente visibles; ignora conchas rotas vacías, algas, cuerda y fondo.

            Cómo contar sin saltarte ninguno:
            - Recorre la imagen de forma sistemática, fila por fila de arriba hacia abajo y, dentro de cada fila,             de izquierda a derecha.
            - Anota cuántos individuos hay en cada fila. El total debe ser la suma de esas filas.
            - Incluye los que están en los bordes o parcialmente tapados si se ve más de la mitad de la concha.
            - No estimes ni redondees: si hay muchos individuos, igual cuéntalos uno por uno.

            Responde SOLO con un objeto JSON con estas claves, en este orden:
            "conteoPorFila": lista de enteros con los individuos (choritos y cholgas) de cada fila, de arriba hacia abajo,
            "conteoChoritos": número entero de choritos visibles (0 si no hay),
            "conteoCholgas": número entero de cholgas visibles (0 si no hay),
            "confianza": "alta", "media" o "baja", según qué tan seguro estás del conteo y de la diferenciación,
            "calidadFoto": "buena", "regular" o "mala", según si la nitidez y la luz permiten contar,
            "motivoCalidad": frase corta que explique la calidad (luz, nitidez, encuadre, individuos superpuestos),
            "recomendacion": frase corta con la acción sugerida al supervisor (por ejemplo validar, repetir la foto o revisar las cholgas),
            "comentario": una frase corta en español que describa la muestra.
            """;

    private static final Pattern CHORITOS = Pattern.compile("\"conteoChoritos\"\\s*:\\s*(\\d{1,6})");
    private static final Pattern CONTEO_ANTIGUO = Pattern.compile("\"conteoEstimado\"\\s*:\\s*(\\d{1,6})");
    private static final Pattern POR_FILA = Pattern.compile("\"conteoPorFila\"\\s*:\\s*\\[([\\d,\\s]*)\\]");
    private static final Pattern CHOLGAS = Pattern.compile("\"conteoCholgas\"\\s*:\\s*(\\d{1,6})");
    private static final Pattern HAY_CHOLGAS = Pattern.compile("\"hayCholgas\"\\s*:\\s*(true|false)");
    private static final Pattern CONFIANZA = Pattern.compile("\"confianza\"\\s*:\\s*\"(alta|media|baja)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern CALIDAD = Pattern.compile("\"calidadFoto\"\\s*:\\s*\"(buena|regular|mala)\"", Pattern.CASE_INSENSITIVE);

    private RespuestaIa() {}

    static ResultadoIa interpretar(String texto) {
        String json = ultimoJson(texto == null ? "" : texto);
        Integer choritos = entero(CHORITOS, json);
        if (choritos == null) choritos = entero(CONTEO_ANTIGUO, json);
        if (choritos == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "La IA no devolvió un conteo.");
        }
        Integer cholgas = entero(CHOLGAS, json);
        if (cholgas == null) {
            Matcher hay = HAY_CHOLGAS.matcher(json);
            cholgas = hay.find() && Boolean.parseBoolean(hay.group(1)) ? 1 : 0;
        }
        int filas = sumaFilas(json);
        if (filas > choritos + cholgas) {
            choritos = filas - cholgas;
        }
        return new ResultadoIa(
                choritos,
                cholgas,
                opcion(CONFIANZA, json, "media"),
                opcion(CALIDAD, json, "regular"),
                textoDe("motivoCalidad", json),
                textoDe("recomendacion", json),
                textoDe("comentario", json),
                null);
    }

    private static int sumaFilas(String json) {
        Matcher m = POR_FILA.matcher(json);
        if (!m.find()) return 0;
        int total = 0;
        for (String parte : m.group(1).split(",")) {
            String limpio = parte.strip();
            if (!limpio.isEmpty() && limpio.length() <= 6) total += Integer.parseInt(limpio);
        }
        return total;
    }

    private static Integer entero(Pattern patron, String json) {
        Matcher m = patron.matcher(json);
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }

    private static String opcion(Pattern patron, String json, String porDefecto) {
        Matcher m = patron.matcher(json);
        return m.find() ? m.group(1).toLowerCase(Locale.ROOT) : porDefecto;
    }

    private static String textoDe(String clave, String json) {
        Matcher m = Pattern.compile("\"" + clave + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        return m.find() ? m.group(1).replace("\\\"", "\"").replace("\\n", " ").strip() : "";
    }

    private static String ultimoJson(String texto) {
        int clave = Math.max(texto.lastIndexOf("\"conteoPorFila\""),
                Math.max(texto.lastIndexOf("\"conteoChoritos\""), texto.lastIndexOf("\"conteoEstimado\"")));
        if (clave < 0) return texto;
        int inicio = texto.lastIndexOf('{', clave);
        return inicio < 0 ? texto.substring(clave) : texto.substring(inicio);
    }
}
