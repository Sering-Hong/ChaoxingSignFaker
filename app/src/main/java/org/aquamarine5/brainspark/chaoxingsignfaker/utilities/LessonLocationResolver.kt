package org.aquamarine5.brainspark.chaoxingsignfaker.utilities

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingLessonHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLesson
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingLocation
import org.aquamarine5.brainspark.chaoxingsignfaker.datastore.ChaoxingSignFakerDataStore

data class ResolvedLessonLocation(
    val roomName: String,
    val courseName: String,
    val location: ChaoxingLocation,
    val isFromTrustedCache: Boolean
)

data class BatchResolveResult(
    val totalRooms: Int,
    val resolvedCount: Int,
    val alreadyKnownCount: Int,
    val failedRooms: List<String>
)

object LessonLocationResolver {
    private const val BATCH_RESOLVE_DELAY_MS = 350L
    private val TRAILING_ROOM_SUFFIX_REGEX =
        Regex("[\\s\\-_]*(?:[a-z]?\\d+(?:[-_.]\\d+)*[a-z]?)(?:室|教室)?$")

    fun normalizeRoomName(raw: String): String =
        CampusLocationTransferHelper.normalizeLocationKey(raw)

    private fun stripTrailingRoomNumber(normalizedRoom: String): String =
        normalizedRoom.replace(TRAILING_ROOM_SUFFIX_REGEX, "").trim()

    fun findCachedLocationForRoom(
        datastore: ChaoxingSignFakerDataStore,
        rawRoom: String
    ): ChaoxingLocation? {
        val normalizedRoom = normalizeRoomName(rawRoom)
        if (normalizedRoom.isEmpty()) return null

        val exactFavorite = datastore.locationsList.firstOrNull { fav ->
            CampusLocationTransferHelper.isValidCoordinates(fav.latitude, fav.longitude) &&
                (normalizeRoomName(fav.label) == normalizedRoom ||
                    normalizeRoomName(fav.address) == normalizedRoom)
        }
        if (exactFavorite != null) return exactFavorite

        val directRemembered = datastore.roomRememberedLocationMap[normalizedRoom]
        if (directRemembered != null &&
            CampusLocationTransferHelper.isValidCoordinates(directRemembered.latitude, directRemembered.longitude)
        ) {
            return directRemembered
        }

        val scannedRemembered = datastore.roomRememberedLocationMap.entries.firstOrNull { (key, loc) ->
            normalizeRoomName(key) == normalizedRoom &&
                CampusLocationTransferHelper.isValidCoordinates(loc.latitude, loc.longitude)
        }?.value
        if (scannedRemembered != null) return scannedRemembered

        val buildingPrefix = stripTrailingRoomNumber(normalizedRoom)
        if (buildingPrefix.length >= 2 && buildingPrefix != normalizedRoom) {
            val buildingFavorite = datastore.locationsList.firstOrNull { fav ->
                if (!CampusLocationTransferHelper.isValidCoordinates(fav.latitude, fav.longitude)) {
                    return@firstOrNull false
                }
                val favLabel = normalizeRoomName(fav.label)
                if (favLabel.isEmpty()) return@firstOrNull false
                favLabel == buildingPrefix ||
                    (stripTrailingRoomNumber(favLabel) == favLabel && favLabel.endsWith(buildingPrefix))
            }
            if (buildingFavorite != null) return buildingFavorite

            val buildingRemembered = datastore.roomRememberedLocationMap.entries.firstOrNull { (key, loc) ->
                val normalizedKey = normalizeRoomName(key)
                CampusLocationTransferHelper.isValidCoordinates(loc.latitude, loc.longitude) &&
                    normalizedKey == buildingPrefix
            }?.value
            if (buildingRemembered != null) return buildingRemembered
        }

        return null
    }

