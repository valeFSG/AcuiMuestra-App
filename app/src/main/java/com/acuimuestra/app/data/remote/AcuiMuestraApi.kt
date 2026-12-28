package com.acuimuestra.app.data.remote

import com.acuimuestra.app.data.model.AnalisisGuardado
import com.acuimuestra.app.BuildConfig
import com.acuimuestra.app.data.model.EstadoRevision
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

private const val USUARIO = "X-Usuario"

interface AcuiMuestraApi {

    @GET("api/muestras")
    suspend fun listar(@Header(USUARIO) usuario: String): List<MuestraRemota>

    @POST("api/muestras")
    suspend fun crear(@Header(USUARIO) usuario: String, @Body muestra: MuestraEnvio): MuestraRemota

    @PUT("api/muestras/{id}")
    suspend fun corregir(
        @Header(USUARIO) usuario: String,
        @Path("id") id: String,
        @Body muestra: MuestraEnvio
    ): MuestraRemota

    @PATCH("api/muestras/{id}/estado")
    suspend fun cambiarEstado(
        @Header(USUARIO) usuario: String,
        @Path("id") id: String,
        @Body cambio: CambioEstadoEnvio
    ): MuestraRemota

    @PUT("api/muestras/{id}/foto")
    suspend fun subirFoto(
        @Header(USUARIO) usuario: String,
        @Path("id") id: String,
        @Body foto: RequestBody
    )

    @GET("api/muestras/{id}/foto")
    suspend fun descargarFoto(@Header(USUARIO) usuario: String, @Path("id") id: String): ResponseBody

    @POST("api/muestras/{id}/analisis-ia")
    suspend fun analizarConIa(@Header(USUARIO) usuario: String, @Path("id") id: String): AnalisisIa

    @POST("api/usuarios/token")
    suspend fun registrarToken(@Header(USUARIO) usuario: String, @Body token: TokenEnvio)
}

data class TokenEnvio(val token: String)

data class AnalisisIa(
    val conteoEstimado: Int,
    val hayCholgas: Boolean,
    val calidadFoto: String,
    val comentario: String,
    val conteoOperador: Int,
    val diferenciaPorcentaje: Double?,
    val requiereRevision: Boolean,
    val modelo: String,
    val conteoChoritos: Int? = null,
    val conteoCholgas: Int? = null,
    val porcentajeCholga: Double? = null,
    val confianza: String? = null,
    val motivoCalidad: String? = null,
    val recomendacion: String? = null,
    val analizadoPor: String? = null,
    val fechaAnalisis: Long? = null,
    val conteoDetector: Int? = null
) {
    fun aGuardado(usuario: String?, ahora: Long = System.currentTimeMillis()): AnalisisGuardado {
        val choritos = conteoChoritos ?: conteoEstimado
        val cholgas = conteoCholgas ?: if (hayCholgas) 1 else 0
        return AnalisisGuardado(
            choritos = choritos,
            cholgas = cholgas,
            porcentajeCholga = porcentajeCholga ?: AnalisisGuardado.porcentaje(choritos, cholgas),
            confianza = confianza,
            calidadFoto = calidadFoto,
            motivoCalidad = motivoCalidad,
            recomendacion = recomendacion ?: comentario.ifBlank { null },
            modelo = modelo,
            analizadoPor = analizadoPor ?: usuario,
            fecha = fechaAnalisis ?: ahora,
            detector = conteoDetector
        )
    }
}

data class MuestraEnvio(
    val id: String,
    val centro: String,
    val tren: String,
    val linea: String,
    val tramoCm: Int,
    val conteo: Int,
    val observaciones: String?,
    val calibrePromedioMm: Double?,
    val pesoGramos: Double?,
    val fechaHora: Long,
    val horaVerificada: Boolean,
    val fotoNombre: String?,
    val conteoMarcado: Int? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val precisionGpsM: Double? = null,
    val calibreMinMm: Double? = null,
    val calibreMaxMm: Double? = null,
    val enTallaPct: Int? = null,
    val pesoTotalKg: Double? = null,
    val medicionFoto: String? = null,
    val duracionSeg: Int? = null,
    val pesoEstimadoG: Double? = null,
    val sueltos: Int? = null,
    val individuosPesados: Int? = null,
    val pesoIndividuosG: Double? = null,
    val calibreDesvMm: Double? = null,
    val tallaCosechaMm: Int? = null,
    val nombreTrabajador: String? = null,
    val tipoMuestreo: String? = null,
    val cuelgaPatron: String? = null,
    val largoCuelgaM: Double? = null,
    val pesoMallaG: Double? = null,
    val pesosSubmuestras: String? = null,
    val mermaPesoG: Double? = null,
    val mermaRotos: Int? = null,
    val mermaVacios: Int? = null,
    val mermaOtros: Int? = null,
    val medidos: Int? = null,
    val anchoPromedioMm: Double? = null,
    val urgente: Boolean = false
)

