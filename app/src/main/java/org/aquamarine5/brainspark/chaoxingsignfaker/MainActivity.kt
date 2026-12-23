/*
 * Copyright (c) 2025-2026, @aquamarine5 (@海蓝色的咕咕鸽). All Rights Reserved.
 * Author: aquamarine5@163.com (Github: https://github.com/aquamarine5) and Brainspark (previously RenegadeCreation)
 * Repository: https://github.com/aquamarine5/ChaoxingSignFaker
 */

package org.aquamarine5.brainspark.chaoxingsignfaker

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.BottomNavigation
import androidx.compose.material.BottomNavigationItem
import androidx.compose.material.ContentAlpha
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.IntentCompat
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.baidu.location.LocationClient
import com.baidu.mapapi.SDKInitializer
import com.umeng.analytics.MobclickAgent
import io.sentry.android.core.SentryAndroid
import io.sentry.exception.SentryHttpClientException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingCourseHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingFaceHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingHttpClient
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingHttpRequesterPool
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingSignRoute
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CenterCircularProgressIndicator
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CloneSessionTips
import org.aquamarine5.brainspark.chaoxingsignfaker.components.FavoriteLocationSettingComponent
import org.aquamarine5.brainspark.chaoxingsignfaker.components.FavoriteLocationSettingDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.components.chaoxingClientInfo
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingClientInfo
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingCourseEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingEasemobIMGroup
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingSignActivityEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.NavigationBarItemData
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.CourseDetailDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.CourseDetailScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.CourseListDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.CourseListScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.GestureSignDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.GestureSignScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.GetLocationDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.GroupDetailDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.GroupDetailScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.GroupListDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.GroupListScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.LocationSignScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.LoginDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.LoginPage
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.OtherUserDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.OtherUserGraphDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.OtherUserScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.PasswordSignDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.PasswordSignScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.PhotoSignDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.PhotoSignScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.QRCodeSignDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.QRCodeSignScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.SettingDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.SettingGraphDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.SettingScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.SignGraphDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.TimetableDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.TimetableScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.WelcomeDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.WelcomeScreen
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.isAllowExternalQuerySettingTipsRequested
import org.aquamarine5.brainspark.chaoxingsignfaker.screen.isAlwaysForceSign
import org.aquamarine5.brainspark.chaoxingsignfaker.ui.theme.ChaoxingSignFakerTheme
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CampusLocationTransferHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ChaoxingParseDataException
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ChaoxingUserSessionOutdatedException
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalImageLoader
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalIsBottomBarVisible
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalSnackbarHostState
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.SignNotificationHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.UMengHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.chaoxingDataStore
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.displaySnackbar
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.isDevelopedMode
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.requirePredictable
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.getDataErrorMsg
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.installBaiduMapGlCrashGuard
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.sentryReport
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.snackbarReport
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.toastReport
import java.security.MessageDigest
import kotlin.reflect.typeOf

class MainActivity : ComponentActivity() {
    companion object {
        const val INTENT_EXTRA_EXIT_FLAG = "intent_extra_exit_flag"
        const val ACTION_IMPORT_CAMPUS_BUNDLE =
            "org.aquamarine5.brainspark.chaoxingsignfaker.action.IMPORT_CAMPUS_BUNDLE"
        const val EXTRA_CAMPUS_BUNDLE_JSON = "campus_bundle_json"
    }

    private var pendingSignRequest by mutableStateOf<ExternalSignRequest?>(null)

    private var isPendingOpenAllowExternalQuerySetting by mutableStateOf(false)

    private var pendingCampusTransferJson by mutableStateOf<String?>(null)

    private var pendingCampusTransferUri by mutableStateOf<Uri?>(null)

    private fun Intent.clearHandledActionExtras() {
        action = null
        removeExtra("classId")
        removeExtra("courseId")
        removeExtra("fid")
        removeExtra("activeId")
        removeExtra("signType")
        removeExtra("courseName")
    }

    private fun Intent.clearHandledCampusTransferExtras() {
        action = null
        data = null
        removeExtra(EXTRA_CAMPUS_BUNDLE_JSON)
        removeExtra(Intent.EXTRA_TEXT)
        removeExtra(Intent.EXTRA_STREAM)
    }

    private fun Intent.extractCampusTransferPayload(): Pair<String?, Uri?>? {
        return when (action) {
            ACTION_IMPORT_CAMPUS_BUNDLE -> {
                val json = (getStringExtra(EXTRA_CAMPUS_BUNDLE_JSON)
                    ?: getStringExtra(Intent.EXTRA_TEXT))
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                val streamUri = IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: data
                if (json != null || streamUri != null) {
                    json to streamUri
                } else {
                    null
                }
            }

            Intent.ACTION_SEND -> {
                val text = getStringExtra(Intent.EXTRA_TEXT)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                val streamUri = IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
                if (text != null || streamUri != null) {
                    text to streamUri
                } else {
                    null
                }
            }

            else -> null
        }
    }

