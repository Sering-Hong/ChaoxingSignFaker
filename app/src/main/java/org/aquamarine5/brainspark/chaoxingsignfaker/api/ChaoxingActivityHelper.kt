/*
 * Copyright (c) 2025-2026, @aquamarine5 (@海蓝色的咕咕鸽). All Rights Reserved.
 * Author: aquamarine5@163.com (Github: https://github.com/aquamarine5) and Brainspark (previously RenegadeCreation)
 * Repository: https://github.com/aquamarine5/ChaoxingSignFaker
 */

package org.aquamarine5.brainspark.chaoxingsignfaker.api

import com.alibaba.fastjson2.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingCourseActivitiesEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingCourseEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.ChaoxingSignActivityEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.RecommendActivityEntity
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.ChaoxingParseDataException
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.checkResponseThrowException
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.requirePredictable
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.sentryReport
import kotlin.time.Duration.Companion.minutes

object ChaoxingActivityHelper {
    enum class SignRedirectStatus {
        COMMON,
        SIGN_IN_AND_SIGN_OUT_PUBLISHED,
        SIGN_OUT,
        SIGN_IN_BUT_SIGN_OUT_UNPUBLISHED
    }

    private val URL_ACTIVITY_LOAD =
        "https://mobilelearn.chaoxing.com/v2/apis/active/student/activelist?fid=0&showNotStartedActive=0".toHttpUrl()

    const val NO_SIGN_OFF_EVENT = 4999L

    val AVAILABLE_INTERVAL = 20.minutes.inWholeMilliseconds

    suspend fun checkCourseHaveAvailableActivity(
        client: ChaoxingHttpRequester,
        classId: Int,
        courseId: Long
    ): RecommendActivityEntity? = withContext(Dispatchers.IO) {
        client.newCall(
            Request.Builder().get().url(
                URL_ACTIVITY_LOAD.newBuilder()
                    .addQueryParameter("courseId", courseId.toString())
                    .addQueryParameter("classId", classId.toString())
                    .build()
            ).build()
        ).execute().use {
            it.checkResponseThrowException()
            val jsonResult = JSONObject.parseObject(it.body.string())?.getJSONObject("data")
            (jsonResult?.getJSONArray("activeList") ?: return@withContext null).asSequence()
                .mapNotNull { activity ->
                    activity as? JSONObject
                }.firstOrNull { activity ->
                    val type = activity.getIntValue("type")
                    val status = activity.getIntValue("status")
                    val startTime = activity.getLongValue("startTime")
                    val activeId = activity.getLongValue("id")
                    activeId > 0L &&
                        (type == 2 || type == 74) &&
                        status == 1 &&
                        startTime + AVAILABLE_INTERVAL > System.currentTimeMillis()
                }?.let { activity ->
                    val activeId = activity.getLongValue("id")
                    val startTime = activity.getLongValue("startTime")
                    RecommendActivityEntity(
                        CoroutineScope(SupervisorJob() + Dispatchers.IO).async(
                            start = CoroutineStart.LAZY
                        ) {
                            ChaoxingSignHelper.getRedirectDestination(
                                activeId,
                                classId,
                                courseId
                            )
                        },
                        startTime,
                        ChaoxingCourseHelper.queryClassName(client, classId),
                        classId,
                        courseId,
                        activity.getString("nameOne").orEmpty()
                    )
                }
        }
    }

    suspend fun getActivitiesEntity(
        client: ChaoxingHttpRequester,
        courses: List<ChaoxingCourseEntity>,
        onPartialFailure: (Int) -> Unit = {}
    ): ChaoxingCourseActivitiesEntity {
        requirePredictable(courses.isNotEmpty()) { "Courses should not be empty." }
        val results = coroutineScope {
            courses.map { course ->
                async {
                    runCatching {
                        getActivitiesEntity(client, course)
                    }.onFailure {
                        if (it is CancellationException) throw it
                    }
                }
            }.awaitAll()
        }
        val failures = results.filter { it.isFailure }
        if (failures.size == results.size) {
            failures.first().getOrThrow()
        }
        failures.forEach { it.exceptionOrNull()?.sentryReport() }
        if (failures.isNotEmpty()) {
            onPartialFailure(failures.size)
        }
        val entities = results.mapNotNull { it.getOrNull() }
        val representative = courses.first()
        val mergedActivities = entities.flatMap { it.signActivities }
            .distinctBy { it.id }
            .sortedByDescending { it.startTime }
        return ChaoxingCourseActivitiesEntity(
            entities.first().ext,
            representative,
            mergedActivities
        )
    }

    suspend fun getActivitiesEntity(
        client: ChaoxingHttpRequester,
        course: ChaoxingCourseEntity
    ): ChaoxingCourseActivitiesEntity =
        withContext(Dispatchers.IO) {
            client.newCall(
                Request.Builder().get().url(
                    URL_ACTIVITY_LOAD.newBuilder()
                        .addQueryParameter("courseId", course.courseId.toString())
                        .addQueryParameter("classId", course.classId.toString())
                        .build()
                ).build()
            ).execute().use { response ->
                response.checkResponseThrowException()
                val responseBody = response.body.string()
                val fullJson = JSONObject.parseObject(responseBody)
                val jsonResult = fullJson?.getJSONObject("data")
                    ?: throw ChaoxingParseDataException(
                        fullJson?.getString("errorMsg") ?: "解析课程数据失败",
                        data = responseBody
                    )
                val activeList = jsonResult.getJSONArray("activeList")?.mapNotNull { activity ->
                    activity as? JSONObject
                }?.filter { activity ->
                    val type = activity.getIntValue("type")
                    type == 2 || type == 74
                } ?: throw ChaoxingParseDataException(
                    fullJson.getString("errorMsg") ?: "解析课程数据失败",
                    data = jsonResult.toJSONString()
                )
                val extJson = jsonResult.getJSONObject("ext")?.toString().orEmpty()
                val signActivities = List(activeList.size) { i ->
                    val activity = activeList[i]
                    runCatching {
                        ChaoxingSignActivityEntity(
                            activity.getLongValue("startTime"),
                            activity.getLongValue("endTime"),
                            activity.getIntValue("userStatus"),
                            activity.getString("otherId").orEmpty(),
                            activity.getIntValue("isLook") == 1,
                            activity.getIntValue("type"),
                            activity.getIntValue("activeType"),
                            activity.getString("nameOne").orEmpty(),
                            activity.getLongValue("id"),
                            activity.getIntValue("status"),
                            activity.getString("nameFour").orEmpty(),
                            course,
                            extJson
                        )
                    }.getOrElse {
                        if (it is CancellationException) throw it
                        throw ChaoxingParseDataException(
                            "解析课程活动数据失败：${it.message}",
                            it,
                            activity.toJSONString()
                        )
                    }
                }
                runCatching {
                    ChaoxingCourseActivitiesEntity(
                        extJson,
                        course,
                        signActivities
                    )
                }.getOrElse {
                    if (it is CancellationException) throw it
                    throw ChaoxingParseDataException(
                        "解析课程活动数据失败: ${it.message}",
                        it,
                        jsonResult.toJSONString()
                    )
                }
            }
        }
}