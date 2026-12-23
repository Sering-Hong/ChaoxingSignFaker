package org.aquamarine5.brainspark.chaoxingsignfaker.utilities

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.alibaba.fastjson2.JSON
import com.alibaba.fastjson2.JSONObject
import com.baidu.mapapi.SDKInitializer
import com.baidu.mapapi.model.LatLng
import com.baidu.mapapi.search.core.SearchResult
import com.baidu.mapapi.search.poi.OnGetPoiSearchResultListener
import com.baidu.mapapi.search.poi.PoiCitySearchOption
import com.baidu.mapapi.search.poi.PoiDetailResult
import com.baidu.mapapi.search.poi.PoiDetailSearchResult
import com.baidu.mapapi.search.poi.PoiIndoorResult
import com.baidu.mapapi.search.poi.PoiNearbySearchOption
import com.baidu.mapapi.search.poi.PoiResult
import com.baidu.mapapi.search.poi.PoiSearch
import com.baidu.mapapi.search.sug.OnGetSuggestionResultListener
import com.baidu.mapapi.search.sug.SuggestionSearch
import com.baidu.mapapi.search.sug.SuggestionSearchOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLocation
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

enum class PlaceSearchSource {
    FAVORITE,
    COORDINATE,
    BAIDU_SUG,
    BAIDU_POI,
    NOMINATIM,
    PHOTON,
    ANDROID_GEOCODER
}

data class PlaceSearchItem(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val source: PlaceSearchSource,
    val distanceMeters: Double? = null
)

data class PlaceSearchOutcome(
    val items: List<PlaceSearchItem>,
    val warningMessage: String? = null,
    val isOnlineSucceeded: Boolean = true
)

object ChaoxingPlaceSearchHelper {
    const val LOCATION_MODE_PICK = 0
    const val LOCATION_MODE_PREFERRED = 1
    const val LOCATION_MODE_CURRENT_GPS = 2

    private const val BAIDU_TIMEOUT_MS = 4500L
    private const val GEOCODER_TIMEOUT_MS = 4000L
    private const val GPS_CURRENT_TIMEOUT_MS = 5000L
    private const val RECENT_LOCATION_MAX_AGE_MS = 5 * 60 * 1000L
    private const val MAX_SEARCH_HISTORY = 10
    private const val USER_AGENT = "ChaoxingSignFaker/1.20 (Android)"
    private val NORMALIZE_NAME_REGEX = Regex("\\s+")

    private val mainHandler = Handler(Looper.getMainLooper())

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    private data class ProviderResult(
        val items: List<PlaceSearchItem>,
        val isSucceeded: Boolean
    )