    private fun consumeCampusTransferIntent(targetIntent: Intent) {
        val transferPayload = targetIntent.extractCampusTransferPayload() ?: return
        val (jsonText, streamUri) = transferPayload
        if (jsonText != null) {
            pendingCampusTransferJson = jsonText
            pendingCampusTransferUri = null
        } else if (streamUri != null) {
            pendingCampusTransferUri = streamUri
        }
        targetIntent.clearHandledCampusTransferExtras()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SignNotificationHelper.ensureChannel(applicationContext)
        val parsedSignRequest = intent.parseExternalSignRequest()
        val isOpenAllowQuerySetting = intent.isOpenSettingToAllowExternalQueryPermission()
        if (parsedSignRequest != null) {
            pendingSignRequest = parsedSignRequest
        }
        if (isOpenAllowQuerySetting) {
            isPendingOpenAllowExternalQuerySetting = true
        }
        if (parsedSignRequest != null || isOpenAllowQuerySetting) {
            intent.clearHandledActionExtras()
        }
        consumeCampusTransferIntent(intent)
        @Suppress("DEPRECATION")
        val versionData = packageManager.getPackageInfo(
            packageName,
            (PackageManager.GET_META_DATA or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES))
        )
        val verifiedSignature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            versionData.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            versionData.signatures
        }?.joinToString {
            MessageDigest.getInstance("SHA-256").digest(it.toByteArray())
                .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        }
        SentryAndroid.init(this) { options ->
            if (Debug.isDebuggerConnected()) {
                options.isEnabled = false
            }

            options.setTracePropagationTargets(emptyList<String>())

            val versionName = versionData.versionName!!
            if (versionName.contains("rc"))
                options.environment = "rc"
            else if (versionName.contains("beta"))
                options.environment = "beta"
            else if (versionName.contains("alpha")) {
                options.environment = "alpha"
                options.isAnrEnabled = false
            } else
                options.environment = "stable"
            val ignoreExceptions = listOf(
                "ChaoxingGetUserInfoException",
                "NoAvailableManifestException",
                "NoAvailablePackageException",
                "ForgottenCoroutineScopeException",
                "LeftCompositionCancellationException",
                "SocketTimeoutException",
                "UnknownHostException",
                "ConnectException",
                "SSLHandshakeException",
                "SocketException"
            )
            options.beforeSend = { event, _ ->
                event.setExtra("sign", verifiedSignature)
                val throwable = event.throwable
                val dataErrorMsg = (throwable as? ChaoxingParseDataException)?.getDataErrorMsg()
                val isIgnoredDataErrorMsg = when (throwable) {
                    is ChaoxingUserSessionOutdatedException ->
                        dataErrorMsg == "密码已修改，请重新登录(⊙o⊙)" ||
                            dataErrorMsg == "非法请求,请重新登录(>_<)"

                    is ChaoxingHttpClient.ChaoxingGetUserInfoException ->
                        dataErrorMsg == "非法请求,请重新登录(>_<)"

                    else -> false
                }
                val requestUrl = event.request?.url.orEmpty()
                val isBareSignHttpClientError = throwable is SentryHttpClientException &&
                    (requestUrl.isEmpty() ||
                        requestUrl.contains(ChaoxingSignRoute.HOST_DATA_XXT) ||
                        requestUrl.contains(ChaoxingSignRoute.HOST_ORIGIN))
                if (isIgnoredDataErrorMsg || isBareSignHttpClientError ||
                    ignoreExceptions.contains(throwable?.javaClass?.simpleName)
                ) {
                    null
                } else {
                    (throwable as? ChaoxingParseDataException)?.let {
                        event.setExtra("data", it.data ?: "empty")
                    }
                    event
                }
            }
        }
        installBaiduMapGlCrashGuard()
        UMengHelper.preInit(this)
        enableEdgeToEdge()
        setContent {
            val hapticFeedback = LocalHapticFeedback.current
            val navController = rememberNavController()
            var destination by remember { mutableStateOf<Any?>(null) }
            LaunchedEffect(destination) {
                val loginDestination = destination as? LoginDestination ?: return@LaunchedEffect
                if (ChaoxingHttpClient.instance != null) return@LaunchedEffect
                if (navController.currentBackStackEntry?.destination?.hasRoute(LoginDestination::class) == true) return@LaunchedEffect
                runCatching {
                    navController.navigate(loginDestination) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }.onFailure {
                    it.sentryReport()
                }
            }
            val snackbarHostState = remember { SnackbarHostState() }
            val isBottomBarVisible = remember { mutableStateOf(true) }
            ChaoxingSignFakerTheme {
                CompositionLocalProvider(
                    LocalSnackbarHostState provides snackbarHostState,
                    LocalIsBottomBarVisible provides isBottomBarVisible
                ) {
                    Scaffold(
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.zIndex(9999f)
                            )
                        },
                        bottomBar = {
                            val navBackStackEntry by navController.currentBackStackEntryAsState()
                            val currentDestination = navBackStackEntry?.destination
                            val isNoBottomNavigationBar by remember(currentDestination) {
                                mutableStateOf(
                                    listOf(
                                        WelcomeDestination::class,
                                        LoginDestination::class,
                                        FavoriteLocationSettingDestination::class,
                                        TimetableDestination::class
                                    ).any { currentDestination?.hasRoute(it) ?: false }.not()
                                )
                            }
                            AnimatedVisibility(
                                isBottomBarVisible.value && isNoBottomNavigationBar,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                BottomNavigation(
                                    modifier = Modifier
                                        .shadow(14.dp, clip = false)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .navigationBarsPadding(),
                                    backgroundColor = Color.Transparent,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    elevation = 0.dp
                                ) {
                                    remember {
                                        listOf(
                                            NavigationBarItemData(
                                                SignGraphDestination,
                                                "签到",
                                                R.drawable.ic_clipboard_pen_line
                                            ),
                                            NavigationBarItemData(
                                                OtherUserGraphDestination,
                                                "代签",
                                                R.drawable.ic_users_round
                                            ),
                                            NavigationBarItemData(
                                                SettingGraphDestination,
                                                "设置",
                                                R.drawable.ic_settings
                                            )
                                        )
                                    }.forEach { item ->
                                        val isSelected =
                                            currentDestination?.hierarchy?.any { it.hasRoute(item.destination::class) } == true
                                        BottomNavigationItem(
                                            isSelected,
                                            onClick = {
                                                if (destination != null) {
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.ContextClick
                                                    )
                                                    runCatching {
                                                        if (isSelected) {
                                                            navController.navigate(item.destination) {
                                                                popUpTo(item.destination) {
                                                                    inclusive = false
                                                                }
                                                                launchSingleTop = true
                                                            }
                                                        } else {
                                                            navController.navigate(item.destination) {
                                                                popUpTo(navController.graph.findStartDestination().id) {
                                                                    saveState = true
                                                                }
                                                                launchSingleTop = true
                                                                restoreState = true
                                                            }
                                                        }
                                                    }.onFailure {
                                                        it.sentryReport()
                                                        it.printStackTrace()
                                                    }
                                                }
                                            },
                                            icon = {
                                                val iconColor by animateColorAsState(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else
                                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(
                                                            alpha = ContentAlpha.medium
                                                        ),
                                                    tween(300)
                                                )

                                                Column {
                                                    Spacer(modifier = Modifier.size(1.5.dp))
                                                    Icon(
                                                        painterResource(item.iconRes),
                                                        contentDescription = item.name,
                                                        modifier = Modifier.size(26.dp),
                                                        tint = iconColor
                                                    )
                                                }
                                            },
                                            label = {
                                                Column {
                                                    Spacer(modifier = Modifier.size(1.5.dp))
                                                    Text(
                                                        item.name,
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            },
                                            alwaysShowLabel = false
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.background)
                                .padding(innerPadding)
                                .fillMaxSize()
                        ) {
                            val imageLoader = remember {
                                ImageLoader.Builder(applicationContext).components {
                                    add(
                                        OkHttpNetworkFetcherFactory(
                                            callFactory = {
                                                ChaoxingHttpClient.instance?.okHttpClient
                                                    ?: OkHttpClient()
                                            })
                                    )
                                }.diskCache {
                                    DiskCache.Builder()
                                        .directory(applicationContext.cacheDir.resolve("image_cache"))
                                        .maxSizePercent(0.02)
                                        .build()
                                }.crossfade(true).build()
                            }
                            CompositionLocalProvider(LocalImageLoader provides imageLoader) {
                                LaunchedEffect(Unit) {
                                    withContext(Dispatchers.IO) {
                                        val initialDatastore =
                                            applicationContext.chaoxingDataStore.data.first()
                                        UMengHelper.init(applicationContext)
                                        LocationClient.setAgreePrivacy(true)
                                        SDKInitializer.setAgreePrivacy(applicationContext, true)
                                        val datastore = if (!initialDatastore.agreeTerms ||
                                            !initialDatastore.preferences.alreadyShowIsFreeSoftwareDialog
                                        ) {
                                            runCatching {
                                                applicationContext.chaoxingDataStore.updateData { current ->
                                                    val builder = current.toBuilder().setAgreeTerms(true)
                                                    if (!current.preferences.alreadyShowIsFreeSoftwareDialog) {
                                                        builder.setPreferences(
                                                            current.preferences.toBuilder()
                                                                .setIsAutoMatchLessonLocation(true)
                                                                .setIsAutoFavoriteLessonLocation(true)
                                                                .setIsQuickSkipMapWhenRoomKnown(true)
                                                                .setIsSignNotificationEnabled(true)
                                                                .setAlreadyShowIsFreeSoftwareDialog(true)
                                                                .build()
                                                        )
                                                    }
                                                    builder.build()
                                                }
                                            }.getOrElse { throwable ->
                                                if (throwable is CancellationException) throw throwable
                                                initialDatastore
                                            }
                                        } else {
                                            initialDatastore
                                        }
                                        ChaoxingHttpRequesterPool.initialize(datastore.otherUsersList)
                                        ChaoxingFaceHelper.storedFaceRecognitionImages.setValue(
                                            datastore.faceRecognitionConfiguresMap.mapValues { it.value.imagesList }
                                        )
                                        chaoxingClientInfo = ChaoxingClientInfo.resolve(
                                            datastore.preferences.customizedUserAgent,
                                            datastore.preferences.customizedPackageName
                                        )
                                        isDevelopedMode = datastore.preferences.isDevelopedMode
                                        isAlwaysForceSign = datastore.preferences.alwaysForceSign
                                        destination =
                                            if (!datastore.hasLoginSession()) {
                                                LoginDestination()
                                            } else {
                                                runCatching {
                                                    ChaoxingHttpClient.loadFromDataStore(
                                                        datastore,
                                                        applicationContext
                                                    )
                                                    SignGraphDestination
                                                }.getOrElse { throwable ->
                                                    if (throwable is CancellationException) throw throwable
                                                    throwable.printStackTrace()
                                                    withContext(Dispatchers.Main) {
                                                        Toast.makeText(
                                                            applicationContext,
                                                            "初始化客户端失败，可能是网络问题或登录过期。",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                    LoginDestination(
                                                        failureNetworkRedirectPhoneNumber = datastore.loginSession.phoneNumber
                                                    )
                                                }
                                            }
                                    }
                                }
                                if (destination == null) {
                                    CenterCircularProgressIndicator(isDelay = false)
                                } else {
                                    val coroutineScope = rememberCoroutineScope()
                                    val isCloning =
                                        ChaoxingHttpClient.cloneInstance != null
                                    val exitCloneMode = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.ContextClick
                                        )
                                        ChaoxingHttpClient.exitCloning(
                                            coroutineScope,
                                            snackbarHostState
                                        )
                                        navController.navigate(CourseListDestination(false)) {
                                            popUpTo(navController.graph.id) {
                                                inclusive = true
                                            }
                                        }
                                    }
                                    var showExitCloneDialog by remember { mutableStateOf(false) }
                                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                                    val isInSignGraph =
                                        navBackStackEntry?.destination?.hierarchy?.any {
                                            it.hasRoute(SignGraphDestination::class)
                                        } == true
                                    BackHandler(
                                        enabled = isCloning &&
                                                navBackStackEntry?.destination?.hasRoute(
                                                    OtherUserDestination::class
                                                ) == true &&
                                                navController.previousBackStackEntry == null
                                    ) {
                                        showExitCloneDialog = true
                                    }
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        AnimatedVisibility(
                                            isCloning && isInSignGraph,
                                            enter = slideInVertically(
                                                animationSpec = tween(300), initialOffsetY = { -it }
                                            ) + fadeIn(
                                                animationSpec = tween(300)
                                            ),
                                            exit = slideOutVertically(
                                                animationSpec = tween(300), targetOffsetY = { -it }
                                            ) + fadeOut(
                                                animationSpec = tween(300)
                                            )
                                        ) {
                                            CloneSessionTips(onExitCloning = exitCloneMode)
                                        }
                                        NavHost(
                                            navController,
                                            destination!!,
                                            enterTransition = {
                                                slideInHorizontally(
                                                    initialOffsetX = { it }
                                                )
                                            },
                                            exitTransition = {
                                                slideOutHorizontally(
                                                    targetOffsetX = { -it / 2 }
                                                ) + scaleOut(
                                                    targetScale = 0.7f
                                                ) + fadeOut()
                                            },
                                            popEnterTransition = {
                                                slideInHorizontally(
                                                    initialOffsetX = { -it / 2 }
                                                ) + scaleIn(
                                                    initialScale = 0.7f
                                                ) + fadeIn()
                                            },
                                            popExitTransition = {
                                                slideOutHorizontally(
                                                    targetOffsetX = { it }
                                                )
                                            },
                                            predictivePopEnterTransition = {
                                                slideInHorizontally(
                                                    initialOffsetX = { -it / 2 }
                                                ) + scaleIn(
                                                    initialScale = 0.7f
                                                ) + fadeIn()
                                            },
                                            predictivePopExitTransition = {
                                                slideOutHorizontally(
                                                    targetOffsetX = { it }
                                                )
                                            },
                                        ) {
                                            navigation<SignGraphDestination>(startDestination = CourseListDestination()) {
                                                composable<CourseListDestination> { entry ->
                                                    CourseListScreen(
                                                        destination = entry.toRoute(),
                                                        navToDetailDestination = {
                                                            navController.navigate(it)
                                                        },
                                                        navToSignActivityDestination = {
                                                            navController.navigate(it)
                                                        },
                                                        navToLoginDestination = {
                                                            navController.navigate(
                                                                LoginDestination(
                                                                    failureNetworkRedirectPhoneNumber = ChaoxingHttpClient.instance?.phoneNumber
                                                                )
                                                            ) {
                                                                popUpTo<CourseListDestination> {
                                                                    inclusive = true
                                                                    saveState = true
                                                                }
                                                                restoreState = true
                                                            }
                                                        },
                                                        navToGroupDestination = {
                                                            navController.navigate(
                                                                GroupListDestination(
                                                                    it
                                                                )
                                                            )
                                                        },
                                                        navToFavoriteLocationSetting = {
                                                            navController.navigate(
                                                                FavoriteLocationSettingDestination
                                                            )
                                                        },
                                                        navToTimetableDestination = {
                                                            navController.navigate(
                                                                TimetableDestination
                                                            )
                                                        }
                                                    )
                                                }
                                                composable<TimetableDestination> {
                                                    TimetableScreen(
                                                        navBack = {
                                                            navController.navigateUp()
                                                        },
                                                        navToFavoriteLocationSetting = {
                                                            navController.navigate(
                                                                FavoriteLocationSettingDestination
                                                            )
                                                        }
                                                    )
                                                }
                                                composable<GroupDetailDestination>(
                                                    typeMap = mapOf(
                                                        typeOf<List<ChaoxingEasemobIMGroup>>() to ChaoxingEasemobIMGroup.ChaoxingEasemobIMGroupListNavType
                                                    )
                                                ) {
                                                    GroupDetailScreen(
                                                        it.toRoute(),
                                                        navToGroupListDestination = {
                                                            navController.navigateUp()
                                                        },
                                                        onSignAction = {
                                                            navController.navigate(it)
                                                        })
                                                }

                                                composable<GroupListDestination> {
                                                    GroupListScreen(
                                                        it.toRoute(),
                                                        navToGroupDetail = { destination ->
                                                            navController.navigate(destination)
                                                        },
                                                        navBack = {
                                                            navController.navigateUp()
                                                        }
                                                    )
                                                }

                                                composable<QRCodeSignDestination> { entry ->
                                                    QRCodeSignScreen(
                                                        entry.toRoute(),
                                                        navToOtherSign = {
                                                            navController.navigate(it)
                                                        },
                                                        navToOtherUser = {
                                                            navController.navigate(
                                                                OtherUserGraphDestination
                                                            )
                                                        }) {
                                                        navController.navigateUp()
                                                    }
                                                }

                                                composable<GetLocationDestination>(
                                                    typeMap = mapOf(
                                                        typeOf<ChaoxingSignActivityEntity>() to ChaoxingSignActivityEntity.SignActivityNavType
                                                    )
                                                ) {
                                                    LocationSignScreen(
                                                        it.toRoute(), navToOtherSign = {
                                                            navController.navigate(it)
                                                        },
                                                        navToCourseDetailDestination = {
                                                            navController.navigateUp()
                                                        }) {
                                                        navController.navigate(
                                                            OtherUserGraphDestination
                                                        )
                                                    }
                                                }

                                                composable<CourseDetailDestination>(
                                                    typeMap = mapOf(
                                                        typeOf<List<ChaoxingCourseEntity>>() to ChaoxingCourseEntity.Companion.ChaoxingCourseEntityListNavType
                                                    )
                                                ) {
                                                    CourseDetailScreen(
                                                        it.toRoute(),
                                                        navToSignerDestination = { destination ->
                                                            navController.navigate(destination)
                                                        },
                                                        navToNonCloningListDestination = {
                                                            navController.navigate(
                                                                CourseListDestination(
                                                                    false
                                                                )
                                                            ) {
                                                                popUpTo<CourseListDestination>()
                                                            }
                                                        },
                                                        navToGroupDetailDestination = {
                                                            navController.navigate(it)
                                                        }) {
                                                        navController.navigateUp()
                                                    }
                                                }

                                                composable<PhotoSignDestination> {
                                                    PhotoSignScreen(it.toRoute(), navToOtherSign = {
                                                        navController.navigate(it)
                                                    }, navBack = {
                                                        navController.navigateUp()
                                                    }) {
                                                        navController.navigate(
                                                            OtherUserGraphDestination
                                                        )
                                                    }
                                                }

                                                composable<GestureSignDestination> { route ->
                                                    GestureSignScreen(
                                                        route.toRoute(), navToOtherSign = {
                                                            navController.navigate(it)
                                                        },
                                                        navToCourseDetailDestination = {
                                                            navController.navigateUp()
                                                        }) {
                                                        navController.navigate(
                                                            OtherUserGraphDestination
                                                        )
                                                    }
                                                }

                                                composable<PasswordSignDestination> { route ->
                                                    PasswordSignScreen(
                                                        route.toRoute(), navToOtherSign = {
                                                            navController.navigate(it)
                                                        },
                                                        navToCourseDetailDestination = {
                                                            navController.navigateUp()
                                                        }) {
                                                        navController.navigate(
                                                            OtherUserGraphDestination
                                                        )
                                                    }
                                                }
                                            }

                                            navigation<OtherUserGraphDestination>(startDestination = OtherUserDestination) {
                                                composable<OtherUserDestination> {
                                                    OtherUserScreen(naviCloneCourseListScreen = {
                                                        navController.navigate(OtherUserDestination) {
                                                            popUpTo(navController.graph.id) {
                                                                inclusive = true
                                                            }
                                                            launchSingleTop = true
                                                        }
                                                        navController.navigate(
                                                            CourseListDestination(
                                                                true
                                                            )
                                                        )
                                                    }) {
                                                        navController.navigateUp()
                                                    }
                                                }
                                            }

                                            navigation<SettingGraphDestination>(startDestination = SettingDestination) {
                                                composable<SettingDestination> {
                                                    SettingScreen(
                                                        naviToLoginScreen = {
                                                            navController.navigate(LoginDestination()) {
                                                                popUpTo<SettingDestination> {
                                                                    inclusive = true
                                                                }
                                                            }
                                                        },
                                                        naviToFavoriteLocationSetting = {
                                                            navController.navigate(
                                                                FavoriteLocationSettingDestination
                                                            )
                                                        },
                                                        naviToTimetableScreen = {
                                                            navController.navigate(
                                                                TimetableDestination
                                                            )
                                                        }
                                                    )
                                                }
                                            }

                                            composable<FavoriteLocationSettingDestination>(
                                                enterTransition = {
                                                    slideInHorizontally(
                                                        initialOffsetX = { it },
                                                        animationSpec = tween(300)
                                                    )
                                                },
                                                exitTransition = {
                                                    slideOutHorizontally(
                                                        animationSpec = tween(300),
                                                        targetOffsetX = { -it }
                                                    )
                                                },
                                                popEnterTransition = {
                                                    slideInHorizontally(
                                                        initialOffsetX = { -it },
                                                        animationSpec = tween(300)
                                                    )
                                                },
                                                popExitTransition = {
                                                    slideOutHorizontally(
                                                        animationSpec = tween(400),
                                                        targetOffsetX = { (it * 1.5).toInt() }
                                                    )
                                                }
                                            ) {
                                                FavoriteLocationSettingComponent(
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }


                                            composable<WelcomeDestination> {
                                                WelcomeScreen {
                                                    navController.navigate(LoginDestination()) {
                                                        popUpTo<WelcomeDestination> {
                                                            inclusive = true
                                                        }
                                                    }
                                                }
                                            }

                                            composable<LoginDestination> {
                                                LoginPage(it.toRoute()) {
                                                    navController.navigate(CourseListDestination()) {
                                                        popUpTo<LoginDestination> {
                                                            inclusive = true
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        LaunchedEffect(
                                            isPendingOpenAllowExternalQuerySetting,
                                            destination
                                        ) {
                                            if (!isPendingOpenAllowExternalQuerySetting) return@LaunchedEffect
                                            if (destination == null) return@LaunchedEffect
                                            isPendingOpenAllowExternalQuerySetting = false
                                            if (destination is LoginDestination || destination is WelcomeDestination) {
                                                Toast.makeText(
                                                    applicationContext,
                                                    "请先登录 ChaoxingSignFaker",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                return@LaunchedEffect
                                            }
                                            isAllowExternalQuerySettingTipsRequested = true
                                            runCatching {
                                                navController.navigate(SettingDestination) {
                                                    launchSingleTop = true
                                                }
                                            }.onFailure {
                                                it.sentryReport()
                                                it.printStackTrace()
                                            }
                                        }
                                        LaunchedEffect(pendingSignRequest, destination) {
                                            val request =
                                                pendingSignRequest ?: return@LaunchedEffect
                                            if (destination == null) return@LaunchedEffect
                                            pendingSignRequest = null
                                            if (destination is LoginDestination || destination is WelcomeDestination) {
                                                Toast.makeText(
                                                    applicationContext,
                                                    "请先登录 ChaoxingSignFaker",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                return@LaunchedEffect
                                            }
                                            runCatching {
                                                val client = ChaoxingHttpClient.instance
                                                requirePredictable(client != null) {
                                                    "请先登录 ChaoxingSignFaker"
                                                }
                                                val classId = request.classId
                                                requirePredictable(classId != null && classId > 0) {
                                                    "跳转签到列表必须传递 classId"
                                                }
                                                val courseId = request.courseId
                                                requirePredictable(courseId != null && courseId > 0) {
                                                    "跳转签到列表必须传递 courseId"
                                                }
                                                val fid = request.fid?.takeIf { it > 0 }
                                                    ?: client.configuredFid
                                                requirePredictable(fid > 0) {
                                                    "跳转签到列表必须传递 fid"
                                                }
                                                val activeId = request.activeId
                                                val signType = request.signType
                                                requirePredictable((activeId == null) == (signType == null)) {
                                                    "跳转签到事件必须同时传递 signType 和 activeId"
                                                }
                                                if (client.configuredFid != fid) {
                                                    client.updateConfiguredFid(
                                                        applicationContext,
                                                        fid
                                                    )
                                                }
                                                if (activeId != null && signType != null) {
                                                    val signDestination =
                                                        ExternalSignEntry.destinationOf(
                                                            activeId, classId, courseId, signType
                                                        )
                                                    requirePredictable(signDestination != null) {
                                                        "不支持的 signType: $signType"
                                                    }
                                                    navController.navigate(signDestination) {
                                                        launchSingleTop = true
                                                    }
                                                } else {
                                                    val courseName = request.courseName
                                                        ?: runCatching {
                                                            ChaoxingCourseHelper.queryClassName(
                                                                client,
                                                                classId
                                                            )
                                                        }.getOrElse { throwable ->
                                                            if (throwable is CancellationException) throw throwable
                                                            ""
                                                        }
                                                    val course = ChaoxingCourseEntity(
                                                        courseName = courseName,
                                                        teacherName = null,
                                                        courseId = courseId,
                                                        classId = classId,
                                                        className = courseName,
                                                        imageUrl = "",
                                                        schools = null,
                                                        isCloneSession = false
                                                    )
                                                    navController.navigate(
                                                        CourseDetailDestination(listOf(course))
                                                    ) {
                                                        launchSingleTop = true
                                                    }
                                                }
                                            }.onFailure { throwable ->
                                                if (throwable is CancellationException) throw throwable
                                                throwable.toastReport(applicationContext, "跳转失败")
                                            }
                                        }
                                    }
                                    if (showExitCloneDialog) {
                                        AlertDialog(
                                            onDismissRequest = {
                                                showExitCloneDialog = false
                                            },
                                            icon = {
                                                Icon(
                                                    painterResource(R.drawable.ic_circle_question_mark),
                                                    contentDescription = null
                                                )
                                            },
                                            title = {
                                                Text("是否要退出克隆模式？")
                                            },
                                            confirmButton = {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(
                                                            8.dp
                                                        )
                                                    ) {
                                                        OutlinedButton(onClick = {
                                                            hapticFeedback.performHapticFeedback(
                                                                HapticFeedbackType.ContextClick
                                                            )
                                                            showExitCloneDialog = false
                                                        }) {
                                                            Text("否")
                                                        }
                                                        Button(onClick = {
                                                            hapticFeedback.performHapticFeedback(
                                                                HapticFeedbackType.ContextClick
                                                            )
                                                            showExitCloneDialog = false
                                                            exitCloneMode()
                                                        }) {
                                                            Text("是")
                                                        }
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            hapticFeedback.performHapticFeedback(
                                                                HapticFeedbackType.ContextClick
                                                            )
                                                            showExitCloneDialog = false
                                                            finishAffinity()
                                                        },
                                                        modifier = Modifier.align(Alignment.End)
                                                    ) {
                                                        Text("关闭程序")
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                                val transferCoroutineScope = rememberCoroutineScope()
                                LaunchedEffect(pendingCampusTransferUri) {
                                    val targetUri = pendingCampusTransferUri ?: return@LaunchedEffect
                                    pendingCampusTransferUri = null
                                    CampusLocationTransferHelper.readTextFromUri(
                                        applicationContext,
                                        targetUri
                                    ).onSuccess { text ->
                                        if (text.isBlank()) {
                                            snackbarHostState.displaySnackbar(
                                                "所选文件内容为空",
                                                transferCoroutineScope
                                            )
                                        } else {
                                            pendingCampusTransferJson = text
                                        }
                                    }.onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                        throwable.toastReport(applicationContext, "读取导入文件失败")
                                    }
                                }
                                val incomingTransferJson = pendingCampusTransferJson
                                if (incomingTransferJson != null) {
                                    val previewResult = remember(incomingTransferJson) {
                                        CampusLocationTransferHelper.previewTransferJson(
                                            incomingTransferJson
                                        )
                                    }
                                    val preview = previewResult.getOrNull()
                                    val previewError = previewResult.exceptionOrNull()
                                    var isReplaceExistingLessons by remember(incomingTransferJson) {
                                        mutableStateOf(false)
                                    }
                                    var isImportingBundle by remember(incomingTransferJson) {
                                        mutableStateOf(false)
                                    }
                                    AlertDialog(
                                        onDismissRequest = {
                                            if (!isImportingBundle) {
                                                pendingCampusTransferJson = null
                                            }
                                        },
                                        title = { Text("导入畅课课表 / 坐标") },
                                        text = {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                if (preview != null) {
                                                    val firstWeekHint =
                                                        if (preview.isHasFirstWeekDate) "（含学期首周日期）" else ""
                                                    Text(
                                                        "检测到 ${preview.lessonCount} 门课程、${preview.locationCount} 个教室坐标$firstWeekHint",
                                                        fontSize = 14.sp
                                                    )
                                                    if (preview.lessonCount > 0) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                "覆盖已有课表（关闭则合并追加）",
                                                                fontSize = 13.sp,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Switch(
                                                                checked = isReplaceExistingLessons,
                                                                onCheckedChange = {
                                                                    isReplaceExistingLessons = it
                                                                },
                                                                enabled = !isImportingBundle
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    Text(
                                                        previewError?.message
                                                            ?: "无法解析传入的 JSON 内容，请确认格式正确。",
                                                        fontSize = 13.sp,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(
                                                onClick = { pendingCampusTransferJson = null },
                                                enabled = !isImportingBundle
                                            ) {
                                                Text("取消")
                                            }
                                        },
                                        confirmButton = {
                                            if (preview != null) {
                                                Button(
                                                    onClick = {
                                                        if (isImportingBundle) return@Button
                                                        isImportingBundle = true
                                                        transferCoroutineScope.launch {
                                                            CampusLocationTransferHelper.importAnyJson(
                                                                context = applicationContext,
                                                                rawJson = incomingTransferJson,
                                                                isReplaceExistingLessons = isReplaceExistingLessons
                                                            ).onSuccess { result ->
                                                                snackbarHostState.displaySnackbar(
                                                                    CampusLocationTransferHelper.formatImportSummary(
                                                                        result
                                                                    ),
                                                                    transferCoroutineScope
                                                                )
                                                                pendingCampusTransferJson = null
                                                                if (destination != null &&
                                                                    destination !is LoginDestination &&
                                                                    destination !is WelcomeDestination &&
                                                                    ChaoxingHttpClient.instance != null
                                                                ) {
                                                                    runCatching {
                                                                        navController.navigate(
                                                                            TimetableDestination
                                                                        ) {
                                                                            launchSingleTop = true
                                                                        }
                                                                    }.onFailure { throwable ->
                                                                        if (throwable is CancellationException) throw throwable
                                                                        throwable.sentryReport()
                                                                    }
                                                                }
                                                            }.onFailure { throwable ->
                                                                if (throwable is CancellationException) throw throwable
                                                                throwable.snackbarReport(
                                                                    snackbarHostState,
                                                                    transferCoroutineScope,
                                                                    "导入失败",
                                                                    hapticFeedback
                                                                )
                                                            }
                                                            isImportingBundle = false
                                                        }
                                                    },
                                                    enabled = !isImportingBundle
                                                ) {
                                                    Text(if (isImportingBundle) "导入中..." else "立即导入")
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        if (intent.getBooleanExtra(INTENT_EXTRA_EXIT_FLAG, false)) {
            finish()
        }
        val parsedSignRequest = intent.parseExternalSignRequest()
        val isOpenAllowQuerySetting = intent.isOpenSettingToAllowExternalQueryPermission()
        parsedSignRequest?.let { pendingSignRequest = it }
        if (isOpenAllowQuerySetting) {
            isPendingOpenAllowExternalQuerySetting = true
        }
        if (parsedSignRequest != null || isOpenAllowQuerySetting) {
            intent.clearHandledActionExtras()
        }
        consumeCampusTransferIntent(intent)
        setIntent(intent)
        super.onNewIntent(intent)
    }

    override fun onResume() {
        MobclickAgent.onResume(this)
        super.onResume()
    }

    override fun onPause() {
        MobclickAgent.onPause(this)
        super.onPause()
    }

    override fun onStop() {
        MobclickAgent.onKillProcess(this)
        super.onStop()
    }

    override fun onDestroy() {
        MobclickAgent.onKillProcess(this)
        super.onDestroy()
    }
}
