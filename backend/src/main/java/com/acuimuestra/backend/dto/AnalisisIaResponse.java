package com.acuimuestra.backend.dto;

public record AnalisisIaResponse(
        int conteoEstimado,
        boolean hayCholgas,
        String calidadFoto,
        String comentario,
        int conteoOperador,
        Double diferenciaPorcentaje,
        boolean requiereRevision,
        String modelo,
        int conteoChoritos,
        int conteoCholgas,
        double porcentajeCholga,
        String confianza,
        String motivoCalidad,
        String recomendacion,
        String analizadoPor,
        long fechaAnalisis,
        Integer conteoDetector) {}