    suspend fun resolveForSign(
        context: Context,
        classId: Int? = null,
        courseId: Long? = null,
        courseName: String? = null,
        explicitLesson: ChaoxingLesson? = null,
        isAllowOnlineSearch: Boolean = true
    ): ResolvedLessonLocation? = withContext(Dispatchers.IO) {
        val datastore = context.chaoxingDataStore.data.first()
        val targetLesson = explicitLesson
            ?: findMatchingLesson(context, datastore, classId, courseId, courseName)
            ?: return@withContext null

        val room = targetLesson.location.trim()
        if (room.isEmpty()) return@withContext null

        val cached = findCachedLocationForRoom(datastore, room)
        if (cached != null) {
            return@withContext ResolvedLessonLocation(
                roomName = room,
                courseName = targetLesson.courseName,
                location = cached,
                isFromTrustedCache = true
            )
        }

        if (!isAllowOnlineSearch) return@withContext null

        val resolvedOnline = searchRoomLocationOnline(context, datastore, room) ?: return@withContext null
        ResolvedLessonLocation(
            roomName = room,
            courseName = targetLesson.courseName,
            location = resolvedOnline,
            isFromTrustedCache = false
        )
    }

    suspend fun resolveRoomOnline(
        context: Context,
        roomName: String
    ): ChaoxingLocation? = withContext(Dispatchers.IO) {
        val trimmed = roomName.trim()
        if (trimmed.isEmpty()) return@withContext null
        val datastore = context.chaoxingDataStore.data.first()
        searchRoomLocationOnline(context, datastore, trimmed)
    }

    suspend fun saveRoomLocationAndSync(
        context: Context,
        roomName: String,
        location: ChaoxingLocation,
        isAutoFavorite: Boolean = true,
        isUpdatePreferred: Boolean = true
    ): ChaoxingLocation = withContext(Dispatchers.IO) {
        val trimmedRoom = roomName.trim()
        val normalizedRoom = normalizeRoomName(trimmedRoom)
        val normalizedLocation = location.toBuilder()
            .setLabel(location.label.ifBlank { trimmedRoom.ifBlank { location.address } })
            .setAddress(location.address.ifBlank { location.label.ifBlank { trimmedRoom } })
            .build()

        context.chaoxingDataStore.updateData { dataStore ->
            val builder = dataStore.toBuilder()
            if (normalizedRoom.isNotEmpty()) {
                builder.putRoomRememberedLocation(normalizedRoom, normalizedLocation)
            }
            if (isUpdatePreferred) {
                builder.setPreferredLocation(normalizedLocation)
                builder.setPreferences(
                    dataStore.preferences.toBuilder()
                        .setPreferredLocationMode(ChaoxingPlaceSearchHelper.LOCATION_MODE_PREFERRED)
                        .build()
                )
            }
            if (isAutoFavorite) {
                val updatedFavorites = dataStore.locationsList.toMutableList()
                val labelIndex = updatedFavorites.indexOfFirst { fav ->
                    normalizedRoom.isNotEmpty() && normalizeRoomName(fav.label) == normalizedRoom
                }
                if (labelIndex >= 0) {
                    updatedFavorites[labelIndex] = normalizedLocation
                    builder.clearLocations().addAllLocations(updatedFavorites)
                } else {
                    val isNearDuplicate = updatedFavorites.any { fav ->
                        CampusLocationTransferHelper.isDuplicateLocation(fav, normalizedLocation)
                    }
                    if (!isNearDuplicate) {
                        builder.addLocations(normalizedLocation)
                    }
                }
            }
            builder.build()
        }
        normalizedLocation
    }

    suspend fun batchResolveScheduleRooms(
        context: Context,
        isAutoFavorite: Boolean = true,
        onProgress: (Int, Int, String) -> Unit = { _, _, _ -> }
    ): BatchResolveResult = withContext(Dispatchers.IO) {
        val datastore = context.chaoxingDataStore.data.first()
        val uniqueRooms = linkedMapOf<String, String>()
        datastore.classSchedule.lessonsList.forEach { lesson ->
            val rawRoom = lesson.location.trim()
            val key = normalizeRoomName(rawRoom)
            if (key.isNotEmpty() && !uniqueRooms.containsKey(key)) {
                uniqueRooms[key] = rawRoom
            }
        }

        val roomList = uniqueRooms.values.toList()
        val total = roomList.size
        var resolvedCount = 0
        var alreadyKnownCount = 0
        val failedRooms = mutableListOf<String>()

        roomList.forEachIndexed { index, room ->
            withContext(Dispatchers.Main) {
                onProgress(index, total, room)
            }
            val latestStore = context.chaoxingDataStore.data.first()
            val cached = findCachedLocationForRoom(latestStore, room)
            if (cached != null) {
                alreadyKnownCount++
                saveRoomLocationAndSync(
                    context = context,
                    roomName = room,
                    location = cached,
                    isAutoFavorite = isAutoFavorite,
                    isUpdatePreferred = false
                )
            } else {
                val found = runCatching {
                    searchRoomLocationOnline(context, latestStore, room)
                }.getOrElse { throwable ->
                    if (throwable is CancellationException) throw throwable
                    null
                }
                if (found != null) {
                    saveRoomLocationAndSync(
                        context = context,
                        roomName = room,
                        location = found,
                        isAutoFavorite = isAutoFavorite,
                        isUpdatePreferred = false
                    )
                    resolvedCount++
                } else {
                    failedRooms.add(room)
                }
                if (index < total - 1) {
                    delay(BATCH_RESOLVE_DELAY_MS)
                }
            }
        }
        withContext(Dispatchers.Main) {
            onProgress(total, total, "")
        }

        BatchResolveResult(
            totalRooms = total,
            resolvedCount = resolvedCount,
            alreadyKnownCount = alreadyKnownCount,
            failedRooms = failedRooms
        )
    }

