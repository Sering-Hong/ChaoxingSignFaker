/*
 * Copyright (c) 2025-2026, @aquamarine5 (@海蓝色的咕咕鸽). All Rights Reserved.
 * Author: aquamarine5@163.com (Github: https://github.com/aquamarine5) and Brainspark (previously RenegadeCreation)
 * Repository: https://github.com/aquamarine5/ChaoxingSignFaker
 */

package org.aquamarine5.brainspark.chaoxingsignfaker.screen

import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.aquamarine5.brainspark.chaoxingsignfaker.BuildConfig
import org.aquamarine5.brainspark.chaoxingsignfaker.R
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingDeviceInfoHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingHttpClient
import org.aquamarine5.brainspark.chaoxingsignfaker.components.AnalyserCard
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CurrentDataStoreDialog
import org.aquamarine5.brainspark.chaoxingsignfaker.components.SnackbarAlertDialog
import org.aquamarine5.brainspark.chaoxingsignfaker.components.SponsorAlertDialog
import org.aquamarine5.brainspark.chaoxingsignfaker.components.SwitchToChaoxingAppUiStyleTipsDialog
import org.aquamarine5.brainspark.chaoxingsignfaker.components.chaoxingClientInfo
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingClientInfo
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalImageLoader
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalSnackbarHostState
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.OnlyAppDevelopedMode
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.UMengHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.chaoxingDataStore
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.displaySnackbar
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.isDevelopedMode
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.sentryReport
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.snackbarReport
import org.aquamarine5.brainspark.stackbricks.StackbricksComponent
import org.aquamarine5.brainspark.stackbricks.StackbricksEventTrigger
import org.aquamarine5.brainspark.stackbricks.StackbricksService
import org.aquamarine5.brainspark.stackbricks.StackbricksVersionData

@Serializable
object SettingGraphDestination

@Serializable
object SettingDestination

private const val BYPASS_BLOCKED_CHECKING_KEY = "ggg1215love"

@OnlyAppDevelopedMode
private const val COMMAND_SET_RANK_COUNT_PREFIX = "setRankCount"

@OnlyAppDevelopedMode
private const val COMMAND_ALWAYS_FORCE_SIGN_PREFIX = "alwaysForceSign "

var isAlwaysForceSign by mutableStateOf(false)

var isAllowExternalQuerySettingTipsRequested by mutableStateOf(false)

