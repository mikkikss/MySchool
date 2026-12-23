package ru.mikkikss.myschool.data

import com.google.gson.JsonElement
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.converter.scalars.ScalarsConverterFactory
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val SUBSYSTEM_FAMILY = "familymp"
private const val CLIENT_TYPE_MOBILE = "diary-mobile"

interface RegionalPortalApi {

    @GET("v3/auth/token")
    suspend fun exchangeEsiaCode(
        @Query("code") code: String,
        @Query("state") state: String,
    ): TokenExchangeResponse

    @GET("api/family/mobile/v1/profile")
    suspend fun getProfile(
        @Header("auth-token") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): ProfilePayload

    @GET("api/eventcalendar/v1/api/events")
    suspend fun getEvents(
        @Header("auth-token") token: String,
        @Query("person_ids") personId: String,
        @Query("begin_date") beginDate: String,
        @Query("end_date") endDate: String,
        @Query("expand") expand: String = "homework,marks,materials,absence_reason_id,nonattendance_reason_id",
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
        @Header("X-Mes-Role") role: String = "student",
        @Header("Client-Type") clientType: String = CLIENT_TYPE_MOBILE,
    ): EventsPayload

    @GET("api/ej/plan/family/v1/test_lessons/period")
    suspend fun getTestLessons(
        @Header("auth-token") token: String,
        @Query("student_profile_id") studentId: Long,
        @Query("from") fromDate: String,
        @Query("to") toDate: String,
        @Query("student_person_id") personId: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Header("Client-Type") clientType: String = CLIENT_TYPE_MOBILE,
    ): JsonElement

    @GET("api/family/mobile/v1/marks")
    suspend fun getMarksByDate(
        @Header("auth-token") token: String,
        @Query("student_id") studentId: Long,
        @Query("from") fromDate: String,
        @Query("to") toDate: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): MarksByDatePayload

    @GET("api/family/mobile/v1/marks/{mark_id}")
    suspend fun getMarkDetails(
        @Header("auth-token") token: String,
        @Path("mark_id") markId: Long,
        @Query("student_id") studentId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): MarkDetails

    @GET("api/family/mobile/v1/subject_marks")
    suspend fun getSubjectMarks(
        @Header("auth-token") token: String,
        @Query("student_id") studentId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): SubjectMarksPayload

    @GET("api/family/mobile/v1/homeworks")
    suspend fun getHomeworks(
        @Header("auth-token") token: String,
        @Query("student_id") studentId: Long,
        @Query("from") fromDate: String,
        @Query("to") toDate: String,
        @Query("sort_column") sortColumn: String = "date",
        @Query("sort_direction") sortDirection: String = "asc",
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): HomeworksPayload

    @POST("api/family/mobile/v1/homeworks/{hw_id}/done")
    suspend fun markHomeworkDone(
        @Header("auth-token") token: String,
        @Path("hw_id") homeworkEntryStudentId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): Response<Unit>

    @DELETE("api/family/mobile/v1/homeworks/{hw_id}/done")
    suspend fun markHomeworkUndone(
        @Header("auth-token") token: String,
        @Path("hw_id") homeworkEntryStudentId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): Response<Unit>

    @GET("api/family/mobile/v1/lesson_schedule_items/{lesson_id}")
    suspend fun getLessonDetails(
        @Header("auth-token") token: String,
        @Path("lesson_id") lessonId: Long,
        @Query("student_id") studentId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): LessonDetails

    @GET("api/ej/partners/v1/homeworks/launch")
    suspend fun launchMaterial(
        @Header("auth-token") token: String,
        @Query("homework_entry_id") homeworkEntryId: Long,
        @Query("material_id") materialId: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): Response<String>

    @GET("api/ej/rating/v1/rank/class")
    suspend fun getClassRanking(
        @Header("auth-token") token: String,
        @Query("personId") personId: String,
        @Query("date") date: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): List<RankMember>

    @GET("api/ej/rating/v1/rank/subjects")
    suspend fun getSubjectRankings(
        @Header("auth-token") token: String,
        @Query("personId") personId: String,
        @Query("date") date: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): List<SubjectRankItem>

    @GET("api/ej/rating/v1/rank/class")
    suspend fun getRankingForSubject(
        @Header("auth-token") token: String,
        @Query("personId") personId: String,
        @Query("classUnitId") classUnitId: Long,
        @Query("date") date: String,
        @Query("subjectId") subjectId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): List<RankMember>

    @GET("api/ej/rating/v1/rank/rankShort")
    suspend fun getRankHistory(
        @Header("auth-token") token: String,
        @Query("personId") personId: String,
        @Query("beginDate") beginDate: String,
        @Query("endDate") endDate: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): List<RankHistoryPoint>