    suspend fun search(
        context: Context,
        rawQuery: String,
        favorites: List<ChaoxingLocation>,
        nearLat: Double? = null,
        nearLng: Double? = null,
        cityHint: String? = null
    ): PlaceSearchOutcome {
        val query = rawQuery.trim()
        if (query.isEmpty()) return PlaceSearchOutcome(emptyList())

        val favoriteMatches = favorites.filter { loc ->
            loc.label.contains(query, ignoreCase = true) ||
                loc.address.contains(query, ignoreCase = true)
        }.map { loc ->
            PlaceSearchItem(
                name = loc.label.ifBlank { loc.address.ifBlank { "收藏位置" } },
                address = loc.address.ifBlank { loc.label },
                latitude = loc.latitude,
                longitude = loc.longitude,
                source = PlaceSearchSource.FAVORITE,
                distanceMeters = calculateDistance(loc.latitude, loc.longitude, nearLat, nearLng)
            )
        }

        val parsedCoord = CoordTransformHelper.tryParseCoordinatePair(query)
        if (parsedCoord != null) {
            val (lat, lng) = parsedCoord
            val coordItem = PlaceSearchItem(
                name = String.format(Locale.US, "%.6f, %.6f", lat, lng),
                address = "直接坐标定位 (BD-09)",
                latitude = lat,
                longitude = lng,
                source = PlaceSearchSource.COORDINATE,
                distanceMeters = calculateDistance(lat, lng, nearLat, nearLng)
            )
            return PlaceSearchOutcome(
                items = deduplicateItems(listOf(coordItem) + favoriteMatches),
                warningMessage = null,
                isOnlineSucceeded = true
            )
        }

        val onlineResults = mutableListOf<PlaceSearchItem>()
        var isAnyOnlineSucceeded = false

        val sugResult = searchBaiduSuggestion(context, query, nearLat, nearLng, cityHint)
        if (sugResult.isSucceeded) {
            isAnyOnlineSucceeded = true
            onlineResults.addAll(sugResult.items)
        }

        if (!sugResult.isSucceeded || onlineResults.size < 3) {
            val poiResult = searchBaiduPoi(context, query, nearLat, nearLng, cityHint)
            if (poiResult.isSucceeded) {
                isAnyOnlineSucceeded = true
                onlineResults.addAll(poiResult.items)
            }
        }

        if (onlineResults.isEmpty()) {
            val nominatimResult = searchNominatim(query, nearLat, nearLng)
            if (nominatimResult.isSucceeded) {
                isAnyOnlineSucceeded = true
                onlineResults.addAll(nominatimResult.items)
            }

            if (!nominatimResult.isSucceeded || onlineResults.size < 3) {
                val photonResult = searchPhoton(query, nearLat, nearLng)
                if (photonResult.isSucceeded) {
                    isAnyOnlineSucceeded = true
                    onlineResults.addAll(photonResult.items)
                }
            }

            if (onlineResults.isEmpty()) {
                val geocoderResult = searchAndroidGeocoder(context, query, nearLat, nearLng)
                if (geocoderResult.isSucceeded) {
                    isAnyOnlineSucceeded = true
                    onlineResults.addAll(geocoderResult.items)
                }
            }
        }

        val merged = deduplicateItems(favoriteMatches + onlineResults)
        return if (!isAnyOnlineSucceeded) {
            PlaceSearchOutcome(
                items = merged,
                warningMessage = "在线搜索暂时不可用，已展示本地收藏匹配",
                isOnlineSucceeded = false
            )
        } else {
            PlaceSearchOutcome(
                items = merged,
                warningMessage = null,
                isOnlineSucceeded = true
            )
        }
    }

    suspend fun reverseGeocodeFallback(
        context: Context,
        bdLat: Double,
        bdLng: Double
    ): String? {
        if (!Geocoder.isPresent()) return null
        if (!CoordTransformHelper.isValidCoordinates(bdLat, bdLng)) return null
        val (wgsLat, wgsLng) = CoordTransformHelper.bd09ToWgs84(bdLat, bdLng)
        if (!CoordTransformHelper.isValidCoordinates(wgsLat, wgsLng)) return null
        return withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val geocoder = Geocoder(context, Locale.CHINA)
                    val addresses = fetchReverseAddresses(geocoder, wgsLat, wgsLng)
                    addresses.firstOrNull()?.let { formatChineseAddress(it) }
                        ?.takeIf { it.isNotBlank() }
                }.getOrElse { throwable ->
                    if (throwable is CancellationException) throw throwable
                    null
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getSystemFallbackLocation(context: Context): Pair<Double, Double>? {
        val isFineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val isCoarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!isFineGranted && !isCoarseGranted) return null

        val locationManager =
            context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        val bestLastKnown = providers.mapNotNull { provider ->
            runCatching {
                locationManager.getLastKnownLocation(provider)
            }.getOrElse { throwable ->
                if (throwable is CancellationException) throw throwable
                null
            }
        }.filter { isValidLocation(it) }
            .maxByOrNull { it.time }

        if (bestLastKnown != null &&
            System.currentTimeMillis() - bestLastKnown.time <= RECENT_LOCATION_MAX_AGE_MS
        ) {
            return CoordTransformHelper.wgs84ToBd09(bestLastKnown.latitude, bestLastKnown.longitude)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = selectActiveProvider(locationManager, isFineGranted)
            if (activeProvider != null) {
                val freshLocation = withTimeoutOrNull(GPS_CURRENT_TIMEOUT_MS) {
                    requestCurrentLocationApi30(context, locationManager, activeProvider)
                }
                if (freshLocation != null && isValidLocation(freshLocation)) {
                    return CoordTransformHelper.wgs84ToBd09(
                        freshLocation.latitude,
                        freshLocation.longitude
                    )
                }
            }
        }

        return bestLastKnown?.let {
            CoordTransformHelper.wgs84ToBd09(it.latitude, it.longitude)
        }
    }

