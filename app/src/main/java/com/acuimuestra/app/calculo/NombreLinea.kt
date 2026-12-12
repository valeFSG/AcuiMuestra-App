package com.acuimuestra.app.calculo

object NombreLinea {
    private val ultimoNumero = Regex("(\\d+)(?!.*\\d)")

    fun siguiente(nombre: String): String {
        val limpio = nombre.trim()
        val m = ultimoNumero.find(limpio) ?: return limpio
        val digitos = m.groupValues[1]
        val siguiente = (digitos.toBigInteger() + java.math.BigInteger.ONE).toString().padStart(digitos.length, '0')
        return limpio.replaceRange(m.range, siguiente)
    }
}

fun duracionTexto(segundos: Int?): String {
    if (segundos == null || segundos < 0) return "—"
    val min = segundos / 60
    val seg = segundos % 60
    return when {
        min == 0 -> "$seg s"
        seg == 0 -> "$min min"
        else -> "$min min $seg s"
    }
}
