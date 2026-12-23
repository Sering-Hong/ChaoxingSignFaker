/*
 * Copyright (c) 2025-2026, @aquamarine5 (@海蓝色的咕咕鸽). All Rights Reserved.
 * Author: aquamarine5@163.com (Github: https://github.com/aquamarine5) and Brainspark (previously RenegadeCreation)
 * Repository: https://github.com/aquamarine5/ChaoxingSignFaker
 */

package org.aquamarine5.brainspark.chaoxingsignfaker.screen

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.baidu.mapapi.model.CoordUtil
import com.baidu.mapapi.model.LatLng
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingCloudDriveHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingCourseHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingFaceHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingHttpClient
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingHttpRequesterPool
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CaptchaHandlerDialog
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CaptchaHandlerParams
import org.aquamarine5.brainspark.chaoxingsignfaker.components.CenterCircularProgressIndicator
import org.aquamarine5.brainspark.chaoxingsignfaker.components.DONT_SAVE_NEARBY_DISTANCE
import org.aquamarine5.brainspark.chaoxingsignfaker.components.FaceRecognitionComponent
import org.aquamarine5.brainspark.chaoxingsignfaker.components.GetLocationComponent
import org.aquamarine5.brainspark.chaoxingsignfaker.components.NetworkExceptionComponent
import org.aquamarine5.brainspark.chaoxingsignfaker.components.NotReadyToSignNoticeComponent
import org.aquamarine5.brainspark.chaoxingsignfaker.components.OtherUserSelectorComponent
import org.aquamarine5.brainspark.chaoxingsignfaker.components.SaveFaceImagesDialog
import org.aquamarine5.brainspark.chaoxingsignfaker.components.SaveFavoriteLocationDialog
import org.aquamarine5.brainspark.chaoxingsignfaker.components.SignOutRedirectTips
import org.aquamarine5.brainspark.chaoxingsignfaker.components.cloneSessionGuard
import org.aquamarine5.brainspark.chaoxingsignfaker.components.httpClientGuard
import org.aquamarine5.brainspark.chaoxingsignfaker.components.toChaoxingLocation
import org.aquamarine5.brainspark.chaoxingsignfaker.components.toChaoxingLocationSignEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingOtherUserSession
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingLocationDetailEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingLocationSignEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingSignActivityEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingSignActivityStatus
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingSignOutEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingSignResult
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingSignStatus
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingUploadedFaceInformation
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.SignDestination
import org.aquamarine5.brainspark.chaoxingsignfaker.signer.ChaoxingLocationSigner
import org.aquamarine5.brainspark.chaoxingsignfaker.signer.ChaoxingSignHandler
import org.aquamarine5.brainspark.chaoxingsignfaker.signer.ChaoxingSigner
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CampusLocationTransferHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ChaoxingPlaceSearchHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ChaoxingPredictableException
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.CoordTransformHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.FaceRecognitionImageStatus
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LessonLocationResolver
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.LocalSnackbarHostState
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ResolvedLessonLocation
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.UMengHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.chaoxingDataStore
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.rememberFaceRecognitionData
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.saveSelectedLocation
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.snackbarReport

@Immutable
@Serializable
data class GetLocationDestination(
    override val activeId: Long,
    override val classId: Int,
    override val courseId: Long,
    val extContent: String,
    val startTime: Long?,
    override val endTime: Long?,
    val isLate: Boolean,
    override val isCloneSession: Boolean,
    override val isOldSignVersion: Boolean = false,
    override val chatId: Long? = null
) : SignDestination {
    companion object {
        fun parseFromSignActivityEntity(
            activityEntity: ChaoxingSignActivityEntity,
            isLate: Boolean,
            isCloneSession: Boolean
        ): GetLocationDestination {
            return GetLocationDestination(
                activityEntity.id,
                activityEntity.course.classId,
                activityEntity.course.courseId,
                activityEntity.ext,
                activityEntity.startTime,
                activityEntity.endTime,
                isLate,
                isCloneSession
            )
        }
    }
}