    suspend fun saveSearchHistory(context: Context, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        context.chaoxingDataStore.updateData { dataStore ->
            val updated = buildList {
                add(trimmed)
                dataStore.recentLocationSearchesList.forEach { existing ->
                    if (!existing.equals(trimmed, ignoreCase = true) && size < MAX_SEARCH_HISTORY) {
                        add(existing)
                    }
                }
            }
            dataStore.toBuilder()
                .clearRecentLocationSearches()
                .addAllRecentLocationSearches(updated)
                .build()
        }
    }

    suspend fun removeSearchHistory(context: Context, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        context.chaoxingDataStore.updateData { dataStore ->
            val updated = dataStore.recentLocationSearchesList.filterNot {
                it.equals(trimmed, ignoreCase = true)
            }
            dataStore.toBuilder()
                .clearRecentLocationSearches()
                .addAllRecentLocationSearches(updated)
                .build()
        }
    }

    suspend fun clearSearchHistory(context: Context) {
        context.chaoxingDataStore.updateData { dataStore ->
            dataStore.toBuilder()
                .clearRecentLocationSearches()
                .build()
        }
    }

    suspend fun savePreferredLocation(
        context: Context,
        location: ChaoxingLocation,
        mode: Int = LOCATION_MODE_PREFERRED
    ) {
        context.chaoxingDataStore.updateData { dataStore ->
            dataStore.toBuilder()
                .setPreferredLocation(location)
                .setPreferences(
                    dataStore.preferences.toBuilder()
                        .setPreferredLocationMode(mode)
                        .build()
                )
                .build()
        }
    }

    suspend fun setLocationMode(context: Context, mode: Int) {
        context.chaoxingDataStore.updateData { dataStore ->
            dataStore.toBuilder()
                .setPreferences(
                    dataStore.preferences.toBuilder()
                        .setPreferredLocationMode(mode)
                        .build()
                )
                .build()
        }
    }

    private suspend fun searchBaiduSuggestion(
        context: Context,
        query: String,
        nearLat: Double?,
        nearLng: Double?,
        cityHint: String?
    ): ProviderResult {
        val resolvedCity = cityHint?.trim()?.takeIf { it.isNotEmpty() } ?: "全国"
        val primary = executeBaiduSuggestion(context, query, resolvedCity, nearLat, nearLng)
        if (!primary.isSucceeded || primary.items.isNotEmpty() || resolvedCity == "全国") {
            return primary
        }
        val nationwide = executeBaiduSuggestion(context, query, "全国", nearLat, nearLng)
        return if (nationwide.items.isNotEmpty() || nationwide.isSucceeded) nationwide else primary
    }

