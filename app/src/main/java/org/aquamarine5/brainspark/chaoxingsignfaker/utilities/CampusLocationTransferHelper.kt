package org.aquamarine5.brainspark.chaoxingsignfaker.utilities

import android.content.Context
import com.alibaba.fastjson2.JSON
import com.alibaba.fastjson2.JSONArray
import com.alibaba.fastjson2.JSONObject
import com.alibaba.fastjson2.JSONWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLesson
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLocation
import java.time.Instant
import java.util.Locale

data class LocationTransferResult(
    val importedCount: Int,
    val skippedCount: Int,
    val totalCount: Int
)

data class LessonTransferResult(
    val importedCount: Int,
    val skippedCount: Int,
    val totalCount: Int
)

object CampusLocationTransferHelper {
    const val FORMAT_CAMPUS_LOCATIONS_V1 = "campus_locations_v1"
    const val FORMAT_CAMPUS_LESSONS_V1 = "campus_lessons_v1"
    private const val DUPLICATE_DISTANCE_METERS = 35.0
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalizeLocationKey(raw: String): String {
        val halfWidth = buildString(raw.length) {
            raw.forEach { ch ->
                when {
                    ch.code in 0xFF01..0xFF5E -> append((ch.code - 0xFEE0).toChar())
                    ch == '\u3000' -> append(' ')
                    else -> append(ch)
                }
            }
        }
        return halfWidth.trim().replace(WHITESPACE_REGEX, " ").lowercase()
    }

    suspend fun exportLocationsJson(context: Context): String = withContext(Dispatchers.IO) {
        val dataStore = context.chaoxingDataStore.data.first()
        val roomByLocationKey = mutableMapOf<String, String>()
        dataStore.roomRememberedLocationMap.forEach { (roomKey, loc) ->
            val coordKey = "${loc.latitude}:${loc.longitude}"
            if (roomKey.isNotBlank() && !roomByLocationKey.containsKey(coordKey)) {
                roomByLocationKey[coordKey] = loc.label.ifBlank { roomKey }
            }
        }

        val exportedLocations = mutableListOf<Pair<String, ChaoxingLocation>>()
        dataStore.locationsList.forEach { loc ->
            if (isValidCoordinates(loc.latitude, loc.longitude)) {
                val coordKey = "${loc.latitude}:${loc.longitude}"
                val roomName = roomByLocationKey[coordKey] ?: loc.label
                exportedLocations.add(roomName to loc)
            }
        }
        dataStore.roomRememberedLocationMap.forEach { (roomKey, loc) ->
            if (!isValidCoordinates(loc.latitude, loc.longitude)) return@forEach
            val isAlreadyIncluded = exportedLocations.any { (_, existing) ->
                isDuplicateLocation(existing, loc)
            }
            if (!isAlreadyIncluded) {
                exportedLocations.add(loc.label.ifBlank { roomKey } to loc)
            }
        }

        val locationsArray = JSONArray()
        exportedLocations.forEach { (roomName, loc) ->
            val (wgsLat, wgsLng) = CoordTransformHelper.bd09ToWgs84(loc.latitude, loc.longitude)
            val displayLabel = loc.label.ifBlank { roomName.ifBlank { loc.address } }
            val displayAddress = loc.address.ifBlank { displayLabel }
            val entry = JSONObject().apply {
                put("name", displayLabel)
                put("label", displayLabel)
                put("address", displayAddress)
                put("latitude", wgsLat)
                put("longitude", wgsLng)
                put("coordSystem", "wgs84")
                if (roomName.isNotBlank()) {
                    put("room", roomName)
                }
            }
            locationsArray.add(entry)
        }

        val root = JSONObject().apply {
            put("format", FORMAT_CAMPUS_LOCATIONS_V1)
            put("exportedAt", Instant.now().toString())
            put("source", "ChaoxingSignFaker")
            put("locations", locationsArray)
        }
        JSON.toJSONString(root, JSONWriter.Feature.PrettyFormat)
    }

