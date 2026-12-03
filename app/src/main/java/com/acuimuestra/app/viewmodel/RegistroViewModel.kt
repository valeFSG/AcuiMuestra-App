package com.acuimuestra.app.viewmodel

import com.acuimuestra.app.data.local.PosicionGps
import com.acuimuestra.app.data.local.ProveedorGps
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Linea
import com.acuimuestra.app.data.model.Muestra
import com.acuimuestra.app.data.model.Tren
import com.acuimuestra.app.data.model.Ubicacion
import com.acuimuestra.app.data.remote.RelojRed
import com.acuimuestra.app.data.repository.CatalogoRepository
import com.acuimuestra.app.data.repository.MemoriaUbicacion
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.vision.Calibre
import com.acuimuestra.app.vision.DetectorChoritosLocal
import com.acuimuestra.app.vision.FotoAnalizada
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class Marca(val x: Float, val y: Float)

enum class EstadoGps { INACTIVO, BUSCANDO, LISTO, SIN_SENAL, SIN_PERMISO }

enum class CampoRegistro { CENTRO, TREN, LINEA, FECHA, TRAMO, CONTEO, OBSERVACIONES, CALIBRE, PESO }

data class FormularioRegistro(
    val centroId: Long? = null,
    val trenId: Long? = null,
    val lineaId: Long? = null,
    val fechaHora: Long = System.currentTimeMillis(),
    val tramoCm: String = "20",
    val conteo: String = "",
    val observaciones: String = "",
    val fotoUri: String? = null,
    val marcas: List<Marca> = emptyList(),
    val conteoMarcado: Int? = null,
    val calibrePromedioMm: String = "",
    val pesoGramos: String = "",
    val errores: Map<CampoRegistro, String> = emptyMap(),
    val guardando: Boolean = false,
    val muestraGuardadaId: Long? = null,
    val errorGeneral: String? = null,
    val fechaGuardada: Long? = null,
    val horaVerificada: Boolean = true,
    val ubicacionRecordada: Boolean = false,
    val posicion: PosicionGps? = null,
    val estadoGps: EstadoGps = EstadoGps.INACTIVO,
    val detectando: Boolean = false,
    val fotoAnalizada: FotoAnalizada? = null,
    val puntosEscala: List<Marca> = emptyList(),
    val calibreFoto: Calibre? = null,
    val urgente: Boolean? = null
) {
    val conteoDetector: Int? get() = fotoAnalizada?.conteo
}

data class RegistroUiState(
    val formulario: FormularioRegistro = FormularioRegistro(),
    val centros: List<Centro> = emptyList(),
    val trenes: List<Tren> = emptyList(),
    val lineas: List<Linea> = emptyList()
)

object ReglasRegistro {
    const val MAX_OBSERVACIONES = 200
    const val MAX_TRAMO_CM = 500
    const val MAX_CONTEO = 100_000

    const val MAX_PESO_G = 10_000.0

    const val MAX_CALIBRE_MM = 150.0
    const val FOTO_OBLIGATORIA = true

    fun validar(campo: CampoRegistro, f: FormularioRegistro): String? = when (campo) {
        CampoRegistro.CENTRO -> if (f.centroId == null) "Selecciona un centro" else null
        CampoRegistro.TREN -> if (f.trenId == null) "Selecciona un tren" else null
        CampoRegistro.LINEA -> if (f.lineaId == null) "Selecciona una línea" else null
        CampoRegistro.FECHA -> if (f.fechaHora > System.currentTimeMillis() + 60_000) "La fecha no puede ser futura" else null
        CampoRegistro.TRAMO -> entero(f.tramoCm, "El tramo", MAX_TRAMO_CM)
        CampoRegistro.CONTEO -> entero(f.conteo, "El conteo", MAX_CONTEO)
        CampoRegistro.OBSERVACIONES -> if (f.observaciones.length > MAX_OBSERVACIONES) "Máximo $MAX_OBSERVACIONES caracteres" else null
        CampoRegistro.CALIBRE -> decimalOpcional(f.calibrePromedioMm, MAX_CALIBRE_MM, "mm")
        CampoRegistro.PESO -> decimalOpcional(f.pesoGramos, MAX_PESO_G, "g")
    }

