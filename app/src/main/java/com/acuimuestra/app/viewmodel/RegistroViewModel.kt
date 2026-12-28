package com.acuimuestra.app.viewmodel

import com.acuimuestra.app.data.model.CuelgaPatronInfo
import com.acuimuestra.app.calculo.Rendimiento
import com.acuimuestra.app.calculo.Balance
import com.acuimuestra.app.data.local.PosicionGps
import com.acuimuestra.app.data.local.ProveedorGps
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Muestra
import com.acuimuestra.app.data.model.Ubicacion
import com.acuimuestra.app.data.remote.RelojRed
import com.acuimuestra.app.data.repository.CatalogoRepository
import com.acuimuestra.app.data.repository.MemoriaUbicacion
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import com.acuimuestra.app.vision.AnalisisFoto
import com.acuimuestra.app.vision.Calibre
import com.acuimuestra.app.vision.DetectorChoritosLocal
import com.acuimuestra.app.vision.Estimacion
import com.acuimuestra.app.vision.FotoAnalizada
import com.acuimuestra.app.vision.MedicionFoto
import com.acuimuestra.app.calculo.AjustePeso
import com.acuimuestra.app.calculo.NombreLinea
import com.acuimuestra.app.calculo.PesoPorCalibre
import com.acuimuestra.app.calculo.Indicadores
import com.acuimuestra.app.calculo.Metodologia
import com.acuimuestra.app.vision.Medicion
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class Marca(val x: Float, val y: Float)

enum class EstadoGps { INACTIVO, BUSCANDO, LISTO, SIN_SENAL, SIN_PERMISO }

enum class CampoRegistro {
    CENTRO, TREN, LINEA, FECHA, TRAMO, CONTEO, OBSERVACIONES, CALIBRE, PESO, PESO_TOTAL, SUELTOS, INDIVIDUOS, PESO_INDIVIDUOS,
    TIPO_OTRO, CUELGA_PATRON, LARGO_CUELGA, PESO_MALLA, PESO_SUBMUESTRA, MERMA_PESO, MERMA_ROTOS, MERMA_VACIOS, MERMA_OTROS
}

data class ParteFoto(val fotoUri: String, val foto: FotoAnalizada?, val conteo: Int, val mediciones: List<Medicion>, val pesoG: Double? = null)

data class FormularioRegistro(
    val centroId: Long? = null,
    val centroNombre: String = "",
    val tren: String = TREN_POR_DEFECTO,
    val linea: String = "",
    val fechaHora: Long = System.currentTimeMillis(),
    val tramoCm: String = "20",
    val conteo: String = "",
    val observaciones: String = "",
    val fotoUri: String? = null,
    val marcas: List<Marca> = emptyList(),
    val conteoMarcado: Int? = null,
    val calibrePromedioMm: String = "",
    val pesoGramos: String = "",
    val pesoTotalKg: String = "",
    val sueltos: String = "",
    val individuosPesados: String = "",
    val pesoIndividuosG: String = "",
    val tipoMuestreo: String = Rendimiento.TIPOS.first(),
    val tipoOtro: String = "",
    val cuelgaPatron: String = "",
    val largoCuelgaM: String = "8",
    val pesoMallaG: String = "",
    val pesoSubmuestra: String = "",
    val mermaPesoG: String = "",
    val mermaRotos: String = "",
    val mermaVacios: String = "",
    val mermaOtros: String = "",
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
    val excluidas: Set<Int> = emptySet(),
    val cmEscala: Double = AnalisisFoto.CM_CUADRO,
    val tallaCosechaMm: Int = AnalisisFoto.TALLA_COSECHA_MM,
    val calibreAplicado: Calibre? = null,
    val urgente: Boolean? = null,
    val partes: List<ParteFoto> = emptyList(),
    val inicioMuestra: Long = 0L,
    val metaPorLinea: Int = ReglasRegistro.META_POR_LINEA,
    val muestrasEnLinea: Int = 0,
    val lineaContada: String? = null,
    val ajustePeso: AjustePeso? = null
) {
    val conteoDetector: Int? get() = fotoAnalizada?.conteo
    val conteoPartes: Int get() = partes.sumOf { it.conteo }
    val esCuelgaPatron: Boolean get() = tipoMuestreo == Rendimiento.TIPO_CUELGA
    val tipoFinal: String get() = if (tipoMuestreo == Rendimiento.TIPO_OTRO) tipoOtro.trim() else tipoMuestreo
    val pesosSubmuestras: List<Double>
        get() = partes.mapNotNull { it.pesoG } + listOfNotNull(ReglasRegistro.aDecimal(pesoSubmuestra)?.takeIf { it > 0 })
    val mermaUnidades: Int?
        get() = listOf(mermaRotos, mermaVacios, mermaOtros).mapNotNull { it.trim().toIntOrNull() }.takeIf { it.isNotEmpty() }?.sum()
    val balance: Balance
        get() = Rendimiento.calcular(
            conteo.trim().toIntOrNull() ?: 0, tramoCm.trim().toIntOrNull(), ReglasRegistro.aDecimal(largoCuelgaM),
            ReglasRegistro.aDecimal(pesoMallaG), pesosSubmuestras, ReglasRegistro.aDecimal(pesoGramos),
            ReglasRegistro.aDecimal(mermaPesoG), mermaUnidades
        )
    val numeroEnLinea: Int
        get() = if (lineaContada != null && lineaContada.equals(linea.trim(), ignoreCase = true)) muestrasEnLinea + 1 else 1
    val lineaCompleta: Boolean get() = muestrasEnLinea >= metaPorLinea
    val pesoEstimadoG: Double?
        get() {
            if (pesoGramos.isNotBlank()) return null
            val ajuste = ajustePeso ?: return null
            val calibre = calibreAplicado ?: return null
            val total = conteo.trim().toIntOrNull() ?: return null
            return PesoPorCalibre.estimarGramos(ajuste, calibre.mediciones.map { it.largoMm }, total)
        }
    val estimacion: Estimacion?
        get() = MedicionFoto.estimar(
            conteo.trim().toIntOrNull(),
            ReglasRegistro.aDecimal(pesoGramos) ?: pesoEstimadoG,
            ReglasRegistro.aDecimal(pesoTotalKg),
            calibreAplicado?.enTallaPct
        )
    val indicadores: Indicadores
        get() = Metodologia.calcular(
            calibreAplicado?.mediciones?.map { it.largoMm }.orEmpty(),
            calibreAplicado?.enTallaPct,
            conteo.trim().toIntOrNull(),
            ReglasRegistro.aDecimal(pesoGramos),
            individuosPesados.trim().toIntOrNull(),
            ReglasRegistro.aDecimal(pesoIndividuosG),
            sueltos.trim().toIntOrNull(),
            tramoCm.trim().toIntOrNull()
        )
}

