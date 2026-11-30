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
        val proveedor = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { runCatching { gestor.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
        return try {
            reciente(proveedor) ?: withTimeoutOrNull(TIEMPO_MAXIMO_MS) { pedirUna(proveedor) }
        } catch (e: SecurityException) {
            null
        }
    }

    private fun tienePermiso(): Boolean = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    @Suppress("MissingPermission")
    private fun reciente(proveedor: String): PosicionGps? =
        gestor.getLastKnownLocation(proveedor)
            ?.takeIf { System.currentTimeMillis() - it.time < VIGENCIA_MS }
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
        private const val TIEMPO_MAXIMO_MS = 15_000L
        private const val VIGENCIA_MS = 120_000L
    }
}
