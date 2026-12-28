package com.acuimuestra.app.data.model

data class CuelgaPatronInfo(
    val codigo: String,
    val centro: String,
    val tren: String,
    val linea: String,
    val centroId: Long,
    val ultima: Long,
    val muestras: Int
)
