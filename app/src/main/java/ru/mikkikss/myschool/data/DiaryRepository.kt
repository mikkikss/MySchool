package ru.mikkikss.myschool.data

import android.util.Base64
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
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

    fun clearMemoryCaches() {
        weekCache.clear()
        quarterRankingCache.clear()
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
                    runCatching {
                        api.getEvents(
                            token = session.token,
                            personId = child.contingentGuid,
                            beginDate = DateUtils.formatIso(monday),
                            endDate = DateUtils.formatIso(sunday),
                        ).response
                    }.onFailure { Log.w(TAG, "events failed: ${it.message}") }.getOrDefault(emptyList())
                }

                val marksDateJob = async {
                    runCatching {
                        api.getMarksByDate(
                            token = session.token,
                            studentId = child.studentId,
                            fromDate = DateUtils.formatIso(today.minusWeeks(4)),
                            toDate = todayStr,
                        ).payload
                    }.onFailure { Log.w(TAG, "marksDate failed: ${it.message}") }.getOrDefault(emptyList())
                }

                val subjectMarksJob = async {
                    runCatching {
                        api.getSubjectMarks(
                            token = session.token,
                            studentId = child.studentId,
                        ).payload
                    }.onFailure { Log.w(TAG, "subjectMarks failed: ${it.message}") }.getOrDefault(emptyList())
                }

                val homeworksJob = async {
                    runCatching {
                        api.getHomeworks(
                            token = session.token,
                            studentId = child.studentId,
                            fromDate = todayStr,
                            toDate = DateUtils.formatIso(today.plusWeeks(1)),
                        ).payload
                    }.onFailure { Log.w(TAG, "homeworks failed: ${it.message}") }.getOrDefault(emptyList())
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
                    }.getOrDefault(emptyList())
                }

                val classmatesJob = async {
                    runCatching {
                        legacy.getClassmates(session.token, child.studentId, child.classUnitId)
                    }.getOrDefault(emptyList())
                }

                val weekEvents = eventsJob.await()
                val classRank = classRankJob.await()
                weekCache[DateUtils.formatIso(monday)] = weekEvents
                if (classRank.isNotEmpty()) {
                    quarterRankingCache[todayStr] = classRank
                }

                AppSnapshot(
                    regionId = region.id,
                    syncedAtMs = System.currentTimeMillis(),
                    profile = profile,
                    weekEvents = weekEvents,
                    marksByDate = marksDateJob.await(),
                    subjectMarks = subjectMarksJob.await(),
                    homeworks = homeworksJob.await(),
                    classRanking = classRank,
                    subjectRanking = subjectRankJob.await(),
                    schoolDetails = schoolInfoJob.await(),
                    classmates = classmatesJob.await(),
                    avatars = avatarsJob.await(),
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
            val events = ApiClientFactory.regional(session.region).getEvents(
                token = session.token,
                personId = personId,
                beginDate = key,
                endDate = DateUtils.formatIso(monday.plusDays(6)),
            ).response
            weekCache[key] = events
            events
        }
    }

    suspend fun loadLessonDetails(session: AuthSession, lessonId: Long, studentId: Long): Result<LessonDetails> =
        withContext(Dispatchers.IO) {
            if (session.isDemo) return@withContext Result.success(DemoData.demoLessonDetails(lessonId))
            runCatching {
                ApiClientFactory.regional(session.region).getLessonDetails(session.token, lessonId, studentId)
            }
        }

    suspend fun loadMarkDetails(session: AuthSession, markId: Long, studentId: Long): Result<MarkDetails> =
        withContext(Dispatchers.IO) {
            if (session.isDemo) {
                return@withContext Result.success(
                    MarkDetails(
                        id = markId,
                        value = "5",
                        weight = 2,
                        date = DateUtils.formatIso(DateUtils.today()),
                        controlFormName = "Практическая работа",
                        comment = "Отличная работа на уроке!",
                        teacher = TeacherInfo("Мария", "Кузнецова", "Олеговна"),
                    )
                )
            }
            runCatching {
                ApiClientFactory.regional(session.region).getMarkDetails(session.token, markId, studentId)
            }
        }

    suspend fun toggleHomeworkDone(session: AuthSession, homeworkEntryStudentId: Long, isDone: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (session.isDemo) return@withContext Result.success(Unit)
            runCatching {
                val api = ApiClientFactory.regional(session.region)
                if (isDone) api.markHomeworkDone(session.token, homeworkEntryStudentId)
                else api.markHomeworkUndone(session.token, homeworkEntryStudentId)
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
