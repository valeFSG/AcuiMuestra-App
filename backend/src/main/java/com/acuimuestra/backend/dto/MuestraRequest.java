package com.acuimuestra.backend.dto;

import jakarta.validation.constraints.*;

public record MuestraRequest(
        @NotBlank(message = "El id es obligatorio") @Size(max = 36, message = "Máximo 36 caracteres") String id,
        @NotBlank(message = "El centro es obligatorio") String centro,
        @NotBlank(message = "El tren es obligatorio") String tren,
        @NotBlank(message = "La línea es obligatoria") String linea,
        @NotNull(message = "El tramo es obligatorio") @Min(value = 1, message = "Debe ser mayor a 0")
        @Max(value = 500, message = "Debe ser menor o igual a 500") Integer tramoCm,
        @NotNull(message = "El conteo es obligatorio") @Min(value = 1, message = "Debe ser mayor a 0")
        @Max(value = 100000, message = "Debe ser menor o igual a 100000") Integer conteo,
        @Size(max = 200, message = "Máximo 200 caracteres") String observaciones,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0")
        @DecimalMax(value = "150", message = "Debe ser menor o igual a 150 mm") Double calibrePromedioMm,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0")
        @DecimalMax(value = "100000", message = "Debe ser menor o igual a 100000 g") Double pesoGramos,
        @NotNull(message = "La fecha y hora es obligatoria") Long fechaHora,
        Boolean horaVerificada,
        @Size(max = 120) String fotoNombre,
        @Min(value = 1, message = "Debe ser mayor a 0") Integer conteoMarcado,
        @DecimalMin(value = "-90", message = "Latitud inválida") @DecimalMax(value = "90", message = "Latitud inválida") Double latitud,
        @DecimalMin(value = "-180", message = "Longitud inválida") @DecimalMax(value = "180", message = "Longitud inválida") Double longitud,
        @DecimalMin(value = "0", message = "Precisión inválida") Double precisionGpsM,
        Boolean urgente,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0")
        @DecimalMax(value = "150", message = "Debe ser menor o igual a 150 mm") Double calibreMinMm,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0")
        @DecimalMax(value = "150", message = "Debe ser menor o igual a 150 mm") Double calibreMaxMm,
        @Min(value = 0, message = "Debe estar entre 0 y 100") @Max(value = 100, message = "Debe estar entre 0 y 100") Integer enTallaPct,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0")
        @DecimalMax(value = "100000", message = "Debe ser menor o igual a 100000 kg") Double pesoTotalKg,
        @Size(max = 20000, message = "Medición demasiado larga") String medicionFoto,
        @Min(value = 0, message = "Duración inválida") Integer duracionSeg,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0")
        @DecimalMax(value = "100000", message = "Debe ser menor o igual a 100000 g") Double pesoEstimadoG,
        @Min(value = 0, message = "No puede ser negativo") Integer sueltos,
        @Min(value = 1, message = "Debe ser mayor a 0") @Max(value = 500, message = "Máximo 500") Integer individuosPesados,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0")
        @DecimalMax(value = "10000", message = "Debe ser menor o igual a 10000 g") Double pesoIndividuosG,
        @DecimalMin(value = "0", message = "Desviación inválida")
        @DecimalMax(value = "150", message = "Desviación inválida") Double calibreDesvMm,
        @Min(value = 10, message = "Talla inválida") @Max(value = 150, message = "Talla inválida") Integer tallaCosechaMm,
        @Size(max = 80, message = "Máximo 80 caracteres") String nombreTrabajador,
        @Size(max = 40, message = "Máximo 40 caracteres") String tipoMuestreo,
        @Size(max = 40, message = "Máximo 40 caracteres") String cuelgaPatron,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0") @DecimalMax(value = "100", message = "Máximo 100 m") Double largoCuelgaM,
        @DecimalMin(value = "0", inclusive = false, message = "Debe ser mayor a 0") @DecimalMax(value = "200000", message = "Máximo 200000 g") Double pesoMallaG,
        @Size(max = 2000, message = "Demasiadas submuestras") String pesosSubmuestras,
        @DecimalMin(value = "0", message = "No puede ser negativo") @DecimalMax(value = "200000", message = "Máximo 200000 g") Double mermaPesoG,
        @Min(value = 0, message = "No puede ser negativo") Integer mermaRotos,
        @Min(value = 0, message = "No puede ser negativo") Integer mermaVacios,
        @Min(value = 0, message = "No puede ser negativo") Integer mermaOtros,
        @Min(value = 0, message = "No puede ser negativo") Integer medidos,
        @DecimalMin(value = "0.0", message = "No puede ser negativo") @DecimalMax(value = "300.0", message = "Debe ser menor o igual a 300 mm") Double anchoPromedioMm
) {}
