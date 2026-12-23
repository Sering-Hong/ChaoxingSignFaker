package org.aquamarine5.brainspark.chaoxingsignfaker.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.aquamarine5.brainspark.chaoxingsignfaker.R
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingHttpClient
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingLessonHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CampusLocationTransferDialog
import org.aquamarine5.brainspark.chaoxingsignfaker.components.copyPlainTextToClipboard
import org.aquamarine5.brainspark.chaoxingsignfaker.components.readPlainTextFromClipboard
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLesson
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLocation
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingSignFakerDataStore
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CampusLocationTransferHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LessonLocationResolver
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalSnackbarHostState
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.chaoxingDataStore
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.displaySnackbar
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.snackbarReport
import java.time.LocalDate

@Serializable
object TimetableDestination

private val WEEKDAY_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

private data class IndexedLesson(
    val index: Int,
    val lesson: ChaoxingLesson
)

@Composable
fun TimetableScreen(
    navBack: () -> Unit,
    navToFavoriteLocationSetting: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val snackbarHost = LocalSnackbarHostState.current
    val dataStore by context.chaoxingDataStore.data.collectAsState(initial = null)

    val todayDayOfWeek = remember { LocalDate.now().dayOfWeek.value }
    var selectedDayOfWeek by remember { mutableIntStateOf(todayDayOfWeek) }
    var isOnlyCurrentWeek by remember { mutableStateOf(true) }
    var isSyncing by remember { mutableStateOf(false) }
    var isMenuExpanded by remember { mutableStateOf(false) }
    var isBatchResolving by remember { mutableStateOf(false) }
    var batchCompleted by remember { mutableIntStateOf(0) }
    var batchTotal by remember { mutableIntStateOf(0) }
    var batchCurrentRoom by remember { mutableStateOf("") }
    var resolvingRoomKey by remember { mutableStateOf<String?>(null) }

    var isEditingLessonDialogOpen by remember { mutableStateOf(false) }
    var editingOriginalLesson by remember { mutableStateOf<ChaoxingLesson?>(null) }
    var isShowLocationTransferDialog by remember { mutableStateOf(false) }
    var isTransferDialogDefaultImport by remember { mutableStateOf(false) }
    var isShowLessonTransferDialog by remember { mutableStateOf(false) }

    val schedule = dataStore?.classSchedule
    val currentWeek = remember(schedule?.firstWeekDate) {
        ChaoxingLessonHelper.getCurrentWeekOfSemester(schedule?.firstWeekDate ?: 0L)
    }
    val allIndexedLessons = remember(schedule?.lessonsList) {
        schedule?.lessonsList.orEmpty().mapIndexed { index, lesson ->
            IndexedLesson(index, lesson)
        }
    }

    val todayLessons = remember(allIndexedLessons, todayDayOfWeek, currentWeek) {
        allIndexedLessons
            .filter { item ->
                item.lesson.dayOfWeek == todayDayOfWeek &&
                    ChaoxingLessonHelper.isWeekMatched(item.lesson.weeks, currentWeek)
            }
            .sortedBy { it.lesson.startMinuteOfDay }
    }

    val selectedDayLessons = remember(
        allIndexedLessons,
        selectedDayOfWeek,
        currentWeek,
        isOnlyCurrentWeek
    ) {
        allIndexedLessons
            .filter { item ->
                item.lesson.dayOfWeek == selectedDayOfWeek &&
                    (!isOnlyCurrentWeek || ChaoxingLessonHelper.isWeekMatched(item.lesson.weeks, currentWeek))
            }
            .sortedBy { it.lesson.startMinuteOfDay }
    }

    fun triggerSyncTimetable() {
        if (isSyncing) return
        val client = ChaoxingHttpClient.cloneInstance ?: ChaoxingHttpClient.instance
        if (client == null) {
            snackbarHost.displaySnackbar("请先登录学习通账号后再同步课表", coroutineScope)
            return
        }
        isSyncing = true
        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
        coroutineScope.launch {
            ChaoxingLessonHelper.refreshLessons(client, context)
                .onSuccess { lessons ->
                    snackbarHost.displaySnackbar(
                        "课表已同步，共 ${lessons.size} 条课程安排",
                        coroutineScope
                    )
                }
                .onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                    throwable.snackbarReport(
                        snackbarHost,
                        coroutineScope,
                        "同步课表失败",
                        hapticFeedback
                    )
                }
            isSyncing = false
        }
    }

    fun triggerBatchResolve() {
        if (isBatchResolving) return
        isBatchResolving = true
        batchCompleted = 0
        batchTotal = 0
        batchCurrentRoom = ""
        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
        coroutineScope.launch {
            runCatching {
                LessonLocationResolver.batchResolveScheduleRooms(
                    context = context,
                    isAutoFavorite = true
                ) { completed, total, room ->
                    batchCompleted = completed
                    batchTotal = total
                    batchCurrentRoom = room
                }
            }.onSuccess { result ->
                val summary = if (result.totalRooms == 0) {
                    "课表中暂无可解析的教室名称"
                } else {
                    "解析完成：新增 ${result.resolvedCount}，已有 ${result.alreadyKnownCount}，未匹配 ${result.failedRooms.size}"
                }
                snackbarHost.displaySnackbar(summary, coroutineScope)
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                throwable.snackbarReport(
                    snackbarHost,
                    coroutineScope,
                    "批量解析教室坐标失败",
                    hapticFeedback
                )
            }
            isBatchResolving = false
        }
    }

    fun resolveSingleRoom(roomName: String) {
        val trimmed = roomName.trim()
        if (trimmed.isEmpty() || resolvingRoomKey != null) return
        resolvingRoomKey = trimmed
        coroutineScope.launch {
            runCatching {
                val found = LessonLocationResolver.resolveRoomOnline(context, trimmed)
                if (found != null) {
                    LessonLocationResolver.saveRoomLocationAndSync(
                        context = context,
                        roomName = trimmed,
                        location = found,
                        isAutoFavorite = true,
                        isUpdatePreferred = false
                    )
                    snackbarHost.displaySnackbar(
                        "已解析并收藏：$trimmed (${found.address})",
                        coroutineScope
                    )
                } else {
                    snackbarHost.displaySnackbar(
                        "未找到「$trimmed」的在线坐标，可手动在地图选点",
                        coroutineScope
                    )
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                throwable.snackbarReport(
                    snackbarHost,
                    coroutineScope,
                    "解析教室坐标失败",
                    hapticFeedback
                )
            }
            resolvingRoomKey = null
        }
    }

    if (isEditingLessonDialogOpen) {
        val originalSnapshot = editingOriginalLesson
        LessonEditorDialog(
            existingLesson = originalSnapshot,
            defaultDayOfWeek = selectedDayOfWeek,
            dataStore = dataStore,
            onDismiss = {
                isEditingLessonDialogOpen = false
                editingOriginalLesson = null
            },
            onSave = { updatedLesson ->
                isEditingLessonDialogOpen = false
                editingOriginalLesson = null
                coroutineScope.launch {
                    runCatching {
                        CampusLocationTransferHelper.upsertLessonBySnapshot(
                            context = context,
                            lesson = updatedLesson,
                            originalLesson = originalSnapshot
                        )
                        snackbarHost.displaySnackbar("课程已保存", coroutineScope)
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                        throwable.snackbarReport(
                            snackbarHost,
                            coroutineScope,
                            "保存课程失败",
                            hapticFeedback
                        )
                    }
                }
            },
            onDelete = if (originalSnapshot != null) {
                {
                    isEditingLessonDialogOpen = false
                    editingOriginalLesson = null
                    coroutineScope.launch {
                        runCatching {
                            CampusLocationTransferHelper.deleteLessonBySnapshot(
                                context = context,
                                targetLesson = originalSnapshot
                            )
                            snackbarHost.displaySnackbar("已删除该课程", coroutineScope)
                        }.onFailure { throwable ->
                            if (throwable is CancellationException) throw throwable
                            throwable.snackbarReport(
                                snackbarHost,
                                coroutineScope,
                                "删除课程失败",
                                hapticFeedback
                            )
                        }
                    }
                    Unit
                }
            } else {
                null
            },
            onOpenMapPicker = {
                isEditingLessonDialogOpen = false
                editingOriginalLesson = null
                navToFavoriteLocationSetting()
            }
        )
    }

    if (isShowLocationTransferDialog) {
        CampusLocationTransferDialog(
            onDismiss = { isShowLocationTransferDialog = false },
            isDefaultImportTab = isTransferDialogDefaultImport
        )
    }

    if (isShowLessonTransferDialog) {
        LessonJsonTransferDialog(
            onDismiss = { isShowLessonTransferDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    navBack()
                }
            ) {
                Icon(
                    painterResource(R.drawable.ic_arrow_left),
                    contentDescription = "返回",
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "我的课表",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "第 $currentWeek 周 · 共 ${allIndexedLessons.size} 节",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = { triggerSyncTimetable() },
                enabled = !isSyncing,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        painterResource(R.drawable.ic_refresh_rounded),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("同步", fontSize = 13.sp)
            }
            Box {
                IconButton(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        isMenuExpanded = true
                    }
                ) {
                    Icon(
                        painterResource(R.drawable.ic_list_checks),
                        contentDescription = "更多操作",
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = isMenuExpanded,
                    onDismissRequest = { isMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("一键解析全部教室并收藏") },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_sparkles),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            isMenuExpanded = false
                            triggerBatchResolve()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("手动添加课程") },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_edit),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            isMenuExpanded = false
                            editingOriginalLesson = null
                            isEditingLessonDialogOpen = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("从畅课导入（联包 / 文件）") },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_package_open),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            isMenuExpanded = false
                            isTransferDialogDefaultImport = true
                            isShowLocationTransferDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("导出 / 导入联包与坐标 JSON") },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_share),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            isMenuExpanded = false
                            isTransferDialogDefaultImport = false
                            isShowLocationTransferDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("导出 / 导入课表 JSON") },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_clipboard_copy),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            isMenuExpanded = false
                            isShowLessonTransferDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("地图收藏位置管理") },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_map_pinned),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            isMenuExpanded = false
                            navToFavoriteLocationSetting()
                        }
                    )
                }
            }
        }

        if (isBatchResolving) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "正在解析教室坐标 ${if (batchTotal > 0) "($batchCompleted/$batchTotal)" else ""}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (batchCurrentRoom.isNotBlank()) {
                            Text(
                                batchCurrentRoom,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (batchTotal > 0) {
                        LinearProgressIndicator(
                            progress = { (batchCompleted.toFloat() / batchTotal.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "today_header") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "今日课程（${WEEKDAY_LABELS.getOrElse(todayDayOfWeek - 1) { "" }}）",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                if (todayLessons.isEmpty()) "今日无课" else "${todayLessons.size} 节",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (todayLessons.isEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "今天没有排课，可点击右上角同步学习通课表、从畅课导入或手动添加课程。",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                todayLessons.forEach { item ->
                                    val matchedLocation = dataStore?.let {
                                        LessonLocationResolver.findCachedLocationForRoom(
                                            it,
                                            item.lesson.location
                                        )
                                    }
                                    LessonItemCard(
                                        lesson = item.lesson,
                                        matchedLocation = matchedLocation,
                                        isResolving = resolvingRoomKey == item.lesson.location.trim(),
                                        onEditClick = {
                                            editingOriginalLesson = item.lesson
                                            isEditingLessonDialogOpen = true
                                        },
                                        onResolveClick = { resolveSingleRoom(item.lesson.location) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "quick_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            isTransferDialogDefaultImport = true
                            isShowLocationTransferDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_package_open),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("从畅课导入", fontSize = 12.sp)
                    }
                    AssistChip(
                        onClick = { triggerBatchResolve() },
                        enabled = !isBatchResolving,
                        label = { Text("一键解析全部教室", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_sparkles),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            isTransferDialogDefaultImport = false
                            isShowLocationTransferDialog = true
                        },
                        label = { Text("联包/坐标导出", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_share),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {
                            editingOriginalLesson = null
                            isEditingLessonDialogOpen = true
                        },
                        label = { Text("添加课程", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_edit),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            item(key = "weekday_selector") {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "按星期查看",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                if (isOnlyCurrentWeek) "仅第 $currentWeek 周" else "全部周次",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = isOnlyCurrentWeek,
                                onCheckedChange = { isOnlyCurrentWeek = it }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WEEKDAY_LABELS.forEachIndexed { idx, label ->
                            val dayNumber = idx + 1
                            val isSelected = selectedDayOfWeek == dayNumber
                            val isTodayTab = todayDayOfWeek == dayNumber
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                    selectedDayOfWeek = dayNumber
                                },
                                label = {
                                    Text(
                                        if (isTodayTab) "$label·今" else label,
                                        fontSize = 12.sp
                                    )
                                }
                            )
                        }
                    }
                }
            }

            if (selectedDayLessons.isEmpty()) {
                item(key = "empty_day") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "${WEEKDAY_LABELS.getOrElse(selectedDayOfWeek - 1) { "" }}暂无课程",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = {
                                editingOriginalLesson = null
                                isEditingLessonDialogOpen = true
                            }) {
                                Text("手动添加课程")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = selectedDayLessons,
                    key = { "${it.index}_${it.lesson.dayOfWeek}_${it.lesson.startMinuteOfDay}" }
                ) { item ->
                    val matchedLocation = dataStore?.let {
                        LessonLocationResolver.findCachedLocationForRoom(it, item.lesson.location)
                    }
                    LessonItemCard(
                        lesson = item.lesson,
                        matchedLocation = matchedLocation,
                        isResolving = resolvingRoomKey == item.lesson.location.trim(),
                        onEditClick = {
                            editingOriginalLesson = item.lesson
                            isEditingLessonDialogOpen = true
                        },
                        onResolveClick = { resolveSingleRoom(item.lesson.location) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonItemCard(
    lesson: ChaoxingLesson,
    matchedLocation: ChaoxingLocation?,
    isResolving: Boolean,
    onEditClick: () -> Unit,
    onResolveClick: () -> Unit
) {
    val isMatched = matchedLocation != null
    val timeText = "${CampusLocationTransferHelper.formatMinuteOfDay(lesson.startMinuteOfDay)} - ${
        CampusLocationTransferHelper.formatMinuteOfDay(lesson.endMinuteOfDay)
    }"
    val roomText = lesson.location.trim().ifBlank { "未填写教室" }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditClick() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        lesson.courseName.ifBlank { "未命名课程" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_clock_fading),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            timeText,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (lesson.teacherName.isNotBlank()) {
                            Text(
                                lesson.teacherName,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_edit),
                        contentDescription = "编辑教室",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painterResource(
                            if (isMatched) R.drawable.ic_map_pinned else R.drawable.ic_map_pin
                        ),
                        contentDescription = null,
                        tint = if (isMatched) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        roomText,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (isMatched) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                "已匹配坐标",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                } else if (lesson.location.isNotBlank()) {
                    TextButton(
                        onClick = onResolveClick,
                        enabled = !isResolving,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        if (isResolving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text("解析坐标", fontSize = 11.sp)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            "未设教室",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonEditorDialog(
    existingLesson: ChaoxingLesson?,
    defaultDayOfWeek: Int,
    dataStore: ChaoxingSignFakerDataStore?,
    onDismiss: () -> Unit,
    onSave: (ChaoxingLesson) -> Unit,
    onDelete: (() -> Unit)?,
    onOpenMapPicker: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHost = LocalSnackbarHostState.current
    val hapticFeedback = LocalHapticFeedback.current

    var courseName by remember(existingLesson) {
        mutableStateOf(existingLesson?.courseName.orEmpty())
    }
    var teacherName by remember(existingLesson) {
        mutableStateOf(existingLesson?.teacherName.orEmpty())
    }
    var roomLocation by remember(existingLesson) {
        mutableStateOf(existingLesson?.location.orEmpty())
    }
    var dayOfWeek by remember(existingLesson, defaultDayOfWeek) {
        mutableIntStateOf(existingLesson?.dayOfWeek?.takeIf { it in 1..7 } ?: defaultDayOfWeek)
    }
    var startTimeText by remember(existingLesson) {
        mutableStateOf(
            CampusLocationTransferHelper.formatMinuteOfDay(
                existingLesson?.startMinuteOfDay ?: 8 * 60
            )
        )
    }
    var endTimeText by remember(existingLesson) {
        mutableStateOf(
            CampusLocationTransferHelper.formatMinuteOfDay(
                existingLesson?.endMinuteOfDay ?: 9 * 60 + 40
            )
        )
    }
    var weeksText by remember(existingLesson) {
        mutableStateOf(
            existingLesson?.weeks?.ifBlank { "1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16" }
                ?: "1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16"
        )
    }
    var isResolvingOnline by remember { mutableStateOf(false) }
    var resolvedHint by remember(existingLesson, dataStore) {
        mutableStateOf(
            dataStore?.let {
                LessonLocationResolver.findCachedLocationForRoom(
                    it,
                    existingLesson?.location.orEmpty()
                )?.address
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existingLesson == null) "手动添加课程" else "编辑课程与教室")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = courseName,
                    onValueChange = { courseName = it },
                    label = { Text("课程名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = roomLocation,
                    onValueChange = { roomLocation = it },
                    label = { Text("上课教室 / 教学楼") },
                    placeholder = { Text("例如：主楼A302 或 信息楼") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val targetRoom = roomLocation.trim()
                            if (targetRoom.isEmpty()) {
                                snackbarHost.displaySnackbar("请先填写教室名称", coroutineScope)
                                return@OutlinedButton
                            }
                            isResolvingOnline = true
                            coroutineScope.launch {
                                runCatching {
                                    val found = LessonLocationResolver.resolveRoomOnline(
                                        context,
                                        targetRoom
                                    )
                                    if (found != null) {
                                        LessonLocationResolver.saveRoomLocationAndSync(
                                            context = context,
                                            roomName = targetRoom,
                                            location = found,
                                            isAutoFavorite = true,
                                            isUpdatePreferred = false
                                        )
                                        resolvedHint = found.address
                                        snackbarHost.displaySnackbar(
                                            "已绑定坐标：${found.address}",
                                            coroutineScope
                                        )
                                    } else {
                                        snackbarHost.displaySnackbar(
                                            "在线搜索未找到坐标，可去地图选点",
                                            coroutineScope
                                        )
                                    }
                                }.onFailure { throwable ->
                                    if (throwable is CancellationException) throw throwable
                                    throwable.snackbarReport(
                                        snackbarHost,
                                        coroutineScope,
                                        "检索坐标失败",
                                        hapticFeedback
                                    )
                                }
                                isResolvingOnline = false
                            }
                        },
                        enabled = !isResolvingOnline,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isResolvingOnline) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                painterResource(R.drawable.ic_search),
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("自动解析坐标", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onOpenMapPicker,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_map_pinned),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("地图选点", fontSize = 12.sp)
                    }
                }
                if (!resolvedHint.isNullOrBlank()) {
                    Text(
                        "已匹配坐标：$resolvedHint",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WEEKDAY_LABELS.forEachIndexed { idx, label ->
                        val dayVal = idx + 1
                        FilterChip(
                            selected = dayOfWeek == dayVal,
                            onClick = { dayOfWeek = dayVal },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it },
                        label = { Text("开始 HH:mm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTimeText,
                        onValueChange = { endTimeText = it },
                        label = { Text("结束 HH:mm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = teacherName,
                    onValueChange = { teacherName = it },
                    label = { Text("任课教师（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = weeksText,
                    onValueChange = { weeksText = it },
                    label = { Text("周次（逗号分隔）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (onDelete != null) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_delete),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("删除此课程", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = courseName.trim()
                    val startMinute = CampusLocationTransferHelper.parseTimeToMinuteOfDay(startTimeText)
                    val endMinute = CampusLocationTransferHelper.parseTimeToMinuteOfDay(endTimeText)
                    if (trimmedName.isEmpty()) {
                        snackbarHost.displaySnackbar("请填写课程名称", coroutineScope)
                        return@Button
                    }
                    if (startMinute == null || endMinute == null || endMinute <= startMinute) {
                        snackbarHost.displaySnackbar("请填写有效的起止时间（如 08:00）", coroutineScope)
                        return@Button
                    }
                    val updated = ChaoxingLesson.newBuilder()
                        .setCourseId(existingLesson?.courseId ?: 0L)
                        .setClassId(existingLesson?.classId ?: 0)
                        .setCourseName(trimmedName)
                        .setTeacherName(teacherName.trim())
                        .setDayOfWeek(dayOfWeek)
                        .setStartMinuteOfDay(startMinute)
                        .setEndMinuteOfDay(endMinute)
                        .setLocation(roomLocation.trim())
                        .setWeeks(weeksText.trim())
                        .build()
                    onSave(updated)
                }
            ) {
                Text("保存")
            }
        }
    )
}

@Composable
private fun LessonJsonTransferDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHost = LocalSnackbarHostState.current
    val hapticFeedback = LocalHapticFeedback.current

    var isImportTab by remember { mutableStateOf(false) }
    var isReplaceExisting by remember { mutableStateOf(false) }
    var exportedJson by remember { mutableStateOf("") }
    var importInput by remember { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            CampusLocationTransferHelper.readTextFromUri(context, uri)
                .onSuccess { content ->
                    importInput = content
                    val preview = CampusLocationTransferHelper.previewTransferJson(content).getOrNull()
                    if (preview != null) {
                        snackbarHost.displaySnackbar(
                            "已加载文件：${preview.lessonCount} 门课程、${preview.locationCount} 个教室坐标",
                            coroutineScope
                        )
                    } else {
                        snackbarHost.displaySnackbar("已读取文件内容，请确认 JSON 格式", coroutineScope)
                    }
                }
                .onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                    throwable.snackbarReport(
                        snackbarHost,
                        coroutineScope,
                        "读取文件失败",
                        hapticFeedback
                    )
                }
        }
    }

    LaunchedEffect(Unit) {
        exportedJson = runCatching {
            CampusLocationTransferHelper.exportLessonsJson(context)
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            ""
        }
    }

    val importPreview = remember(importInput) {
        if (importInput.isBlank()) {
            null
        } else {
            CampusLocationTransferHelper.previewTransferJson(importInput).getOrNull()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("课表 / 联包 JSON 导出与导入") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isImportTab,
                        onClick = { isImportTab = false },
                        label = { Text("导出课表") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isImportTab,
                        onClick = { isImportTab = true },
                        label = { Text("导入课表 / 联包") },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!isImportTab) {
                    OutlinedTextField(
                        value = exportedJson,
                        onValueChange = {},
                        readOnly = true,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            copyPlainTextToClipboard(context, "campus_lessons_v1", exportedJson)
                            snackbarHost.displaySnackbar("已复制课表 JSON 到剪贴板", coroutineScope)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("复制课表 JSON")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf("application/json", "text/plain", "*/*")
                            )
                        },
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_package_open),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("选择 .json 文件导入", fontSize = 13.sp)
                    }
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        placeholder = { Text("粘贴课表 / 联包 JSON 或选择文件...") },
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (importPreview != null) {
                        Text(
                            "识别结果：${importPreview.lessonCount} 门课程、${importPreview.locationCount} 个教室坐标",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("导入前清空现有课表", fontSize = 13.sp)
                        Switch(
                            checked = isReplaceExisting,
                            onCheckedChange = { isReplaceExisting = it },
                            enabled = !isWorking
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val pasted = readPlainTextFromClipboard(context)
                                if (pasted.isNullOrBlank()) {
                                    snackbarHost.displaySnackbar("剪贴板为空", coroutineScope)
                                } else {
                                    importInput = pasted
                                }
                            },
                            enabled = !isWorking,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("粘贴", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                if (isWorking) return@Button
                                isWorking = true
                                coroutineScope.launch {
                                    CampusLocationTransferHelper.importAnyJson(
                                        context = context,
                                        rawJson = importInput,
                                        isReplaceExistingLessons = isReplaceExisting
                                    ).onSuccess { result ->
                                        snackbarHost.displaySnackbar(
                                            CampusLocationTransferHelper.formatImportSummary(result),
                                            coroutineScope
                                        )
                                        onDismiss()
                                    }.onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                        throwable.snackbarReport(
                                            snackbarHost,
                                            coroutineScope,
                                            "导入失败",
                                            hapticFeedback
                                        )
                                    }
                                    isWorking = false
                                }
                            },
                            enabled = !isWorking && importInput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("导入", fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}