data class MuestraRemota(
    val id: String,
    val centro: String,
    val tren: String,
    val linea: String,
    val operador: String,
    val fechaHora: Long,
    val horaVerificada: Boolean,
    val tramoCm: Int,
    val conteo: Int,
    val observaciones: String?,
    val calibrePromedioMm: Double?,
    val pesoGramos: Double?,
    val estado: EstadoRevision,
    val comentarioSupervisor: String?,
    val conteoMarcado: Int? = null,
    val calibreMinMm: Double? = null,
    val calibreMaxMm: Double? = null,
    val enTallaPct: Int? = null,
    val pesoTotalKg: Double? = null,
    val medicionFoto: String? = null,
    val duracionSeg: Int? = null,
    val pesoEstimadoG: Double? = null,
    val sueltos: Int? = null,
    val individuosPesados: Int? = null,
    val pesoIndividuosG: Double? = null,
    val calibreDesvMm: Double? = null,
    val tallaCosechaMm: Int? = null,
    val nombreTrabajador: String? = null,
    val tipoMuestreo: String? = null,
    val cuelgaPatron: String? = null,
    val largoCuelgaM: Double? = null,
    val pesoMallaG: Double? = null,
    val pesosSubmuestras: String? = null,
    val mermaPesoG: Double? = null,
    val mermaRotos: Int? = null,
    val mermaVacios: Int? = null,
    val mermaOtros: Int? = null,
    val medidos: Int? = null,
    val anchoPromedioMm: Double? = null,
    val tieneFoto: Boolean = false,
    val revisadoPor: String? = null,
    val iaChoritos: Int? = null,
    val iaCholgas: Int? = null,
    val iaPorcentajeCholga: Double? = null,
    val iaConfianza: String? = null,
    val iaCalidad: String? = null,
    val iaMotivoCalidad: String? = null,
    val iaRecomendacion: String? = null,
    val iaModelo: String? = null,
    val iaAnalizadoPor: String? = null,
    val iaFecha: Long? = null,
    val iaConteoDetector: Int? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val precisionGpsM: Double? = null,
    val urgente: Boolean = false
) {
    fun analisis(): AnalisisGuardado? {
        val choritos = iaChoritos ?: return null
        val fecha = iaFecha ?: return null
        val cholgas = iaCholgas ?: 0
        return AnalisisGuardado(
            choritos = choritos,
            cholgas = cholgas,
            porcentajeCholga = iaPorcentajeCholga ?: AnalisisGuardado.porcentaje(choritos, cholgas),
            confianza = iaConfianza,
            calidadFoto = iaCalidad,
            motivoCalidad = iaMotivoCalidad,
            recomendacion = iaRecomendacion,
            modelo = iaModelo,
            analizadoPor = iaAnalizadoPor,
            fecha = fecha,
            detector = iaConteoDetector
        )
    }
}

data class CambioEstadoEnvio(val estado: EstadoRevision, val comentario: String?)

object ApiCliente {
    fun crear(urlBase: String = BuildConfig.API_URL, claveApi: String = BuildConfig.API_KEY): AcuiMuestraApi {
        val registro = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
        val http = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .addInterceptor { cadena ->
                val peticion = cadena.request()
                cadena.proceed(
                    if (claveApi.isBlank()) peticion
                    else peticion.newBuilder().header("X-Api-Key", claveApi).build()
                )
            }
            .addInterceptor(registro)
            .build()
        return Retrofit.Builder()
            .baseUrl(urlBase)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AcuiMuestraApi::class.java)
    }
}