    private fun entero(valor: String, campo: String, maximo: Int): String? {
        if (valor.isBlank()) return "$campo es obligatorio"
        val numero = valor.trim().toIntOrNull() ?: return "Ingresa un número entero"
        return when {
            numero <= 0 -> "Debe ser mayor a 0"
            numero > maximo -> "Debe ser menor o igual a $maximo"
            else -> null
        }
    }

    fun decimalOpcional(valor: String, maximo: Double, unidad: String): String? {
        if (valor.isBlank()) return null
        val numero = valor.trim().replace(',', '.').toDoubleOrNull()
        return when {
            numero == null || numero <= 0 -> "Ingresa un número válido mayor a 0"
            numero > maximo -> "Debe ser menor o igual a ${maximo.toInt()} $unidad"
            else -> null
        }
    }

    fun aDecimal(valor: String): Double? = valor.trim().replace(',', '.').toDoubleOrNull()

    fun densidadPorMetro(conteo: Int?, tramoCm: Int?): Double? =
        if (conteo == null || tramoCm == null || conteo <= 0 || tramoCm <= 0) null
        else conteo * 100.0 / tramoCm
}

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroViewModel(
    private val muestraRepository: MuestraRepository,
    catalogoRepository: CatalogoRepository,
    private val usuarioRepository: UsuarioRepository,
    private val relojRed: RelojRed,
    private val memoria: MemoriaUbicacion? = null,
    private val gps: ProveedorGps? = null,
    private val detector: DetectorChoritosLocal? = null
) : ViewModel() {

    private val formulario = MutableStateFlow(FormularioRegistro())

    init {
        cargarUltimaUbicacion()
    }

    private fun cargarUltimaUbicacion() {
        val fuente = memoria ?: return
        viewModelScope.launch {
            val ultima = runCatching { fuente.ultimaUbicacion() }.getOrNull() ?: return@launch
            formulario.update {
                if (it.centroId != null) it
                else it.copy(centroId = ultima.centroId, trenId = ultima.trenId, lineaId = ultima.lineaId, ubicacionRecordada = true)
            }
        }
    }

    private val trenes = formulario.map { it.centroId }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else catalogoRepository.trenes(id) }

    private val lineas = formulario.map { it.trenId }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else catalogoRepository.lineas(id) }

    val estado: StateFlow<RegistroUiState> = combine(
        formulario, catalogoRepository.centros(), trenes, lineas
    ) { form, centros, listaTrenes, listaLineas ->
        RegistroUiState(form, centros, listaTrenes, listaLineas)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RegistroUiState())

    fun seleccionarCentro(id: Long) = formulario.update {
        it.copy(centroId = id, trenId = null, lineaId = null, ubicacionRecordada = false, errores = it.errores - CampoRegistro.CENTRO)
    }

    fun seleccionarTren(id: Long) = formulario.update {
        it.copy(trenId = id, lineaId = null, ubicacionRecordada = false, errores = it.errores - CampoRegistro.TREN)
    }

    fun seleccionarLinea(id: Long) = formulario.update {
        it.copy(lineaId = id, ubicacionRecordada = false, errores = it.errores - CampoRegistro.LINEA)
    }

    fun capturarGps() {
        val proveedor = gps ?: return
        if (formulario.value.estadoGps == EstadoGps.BUSCANDO) return
        formulario.update { it.copy(estadoGps = EstadoGps.BUSCANDO) }
        viewModelScope.launch {
            val posicion = runCatching { proveedor.posicionActual() }.getOrNull()
            formulario.update {
                it.copy(posicion = posicion, estadoGps = if (posicion == null) EstadoGps.SIN_SENAL else EstadoGps.LISTO)
            }
        }
    }

    fun gpsSinPermiso() = formulario.update { it.copy(estadoGps = EstadoGps.SIN_PERMISO) }

    fun onFechaHoraChange(millis: Long) = actualizar(CampoRegistro.FECHA) { it.copy(fechaHora = millis) }
    fun onTramoChange(valor: String) = actualizar(CampoRegistro.TRAMO) { it.copy(tramoCm = valor) }
    fun onConteoChange(valor: String) = actualizar(CampoRegistro.CONTEO) { it.copy(conteo = valor) }
    fun onObservacionesChange(valor: String) = actualizar(CampoRegistro.OBSERVACIONES) { it.copy(observaciones = valor) }
    fun onCalibreChange(valor: String) = actualizar(CampoRegistro.CALIBRE) { it.copy(calibrePromedioMm = valor) }
    fun onUrgenteChange(valor: Boolean) = formulario.update { it.copy(urgente = valor, errorGeneral = null) }
    fun onPesoChange(valor: String) = actualizar(CampoRegistro.PESO) { it.copy(pesoGramos = valor) }
    fun onFotoChange(uri: String?) {
        if (uri == formulario.value.fotoUri) return
        formulario.update {
            it.copy(
                fotoUri = uri, marcas = emptyList(), conteoMarcado = null, errorGeneral = null,
                fotoAnalizada = null, puntosEscala = emptyList(), calibreFoto = null, detectando = false
            )
        }
        if (uri != null) detectar(uri)
    }

    fun detectarDeNuevo() {
        val uri = formulario.value.fotoUri ?: return
        if (formulario.value.detectando) return
        detectar(uri)
    }

    private fun detectar(uri: String) {
        val local = detector ?: return
        formulario.update { it.copy(detectando = true) }
        viewModelScope.launch {
            val resultado = runCatching { local.analizar(uri) }.getOrNull()
            formulario.update { actual ->
                if (actual.fotoUri != uri) actual
                else actual.copy(
                    detectando = false,
                    fotoAnalizada = resultado,
                    marcas = if (actual.marcas.isEmpty() && resultado != null) marcasDe(resultado) else actual.marcas,
                    calibreFoto = null,
                    puntosEscala = emptyList()
                )
            }
        }
    }

    private fun marcasDe(foto: FotoAnalizada) =
        foto.cajas.map { Marca(it.centroX / foto.ancho, it.centroY / foto.alto) }

    fun usarConteoDetector() {
        val foto = formulario.value.fotoAnalizada ?: return
        if (foto.conteo == 0) return
        formulario.update { it.copy(marcas = marcasDe(foto)) }
        usarConteoAsistido()
    }

    fun agregarPuntoEscala(x: Float, y: Float) {
        val punto = Marca(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        formulario.update { actual ->
            val puntos = if (actual.puntosEscala.size >= 2) listOf(punto) else actual.puntosEscala + punto
            actual.copy(puntosEscala = puntos, calibreFoto = calcularCalibre(actual.fotoAnalizada, puntos))
        }
    }

    fun limpiarEscala() = formulario.update { it.copy(puntosEscala = emptyList(), calibreFoto = null) }

    fun usarCalibre() {
        val calibre = formulario.value.calibreFoto ?: return
        onCalibreChange(calibre.promedioMm.toString())
    }

    private fun calcularCalibre(foto: FotoAnalizada?, puntos: List<Marca>): Calibre? {
        if (foto == null || puntos.size < 2) return null
        val (a, b) = puntos
        val escala = AnalisisFoto.pixelesPorCm(
            a.x * foto.ancho, a.y * foto.alto, b.x * foto.ancho, b.y * foto.alto
        ) ?: return null
        return AnalisisFoto.calibre(foto, escala)
    }

    fun validarFoto(): Boolean {
        if (ReglasRegistro.FOTO_OBLIGATORIA && formulario.value.fotoUri == null) {
            formulario.update { it.copy(errorGeneral = "Falta la fotografía de la muestra") }
            return false
        }
        return true
    }

    fun agregarMarca(x: Float, y: Float) = formulario.update {
        it.copy(marcas = it.marcas + Marca(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)))
    }

    fun deshacerMarca() = formulario.update { it.copy(marcas = it.marcas.dropLast(1)) }

    fun limpiarMarcas() = formulario.update { it.copy(marcas = emptyList()) }

    fun usarConteoAsistido() {
        val total = formulario.value.marcas.size
        if (total == 0) return
        actualizar(CampoRegistro.CONTEO) { it.copy(conteo = total.toString(), conteoMarcado = total) }
    }

    fun validarDatos(): Boolean = validarCampos(CampoRegistro.entries)

    fun validarUbicacion(): Boolean = validarCampos(
        listOf(CampoRegistro.CENTRO, CampoRegistro.TREN, CampoRegistro.LINEA, CampoRegistro.FECHA, CampoRegistro.TRAMO)
    )

    fun validarConteo(): Boolean = validarCampos(
        listOf(CampoRegistro.CONTEO, CampoRegistro.OBSERVACIONES, CampoRegistro.CALIBRE, CampoRegistro.PESO)
    )

    fun guardar() {
        if (!validarDatos()) return
        val f = formulario.value
        if (!validarFoto()) return
        val urgente = f.urgente
        if (urgente == null) {
            formulario.update { it.copy(errorGeneral = "Indica si la muestra es urgente") }
            return
        }
        val operador = usuarioRepository.usuarioActual.value
        val centroId = f.centroId
        val trenId = f.trenId
        val lineaId = f.lineaId
        if (operador == null || centroId == null || trenId == null || lineaId == null) {
            formulario.update { it.copy(errorGeneral = "Faltan datos o la sesión expiró") }
            return
        }
        viewModelScope.launch {
            formulario.update { it.copy(guardando = true, errorGeneral = null) }
            val hora = relojRed.ahora()
            runCatching {
                muestraRepository.guardar(
                    Muestra(
                        centroId = centroId,
                        trenId = trenId,
                        lineaId = lineaId,
                        operadorId = operador.id,
                        fechaHora = hora.millis,
                        horaVerificada = hora.verificada,
                        tramoCm = f.tramoCm.trim().toInt(),
                        conteo = f.conteo.trim().toInt(),
                        observaciones = f.observaciones.trim(),
                        fotoUri = f.fotoUri,
                        calibrePromedioMm = ReglasRegistro.aDecimal(f.calibrePromedioMm),
                        pesoGramos = ReglasRegistro.aDecimal(f.pesoGramos),
                        conteoMarcado = f.conteoMarcado,
                        latitud = f.posicion?.latitud,
                        longitud = f.posicion?.longitud,
                        precisionGpsM = f.posicion?.precisionM,
                        urgente = urgente
                    )
                )
            }.onSuccess { id ->
                runCatching { memoria?.recordarUbicacion(Ubicacion(centroId, trenId, lineaId)) }
                formulario.update {
                    it.copy(
                        guardando = false,
                        muestraGuardadaId = id,
                        fechaGuardada = hora.millis,
                        horaVerificada = hora.verificada
                    )
                }
            }.onFailure {
                formulario.update { it.copy(guardando = false, errorGeneral = "No se pudo guardar la muestra") }
            }
        }
    }

    fun reiniciar() {
        formulario.value = FormularioRegistro()
        cargarUltimaUbicacion()
    }

    private fun actualizar(campo: CampoRegistro, cambio: (FormularioRegistro) -> FormularioRegistro) =
        formulario.update { actual ->
            val nuevo = cambio(actual)
            if (campo !in actual.errores) nuevo
            else {
                val error = ReglasRegistro.validar(campo, nuevo)
                nuevo.copy(errores = if (error == null) nuevo.errores - campo else nuevo.errores + (campo to error))
            }
        }

    private fun validarCampos(campos: List<CampoRegistro>): Boolean {
        val f = formulario.value
        val errores = campos.mapNotNull { campo -> ReglasRegistro.validar(campo, f)?.let { campo to it } }.toMap()
        formulario.update { it.copy(errores = errores) }
        return errores.isEmpty()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val contenedor = contenedor()
                RegistroViewModel(
                    contenedor.muestraRepository, contenedor.catalogoRepository, contenedor.usuarioRepository,
                    contenedor.relojRed, contenedor.preferenciasRepository, contenedor.proveedorGps,
                    contenedor.detectorChoritos
                )
            }
        }
    }
}