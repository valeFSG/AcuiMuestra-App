package com.acuimuestra.app.data.local

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class PosicionGps(val latitud: Double, val longitud: Double, val precisionM: Double?)

fun interface ProveedorGps {
    suspend fun posicionActual(): PosicionGps?
}

class ProveedorGpsAndroid(private val context: Context) : ProveedorGps {

    private val gestor = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    override suspend fun posicionActual(): PosicionGps? {
        if (!tienePermiso()) return null
        val activos = proveedores().filter { runCatching { gestor.isProviderEnabled(it) }.getOrDefault(false) }
        if (activos.isEmpty()) return null
        return try {
            reciente(activos) ?: activos.firstNotNullOfOrNull { withTimeoutOrNull(TIEMPO_POR_PROVEEDOR_MS) { pedirUna(it) } }
        } catch (e: SecurityException) {
            null
        }
    }

    private fun proveedores(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
    }

    private fun tienePermiso(): Boolean = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    @Suppress("MissingPermission")
    private fun reciente(activos: List<String>): PosicionGps? =
        activos.mapNotNull { runCatching { gestor.getLastKnownLocation(it) }.getOrNull() }
            .filter { System.currentTimeMillis() - it.time < VIGENCIA_MS }
            .minByOrNull { if (it.hasAccuracy()) it.accuracy else Float.MAX_VALUE }
            ?.aPosicion()

    @Suppress("MissingPermission", "DEPRECATION")
    private suspend fun pedirUna(proveedor: String): PosicionGps? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cancelar = CancellationSignal()
            cont.invokeOnCancellation { cancelar.cancel() }
            gestor.getCurrentLocation(proveedor, cancelar, ContextCompat.getMainExecutor(context)) { ubicacion ->
                if (cont.isActive) cont.resume(ubicacion?.aPosicion())
            }
        } else {
            val oyente = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    gestor.removeUpdates(this)
                    if (cont.isActive) cont.resume(location.aPosicion())
                }
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
                @Deprecated("Requerido en Android 9 o anterior")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            }
            cont.invokeOnCancellation { gestor.removeUpdates(oyente) }
            gestor.requestLocationUpdates(proveedor, 0L, 0f, oyente, Looper.getMainLooper())
        }
    }

    private fun Location.aPosicion() =
        PosicionGps(latitude, longitude, if (hasAccuracy()) accuracy.toDouble() else null)

    companion object {
        private const val TIEMPO_POR_PROVEEDOR_MS = 8_000L
        private const val VIGENCIA_MS = 300_000L
    }
}