@Composable
fun LocationSignScreen(
    destination: GetLocationDestination,
    navToCourseDetailDestination: () -> Unit,
    navToOtherSign: (SignDestination) -> Unit,
    navToOtherUserDestination: () -> Unit
) {
    if (!cloneSessionGuard(
            destination.isCloneSession,
            onCloneInvalid = navToCourseDetailDestination
        )
    ) return
    val client = httpClientGuard(onNavigateBack = navToCourseDetailDestination) ?: return
    var signActivityStatus by remember { mutableStateOf<ChaoxingSignActivityStatus?>(null) }
    var isSignForOther by remember { mutableStateOf(false) }
    var signInfo by remember { mutableStateOf<ChaoxingLocationDetailEntity?>(null) }
    val signer = remember(client, destination) {
        ChaoxingLocationSigner(
            client,
            destination
        )
    }
    var captchaValidateParams by remember {
        mutableStateOf<CaptchaHandlerParams<ChaoxingLocationSigner>>(
            null
        )
    }
    if (captchaValidateParams != null) {
        CaptchaHandlerDialog(
            captchaValidateParams!!.first,
            captchaValidateParams!!.second,
            onDismiss = {
                captchaValidateParams = null
            })
    }
    var signoffData by remember { mutableStateOf<ChaoxingSignOutEntity?>(null) }
    val snackbarHost = LocalSnackbarHostState.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    var selectedLocation by remember(destination) { mutableStateOf<ChaoxingLocationSignEntity?>(null) }
    var matchedLessonLocation by remember(destination) { mutableStateOf<ResolvedLessonLocation?>(null) }
    var isAutoMatchLessonLocation by remember { mutableStateOf(true) }
    var isAutoFavoriteLessonLocation by remember { mutableStateOf(true) }
    var isQuickSkipMapWhenRoomKnown by remember { mutableStateOf(true) }
    var isFetchedFailure by remember { mutableStateOf<Result<*>?>(null) }
    val faceRecognitionData = rememberFaceRecognitionData()
    var isFaceRequired by remember { mutableStateOf(false) }
    LaunchedEffect(destination) {
        val datastore = context.chaoxingDataStore.data.first()
        val preferences = datastore.preferences
        isAutoMatchLessonLocation = preferences.isAutoMatchLessonLocation
        isAutoFavoriteLessonLocation = preferences.isAutoFavoriteLessonLocation
        isQuickSkipMapWhenRoomKnown = preferences.isQuickSkipMapWhenRoomKnown
        val preferredMode = preferences.preferredLocationMode
        if (isAutoMatchLessonLocation &&
            preferredMode != ChaoxingPlaceSearchHelper.LOCATION_MODE_CURRENT_GPS
        ) {
            val resolved = runCatching {
                LessonLocationResolver.resolveForSign(
                    context = context,
                    classId = destination.classId,
                    courseId = destination.courseId,
                    isAllowOnlineSearch = true
                )
            }.getOrElse { throwable ->
                if (throwable is CancellationException) throw throwable
                null
            }
            if (resolved != null) {
                matchedLessonLocation = resolved
                selectedLocation = resolved.location.toChaoxingLocationSignEntity()
            }
        }
        if (selectedLocation == null) {
            when {
                preferredMode == ChaoxingPlaceSearchHelper.LOCATION_MODE_CURRENT_GPS -> {
                    selectedLocation = null
                }

                preferredMode == ChaoxingPlaceSearchHelper.LOCATION_MODE_PREFERRED &&
                    datastore.hasPreferredLocation() &&
                    CampusLocationTransferHelper.isValidCoordinates(
                        datastore.preferredLocation.latitude,
                        datastore.preferredLocation.longitude
                    ) -> {
                    selectedLocation = datastore.preferredLocation.toChaoxingLocationSignEntity()
                }

                datastore.containsClassSelectedLocation(destination.classId) -> {
                    val classLoc = datastore.getClassSelectedLocationOrThrow(destination.classId)
                    if (CampusLocationTransferHelper.isValidCoordinates(
                            classLoc.latitude,
                            classLoc.longitude
                        )
                    ) {
                        selectedLocation = classLoc.toChaoxingLocationSignEntity()
                    }
                }
            }
        }
        isFetchedFailure = runCatching {
            val data = if (destination.isCloneSession) {
                val cloneClient = ChaoxingHttpClient.cloneInstance
                    ?: throw ChaoxingPredictableException("克隆会话已失效，请重新进入")
                ChaoxingLocationSigner(
                    cloneClient,
                    destination
                ).let {
                    isFaceRequired = it.isFaceRequired()
                    signActivityStatus = it.preSign(context)
                    it.getLocationSignInfo()
                }
            } else {
                isFaceRequired = signer.isFaceRequired()
                signActivityStatus = signer.preSign(context)
                signer.getLocationSignInfo()
            }
            signInfo = data.first
            signoffData = data.second
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
            throwable.snackbarReport(
                snackbarHost,
                coroutineScope,
                "获取签到信息失败",
                hapticFeedback
            )
        }
    }
    Crossfade(isFetchedFailure) { f ->
        if (f == null) {
            CenterCircularProgressIndicator()
        } else if (f.isFailure) {
            NetworkExceptionComponent(f.exceptionOrNull()!!) {
                coroutineScope.launch {
                    isFetchedFailure = runCatching {
                        val data = if (destination.isCloneSession) {
                            val cloneClient = ChaoxingHttpClient.cloneInstance
                                ?: throw ChaoxingPredictableException("克隆会话已失效，请重新进入")
                            ChaoxingLocationSigner(
                                cloneClient,
                                destination
                            ).let {
                                isFaceRequired = it.isFaceRequired()
                                signActivityStatus = it.preSign(context)
                                it.getLocationSignInfo()
                            }
                        } else {
                            isFaceRequired = signer.isFaceRequired()
                            signActivityStatus = signer.preSign(context)
                            signer.getLocationSignInfo()
                        }
                        signInfo = data.first
                        signoffData = data.second
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                        throwable.snackbarReport(
                            snackbarHost,
                            coroutineScope,
                            "获取签到信息失败",
                            hapticFeedback
                        )
                    }
                }
                isFetchedFailure = null
            }
        } else {
            Crossfade(signActivityStatus) { c ->
                if (c != null && c != ChaoxingSignActivityStatus.READY_TO_SIGN) {
                    Box(modifier = Modifier.padding(8.dp, 0.dp, 8.dp, 8.dp)) {
                        NotReadyToSignNoticeComponent(
                            onSignForOtherUser = {
                                signActivityStatus = ChaoxingSignActivityStatus.READY_TO_SIGN
                                isSignForOther = true
                            }, onDismiss = {
                                signActivityStatus = ChaoxingSignActivityStatus.READY_TO_SIGN
                            }, isExpiredSign = c == ChaoxingSignActivityStatus.EXPIRED
                        ) { navToCourseDetailDestination() }
                    }
                } else if (c == ChaoxingSignActivityStatus.READY_TO_SIGN) {
                    var isGetLocation by remember { mutableStateOf(false) }
                    var isPendingSignAfterMapPick by remember { mutableStateOf(false) }
                    val signStatus = remember { mutableListOf(ChaoxingSignStatus(hapticFeedback)) }
                    var isSelfForSign by remember { mutableStateOf(false) }
                    val isSigning = remember { mutableStateOf(false) }
                    var otherUserSessionForSignList by remember {
                        mutableStateOf<List<ChaoxingOtherUserSession?>>(
                            emptyList()
                        )
                    }
                    val userSelections = remember { mutableStateListOf(isSignForOther.not()) }
                    var isFaceImageCaptured by remember { mutableStateOf(false) }
                    var isShowFaceSaveDialog by remember { mutableStateOf(false) }
                    var signedLocation by remember {
                        mutableStateOf<ChaoxingLocationSignEntity?>(
                            null
                        )
                    }
                    var isShowSaveFavoriteDialog by remember { mutableStateOf(false) }
                    if (isShowSaveFavoriteDialog) {
                        signedLocation?.let { signed ->
                            SaveFavoriteLocationDialog(
                                signed,
                                onDismiss = {
                                    isShowSaveFavoriteDialog = false
                                }
                            )
                        }
                    }
                    if (isShowFaceSaveDialog) {
                        SaveFaceImagesDialog(
                            faceRecognitionData,
                            otherUserSessionForSignList
                        ) {
                            isShowFaceSaveDialog = false
                        }
                    }
                    val signHandler = remember(isFaceRequired, client, destination) {
                        ChaoxingSignHandler<ChaoxingLocationSignEntity>(
                            context = context, userSelections = userSelections,
                            signStatus = signStatus,
                            onSelfSigning = { value ->
                                val selfClient = ChaoxingHttpClient.getClientInstanceOrClone(
                                    destination.isCloneSession
                                ) ?: client
                                val selfPhoneNumber = selfClient.phoneNumber
                                runCatching {
                                    val faceInformation =
                                        if (isFaceRequired) {
                                            faceRecognitionData.faceImageObjectIds.getOrPut(
                                                selfPhoneNumber
                                            ) {
                                                val (originalImage, stylizedImage) =
                                                    faceRecognitionData.capturedBitmaps.remove(
                                                        selfPhoneNumber
                                                    )
                                                        ?: throw ChaoxingPredictableException(
                                                            "未拍摄人脸照片，无法上传"
                                                        )
                                                faceRecognitionData.signUsedFaceBitmaps[selfPhoneNumber] =
                                                    stylizedImage
                                                ChaoxingUploadedFaceInformation(
                                                    ChaoxingCloudDriveHelper.uploadImage(
                                                        selfClient,
                                                        stylizedImage
                                                    ),
                                                    originalImage,
                                                    stylizedImage
                                                )
                                            }
                                        } else null
                                    if (signer.sign(
                                            value,
                                            faceInformation,
                                            context
                                        )
                                    ) {
                                        val resolution =
                                            suspendCancellableCoroutine { continuation ->
                                                captchaValidateParams =
                                                    signer to { captchaResult ->
                                                        if (continuation.isActive)
                                                            continuation.resumeWith(captchaResult)
                                                    }
                                            }
                                        signer.sign(
                                            value,
                                            faceInformation,
                                            context,
                                            resolution.validate
                                        )
                                        return@runCatching ChaoxingSignResult(
                                            isCaptchaSigning = true,
                                            isCaptchaResolvedByModel = resolution.resolvedByModel
                                        )
                                    } else return@runCatching ChaoxingSignResult(
                                        isCaptchaSigning = false,
                                        isCaptchaResolvedByModel = false
                                    )
                                }.onFailure { throwable ->
                                    if (throwable is CancellationException) throw throwable
                                    if (throwable is ChaoxingSigner.WrongPositionException) {
                                        selectedLocation = null
                                        matchedLessonLocation = null
                                    }
                                }
                            },
                            onOtherUserSigning = { value, session, bypassChecking, _ ->
                                runCatching {
                                    (if (isFaceRequired) ChaoxingHttpRequesterPool.getClient(
                                        context,
                                        session.phoneNumber
                                    ) else ChaoxingHttpRequesterPool.getRequester(
                                        context,
                                        session.phoneNumber
                                    ))
                                        .let { client ->
                                            ChaoxingLocationSigner(
                                                client,
                                                if (isAlwaysForceSign || bypassChecking || (destination.isOldSignVersion && destination.courseId > 0L)) destination.copy(
                                                    classId = ChaoxingCourseHelper.getClassIdFromCourseId(
                                                        client,
                                                        destination.courseId
                                                    ).getOrNull() ?: destination.classId
                                                ) else destination,
                                                signer.getSignInfo()
                                            ).run {
                                                if (!(isAlwaysForceSign || bypassChecking)) checkSignStatusThrowException(
                                                    context
                                                )
                                                val faceInformation =
                                                    if (isFaceRequired) {
                                                        faceRecognitionData.faceImageObjectIds.getOrPut(
                                                            session.phoneNumber
                                                        ) {
                                                            val (originalImage, stylizedImage) =
                                                                faceRecognitionData.capturedBitmaps.remove(
                                                                    session.phoneNumber
                                                                )
                                                                    ?: throw ChaoxingPredictableException(
                                                                        "未拍摄${session.name}的人脸照片，无法上传"
                                                                    )
                                                            faceRecognitionData.signUsedFaceBitmaps[session.phoneNumber] =
                                                                stylizedImage
                                                            ChaoxingUploadedFaceInformation(
                                                                ChaoxingCloudDriveHelper.uploadImage(
                                                                    client,
                                                                    stylizedImage
                                                                ),
                                                                originalImage,
                                                                stylizedImage
                                                            )
                                                        }
                                                    } else null
                                                if (sign(
                                                        value,
                                                        faceInformation,
                                                        context
                                                    )
                                                ) {
                                                    val resolution =
                                                        suspendCancellableCoroutine { continuation ->
                                                            captchaValidateParams =
                                                                this to { captchaResult ->
                                                                    if (continuation.isActive) {
                                                                        continuation.resumeWith(
                                                                            captchaResult
                                                                        )
                                                                    }
                                                                }
                                                        }
                                                    sign(
                                                        value,
                                                        faceInformation,
                                                        context,
                                                        resolution.validate
                                                    )
                                                    return@runCatching ChaoxingSignResult(
                                                        isCaptchaSigning = true,
                                                        isCaptchaResolvedByModel = resolution.resolvedByModel
                                                    )
                                                } else return@runCatching ChaoxingSignResult(
                                                    isCaptchaSigning = false,
                                                    isCaptchaResolvedByModel = false
                                                )
                                            }
                                        }
                                }.onFailure {
                                    if (it is ChaoxingSigner.WrongPositionException) selectedLocation =
                                        null
                                }
                            },
                            destination = destination,
                            onSigningFinished = { value, name, isOtherUser ->
                                coroutineScope.launch {
                                    UMengHelper.onSignLocationEvent(
                                        context,
                                        value,
                                        name,
                                        isOtherUser
                                    )
                                }
                                value.saveSelectedLocation(
                                    context, destination.classId, coroutineScope
                                ) {
                                    selectedLocation = it
                                }
                                coroutineScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        val signedLocationProto = value.toChaoxingLocation()
                                        context.chaoxingDataStore.updateData {
                                            it.toBuilder().apply {
                                                setPreferences(
                                                    it.preferences.toBuilder()
                                                        .setLastSignedLocation(signedLocationProto)
                                                        .build()
                                                )
                                                putClassRememberedLocation(
                                                    destination.classId,
                                                    signedLocationProto
                                                )
                                            }.build()
                                        }
                                        LessonLocationResolver.saveRoomLocationAndSync(
                                            context = context,
                                            roomName = matchedLessonLocation?.roomName.orEmpty(),
                                            location = signedLocationProto,
                                            isAutoFavorite = isAutoFavoriteLessonLocation,
                                            isUpdatePreferred = true
                                        )
                                    }.onFailure { throwable ->
                                        if (throwable is CancellationException) throw throwable
                                    }
                                }
                            },
                            onAllSigningFinished = { isSuccessful ->
                                isSigning.value = false
                                if (isSuccessful) {
                                    if (!isAutoFavoriteLessonLocation) {
                                        signedLocation?.let { target ->
                                            coroutineScope.launch {
                                                val isAlreadySaved =
                                                    context.chaoxingDataStore.data.first().let { data ->
                                                        data.locationsList.any {
                                                            it.latitude == target.latitude && it.longitude == target.longitude
                                                        } || data.dontSaveNearbyPositionList.any {
                                                            CoordUtil.getDistance(
                                                                CoordUtil.ll2point(
                                                                    LatLng(
                                                                        target.latitude,
                                                                        target.longitude
                                                                    )
                                                                ),
                                                                CoordUtil.ll2point(
                                                                    LatLng(it.latitude, it.longitude)
                                                                )
                                                            ) < DONT_SAVE_NEARBY_DISTANCE
                                                        }
                                                    }
                                                if (isAlreadySaved.not()) {
                                                    isShowSaveFavoriteDialog = true
                                                }
                                            }
                                        }
                                    }
                                    if (faceRecognitionData.newImagePhones.isNotEmpty()) {
                                        isShowFaceSaveDialog = true
                                    }
                                }
                            },
                            faceRecognitionData = faceRecognitionData.takeIf { isFaceRequired }
                        )
                    }
                    val startSigningWithSelectedLocation = {
                        val savedLocation = selectedLocation
                        val currentSignInfo = signInfo
                        val isWithinRange = if (savedLocation != null &&
                            currentSignInfo?.isAvailable() == true &&
                            currentSignInfo.locationRange != null
                        ) {
                            val targetLat = currentSignInfo.latitude
                            val targetLng = currentSignInfo.longitude
                            if (targetLat != null && targetLng != null) {
                                val distance = CoordUtil.getDistance(
                                    CoordUtil.ll2point(
                                        LatLng(savedLocation.latitude, savedLocation.longitude)
                                    ),
                                    CoordUtil.ll2point(LatLng(targetLat, targetLng))
                                )
                                distance <= currentSignInfo.locationRange
                            } else {
                                true
                            }
                        } else {
                            true
                        }
                        val isTrustedLocation = matchedLessonLocation?.isFromTrustedCache != false
                        if (savedLocation != null &&
                            isQuickSkipMapWhenRoomKnown &&
                            isTrustedLocation &&
                            isWithinRange
                        ) {
                            signedLocation = savedLocation
                            signHandler.startSigning(
                                savedLocation,
                                isSelfForSign,
                                otherUserSessionForSignList,
                                hapticFeedback,
                                coroutineScope,
                                snackbarHost
                            )
                        } else {
                            isPendingSignAfterMapPick = true
                            isGetLocation = true
                        }
                    }

                    Column(modifier = Modifier.padding(8.dp, 4.dp, 8.dp, 0.dp)) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OtherUserSelectorComponent(
                            navToOtherUser = { navToOtherUserDestination() },
                            signStatus = signStatus,
                            isCurrentAlreadySigned = isSignForOther,
                            isSigning = isSigning,
                            userSelections = userSelections,
                            prefixTipsContent = {
                                if (signoffData != null)
                                    SignOutRedirectTips(
                                        signoffData!!
                                    ) {
                                        navToOtherSign(it)
                                    }
                                val currentSelected = selectedLocation
                                if (currentSelected != null) {
                                    val matched = matchedLessonLocation
                                    val currentInfo = signInfo
                                    val targetLat = currentInfo?.latitude
                                    val targetLng = currentInfo?.longitude
                                    val distanceMeters = if (currentInfo?.isAvailable() == true &&
                                        targetLat != null &&
                                        targetLng != null
                                    ) {
                                        CoordUtil.getDistance(
                                            CoordUtil.ll2point(
                                                LatLng(
                                                    currentSelected.latitude,
                                                    currentSelected.longitude
                                                )
                                            ),
                                            CoordUtil.ll2point(LatLng(targetLat, targetLng))
                                        )
                                    } else {
                                        null
                                    }
                                    val isInRange = distanceMeters == null ||
                                        currentInfo?.locationRange == null ||
                                        distanceMeters <= currentInfo.locationRange
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            0.5.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = matched?.roomName?.ifBlank { null }
                                                                ?: "选定的签到位置",
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (matched != null) {
                                                            Surface(
                                                                shape = RoundedCornerShape(999.dp),
                                                                color = if (matched.isFromTrustedCache) {
                                                                    MaterialTheme.colorScheme.primaryContainer
                                                                } else {
                                                                    Color(0xFFF59E0B).copy(alpha = 0.16f)
                                                                }
                                                            ) {
                                                                Text(
                                                                    text = if (matched.isFromTrustedCache) {
                                                                        "已收藏/缓存"
                                                                    } else {
                                                                        "在线匹配，建议确认"
                                                                    },
                                                                    fontSize = 11.sp,
                                                                    color = if (matched.isFromTrustedCache) {
                                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                                    } else {
                                                                        Color(0xFFB45309)
                                                                    },
                                                                    modifier = Modifier.padding(
                                                                        horizontal = 8.dp,
                                                                        vertical = 2.dp
                                                                    )
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        text = currentSelected.address,
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                FilledTonalButton(
                                                    onClick = {
                                                        hapticFeedback.performHapticFeedback(
                                                            HapticFeedbackType.ContextClick
                                                        )
                                                        isPendingSignAfterMapPick = false
                                                        isGetLocation = true
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(
                                                        horizontal = 12.dp,
                                                        vertical = 0.dp
                                                    ),
                                                    modifier = Modifier.height(34.dp)
                                                ) {
                                                    Text("更改位置", fontSize = 12.sp)
                                                }
                                            }
                                            if (distanceMeters != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = if (isInRange) {
                                                        Color(0xFF16A34A).copy(alpha = 0.14f)
                                                    } else {
                                                        MaterialTheme.colorScheme.errorContainer
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (isInRange) {
                                                            "在签到范围内 · ${
                                                                CoordTransformHelper.formatDistance(
                                                                    distanceMeters
                                                                )
                                                            }"
                                                        } else {
                                                            "超出签到范围 · ${
                                                                CoordTransformHelper.formatDistance(
                                                                    distanceMeters
                                                                )
                                                            }"
                                                        },
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = if (isInRange) {
                                                            Color(0xFF15803D)
                                                        } else {
                                                            MaterialTheme.colorScheme.onErrorContainer
                                                        },
                                                        modifier = Modifier.padding(
                                                            horizontal = 10.dp,
                                                            vertical = 3.dp
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            faceRecognitionData = faceRecognitionData.takeIf { isFaceRequired },
                            isCloneSession = destination.isCloneSession,
                            onRetrySignAction = { index, session, bypassChecking ->
                                signHandler.retryOtherUserSigning(
                                    session,
                                    index,
                                    bypassChecking,
                                    hapticFeedback,
                                    coroutineScope,
                                    snackbarHost
                                ).onFailure {
                                    if (it is ChaoxingSigner.WrongPositionException) {
                                        selectedLocation = null
                                        matchedLessonLocation = null
                                    }
                                }
                            }
                        ) { isSelf, otherUserSessionList, _ ->
                            isSigning.value = true
                            isSelfForSign = isSelf
                            otherUserSessionForSignList = otherUserSessionList
                            val selfClient = ChaoxingHttpClient.getClientInstanceOrClone(
                                destination.isCloneSession
                            ) ?: client
                            coroutineScope.launch {
                                if (isFaceRequired) {
                                    val selectedPhoneNumbers = buildList {
                                        if (isSelf) add(selfClient.phoneNumber)
                                        addAll(
                                            otherUserSessionList.filterNotNull()
                                                .map { it.phoneNumber })
                                    }
                                    val storedImages =
                                        ChaoxingFaceHelper.storedFaceRecognitionImages.getValue(
                                            context
                                        )
                                    selectedPhoneNumbers.forEach { phoneNumber ->
                                        val images = storedImages[phoneNumber].orEmpty()
                                        val candidate =
                                            if (phoneNumber in faceRecognitionData.failedPhoneNumbers)
                                                images.filter {
                                                    !it.isFailureBefore && it.useCount > 0
                                                }.randomOrNull()
                                            else images.randomOrNull()
                                        candidate?.let { image ->
                                            faceRecognitionData.storedFaceImageObjectIds[phoneNumber] =
                                                image.objectId
                                            BitmapFactory.decodeFile(
                                                ChaoxingFaceHelper.getFaceImageFile(
                                                    context,
                                                    image.objectId
                                                ).path
                                            )?.let { storedBitmap ->
                                                faceRecognitionData.faceImageObjectIds[phoneNumber] =
                                                    ChaoxingUploadedFaceInformation(
                                                        image.objectId,
                                                        storedBitmap,
                                                        storedBitmap
                                                    )
                                            }
                                        }
                                    }
                                }
                                if (isFaceRequired && (
                                            (isSelf && selfClient.phoneNumber !in faceRecognitionData.faceImageObjectIds.keys) ||
                                                    otherUserSessionList.any { it != null && it.phoneNumber !in faceRecognitionData.faceImageObjectIds.keys }
                                            )
                                )
                                    isFaceImageCaptured = true
                                else startSigningWithSelectedLocation()
                            }
                        }
                    }
                    AnimatedVisibility(
                        isFaceImageCaptured, enter = slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = tween(300)
                        ),
                        exit = slideOutHorizontally(
                            animationSpec = tween(400),
                            targetOffsetX = { (it * 1.5).toInt() }
                        )
                    ) {
                        val selfClient = ChaoxingHttpClient.getClientInstanceOrClone(
                            destination.isCloneSession
                        ) ?: client
                        FaceRecognitionComponent(
                            mutableListOf<Pair<String, String>>().apply {
                                if (isSelfForSign && !faceRecognitionData.faceImageObjectIds.containsKey(
                                        selfClient.phoneNumber
                                    )
                                ) add(selfClient.phoneNumber to selfClient.name)
                                otherUserSessionForSignList.forEach {
                                    if (it != null && !faceRecognitionData.faceImageObjectIds.containsKey(
                                            it.phoneNumber
                                        )
                                    ) add(it.phoneNumber to it.name)
                                }
                            }, onCancel = {
                                isSigning.value = false
                                isFaceImageCaptured = false
                            }) { bitmaps, isUseProfileImage ->
                            bitmaps.forEach { (string, images) ->
                                faceRecognitionData.setStatus(
                                    if (isUseProfileImage) FaceRecognitionImageStatus.UseProfileImage
                                    else FaceRecognitionImageStatus.NewImageAdded,
                                    string,
                                    otherUserSessionForSignList
                                )
                                faceRecognitionData.capturedBitmaps[string] = images
                                if (!isUseProfileImage) {
                                    faceRecognitionData.newImagePhones.add(string)
                                }
                            }
                            startSigningWithSelectedLocation()
                            isFaceImageCaptured = false
                        }
                    }
                    AnimatedVisibility(
                        isGetLocation,
                        enter =
                            slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = tween(300)
                            ) + fadeIn(
                                animationSpec = tween(300)
                            ),
                        exit =
                            slideOutHorizontally(
                                animationSpec = tween(300),
                                targetOffsetX = { it }) +
                                    fadeOut(animationSpec = tween(300)),
                        modifier = Modifier.zIndex(1f)
                    ) {
                        BackHandler(isGetLocation) {
                            if (isPendingSignAfterMapPick) {
                                isSigning.value = false
                            }
                            isPendingSignAfterMapPick = false
                            isGetLocation = false
                        }
                        GetLocationComponent(
                            locationInfo = signInfo,
                            classId = destination.classId,
                            confirmButtonText = {
                                Text(if (isPendingSignAfterMapPick) "签到" else "确定位置")
                            },
                            initialLocation = selectedLocation,
                            initialLabel = matchedLessonLocation?.roomName
                        ) { result ->
                            val isShouldSignNow = isPendingSignAfterMapPick
                            isPendingSignAfterMapPick = false
                            isGetLocation = false
                            selectedLocation = result
                            matchedLessonLocation = matchedLessonLocation?.copy(
                                location = result.toChaoxingLocation(),
                                isFromTrustedCache = true
                            )
                            if (isShouldSignNow) {
                                signedLocation = result
                                signHandler.startSigning(
                                    result,
                                    isSelfForSign,
                                    otherUserSessionForSignList,
                                    hapticFeedback,
                                    coroutineScope,
                                    snackbarHost
                                )
                            }
                        }
                    }
                } else {
                    CenterCircularProgressIndicator()
                }
            }
        }
    }
}