    suspend fun importLocationsJson(
        context: Context,
        rawJson: String
    ): Result<LocationTransferResult> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawJson.trim()
            requirePredictable(trimmed.isNotEmpty()) { "导入内容不能为空" }
            val parsed = JSON.parse(trimmed)
            val itemsArray: JSONArray = when (parsed) {
                is JSONArray -> parsed
                is JSONObject -> {
                    parsed.getJSONArray("locations")
                        ?: parsed.getJSONArray("items")
                        ?: parsed.getJSONArray("favorites")
                        ?: throw ChaoxingPredictableException("JSON 中缺少 locations 数组")
                }

                else -> throw ChaoxingPredictableException("无效的坐标 JSON 格式")
            }

            val parsedCandidates = mutableListOf<Pair<String, ChaoxingLocation>>()
            var skippedInvalid = 0
            for (index in 0 until itemsArray.size) {
                val obj = itemsArray.getJSONObject(index)
                if (obj == null) {
                    skippedInvalid++
                    continue
                }
                val rawLat = extractDouble(obj, "latitude", "lat")
                val rawLng = extractDouble(obj, "longitude", "lng", "lon")
                if (rawLat == null || rawLng == null || !isValidCoordinates(rawLat, rawLng)) {
                    skippedInvalid++
                    continue
                }
                val crs = parseCoordSystem(
                    obj.getString("coordSystem")
                        ?: obj.getString("crs")
                        ?: obj.getString("coord_system")
                        ?: obj.getString("datum")
                )
                val (bdLat, bdLng) = CoordTransformHelper.toBd09(rawLat, rawLng, crs)
                if (!isValidCoordinates(bdLat, bdLng)) {
                    skippedInvalid++
                    continue
                }
                val room = extractString(obj, "room", "roomName", "classroom").orEmpty()
                val label = extractString(obj, "label", "name", "title")
                    ?: room.ifBlank { extractString(obj, "address", "addr") ?: "导入位置" }
                val address = extractString(obj, "address", "addr") ?: label
                val location = ChaoxingLocation.newBuilder()
                    .setLabel(label)
                    .setAddress(address)
                    .setLatitude(bdLat)
                    .setLongitude(bdLng)
                    .build()
                val roomKey = normalizeLocationKey(room.ifBlank { label })
                parsedCandidates.add(roomKey to location)
            }

            var importedCount = 0
            var skippedDuplicate = 0
            context.chaoxingDataStore.updateData { dataStore ->
                importedCount = 0
                skippedDuplicate = 0
                val builder = dataStore.toBuilder()
                val mergedLocations = dataStore.locationsList.toMutableList()
                val existingRoomMap = dataStore.roomRememberedLocationMap.toMutableMap()

                parsedCandidates.forEach { (roomKey, candidate) ->
                    val existingMatch = mergedLocations.firstOrNull { existing ->
                        isDuplicateLocation(existing, candidate)
                    }
                    if (existingMatch != null) {
                        skippedDuplicate++
                        if (roomKey.isNotEmpty() && !existingRoomMap.containsKey(roomKey)) {
                            builder.putRoomRememberedLocation(roomKey, existingMatch)
                            existingRoomMap[roomKey] = existingMatch
                        }
                    } else {
                        mergedLocations.add(candidate)
                        builder.addLocations(candidate)
                        if (roomKey.isNotEmpty()) {
                            builder.putRoomRememberedLocation(roomKey, candidate)
                            existingRoomMap[roomKey] = candidate
                        }
                        importedCount++
                    }
                }
                builder.build()
            }