data class RegistroUiState(
    val formulario: FormularioRegistro = FormularioRegistro(),
    val centros: List<Centro> = emptyList(),
    val cuelgas: List<CuelgaPatronInfo> = emptyList()
)

object ReglasRegistro {
    const val MAX_OBSERVACIONES = 200
    const val MAX_TRAMO_CM = 500
    const val MAX_CONTEO = 100_000

    const val MAX_PESO_G = 100_000.0
    const val MAX_PESO_MALLA_G = 200_000.0
    const val MAX_PESO_INDIVIDUOS_G = 10_000.0
    const val MAX_LARGO_CUELGA_M = 100.0
    const val MAX_TEXTO_CORTO = 40
    const val MAX_PESO_TOTAL_KG = 100_000.0
    const val MAX_INDIVIDUOS = 500
    const val MIN_TALLA = 20
    const val MAX_TALLA = 120

    const val MAX_CALIBRE_MM = 150.0
    const val MAX_NOMBRE = 40
    const val META_POR_LINEA = 6
    const val MAX_META = 30
    const val FOTO_OBLIGATORIA = true

    fun validar(campo: CampoRegistro, f: FormularioRegistro): String? = when (campo) {
        CampoRegistro.CENTRO -> if (f.centroId != null && f.centroNombre.isBlank()) null else nombre(f.centroNombre, "el centro")
        CampoRegistro.TREN -> null
        CampoRegistro.LINEA -> nombre(f.linea, "la línea")
        CampoRegistro.FECHA -> if (f.fechaHora > System.currentTimeMillis() + 60_000) "La fecha no puede ser futura" else null
        CampoRegistro.TRAMO -> entero(f.tramoCm, "El tramo", MAX_TRAMO_CM)
        CampoRegistro.CONTEO -> entero(f.conteo, "El conteo", MAX_CONTEO)
        CampoRegistro.OBSERVACIONES -> if (f.observaciones.length > MAX_OBSERVACIONES) "Máximo $MAX_OBSERVACIONES caracteres" else null
        CampoRegistro.CALIBRE -> decimalOpcional(f.calibrePromedioMm, MAX_CALIBRE_MM, "mm")
        CampoRegistro.PESO -> decimalOpcional(f.pesoGramos, MAX_PESO_G, "g")
        CampoRegistro.PESO_TOTAL -> decimalOpcional(f.pesoTotalKg, MAX_PESO_TOTAL_KG, "kg")
        CampoRegistro.SUELTOS -> sueltos(f)
        CampoRegistro.INDIVIDUOS -> individuos(f)
        CampoRegistro.PESO_INDIVIDUOS -> pesoIndividuos(f)
        CampoRegistro.TIPO_OTRO ->
            if (f.tipoMuestreo == Rendimiento.TIPO_OTRO && f.tipoOtro.isBlank()) "Escribe el tipo de muestreo"
            else if (f.tipoOtro.trim().length > MAX_TEXTO_CORTO) "Máximo $MAX_TEXTO_CORTO caracteres" else null
        CampoRegistro.CUELGA_PATRON ->
            if (f.esCuelgaPatron && f.cuelgaPatron.isBlank()) "Escribe el código de la cuelga patrón"
            else if (f.cuelgaPatron.trim().length > MAX_TEXTO_CORTO) "Máximo $MAX_TEXTO_CORTO caracteres" else null
        CampoRegistro.LARGO_CUELGA -> decimalOpcional(f.largoCuelgaM, MAX_LARGO_CUELGA_M, "m")
        CampoRegistro.PESO_MALLA -> decimalOpcional(f.pesoMallaG, MAX_PESO_MALLA_G, "g")
        CampoRegistro.PESO_SUBMUESTRA -> decimalOpcional(f.pesoSubmuestra, MAX_PESO_G, "g")
        CampoRegistro.MERMA_PESO -> mermaPeso(f)
        CampoRegistro.MERMA_ROTOS -> enteroOpcional(f.mermaRotos)
        CampoRegistro.MERMA_VACIOS -> enteroOpcional(f.mermaVacios)
        CampoRegistro.MERMA_OTROS -> enteroOpcional(f.mermaOtros)
    }

