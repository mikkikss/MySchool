package ru.mikkikss.myschool.data

import android.util.Base64
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Response
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "DiaryRepository"

class AuthExpiredException : Exception("Сессия истекла, войдите повторно")

class DiaryRepository(
    val store: LocalStore,
) {
    private val gson = Gson()
    val weekCache = ConcurrentHashMap<String, List<ScheduleEvent>>()
    val quarterRankingCache = ConcurrentHashMap<String, List<RankMember>>()
    val markDetailsCache = ConcurrentHashMap<Long, MarkDetails>()
    val lessonDetailsCache = ConcurrentHashMap<Long, LessonDetails>()

    fun clearMemoryCaches() {
        weekCache.clear()
        quarterRankingCache.clear()
        markDetailsCache.clear()
        lessonDetailsCache.clear()
    }

    suspend fun exchangeAuthCode(region: Region, code: String, state: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = ApiClientFactory.regional(region).exchangeEsiaCode(code, state)
                if (resp.token.isBlank()) error("Сервер вернул пустой токен")
                resp.token
            }
        }

    fun parseJwtToken(token: String): Pair<Region?, Long?>? {
        val parts = token.trim().split(".")
        if (parts.size < 2) return null
        return runCatching {
            val decoded = String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
            val obj = gson.fromJson(decoded, JsonObject::class.java) ?: return null
            val iss = obj.get("iss")?.asString ?: ""
            val exp = obj.get("exp")?.asLong
            Region.matchByIssuer(iss) to exp
        }.getOrNull()
    }

    suspend fun syncAll(session: AuthSession): Result<AppSnapshot> = withContext(Dispatchers.IO) {
        if (session.isDemo) {
            val demo = DemoData.buildSnapshot(session.region)
            val monKey = DateUtils.formatIso(DateUtils.mondayOf(DateUtils.today()))
            weekCache[monKey] = demo.weekEvents
            quarterRankingCache[DateUtils.formatIso(DateUtils.today())] = demo.classRanking
            return@withContext Result.success(demo)
        }

        val region = session.region
        val api = ApiClientFactory.regional(region)
        val legacy = ApiClientFactory.legacy(region)

        try {
            // Optional legacy token activation for Moscow / Moscow Oblast
            if (region.supportsLegacyProfilesId) {
                runCatching { legacy.activateLegacyToken(session.token) }
            }

            val profile = try {
                api.getProfile(session.token)
            } catch (e: HttpException) {
                if (e.code() == 401 || e.code() == 403) throw AuthExpiredException()
                throw e
            }

            val child = profile.children.getOrNull(session.childIndex)
                ?: profile.children.firstOrNull()
                ?: error("Профиль ученика не найден")

            val today = DateUtils.today()
            val todayStr = DateUtils.formatIso(today)
            val monday = DateUtils.mondayOf(today)
            val sunday = monday.plusDays(6)

            val snapshot = coroutineScope {
                val eventsJob = async {
                    fetchWeekEventsWithControlWorks(
                        api = api,
                        token = session.token,
                        studentId = child.studentId,
                        personId = child.contingentGuid,
                        beginDate = DateUtils.formatIso(monday),
                        endDate = DateUtils.formatIso(sunday),
                    )
                }

                val nextMonday = monday.plusWeeks(1)
                val nextSunday = nextMonday.plusDays(6)
                val upcomingEventsJob = async {
                    fetchWeekEventsWithControlWorks(
                        api = api,
                        token = session.token,
                        studentId = child.studentId,
                        personId = child.contingentGuid,
                        beginDate = DateUtils.formatIso(nextMonday),
                        endDate = DateUtils.formatIso(nextSunday),
                    )
                }

                val marksDateJob = async {
                    runCatching {
                        api.getMarksByDate(
                            token = session.token,
                            studentId = child.studentId,
                            fromDate = DateUtils.formatIso(today.minusWeeks(6)),
                            toDate = DateUtils.formatIso(today.plusDays(7)),
                        ).payload
                    }.onFailure { Log.w(TAG, "marksDate failed: ${it.message}") }.getOrNull()
                }

                val subjectMarksJob = async {
                    runCatching {
                        api.getSubjectMarks(
                            token = session.token,
                            studentId = child.studentId,
                        ).payload
                    }.onFailure { Log.w(TAG, "subjectMarks failed: ${it.message}") }.getOrNull()
                }

                val homeworksJob = async {
                    runCatching {
                        api.getHomeworks(
                            token = session.token,
                            studentId = child.studentId,
                            fromDate = todayStr,
                            toDate = DateUtils.formatIso(today.plusWeeks(1)),
                        ).payload
                    }.onFailure { Log.w(TAG, "homeworks failed: ${it.message}") }.getOrNull()
                }

                val classRankJob = async {
                    fetchClassRankingWithFallback(api, session.token, child.contingentGuid, today)
                }

                val subjectRankJob = async {
                    fetchSubjectRankingWithFallback(api, session.token, child.contingentGuid, today)
                }

                val schoolInfoJob = async {
                    val schoolId = child.school?.id ?: 0L
                    if (schoolId <= 0L) null
                    else runCatching {
                        api.getSchoolInfo(session.token, schoolId, child.studentId, child.classUnitId)
                    }.getOrNull()
                }

                val avatarsJob = async {
                    runCatching {
                        api.getAvatars(session.token, child.contingentGuid)
                    }.getOrNull()
                }

                val classmatesJob = async {
                    runCatching {
                        legacy.getClassmates(session.token, child.studentId, child.classUnitId)
                    }.getOrDefault(emptyList())
                }

                val rankHistoryJob = async {
                    runCatching {
                        api.getRankHistory(
                            token = session.token,
                            personId = child.contingentGuid,
                            beginDate = DateUtils.formatIso(today.minusDays(30)),
                            endDate = todayStr,
                        ).filter { it.rankPlace > 0 && it.date.isNotBlank() }
                            .sortedBy { it.date }
                    }.onFailure { Log.d(TAG, "rankHistory skipped: ${it.message}") }.getOrDefault(emptyList())
                }

                val notificationsJob = async {
                    runCatching {
                        parseNotifications(api.getNotifications(session.token, child.studentId))
                    }.onFailure { Log.d(TAG, "notifications skipped: ${it.message}") }.getOrDefault(emptyList())
                }

                val visitsJob = async {
                    runCatching {
                        parseVisits(
                            api.getVisits(
                                token = session.token,
                                studentId = child.studentId,
                                contractId = child.contractId,
                                fromDate = DateUtils.formatIso(today.minusDays(14)),
                                toDate = todayStr,
                            )
                        )
                    }.onFailure { Log.d(TAG, "visits skipped: ${it.message}") }.getOrDefault(emptyList())
                }

                val attendanceJob = async {
                    runCatching {
                        parseAttendance(
                            api.getAttendance(
                                token = session.token,
                                studentId = child.studentId,
                                fromDate = DateUtils.formatIso(today.minusDays(30)),
                                toDate = todayStr,
                            )
                        )
                    }.onFailure { Log.d(TAG, "attendance skipped: ${it.message}") }.getOrDefault(emptyList())
                }

                val buffetJob = async {
                    runCatching {
                        parseBuffetMenu(api.getBuffetMenu(session.token, todayStr))
                    }.onFailure { Log.d(TAG, "buffet skipped: ${it.message}") }.getOrDefault(emptyList())
                }

                val periodsSchedJob = async {
                    runCatching {
                        val acadStartYear = if (today.monthValue >= 9) today.year else today.year - 1
                        parseHolidayDates(
                            api.getPeriodsSchedules(
                                token = session.token,
                                studentId = child.studentId,
                                fromDate = "$acadStartYear-09-01",
                                toDate = "${acadStartYear + 1}-08-31",
                            )
                        )
                    }.onFailure { Log.d(TAG, "periodsSchedules skipped: ${it.message}") }.getOrDefault(emptyMap())
                }

                val prevSnap = store.loadSnapshot(region.id)
                val weekEvents = eventsJob.await()
                    ?: weekCache[DateUtils.formatIso(monday)]
                    ?: prevSnap?.weekEvents.orEmpty()
                val nextMonKey = DateUtils.formatIso(nextMonday)
                val upcomingEvents = upcomingEventsJob.await()
                    ?: weekCache[nextMonKey]
                    ?: prevSnap?.upcomingEvents.orEmpty()
                val classRank = classRankJob.await().ifEmpty { prevSnap?.classRanking.orEmpty() }
                val subjectRank = subjectRankJob.await().ifEmpty { prevSnap?.subjectRanking.orEmpty() }
                val marksByDateList = marksDateJob.await() ?: prevSnap?.marksByDate.orEmpty()
                val subjectMarksList = subjectMarksJob.await() ?: prevSnap?.subjectMarks.orEmpty()
                val homeworksList = homeworksJob.await() ?: prevSnap?.homeworks.orEmpty()
                val mergedHolidays = buildMap {
                    putAll(inferHolidaysFromPeriods(subjectMarksList, today))
                    putAll(periodsSchedJob.await())
                }
                if (weekEvents.isNotEmpty() || !weekCache.containsKey(DateUtils.formatIso(monday))) {
                    weekCache[DateUtils.formatIso(monday)] = weekEvents
                }
                if (upcomingEvents.isNotEmpty() || !weekCache.containsKey(nextMonKey)) {
                    weekCache[nextMonKey] = upcomingEvents
                }
                if (classRank.isNotEmpty()) {
                    quarterRankingCache[todayStr] = classRank
                }

                AppSnapshot(
                    regionId = region.id,
                    syncedAtMs = System.currentTimeMillis(),
                    profile = profile,
                    weekEvents = weekEvents,
                    marksByDate = marksByDateList,
                    subjectMarks = subjectMarksList,
                    homeworks = homeworksList,
                    classRanking = classRank,
                    subjectRanking = subjectRank,
                    rankHistory = rankHistoryJob.await().ifEmpty { prevSnap?.rankHistory.orEmpty() },
                    notifications = notificationsJob.await().ifEmpty { prevSnap?.notifications.orEmpty() },
                    visits = visitsJob.await().ifEmpty { prevSnap?.visits.orEmpty() },
                    attendance = attendanceJob.await().ifEmpty { prevSnap?.attendance.orEmpty() },
                    buffetMenu = buffetJob.await(),
                    holidayDates = mergedHolidays,
                    schoolDetails = schoolInfoJob.await() ?: prevSnap?.schoolDetails,
                    classmates = classmatesJob.await().ifEmpty { prevSnap?.classmates.orEmpty() },
                    avatars = avatarsJob.await() ?: prevSnap?.avatars.orEmpty(),
                    upcomingEvents = upcomingEvents,
                )
            }

            store.saveSnapshot(snapshot)
            Result.success(snapshot)
        } catch (e: AuthExpiredException) {
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "syncAll error", e)
            Result.failure(e)
        }
    }

    suspend fun loadWeekEvents(
        session: AuthSession,
        studentId: Long,
        personId: String,
        monday: LocalDate,
        forceRefresh: Boolean = false,
    ): Result<List<ScheduleEvent>> = withContext(Dispatchers.IO) {
        val key = DateUtils.formatIso(monday)
        if (!forceRefresh) {
            weekCache[key]?.let { return@withContext Result.success(it) }
        }
        if (session.isDemo) {
            return@withContext Result.success(DemoData.buildSnapshot(session.region).weekEvents)
        }
        runCatching {
            val events = fetchWeekEventsWithControlWorks(
                api = ApiClientFactory.regional(session.region),
                token = session.token,
                studentId = studentId,
                personId = personId,
                beginDate = key,
                endDate = DateUtils.formatIso(monday.plusDays(6)),
            ) ?: error("Не удалось загрузить расписание")
            weekCache[key] = events
            events
        }
    }

    suspend fun loadLessonDetails(session: AuthSession, lessonId: Long, studentId: Long): Result<LessonDetails> =
        withContext(Dispatchers.IO) {
            lessonDetailsCache[lessonId]?.let { return@withContext Result.success(it) }
            if (session.isDemo) return@withContext Result.success(DemoData.demoLessonDetails(lessonId))
            runCatching {
                val res = ApiClientFactory.regional(session.region).getLessonDetails(session.token, lessonId, studentId)
                lessonDetailsCache[lessonId] = res
                res
            }
        }

    suspend fun uploadAvatar(
        session: AuthSession,
        personId: String,
        existingAvatars: List<AvatarItem>,
        imageBytes: ByteArray,
    ): Result<List<AvatarItem>> = withContext(Dispatchers.IO) {
        if (session.isDemo) return@withContext Result.success(existingAvatars)
        runCatching {
            val api = ApiClientFactory.regional(session.region)
            // Remove existing server avatars first (matches official mobile client behavior)
            for (old in existingAvatars) {
                val oldId = old.id?.trim()
                if (!oldId.isNullOrBlank() && oldId != "0") {
                    runCatching { api.deleteAvatar(session.token, personId, oldId) }
                }
            }
            val fileBody = imageBytes.toRequestBody("image/jpeg".toMediaType())
            val part = MultipartBody.Part.createFormData("file", "avatar.jpg", fileBody)
            val isDefaultBody = "true".toRequestBody("text/plain".toMediaType())
            val resp = api.uploadAvatar(
                token = session.token,
                personId = personId,
                file = part,
                isDefault = isDefaultBody,
            )
            if (!resp.isSuccessful) {
                error("HTTP ${resp.code()}")
            }
            runCatching { api.getAvatars(session.token, personId) }.getOrDefault(emptyList())
        }
    }

    suspend fun deleteAllAvatars(
        session: AuthSession,
        personId: String,
        existingAvatars: List<AvatarItem>,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (session.isDemo) return@withContext Result.success(Unit)
        runCatching {
            val api = ApiClientFactory.regional(session.region)
            val serverList = if (existingAvatars.any { !it.id.isNullOrBlank() && it.id != "0" }) {
                existingAvatars
            } else {
                runCatching { api.getAvatars(session.token, personId) }.getOrDefault(emptyList())
            }
            for (av in serverList) {
                val avId = av.id?.trim()
                if (!avId.isNullOrBlank() && avId != "0") {
                    runCatching { api.deleteAvatar(session.token, personId, avId) }
                }
            }
            Unit
        }
    }

    internal data class PlannedTestLesson(
        val lessonId: Long,
        val dateIso: String,
        val subjectId: Long,
        val subjectName: String,
        val label: String,
    )

    private suspend fun fetchWeekEventsWithControlWorks(
        api: RegionalPortalApi,
        token: String,
        studentId: Long,
        personId: String,
        beginDate: String,
        endDate: String,
    ): List<ScheduleEvent>? = coroutineScope {
        val eventsJob = async {
            val expandVariants = listOf(
                "homework,marks,absence_reason_id,nonattendance_reason_id",
                "homework,marks",
                null,
            )
            var loaded: List<ScheduleEvent>? = null
            for (exp in expandVariants) {
                val res = runCatching {
                    api.getEvents(
                        token = token,
                        personId = personId,
                        beginDate = beginDate,
                        endDate = endDate,
                        expand = exp,
                    ).response
                }.onFailure { Log.w(TAG, "events(expand=$exp) failed: ${it.message}") }.getOrNull()
                if (res != null) {
                    loaded = res
                    break
                }
            }
            loaded
        }

        val testLessonsJob = async {
            if (studentId <= 0L) emptyList()
            else runCatching {
                val raw = runCatching {
                    api.getTestLessons(
                        token = token,
                        studentId = studentId,
                        fromDate = beginDate,
                        toDate = endDate,
                        personId = personId,
                        subsystem = "familyweb",
                    )
                }.getOrNull() ?: runCatching {
                    api.getTestLessons(
                        token = token,
                        studentId = studentId,
                        fromDate = beginDate,
                        toDate = endDate,
                        personId = personId,
                        subsystem = "familymp",
                    )
                }.getOrNull()
                parsePlannedTestLessons(raw)
            }.onFailure { Log.d(TAG, "testLessons skipped: ${it.message}") }.getOrDefault(emptyList())
        }

        val events = eventsJob.await() ?: return@coroutineScope null
        val planned = testLessonsJob.await()
        mergePlannedTestLessons(events, planned)
    }

    internal fun parsePlannedTestLessons(raw: JsonElement?): List<PlannedTestLesson> {
        if (raw == null || raw.isJsonNull) return emptyList()
        val items = mutableListOf<JsonObject>()
        fun collectObjects(el: JsonElement?) {
            if (el == null || el.isJsonNull) return
            when {
                el.isJsonArray -> el.asJsonArray.forEach { collectObjects(it) }
                el.isJsonObject -> {
                    val o = el.asJsonObject
                    var foundNestedList = false
                    for (k in listOf("payload", "data", "items", "response", "lessons", "test_lessons", "days")) {
                        val child = o.get(k)
                        if (child != null && (child.isJsonArray || child.isJsonObject)) {
                            foundNestedList = true
                            collectObjects(child)
                        }
                    }
                    if (!foundNestedList) items += o
                }
            }
        }
        collectObjects(raw)

        val out = mutableListOf<PlannedTestLesson>()
        for (o in items) {
            val subjectObj = o.objVal("subject")
            val lessonId = o.longVal("schedule_item_id")
                ?: o.longVal("lesson_id")
                ?: o.longVal("event_id")
                ?: o.longVal("id")
                ?: 0L
            val dateIso = (o.strVal("date") ?: o.strVal("lesson_date") ?: o.strVal("start_at") ?: o.strVal("begin_date"))
                ?.take(10)
                ?.takeIf { DateUtils.parseIsoDate(it) != null }
                .orEmpty()
            val subjectId = o.longVal("subject_id")
                ?: subjectObj?.longVal("id")
                ?: 0L
            val subjectName = o.strVal("subject_name")
                ?: subjectObj?.strVal("name")
                ?: ""

            val explicitLabels = ScheduleEvent.extractControlWorkLabels(
                courseLessonType = o.get("course_lesson_type"),
                lessonForm = o.get("lesson_form"),
                lessonTypeNsi = o.get("lesson_type_nsi"),
                control = o.get("control"),
                controlFormName = o.strVal("control_form_name") ?: o.strVal("form_name") ?: o.strVal("type_name") ?: o.strVal("name") ?: o.strVal("title"),
            )
            val label = explicitLabels.firstOrNull() ?: "Контрольная работа"
            if (lessonId > 0L || (dateIso.isNotBlank() && (subjectId > 0L || subjectName.isNotBlank()))) {
                out += PlannedTestLesson(lessonId, dateIso, subjectId, subjectName, label)
            }
        }
        return out
    }

    private fun mergePlannedTestLessons(
        events: List<ScheduleEvent>,
        planned: List<PlannedTestLesson>,
    ): List<ScheduleEvent> {
        if (events.isEmpty() || planned.isEmpty()) return events
        return events.map { ev ->
            val evDate = ev.startAt.take(10)
            val matched = planned.filter { p ->
                (p.lessonId > 0L && p.lessonId == ev.id) ||
                    (p.dateIso.isNotBlank() && p.dateIso == evDate && (
                        (p.subjectId > 0L && p.subjectId == ev.subjectId) ||
                            (p.subjectName.isNotBlank() && !ev.subjectName.isNullOrBlank() &&
                                PhotoScheduleParser.subjectsMatch(p.subjectName, ev.subjectName))
                        ))
            }
            if (matched.isEmpty()) ev
            else {
                val combined = (ev.extraControlLabels.orEmpty() + matched.map { it.label }).distinct()
                ev.copy(extraControlLabels = combined)
            }
        }
    }

    private fun JsonObject.objVal(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.strVal(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }

    private fun JsonObject.longVal(key: String): Long? =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive }?.asLong }.getOrNull()

    suspend fun loadMarkDetails(
        session: AuthSession,
        markId: Long,
        studentId: Long,
        forceRefresh: Boolean = false,
    ): Result<MarkDetails> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                markDetailsCache[markId]?.let { return@withContext Result.success(it) }
            }
            if (session.isDemo) {
                return@withContext Result.success(DemoData.demoMarkDetails(markId))
            }
            runCatching {
                val res = ApiClientFactory.regional(session.region).getMarkDetails(session.token, markId, studentId)
                markDetailsCache[markId] = res
                res
            }
        }

    suspend fun toggleHomeworkDone(session: AuthSession, homeworkEntryStudentId: Long, isDone: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (session.isDemo) return@withContext Result.success(Unit)
            runCatching {
                val api = ApiClientFactory.regional(session.region)
                val resp = if (isDone) api.markHomeworkDone(session.token, homeworkEntryStudentId)
                else api.markHomeworkUndone(session.token, homeworkEntryStudentId)
                if (!resp.isSuccessful) error("HTTP ${resp.code()}")
                Unit
            }
        }

    private suspend fun fetchClassRankingWithFallback(
        api: RegionalPortalApi,
        token: String,
        personId: String,
        baseDate: LocalDate,
    ): List<RankMember> {
        val offsets = listOf(0L, 1L, 2L, 3L, 5L, 7L)
        for (offset in offsets) {
            val dStr = DateUtils.formatIso(baseDate.minusDays(offset))
            val list = runCatching {
                api.getClassRanking(token = token, personId = personId, date = dStr)
            }.onFailure {
                Log.d(TAG, "classRank($dStr) skipped: ${it.message}")
            }.getOrNull()
            if (!list.isNullOrEmpty()) return list
        }
        return emptyList()
    }

    private suspend fun fetchSubjectRankingWithFallback(
        api: RegionalPortalApi,
        token: String,
        personId: String,
        baseDate: LocalDate,
    ): List<SubjectRankItem> {
        val offsets = listOf(0L, 1L, 2L, 3L)
        for (offset in offsets) {
            val dStr = DateUtils.formatIso(baseDate.minusDays(offset))
            val list = runCatching {
                api.getSubjectRankings(token = token, personId = personId, date = dStr)
            }.onFailure {
                Log.d(TAG, "subjectRank($dStr) skipped: ${it.message}")
            }.getOrNull()
            if (!list.isNullOrEmpty()) return list
        }
        return emptyList()
    }

    suspend fun loadClassRankingForDate(
        session: AuthSession,
        personId: String,
        dateIso: String,
    ): Result<List<RankMember>> = withContext(Dispatchers.IO) {
        quarterRankingCache[dateIso]?.let { return@withContext Result.success(it) }
        if (session.isDemo) {
            val list = DemoData.buildSnapshot(session.region).classRanking
            quarterRankingCache[dateIso] = list
            return@withContext Result.success(list)
        }
        runCatching {
            val targetDate = DateUtils.parseIsoDate(dateIso) ?: DateUtils.today()
            val list = fetchClassRankingWithFallback(
                api = ApiClientFactory.regional(session.region),
                token = session.token,
                personId = personId,
                baseDate = targetDate,
            )
            if (list.isNotEmpty()) {
                quarterRankingCache[dateIso] = list
            }
            list
        }
    }

    suspend fun loadRankingForSubject(
        session: AuthSession,
        personId: String,
        classUnitId: Long,
        subjectId: Long,
    ): Result<List<RankMember>> = withContext(Dispatchers.IO) {
        if (session.isDemo) {
            return@withContext Result.success(DemoData.buildSnapshot(session.region).classRanking)
        }
        runCatching {
            val api = ApiClientFactory.regional(session.region)
            val today = DateUtils.today()
            for (offset in listOf(0L, 1L, 2L, 3L)) {
                val dStr = DateUtils.formatIso(today.minusDays(offset))
                val res = runCatching {
                    api.getRankingForSubject(
                        token = session.token,
                        personId = personId,
                        classUnitId = classUnitId,
                        date = dStr,
                        subjectId = subjectId,
                    )
                }.getOrNull()
                if (!res.isNullOrEmpty()) return@runCatching res
            }
            emptyList()
        }
    }

    suspend fun resolveMaterialLaunchUrl(
        session: AuthSession,
        homeworkEntryId: Long,
        materialUuid: String?,
        directUrls: List<Pair<String?, String>>,
    ): Result<String> = withContext(Dispatchers.IO) {
        val fallbackDirect = directUrls.firstOrNull { it.first == "file_link" }?.second
            ?: directUrls.firstOrNull()?.second

        if (session.isDemo || materialUuid.isNullOrBlank() || homeworkEntryId <= 0L) {
            return@withContext if (!fallbackDirect.isNullOrBlank()) Result.success(fallbackDirect)
            else Result.failure(Exception("Ссылка на материал недоступна"))
        }

        // Primary endpoint: api/ej/partners/v1/homeworks/launch
        val primaryUrl = runCatching {
            val resp = ApiClientFactory.regional(session.region)
                .launchMaterial(session.token, homeworkEntryId, materialUuid)
            extractUrlFromResponse(resp)
        }.getOrNull()
        if (!primaryUrl.isNullOrBlank()) return@withContext Result.success(primaryUrl)

        // Fallback endpoint: ej/family/homework/launch
        val fallbackUrl = runCatching {
            val resp = ApiClientFactory.legacy(session.region)
                .launchMaterialFallback(session.token, homeworkEntryId, materialUuid)
            extractUrlFromResponse(resp)
        }.getOrNull()
        if (!fallbackUrl.isNullOrBlank()) return@withContext Result.success(fallbackUrl)

        if (!fallbackDirect.isNullOrBlank()) {
            Result.success(fallbackDirect)
        } else {
            Result.failure(Exception("Не удалось получить ссылку для запуска материала"))
        }
    }

    private fun extractUrlFromResponse(resp: Response<String>): String? {
        val body = (if (resp.isSuccessful) resp.body() else resp.errorBody()?.string())?.trim().orEmpty()
        if (body.startsWith("http://") || body.startsWith("https://")) return body
        if ((body.startsWith("\"http://") || body.startsWith("\"https://")) && body.endsWith("\"")) {
            return body.removeSurrounding("\"").replace("\\/", "/")
        }
        if (body.startsWith("{")) {
            runCatching {
                val obj = gson.fromJson(body, JsonObject::class.java)
                for (key in listOf("url", "launch_url", "link", "redirect_url", "href")) {
                    val v = obj?.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                    if (!v.isNullOrBlank() && (v.startsWith("http://") || v.startsWith("https://"))) {
                        return v
                    }
                }
            }
        }
        val loc = resp.headers()["Location"]?.trim()
        if (!loc.isNullOrBlank() && (loc.startsWith("http://") || loc.startsWith("https://"))) return loc
        val finalUrl = resp.raw().request.url.toString()
        if ((finalUrl.startsWith("http://") || finalUrl.startsWith("https://")) &&
            !finalUrl.contains("homeworks/launch") && !finalUrl.contains("homework/launch")
        ) {
            return finalUrl
        }
        return null
    }

    private fun extractArray(root: JsonElement?, vararg keys: String): JsonArray? {
        if (root == null || root.isJsonNull) return null
        if (root.isJsonArray) return root.asJsonArray
        if (root.isJsonObject) {
            val obj = root.asJsonObject
            for (k in keys) {
                val el = obj.get(k)
                if (el != null && el.isJsonArray) return el.asJsonArray
            }
            for ((_, el) in obj.entrySet()) {
                if (el.isJsonArray) return el.asJsonArray
            }
        }
        return null
    }

    private fun JsonObject.str(vararg keys: String): String {
        for (k in keys) {
            val el = get(k)
            if (el != null && el.isJsonPrimitive) {
                val v = el.asString.trim()
                if (v.isNotBlank()) return v
            }
        }
        return ""
    }

    private fun parseNotifications(root: JsonElement?): List<ServerNotification> {
        val arr = extractArray(root, "items", "payload", "notifications", "response") ?: return emptyList()
        return arr.mapIndexedNotNull { idx, el ->
            if (!el.isJsonObject) return@mapIndexedNotNull null
            val o = el.asJsonObject
            val eventType = o.str("event_type", "type")
            val subj = o.str("subject_name", "subject")
            val newMark = o.str("new_mark_value", "mark_value").takeIf { it.isNotBlank() }
            val oldMark = o.str("old_mark_value").takeIf { it.isNotBlank() }
            val dt = o.str("datetime", "created_at", "date")
            val hwDesc = o.str("new_hw_description", "homework_description", "description", "text", "message")
            val lessonDate = o.str("lesson_date", "new_date_assigned_on")

            val (title, subtitle) = when (eventType.lowercase()) {
                "create_mark" -> {
                    val t = if (subj.isNotBlank()) "Новая оценка • $subj" else "Новая оценка"
                    val sub = buildString {
                        if (newMark != null) append("Поставили $newMark")
                        val form = o.str("control_form_name")
                        if (form.isNotBlank()) append(if (isNotEmpty()) " ($form)" else form)
                        val comment = o.str("new_mark_comment", "comment")
                        if (comment.isNotBlank()) append(if (isNotEmpty()) " — $comment" else comment)
                    }
                    t to sub
                }
                "update_mark" -> {
                    val t = if (subj.isNotBlank()) "Изменена оценка • $subj" else "Изменена оценка"
                    val sub = when {
                        oldMark != null && newMark != null -> "Было $oldMark → стало $newMark"
                        newMark != null -> "Новое значение: $newMark"
                        else -> hwDesc
                    }
                    t to sub
                }
                "delete_mark" -> {
                    val t = if (subj.isNotBlank()) "Удалена оценка • $subj" else "Удалена оценка"
                    val sub = if (oldMark != null) "Убрали оценку $oldMark" else hwDesc
                    t to sub
                }
                "create_homework", "update_homework" -> {
                    val prefix = if (eventType.lowercase() == "create_homework") "Новое ДЗ" else "Обновлено ДЗ"
                    val t = if (subj.isNotBlank()) "$prefix • $subj" else prefix
                    t to hwDesc.ifBlank { if (lessonDate.isNotBlank()) "На $lessonDate" else "" }
                }
                else -> {
                    val t = o.str("title").ifBlank {
                        if (subj.isNotBlank()) subj else eventType.ifBlank { "Событие" }
                    }
                    t to hwDesc
                }
            }
            if (title.isBlank() && subtitle.isBlank()) return@mapIndexedNotNull null
            ServerNotification(
                id = o.str("id").ifBlank { "${dt}_${eventType}_$idx" },
                eventType = eventType,
                subjectName = subj,
                title = title,
                subtitle = subtitle,
                datetime = dt,
                markValue = newMark,
                oldMarkValue = oldMark,
            )
        }.take(60)
    }

    private fun parseVisits(root: JsonElement?): List<SchoolVisitDay> {
        val arr = extractArray(root, "payload", "visits", "items", "response") ?: return emptyList()
        val out = mutableListOf<SchoolVisitDay>()
        for (el in arr) {
            if (!el.isJsonObject) continue
            val dayObj = el.asJsonObject
            val date = dayObj.str("date")
            val nested = dayObj.get("visits")?.takeIf { it.isJsonArray }?.asJsonArray
            if (nested != null && nested.size() > 0) {
                for (vEl in nested) {
                    if (!vEl.isJsonObject) continue
                    val vo = vEl.asJsonObject
                    val inT = vo.str("in", "in_time", "enter_time", "time_in")
                    val outT = vo.str("out", "out_time", "exit_time", "time_out")
                    val dur = vo.str("duration")
                    if (inT.isNotBlank() || outT.isNotBlank()) {
                        out += SchoolVisitDay(date = date, inTime = inT, outTime = outT, duration = dur)
                    }
                }
            } else {
                val inT = dayObj.str("in", "in_time", "enter_time")
                val outT = dayObj.str("out", "out_time", "exit_time")
                val dur = dayObj.str("duration")
                if (date.isNotBlank() && (inT.isNotBlank() || outT.isNotBlank())) {
                    out += SchoolVisitDay(date = date, inTime = inT, outTime = outT, duration = dur)
                }
            }
        }
        return out.sortedByDescending { it.date }.take(30)
    }

    private fun parseAttendance(root: JsonElement?): List<AttendanceRecord> {
        val arr = extractArray(root, "attendance", "payload", "items", "notifications", "response") ?: return emptyList()
        return arr.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val o = el.asJsonObject
            val date = o.str("date", "from_date", "start_date")
            val reason = o.str("reason", "reason_name", "status", "type")
            val desc = o.str("description", "comment")
            if (date.isBlank() && reason.isBlank() && desc.isBlank()) return@mapNotNull null
            AttendanceRecord(date = date, reason = reason.ifBlank { "Отсутствие" }, description = desc)
        }.sortedByDescending { it.date }.take(40)
    }

    private fun parseBuffetMenu(root: JsonElement?): List<BuffetItem> {
        val arr = extractArray(root, "menu", "items", "payload", "dishes", "response") ?: return emptyList()
        val out = mutableListOf<BuffetItem>()
        for (el in arr) {
            if (!el.isJsonObject) continue
            val o = el.asJsonObject
            val nested = o.get("items")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: o.get("dishes")?.takeIf { it.isJsonArray }?.asJsonArray
            val cat = o.str("title", "name", "category")
            if (nested != null) {
                for (sub in nested) {
                    if (!sub.isJsonObject) continue
                    val so = sub.asJsonObject
                    val n = so.str("name", "title")
                    if (n.isNotBlank()) {
                        out += BuffetItem(
                            name = n,
                            category = cat,
                            price = so.str("price", "cost"),
                            weight = so.str("weight", "portion"),
                        )
                    }
                }
            } else {
                val n = o.str("name", "title")
                if (n.isNotBlank()) {
                    out += BuffetItem(
                        name = n,
                        category = o.str("category", "group"),
                        price = o.str("price", "cost"),
                        weight = o.str("weight", "portion"),
                    )
                }
            }
        }
        return out.take(40)
    }

    internal fun parseHolidayDates(root: JsonElement?): Map<String, String> {
        val arr = extractArray(root, "payload", "items", "periods", "holidays", "response") ?: return emptyMap()
        val out = linkedMapOf<String, String>()
        for (el in arr) {
            if (!el.isJsonObject) continue
            val o = el.asJsonObject
            val type = o.str("type", "day_type", "kind", "status").lowercase(java.util.Locale.ROOT)
            val title = o.str("title", "name", "description")
            val titleLow = title.lowercase(java.util.Locale.ROOT)
            val isNonStudy = type in setOf("holiday", "vacation", "vacations", "weekend", "day_off", "non_working", "holidays") ||
                type.contains("holid") || type.contains("vacat") || type.contains("каникул") || type.contains("праздн") ||
                titleLow.contains("каникул") || titleLow.contains("праздн") || titleLow.contains("выходн")
            if (!isNonStudy) continue
            val label = title.ifBlank { if (type.contains("vacat") || titleLow.contains("каникул")) "Каникулы" else "Праздничный день" }

            val singleDate = DateUtils.parseIsoDate(o.str("date"))
            val startDate = DateUtils.parseIsoDate(o.str("start", "start_iso", "begin_date", "from"))
            val endDate = DateUtils.parseIsoDate(o.str("end", "end_iso", "end_date", "to"))
            if (startDate != null && endDate != null && !endDate.isBefore(startDate)) {
                var d: LocalDate = startDate
                var guard = 0
                while (!d.isAfter(endDate) && guard++ < 95) {
                    out[DateUtils.formatIso(d)] = label
                    d = d.plusDays(1)
                }
            } else if (singleDate != null) {
                out[DateUtils.formatIso(singleDate)] = label
            }
        }
        return out
    }

    internal fun inferHolidaysFromPeriods(subjects: List<SubjectMarks>, today: LocalDate): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val periods = linkedMapOf<String, Pair<LocalDate, LocalDate>>()
        subjects.forEach { s ->
            s.periods?.forEach { p ->
                val title = p.title.trim()
                val st = DateUtils.parseIsoDate(p.startIso)
                val en = DateUtils.parseIsoDate(p.endIso)
                if (title.isNotBlank() && st != null && en != null && !periods.containsKey(title)) {
                    periods[title] = st to en
                }
            }
        }
        val ordered = periods.values.sortedBy { it.first }
        // Every gap between consecutive academic periods is school vacation!
        for (i in 0 until ordered.size - 1) {
            val gapStart = ordered[i].second.plusDays(1)
            val gapEnd = ordered[i + 1].first.minusDays(1)
            val days = java.time.temporal.ChronoUnit.DAYS.between(gapStart, gapEnd) + 1
            if (days in 1..25) {
                var d = gapStart
                while (!d.isAfter(gapEnd)) {
                    out[DateUtils.formatIso(d)] = "Каникулы"
                    d = d.plusDays(1)
                }
            }
        }
        // If current known periods end in late December (before Q3 is published by server),
        // mark winter break (Dec 31 .. Jan 10) automatically
        val lastEnd = ordered.lastOrNull()?.second
        val acadStartYear = if (today.monthValue >= 9) today.year else today.year - 1
        val nextYear = acadStartYear + 1
        if (lastEnd != null && lastEnd.year == acadStartYear && lastEnd.monthValue == 12 && lastEnd.dayOfMonth in 23..31) {
            var d = lastEnd.plusDays(1)
            val winterEnd = LocalDate.of(nextYear, 1, 10)
            while (!d.isAfter(winterEnd)) {
                out[DateUtils.formatIso(d)] = "Зимние каникулы"
                d = d.plusDays(1)
            }
        }
        // Official Russian school holidays during the academic year
        for (day in 1..8) {
            out.putIfAbsent(DateUtils.formatIso(LocalDate.of(nextYear, 1, day)), "Новогодние каникулы")
        }
        out.putIfAbsent(DateUtils.formatIso(LocalDate.of(acadStartYear, 11, 4)), "День народного единства")
        out.putIfAbsent(DateUtils.formatIso(LocalDate.of(nextYear, 2, 23)), "День защитника Отечества")
        out.putIfAbsent(DateUtils.formatIso(LocalDate.of(nextYear, 3, 8)), "Международный женский день")
        out.putIfAbsent(DateUtils.formatIso(LocalDate.of(nextYear, 5, 1)), "Праздник Весны и Труда")
        out.putIfAbsent(DateUtils.formatIso(LocalDate.of(nextYear, 5, 9)), "День Победы")
        return out
    }

    companion object {
        fun extractDirectUrls(rawUrls: List<Any?>?): List<Pair<String?, String>> {
            if (rawUrls.isNullOrEmpty()) return emptyList()
            val out = mutableListOf<Pair<String?, String>>()
            for (item in rawUrls) {
                when (item) {
                    is String -> if (item.startsWith("http://") || item.startsWith("https://")) out += null to item
                    is Map<*, *> -> {
                        val u = (item["url"] ?: item["link"] ?: item["href"] ?: item["file_link"])?.toString()?.trim()
                        val t = item["type"]?.toString()?.trim()
                        if (!u.isNullOrBlank() && (u.startsWith("http://") || u.startsWith("https://"))) out += t to u
                    }
                }
            }
            return out
        }

        fun extractAttachments(rawAttachments: List<Any?>?): List<Pair<String, String>> {
            if (rawAttachments.isNullOrEmpty()) return emptyList()
            val out = mutableListOf<Pair<String, String>>()
            rawAttachments.forEachIndexed { i, item ->
                when (item) {
                    is String -> if (item.startsWith("http://") || item.startsWith("https://")) out += "Файл ${i + 1}" to item
                    is Map<*, *> -> {
                        val u = (item["path"] ?: item["url"] ?: item["link"] ?: item["file_link"])?.toString()?.trim()
                        val n = (item["name"] ?: item["title"] ?: item["file_name"])?.toString()?.trim() ?: "Вложение ${i + 1}"
                        if (!u.isNullOrBlank() && (u.startsWith("http://") || u.startsWith("https://"))) out += n to u
                    }
                }
            }
            return out
        }
    }
}
