/*
 * Copyright (c) 2026, @aquamarine5 (@海蓝色的咕咕鸽). All Rights Reserved.
 * Author: aquamarine5@163.com (Github: https://github.com/aquamarine5) and Brainspark (previously RenegadeCreation)
 * Repository: https://github.com/aquamarine5/ChaoxingSignFaker
 */

package org.aquamarine5.brainspark.chaoxingsignfaker.components

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.baidu.location.BDAbstractLocationListener
import com.baidu.location.BDLocation
import com.baidu.location.LocationClient
import com.baidu.location.LocationClientOption
import com.baidu.mapapi.SDKInitializer
import com.baidu.mapapi.map.BaiduMap
import com.baidu.mapapi.map.BaiduMapOptions
import com.baidu.mapapi.map.BitmapDescriptorFactory
import com.baidu.mapapi.map.MapPoi
import com.baidu.mapapi.map.MapStatus
import com.baidu.mapapi.map.MapStatusUpdateFactory
import com.baidu.mapapi.map.MapView
import com.baidu.mapapi.map.Marker
import com.baidu.mapapi.map.MyLocationData
import com.baidu.mapapi.model.LatLng
import com.baidu.mapapi.search.core.SearchResult
import com.baidu.mapapi.search.geocode.GeoCodeResult
import com.baidu.mapapi.search.geocode.GeoCoder
import com.baidu.mapapi.search.geocode.OnGetGeoCoderResultListener
import com.baidu.mapapi.search.geocode.ReverseGeoCodeOption
import com.baidu.mapapi.search.geocode.ReverseGeoCodeResult
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.aquamarine5.brainspark.chaoxingsignfaker.R
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLocation
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingLocationSignEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CampusLocationTransferHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ChaoxingPlaceSearchHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CoordTransformHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalSnackbarHostState
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.MARKER_BUNDLE_ADDRESS
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.MARKER_BUNDLE_LABEL
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.MARKER_BUNDLE_TYPE
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.MARKER_TITLE_VISIBLE_ZOOM
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.MarkerBundleType
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.PlaceSearchOutcome
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.PlaceSearchSource
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.addFavoriteLocationMarker
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.addOrUpdateLocationMarker
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.chaoxingDataStore
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.displaySnackbar
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.updateMarkerTitlesVisibility
import java.util.Locale
import kotlin.math.max