@Composable
fun SettingScreen(
    stackbricksService: StackbricksService,
    naviToLoginScreen: () -> Unit,
    naviToFavoriteLocationSetting: () -> Unit = {}
) {
    val imageLoader = LocalImageLoader.current
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHostState.current
    val activeClient = ChaoxingHttpClient.cloneInstance ?: ChaoxingHttpClient.instance
    val displayUserEntity = activeClient?.userEntity
    val dataStoreState by context.chaoxingDataStore.data.collectAsState(initial = null)
    val savedLocationCount = dataStoreState?.locationsCount ?: 0
    val totalSignCount = dataStoreState?.analysis?.let {
        it.photoSign + it.locationSign + it.qrcodeSign + it.clickSign + it.gestureSign + it.passwordSign
    } ?: 0
    val currentSchoolName = remember(activeClient, activeClient?.configuredFid) {
        activeClient?.let { client ->
            client.userEntity.fidList.firstOrNull { it.first == client.configuredFid }?.second
        }
    }

    fun currentClientName() =
        (ChaoxingHttpClient.cloneInstance ?: ChaoxingHttpClient.instance)?.name.orEmpty()

    var isShowSignoffDialog by remember { mutableStateOf(false) }
    var isBypassBlockedChecking by remember { mutableStateOf(false) }
    var isUnblockDialog by remember { mutableStateOf(false) }
    var isIgnoreAllConsistentDeviceCodeComponents by remember { mutableStateOf(false) }
    var isAllowExternalProviderFetchInformation by remember { mutableStateOf(false) }
    var isChaoxingAppUiStyle by remember { mutableStateOf(false) }
    var isSwitchToChaoxingAppUiStyleTipsDialogVisible by remember { mutableStateOf(false) }
    var isExternalProviderInformationTipsDialogVisible by remember { mutableStateOf(false) }
    var isUiDevelopedMode by remember { mutableStateOf(isDevelopedMode) }
    var isShowSponsorDialog by remember { mutableStateOf(false) }
    var isShowCustomizeClientDialog by remember { mutableStateOf(false) }
    var isAnalyserExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        context.chaoxingDataStore.data.first().apply {
            isBypassBlockedChecking = bypassBlockedChecking
            isIgnoreAllConsistentDeviceCodeComponents =
                preferences.isIgnoreAllConsistentDeviceCodeComponents
            isAllowExternalProviderFetchInformation =
                preferences.isAllowExternalProviderFetchInformation
            isChaoxingAppUiStyle = preferences.isChaoxingAppUiStyle
        }
        if (isAllowExternalQuerySettingTipsRequested) {
            isAllowExternalQuerySettingTipsRequested = false
            isExternalProviderInformationTipsDialogVisible = true
        }
        launch(Dispatchers.IO) {
            runCatching {
                stackbricksService.deleteTemp()
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                throwable.sentryReport()
            }
        }
    }

    fun setIgnoreAllConsistentDeviceCodeComponents(isChecked: Boolean) {
        isIgnoreAllConsistentDeviceCodeComponents = isChecked
        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
        coroutineScope.launch(Dispatchers.IO) {
            runCatching {
                context.chaoxingDataStore.updateData {
                    it.toBuilder().setPreferences(
                        it.preferences.toBuilder()
                            .setIsIgnoreAllConsistentDeviceCodeComponents(isChecked)
                            .build()
                    ).build()
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                throwable.sentryReport()
            }
        }
    }

    fun setAllowExternalProviderFetchInformation(isChecked: Boolean) {
        isAllowExternalProviderFetchInformation = isChecked
        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
        coroutineScope.launch(Dispatchers.IO) {
            runCatching {
                context.chaoxingDataStore.updateData {
                    it.toBuilder().setPreferences(
                        it.preferences.toBuilder()
                            .setIsAllowExternalProviderFetchInformation(isChecked)
                            .build()
                    ).build()
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                throwable.sentryReport()
            }
        }
    }

    fun setChaoxingAppUiStyle(isChecked: Boolean) {
        isChaoxingAppUiStyle = isChecked
        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
        coroutineScope.launch(Dispatchers.IO) {
            runCatching {
                context.chaoxingDataStore.updateData {
                    it.toBuilder().setPreferences(
                        it.preferences.toBuilder()
                            .setIsChaoxingAppUiStyle(isChecked)
                            .build()
                    ).build()
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                throwable.sentryReport()
            }
        }
    }

    fun setDevelopedMode(isChecked: Boolean) {
        isUiDevelopedMode = isChecked
        isDevelopedMode = isChecked
        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
        coroutineScope.launch(Dispatchers.IO) {
            runCatching {
                context.chaoxingDataStore.updateData {
                    it.toBuilder().setPreferences(
                        it.preferences.toBuilder()
                            .setIsDevelopedMode(isChecked)
                            .build()
                    ).build()
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                throwable.sentryReport()
            }
        }
    }

    if (isShowSponsorDialog) {
        SponsorAlertDialog {
            isShowSponsorDialog = false
        }
    }

    if (isShowCustomizeClientDialog) {
        CustomizeClientDialog(
            onDismiss = { isShowCustomizeClientDialog = false }
        )
    }

    if (isUnblockDialog) {
        var inputPassword by remember { mutableStateOf("") }
        SnackbarAlertDialog(
            onDismissRequest = { isUnblockDialog = false },
            title = { Text("输入密码：") },
            text = {
                TextField(
                    inputPassword,
                    onValueChange = { inputPassword = it },
                    label = { Text("密码") }
                )
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    isUnblockDialog = false
                }) {
                    Text("取消")
                }
            },
            confirmButton = {
                val dialogSnackbarHost = LocalSnackbarHostState.current
                Button(onClick = {
                    if (inputPassword == BYPASS_BLOCKED_CHECKING_KEY) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        coroutineScope.launch(Dispatchers.IO) {
                            runCatching {
                                isBypassBlockedChecking = true
                                dialogSnackbarHost.displaySnackbar(
                                    "成功解锁@BypassBlockedChecking",
                                    coroutineScope
                                )
                                context.chaoxingDataStore.updateData {
                                    it.toBuilder().setBypassBlockedChecking(true).build()
                                }
                            }.onFailure { throwable ->
                                if (throwable is CancellationException) throw throwable
                                throwable.sentryReport()
                            }
                        }
                    } else if (inputPassword.startsWith(COMMAND_SET_RANK_COUNT_PREFIX)) {
                        inputPassword.substringAfter(COMMAND_SET_RANK_COUNT_PREFIX).toIntOrNull()
                            ?.let { count ->
                                coroutineScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        context.chaoxingDataStore.updateData {
                                            it.toBuilder().setPreferences(
                                                it.preferences.toBuilder()
                                                    .setDisplayRankCount(count.coerceAtLeast(5))
                                            ).build()
                                        }
                                        dialogSnackbarHost.displaySnackbar(
                                            "已设置排行榜显示数量为$count",
                                            coroutineScope
                                        )
                                    }.onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                        throwable.sentryReport()
                                    }
                                }
                            }
                    } else if (inputPassword.startsWith(COMMAND_ALWAYS_FORCE_SIGN_PREFIX)) {
                        inputPassword.substringAfter(COMMAND_ALWAYS_FORCE_SIGN_PREFIX)
                            .toBooleanStrictOrNull()
                            ?.let { isForceValue ->
                                coroutineScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        context.chaoxingDataStore.updateData {
                                            it.toBuilder().setPreferences(
                                                it.preferences.toBuilder()
                                                    .setAlwaysForceSign(isForceValue)
                                            ).build()
                                        }
                                        dialogSnackbarHost.displaySnackbar(
                                            "已设置${if (isForceValue) "总是强制签到" else "不总是强制签到"}",
                                            coroutineScope
                                        )
                                    }.onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                        throwable.sentryReport()
                                    }
                                }
                            }
                    } else {
                        dialogSnackbarHost.displaySnackbar("密码错误", coroutineScope)
                    }
                }) {
                    Text("确认")
                }
            }
        )
    }

    if (isShowSignoffDialog) {
        SnackbarAlertDialog(
            onDismissRequest = { isShowSignoffDialog = false },
            title = { Text("确定要登出吗？") },
            text = { Text("当你登出时，你的签到统计数据和代签用户不会丢失。") },
            dismissButton = {
                OutlinedButton(onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    isShowSignoffDialog = false
                }) {
                    Text("取消")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        coroutineScope.launch {
                            runCatching {
                                ChaoxingHttpClient.cloneInstance = null
                                context.chaoxingDataStore.updateData {
                                    it.toBuilder()
                                        .clearLoginSession()
                                        .build()
                                }
                                UMengHelper.profileSignOff()
                                naviToLoginScreen()
                            }.onFailure { throwable ->
                                if (throwable is CancellationException) throw throwable
                                throwable.sentryReport()
                            }
                        }
                    }
                ) {
                    Text("登出")
                }
            }
        )
    }

    if (isExternalProviderInformationTipsDialogVisible) {
        SnackbarAlertDialog(
            onDismissRequest = {
                isExternalProviderInformationTipsDialogVisible = false
            },
            confirmButton = {
                Button(onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    isExternalProviderInformationTipsDialogVisible = false
                }) {
                    Text("我知道了")
                }
            },
            icon = {
                Icon(painterResource(R.drawable.ic_info), contentDescription = null)
            },
            text = {
                Column {
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.error)) {
                            append("启用此选项会允许其他应用查询你的学习通相关信息")
                        }
                        append(
                            "，包括但不限于加入的课程信息以及签到事件信息。关闭此选项不会阻止其他应用请求跳转到签到页或课程详情页的操作。"
                        )
                    })
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text("你可以随时在设置页修改此设置。")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Switch(
                            isAllowExternalProviderFetchInformation,
                            onCheckedChange = { isChecked ->
                                setAllowExternalProviderFetchInformation(isChecked)
                            }
                        )
                        Text(
                            "允许其他应用查询学习通信息",
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp)
                                .clickable {
                                    setAllowExternalProviderFetchInformation(
                                        !isAllowExternalProviderFetchInformation
                                    )
                                }
                        )
                    }
                }
            }
        )
    }

    if (isSwitchToChaoxingAppUiStyleTipsDialogVisible) {
        SwitchToChaoxingAppUiStyleTipsDialog(
            onSelect = {},
            isSelectionMode = false,
            onDismiss = {
                isSwitchToChaoxingAppUiStyleTipsDialogVisible = false
            }
        )
    }

    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "设置",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        SettingSectionTitle("账号与学校")
        SettingsGroupSurface {
            displayUserEntity?.let { entity ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        entity.pic,
                        imageLoader = imageLoader,
                        contentScale = ContentScale.Crop,
                        contentDescription = "头像",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            entity.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            currentSchoolName ?: "已登录学习通账号",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            isShowSignoffDialog = true
                        }
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_log_out),
                            contentDescription = "登出",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                SettingsDivider()
            }
            SettingsNavigationRow(
                iconRes = R.drawable.ic_user_round_cog,
                title = "学校单位与客户端",
                subtitle = currentSchoolName ?: chaoxingClientInfo.displayName,
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    isShowCustomizeClientDialog = true
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        SettingSectionTitle("定位与统计")
        SettingsGroupSurface {
            SettingsNavigationRow(
                iconRes = R.drawable.ic_map_pinned,
                title = "收藏的签到位置",
                subtitle = "在地图上管理常用签到位置",
                badgeText = if (savedLocationCount > 0) "$savedLocationCount 个" else "未设置",
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    naviToFavoriteLocationSetting()
                }
            )
            SettingsDivider()
            val analyserChevronRotation by animateFloatAsState(
                targetValue = if (isAnalyserExpanded) 180f else 0f
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        isAnalyserExpanded = !isAnalyserExpanded
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(R.drawable.ic_chart_column),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "签到统计与排行榜",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "查看各类型签到次数与排行榜",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (totalSignCount > 0) {
                    Text(
                        "$totalSignCount 次",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                Icon(
                    painterResource(R.drawable.ic_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(analyserChevronRotation)
                )
            }
            AnimatedVisibility(
                visible = isAnalyserExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                ) {
                    AnalyserCard()
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        SettingSectionTitle("偏好设置")
        SettingsGroupSurface {
            SettingsSwitchRow(
                iconRes = R.drawable.ic_tablet_smartphone_info,
                title = "关闭设备码提示图标",
                isChecked = isIgnoreAllConsistentDeviceCodeComponents,
                onCheckedChange = { setIgnoreAllConsistentDeviceCodeComponents(it) }
            )
            SettingsDivider()
            SettingsSwitchRow(
                iconRes = R.drawable.ic_share,
                title = "允许其他应用查询学习通信息",
                isChecked = isAllowExternalProviderFetchInformation,
                onCheckedChange = { setAllowExternalProviderFetchInformation(it) },
                onHelpClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    isExternalProviderInformationTipsDialogVisible = true
                }
            )
            SettingsDivider()
            SettingsSwitchRow(
                iconRes = R.drawable.ic_palette,
                title = "使用学习通风格界面",
                isChecked = isChaoxingAppUiStyle,
                onCheckedChange = { setChaoxingAppUiStyle(it) },
                onHelpClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    isSwitchToChaoxingAppUiStyleTipsDialogVisible = true
                }
            )
            SettingsDivider()
            SettingsSwitchRow(
                iconRes = R.drawable.ic_wrench,
                title = "开发模式",
                isChecked = isUiDevelopedMode,
                onCheckedChange = { setDevelopedMode(it) }
            )
        }

        @OnlyAppDevelopedMode
        AnimatedVisibility(
            visible = isUiDevelopedMode,
            enter = slideInVertically() + fadeIn(),
            exit = slideOutVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                var isDataStoreDialogVisible by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            coroutineScope.launch(Dispatchers.IO) {
                                runCatching {
                                    context.chaoxingDataStore.updateData {
                                        it.toBuilder().clearLearntTooltips().build()
                                    }
                                }.onFailure { throwable ->
                                    if (throwable is CancellationException) throw throwable
                                    throwable.sentryReport()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("ResetTooltips", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            isDataStoreDialogVisible = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("LoadDataStore", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (isDataStoreDialogVisible) {
                    CurrentDataStoreDialog(
                        onDismissRequest = { isDataStoreDialogVisible = false }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        SettingSectionTitle("更新与关于")
        StackbricksComponent(
            stackbricksService,
            trigger = object : StackbricksEventTrigger() {
                override fun onChannelChanged(isTestChannel: Boolean) {
                    UMengHelper.onStackbricksTestChannelChangedEvent(
                        context,
                        currentClientName(),
                        isTestChannel
                    )
                }

                override fun onCheckUpdate(isTestChannel: Boolean) {
                    UMengHelper.onStackbricksCheckUpdateEvent(
                        context,
                        currentClientName()
                    )
                }

                override fun onCheckUpdateOnLaunchChanged(isChecked: Boolean) {
                    UMengHelper.onStackbricksCheckOnLaunchChangedEvent(
                        context,
                        currentClientName(),
                        isChecked
                    )
                }

                override fun onDownloadPackage() {
                }

                override fun onInstallPackage(
                    isTestChannel: Boolean,
                    versionData: StackbricksVersionData
                ) {
                    if (isTestChannel) {
                        UMengHelper.onStackbricksInstallTestChannelEvent(
                            context,
                            currentClientName(),
                            versionData
                        )
                    } else {
                        UMengHelper.onStackbricksInstallNewestEvent(
                            context,
                            currentClientName(),
                            versionData
                        )
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))
        SettingsGroupSurface {
            SettingsNavigationRow(
                iconRes = R.drawable.ic_github,
                title = "GitHub 仓库",
                subtitle = "aquamarine5/ChaoxingSignFaker",
                onClick = {
                    runCatching {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                "https://github.com/aquamarine5/ChaoxingSignFaker".toUri()
                            )
                        )
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                        snackbarHostState.displaySnackbar("无法打开链接", coroutineScope)
                        throwable.sentryReport()
                    }
                }
            )
            SettingsDivider()
            SettingsNavigationRow(
                iconRes = R.drawable.ic_mail,
                title = "联系作者",
                subtitle = "aquamarine5forever@gmail.com",
                onClick = {
                    runCatching {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        context.startActivity(Intent(Intent.ACTION_SEND).apply {
                            setData("mailto:aquamarine5forever@gmail.com".toUri())
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            putExtra(Intent.EXTRA_EMAIL, "aquamarine5forever@gmail.com")
                            putExtra(Intent.EXTRA_CC, "aquamarine5forever@gmail.com")
                            putExtra(Intent.EXTRA_SUBJECT, "Send to ChaoxingSignFaker:\n")
                            putExtra(Intent.EXTRA_TEXT, "Your content:")
                        })
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                        snackbarHostState.displaySnackbar("无法打开邮件应用", coroutineScope)
                        throwable.sentryReport()
                    }
                }
            )
            SettingsDivider()
            SettingsNavigationRow(
                iconRes = R.drawable.ic_coffee,
                title = "赞赏作者",
                subtitle = "支持项目维护与服务器开销",
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    isShowSponsorDialog = true
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        var clickCount by remember { mutableIntStateOf(0) }
        Text(
            "ChaoxingSignFaker ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})," +
                    " channel: ${BuildConfig.umengChannel}," +
                    " buildDate: ${BuildConfig.releaseDate}," +
                    " " +
                    "${if (isBypassBlockedChecking) " BypassBlockedChecking," else ""} " +
                    "developed by @aquamarine5, All Rights Reserved.",
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .clickable {
                    if (isBypassBlockedChecking || clickCount++ == 0) {
                        val clipboard =
                            context.getSystemService(ClipboardManager::class.java)
                                ?.primaryClip
                                ?.getItemAt(0)
                                ?.text
                        if (clipboard == BYPASS_BLOCKED_CHECKING_KEY) {
                            isBypassBlockedChecking = true
                            snackbarHostState.displaySnackbar(
                                "成功解锁@BypassBlockedChecking",
                                coroutineScope
                            )
                            coroutineScope.launch(Dispatchers.IO) {
                                runCatching {
                                    context.chaoxingDataStore.updateData {
                                        it.toBuilder().setBypassBlockedChecking(true).build()
                                    }
                                }.onFailure { throwable ->
                                    if (throwable is CancellationException) throw throwable
                                    throwable.sentryReport()
                                }
                            }
                        } else {
                            isUnblockDialog = true
                        }
                    }
                }
        )
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun SettingSectionTitle(title: String) {
    Text(
        title,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsGroupSurface(
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            0.5.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun SettingsNavigationRow(
    iconRes: Int,
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!badgeText.isNullOrBlank()) {
            Text(
                badgeText,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp)
            )
        }
        Icon(
            painterResource(R.drawable.ic_arrow_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(18.dp)
                .rotate(-90f)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    iconRes: Int,
    title: String,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onHelpClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!isChecked) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (onHelpClick != null) {
            IconButton(
                onClick = onHelpClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_circle_question_mark),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Switch(
            checked = isChecked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun CustomizeClientOptionRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    isEnabled: Boolean,
    onSelect: () -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        RadioButton(
            selected = isSelected,
            enabled = isEnabled,
            onClick = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                onSelect()
            }
        )
        Column(
            modifier = Modifier
                .clickable(enabled = isEnabled) { onSelect() }
                .fillMaxWidth()
        ) {
            Text(title)
            Text(
                subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomizeClientDialog(
    onDismiss: () -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val client = ChaoxingHttpClient.getClientInstanceOrClone()
    var selectedFid by remember(client) { mutableStateOf(client?.configuredFid) }
    var isSchoolExpanded by remember(client) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var selectedOption by remember {
        mutableStateOf(chaoxingClientInfo.takeIf { !it.isCustom })
    }
    var customUserAgent by remember {
        mutableStateOf(
            if (selectedOption == null) chaoxingClientInfo.userAgentTemplate else ""
        )
    }
    var customPackageName by remember {
        mutableStateOf(
            if (selectedOption == null) chaoxingClientInfo.packageName
            else ChaoxingClientInfo.DEFAULT.packageName
        )
    }

    SnackbarAlertDialog(
        onDismissRequest = {
            if (!isSaving) {
                onDismiss()
            }
        },
        title = { Text("修改学校单位和客户端") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (client != null) {
                    val schools = client.userEntity.fidList
                    ExposedDropdownMenuBox(
                        expanded = isSchoolExpanded,
                        onExpandedChange = { if (!isSaving) isSchoolExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = schools.firstOrNull { it.first == selectedFid }?.second
                                ?: "未选择学校单位",
                            onValueChange = {},
                            readOnly = true,
                            enabled = !isSaving && schools.isNotEmpty(),
                            label = { Text("学校单位") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(
                                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                    enabled = !isSaving && schools.isNotEmpty()
                                ),
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(isSchoolExpanded)
                            },
                            supportingText = if (isDevelopedMode) {
                                {
                                    Text(
                                        "fid=$selectedFid",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            } else null
                        )
                        ExposedDropdownMenu(
                            expanded = isSchoolExpanded,
                            onDismissRequest = { isSchoolExpanded = false }
                        ) {
                            schools.forEach { (fid, name) ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(name)
                                            if (isDevelopedMode) {
                                                Text(
                                                    "fid=$fid",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedFid = fid
                                        isSchoolExpanded = false
                                    },
                                    enabled = !isSaving,
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                Text("如果你的学校使用了定制版的学习通，可以在这里选择对应的选项来模拟此客户端，或者输入完整的 UserAgent 来模拟其他版本的客户端。")
                Spacer(modifier = Modifier.height(16.dp))
                ChaoxingClientInfo.presets.forEach { info ->
                    CustomizeClientOptionRow(
                        title = info.displayName,
                        subtitle = info.packageName,
                        isSelected = selectedOption == info,
                        isEnabled = !isSaving,
                        onSelect = { selectedOption = info }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RadioButton(
                        selected = selectedOption == null,
                        enabled = !isSaving,
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            selectedOption = null
                        }
                    )
                    Text(
                        "自定义 USER_AGENT",
                        modifier = Modifier
                            .clickable(enabled = !isSaving) {
                                selectedOption = null
                            }
                            .fillMaxWidth()
                    )
                }
                if (selectedOption == null) {
                    OutlinedTextField(
                        value = customUserAgent,
                        enabled = !isSaving,
                        onValueChange = { customUserAgent = it },
                        label = { Text("输入自定义 UserAgent") },
                        isError = !ChaoxingDeviceInfoHelper.isValidUserAgent(customUserAgent),
                        supportingText = if (!ChaoxingDeviceInfoHelper.isValidUserAgent(customUserAgent)) {
                            { Text("UserAgent只能包含可打印ASCII字符") }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                    )
                    OutlinedTextField(
                        value = customPackageName,
                        enabled = !isSaving,
                        onValueChange = { customPackageName = it },
                        label = { Text("输入应用包名（可选）") },
                        placeholder = { Text(ChaoxingClientInfo.DEFAULT.packageName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_info),
                            contentDescription = "warning",
                            tint = Color(0xFFF59E0B)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "如果你不知道具体的UserAgent是什么，或者不知道什么是UserAgent时，请勿进行自定义操作，否则将无法正常签到。",
                            fontSize = 11.sp,
                            lineHeight = 13.sp
                        )
                    }
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                enabled = !isSaving,
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onDismiss()
                }
            ) {
                Text("取消")
            }
        },
        confirmButton = {
            val snackbarHostState = LocalSnackbarHostState.current
            Button(
                enabled = !isSaving &&
                        (selectedOption != null || ChaoxingDeviceInfoHelper.isValidUserAgent(
                            customUserAgent
                        )),
                onClick = {
                    if (isSaving) return@Button
                    if (selectedOption == null && !ChaoxingDeviceInfoHelper.isValidUserAgent(
                            customUserAgent
                        )
                    ) {
                        snackbarHostState.displaySnackbar(
                            "UserAgent只能包含可打印ASCII字符",
                            coroutineScope
                        )
                        return@Button
                    }
                    isSaving = true
                    isSchoolExpanded = false
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    val fidToSave = selectedFid
                    val userAgentPreference = selectedOption?.identity
                        ?: customUserAgent.ifBlank { ChaoxingClientInfo.DEFAULT.identity }
                    val packageNamePreference = customPackageName
                    coroutineScope.launch {
                        val result = runCatching {
                            if (client != null && fidToSave != null && fidToSave != client.configuredFid) {
                                client.updateConfiguredFid(context, fidToSave)
                            }
                            context.chaoxingDataStore.updateData { dataStore ->
                                dataStore.toBuilder().apply {
                                    preferences = preferences.toBuilder()
                                        .setCustomizedUserAgent(userAgentPreference)
                                        .setCustomizedPackageName(packageNamePreference)
                                        .build()
                                }.build()
                            }
                            chaoxingClientInfo = ChaoxingClientInfo.resolve(
                                userAgentPreference,
                                packageNamePreference
                            )
                        }
                        isSaving = false
                        result.getOrElse { exception ->
                            if (exception is CancellationException || exception is Error) {
                                throw exception
                            }
                            exception.snackbarReport(
                                snackbarHostState,
                                coroutineScope,
                                prefixTips = "保存学校单位和客户端失败",
                                hapticFeedback = hapticFeedback
                            )
                            return@launch
                        }
                        onDismiss()
                    }
                }
            ) {
                Text(if (isSaving) "保存中…" else "确定")
            }
        }
    )
}