            LocationTransferResult(
                importedCount = importedCount,
                skippedCount = skippedInvalid + skippedDuplicate,
                totalCount = itemsArray.size
            )
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
        }
    }

    suspend fun exportLessonsJson(context: Context): String = withContext(Dispatchers.IO) {
        val schedule = context.chaoxingDataStore.data.first().classSchedule
        val lessonsArray = JSONArray()
        schedule.lessonsList.forEach { lesson ->
            val obj = JSONObject().apply {
                put("courseId", lesson.courseId)
                put("classId", lesson.classId)
                put("courseName", lesson.courseName)
                put("teacherName", lesson.teacherName)
                put("dayOfWeek", lesson.dayOfWeek)
                put("startMinuteOfDay", lesson.startMinuteOfDay)
                put("endMinuteOfDay", lesson.endMinuteOfDay)
                put("startTime", formatMinuteOfDay(lesson.startMinuteOfDay))
                put("endTime", formatMinuteOfDay(lesson.endMinuteOfDay))
                put("location", lesson.location)
                put("weeks", lesson.weeks)
            }
            lessonsArray.add(obj)
        }
        val root = JSONObject().apply {
            put("format", FORMAT_CAMPUS_LESSONS_V1)
            put("exportedAt", Instant.now().toString())
            put("firstWeekDate", schedule.firstWeekDate)
            put("lessons", lessonsArray)
        }
        JSON.toJSONString(root, JSONWriter.Feature.PrettyFormat)
    }

    suspend fun importLessonsJson(
        context: Context,
        rawJson: String,
        isReplaceExisting: Boolean = false
    ): Result<LessonTransferResult> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawJson.trim()
            requirePredictable(trimmed.isNotEmpty()) { "课表 JSON 不能为空" }
            val parsed = JSON.parse(trimmed)
            val firstWeekDateFromJson = (parsed as? JSONObject)?.getLongValue("firstWeekDate") ?: 0L
            val itemsArray: JSONArray = when (parsed) {
                is JSONArray -> parsed
                is JSONObject -> {
                    parsed.getJSONArray("lessons")
                        ?: parsed.getJSONArray("items")
                        ?: throw ChaoxingPredictableException("JSON 中缺少 lessons 数组")
                }

                else -> throw ChaoxingPredictableException("无效的课表 JSON 格式")
            }

            val parsedLessons = mutableListOf<ChaoxingLesson>()
            var skippedInvalid = 0
            for (index in 0 until itemsArray.size) {
                val obj = itemsArray.getJSONObject(index)
                if (obj == null) {
                    skippedInvalid++
                    continue
                }
                val courseName = extractString(obj, "courseName", "name", "title")
                val dayOfWeek = obj.getIntValue("dayOfWeek")
                val startMinute = resolveMinuteOfDay(obj, "startMinuteOfDay", "startTime")
                val endMinute = resolveMinuteOfDay(obj, "endMinuteOfDay", "endTime")
                if (courseName.isNullOrBlank() ||
                    dayOfWeek !in 1..7 ||
                    startMinute == null ||
                    endMinute == null ||
                    endMinute <= startMinute
                ) {
                    skippedInvalid++
                    continue
                }
                parsedLessons.add(
                    ChaoxingLesson.newBuilder()
                        .setCourseId(obj.getLongValue("courseId"))
                        .setClassId(obj.getIntValue("classId"))
                        .setCourseName(courseName)
                        .setTeacherName(extractString(obj, "teacherName", "teacher").orEmpty())
                        .setDayOfWeek(dayOfWeek)
                        .setStartMinuteOfDay(startMinute)
                        .setEndMinuteOfDay(endMinute)
                        .setLocation(extractString(obj, "location", "room", "classroom").orEmpty())
                        .setWeeks(extractString(obj, "weeks") ?: "1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20")
                        .build()
                )
            }

            var importedCount = 0
            var skippedDuplicate = 0
            context.chaoxingDataStore.updateData { dataStore ->
                importedCount = 0
                skippedDuplicate = 0
                val scheduleBuilder = dataStore.classSchedule.toBuilder()
                val existingList = if (isReplaceExisting) {
                    scheduleBuilder.clearLessons()
                    mutableListOf()
                } else {
                    dataStore.classSchedule.lessonsList.toMutableList()
                }

                parsedLessons.forEach { candidate ->
                    val isDuplicate = existingList.any { existing ->
                        existing.dayOfWeek == candidate.dayOfWeek &&
                            existing.startMinuteOfDay == candidate.startMinuteOfDay &&
                            existing.endMinuteOfDay == candidate.endMinuteOfDay &&
                            normalizeLocationKey(existing.courseName) == normalizeLocationKey(candidate.courseName)
                    }
                    if (isDuplicate) {
                        skippedDuplicate++
                    } else {
                        existingList.add(candidate)
                        scheduleBuilder.addLessons(candidate)
                        importedCount++
                    }
                }
                if (firstWeekDateFromJson > 0L && scheduleBuilder.firstWeekDate <= 0L) {
                    scheduleBuilder.setFirstWeekDate(firstWeekDateFromJson)
                }
                scheduleBuilder.setLastFetchTimestamp(System.currentTimeMillis())
                dataStore.toBuilder().setClassSchedule(scheduleBuilder.build()).build()
            }

            LessonTransferResult(
                importedCount = importedCount,
                skippedCount = skippedInvalid + skippedDuplicate,
                totalCount = itemsArray.size
            )
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
        }
    }

    suspend fun upsertLesson(
        context: Context,
        lesson: ChaoxingLesson,
        replaceIndex: Int? = null
    ) = withContext(Dispatchers.IO) {
        context.chaoxingDataStore.updateData { dataStore ->
            val currentLessons = dataStore.classSchedule.lessonsList.toMutableList()
            if (replaceIndex != null && replaceIndex in currentLessons.indices) {
                currentLessons[replaceIndex] = lesson
            } else {
                currentLessons.add(lesson)
            }
            val scheduleBuilder = dataStore.classSchedule.toBuilder()
                .clearLessons()
                .addAllLessons(currentLessons)
                .setLastFetchTimestamp(System.currentTimeMillis())
            dataStore.toBuilder().setClassSchedule(scheduleBuilder.build()).build()
        }
    }

    suspend fun deleteLessonAt(context: Context, index: Int) = withContext(Dispatchers.IO) {
        context.chaoxingDataStore.updateData { dataStore ->
            val currentLessons = dataStore.classSchedule.lessonsList.toMutableList()
            if (index !in currentLessons.indices) return@updateData dataStore
            currentLessons.removeAt(index)
            val scheduleBuilder = dataStore.classSchedule.toBuilder()
                .clearLessons()
                .addAllLessons(currentLessons)
            dataStore.toBuilder().setClassSchedule(scheduleBuilder.build()).build()
        }
    }

    suspend fun upsertLessonBySnapshot(
        context: Context,
        lesson: ChaoxingLesson,
        originalLesson: ChaoxingLesson? = null
    ) = withContext(Dispatchers.IO) {
        context.chaoxingDataStore.updateData { dataStore ->
            val currentLessons = dataStore.classSchedule.lessonsList.toMutableList()
            val matchIndex = if (originalLesson != null) {
                findLessonSnapshotIndex(currentLessons, originalLesson)
            } else {
                -1
            }
            if (matchIndex in currentLessons.indices) {
                currentLessons[matchIndex] = lesson
            } else {
                currentLessons.add(lesson)
            }
            val scheduleBuilder = dataStore.classSchedule.toBuilder()
                .clearLessons()
                .addAllLessons(currentLessons)
                .setLastFetchTimestamp(System.currentTimeMillis())
            dataStore.toBuilder().setClassSchedule(scheduleBuilder.build()).build()
        }
    }

    suspend fun deleteLessonBySnapshot(
        context: Context,
        targetLesson: ChaoxingLesson
    ) = withContext(Dispatchers.IO) {
        context.chaoxingDataStore.updateData { dataStore ->
            val currentLessons = dataStore.classSchedule.lessonsList.toMutableList()
            val matchIndex = findLessonSnapshotIndex(currentLessons, targetLesson)
            if (matchIndex !in currentLessons.indices) return@updateData dataStore
            currentLessons.removeAt(matchIndex)
            val scheduleBuilder = dataStore.classSchedule.toBuilder()
                .clearLessons()
                .addAllLessons(currentLessons)
            dataStore.toBuilder().setClassSchedule(scheduleBuilder.build()).build()
        }
    }

    private fun findLessonSnapshotIndex(
        lessons: List<ChaoxingLesson>,
        target: ChaoxingLesson
    ): Int {
        val exactIndex = lessons.indexOfFirst { it == target }
        if (exactIndex >= 0) return exactIndex
        val normalizedTargetName = normalizeLocationKey(target.courseName)
        val normalizedTargetRoom = normalizeLocationKey(target.location)
        return lessons.indexOfFirst { item ->
            item.dayOfWeek == target.dayOfWeek &&
                item.startMinuteOfDay == target.startMinuteOfDay &&
                item.endMinuteOfDay == target.endMinuteOfDay &&
                normalizeLocationKey(item.courseName) == normalizedTargetName &&
                normalizeLocationKey(item.location) == normalizedTargetRoom
        }
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 23 * 60 + 59)
        val hour = clamped / 60
        val minute = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    fun parseTimeToMinuteOfDay(raw: String): Int? {
        val parts = raw.trim().split(":", "：")
        if (parts.size != 2) return null
        val hour = parts[0].trim().toIntOrNull() ?: return null
        val minute = parts[1].trim().toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun resolveMinuteOfDay(obj: JSONObject, minuteKey: String, timeKey: String): Int? {
        if (obj.containsKey(minuteKey)) {
            val raw = obj.getIntValue(minuteKey)
            if (raw in 0 until 24 * 60) return raw
        }
        val timeText = obj.getString(timeKey) ?: return null
        return parseTimeToMinuteOfDay(timeText)
    }

    private fun parseCoordSystem(raw: String?): CoordSystem {
        val normalized = raw?.trim()?.lowercase()?.replace("-", "")?.replace("_", "") ?: return CoordSystem.WGS84
        return when (normalized) {
            "bd09", "bd09ll", "baidu" -> CoordSystem.BD09
            "gcj02", "amap", "gaode", "tencent", "mars" -> CoordSystem.GCJ02
            else -> CoordSystem.WGS84
        }
    }

    private fun extractDouble(obj: JSONObject, vararg keys: String): Double? {
        keys.forEach { key ->
            val raw = obj.get(key) ?: return@forEach
            val parsed = when (raw) {
                is Number -> raw.toDouble()
                is String -> raw.trim().toDoubleOrNull()
                else -> null
            }
            if (parsed != null) return parsed
        }
        return null
    }

    private fun extractString(obj: JSONObject, vararg keys: String): String? {
        keys.forEach { key ->
            val value = obj.getString(key)?.trim()
            if (!value.isNullOrEmpty()) return value
        }
        return null
    }

    internal fun isValidCoordinates(lat: Double, lng: Double): Boolean =
        CoordTransformHelper.isValidCoordinates(lat, lng)

    internal fun isDuplicateLocation(a: ChaoxingLocation, b: ChaoxingLocation): Boolean {
        val labelA = normalizeLocationKey(a.label)
        val labelB = normalizeLocationKey(b.label)
        if (labelA.isNotEmpty() && labelB.isNotEmpty()) {
            return labelA == labelB
        }
        val addrA = normalizeLocationKey(a.address)
        val addrB = normalizeLocationKey(b.address)
        if (addrA.isNotEmpty() && addrB.isNotEmpty() && addrA == addrB) return true
        return CoordTransformHelper.distanceMeters(
            a.latitude,
            a.longitude,
            b.latitude,
            b.longitude
        ) < DUPLICATE_DISTANCE_METERS
    }
}
