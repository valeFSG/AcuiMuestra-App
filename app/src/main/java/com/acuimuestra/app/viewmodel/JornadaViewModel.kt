package com.acuimuestra.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.acuimuestra.app.calculo.Jornada
import com.acuimuestra.app.calculo.ResumenJornada
import com.acuimuestra.app.data.model.MuestraDetalle
import com.acuimuestra.app.data.model.MuestraResumen
import com.acuimuestra.app.data.model.Rol
import com.acuimuestra.app.data.repository.FiltroMuestras
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.util.Calendar
import java.util.TimeZone

data class JornadaUiState(
    val dia: Long = 0L,
    val esHoy: Boolean = true,
    val muestras: List<MuestraResumen> = emptyList(),
    val resumen: ResumenJornada = Jornada.resumir(emptyList())
)

@OptIn(ExperimentalCoroutinesApi::class)
class JornadaViewModel(
    private val muestraRepository: MuestraRepository,
    usuarioRepository: UsuarioRepository,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val zona: TimeZone = TimeZone.getDefault()
) : ViewModel() {

    private val hoy = inicioDelDia(ahora(), zona)
    private val dia = MutableStateFlow(hoy)

    private val muestras = combine(dia, usuarioRepository.usuarioActual) { d, usuario ->
        FiltroMuestras(
            operadorId = usuario?.takeIf { it.rol == Rol.OPERADOR }?.id,
            desde = d,
            hasta = siguienteDia(d, zona) - 1
        )
    }.flatMapLatest { muestraRepository.resumen(it) }

    val estado: StateFlow<JornadaUiState> = combine(dia, muestras) { d, lista ->
        JornadaUiState(d, d == hoy, lista.sortedBy { it.fechaHora }, Jornada.resumir(lista))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JornadaUiState(dia = hoy))

    suspend fun detalles(): List<MuestraDetalle> =
        estado.value.muestras.mapNotNull { runCatching { muestraRepository.detalle(it.id).first() }.getOrNull() }

    fun diaAnterior() = dia.update { anteriorDia(it, zona) }

    fun diaSiguiente() = dia.update { if (it >= hoy) it else siguienteDia(it, zona) }

    companion object {
        fun inicioDelDia(millis: Long, zona: TimeZone): Long = Calendar.getInstance(zona).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun siguienteDia(inicio: Long, zona: TimeZone): Long =
            Calendar.getInstance(zona).apply { timeInMillis = inicio; add(Calendar.DAY_OF_MONTH, 1) }.timeInMillis

        fun anteriorDia(inicio: Long, zona: TimeZone): Long =
            Calendar.getInstance(zona).apply { timeInMillis = inicio; add(Calendar.DAY_OF_MONTH, -1) }.timeInMillis

        val Factory = viewModelFactory {
            initializer {
                val c = contenedor()
                JornadaViewModel(c.muestraRepository, c.usuarioRepository)
            }
        }
    }
}
