package org.aquamarine5.brainspark.chaoxingsignfaker.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.aquamarine5.brainspark.chaoxingsignfaker.R
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLocation
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ChaoxingPlaceSearchHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CoordSystem
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CoordTransformHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.PlaceSearchItem
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.PlaceSearchOutcome
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.PlaceSearchSource
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.chaoxingDataStore
import java.util.Locale
import kotlin.math.abs

internal fun isSameCoordinates(a: ChaoxingLocation, b: ChaoxingLocation): Boolean =
    isSameCoordinates(a.latitude, a.longitude, b.latitude, b.longitude)

internal fun isSameCoordinates(
    lat1: Double,
    lng1: Double,
    lat2: Double,
    lng2: Double
): Boolean = abs(lat1 - lat2) < 1e-6 && abs(lng1 - lng2) < 1e-6

internal fun formatCoordinates(latitude: Double, longitude: Double): String =
    String.format(Locale.US, "%.6f, %.6f", latitude, longitude)

@Composable
fun ManualCoordinateInputDialog(
    initialLatitude: Double? = null,
    initialLongitude: Double? = null,
    initialAddress: String = "",
    onDismiss: () -> Unit,
    onConfirm: (latitudeBd09: Double, longitudeBd09: Double, address: String) -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    val isInitialValid = initialLatitude != null &&
        initialLongitude != null &&
        initialLatitude.isFinite() &&
        initialLongitude.isFinite() &&
        !(initialLatitude == 0.0 && initialLongitude == 0.0)
    var latitudeInput by remember(initialLatitude, initialLongitude) {
        mutableStateOf(
            if (isInitialValid) String.format(Locale.US, "%.6f", initialLatitude) else ""
        )
    }
    var longitudeInput by remember(initialLatitude, initialLongitude) {
        mutableStateOf(
            if (isInitialValid) String.format(Locale.US, "%.6f", initialLongitude) else ""
        )
    }
    var addressInput by remember(initialAddress) {
        mutableStateOf(initialAddress.takeUnless { it == "未指定" } ?: "")
    }
    var selectedCrs by remember { mutableStateOf(CoordSystem.BD09) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("手动输入坐标")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = latitudeInput,
                    onValueChange = { raw ->
                        val parsedPair = CoordTransformHelper.tryParseCoordinatePair(raw)
                        if (parsedPair != null) {
                            latitudeInput = String.format(Locale.US, "%.6f", parsedPair.first)
                            longitudeInput = String.format(Locale.US, "%.6f", parsedPair.second)
                        } else {
                            latitudeInput = raw
                        }
                        errorText = null
                    },
                    label = { Text("纬度") },
                    placeholder = { Text("例如 39.904200 或直接粘贴 纬度,经度") },
                    singleLine = true,
                    isError = errorText != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = longitudeInput,
                    onValueChange = { raw ->
                        val parsedPair = CoordTransformHelper.tryParseCoordinatePair(raw)
                        if (parsedPair != null) {
                            latitudeInput = String.format(Locale.US, "%.6f", parsedPair.first)
                            longitudeInput = String.format(Locale.US, "%.6f", parsedPair.second)
                        } else {
                            longitudeInput = raw
                        }
                        errorText = null
                    },
                    label = { Text("经度") },
                    placeholder = { Text("例如 116.407400") },
                    singleLine = true,
                    isError = errorText != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    label = { Text("位置描述 (选填)") },
                    placeholder = { Text("留空则自动解析或显示坐标") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "坐标系",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CoordSystem.entries.forEach { crs ->
                            FilterChip(
                                selected = selectedCrs == crs,
                                onClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                    selectedCrs = crs
                                    errorText = null
                                },
                                label = {
                                    Text(
                                        text = crs.label,
                                        fontSize = 12.sp
                                    )
                                }
                            )
                        }
                    }
                }
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latitudeInput.trim().toDoubleOrNull()
                    val lng = longitudeInput.trim().toDoubleOrNull()
                    if (lat == null ||
                        lng == null ||
                        !lat.isFinite() ||
                        !lng.isFinite() ||
                        lat !in -90.0..90.0 ||
                        lng !in -180.0..180.0
                    ) {
                        errorText = "请输入有效的纬度 (-90~90) 与经度 (-180~180)"
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
                        return@Button
                    }
                    val (bdLat, bdLng) = CoordTransformHelper.toBd09(lat, lng, selectedCrs)
                    val isConvertedValid = bdLat.isFinite() &&
                        bdLng.isFinite() &&
                        bdLat in -90.0..90.0 &&
                        bdLng in -180.0..180.0
                    if (!isConvertedValid) {
                        errorText = "坐标转换结果异常，请检查输入"
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
                        return@Button
                    }
                    val resolvedAddress = addressInput.trim().ifBlank {
                        formatCoordinates(bdLat, bdLng)
                    }
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    onConfirm(bdLat, bdLng, resolvedAddress)
                }
            ) {
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onDismiss()
                }
            ) {
                Text("取消")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoriteLocationPickerSheet(
    favorites: List<ChaoxingLocation>,
    selectedLocation: ChaoxingLocation? = null,
    isCurrentGpsSelected: Boolean = false,
    isShowCurrentGpsOption: Boolean = false,
    onSelectFavorite: (ChaoxingLocation) -> Unit,
    onSelectCurrentGps: (() -> Unit)? = null,
    onOpenMapPicker: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val filteredFavorites = remember(favorites, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            favorites
        } else {
            favorites.filter { location ->
                location.label.contains(trimmed, ignoreCase = true) ||
                    location.address.contains(trimmed, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "选择签到位置",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (onOpenMapPicker != null) {
                    TextButton(
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            onDismiss()
                            onOpenMapPicker()
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_map_pin),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("地图选点")
                    }
                }
            }

            if (favorites.size >= 5 || searchQuery.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("筛选收藏位置") },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_x),
                                    contentDescription = "清空",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isShowCurrentGpsOption && onSelectCurrentGps != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCurrentGpsSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                onSelectCurrentGps()
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_locate_fixed),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "使用本机当前位置",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "位置签到时自动获取设备实时定位",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isCurrentGpsSelected) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = "已选中",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (favorites.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_map_pinned),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "暂无收藏位置",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "在地图上选点后即可收藏常用签到位置",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onOpenMapPicker != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        FilledTonalButton(
                            onClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                onDismiss()
                                onOpenMapPicker()
                            }
                        ) {
                            Text("前往地图选点并收藏")
                        }
                    }
                }
            } else if (filteredFavorites.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "没有匹配的收藏位置",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = filteredFavorites,
                        key = { index, it -> "${index}_${it.latitude}_${it.longitude}_${it.label}" }
                    ) { _, location ->
                        val isItemSelected = !isCurrentGpsSelected &&
                            selectedLocation != null &&
                            isSameCoordinates(selectedLocation, location)
                        val title = location.label.ifBlank {
                            location.address.ifBlank { "收藏位置" }
                        }
                        val subtitle = when {
                            location.address.isBlank() -> formatCoordinates(
                                location.latitude,
                                location.longitude
                            )
                            location.address != title -> location.address
                            else -> null
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isItemSelected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.ContextClick
                                        )
                                        onSelectFavorite(location)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_star_fill),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (subtitle != null) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isItemSelected) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_check),
                                        contentDescription = "已选中",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeLocationCard(
    onOpenMapManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val dataStore by context.chaoxingDataStore.data.collectAsState(initial = null)
    var isShowPickerSheet by remember { mutableStateOf(false) }

    val mode = dataStore?.preferences?.preferredLocationMode
        ?: ChaoxingPlaceSearchHelper.LOCATION_MODE_PICK
    val favorites = dataStore?.locationsList.orEmpty()
    val preferredLocation = dataStore?.takeIf { it.hasPreferredLocation() }?.preferredLocation
    val lastSignedLocation = dataStore?.takeIf { it.preferences.hasLastSignedLocation() }
        ?.preferences?.lastSignedLocation
    val isCurrentGpsMode = mode == ChaoxingPlaceSearchHelper.LOCATION_MODE_CURRENT_GPS
    val activeLocation = if (isCurrentGpsMode) null else preferredLocation ?: lastSignedLocation
    val isMatchedFavorite = activeLocation != null && favorites.any {
        isSameCoordinates(it, activeLocation)
    }

    val tagText = when {
        isCurrentGpsMode -> "实时定位"
        preferredLocation != null -> "默认定位"
        lastSignedLocation != null -> "上次签到"
        else -> "未设置"
    }
    val displayTitle = when {
        isCurrentGpsMode -> "本机当前位置"
        activeLocation != null -> activeLocation.label.ifBlank {
            activeLocation.address.ifBlank { "已保存位置" }
        }
        else -> "设置默认签到定位"
    }
    val displaySubtitle = when {
        isCurrentGpsMode -> "签到时自动获取设备当前位置"
        activeLocation != null -> activeLocation.address.ifBlank { "已配置签到位置" }
        else -> "点击快速切换或前往地图选点"
    }
    val leadingIconRes = when {
        isCurrentGpsMode -> R.drawable.ic_locate_fixed
        isMatchedFavorite -> R.drawable.ic_star_fill
        else -> R.drawable.ic_map_pin
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    if (favorites.isEmpty() && activeLocation == null && !isCurrentGpsMode) {
                        onOpenMapManager()
                    } else {
                        isShowPickerSheet = true
                    }
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(leadingIconRes),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = tagText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = displaySubtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        isShowPickerSheet = true
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        text = "切换",
                        fontSize = 12.sp
                    )
                }
            }

            if (favorites.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(
                        items = favorites.take(5),
                        key = { index, it -> "${index}_${it.latitude}_${it.longitude}_${it.label}" }
                    ) { _, favorite ->
                        val isChipSelected = !isCurrentGpsMode &&
                            activeLocation != null &&
                            isSameCoordinates(activeLocation, favorite)
                        FilterChip(
                            selected = isChipSelected,
                            onClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                coroutineScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        ChaoxingPlaceSearchHelper.savePreferredLocation(
                                            context = context,
                                            location = favorite
                                        )
                                    }.onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = favorite.label.ifBlank { favorite.address },
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.height(32.dp)
                        )
                    }
                    item(key = "home_open_map_picker") {
                        AssistChip(
                            onClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                onOpenMapManager()
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_map_pin),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "地图选点",
                                    fontSize = 12.sp
                                )
                            },
                            modifier = Modifier.height(32.dp)
                        )
                    }
                }
            }
        }
    }

    if (isShowPickerSheet) {
        FavoriteLocationPickerSheet(
            favorites = favorites,
            selectedLocation = activeLocation,
            isCurrentGpsSelected = isCurrentGpsMode,
            isShowCurrentGpsOption = true,
            onSelectFavorite = { favorite ->
                coroutineScope.launch(Dispatchers.IO) {
                    runCatching {
                        ChaoxingPlaceSearchHelper.savePreferredLocation(
                            context = context,
                            location = favorite
                        )
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                    }
                }
            },
            onSelectCurrentGps = {
                coroutineScope.launch(Dispatchers.IO) {
                    runCatching {
                        ChaoxingPlaceSearchHelper.setLocationMode(
                            context = context,
                            mode = ChaoxingPlaceSearchHelper.LOCATION_MODE_CURRENT_GPS
                        )
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                    }
                }
            },
            onOpenMapPicker = onOpenMapManager,
            onDismiss = { isShowPickerSheet = false }
        )
    }
}

