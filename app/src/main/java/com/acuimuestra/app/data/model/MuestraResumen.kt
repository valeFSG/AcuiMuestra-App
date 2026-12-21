package com.acuimuestra.app.data.model

data class MuestraResumen(
    val id: Long,
    val fechaHora: Long,
    val conteo: Int,
    val estado: EstadoRevision,
    val centroNombre: String,
    val trenNombre: String,
    val lineaNombre: String,
    val operadorNombre: String,
    val sincronizada: Boolean,
    val tramoCm: Int = 0,
    val observaciones: String = "",
    val uuid: String = "",
    val analisisIa: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val calibrePromedioMm: Double? = null,
    val enTallaPct: Int? = null,
    val pesoGramos: Double? = null,
    val pesoTotalKg: Double? = null,
    val duracionSeg: Int? = null,
    val pesoEstimadoG: Double? = null,
    val sueltos: Int? = null,
    val individuosPesados: Int? = null,
    val pesoIndividuosG: Double? = null,
    val calibreDesvMm: Double? = null
)