    private fun mermaPeso(f: FormularioRegistro): String? {
        if (f.mermaPesoG.isBlank()) return null
        val n = aDecimal(f.mermaPesoG) ?: return "Ingresa un número válido"
        val malla = aDecimal(f.pesoMallaG)
        return when {
            n < 0 -> "No puede ser negativo"
            malla != null && n > malla -> "No puede ser mayor que el peso total de la malla"
            n > MAX_PESO_MALLA_G -> "Debe ser menor o igual a ${MAX_PESO_MALLA_G.toInt()} g"
            else -> null
        }
    }

    fun enteroOpcional(valor: String): String? {
        if (valor.isBlank()) return null
        val n = valor.trim().toIntOrNull() ?: return "Ingresa un número entero"
        return if (n < 0) "No puede ser negativo" else if (n > MAX_CONTEO) "Debe ser menor o igual a $MAX_CONTEO" else null
    }

    private fun sueltos(f: FormularioRegistro): String? {
        if (f.sueltos.isBlank()) return null
        val n = f.sueltos.trim().toIntOrNull() ?: return "Ingresa un número entero"
        val total = f.conteo.trim().toIntOrNull()
        return when {
            n < 0 -> "No puede ser negativo"
            total != null && n > total -> "No pueden ser más que el conteo ($total)"
            else -> null
        }
    }

    private fun individuos(f: FormularioRegistro): String? {
        if (f.individuosPesados.isBlank()) return if (f.pesoIndividuosG.isNotBlank()) "¿Cuántos pesaste?" else null
        val n = f.individuosPesados.trim().toIntOrNull() ?: return "Ingresa un número entero"
        return when {
            n <= 0 -> "Debe ser mayor a 0"
            n > MAX_INDIVIDUOS -> "Máximo $MAX_INDIVIDUOS"
            else -> null
        }
    }

    private fun pesoIndividuos(f: FormularioRegistro): String? {
        if (f.pesoIndividuosG.isBlank()) return if (f.individuosPesados.isNotBlank()) "Escribe cuánto pesaron" else null
        return decimalOpcional(f.pesoIndividuosG, MAX_PESO_INDIVIDUOS_G, "g")
    }

