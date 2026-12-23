/*
 * Copyright (c) 2025-2026, @aquamarine5 (@海蓝色的咕咕鸽). All Rights Reserved.
 * Author: aquamarine5@163.com (Github: https://github.com/aquamarine5) and Brainspark (previously RenegadeCreation)
 * Repository: https://github.com/aquamarine5/ChaoxingSignFaker
 */

package org.aquamarine5.brainspark.chaoxingsignfaker.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import org.aquamarine5.brainspark.chaoxingsignfaker.R
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingCourseHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingHttpClient
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingIMHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingLessonHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingSignHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CenterCircularProgressIndicator
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CourseInfoColumnCard
import org.aquamarine5.brainspark.chaoxingsignfaker.components.HomeLocationCard
import org.aquamarine5.brainspark.chaoxingsignfaker.components.NetworkExceptionComponent
import org.aquamarine5.brainspark.chaoxingsignfaker.components.QRCodeScanComponent
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingCourseEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingGroupSignActivityEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.RecommendActivityEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.SignDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.signer.ChaoxingQRCodeSigner
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ChaoxingPredictableException
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LessonLocationResolver
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalImageLoader
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalSnackbarHostState
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.SignNotificationHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.chaoxingDataStore
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.displaySnackbar
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.isDevelopedMode
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.sentryReport
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.snackbarReport
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@Serializable
data class CourseListDestination(
    val isCloneSession: Boolean = false
)

@Serializable
object SignGraphDestination

private const val SORT_TOP = 100
private const val SORT_STAR = 10
private const val SORT_UNFAVOURED = 5
private const val SORT_COMMON = 0

private fun resolveSignType(destination: SignDestination): String? =
    when (destination) {
        is GetLocationDestination -> "location"
        is GestureSignDestination -> "gesture"
        is PasswordSignDestination -> "password"
        is PhotoSignDestination -> "photo"
        is QRCodeSignDestination -> "qrcode"
        else -> null
    }

