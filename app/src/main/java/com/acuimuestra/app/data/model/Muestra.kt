package com.acuimuestra.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "muestras",
    foreignKeys = [
        ForeignKey(entity = Centro::class, parentColumns = ["id"], childColumns = ["centroId"]),
        ForeignKey(entity = Tren::class, parentColumns = ["id"], childColumns = ["trenId"]),
        ForeignKey(entity = Linea::class, parentColumns = ["id"], childColumns = ["lineaId"]),
        ForeignKey(entity = Usuario::class, parentColumns = ["id"], childColumns = ["operadorId"])
    ],
    indices = [
        Index("centroId"), Index("trenId"), Index("lineaId"), Index("operadorId"), Index("estado"),
        Index(value = ["uuid"], unique = true)
    ]
)
data class Muestra(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val centroId: Long,
    val trenId: Long,
    val lineaId: Long,
    val operadorId: Long,
    val fechaHora: Long,
    val tramoCm: Int,
    val conteo: Int,
    val observaciones: String = "",
    val fotoUri: String? = null,
    val calibrePromedioMm: Double? = null,
    val calibreMinMm: Double? = null,
    val calibreMaxMm: Double? = null,
    val pesoGramos: Double? = null,
    val estado: EstadoRevision = EstadoRevision.PENDIENTE,
    val comentarioSupervisor: String? = null,
    val horaVerificada: Boolean = true,
    val sincronizada: Boolean = false,
    val usuarioCambio: String? = null,
    val conteoMarcado: Int? = null,
    val revisadoPor: String? = null,
    val analisisIa: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val precisionGpsM: Double? = null,
    val urgente: Boolean = false,
    val enTallaPct: Int? = null,
    val pesoTotalKg: Double? = null,
    val medicionFoto: String? = null,
    val duracionSeg: Int? = null,
    val pesoEstimadoG: Double? = null,
    val fotosExtra: String? = null,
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
    val anchoPromedioMm: Double? = null
)