    private fun nombre(valor: String, que: String): String? = when {
        valor.isBlank() -> "Escribe $que"
        valor.trim().length > MAX_NOMBRE -> "Máximo $MAX_NOMBRE caracteres"
        else -> null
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
    private val catalogoRepository: CatalogoRepository,
    private val usuarioRepository: UsuarioRepository,
    private val relojRed: RelojRed,
    private val memoria: MemoriaUbicacion? = null,
    private val gps: ProveedorGps? = null,
    private val detector: DetectorChoritosLocal? = null,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val calculo: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val formulario = MutableStateFlow(FormularioRegistro(inicioMuestra = ahora()))

    init {
        cargarUltimaUbicacion()
        cargarTalla()
    }

    private val talla get() = formulario.value.tallaCosechaMm

    private fun cargarTalla() {
        val fuente = memoria ?: return
        viewModelScope.launch {
            val mm = runCatching { fuente.tallaCosecha() }.getOrNull() ?: return@launch
            onTallaCosechaChange(mm, recordar = false)
        }
    }

    fun onTallaCosechaChange(mm: Int, recordar: Boolean = true) {
        val valor = mm.coerceIn(ReglasRegistro.MIN_TALLA, ReglasRegistro.MAX_TALLA)
        formulario.update {
            it.copy(
                tallaCosechaMm = valor,
                calibreFoto = it.calibreFoto?.let { c -> AnalisisFoto.resumir(c.mediciones, valor) },
                calibreAplicado = it.calibreAplicado?.let { c -> AnalisisFoto.resumir(c.mediciones, valor) }
            )
        }
        if (recordar) memoria?.let { m -> viewModelScope.launch { runCatching { m.recordarTallaCosecha(valor) } } }
    }

    private fun cargarUltimaUbicacion() {
        val fuente = memoria ?: return
        viewModelScope.launch {
            val ultima = runCatching { fuente.ultimaUbicacion() }.getOrNull() ?: return@launch
            val nombres = runCatching { catalogoRepository.nombres(ultima.trenId, ultima.lineaId) }.getOrNull() ?: return@launch
            val nombreCentro = runCatching { catalogoRepository.nombreCentro(ultima.centroId) }.getOrNull()
            var cargada = false
            formulario.update {
                if (it.centroId != null) it
                else {
                    cargada = true
                    it.copy(
                        centroId = ultima.centroId,
                        centroNombre = nombreCentro.orEmpty(),
                        tren = nombres.first.ifBlank { TREN_POR_DEFECTO },
                        linea = nombres.second,
                        ubicacionRecordada = true
                    )
                }
            }
            if (cargada) cargarAjuste(ultima.centroId)
        }
    }

    private fun cargarAjuste(centroId: Long) {
        viewModelScope.launch {
            val ajuste = runCatching {
                val datos = muestraRepository.datosPeso(centroId)
                withContext(calculo) { PesoPorCalibre.ajustar(datos) }
            }.getOrNull()
            formulario.update { if (it.centroId == centroId) it.copy(ajustePeso = ajuste) else it }
        }
    }

    val estado: StateFlow<RegistroUiState> = combine(formulario, catalogoRepository.centros(), muestraRepository.cuelgasPatron()) { form, centros, cuelgas ->
        RegistroUiState(form, centros, cuelgas)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RegistroUiState())

    fun seleccionarCentro(id: Long, nombre: String = "") {
        if (formulario.value.centroId == id) {
            if (nombre.isNotBlank()) formulario.update { it.copy(centroNombre = nombre, errores = it.errores - CampoRegistro.CENTRO) }
            return
        }
        formulario.update {
            it.copy(
                centroId = id, centroNombre = nombre.ifBlank { it.centroNombre }, ubicacionRecordada = false,
                ajustePeso = null, errores = it.errores - CampoRegistro.CENTRO
            )
        }
        cargarAjuste(id)
    }

    fun onCentroChange(valor: String) {
        val existente = estado.value.centros.firstOrNull { it.nombre.equals(CatalogoRepository.limpiar(valor), ignoreCase = true) }
        actualizar(CampoRegistro.CENTRO) {
            it.copy(centroNombre = valor, centroId = existente?.id, ubicacionRecordada = false, ajustePeso = if (existente?.id == it.centroId) it.ajustePeso else null)
        }
        existente?.let { cargarAjuste(it.id) }
    }

    fun onTrenChange(valor: String) = actualizar(CampoRegistro.TREN) { it.copy(tren = valor, ubicacionRecordada = false) }

    fun onLineaChange(valor: String) = actualizar(CampoRegistro.LINEA) { it.copy(linea = valor, ubicacionRecordada = false) }

    fun onMetaChange(meta: Int) = formulario.update { it.copy(metaPorLinea = meta.coerceIn(1, ReglasRegistro.MAX_META)) }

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
    fun onPesoTotalChange(valor: String) = actualizar(CampoRegistro.PESO_TOTAL) { it.copy(pesoTotalKg = valor) }
    fun onSueltosChange(valor: String) = actualizar(CampoRegistro.SUELTOS) { it.copy(sueltos = valor) }
    fun onIndividuosChange(valor: String) = actualizar(CampoRegistro.INDIVIDUOS) { it.copy(individuosPesados = valor) }
    fun onPesoIndividuosChange(valor: String) = actualizar(CampoRegistro.PESO_INDIVIDUOS) { it.copy(pesoIndividuosG = valor) }
    fun onTipoMuestreoChange(valor: String) = formulario.update {
        it.copy(tipoMuestreo = valor, errores = it.errores - CampoRegistro.TIPO_OTRO - CampoRegistro.CUELGA_PATRON)
    }
    fun onTipoOtroChange(valor: String) = actualizar(CampoRegistro.TIPO_OTRO) { it.copy(tipoOtro = valor) }
    fun onCuelgaPatronChange(valor: String) = actualizar(CampoRegistro.CUELGA_PATRON) { it.copy(cuelgaPatron = valor) }
    fun onLargoCuelgaChange(valor: String) = actualizar(CampoRegistro.LARGO_CUELGA) { it.copy(largoCuelgaM = valor) }
    fun onPesoMallaChange(valor: String) = actualizar(CampoRegistro.PESO_MALLA) { it.copy(pesoMallaG = valor) }
    fun onPesoSubmuestraChange(valor: String) = actualizar(CampoRegistro.PESO_SUBMUESTRA) { conPesoSumado(it.copy(pesoSubmuestra = valor)) }
    fun onMermaPesoChange(valor: String) = actualizar(CampoRegistro.MERMA_PESO) { it.copy(mermaPesoG = valor) }
    fun onMermaRotosChange(valor: String) = actualizar(CampoRegistro.MERMA_ROTOS) { it.copy(mermaRotos = valor) }
    fun onMermaVaciosChange(valor: String) = actualizar(CampoRegistro.MERMA_VACIOS) { it.copy(mermaVacios = valor) }
    fun onMermaOtrosChange(valor: String) = actualizar(CampoRegistro.MERMA_OTROS) { it.copy(mermaOtros = valor) }

    fun elegirCuelgaPatron(info: CuelgaPatronInfo) {
        formulario.update {
            it.copy(
                tipoMuestreo = Rendimiento.TIPO_CUELGA, cuelgaPatron = info.codigo, centroId = info.centroId, centroNombre = info.centro,
                tren = info.tren, linea = info.linea,
                errores = it.errores - CampoRegistro.CUELGA_PATRON - CampoRegistro.CENTRO - CampoRegistro.TREN - CampoRegistro.LINEA
            )
        }
        cargarAjuste(info.centroId)
    }

    private fun conPesoSumado(f: FormularioRegistro): FormularioRegistro {
        val pesos = f.pesosSubmuestras
        if (pesos.isEmpty()) return f
        val suma = pesos.sum()
        val texto = if (suma % 1.0 == 0.0) suma.toInt().toString() else String.format(java.util.Locale.US, "%.1f", suma)
        return f.copy(pesoGramos = texto, errores = f.errores - CampoRegistro.PESO)
    }
    fun onFotoChange(uri: String?) {
        if (uri == formulario.value.fotoUri) return
        formulario.update {
            it.copy(
                fotoUri = uri, marcas = emptyList(), conteoMarcado = null, errorGeneral = null,
                fotoAnalizada = null, puntosEscala = emptyList(), calibreFoto = null, detectando = false,
                excluidas = emptySet(), calibreAplicado = AnalisisFoto.resumir(it.partes.flatMap { p -> p.mediciones }, it.tallaCosechaMm)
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
                else {
                    val excluidas = resultado?.let { AnalisisFoto.indicesSospechosos(it.cajas) } ?: emptySet()
                    val marcas = if (actual.marcas.isEmpty() && resultado != null) marcasDe(resultado) else actual.marcas
                    val calibre = resultado?.let { calcularCalibre(it, emptyList(), excluidas, actual.cmEscala) }
                    val total = actual.conteoPartes + marcas.size
                    val llenarConteo = actual.conteo.isBlank() && marcas.isNotEmpty()
                    val aplicado = if (calibre != null) AnalisisFoto.resumir(actual.partes.flatMap { p -> p.mediciones } + calibre.mediciones, actual.tallaCosechaMm)
                    else AnalisisFoto.resumir(actual.partes.flatMap { p -> p.mediciones }, actual.tallaCosechaMm)
                    actual.copy(
                        detectando = false,
                        fotoAnalizada = resultado,
                        marcas = marcas,
                        calibreFoto = calibre,
                        puntosEscala = emptyList(),
                        excluidas = excluidas,
                        calibreAplicado = aplicado,
                        conteo = if (llenarConteo) total.toString() else actual.conteo,
                        conteoMarcado = if (llenarConteo) total else actual.conteoMarcado,
                        calibrePromedioMm = if (calibre != null && aplicado != null) aplicado.promedioMm.toString() else actual.calibrePromedioMm,
                        errores = if (llenarConteo) actual.errores - CampoRegistro.CONTEO else actual.errores
                    )
                }
            }
        }
    }

    private fun marcasDe(foto: FotoAnalizada) = foto.cajas.flatMap { c ->
        (0 until c.grupo).map { k ->
            val t = (k + 1f) / (c.grupo + 1f)
            if (c.grupo == 1) Marca(c.centroX / foto.ancho, c.centroY / foto.alto)
            else Marca((c.x1 + c.ancho * t) / foto.ancho, (c.y1 + c.alto * t) / foto.alto)
        }
    }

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
            actual.copy(puntosEscala = puntos, calibreFoto = calcularCalibre(actual.fotoAnalizada, puntos, actual.excluidas, actual.cmEscala))
        }
    }

    fun tocarFotoCalibre(x: Float, y: Float) {
        val actual = formulario.value
        val foto = actual.fotoAnalizada
        val conEscala = actual.puntosEscala.size >= 2 || (actual.puntosEscala.isEmpty() && foto?.pxPorCmReferencia != null)
        val indice = if (foto == null || !conEscala) null else choritoEn(foto, x * foto.ancho, y * foto.alto)
        if (indice == null) agregarPuntoEscala(x, y) else alternarChorito(indice)
    }

    fun alternarChorito(indice: Int) = formulario.update { actual ->
        val foto = actual.fotoAnalizada ?: return@update actual
        if (indice !in foto.cajas.indices) return@update actual
        val excluidas = if (indice in actual.excluidas) actual.excluidas - indice else actual.excluidas + indice
        actual.copy(excluidas = excluidas, calibreFoto = calcularCalibre(foto, actual.puntosEscala, excluidas, actual.cmEscala))
    }

    private fun choritoEn(foto: FotoAnalizada, px: Float, py: Float): Int? =
        foto.cajas.indices
            .filter { i -> foto.cajas[i].let { px in it.x1..it.x2 && py in it.y1..it.y2 } }
            .minByOrNull { foto.cajas[it].area }

    fun onCmEscalaChange(cm: Double) = formulario.update { actual ->
        val valor = cm.coerceIn(MIN_CM_ESCALA, MAX_CM_ESCALA)
        actual.copy(cmEscala = valor, calibreFoto = calcularCalibre(actual.fotoAnalizada, actual.puntosEscala, actual.excluidas, valor))
    }

    fun limpiarEscala() = formulario.update {
        it.copy(puntosEscala = emptyList(), calibreFoto = calcularCalibre(it.fotoAnalizada, emptyList(), it.excluidas, it.cmEscala))
    }

    fun usarCalibre() {
        val f = formulario.value
        val actual = f.calibreFoto ?: return
        val calibre = AnalisisFoto.resumir(f.partes.flatMap { it.mediciones } + actual.mediciones, f.tallaCosechaMm) ?: return
        formulario.update { it.copy(calibreAplicado = calibre) }
        onCalibreChange(calibre.promedioMm.toString())
    }

    private fun calcularCalibre(foto: FotoAnalizada?, puntos: List<Marca>, excluidas: Set<Int>, cm: Double): Calibre? {
        if (foto == null) return null
        val escala = when {
            puntos.size >= 2 -> {
                val (a, b) = puntos
                AnalisisFoto.pixelesPorCm(a.x * foto.ancho, a.y * foto.alto, b.x * foto.ancho, b.y * foto.alto, cm)
            }
            puntos.isEmpty() -> foto.pxPorCmReferencia
            else -> null
        } ?: return null
        return AnalisisFoto.calibre(foto, escala, excluidas, talla)
    }

    fun validarFoto(): Boolean {
        if (ReglasRegistro.FOTO_OBLIGATORIA && formulario.value.fotoUri == null) {
            formulario.update { it.copy(errorGeneral = "Falta la fotografía de la muestra") }
            return false
        }
        return true
    }

    fun agregarMarca(x: Float, y: Float) = formulario.update {
        val cercana = it.marcas.indices.minByOrNull { i -> distancia2(it.marcas[i], x, y) }
            ?.takeIf { i -> distancia2(it.marcas[i], x, y) <= RADIO_MARCA * RADIO_MARCA }
        if (cercana != null) it.copy(marcas = it.marcas.filterIndexed { i, _ -> i != cercana })
        else it.copy(marcas = it.marcas + Marca(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)))
    }

    private fun distancia2(m: Marca, x: Float, y: Float) = (m.x - x) * (m.x - x) + (m.y - y) * (m.y - y)

    fun deshacerMarca() = formulario.update { it.copy(marcas = it.marcas.dropLast(1)) }

    fun limpiarMarcas() = formulario.update { it.copy(marcas = emptyList()) }

    fun usarConteoAsistido() {
        val marcadas = formulario.value.marcas.size
        if (marcadas == 0) return
        val total = formulario.value.conteoPartes + marcadas
        actualizar(CampoRegistro.CONTEO) { it.copy(conteo = total.toString(), conteoMarcado = total) }
    }

    fun agregarOtraFoto(): Boolean {
        val f = formulario.value
        val uri = f.fotoUri ?: return false
        val conteoParte = f.marcas.size.takeIf { it > 0 } ?: f.fotoAnalizada?.conteo ?: 0
        val parte = ParteFoto(uri, f.fotoAnalizada, conteoParte, f.calibreFoto?.mediciones.orEmpty(), ReglasRegistro.aDecimal(f.pesoSubmuestra)?.takeIf { it > 0 })
        val partes = f.partes + parte
        val total = partes.sumOf { it.conteo }
        formulario.update {
            it.copy(
                partes = partes,
                fotoUri = null, marcas = emptyList(), fotoAnalizada = null, detectando = false, pesoSubmuestra = "",
                puntosEscala = emptyList(), calibreFoto = null, excluidas = emptySet(),
                conteo = if (total > 0) total.toString() else it.conteo,
                conteoMarcado = if (total > 0) total else it.conteoMarcado,
                calibreAplicado = AnalisisFoto.resumir(partes.flatMap { p -> p.mediciones }, talla),
                errores = it.errores - CampoRegistro.CONTEO
            )
        }
        return true
    }

    fun quitarUltimaParte() = formulario.update { actual ->
        if (actual.partes.isEmpty()) return@update actual
        val partes = actual.partes.dropLast(1)
        conPesoSumado(actual.copy(partes = partes)).copy(
            calibreAplicado = AnalisisFoto.resumir(partes.flatMap { it.mediciones } + actual.calibreFoto?.mediciones.orEmpty(), talla)
        )
    }

    fun validarDatos(): Boolean = validarCampos(CampoRegistro.entries)

    fun validarUbicacion(): Boolean = validarCampos(
        listOf(CampoRegistro.CENTRO, CampoRegistro.TREN, CampoRegistro.LINEA, CampoRegistro.FECHA, CampoRegistro.TRAMO,
            CampoRegistro.TIPO_OTRO, CampoRegistro.CUELGA_PATRON, CampoRegistro.LARGO_CUELGA, CampoRegistro.PESO_MALLA)
    )

    fun validarConteo(): Boolean = validarCampos(
        listOf(CampoRegistro.CONTEO, CampoRegistro.OBSERVACIONES, CampoRegistro.CALIBRE, CampoRegistro.PESO, CampoRegistro.PESO_TOTAL,
            CampoRegistro.SUELTOS, CampoRegistro.INDIVIDUOS, CampoRegistro.PESO_INDIVIDUOS, CampoRegistro.PESO_SUBMUESTRA,
            CampoRegistro.MERMA_PESO, CampoRegistro.MERMA_ROTOS, CampoRegistro.MERMA_VACIOS, CampoRegistro.MERMA_OTROS)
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
        val centroElegido = f.centroId
        if (operador == null || (centroElegido == null && f.centroNombre.isBlank())) {
            formulario.update { it.copy(errorGeneral = "Faltan datos o la sesión expiró") }
            return
        }
        val duracion = ((ahora() - f.inicioMuestra) / 1000).toInt().coerceAtLeast(0)
        val fotos = f.partes.map { it.fotoUri } + listOfNotNull(f.fotoUri)
        val principal = f.partes.firstOrNull()
        val fotoMedida = principal?.foto ?: f.fotoAnalizada
        val medicionesPrincipal = principal?.mediciones ?: f.calibreFoto?.mediciones.orEmpty()
        viewModelScope.launch {
            formulario.update { it.copy(guardando = true, errorGeneral = null) }
            val hora = relojRed.ahora()
            val aplicado = f.calibreAplicado
            var ubicacion: Ubicacion? = null
            runCatching {
                val centroId = centroElegido ?: catalogoRepository.idCentro(f.centroNombre)
                val u = catalogoRepository.resolver(centroId, f.tren.ifBlank { TREN_POR_DEFECTO }, f.linea).also { ubicacion = it }
                muestraRepository.guardar(
                    Muestra(
                        centroId = u.centroId,
                        trenId = u.trenId,
                        lineaId = u.lineaId,
                        operadorId = operador.id,
                        nombreTrabajador = usuarioRepository.trabajador.value,
                        fechaHora = hora.millis,
                        horaVerificada = hora.verificada,
                        tramoCm = f.tramoCm.trim().toInt(),
                        conteo = f.conteo.trim().toInt(),
                        observaciones = f.observaciones.trim(),
                        fotoUri = fotos.firstOrNull(),
                        fotosExtra = fotos.drop(1).joinToString("\n").ifBlank { null },
                        duracionSeg = duracion,
                        pesoEstimadoG = f.pesoEstimadoG,
                        calibrePromedioMm = ReglasRegistro.aDecimal(f.calibrePromedioMm),
                        pesoGramos = ReglasRegistro.aDecimal(f.pesoGramos),
                        calibreMinMm = aplicado?.minimoMm,
                        calibreMaxMm = aplicado?.maximoMm,
                        enTallaPct = aplicado?.enTallaPct,
                        pesoTotalKg = ReglasRegistro.aDecimal(f.pesoTotalKg),
                        sueltos = f.sueltos.trim().toIntOrNull(),
                        individuosPesados = f.individuosPesados.trim().toIntOrNull(),
                        pesoIndividuosG = ReglasRegistro.aDecimal(f.pesoIndividuosG),
                        calibreDesvMm = aplicado?.let { a -> Metodologia.desviacion(a.mediciones.map { it.largoMm }) },
                        tallaCosechaMm = f.tallaCosechaMm,
                        tipoMuestreo = f.tipoFinal.ifBlank { null },
                        cuelgaPatron = if (f.esCuelgaPatron) CatalogoRepository.limpiar(f.cuelgaPatron).uppercase().ifBlank { null } else null,
                        largoCuelgaM = ReglasRegistro.aDecimal(f.largoCuelgaM),
                        pesoMallaG = ReglasRegistro.aDecimal(f.pesoMallaG),
                        pesosSubmuestras = Rendimiento.codificar(f.pesosSubmuestras),
                        mermaPesoG = ReglasRegistro.aDecimal(f.mermaPesoG),
                        mermaRotos = f.mermaRotos.trim().toIntOrNull(),
                        mermaVacios = f.mermaVacios.trim().toIntOrNull(),
                        mermaOtros = f.mermaOtros.trim().toIntOrNull(),
                        medidos = aplicado?.mediciones?.size,
                        anchoPromedioMm = aplicado?.anchoPromedioMm,
                        medicionFoto = if (aplicado != null && fotoMedida != null) MedicionFoto.codificar(fotoMedida, medicionesPrincipal) else null,
                        conteoMarcado = f.conteoMarcado,
                        latitud = f.posicion?.latitud,
                        longitud = f.posicion?.longitud,
                        precisionGpsM = f.posicion?.precisionM,
                        urgente = urgente
                    )
                )
            }.onSuccess { id ->
                ubicacion?.let { u -> runCatching { memoria?.recordarUbicacion(u) } }
                formulario.update {
                    val nombre = CatalogoRepository.limpiar(it.linea)
                    val misma = it.lineaContada?.equals(nombre, ignoreCase = true) == true
                    it.copy(
                        guardando = false,
                        muestraGuardadaId = id,
                        fechaGuardada = hora.millis,
                        horaVerificada = hora.verificada,
                        muestrasEnLinea = if (misma) it.muestrasEnLinea + 1 else 1,
                        lineaContada = nombre
                    )
                }
            }.onFailure {
                formulario.update { it.copy(guardando = false, errorGeneral = "No se pudo guardar la muestra") }
            }
        }
    }

    fun reiniciar() {
        formulario.value = FormularioRegistro(inicioMuestra = ahora())
        cargarUltimaUbicacion()
    }

    fun siguienteMuestra(otraLinea: Boolean) {
        val f = formulario.value
        formulario.value = FormularioRegistro(
            centroId = f.centroId,
            centroNombre = f.centroNombre,
            tren = CatalogoRepository.limpiar(f.tren).ifBlank { TREN_POR_DEFECTO },
            linea = if (otraLinea) NombreLinea.siguiente(f.linea) else CatalogoRepository.limpiar(f.linea),
            tramoCm = f.tramoCm,
            pesoGramos = f.pesoGramos,
            pesoTotalKg = f.pesoTotalKg,
            cmEscala = f.cmEscala,
            metaPorLinea = f.metaPorLinea,
            tallaCosechaMm = f.tallaCosechaMm,
            tipoMuestreo = f.tipoMuestreo,
            tipoOtro = f.tipoOtro,
            largoCuelgaM = f.largoCuelgaM,
            muestrasEnLinea = f.muestrasEnLinea,
            lineaContada = f.lineaContada,
            ajustePeso = f.ajustePeso,
            inicioMuestra = ahora()
        )
        capturarGps()
        f.centroId?.let(::cargarAjuste)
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
        const val RADIO_MARCA = 0.025f
        const val MIN_CM_ESCALA = 0.5
        const val MAX_CM_ESCALA = 100.0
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

const val TREN_POR_DEFECTO = "General"
