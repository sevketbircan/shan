package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.util.LruCache
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

data class DeviceLocation(
  val latitude: Double,
  val longitude: Double,
  val accuracyMeters: Float? = null,
)

data class CachedMapTile(
  val bitmap: Bitmap,
  val pinFractionX: Float,
  val pinFractionY: Float,
)

object ShanLocationManager {
  private val tileClient = OkHttpClient.Builder()
    .connectTimeout(5, TimeUnit.SECONDS)
    .readTimeout(6, TimeUnit.SECONDS)
    .build()

  // Strictly RAM-only LRU cache for map tile previews; wiped on lockSession()
  private val tileCache = LruCache<String, CachedMapTile>(24)

  fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  private fun hasFineLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentLocation(context: Context): DeviceLocation? {
    if (!hasLocationPermission(context)) return null
    val appCtx = context.applicationContext
    val client = LocationServices.getFusedLocationProviderClient(appCtx)
    val priority =
      if (hasFineLocationPermission(appCtx)) Priority.PRIORITY_HIGH_ACCURACY
      else Priority.PRIORITY_BALANCED_POWER_ACCURACY

    val current = suspendCancellableCoroutine<Location?> { cont ->
      val cts = CancellationTokenSource()
      cont.invokeOnCancellation { cts.cancel() }
      client.getCurrentLocation(priority, cts.token)
        .addOnSuccessListener { loc ->
          if (cont.isActive) cont.resume(loc)
        }
        .addOnFailureListener {
          if (cont.isActive) cont.resume(null)
        }
    }

    val resolved = current ?: suspendCancellableCoroutine<Location?> { cont ->
      client.lastLocation
        .addOnSuccessListener { loc ->
          if (cont.isActive) cont.resume(loc)
        }
        .addOnFailureListener {
          if (cont.isActive) cont.resume(null)
        }
    } ?: fallbackLastKnownLocation(appCtx)

    return resolved?.let {
      DeviceLocation(
        latitude = it.latitude,
        longitude = it.longitude,
        accuracyMeters = if (it.hasAccuracy()) it.accuracy else null,
      )
    }
  }

