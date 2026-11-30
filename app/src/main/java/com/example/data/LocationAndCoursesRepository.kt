package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Looper
import android.util.Log
import com.example.BuildConfig
import com.example.model.NearbyCourse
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
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val LOC_TAG = "LocationCoursesRepo"
private const val METERS_TO_YARDS = 1.0936133
private const val METERS_TO_MILES = 0.0006213712

data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class GeodesicShotMetrics(
    val distanceYards: Double,
    val offlineYards: Double,
    val shotBearingDeg: Double,
)

class LocationAndCoursesRepository(
    private val context: Context,
) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @SuppressLint("MissingPermission")
    suspend fun getCurrentGpsFix(): Result<GpsFix> = runCatching {
        val cts = CancellationTokenSource()
        val fresh = runCatching {
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
        }.getOrNull()

        val loc = fresh ?: fusedClient.lastLocation.await()
            ?: throw IllegalStateException(
                "Unable to get a GPS fix yet. Make sure Location is enabled on your device and try again.",
            )

        GpsFix(
            latitude = loc.latitude,
            longitude = loc.longitude,
            accuracyMeters = loc.accuracy.coerceAtLeast(0f),
            timestampMs = System.currentTimeMillis(),
        )
    }

    @SuppressLint("MissingPermission")
    fun observeLiveGps(): Flow<GpsFix> = callbackFlow {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    GpsFix(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        accuracyMeters = loc.accuracy.coerceAtLeast(0f),
                        timestampMs = System.currentTimeMillis(),
                    ),
                )
            }
        }
        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }

    /**
     * Streams live compass azimuth in degrees [0, 360) from hardware rotation vector sensor
     * so golfers can align their driving range target line with their phone's actual direction.
     */
    fun observeCompassHeading(): Flow<Float?> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensorManager == null || rotationSensor == null) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val azimuthDeg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                trySend(azimuthDeg)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    /**
     * Discovers real nearby golf courses and driving ranges around the user's current GPS location.
     * Uses Google Places API (New) when MAPS_API_KEY is configured, and falls back to live
     * OpenStreetMap Overpass queries if Places API is unavailable or key is unset.
     */
    suspend fun searchNearbyCoursesAndRanges(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = 15_000,
    ): Result<List<NearbyCourse>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = BuildConfig.MAPS_API_KEY
            val hasMapsKey = apiKey.isNotBlank() && apiKey != "YOUR_GOOGLE_MAPS_API_KEY"

            if (hasMapsKey) {
                val googleResults = runCatching {
                    queryGooglePlacesNearby(latitude, longitude, radiusMeters, apiKey)
                }.onFailure {
                    Log.w(LOC_TAG, "Google Places search failed, falling back to OpenStreetMap live query", it)
                }.getOrNull()

                if (!googleResults.isNullOrEmpty()) {
                    return@runCatching googleResults
                }
            }

            queryOverpassNearby(latitude, longitude, radiusMeters)
        }
    }

    private fun queryGooglePlacesNearby(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        apiKey: String,
    ): List<NearbyCourse> {
        val bodyJson = JSONObject().apply {
            put("textQuery", "golf course driving range")
            put("maxResultCount", 20)
            put(
                "locationBias",
                JSONObject().apply {
                    put(
                        "circle",
                        JSONObject().apply {
                            put(
                                "center",
                                JSONObject().apply {
                                    put("latitude", latitude)
                                    put("longitude", longitude)
                                },
                            )
                            put("radius", radiusMeters.toDouble())
                        },
                    )
                },
            )
        }

        val request = Request.Builder()
            .url("https://places.googleapis.com/v1/places:searchText")
            .addHeader("X-Goog-Api-Key", apiKey)
            .addHeader(
                "X-Goog-FieldMask",
                "places.id,places.displayName,places.formattedAddress,places.location,places.rating,places.types",
            )
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Google Places API returned HTTP ${response.code}")
            }
            val raw = response.body?.string().orEmpty()
            val root = JSONObject(raw)
            val places = root.optJSONArray("places") ?: JSONArray()
            val list = mutableListOf<NearbyCourse>()
            for (i in 0 until places.length()) {
                val p = places.getJSONObject(i)
                val locObj = p.optJSONObject("location") ?: continue
                val lat = locObj.optDouble("latitude", Double.NaN)
                val lng = locObj.optDouble("longitude", Double.NaN)
                if (lat.isNaN() || lng.isNaN()) continue
                val name = p.optJSONObject("displayName")?.optString("text").orEmpty().trim()
                if (name.isBlank()) continue
                val address = p.optString("formattedAddress", "")
                val rating = if (p.has("rating")) p.optDouble("rating") else null
                val distMiles = distanceMeters(latitude, longitude, lat, lng) * METERS_TO_MILES
                val isRange = name.contains("range", ignoreCase = true) ||
                    name.contains("topgolf", ignoreCase = true) ||
                    name.contains("practice", ignoreCase = true)
                list.add(
                    NearbyCourse(
                        id = p.optString("id", "gp_$i"),
                        name = name,
                        latitude = lat,
                        longitude = lng,
                        address = address,
                        isDrivingRange = isRange,
                        distanceMiles = distMiles,
                        rating = rating,
                        sourceLabel = "Google Places",
                    ),
                )
            }
            return list.sortedBy { it.distanceMiles }
        }
    }

    private fun queryOverpassNearby(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
    ): List<NearbyCourse> {
        val query = """
            [out:json][timeout:18];
            (
              node["leisure"="golf_course"](around:$radiusMeters,$latitude,$longitude);
              way["leisure"="golf_course"](around:$radiusMeters,$latitude,$longitude);
              relation["leisure"="golf_course"](around:$radiusMeters,$latitude,$longitude);
              node["golf"="driving_range"](around:$radiusMeters,$latitude,$longitude);
              way["golf"="driving_range"](around:$radiusMeters,$latitude,$longitude);
              node["sport"="golf"]["name"](around:$radiusMeters,$latitude,$longitude);
              way["sport"="golf"]["name"](around:$radiusMeters,$latitude,$longitude);
            );
            out center 25;
        """.trimIndent()

        val encoded = "data=" + URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder()
            .url("https://overpass-api.de/api/interpreter")
            .addHeader("User-Agent", "SwingPlaneAndroid/1.0")
            .post(encoded.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Nearby course lookup failed (HTTP ${response.code}).")
            }
            val raw = response.body?.string().orEmpty()
            val root = JSONObject(raw)
            val elements = root.optJSONArray("elements") ?: JSONArray()
            val seenNames = mutableSetOf<String>()
            val results = mutableListOf<NearbyCourse>()

            for (i in 0 until elements.length()) {
                val el = elements.getJSONObject(i)
                val tags = el.optJSONObject("tags") ?: continue
                val name = tags.optString("name", "").trim()
                if (name.isBlank()) continue
                val normKey = name.lowercase()
                if (!seenNames.add(normKey)) continue

                val center = el.optJSONObject("center")
                val lat = when {
                    el.has("lat") -> el.optDouble("lat", Double.NaN)
                    center != null -> center.optDouble("lat", Double.NaN)
                    else -> Double.NaN
                }
                val lng = when {
                    el.has("lon") -> el.optDouble("lon", Double.NaN)
                    center != null -> center.optDouble("lon", Double.NaN)
                    else -> Double.NaN
                }
                if (lat.isNaN() || lng.isNaN()) continue

                val street = tags.optString("addr:street", "").trim()
                val city = tags.optString("addr:city", "").trim()
                val address = listOf(street, city).filter { it.isNotBlank() }.joinToString(", ")
                val isRange = tags.optString("golf") == "driving_range" ||
                    name.contains("range", ignoreCase = true) ||
                    name.contains("practice", ignoreCase = true) ||
                    name.contains("topgolf", ignoreCase = true)

                val distMiles = distanceMeters(latitude, longitude, lat, lng) * METERS_TO_MILES
                results.add(
                    NearbyCourse(
                        id = "osm_${el.optLong("id", i.toLong())}",
                        name = name,
                        latitude = lat,
                        longitude = lng,
                        address = address,
                        isDrivingRange = isRange,
                        distanceMiles = distMiles,
                        rating = null,
                        sourceLabel = "OpenStreetMap Live",
                    ),
                )
            }
            return results.sortedBy { it.distanceMiles }
        }
    }

    companion object {
        fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            val out = FloatArray(2)
            Location.distanceBetween(lat1, lng1, lat2, lng2, out)
            return out[0].toDouble()
        }

        fun computeShotMetrics(
            teeLat: Double,
            teeLng: Double,
            landingLat: Double,
            landingLng: Double,
            targetBearingDeg: Double? = null,
        ): GeodesicShotMetrics {
            val out = FloatArray(2)
            Location.distanceBetween(teeLat, teeLng, landingLat, landingLng, out)
            val distYards = out[0].toDouble() * METERS_TO_YARDS
            val shotBearing = ((out[1].toDouble()) + 360.0) % 360.0

            val offlineYards = if (targetBearingDeg != null) {
                var deltaDeg = (shotBearing - targetBearingDeg + 540.0) % 360.0 - 180.0
                if (deltaDeg < -180.0) deltaDeg += 360.0
                distYards * sin(deltaDeg * PI / 180.0)
            } else {
                0.0
            }

            return GeodesicShotMetrics(
                distanceYards = distYards,
                offlineYards = offlineYards,
                shotBearingDeg = shotBearing,
            )
        }

        fun destinationPoint(
            startLat: Double,
            startLng: Double,
            bearingDeg: Double,
            distanceYards: Double,
        ): Pair<Double, Double> {
            val earthRadiusMeters = 6_371_000.0
            val distMeters = distanceYards / METERS_TO_YARDS
            val angDist = distMeters / earthRadiusMeters
            val brng = bearingDeg * PI / 180.0
            val lat1 = startLat * PI / 180.0
            val lng1 = startLng * PI / 180.0

            val lat2 = kotlin.math.asin(
                sin(lat1) * cos(angDist) + cos(lat1) * sin(angDist) * cos(brng),
            )
            val lng2 = lng1 + kotlin.math.atan2(
                sin(brng) * sin(angDist) * cos(lat1),
                cos(angDist) - sin(lat1) * sin(lat2),
            )
            return (lat2 * 180.0 / PI) to (lng2 * 180.0 / PI)
        }
    }
}