@Composable
fun CourseListScreen(
    destination: CourseListDestination,
    navToDetailDestination: (CourseDetailDestination) -> Unit,
    navToSignActivityDestination: (SignDestination) -> Unit,
    navToLoginDestination: () -> Unit,
    navToGroupDestination: (isCloneSession: Boolean) -> Unit,
    navToFavoriteLocationSetting: () -> Unit = {},
    navToTimetableDestination: () -> Unit = {}
) {
    val imageLoader = LocalImageLoader.current
    val activeClient = ChaoxingHttpClient.getClientInstanceOrClone(destination.isCloneSession)
    val courseCacheKey = "${activeClient?.phoneNumber}:${activeClient?.configuredFid}"
    var savedCourseCacheKey by rememberSaveable { mutableStateOf(courseCacheKey) }
    val activitiesData =
        rememberSaveable(saver = ChaoxingCourseEntity.Saver) { mutableStateListOf() }
    val preferredClassIds = rememberSaveable {
        mutableListOf<Int>()
    }
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val snackbarHost = LocalSnackbarHostState.current
    var lessonSignActivities by remember { mutableStateOf<List<RecommendActivityEntity>?>(null) }
    var imSignReminders by remember { mutableStateOf<List<ChaoxingGroupSignActivityEntity>?>(null) }
    var isFetchedFailure by remember { mutableStateOf<Result<*>?>(null) }
    var isResolvingLessonLocation by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val activityTimeFormatter = remember {
        DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())
    }
    var isQRCodeScanning by remember { mutableStateOf(false) }
    var isChaoxingAppUiStyle by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        context.chaoxingDataStore.data.first().preferences.let {
            isChaoxingAppUiStyle = it.isChaoxingAppUiStyle
        }
    }
    val isQRCodeScanPause = remember { mutableStateOf(false) }
    val isQRCodeResolving = remember { mutableStateOf(false) }
    val closeQRCodeScanner = {
        isQRCodeScanning = false
        isQRCodeResolving.value = false
        isQRCodeScanPause.value = false
    }
    LaunchedEffect(courseCacheKey) {
        if (savedCourseCacheKey != courseCacheKey) {
            activitiesData.clear()
            preferredClassIds.clear()
            lessonSignActivities = null
            imSignReminders = null
            isFetchedFailure = null
            savedCourseCacheKey = courseCacheKey
        }
        withContext(Dispatchers.IO) {
            launch {
                runCatching {
                    val schedule = context.chaoxingDataStore.data.first().classSchedule
                    if (schedule.lastFetchTimestamp +
                        ChaoxingLessonHelper.LESSONS_CACHE_INTERVAL <
                        System.currentTimeMillis() || schedule.lessonsList.isEmpty()
                    ) {
                        ChaoxingHttpClient.getClientInstanceOrClone(destination.isCloneSession)
                            ?.let { ChaoxingLessonHelper.refreshLessons(it, context) }
                    }
                }.onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                    throwable.snackbarReport(snackbarHost, coroutineScope, "刷新课表失败", hapticFeedback)
                }
            }
            if (activitiesData.isEmpty()) {
                isFetchedFailure = runCatching {
                    val datastoreData = context.chaoxingDataStore.data.first()
                    preferredClassIds.addAll(
                        datastoreData.preferClassIdList.reversed()
                    )
                    ChaoxingHttpClient.getClientInstanceOrClone(destination.isCloneSession)
                        ?.let { httpClient ->
                            val fetchedCourses = ChaoxingCourseHelper.getAllCourse(
                                httpClient,
                                context,
                                destination.isCloneSession,
                                navToLoginDestination
                            )
                            activitiesData.addAll(fetchedCourses.filter {
                                preferredClassIds.contains(it.classId)
                            }.map {
                                it.apply {
                                    isPreferred.value = true
                                }
                            } + fetchedCourses.filter {
                                !preferredClassIds.contains(it.classId)
                            })
                            launch {
                                runCatching {
                                    ChaoxingIMHelper.refreshIMGroupClassIds(context, fetchedCourses)
                                }.onFailure { throwable ->
                                    if (throwable is CancellationException) throw throwable
                                }
                            }
                        }
                }.onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                    throwable.snackbarReport(
                        snackbarHost,
                        coroutineScope,
                        "获取课程列表失败",
                        hapticFeedback
                    )
                }
            }
            launch {
                while (isActive) {
                    val httpClient =
                        ChaoxingHttpClient.getClientInstanceOrClone(destination.isCloneSession)
                            ?: break
                    runCatching {
                        val fetchedActivities =
                            ChaoxingLessonHelper.checkCurrentLessonSignActivities(
                                httpClient, context, activitiesData.toList()
                            )
                        lessonSignActivities = fetchedActivities
                        if (fetchedActivities.isNotEmpty()) {
                            val preferences = context.chaoxingDataStore.data.first().preferences
                            if (preferences.isSignNotificationEnabled) {
                                fetchedActivities.forEach { activity ->
                                    val resolvedDestination = runCatching {
                                        withTimeoutOrNull(3000L) {
                                            activity.destination.await()
                                        }
                                    }.getOrElse { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                        null
                                    }
                                    val signType = resolvedDestination?.let { resolveSignType(it) }
                                    SignNotificationHelper.notifySignActivity(
                                        context = context,
                                        activity = activity,
                                        activeId = resolvedDestination?.activeId,
                                        signType = signType,
                                        fid = httpClient.configuredFid
                                    )
                                }
                            }
                        }
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                    }
                    val pollIntervalMs = runCatching {
                        SignNotificationHelper.computeAdaptivePollIntervalMs(context)
                    }.getOrElse { throwable ->
                        if (throwable is CancellationException) throw throwable
                        SignNotificationHelper.POLL_INTERVAL_IDLE_MS
                    }
                    delay(pollIntervalMs)
                }
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .padding(16.dp, 0.dp, 16.dp, 0.dp)
        ) {
            Crossfade(isFetchedFailure) { v ->
                if (activitiesData.isNotEmpty()) {
                    var isPullToRefresh by remember { mutableStateOf(false) }
                    PullToRefreshBox(
                        isRefreshing = isPullToRefresh,
                        onRefresh = {
                            isPullToRefresh = true
                            coroutineScope.launch(Dispatchers.IO) {
                                isFetchedFailure = runCatching {
                                    ChaoxingHttpClient.getClientInstanceOrClone(destination.isCloneSession)
                                        ?.let { httpClient ->
                                            ChaoxingCourseHelper.getAllCourse(
                                                httpClient,
                                                context,
                                                destination.isCloneSession,
                                                navToLoginDestination
                                            )
                                                .apply {
                                                    val newActivities = this.filter {
                                                        preferredClassIds.contains(it.classId)
                                                    }.map {
                                                        it.apply {
                                                            isPreferred.value = true
                                                        }
                                                    } + this.filter {
                                                        !preferredClassIds.contains(it.classId)
                                                    }
                                                    activitiesData.clear()
                                                    activitiesData.addAll(newActivities)
                                                }
                                        }
                                    ChaoxingHttpClient.getClientInstanceOrClone(destination.isCloneSession)
                                        ?.let {
                                            lessonSignActivities =
                                                ChaoxingLessonHelper.checkCurrentLessonSignActivities(
                                                    it, context, activitiesData.toList()
                                                )
                                        }
                                }.onFailure { throwable ->
                                    if (throwable is CancellationException) throw throwable
                                    throwable.snackbarReport(
                                        snackbarHost,
                                        coroutineScope,
                                        "获取课程列表失败",
                                        hapticFeedback
                                    )
                                }
                                delay(500.milliseconds)
                                isPullToRefresh = false
                            }
                        }
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            var debouncePreviousTime by remember { mutableLongStateOf(0L) }
                            var searchQuery by rememberSaveable { mutableStateOf("") }
                            val filteredActivities =
                                if (searchQuery.isBlank()) activitiesData
                                else activitiesData.filter {
                                    it.courseName.contains(searchQuery, ignoreCase = true) ||
                                            (it.teacherName?.contains(
                                                searchQuery,
                                                ignoreCase = true
                                            ) == true) ||
                                            (it.schools?.contains(
                                                searchQuery,
                                                ignoreCase = true
                                            ) == true)
                                }
                            val groupedCourses = remember(filteredActivities.toList()) {
                                filteredActivities.groupBy { it.courseName to it.courseId }.values.toList()
                            }
                            LazyColumn {
                                item {
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "课程",
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.ContextClick
                                                    )
                                                    navToGroupDestination(destination.isCloneSession)
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_users_round),
                                                    contentDescription = "群聊",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp)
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
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.ContextClick
                                                    )
                                                    isQRCodeScanPause.value = false
                                                    isQRCodeResolving.value = false
                                                    isQRCodeScanning = true
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(
                                                    horizontal = 10.dp,
                                                    vertical = 6.dp
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(38.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_scan_qr_code),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    "扫码",
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = {
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.ContextClick
                                                    )
                                                    navToTimetableDestination()
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(
                                                    horizontal = 10.dp,
                                                    vertical = 6.dp
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(38.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_calendar_arrow_up),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    "课表",
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            FilledTonalButton(
                                                enabled = !isResolvingLessonLocation,
                                                onClick = {
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.ContextClick
                                                    )
                                                    if (isResolvingLessonLocation) return@FilledTonalButton
                                                    isResolvingLessonLocation = true
                                                    coroutineScope.launch {
                                                        runCatching {
                                                            val resolved =
                                                                LessonLocationResolver.resolveForSign(
                                                                    context
                                                                )
                                                            if (resolved != null) {
                                                                val prefs =
                                                                    context.chaoxingDataStore.data.first().preferences
                                                                LessonLocationResolver.saveRoomLocationAndSync(
                                                                    context = context,
                                                                    roomName = resolved.roomName,
                                                                    location = resolved.location,
                                                                    isAutoFavorite = prefs.isAutoFavoriteLessonLocation,
                                                                    isUpdatePreferred = true
                                                                )
                                                                hapticFeedback.performHapticFeedback(
                                                                    HapticFeedbackType.Confirm
                                                                )
                                                                snackbarHost.displaySnackbar(
                                                                    "已切换当前教室：${resolved.roomName}",
                                                                    coroutineScope
                                                                )
                                                            } else {
                                                                snackbarHost.displaySnackbar(
                                                                    "未找到当前上课教室，请先在课表中维护教室坐标",
                                                                    coroutineScope
                                                                )
                                                            }
                                                        }.onFailure { throwable ->
                                                            if (throwable is CancellationException) throw throwable
                                                            throwable.snackbarReport(
                                                                snackbarHost,
                                                                coroutineScope,
                                                                "切换课表教室位置失败",
                                                                hapticFeedback
                                                            )
                                                        }
                                                        isResolvingLessonLocation = false
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(
                                                    horizontal = 10.dp,
                                                    vertical = 6.dp
                                                ),
                                                modifier = Modifier
                                                    .weight(1.25f)
                                                    .height(38.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_map_pinned),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    if (isResolvingLessonLocation) "匹配中..." else "课表定位",
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                    item {
                                        HomeLocationCard(
                                            onOpenMapManager = navToFavoriteLocationSetting
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                    item {
                                        val activePromptItems = remember(
                                            imSignReminders,
                                            lessonSignActivities
                                        ) {
                                            buildList {
                                                imSignReminders?.forEach { item ->
                                                    add(
                                                        SignActivityPromptItem(
                                                            item.courseName,
                                                            item.startTimeTitle,
                                                            item.title,
                                                            ChaoxingSignHelper.getPredictedSignIconRes(
                                                                item.activeTypeName
                                                            ),
                                                            item.signDestination
                                                        )
                                                    )
                                                }
                                                lessonSignActivities?.forEach { item ->
                                                    add(
                                                        SignActivityPromptItem(
                                                            item.className,
                                                            activityTimeFormatter.format(
                                                                Instant.ofEpochMilli(item.startTime)
                                                            ),
                                                            item.activityName,
                                                            null,
                                                            item.destination
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        AnimatedVisibility(
                                            activePromptItems.isNotEmpty(),
                                            enter = fadeIn() + slideInVertically(),
                                            modifier = Modifier.padding(bottom = 10.dp)
                                        ) {
                                            SignActivityPromptCard(
                                                items = activePromptItems,
                                                onNavigateToSignActivity = navToSignActivityDestination
                                            )
                                        }
                                    }
                                    stickyHeader(key = "course_search") {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.background,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                OutlinedTextField(
                                                    value = searchQuery,
                                                    onValueChange = { searchQuery = it },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 2.dp, bottom = 4.dp),
                                                    placeholder = { Text("搜索课程名称 / 老师 / 学校") },
                                                    leadingIcon = {
                                                        Icon(
                                                            painterResource(R.drawable.ic_search),
                                                            contentDescription = "搜索"
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        if (searchQuery.isNotEmpty()) {
                                                            IconButton(onClick = {
                                                                hapticFeedback.performHapticFeedback(
                                                                    HapticFeedbackType.ContextClick
                                                                )
                                                                searchQuery = ""
                                                            }) {
                                                                Icon(
                                                                    painterResource(R.drawable.ic_x),
                                                                    contentDescription = "清除搜索"
                                                                )
                                                            }
                                                        }
                                                    },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (searchQuery.isNotBlank() && groupedCourses.isEmpty()) {
                                        item {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(vertical = 24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    painterResource(R.drawable.ic_circle_question_mark),
                                                    null
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text("没有找到与“$searchQuery”匹配的课程")
                                            }
                                        }
                                    }
                                    item {
                                        Spacer(modifier = Modifier.height(5.dp))
                                    }
                                    items(
                                        groupedCourses,
                                        key = { "${it.first().courseId}_${it.first().courseName}" }) { group ->
                                        val data = group.first()
                                        val groupClassIds =
                                            remember(group) { group.map { it.classId }.toSet() }
                                        Column(
                                            modifier = Modifier.animateItem(
                                                placementSpec = spring(
                                                    stiffness = Spring.StiffnessMediumLow,
                                                    visibilityThreshold = IntOffset.VisibilityThreshold
                                                ),
                                                fadeInSpec = spring(
                                                    stiffness = Spring.StiffnessMedium
                                                ),
                                                fadeOutSpec = spring(
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                        ) {
                                            CourseInfoColumnCard(
                                                data,
                                                imageLoader,
                                                mergedCount = group.size,
                                                mergedClassIds = remember(group) { group.map { it.classId } },
                                                onPreferredResort = { isPreferred ->
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.ContextClick
                                                    )
                                                    if (isPreferred)
                                                        coroutineScope.launch {
                                                            val classIdsToAdd =
                                                                groupClassIds.filterNot {
                                                                    preferredClassIds.contains(it)
                                                                }
                                                            context.chaoxingDataStore.updateData {
                                                                it.toBuilder()
                                                                    .addAllPreferClassId(
                                                                        classIdsToAdd
                                                                    )
                                                                    .build()
                                                            }
                                                            preferredClassIds.addAll(classIdsToAdd)
                                                            group.forEach {
                                                                it.isPreferred.value = true
                                                            }
                                                            activitiesData.sortByDescending {
                                                                if (groupClassIds.contains(it.classId))
                                                                    return@sortByDescending SORT_TOP
                                                                if (preferredClassIds.contains(
                                                                        it.classId
                                                                    )
                                                                ) return@sortByDescending SORT_STAR
                                                                else return@sortByDescending SORT_COMMON
                                                            }
                                                        }
                                                    else {
                                                        coroutineScope.launch {
                                                            context.chaoxingDataStore.updateData { dataStore ->
                                                                dataStore.toBuilder().apply {
                                                                    val newList =
                                                                        preferClassIdList.filterNot {
                                                                            groupClassIds.contains(
                                                                                it
                                                                            )
                                                                        }
                                                                    clearPreferClassId()
                                                                    addAllPreferClassId(newList)
                                                                }.build()
                                                            }
                                                            preferredClassIds.removeAll(
                                                                groupClassIds
                                                            )
                                                            group.forEach {
                                                                it.isPreferred.value = false
                                                            }
                                                            activitiesData.sortByDescending {
                                                                if (groupClassIds.contains(it.classId))
                                                                    return@sortByDescending SORT_UNFAVOURED
                                                                if (preferredClassIds.contains(
                                                                        it.classId
                                                                    )
                                                                ) return@sortByDescending SORT_STAR
                                                                else return@sortByDescending SORT_COMMON
                                                            }
                                                        }
                                                    }
                                                }
                                            ) {
                                                val currentTime = System.currentTimeMillis()
                                                if (currentTime - debouncePreviousTime < 1000)
                                                    return@CourseInfoColumnCard
                                                debouncePreviousTime = currentTime
                                                hapticFeedback.performHapticFeedback(
                                                    HapticFeedbackType.ContextClick
                                                )
                                                navToDetailDestination(CourseDetailDestination(group))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (v == null) {
                        CenterCircularProgressIndicator()
                    } else if (v.isFailure) {
                        NetworkExceptionComponent(v.exceptionOrNull()!!) {
                            coroutineScope.launch {
                                isFetchedFailure = runCatching {
                                    ChaoxingHttpClient.getClientInstanceOrClone(destination.isCloneSession)
                                        ?.let { httpClient ->
                                            ChaoxingCourseHelper.getAllCourse(
                                                httpClient,
                                                context,
                                                destination.isCloneSession,
                                                navToLoginDestination
                                            )
                                                .apply {
                                                    activitiesData.addAll(this.filter {
                                                        preferredClassIds.contains(it.classId)
                                                    }.map {
                                                        it.apply {
                                                            isPreferred.value = true
                                                        }
                                                    } + this.filter {
                                                        !preferredClassIds.contains(it.classId)
                                                    })
                                                }
                                        }
                                    ChaoxingHttpClient.getClientInstanceOrClone(destination.isCloneSession)
                                        ?.let {
                                            lessonSignActivities =
                                                ChaoxingLessonHelper.checkCurrentLessonSignActivities(
                                                    it, context, activitiesData.toList()
                                                )
                                        }
                                }.onFailure { throwable ->
                                    if (throwable is CancellationException) throw throwable
                                    throwable.snackbarReport(
                                        snackbarHost,
                                        coroutineScope,
                                        "获取课程列表失败",
                                        hapticFeedback
                                    )
                                }
                            }
                            isFetchedFailure = null
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(painterResource(R.drawable.ic_circle_question_mark), null)
                                Text("暂无课程，请检查登录的学习通账号是否正确。")
                            }
                        }
                    }
                }
            }
        AnimatedVisibility(
            isQRCodeScanning,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(300)
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(400),
                targetOffsetX = { (it * 1.5).toInt() }
            )
        ) {
            BackHandler(isQRCodeScanning, closeQRCodeScanner)
            QRCodeScanComponent(
                isPause = isQRCodeScanPause,
                isLoading = isQRCodeResolving,
                isChaoxingAppUiStyle = isChaoxingAppUiStyle,
                onClose = closeQRCodeScanner,
                onScanResult = { barcode ->
                    if (isQRCodeScanPause.value) return@QRCodeScanComponent
                    isQRCodeScanPause.value = true
                    isQRCodeResolving.value = true
                    coroutineScope.launch {
                        runCatching {
                            val parseResult = ChaoxingQRCodeSigner.parseQRCode(barcode)
                            val httpClient = ChaoxingHttpClient.getClientInstanceOrClone(
                                destination.isCloneSession
                            ) ?: throw ChaoxingPredictableException("请先登录后再扫描签到二维码")
                            ChaoxingSignHelper.getScannedQRCodeDestination(
                                httpClient,
                                parseResult,
                                destination.isCloneSession
                            )
                        }.onSuccess { scannedDestination ->
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            isQRCodeResolving.value = false
                            isQRCodeScanning = false
                            navToSignActivityDestination(scannedDestination)
                        }.onFailure { throwable ->
                            if (throwable is CancellationException) throw throwable
                            (throwable as? ChaoxingQRCodeSigner.QRCodeParseException)?.let {
                                if (isDevelopedMode)
                                    snackbarHost.displaySnackbar(it.rawValue, coroutineScope)
                            } ?: throwable.sentryReport()
                            throwable.snackbarReport(
                                snackbarHost,
                                coroutineScope,
                                "无法识别该签到二维码",
                                hapticFeedback
                            )
                            isQRCodeResolving.value = false
                            delay(1.seconds)
                            isQRCodeScanPause.value = false
                        }
                    }
                }
            ) {}
        }
    }
}

private data class SignActivityPromptItem(
    val className: String,
    val timeText: String,
    val activityName: String,
    val iconRes: Int?,
    val destination: Deferred<SignDestination>
)

@Composable
private fun SignActivityPromptCard(
    items: List<SignActivityPromptItem>,
    onNavigateToSignActivity: (SignDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val hapticFeedback = LocalHapticFeedback.current
    val snackbarHost = LocalSnackbarHostState.current
    val coroutineScope = rememberCoroutineScope()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        border = BorderStroke(
            0.5.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "当前可签到",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        item.iconRes?.let { painterResource(it) }
                            ?: painterResource(R.drawable.ic_lightbulb),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.className,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${item.activityName} · ${item.timeText}",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            hapticFeedback.performHapticFeedback(
                                HapticFeedbackType.ContextClick
                            )
                            coroutineScope.launch {
                                runCatching { item.destination.await() }
                                    .onSuccess {
                                        onNavigateToSignActivity(it)
                                    }
                                    .onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                        throwable.snackbarReport(
                                            snackbarHost,
                                            coroutineScope,
                                            "获取签到活动信息失败",
                                            hapticFeedback
                                        )
                                    }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("签到", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