@Composable
internal fun FloatingPlaceSearchOverlay(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isSearchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    isSearching: Boolean,
    searchOutcome: PlaceSearchOutcome,
    recentSearches: List<String>,
    onSelectPlace: (PlaceSearchItem) -> Unit,
    onSelectRecentQuery: (String) -> Unit,
    onRemoveRecentQuery: (String) -> Unit,
    onClearRecentQueries: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hapticFeedback = LocalHapticFeedback.current

    LaunchedEffect(isSearchExpanded) {
        if (!isSearchExpanded) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    BackHandler(enabled = isSearchExpanded) {
        focusManager.clearFocus()
        keyboardController?.hide()
        onSearchExpandedChange(false)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shadowElevation = 4.dp,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = "搜索地点",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "搜索地点、教学楼或输入 纬度,经度",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { value ->
                            onSearchQueryChange(value)
                            if (!isSearchExpanded) {
                                onSearchExpandedChange(true)
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    onSearchExpandedChange(true)
                                }
                            }
                    )
                }
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                }
                if (searchQuery.isNotEmpty() || isSearchExpanded) {
                    IconButton(
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            if (searchQuery.isNotEmpty()) {
                                onSearchQueryChange("")
                            } else {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onSearchExpandedChange(false)
                            }
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_x),
                            contentDescription = "关闭搜索",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (isSearchExpanded) {
            Surface(
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .heightIn(max = 260.dp)
            ) {
                if (searchQuery.isBlank()) {
                    if (recentSearches.isNotEmpty()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "最近搜索",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.ContextClick
                                        )
                                        onClearRecentQueries()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("清空", fontSize = 12.sp)
                                }
                            }
                            HorizontalDivider()
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                itemsIndexed(
                                    items = recentSearches,
                                    key = { index, it -> "${index}_$it" }
                                ) { _, history ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                hapticFeedback.performHapticFeedback(
                                                    HapticFeedbackType.ContextClick
                                                )
                                                onSelectRecentQuery(history)
                                            }
                                            .padding(
                                                start = 14.dp,
                                                end = 6.dp,
                                                top = 8.dp,
                                                bottom = 8.dp
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_search),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = history,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                hapticFeedback.performHapticFeedback(
                                                    HapticFeedbackType.ContextClick
                                                )
                                                onRemoveRecentQuery(history)
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_x),
                                                contentDescription = "删除历史",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_info),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "输入教学楼、地标名称，或直接粘贴 纬度,经度 快速跳转",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        searchOutcome.warningMessage?.let { warning ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_info),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = warning,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                        if (isSearching && searchOutcome.items.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "正在搜索...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (!isSearching && searchOutcome.items.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "未找到相关地点，可尝试更精确的关键词或直接输入坐标",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                itemsIndexed(
                                    items = searchOutcome.items,
                                    key = { index, it ->
                                        "${index}_${it.source.name}_${it.latitude}_${it.longitude}"
                                    }
                                ) { _, item ->
                                    val iconRes = when (item.source) {
                                        PlaceSearchSource.FAVORITE -> R.drawable.ic_star_fill
                                        PlaceSearchSource.COORDINATE -> R.drawable.ic_text_cursor_input
                                        else -> R.drawable.ic_map_pin
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                hapticFeedback.performHapticFeedback(
                                                    HapticFeedbackType.ContextClick
                                                )
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                onSearchExpandedChange(false)
                                                onSelectPlace(item)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(iconRes),
                                            contentDescription = null,
                                            tint = if (item.source == PlaceSearchSource.FAVORITE) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.address.isNotBlank() && item.address != item.name) {
                                                Text(
                                                    text = item.address,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        item.distanceMeters?.let { meters ->
                                            Text(
                                                text = CoordTransformHelper.formatDistance(meters),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(
                                            alpha = 0.45f
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
