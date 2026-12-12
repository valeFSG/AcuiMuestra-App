package com.acuimuestra.app.vision

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer

class DetectorOnnxAndroid(private val context: Context) : DetectorChoritosLocal {

    private val entorno by lazy { OrtEnvironment.getEnvironment() }
    private val candado = Mutex()
    private var sesion: OrtSession? = null

    override suspend fun analizar(fotoUri: String): FotoAnalizada? = withContext(Dispatchers.Default) {
        runCatching {
            val foto = cargar(Uri.parse(fotoUri)) ?: return@runCatching null
            val m = Yolo.medidas(foto.width, foto.height)
            val escalada = Bitmap.createScaledBitmap(foto, m.ancho, m.alto, true)
            val pixeles = IntArray(m.ancho * m.alto)
            escalada.getPixels(pixeles, 0, m.ancho, 0, 0, m.ancho, m.alto)
            val (salida, candidatos) = candado.withLock { ejecutar(Yolo.tensor(pixeles, m)) }
            val cajas = Yolo.decodificar(salida, candidatos, m, foto.width, foto.height)
            val completa = IntArray(foto.width * foto.height)
            foto.getPixels(completa, 0, foto.width, 0, 0, foto.width, foto.height)
            val segmentacion = SegmentacionOscura.analizar(completa, foto.width, foto.height)
            val unidas = SegmentacionOscura.unir(segmentacion, cajas)
            val medidas = EjeChorito.medirTodas(completa, foto.width, foto.height, unidas.filter { it.eje == null }).iterator()
            val finales = unidas.map { c -> if (c.eje == null) medidas.next() else c }
            FotoAnalizada(foto.width, foto.height, finales, segmentacion.pxPorCmReferencia, segmentacion.referencia)
        }.getOrNull()
    }

    private fun ejecutar(datos: FloatArray): Pair<FloatArray, Int> {
        val s = sesion ?: crearSesion().also { sesion = it }
        val forma = longArrayOf(1, 3, Yolo.LADO.toLong(), Yolo.LADO.toLong())
        return OnnxTensor.createTensor(entorno, FloatBuffer.wrap(datos), forma).use { entrada ->
            s.run(mapOf(s.inputNames.first() to entrada)).use { resultado ->
                val tensor = resultado.get(0) as OnnxTensor
                val buffer = tensor.floatBuffer
                val salida = FloatArray(buffer.remaining())
                buffer.get(salida)
                salida to tensor.info.shape[2].toInt()
            }
        }
    }

    private fun crearSesion(): OrtSession {
        val modelo = context.assets.open(MODELO).use { it.readBytes() }
        val opciones = OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) }
        return entorno.createSession(modelo, opciones)
    }

    private fun cargar(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
        if (limites.outWidth <= 0 || limites.outHeight <= 0) return null
        var muestreo = 1
        while (maxOf(limites.outWidth, limites.outHeight) / (muestreo * 2) >= LADO_MAXIMO) muestreo *= 2
        val opciones = BitmapFactory.Options().apply { inSampleSize = muestreo }
        val foto = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) } ?: return null
        val grados = resolver.openInputStream(uri)?.use { rotacion(ExifInterface(it)) } ?: 0
        if (grados == 0) return foto
        val giro = Matrix().apply { postRotate(grados.toFloat()) }
        return Bitmap.createBitmap(foto, 0, 0, foto.width, foto.height, giro, true)
    }

    private fun rotacion(exif: ExifInterface): Int =
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }

    private companion object {
        const val MODELO = "modelos/choritos.onnx"
        const val LADO_MAXIMO = 1600
    }
}
