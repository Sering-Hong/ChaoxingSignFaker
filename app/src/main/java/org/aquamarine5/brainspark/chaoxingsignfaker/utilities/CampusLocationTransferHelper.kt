package org.aquamarine5.brainspark.chaoxingsignfaker.utilities

import android.content.Context
import android.net.Uri
import com.alibaba.fastjson2.JSON
import com.alibaba.fastjson2.JSONArray
import com.alibaba.fastjson2.JSONObject
import com.alibaba.fastjson2.JSONWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingClassSchedule
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLesson
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLocation
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingSignFakerDataStore
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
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

data class CampusTransferPreview(
    val format: String,
    val lessonCount: Int,
    val locationCount: Int,
    val isHasFirstWeekDate: Boolean
)

data class CampusBundleImportResult(
    val format: String,
    val lessonsImported: Int,
    val lessonsSkipped: Int,
    val locationsImported: Int,
    val locationsSkipped: Int
)

object CampusLocationTransferHelper {
    const val FORMAT_CAMPUS_BUNDLE_V1 = "campus_bundle_v1"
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

    fun previewTransferJson(rawJson: String): Result<CampusTransferPreview> = runCatching {
        val trimmed = rawJson.trim()
        requirePredictable(trimmed.isNotEmpty()) { "导入内容不能为空" }
        val parsed = JSON.parse(trimmed)
        when (parsed) {
            is JSONObject -> {
                val rawFormat = parsed.getString("format")?.trim()?.lowercase().orEmpty()
                val lessonsArray = parsed.getJSONArray("lessons")
                val locationsArray = parsed.getJSONArray("locations")
                    ?: parsed.getJSONArray("favorites")
                val itemsArray = parsed.getJSONArray("items")
                val isHasFirstWeekDate = extractFirstWeekDate(parsed) > 0L

                when {
                    rawFormat == FORMAT_CAMPUS_BUNDLE_V1 ||
                        (lessonsArray != null && locationsArray != null) -> {
                        CampusTransferPreview(
                            format = FORMAT_CAMPUS_BUNDLE_V1,
                            lessonCount = lessonsArray?.size ?: 0,
                            locationCount = locationsArray?.size ?: 0,
                            isHasFirstWeekDate = isHasFirstWeekDate
                        )
                    }

                    rawFormat == FORMAT_CAMPUS_LESSONS_V1 || lessonsArray != null -> {
                        CampusTransferPreview(
                            format = FORMAT_CAMPUS_LESSONS_V1,
                            lessonCount = (lessonsArray ?: itemsArray)?.size ?: 0,
                            locationCount = 0,
                            isHasFirstWeekDate = isHasFirstWeekDate
                        )
                    }

                    rawFormat == FORMAT_CAMPUS_LOCATIONS_V1 || locationsArray != null -> {
                        CampusTransferPreview(
                            format = FORMAT_CAMPUS_LOCATIONS_V1,
                            lessonCount = 0,
                            locationCount = (locationsArray ?: itemsArray)?.size ?: 0,
                            isHasFirstWeekDate = false
                        )
                    }

                    itemsArray != null -> {
                        val firstObj = findFirstJsonObject(itemsArray)
                            ?: throw ChaoxingPredictableException("JSON 的 items 数组为空或格式无效")
                        when {
                            isLessonJsonObject(firstObj) -> CampusTransferPreview(
                                format = FORMAT_CAMPUS_LESSONS_V1,
                                lessonCount = itemsArray.size,
                                locationCount = 0,
                                isHasFirstWeekDate = isHasFirstWeekDate
                            )

                            isLocationJsonObject(firstObj) -> CampusTransferPreview(
                                format = FORMAT_CAMPUS_LOCATIONS_V1,
                                lessonCount = 0,
                                locationCount = itemsArray.size,
                                isHasFirstWeekDate = false
                            )

                            else -> throw ChaoxingPredictableException("无法识别的 JSON 内容结构")
                        }
                    }

                    else -> throw ChaoxingPredictableException("JSON 中缺少 lessons 或 locations 数组")
                }
            }

            is JSONArray -> {
                requirePredictable(parsed.isNotEmpty()) { "JSON 数组不能为空" }
                val firstObj = findFirstJsonObject(parsed)
                    ?: throw ChaoxingPredictableException("JSON 数组中没有有效对象")
                when {
                    isLessonJsonObject(firstObj) -> CampusTransferPreview(
                        format = FORMAT_CAMPUS_LESSONS_V1,
                        lessonCount = parsed.size,
                        locationCount = 0,
                        isHasFirstWeekDate = false
                    )

                    isLocationJsonObject(firstObj) -> CampusTransferPreview(
                        format = FORMAT_CAMPUS_LOCATIONS_V1,
                        lessonCount = 0,
                        locationCount = parsed.size,
                        isHasFirstWeekDate = false
                    )

                    else -> throw ChaoxingPredictableException("无法识别该 JSON 数组为课表或坐标")
                }
            }

            else -> throw ChaoxingPredictableException("无效的 JSON 格式")
        }
    }.onFailure { throwable ->
        if (throwable is CancellationException) throw throwable
    }

