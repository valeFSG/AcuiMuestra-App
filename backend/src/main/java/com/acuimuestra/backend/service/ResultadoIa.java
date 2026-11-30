package com.acuimuestra.backend.service;

public record ResultadoIa(
        int conteoChoritos,
        int conteoCholgas,
        String confianza,
        String calidadFoto,
        String motivoCalidad,
        String recomendacion,
        String comentario,
        String modelo) {

    public int conteoEstimado() {
        return conteoChoritos;
    }

    public boolean hayCholgas() {
        return conteoCholgas > 0;
    }

    public double porcentajeCholga() {
        int total = conteoChoritos + conteoCholgas;
        return total == 0 ? 0.0 : Math.round(conteoCholgas * 1000.0 / total) / 10.0;
    }

    ResultadoIa conModelo(String modelo) {
        return new ResultadoIa(conteoChoritos, conteoCholgas, confianza, calidadFoto, motivoCalidad, recomendacion, comentario, modelo);
    }
}