@Serializable
object FavoriteLocationSettingDestination

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FavoriteLocationSettingComponent(modifier: Modifier = Modifier) {
    val hapticFeedback = LocalHapticFeedback.current
    val snackbarHost = LocalSnackbarHostState.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val dataStoreSnapshot by context.chaoxingDataStore.data.collectAsState(initial = null)
    val recentSearches = dataStoreSnapshot?.recentLocationSearchesList.orEmpty()
    val preferredLocation = dataStoreSnapshot?.takeIf { it.hasPreferredLocation() }?.preferredLocation

    val isInitialized = remember { SDKInitializer.isInitialized() }
    if (!isInitialized) {
        runCatching {
            SDKInitializer.initialize(context.applicationContext)
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
        }
    }

    val locationPermissionsState = rememberMultiplePermissionsState(
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )
    val isAnyLocationPermissionGranted = locationPermissionsState.permissions.any {
        it.status.isGranted
    }
    val isAnyLocationPermissionGrantedState = rememberUpdatedState(isAnyLocationPermissionGranted)

    var isPendingLocateAfterPermission by remember { mutableStateOf(false) }
    var isUserRequestedLocate by remember { mutableStateOf(false) }
    var isSatelliteMap by remember { mutableStateOf(false) }
    var isMarkerTitleVisible by remember { mutableStateOf(true) }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var isShowFavoriteManageDialog by remember { mutableStateOf(false) }
    var isShowManualInputDialog by remember { mutableStateOf(false) }
    var isShowSaveFavoriteDialog by remember { mutableStateOf(false) }
    var isShowTransferDialog by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var searchOutcome by remember { mutableStateOf(PlaceSearchOutcome(emptyList())) }
    var currentCityHint by remember { mutableStateOf<String?>(null) }
    var currentMapCenter by remember { mutableStateOf<LatLng?>(null) }

    var clickedMarker by remember { mutableStateOf<Marker?>(null) }
    var clickedPosition by remember { mutableStateOf<LatLng?>(null) }
    var clickedName by remember { mutableStateOf("") }
    var clickedLabel by remember { mutableStateOf<String?>(null) }

    val favoriteLocations = remember { mutableStateListOf<ChaoxingLocation>() }
    val favoriteLocationMarkers = remember { mutableListOf<Marker>() }

    var reverseRequestId by remember { mutableIntStateOf(0) }
    var pendingReversePosition by remember { mutableStateOf<LatLng?>(null) }
    var isPendingPreserveLabel by remember { mutableStateOf(false) }
    var fallbackLocateJob by remember { mutableStateOf<Job?>(null) }

    val clickPointBitmap = remember {
        BitmapDescriptorFactory.fromResource(R.drawable.ic_geo_alt_fill)
    }
    val starBitmap = remember {
        BitmapDescriptorFactory.fromResource(R.drawable.ic_map_star)
    }

    val locationClient = remember {
        LocationClient(context).apply {
            locOption = LocationClientOption().apply {
                setCoorType("bd09ll")
                setFirstLocType(LocationClientOption.FirstLocType.SPEED_IN_FIRST_LOC)
                setIsNeedAddress(true)
                setNeedNewVersionRgc(true)
            }
        }
    }

    val geoCoder = remember {
        GeoCoder.newInstance()
    }

    val startReverseGeocode: (LatLng, Boolean) -> Unit = { position, isPreserve ->
        val nextRequestId = reverseRequestId + 1
        reverseRequestId = nextRequestId
        pendingReversePosition = position
        isPendingPreserveLabel = isPreserve
        val isSent = runCatching {
            geoCoder.reverseGeoCode(
                ReverseGeoCodeOption()
                    .location(position)
                    .newVersion(1)
                    .pageSize(2)
                    .radius(500)
            )
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            false
        }
        if (!isSent) {
            coroutineScope.launch {
                val fallbackAddr = ChaoxingPlaceSearchHelper.reverseGeocodeFallback(
                    context = context,
                    bdLat = position.latitude,
                    bdLng = position.longitude
                )
                if (reverseRequestId == nextRequestId) {
                    if (!fallbackAddr.isNullOrBlank()) {
                        clickedName = fallbackAddr
                    } else if (clickedName.isBlank() || clickedName == "正在解析地址...") {
                        clickedName = formatCoordinates(position.latitude, position.longitude)
                    }
                }
            }
        }
    }

    DisposableEffect(geoCoder) {
        geoCoder.setOnGetGeoCodeResultListener(object : OnGetGeoCoderResultListener {
            override fun onGetGeoCodeResult(result: GeoCodeResult?) {}

            override fun onGetReverseGeoCodeResult(result: ReverseGeoCodeResult?) {
                val requestId = reverseRequestId
                val targetPos = pendingReversePosition ?: return
                val currentPos = clickedPosition
                if (currentPos == null ||
                    !isSameCoordinates(
                        currentPos.latitude,
                        currentPos.longitude,
                        targetPos.latitude,
                        targetPos.longitude
                    )
                ) {
                    return
                }
                val isPreserve = isPendingPreserveLabel
                if (result != null &&
                    result.error == SearchResult.ERRORNO.NO_ERROR &&
                    !result.address.isNullOrBlank()
                ) {
                    result.addressDetail?.city?.takeIf { it.isNotBlank() }?.let {
                        currentCityHint = it
                    }
                    pendingReversePosition = null
                    clickedName = result.address
                    if (!isPreserve) {
                        clickedLabel = result.poiList?.firstOrNull()?.name
                            ?.takeIf { it.isNotBlank() }
                            ?: clickedLabel
                    }
                    return
                }
                coroutineScope.launch {
                    val fallbackAddr = ChaoxingPlaceSearchHelper.reverseGeocodeFallback(
                        context = context,
                        bdLat = targetPos.latitude,
                        bdLng = targetPos.longitude
                    )
                    val latestPos = clickedPosition
                    if (reverseRequestId == requestId &&
                        latestPos != null &&
                        isSameCoordinates(
                            latestPos.latitude,
                            latestPos.longitude,
                            targetPos.latitude,
                            targetPos.longitude
                        )
                    ) {
                        pendingReversePosition = null
                        if (!fallbackAddr.isNullOrBlank()) {
                            clickedName = fallbackAddr
                        } else if (clickedName.isBlank() || clickedName == "正在解析地址...") {
                            clickedName = formatCoordinates(
                                targetPos.latitude,
                                targetPos.longitude
                            )
                        }
                    }
                }
            }
        })
        onDispose {}
    }

    val baiduMap = remember {
        MapView(context, BaiduMapOptions().apply {
            zoomControlsEnabled(false)
            scaleControlEnabled(false)
            compassEnabled(false)
            rotateGesturesEnabled(false)
        }).apply {
            isClickable = true
            map.setMapStatus(
                MapStatusUpdateFactory.newMapStatus(
                    MapStatus.Builder()
                        .target(LatLng(39.9042, 116.4074))
                        .zoom(12f)
                        .build()
                )
            )
        }
    }

    val selectPointOnMap: (LatLng, String?, String?, Boolean, Boolean) -> Unit =
        { position, address, label, isAnimate, isReverseGeocode ->
            clickedPosition = position
            clickedLabel = label?.takeIf { it.isNotBlank() }
            clickedName = address?.takeIf { it.isNotBlank() }
                ?: if (isReverseGeocode) "正在解析地址..." else formatCoordinates(
                    position.latitude,
                    position.longitude
                )
            clickedMarker = baiduMap.map.addOrUpdateLocationMarker(
                clickedMarker,
                position,
                clickPointBitmap
            )
            val targetZoom = max(baiduMap.map.mapStatus?.zoom ?: 17f, 17f)
            val statusUpdate = MapStatusUpdateFactory.newLatLngZoom(position, targetZoom)
            if (isAnimate) {
                baiduMap.map.animateMapStatus(statusUpdate, 500)
            } else {
                baiduMap.map.setMapStatus(statusUpdate)
            }
            if (isReverseGeocode) {
                startReverseGeocode(position, label != null)
            } else {
                reverseRequestId += 1
                pendingReversePosition = null
            }
        }

    val applyResolvedGpsLocation: (Double, Double, String?, Float, Float) -> Unit =
        { lat, lng, addr, accuracy, direction ->
            val pos = LatLng(lat, lng)
            if (isAnyLocationPermissionGrantedState.value) {
                runCatching {
                    baiduMap.map.isMyLocationEnabled = true
                    baiduMap.map.setMyLocationData(
                        MyLocationData.Builder()
                            .accuracy(accuracy)
                            .direction(direction)
                            .latitude(lat)
                            .longitude(lng)
                            .build()
                    )
                }.onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                }
            }
            val cleanAddr = addr?.removePrefix("中国")?.trim()?.takeIf { it.isNotEmpty() }
            if (isUserRequestedLocate) {
                isUserRequestedLocate = false
                selectPointOnMap(
                    pos,
                    cleanAddr,
                    null,
                    true,
                    cleanAddr == null
                )
            } else if (clickedPosition == null) {
                selectPointOnMap(
                    pos,
                    cleanAddr,
                    null,
                    false,
                    cleanAddr == null
                )
            }
        }

    val runSystemLocationFallback: (Boolean) -> Unit = { isNotifyFailure ->
        fallbackLocateJob?.cancel()
        fallbackLocateJob = coroutineScope.launch {
            val fallback = ChaoxingPlaceSearchHelper.getSystemFallbackLocation(context)
            if (fallback != null) {
                applyResolvedGpsLocation(fallback.first, fallback.second, null, 30f, 0f)
            } else if (isNotifyFailure) {
                isUserRequestedLocate = false
                snackbarHost.displaySnackbar(
                    "定位失败，请检查定位服务或直接搜索地点",
                    coroutineScope
                )
            }
        }
    }

    val requestUserLocation: (Boolean) -> Unit = { isUserInitiated ->
        if (!isAnyLocationPermissionGrantedState.value) {
            if (isUserInitiated) {
                isPendingLocateAfterPermission = true
                locationPermissionsState.launchMultiplePermissionRequest()
            }
        } else {
            isUserRequestedLocate = isUserInitiated
            val isStarted = runCatching {
                baiduMap.map.isMyLocationEnabled = true
                if (locationClient.isStarted) {
                    locationClient.stop()
                }
                locationClient.start()
                true
            }.getOrElse { throwable ->
                if (throwable is CancellationException) throw throwable
                false
            }
            if (!isStarted) {
                runSystemLocationFallback(isUserInitiated)
            } else {
                fallbackLocateJob?.cancel()
                fallbackLocateJob = coroutineScope.launch {
                    delay(3500L)
                    runCatching {
                        if (locationClient.isStarted) {
                            locationClient.stop()
                        }
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                    }
                    val fallback = ChaoxingPlaceSearchHelper.getSystemFallbackLocation(context)
                    if (fallback != null) {
                        applyResolvedGpsLocation(fallback.first, fallback.second, null, 30f, 0f)
                    } else if (isUserInitiated && isUserRequestedLocate) {
                        isUserRequestedLocate = false
                        snackbarHost.displaySnackbar(
                            "定位超时，可直接搜索地点或手动输入坐标",
                            coroutineScope
                        )
                    }
                }
            }
        }
    }

    DisposableEffect(baiduMap, locationClient) {
        val locationListener = object : BDAbstractLocationListener() {
            override fun onReceiveLocation(location: BDLocation?) {
                runCatching {
                    locationClient.stop()
                }.onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                }
                val isBaiduValid = location != null &&
                    (location.locType == BDLocation.TypeGpsLocation ||
                        location.locType == BDLocation.TypeNetWorkLocation) &&
                    location.latitude.isFinite() &&
                    location.longitude.isFinite() &&
                    !(location.latitude == 0.0 && location.longitude == 0.0) &&
                    location.latitude != 4.9E-324 &&
                    location.longitude != 4.9E-324
                if (isBaiduValid && location != null) {
                    fallbackLocateJob?.cancel()
                    location.city?.takeIf { it.isNotBlank() }?.let { currentCityHint = it }
                    applyResolvedGpsLocation(
                        location.latitude,
                        location.longitude,
                        location.addrStr,
                        location.radius,
                        location.direction
                    )
                } else if (isUserRequestedLocate || clickedPosition == null) {
                    runSystemLocationFallback(isUserRequestedLocate)
                }
            }
        }
        locationClient.registerLocationListener(locationListener)

        baiduMap.map.setOnMapClickListener(object : BaiduMap.OnMapClickListener {
            override fun onMapClick(point: LatLng?) {
                point?.let {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    isSearchExpanded = false
                    clickedPosition = it
                    clickedLabel = null
                    clickedName = "正在解析地址..."
                    clickedMarker = baiduMap.map.addOrUpdateLocationMarker(
                        clickedMarker,
                        it,
                        clickPointBitmap
                    )
                    startReverseGeocode(it, false)
                }
            }

            override fun onMapPoiClick(poi: MapPoi?) {
                poi?.let {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    isSearchExpanded = false
                    clickedPosition = it.position
                    clickedName = it.name
                    clickedLabel = it.name
                    clickedMarker = baiduMap.map.addOrUpdateLocationMarker(
                        clickedMarker,
                        it.position,
                        clickPointBitmap
                    )
                    startReverseGeocode(it.position, true)
                }
            }
        })

        baiduMap.map.setOnMarkerClickListener { targetMarker ->
            val bundle = targetMarker?.extraInfo ?: return@setOnMarkerClickListener true
            if (bundle.getString(MARKER_BUNDLE_TYPE) != MarkerBundleType.FAVORITE.value) {
                return@setOnMarkerClickListener true
            }
            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
            isSearchExpanded = false
            val pos = targetMarker.position
            val label = bundle.getString(MARKER_BUNDLE_LABEL)?.takeIf { it.isNotBlank() }
            val address = bundle.getString(MARKER_BUNDLE_ADDRESS)?.takeIf { it.isNotBlank() }
            clickedPosition = pos
            clickedLabel = label
            clickedName = address ?: "正在解析地址..."
            clickedMarker = baiduMap.map.addOrUpdateLocationMarker(
                clickedMarker,
                pos,
                clickPointBitmap
            )
            if (address == null) {
                startReverseGeocode(pos, label != null)
            } else {
                reverseRequestId += 1
                pendingReversePosition = null
            }
            true
        }

        baiduMap.map.setOnMarkerDragListener(object : BaiduMap.OnMarkerDragListener {
            override fun onMarkerDrag(draggedMarker: Marker?) {}

            override fun onMarkerDragEnd(draggedMarker: Marker?) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                draggedMarker?.let {
                    clickedPosition = it.position
                    clickedLabel = null
                    clickedName = "正在解析地址..."
                    startReverseGeocode(it.position, false)
                }
            }

            override fun onMarkerDragStart(draggedMarker: Marker?) {}
        })

        baiduMap.map.setOnMapStatusChangeListener(object : BaiduMap.OnMapStatusChangeListener {
            override fun onMapStatusChangeStart(status: MapStatus?) {}

            override fun onMapStatusChangeStart(status: MapStatus?, reason: Int) {}

            override fun onMapStatusChange(status: MapStatus?) {}

            override fun onMapStatusChangeFinish(status: MapStatus?) {
                status?.target?.let { currentMapCenter = it }
                val isTitleVisible = (status?.zoom ?: 0f) >= MARKER_TITLE_VISIBLE_ZOOM
                if (isMarkerTitleVisible != isTitleVisible) {
                    isMarkerTitleVisible = isTitleVisible
                    updateMarkerTitlesVisibility(
                        favoriteLocationMarkers,
                        null,
                        isTitleVisible
                    )
                }
            }
        })

        onDispose {
            fallbackLocateJob?.cancel()
            runCatching {
                locationClient.unRegisterLocationListener(locationListener)
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(baiduMap, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> baiduMap.onResume()
                Lifecycle.Event.ON_PAUSE -> baiduMap.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            fallbackLocateJob?.cancel()
            runCatching {
                baiduMap.map.isMyLocationEnabled = false
                baiduMap.onDestroy()
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
            }
            runCatching {
                locationClient.stop()
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
            }
            runCatching {
                geoCoder.destroy()
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
            }
        }
    }

    LaunchedEffect(isAnyLocationPermissionGranted) {
        if (isAnyLocationPermissionGranted) {
            runCatching {
                baiduMap.map.isMyLocationEnabled = true
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
            }
            if (isPendingLocateAfterPermission) {
                isPendingLocateAfterPermission = false
                requestUserLocation(true)
            }
        }
    }

    LaunchedEffect(dataStoreSnapshot?.locationsList) {
        val latestLocations = dataStoreSnapshot?.locationsList ?: return@LaunchedEffect
        favoriteLocations.clear()
        favoriteLocations.addAll(latestLocations)
        favoriteLocationMarkers.forEach { it.remove() }
        favoriteLocationMarkers.clear()
        favoriteLocations.forEach { fav ->
            if (CampusLocationTransferHelper.isValidCoordinates(fav.latitude, fav.longitude)) {
                favoriteLocationMarkers.add(
                    baiduMap.map.addFavoriteLocationMarker(fav, starBitmap)
                )
            }
        }
        updateMarkerTitlesVisibility(
            favoriteLocationMarkers,
            null,
            isMarkerTitleVisible
        )
    }

    LaunchedEffect(Unit) {
        val data = runCatching {
            context.chaoxingDataStore.data.first()
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            null
        }
        if (data != null) {
            favoriteLocations.clear()
            favoriteLocations.addAll(data.locationsList)
            favoriteLocationMarkers.forEach { it.remove() }
            favoriteLocationMarkers.clear()
            favoriteLocations.forEach { fav ->
                if (CampusLocationTransferHelper.isValidCoordinates(fav.latitude, fav.longitude)) {
                    favoriteLocationMarkers.add(
                        baiduMap.map.addFavoriteLocationMarker(fav, starBitmap)
                    )
                }
            }
            updateMarkerTitlesVisibility(
                favoriteLocationMarkers,
                null,
                isMarkerTitleVisible
            )

            val initialLocation = data.takeIf { it.hasPreferredLocation() }?.preferredLocation
                ?.takeIf { CampusLocationTransferHelper.isValidCoordinates(it.latitude, it.longitude) }
                ?: data.locationsList.firstOrNull {
                    CampusLocationTransferHelper.isValidCoordinates(it.latitude, it.longitude)
                }
                ?: data.takeIf { it.preferences.hasLastSignedLocation() }
                    ?.preferences?.lastSignedLocation
                    ?.takeIf { CampusLocationTransferHelper.isValidCoordinates(it.latitude, it.longitude) }
            if (initialLocation != null) {
                selectPointOnMap(
                    LatLng(initialLocation.latitude, initialLocation.longitude),
                    initialLocation.address,
                    initialLocation.label,
                    false,
                    initialLocation.address.isBlank()
                )
            }
        }

        if (isAnyLocationPermissionGranted) {
            requestUserLocation(false)
        } else if (clickedPosition == null) {
            locationPermissionsState.launchMultiplePermissionRequest()
        }
    }

    LaunchedEffect(searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            isSearching = false
            searchOutcome = PlaceSearchOutcome(emptyList())
            return@LaunchedEffect
        }
        isSearching = true
        delay(400L)
        val nearPos = clickedPosition ?: currentMapCenter
        val outcome = runCatching {
            ChaoxingPlaceSearchHelper.search(
                context = context,
                rawQuery = trimmed,
                favorites = favoriteLocations.toList(),
                nearLat = nearPos?.latitude,
                nearLng = nearPos?.longitude,
                cityHint = currentCityHint
            )
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            PlaceSearchOutcome(
                items = emptyList(),
                warningMessage = "搜索失败，请稍后重试",
                isOnlineSucceeded = false
            )
        }
        searchOutcome = outcome
        isSearching = false
    }

    val currentMatchedFavorite = clickedPosition?.let { pos ->
        favoriteLocations.find {
            isSameCoordinates(it.latitude, it.longitude, pos.latitude, pos.longitude)
        }
    }
    val isFavorited = currentMatchedFavorite != null
    val isPreferred = clickedPosition?.let { pos ->
        preferredLocation != null && isSameCoordinates(
            preferredLocation.latitude,
            preferredLocation.longitude,
            pos.latitude,
            pos.longitude
        )
    } == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                factory = { baiduMap },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
            )

            FloatingPlaceSearchOverlay(
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                isSearchExpanded = isSearchExpanded,
                onSearchExpandedChange = { isSearchExpanded = it },
                isSearching = isSearching,
                searchOutcome = searchOutcome,
                recentSearches = recentSearches,
                onSelectPlace = { item ->
                    val pos = LatLng(item.latitude, item.longitude)
                    val isCoordItem = item.source == PlaceSearchSource.COORDINATE
                    selectPointOnMap(
                        pos,
                        if (isCoordItem) null else item.address.ifBlank { item.name },
                        if (isCoordItem) null else item.name,
                        true,
                        isCoordItem
                    )
                    if (!isCoordItem) {
                        val queryToSave = searchQuery.trim().ifBlank { item.name }
                        coroutineScope.launch(Dispatchers.IO) {
                            runCatching {
                                ChaoxingPlaceSearchHelper.saveSearchHistory(context, queryToSave)
                            }.onFailure { throwable ->
                                if (throwable is CancellationException) throw throwable
                            }
                        }
                    }
                },
                onSelectRecentQuery = { history ->
                    searchQuery = history
                    isSearchExpanded = true
                },
                onRemoveRecentQuery = { history ->
                    coroutineScope.launch(Dispatchers.IO) {
                        runCatching {
                            ChaoxingPlaceSearchHelper.removeSearchHistory(context, history)
                        }.onFailure { throwable ->
                            if (throwable is CancellationException) throw throwable
                        }
                    }
                },
                onClearRecentQueries = {
                    coroutineScope.launch(Dispatchers.IO) {
                        runCatching {
                            ChaoxingPlaceSearchHelper.clearSearchHistory(context)
                        }.onFailure { throwable ->
                            if (throwable is CancellationException) throw throwable
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(2f)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .zIndex(1f)
                    .padding(end = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        isSatelliteMap = !isSatelliteMap
                        baiduMap.map.mapType = if (isSatelliteMap) {
                            BaiduMap.MAP_TYPE_SATELLITE
                        } else {
                            BaiduMap.MAP_TYPE_NORMAL
                        }
                    },
                    containerColor = if (isSatelliteMap) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (isSatelliteMap) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_map),
                        contentDescription = "切换图层",
                        modifier = Modifier.size(20.dp)
                    )
                }

                SmallFloatingActionButton(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        isShowFavoriteManageDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_map_pinned),
                        contentDescription = "管理收藏",
                        modifier = Modifier.size(20.dp)
                    )
                }

                SmallFloatingActionButton(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        requestUserLocation(true)
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_locate_fixed),
                        contentDescription = "定位当前位置",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Surface(
            shadowElevation = 6.dp,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            val activePos = clickedPosition
            val displayAddress = currentMatchedFavorite?.address?.takeIf { it.isNotBlank() }
                ?: clickedName
            val titleText = when {
                activePos == null -> "点击地图或搜索选择位置"
                currentMatchedFavorite != null && currentMatchedFavorite.label.isNotBlank() -> currentMatchedFavorite.label
                !clickedLabel.isNullOrBlank() -> clickedLabel.orEmpty()
                displayAddress.isNotBlank() -> displayAddress
                else -> "已选位置"
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isFavorited) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "已收藏",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isPreferred) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "默认定位",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val subtitleText = if (activePos != null) {
                    val coordText = String.format(
                        Locale.US,
                        "(%.5f, %.5f)",
                        activePos.latitude,
                        activePos.longitude
                    )
                    if (displayAddress.isNotBlank() && displayAddress != titleText) {
                        "$displayAddress $coordText"
                    } else {
                        coordText
                    }
                } else {
                    "可在上方搜索地点、直接点击地图或手动输入坐标"
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            isShowManualInputDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "输坐标",
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            isShowTransferDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1.1f)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "导入/导出",
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            isShowFavoriteManageDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1.1f)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_map_pinned),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "收藏 (${favoriteLocations.size})",
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            val selectedPos = clickedPosition
                            if (selectedPos == null) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
                                snackbarHost.displaySnackbar(
                                    "请先点击地图或搜索选择位置",
                                    coroutineScope
                                )
                                return@FilledTonalButton
                            }
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            if (currentMatchedFavorite != null) {
                                removeFavoriteLocation(
                                    context = context,
                                    coroutineScope = coroutineScope,
                                    target = currentMatchedFavorite,
                                    favoriteLocations = favoriteLocations,
                                    favoriteLocationMarkers = favoriteLocationMarkers
                                )
                                snackbarHost.displaySnackbar("已取消收藏", coroutineScope)
                            } else {
                                isShowSaveFavoriteDialog = true
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isFavorited) R.drawable.ic_delete else R.drawable.ic_star_fill
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isFavorited) "取消收藏" else "收藏此位置",
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            val selectedPos = clickedPosition
                            if (selectedPos == null) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
                                snackbarHost.displaySnackbar(
                                    "请先点击地图或搜索选择位置",
                                    coroutineScope
                                )
                                return@Button
                            }
                            val resolvedAddr = currentMatchedFavorite?.address?.takeIf { it.isNotBlank() }
                                ?: clickedName.takeIf {
                                    it.isNotBlank() && it != "正在解析地址..." && it != "未指定"
                                }
                                ?: formatCoordinates(selectedPos.latitude, selectedPos.longitude)
                            val resolvedLabel = currentMatchedFavorite?.label?.takeIf { it.isNotBlank() }
                                ?: clickedLabel?.takeIf { it.isNotBlank() }
                                ?: resolvedAddr
                            val targetLocation = ChaoxingLocation.newBuilder()
                                .setLatitude(selectedPos.latitude)
                                .setLongitude(selectedPos.longitude)
                                .setAddress(resolvedAddr)
                                .setLabel(resolvedLabel)
                                .build()
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            coroutineScope.launch(Dispatchers.IO) {
                                runCatching {
                                    ChaoxingPlaceSearchHelper.savePreferredLocation(
                                        context = context,
                                        location = targetLocation,
                                        mode = ChaoxingPlaceSearchHelper.LOCATION_MODE_PREFERRED
                                    )
                                }.onFailure { throwable ->
                                    if (throwable is CancellationException) throw throwable
                                }
                            }
                            snackbarHost.displaySnackbar(
                                "已设为默认定位：$resolvedLabel",
                                coroutineScope
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_map_pin_check_inside),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "设为默认位置",
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (isShowFavoriteManageDialog) {
        FavoriteLocationSettingDialog(
            favoriteLocations = favoriteLocations,
            onDismiss = { isShowFavoriteManageDialog = false },
            onSelectLocation = { target ->
                selectPointOnMap(
                    LatLng(target.latitude, target.longitude),
                    target.address,
                    target.label,
                    true,
                    target.address.isBlank()
                )
            },
            onDeleteLocation = { target ->
                removeFavoriteLocation(
                    context = context,
                    coroutineScope = coroutineScope,
                    target = target,
                    favoriteLocations = favoriteLocations,
                    favoriteLocationMarkers = favoriteLocationMarkers
                )
            },
            favoriteLocationMarkers = favoriteLocationMarkers,
            selectedLocation = currentMatchedFavorite
        )
    }

    if (isShowManualInputDialog) {
        ManualCoordinateInputDialog(
            initialLatitude = clickedPosition?.latitude,
            initialLongitude = clickedPosition?.longitude,
            initialAddress = clickedName.takeUnless { it == "正在解析地址..." } ?: "",
            onDismiss = { isShowManualInputDialog = false },
            onConfirm = { latBd09, lngBd09, address ->
                val pos = LatLng(latBd09, lngBd09)
                val isManualAddressCoordOnly =
                    CoordTransformHelper.tryParseCoordinatePair(address) != null
                selectPointOnMap(
                    pos,
                    address,
                    if (isManualAddressCoordOnly) null else address,
                    true,
                    isManualAddressCoordOnly
                )
                isShowManualInputDialog = false
            }
        )
    }

    if (isShowTransferDialog) {
        CampusLocationTransferDialog(
            onDismiss = { isShowTransferDialog = false },
            onImported = {
                coroutineScope.launch {
                    val refreshed = runCatching {
                        context.chaoxingDataStore.data.first()
                    }.getOrElse { throwable ->
                        if (throwable is CancellationException) throw throwable
                        null
                    }
                    if (refreshed != null) {
                        favoriteLocations.clear()
                        favoriteLocations.addAll(refreshed.locationsList)
                        favoriteLocationMarkers.forEach { it.remove() }
                        favoriteLocationMarkers.clear()
                        favoriteLocations.forEach { fav ->
                            if (CampusLocationTransferHelper.isValidCoordinates(fav.latitude, fav.longitude)) {
                                favoriteLocationMarkers.add(
                                    baiduMap.map.addFavoriteLocationMarker(fav, starBitmap)
                                )
                            }
                        }
                        updateMarkerTitlesVisibility(
                            favoriteLocationMarkers,
                            null,
                            isMarkerTitleVisible
                        )
                    }
                }
            }
        )
    }

    val saveTargetPosition = clickedPosition
    if (isShowSaveFavoriteDialog && saveTargetPosition != null) {
        val resolvedAddr = clickedName.takeIf {
            it.isNotBlank() && it != "正在解析地址..." && it != "未指定"
        } ?: formatCoordinates(saveTargetPosition.latitude, saveTargetPosition.longitude)
        SaveFavoriteLocationDialog(
            location = ChaoxingLocationSignEntity(
                saveTargetPosition.latitude,
                saveTargetPosition.longitude,
                resolvedAddr
            ),
            label = clickedLabel ?: resolvedAddr,
            titleText = "收藏此位置",
            isShowDontRemindOption = false,
            onDismiss = { isShowSaveFavoriteDialog = false },
            onSaveToFavorite = { saved ->
                val isAlreadyInList = favoriteLocations.any { isSameCoordinates(it, saved) }
                if (!isAlreadyInList) {
                    favoriteLocations.add(saved)
                    favoriteLocationMarkers.add(
                        baiduMap.map.addFavoriteLocationMarker(saved, starBitmap)
                    )
                    updateMarkerTitlesVisibility(
                        favoriteLocationMarkers,
                        null,
                        isMarkerTitleVisible
                    )
                }
                clickedLabel = saved.label
                snackbarHost.displaySnackbar("已收藏：${saved.label}", coroutineScope)
            }
        )
    }
}