    @GET("api/family/mobile/v1/notifications/search")
    suspend fun getNotifications(
        @Header("auth-token") token: String,
        @Query("student_id") studentId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): JsonElement

    @GET("api/family/mobile/v1/visits")
    suspend fun getVisits(
        @Header("auth-token") token: String,
        @Query("student_id") studentId: Long,
        @Query("contract_id") contractId: Long? = null,
        @Query("from") fromDate: String,
        @Query("to") toDate: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): JsonElement

    @GET("api/family/mobile/v1/attendance")
    suspend fun getAttendance(
        @Header("auth-token") token: String,
        @Query("student_id") studentId: Long,
        @Query("from") fromDate: String,
        @Query("to") toDate: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): JsonElement

    @GET("api/family/mobile/v1/menu/buffet")
    suspend fun getBuffetMenu(
        @Header("auth-token") token: String,
        @Query("date") date: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): JsonElement

    @GET("api/family/mobile/v1/periods_schedules")
    suspend fun getPeriodsSchedules(
        @Header("auth-token") token: String,
        @Query("student_id") studentId: Long,
        @Query("from") fromDate: String,
        @Query("to") toDate: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
        @Header("Client-Type") clientType: String = CLIENT_TYPE_MOBILE,
    ): JsonElement

    @GET("api/family/mobile/v1/school_info")
    suspend fun getSchoolInfo(
        @Header("auth-token") token: String,
        @Query("school_id") schoolId: Long,
        @Query("student_id") studentId: Long,
        @Query("class_unit_id") classUnitId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): SchoolDetails

    @GET("api/avatarmanagement/v1/{person_id}")
    suspend fun getAvatars(
        @Header("auth-token") token: String,
        @Path("person_id") personId: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): List<AvatarItem>

    @Multipart
    @POST("api/avatarmanagement/v1/{person_id}")
    suspend fun uploadAvatar(
        @Header("auth-token") token: String,
        @Path("person_id") personId: String,
        @Part file: MultipartBody.Part,
        @Part("is_default") isDefault: RequestBody,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
        @Header("Client-Type") clientType: String = CLIENT_TYPE_MOBILE,
    ): Response<JsonElement>

    @DELETE("api/avatarmanagement/v1/{person_id}/{image_id}")
    suspend fun deleteAvatar(
        @Header("auth-token") token: String,
        @Path("person_id") personId: String,
        @Path("image_id") imageId: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
        @Header("Client-Type") clientType: String = CLIENT_TYPE_MOBILE,
    ): Response<Unit>
}

interface LegacyPortalApi {
    @GET("acl/api/users/profile_info")
    suspend fun activateLegacyToken(
        @Header("auth-token") token: String,
        @Header("partner-source-id") partnerSource: String = "MOBILE",
    ): Response<String>

    @GET("core/api/profiles")
    suspend fun getClassmates(
        @Header("auth-token") token: String,
        @Header("profile-id") studentId: Long,
        @Query("class_unit_id") classUnitId: Long,
        @Query("per_page") perPage: Int = 200,
        @Query("types") types: String = "student",
        @Header("profile-type") profileType: String = "student",
    ): List<ClassmateEntry>

    @GET("ej/family/homework/launch")
    suspend fun launchMaterialFallback(
        @Header("auth-token") token: String,
        @Query("homework_entry_id") homeworkEntryId: Long,
        @Query("material_id") materialId: String,
        @Header("X-Mes-Subsystem") subsystem: String = SUBSYSTEM_FAMILY,
    ): Response<String>
}

object ApiClientFactory {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val orig = chain.request()
                val token = orig.header("auth-token")
                if (!token.isNullOrBlank()) {
                    val req = orig.newBuilder().apply {
                        if (orig.header("Authorization") == null) {
                            header("Authorization", "Bearer $token")
                        }
                        if (orig.header("Cookie") == null) {
                            header("Cookie", "aupd_token=$token")
                        }
                    }.build()
                    chain.proceed(req)
                } else {
                    chain.proceed(orig)
                }
            }
            .build()
    }

    private val retrofitCache = ConcurrentHashMap<String, Retrofit>()

    private fun retrofitFor(baseUrl: String): Retrofit =
        retrofitCache.getOrPut(baseUrl) {
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(httpClient)
                .addConverterFactory(ScalarsConverterFactory.create())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }

    fun regional(region: Region): RegionalPortalApi =
        retrofitFor(region.baseUrl).create(RegionalPortalApi::class.java)

    fun legacy(region: Region): LegacyPortalApi =
        retrofitFor(region.dSchoolUrl).create(LegacyPortalApi::class.java)
}