  @SuppressLint("MissingPermission")
  private fun fallbackLastKnownLocation(context: Context): Location? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = buildList {
      if (hasFineLocationPermission(context)) add(LocationManager.GPS_PROVIDER)
      add(LocationManager.NETWORK_PROVIDER)
      add(LocationManager.PASSIVE_PROVIDER)
    }
    var best: Location? = null
    for (p in providers) {
      val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
      if (best == null || loc.time > best.time) {
        best = loc
      }
    }
    return best
  }

  @SuppressLint("MissingPermission")
  fun observeLocationUpdates(
    context: Context,
    intervalMillis: Long = 6_000L,
  ): Flow<DeviceLocation> = callbackFlow {
    val appCtx = context.applicationContext
    if (!hasLocationPermission(appCtx)) {
      close()
      return@callbackFlow
    }
    val client = LocationServices.getFusedLocationProviderClient(appCtx)
    val priority =
      if (hasFineLocationPermission(appCtx)) Priority.PRIORITY_HIGH_ACCURACY
      else Priority.PRIORITY_BALANCED_POWER_ACCURACY

    val request = LocationRequest.Builder(priority, intervalMillis)
      .setMinUpdateIntervalMillis(4_000L)
      .setMinUpdateDistanceMeters(6f)
      .build()

    val callback = object : LocationCallback() {
      override fun onLocationResult(result: LocationResult) {
        val loc = result.lastLocation ?: return
        trySend(
          DeviceLocation(
            latitude = loc.latitude,
            longitude = loc.longitude,
            accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
          ),
        )
      }
    }

    runCatching {
      client.requestLocationUpdates(request, callback, Looper.getMainLooper())
    }

    awaitClose {
      runCatching { client.removeLocationUpdates(callback) }
    }
  }

  suspend fun reverseGeocodeAddress(
    context: Context,
    latitude: Double,
    longitude: Double,
  ): String {
    val appCtx = context.applicationContext
    if (!Geocoder.isPresent()) {
      return formatCoords(latitude, longitude)
    }
    val geocoder = Geocoder(appCtx, Locale.getDefault())
    val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      suspendCancellableCoroutine { cont ->
        runCatching {
          geocoder.getFromLocation(latitude, longitude, 1) { list ->
            if (cont.isActive) cont.resume(list.firstOrNull())
          }
        }.onFailure {
          if (cont.isActive) cont.resume(null)
        }
      }
    } else {
      withContext(Dispatchers.IO) {
        @Suppress("DEPRECATION")
        runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }.getOrNull()
      }
    }

    if (address == null) return formatCoords(latitude, longitude)
    val parts = listOfNotNull(
      address.thoroughfare?.takeIf { it.isNotBlank() },
      address.subLocality?.takeIf { it.isNotBlank() },
      address.subAdminArea?.takeIf { it.isNotBlank() },
      address.adminArea?.takeIf { it.isNotBlank() },
    ).distinct()
    return if (parts.isNotEmpty()) {
      parts.joinToString(", ")
    } else {
      address.getAddressLine(0)?.takeIf { it.isNotBlank() } ?: formatCoords(latitude, longitude)
    }
  }

  fun computeSlippyTile(latitude: Double, longitude: Double, zoom: Int = 16): Triple<Int, Int, Pair<Float, Float>> {
    val n = (1 shl zoom).toDouble()
    val latClamped = latitude.coerceIn(-85.0511, 85.0511)
    val latRad = Math.toRadians(latClamped)
    val xExact = ((longitude + 180.0) / 360.0) * n
    val yExact = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    val maxTile = (1 shl zoom) - 1
    val tileX = floor(xExact).toInt().coerceIn(0, maxTile)
    val tileY = floor(yExact).toInt().coerceIn(0, maxTile)
    val fracX = (xExact - tileX).toFloat().coerceIn(0.05f, 0.95f)
    val fracY = (yExact - tileY).toFloat().coerceIn(0.05f, 0.95f)
    return Triple(tileX, tileY, fracX to fracY)
  }

  suspend fun loadMapTileInRam(
    latitude: Double,
    longitude: Double,
    isDarkTheme: Boolean,
    zoom: Int = 16,
  ): CachedMapTile? = withContext(Dispatchers.IO) {
    val (tileX, tileY, frac) = computeSlippyTile(latitude, longitude, zoom)
    val style = if (isDarkTheme) "dark_all" else "rastertiles/voyager"
    val cacheKey = "$style/$zoom/$tileX/$tileY"
    tileCache.get(cacheKey)?.let { cached ->
      return@withContext cached.copy(pinFractionX = frac.first, pinFractionY = frac.second)
    }

    val url = "https://a.basemaps.cartocdn.com/$style/$zoom/$tileX/$tileY@2x.png"
    val req = Request.Builder()
      .url(url)
      .cacheControl(CacheControl.FORCE_NETWORK)
      .header("User-Agent", "ShanAndroidApp/1.0")
      .build()

    val bitmap = runCatching {
      tileClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@use null
        val bytes = resp.body?.bytes() ?: return@use null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
      }
    }.getOrNull() ?: return@withContext null

    val result = CachedMapTile(
      bitmap = bitmap,
      pinFractionX = frac.first,
      pinFractionY = frac.second,
    )
    tileCache.put(cacheKey, result)
    result
  }

  fun clearMapTileCache() {
    tileCache.evictAll()
  }

  fun openInGoogleMaps(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String,
  ) {
    val safeLabel = label.ifBlank { formatCoords(latitude, longitude) }
    val geoUri = Uri.parse(
      "geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(safeLabel)})",
    )
    val googleMapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
      setPackage("com.google.android.apps.maps")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(googleMapsIntent) }.isSuccess) return

    val genericGeoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(genericGeoIntent) }.isSuccess) return

    val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
    runCatching {
      context.startActivity(
        Intent(Intent.ACTION_VIEW, webUri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
      )
    }
  }

  fun formatCoords(latitude: Double, longitude: Double): String {
    return String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
  }
}