    private suspend fun executeBaiduSuggestion(
        context: Context,
        query: String,
        city: String,
        nearLat: Double?,
        nearLng: Double?
    ): ProviderResult {
        return withTimeoutOrNull(BAIDU_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                ensureBaiduSdkInitialized(context)
                suspendCancellableCoroutine { continuation ->
                    val isDestroyed = AtomicBoolean(false)
                    val searchInstance = runCatching {
                        SuggestionSearch.newInstance()
                    }.getOrElse { throwable ->
                        if (throwable is CancellationException) throw throwable
                        null
                    }
                    if (searchInstance == null) {
                        if (continuation.isActive) {
                            continuation.resume(ProviderResult(emptyList(), isSucceeded = false))
                        }
                        return@suspendCancellableCoroutine
                    }

                    fun destroySafely() {
                        if (isDestroyed.compareAndSet(false, true)) {
                            val releaseAction = {
                                runCatching { searchInstance.destroy() }
                                Unit
                            }
                            if (Looper.myLooper() == Looper.getMainLooper()) {
                                releaseAction()
                            } else {
                                mainHandler.post(releaseAction)
                            }
                        }
                    }

                    continuation.invokeOnCancellation {
                        destroySafely()
                    }

                    searchInstance.setOnGetSuggestionResultListener(
                        OnGetSuggestionResultListener { result ->
                            destroySafely()
                            if (!continuation.isActive) return@OnGetSuggestionResultListener
                            if (result == null || result.error != SearchResult.ERRORNO.NO_ERROR) {
                                continuation.resume(ProviderResult(emptyList(), isSucceeded = false))
                                return@OnGetSuggestionResultListener
                            }
                            val items = result.allSuggestions.orEmpty().mapNotNull { info ->
                                val pt = info.pt ?: return@mapNotNull null
                                if (!CoordTransformHelper.isValidCoordinates(pt.latitude, pt.longitude)) {
                                    return@mapNotNull null
                                }
                                val name = info.key?.trim().orEmpty().ifBlank { query }
                                val address = joinDistinctAddressParts(
                                    listOf(info.city, info.district, info.address)
                                ).ifBlank { name }
                                PlaceSearchItem(
                                    name = name,
                                    address = address,
                                    latitude = pt.latitude,
                                    longitude = pt.longitude,
                                    source = PlaceSearchSource.BAIDU_SUG,
                                    distanceMeters = calculateDistance(
                                        pt.latitude,
                                        pt.longitude,
                                        nearLat,
                                        nearLng
                                    )
                                )
                            }
                            continuation.resume(ProviderResult(items, isSucceeded = true))
                        }
                    )

                    val isRequestSent = runCatching {
                        searchInstance.requestSuggestion(
                            SuggestionSearchOption()
                                .keyword(query)
                                .city(city)
                        )
                    }.getOrElse { throwable ->
                        if (throwable is CancellationException) {
                            destroySafely()
                            throw throwable
                        }
                        false
                    }

                    if (!isRequestSent) {
                        destroySafely()
                        if (continuation.isActive) {
                            continuation.resume(ProviderResult(emptyList(), isSucceeded = false))
                        }
                    }
                }
            }
        } ?: ProviderResult(emptyList(), isSucceeded = false)
    }

    private suspend fun searchBaiduPoi(
        context: Context,
        query: String,
        nearLat: Double?,
        nearLng: Double?,
        cityHint: String?
    ): ProviderResult {
        return withTimeoutOrNull(BAIDU_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                ensureBaiduSdkInitialized(context)
                suspendCancellableCoroutine { continuation ->
                    val isDestroyed = AtomicBoolean(false)
                    val poiSearch = runCatching {
                        PoiSearch.newInstance()
                    }.getOrElse { throwable ->
                        if (throwable is CancellationException) throw throwable
                        null
                    }
                    if (poiSearch == null) {
                        if (continuation.isActive) {
                            continuation.resume(ProviderResult(emptyList(), isSucceeded = false))
                        }
                        return@suspendCancellableCoroutine
                    }

                    fun destroySafely() {
                        if (isDestroyed.compareAndSet(false, true)) {
                            val releaseAction = {
                                runCatching { poiSearch.destroy() }
                                Unit
                            }
                            if (Looper.myLooper() == Looper.getMainLooper()) {
                                releaseAction()
                            } else {
                                mainHandler.post(releaseAction)
                            }
                        }
                    }

                    continuation.invokeOnCancellation {
                        destroySafely()
                    }

                    poiSearch.setOnGetPoiSearchResultListener(object : OnGetPoiSearchResultListener {
                        override fun onGetPoiResult(result: PoiResult?) {
                            destroySafely()
                            if (!continuation.isActive) return
                            if (result == null || result.error != SearchResult.ERRORNO.NO_ERROR) {
                                continuation.resume(ProviderResult(emptyList(), isSucceeded = false))
                                return
                            }
                            val items = result.allPoi.orEmpty().mapNotNull { poi ->
                                val location = poi.location ?: return@mapNotNull null
                                if (!CoordTransformHelper.isValidCoordinates(location.latitude, location.longitude)) {
                                    return@mapNotNull null
                                }
                                val name = poi.name?.trim().orEmpty().ifBlank { query }
                                val address = joinDistinctAddressParts(
                                    listOf(poi.city, poi.area, poi.address)
                                ).ifBlank { name }
                                PlaceSearchItem(
                                    name = name,
                                    address = address,
                                    latitude = location.latitude,
                                    longitude = location.longitude,
                                    source = PlaceSearchSource.BAIDU_POI,
                                    distanceMeters = calculateDistance(
                                        location.latitude,
                                        location.longitude,
                                        nearLat,
                                        nearLng
                                    )
                                )
                            }
                            continuation.resume(ProviderResult(items, isSucceeded = true))
                        }

                        @Suppress("OVERRIDE_DEPRECATION")
                        override fun onGetPoiDetailResult(result: PoiDetailResult?) {
                        }

                        override fun onGetPoiDetailResult(result: PoiDetailSearchResult?) {
                        }

                        override fun onGetPoiIndoorResult(result: PoiIndoorResult?) {
                        }
                    })

                    val isRequestSent = runCatching {
                        if (nearLat != null && nearLng != null) {
                            poiSearch.searchNearby(
                                PoiNearbySearchOption()
                                    .location(LatLng(nearLat, nearLng))
                                    .radius(50000)
                                    .keyword(query)
                                    .pageNum(0)
                                    .pageCapacity(10)
                            )
                        } else {
                            val city = cityHint?.trim()?.takeIf { it.isNotEmpty() } ?: "北京"
                            poiSearch.searchInCity(
                                PoiCitySearchOption()
                                    .city(city)
                                    .keyword(query)
                                    .pageNum(0)
                                    .pageCapacity(10)
                            )
                        }
                    }.getOrElse { throwable ->
                        if (throwable is CancellationException) {
                            destroySafely()
                            throw throwable
                        }
                        false
                    }

                    if (!isRequestSent) {
                        destroySafely()
                        if (continuation.isActive) {
                            continuation.resume(ProviderResult(emptyList(), isSucceeded = false))
                        }
                    }
                }
            }
        } ?: ProviderResult(emptyList(), isSucceeded = false)
    }

    private suspend fun searchNominatim(
        query: String,
        nearLat: Double?,
        nearLng: Double?
    ): ProviderResult = withContext(Dispatchers.IO) {
        runCatching {
            val urlBuilder = HttpUrl.Builder()
                .scheme("https")
                .host("nominatim.openstreetmap.org")
                .addPathSegment("search")
                .addQueryParameter("q", query)
                .addQueryParameter("format", "jsonv2")
                .addQueryParameter("addressdetails", "1")
                .addQueryParameter("limit", "8")
                .addQueryParameter("accept-language", "zh-CN,zh;q=0.9")

            if (nearLat != null && nearLng != null) {
                val (wgsLat, wgsLng) = CoordTransformHelper.bd09ToWgs84(nearLat, nearLng)
                val delta = 0.5
                val left = (wgsLng - delta).coerceIn(-180.0, 180.0)
                val right = (wgsLng + delta).coerceIn(-180.0, 180.0)
                val top = (wgsLat + delta).coerceIn(-90.0, 90.0)
                val bottom = (wgsLat - delta).coerceIn(-90.0, 90.0)
                urlBuilder.addQueryParameter(
                    "viewbox",
                    String.format(Locale.US, "%.6f,%.6f,%.6f,%.6f", left, top, right, bottom)
                )
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@use ProviderResult(emptyList(), isSucceeded = false)
                }
                val body = response.body.string()
                val array = JSON.parseArray(body)
                    ?: return@use ProviderResult(emptyList(), isSucceeded = true)
                val items = buildList {
                    for (index in 0 until array.size) {
                        val obj = array.getJSONObject(index) ?: continue
                        val wgsLat = obj.getString("lat")?.toDoubleOrNull() ?: continue
                        val wgsLng = obj.getString("lon")?.toDoubleOrNull() ?: continue
                        if (!CoordTransformHelper.isValidCoordinates(wgsLat, wgsLng)) continue
                        val (bdLat, bdLng) = CoordTransformHelper.wgs84ToBd09(wgsLat, wgsLng)
                        if (!CoordTransformHelper.isValidCoordinates(bdLat, bdLng)) continue
                        val displayName = obj.getString("display_name")?.trim().orEmpty()
                        val rawName = obj.getString("name")?.trim().orEmpty()
                        val name = rawName.ifBlank {
                            displayName.substringBefore(",").trim()
                        }.ifBlank { query }
                        val address = formatNominatimAddress(
                            obj.getJSONObject("address"),
                            displayName
                        ).ifBlank { name }
                        add(
                            PlaceSearchItem(
                                name = name,
                                address = address,
                                latitude = bdLat,
                                longitude = bdLng,
                                source = PlaceSearchSource.NOMINATIM,
                                distanceMeters = calculateDistance(bdLat, bdLng, nearLat, nearLng)
                            )
                        )
                    }
                }
                ProviderResult(items, isSucceeded = true)
            }
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            ProviderResult(emptyList(), isSucceeded = false)
        }
    }

    private suspend fun searchPhoton(
        query: String,
        nearLat: Double?,
        nearLng: Double?
    ): ProviderResult = withContext(Dispatchers.IO) {
        runCatching {
            val urlBuilder = HttpUrl.Builder()
                .scheme("https")
                .host("photon.komoot.io")
                .addPathSegment("api")
                .addQueryParameter("q", query)
                .addQueryParameter("limit", "8")

            if (nearLat != null && nearLng != null) {
                val (wgsLat, wgsLng) = CoordTransformHelper.bd09ToWgs84(nearLat, nearLng)
                urlBuilder.addQueryParameter("lat", String.format(Locale.US, "%.6f", wgsLat))
                urlBuilder.addQueryParameter("lon", String.format(Locale.US, "%.6f", wgsLng))
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@use ProviderResult(emptyList(), isSucceeded = false)
                }
                val body = response.body.string()
                val root = JSON.parseObject(body)
                    ?: return@use ProviderResult(emptyList(), isSucceeded = true)
                val features = root.getJSONArray("features")
                    ?: return@use ProviderResult(emptyList(), isSucceeded = true)
                val items = buildList {
                    for (index in 0 until features.size) {
                        val feature = features.getJSONObject(index) ?: continue
                        val geometry = feature.getJSONObject("geometry") ?: continue
                        val coords = geometry.getJSONArray("coordinates") ?: continue
                        if (coords.size < 2) continue
                        val wgsLng = coords.getDouble(0) ?: continue
                        val wgsLat = coords.getDouble(1) ?: continue
                        if (!CoordTransformHelper.isValidCoordinates(wgsLat, wgsLng)) continue
                        val (bdLat, bdLng) = CoordTransformHelper.wgs84ToBd09(wgsLat, wgsLng)
                        if (!CoordTransformHelper.isValidCoordinates(bdLat, bdLng)) continue
                        val props = feature.getJSONObject("properties")
                        val rawName = props?.getString("name")?.trim().orEmpty()
                        val street = joinDistinctAddressParts(
                            listOf(props?.getString("street"), props?.getString("housenumber"))
                        )
                        val address = joinDistinctAddressParts(
                            listOf(
                                props?.getString("state"),
                                props?.getString("city"),
                                props?.getString("county"),
                                props?.getString("district"),
                                street
                            )
                        )
                        val name = rawName.ifBlank { street }.ifBlank { address }.ifBlank { query }
                        add(
                            PlaceSearchItem(
                                name = name,
                                address = address.ifBlank { name },
                                latitude = bdLat,
                                longitude = bdLng,
                                source = PlaceSearchSource.PHOTON,
                                distanceMeters = calculateDistance(bdLat, bdLng, nearLat, nearLng)
                            )
                        )
                    }
                }
                ProviderResult(items, isSucceeded = true)
            }
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            ProviderResult(emptyList(), isSucceeded = false)
        }
    }

    private suspend fun searchAndroidGeocoder(
        context: Context,
        query: String,
        nearLat: Double?,
        nearLng: Double?
    ): ProviderResult {
        if (!Geocoder.isPresent()) return ProviderResult(emptyList(), isSucceeded = false)
        return withTimeoutOrNull(BAIDU_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val geocoder = Geocoder(context, Locale.CHINA)
                    val addresses = fetchForwardAddresses(geocoder, query, 6)
                        ?: return@runCatching ProviderResult(emptyList(), isSucceeded = false)
                    val items = addresses.mapNotNull { addr ->
                        if (!addr.hasLatitude() || !addr.hasLongitude()) return@mapNotNull null
                        if (!CoordTransformHelper.isValidCoordinates(addr.latitude, addr.longitude)) {
                            return@mapNotNull null
                        }
                        val (bdLat, bdLng) = CoordTransformHelper.wgs84ToBd09(
                            addr.latitude,
                            addr.longitude
                        )
                        if (!CoordTransformHelper.isValidCoordinates(bdLat, bdLng)) {
                            return@mapNotNull null
                        }
                        val formattedAddress = formatChineseAddress(addr)
                        val name = addr.featureName?.trim()?.takeIf { it.isNotEmpty() }
                            ?: addr.thoroughfare?.trim()?.takeIf { it.isNotEmpty() }
                            ?: formattedAddress.ifBlank { query }
                        PlaceSearchItem(
                            name = name,
                            address = formattedAddress.ifBlank { name },
                            latitude = bdLat,
                            longitude = bdLng,
                            source = PlaceSearchSource.ANDROID_GEOCODER,
                            distanceMeters = calculateDistance(bdLat, bdLng, nearLat, nearLng)
                        )
                    }
                    ProviderResult(items, isSucceeded = true)
                }.getOrElse { throwable ->
                    if (throwable is CancellationException) throw throwable
                    ProviderResult(emptyList(), isSucceeded = false)
                }
            }
        } ?: ProviderResult(emptyList(), isSucceeded = false)
    }

    private suspend fun fetchForwardAddresses(
        geocoder: Geocoder,
        query: String,
        maxResults: Int
    ): List<Address>? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocationName(
                    query,
                    maxResults,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (continuation.isActive) {
                                continuation.resume(addresses)
                            }
                        }

                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) {
                                continuation.resume(null)
                            }
                        }
                    }
                )
            }
        }
        @Suppress("DEPRECATION")
        return geocoder.getFromLocationName(query, maxResults)
    }

    private suspend fun fetchReverseAddresses(
        geocoder: Geocoder,
        wgsLat: Double,
        wgsLng: Double
    ): List<Address> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(
                    wgsLat,
                    wgsLng,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (continuation.isActive) {
                                continuation.resume(addresses)
                            }
                        }

                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) {
                                continuation.resume(emptyList())
                            }
                        }
                    }
                )
            }
        }
        @Suppress("DEPRECATION")
        return geocoder.getFromLocation(wgsLat, wgsLng, 1).orEmpty()
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestCurrentLocationApi30(
        context: Context,
        locationManager: LocationManager,
        provider: String
    ): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation {
                runCatching { signal.cancel() }
            }
            runCatching {
                locationManager.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { location ->
                    if (continuation.isActive) {
                        continuation.resume(location)
                    }
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        }
    }

    private fun selectActiveProvider(
        locationManager: LocationManager,
        isFineGranted: Boolean
    ): String? {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (isFineGranted) {
                add(LocationManager.GPS_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }
        return candidates.firstOrNull { provider ->
            runCatching {
                locationManager.isProviderEnabled(provider)
            }.getOrDefault(false)
        }
    }

    private fun isValidLocation(location: Location): Boolean =
        CoordTransformHelper.isValidCoordinates(location.latitude, location.longitude)

    private fun ensureBaiduSdkInitialized(context: Context) {
        runCatching {
            if (!SDKInitializer.isInitialized()) {
                SDKInitializer.initialize(context.applicationContext)
            }
        }
    }

    private fun formatNominatimAddress(addressObj: JSONObject?, displayName: String): String {
        if (addressObj == null) return displayName
        val parts = listOf(
            addressObj.getString("state") ?: addressObj.getString("province"),
            addressObj.getString("city") ?: addressObj.getString("town") ?: addressObj.getString("county"),
            addressObj.getString("city_district")
                ?: addressObj.getString("district")
                ?: addressObj.getString("suburb"),
            addressObj.getString("road"),
            addressObj.getString("house_number")
        )
        return joinDistinctAddressParts(parts).ifBlank { displayName }
    }

    private fun formatChineseAddress(address: Address): String {
        val parts = listOf(
            address.adminArea,
            address.locality,
            address.subLocality,
            address.thoroughfare,
            address.featureName
        )
        val joined = joinDistinctAddressParts(parts)
        return joined.ifBlank { address.getAddressLine(0)?.trim().orEmpty() }
    }

    private fun joinDistinctAddressParts(rawParts: List<String?>): String {
        val result = StringBuilder()
        rawParts.forEach { raw ->
            val part = raw?.trim().orEmpty()
            if (part.isNotEmpty() && !result.contains(part)) {
                result.append(part)
            }
        }
        return result.toString()
    }

    private fun calculateDistance(
        lat: Double,
        lng: Double,
        nearLat: Double?,
        nearLng: Double?
    ): Double? {
        if (nearLat == null || nearLng == null) return null
        return CoordTransformHelper.distanceMeters(nearLat, nearLng, lat, lng)
    }

    private fun normalizeName(name: String): String =
        name.trim().lowercase(Locale.ROOT).replace(NORMALIZE_NAME_REGEX, "")

    private fun deduplicateItems(items: List<PlaceSearchItem>): List<PlaceSearchItem> {
        val kept = mutableListOf<PlaceSearchItem>()
        for (candidate in items) {
            val normalizedCandidate = normalizeName(candidate.name)
            val isDuplicate = kept.any { existing ->
                val dist = CoordTransformHelper.distanceMeters(
                    existing.latitude,
                    existing.longitude,
                    candidate.latitude,
                    candidate.longitude
                )
                dist <= 25.0 ||
                    (normalizedCandidate.isNotEmpty() &&
                        normalizeName(existing.name) == normalizedCandidate &&
                        dist <= 40.0)
            }
            if (!isDuplicate) {
                kept.add(candidate)
            }
        }
        return kept
    }
}