    suspend fun importAnyJson(
        context: Context,
        rawJson: String,
        isReplaceExistingLessons: Boolean = false
    ): Result<CampusBundleImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val preview = previewTransferJson(rawJson).getOrThrow()
            when (preview.format) {
                FORMAT_CAMPUS_BUNDLE_V1 -> {
                    val parsed = JSON.parse(rawJson.trim()) as? JSONObject
                        ?: throw ChaoxingPredictableException("无效的联包 JSON 格式")
                    val lessonsArray = parsed.getJSONArray("lessons")
                    val locationsArray = parsed.getJSONArray("locations")
                        ?: parsed.getJSONArray("favorites")
                    var lessonsImported = 0
                    var lessonsSkipped = 0
                    if (lessonsArray != null && lessonsArray.isNotEmpty()) {
                        val lessonResult = importLessonsJson(
                            context = context,
                            rawJson = rawJson,
                            isReplaceExisting = isReplaceExistingLessons
                        ).getOrThrow()
                        lessonsImported = lessonResult.importedCount
                        lessonsSkipped = lessonResult.skippedCount
                    }
                    var locationsImported = 0
                    var locationsSkipped = 0
                    if (locationsArray != null && locationsArray.isNotEmpty()) {
                        val locationResult = importLocationsJson(
                            context = context,
                            rawJson = rawJson
                        ).getOrThrow()
                        locationsImported = locationResult.importedCount
                        locationsSkipped = locationResult.skippedCount
                    }
                    CampusBundleImportResult(
                        format = FORMAT_CAMPUS_BUNDLE_V1,
                        lessonsImported = lessonsImported,
                        lessonsSkipped = lessonsSkipped,
                        locationsImported = locationsImported,
                        locationsSkipped = locationsSkipped
                    )
                }

                FORMAT_CAMPUS_LESSONS_V1 -> {
                    val lessonResult = importLessonsJson(
                        context = context,
                        rawJson = rawJson,
                        isReplaceExisting = isReplaceExistingLessons
                    ).getOrThrow()
                    CampusBundleImportResult(
                        format = FORMAT_CAMPUS_LESSONS_V1,
                        lessonsImported = lessonResult.importedCount,
                        lessonsSkipped = lessonResult.skippedCount,
                        locationsImported = 0,
                        locationsSkipped = 0
                    )
                }

                FORMAT_CAMPUS_LOCATIONS_V1 -> {
                    val locationResult = importLocationsJson(
                        context = context,
                        rawJson = rawJson
                    ).getOrThrow()
                    CampusBundleImportResult(
                        format = FORMAT_CAMPUS_LOCATIONS_V1,
                        lessonsImported = 0,
                        lessonsSkipped = 0,
                        locationsImported = locationResult.importedCount,
                        locationsSkipped = locationResult.skippedCount
                    )
                }

                else -> throw ChaoxingPredictableException("不支持的导入格式：${preview.format}")
            }
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
        }
    }

    suspend fun exportCampusBundleJson(context: Context): String = withContext(Dispatchers.IO) {
        val dataStore = context.chaoxingDataStore.data.first()
        val root = JSONObject().apply {
            put("format", FORMAT_CAMPUS_BUNDLE_V1)
            put("exportedAt", Instant.now().toString())
            put("source", "ChaoxingSignFaker")
            put("firstWeekDate", dataStore.classSchedule.firstWeekDate)
            put("lessons", buildLessonsJsonArray(dataStore.classSchedule))
            put("locations", buildLocationsJsonArray(dataStore))
        }
        JSON.toJSONString(root, JSONWriter.Feature.PrettyFormat)
    }

    suspend fun readTextFromUri(
        context: Context,
        uri: Uri,
        maxBytes: Int = 2 * 1024 * 1024
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val inputStream = context.contentResolver.openInputStream(uri)
            requirePredictable(inputStream != null) { "无法打开所选文件" }
            inputStream.use { stream ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var totalBytes = 0
                while (true) {
                    val readCount = stream.read(buffer)
                    if (readCount <= 0) break
                    totalBytes += readCount
                    requirePredictable(totalBytes <= maxBytes) {
                        "文件体积过大，超过 ${maxBytes / (1024 * 1024)} MB 限制"
                    }
                    output.write(buffer, 0, readCount)
                }
                String(output.toByteArray(), Charsets.UTF_8)
            }
        }.onFailure { throwable ->
            if (throwable is CancellationException) throw throwable
        }
    }

    fun formatImportSummary(result: CampusBundleImportResult): String {
        val parts = mutableListOf<String>()
        if (result.format == FORMAT_CAMPUS_BUNDLE_V1 || result.format == FORMAT_CAMPUS_LESSONS_V1) {
            if (result.lessonsImported > 0 || result.lessonsSkipped > 0 || result.format == FORMAT_CAMPUS_LESSONS_V1) {
                parts.add("课程新增 ${result.lessonsImported} 节、跳过 ${result.lessonsSkipped} 节")
            }
        }
        if (result.format == FORMAT_CAMPUS_BUNDLE_V1 || result.format == FORMAT_CAMPUS_LOCATIONS_V1) {
            if (result.locationsImported > 0 || result.locationsSkipped > 0 || result.format == FORMAT_CAMPUS_LOCATIONS_V1) {
                parts.add("坐标新增 ${result.locationsImported} 个、跳过 ${result.locationsSkipped} 个")
            }
        }
        return if (parts.isEmpty()) {
            "导入完成，未检测到新增数据"
        } else {
            "导入完成：" + parts.joinToString("；")
        }
    }

    suspend fun exportLocationsJson(context: Context): String = withContext(Dispatchers.IO) {
        val dataStore = context.chaoxingDataStore.data.first()
        val root = JSONObject().apply {
            put("format", FORMAT_CAMPUS_LOCATIONS_V1)
            put("exportedAt", Instant.now().toString())
            put("source", "ChaoxingSignFaker")
            put("locations", buildLocationsJsonArray(dataStore))
        }
        JSON.toJSONString(root, JSONWriter.Feature.PrettyFormat)
    }

    private fun buildLocationsJsonArray(dataStore: ChaoxingSignFakerDataStore): JSONArray {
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
        return locationsArray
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
        val root = JSONObject().apply {
            put("format", FORMAT_CAMPUS_LESSONS_V1)
            put("exportedAt", Instant.now().toString())
            put("firstWeekDate", schedule.firstWeekDate)
            put("lessons", buildLessonsJsonArray(schedule))
        }
        JSON.toJSONString(root, JSONWriter.Feature.PrettyFormat)
    }

    private fun buildLessonsJsonArray(schedule: ChaoxingClassSchedule): JSONArray {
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
        return lessonsArray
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
            val firstWeekDateFromJson = (parsed as? JSONObject)?.let { extractFirstWeekDate(it) } ?: 0L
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
                        .setWeeks(extractWeeks(obj))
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
                if (firstWeekDateFromJson > 0L && (isReplaceExisting || scheduleBuilder.firstWeekDate <= 0L)) {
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

    private fun findFirstJsonObject(array: JSONArray): JSONObject? {
        for (index in 0 until array.size) {
            val obj = array.getJSONObject(index)
            if (obj != null) return obj
        }
        return null
    }

    private fun isLessonJsonObject(obj: JSONObject): Boolean =
        obj.containsKey("dayOfWeek") ||
            obj.containsKey("courseName") ||
            obj.containsKey("startTime") ||
            obj.containsKey("startMinuteOfDay")

    private fun isLocationJsonObject(obj: JSONObject): Boolean =
        (obj.containsKey("latitude") || obj.containsKey("lat")) &&
            (obj.containsKey("longitude") || obj.containsKey("lng") || obj.containsKey("lon"))

    private fun extractFirstWeekDate(obj: JSONObject): Long {
        val raw = obj.get("firstWeekDate") ?: return 0L
        return when (raw) {
            is Number -> raw.toLong()
            is String -> {
                val trimmed = raw.trim()
                trimmed.toLongOrNull() ?: runCatching {
                    LocalDate.parse(trimmed)
                        .atStartOfDay(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli()
                }.getOrElse { throwable ->
                    if (throwable is CancellationException) throw throwable
                    0L
                }
            }

            else -> 0L
        }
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

    private fun extractWeeks(obj: JSONObject): String {
        val raw = obj.get("weeks")
        if (raw is JSONArray) {
            val joined = (0 until raw.size)
                .mapNotNull { raw.get(it)?.toString()?.trim()?.takeIf { item -> item.isNotEmpty() } }
                .joinToString(",")
            if (joined.isNotEmpty()) return joined
        }
        return extractString(obj, "weeks")
            ?: "1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20"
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