    private suspend fun findMatchingLesson(
        context: Context,
        datastore: ChaoxingSignFakerDataStore,
        classId: Int?,
        courseId: Long?,
        courseName: String?
    ): ChaoxingLesson? {
        val currentLessons = runCatching {
            ChaoxingLessonHelper.getCurrentLessons(context)
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            emptyList()
        }

        val fromCurrent = pickMatchingLesson(currentLessons, classId, courseId, courseName)
        if (fromCurrent != null) return fromCurrent

        if (classId == null && courseId == null && courseName.isNullOrBlank()) {
            return currentLessons.firstOrNull { it.location.isNotBlank() }
        }

        return pickMatchingLesson(datastore.classSchedule.lessonsList, classId, courseId, courseName)
    }

    private fun pickMatchingLesson(
        lessons: List<ChaoxingLesson>,
        classId: Int?,
        courseId: Long?,
        courseName: String?
    ): ChaoxingLesson? {
        if (lessons.isEmpty()) return null
        if (classId != null && classId > 0) {
            lessons.firstOrNull { it.classId == classId && it.location.isNotBlank() }
                ?.let { return it }
        }
        if (courseId != null && courseId > 0L) {
            lessons.firstOrNull { it.courseId == courseId && it.location.isNotBlank() }
                ?.let { return it }
        }
        val normalizedQueryName = courseName?.let { normalizeRoomName(it) }.orEmpty()
        if (normalizedQueryName.isNotEmpty()) {
            lessons.firstOrNull { lesson ->
                val normalizedLessonName = normalizeRoomName(lesson.courseName)
                lesson.location.isNotBlank() &&
                    normalizedLessonName.isNotEmpty() &&
                    (normalizedLessonName == normalizedQueryName ||
                        normalizedLessonName.contains(normalizedQueryName) ||
                        normalizedQueryName.contains(normalizedLessonName))
            }?.let { return it }
        }
        return null
    }

    private suspend fun searchRoomLocationOnline(
        context: Context,
        datastore: ChaoxingSignFakerDataStore,
        room: String
    ): ChaoxingLocation? {
        val biasAnchor = datastore.takeIf { it.hasPreferredLocation() }?.preferredLocation
            ?.takeIf { CampusLocationTransferHelper.isValidCoordinates(it.latitude, it.longitude) }
            ?: datastore.locationsList.firstOrNull {
                CampusLocationTransferHelper.isValidCoordinates(it.latitude, it.longitude)
            }

        val outcome = runCatching {
            ChaoxingPlaceSearchHelper.search(
                context = context,
                rawQuery = room,
                favorites = datastore.locationsList,
                nearLat = biasAnchor?.latitude,
                nearLng = biasAnchor?.longitude
            )
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            return null
        }

        val best = outcome.items.firstOrNull {
            CampusLocationTransferHelper.isValidCoordinates(it.latitude, it.longitude)
        } ?: return null

        return ChaoxingLocation.newBuilder()
            .setLabel(room)
            .setAddress(best.address.ifBlank { best.name.ifBlank { room } })
            .setLatitude(best.latitude)
            .setLongitude(best.longitude)
            .build()
    }
}
