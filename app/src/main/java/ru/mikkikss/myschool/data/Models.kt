package ru.mikkikss.myschool.data

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import java.util.Locale

// --- Auth ---

data class TokenExchangeResponse(
    @SerializedName("token") val token: String = "",
)

// --- Profile ---

data class ProfilePayload(
    @SerializedName("profile") val profile: AccountOwner? = null,
    @SerializedName("children") val children: List<StudentProfile> = emptyList(),
)

data class AccountOwner(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("first_name") val firstName: String = "",
    @SerializedName("last_name") val lastName: String = "",
    @SerializedName("middle_name") val middleName: String = "",
    @SerializedName("type") val type: String = "student",
)

data class StudentProfile(
    @SerializedName("id") val studentId: Long = 0L,
    @SerializedName("contingent_guid") val contingentGuid: String = "",
    @SerializedName("contract_id") val contractId: Long? = null,
    @SerializedName("first_name") val firstName: String = "",
    @SerializedName("last_name") val lastName: String = "",
    @SerializedName("middle_name") val middleName: String = "",
    @SerializedName("birth_date") val birthDate: String = "",
    @SerializedName("enrollment_date") val enrollmentDate: String? = null,
    @SerializedName("class_name") val className: String = "",
    @SerializedName("class_level_id") val classLevelId: Int? = null,
    @SerializedName("class_unit_id") val classUnitId: Long = 0L,
    @SerializedName("sex") val sex: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("snils") val snils: String? = null,
    @SerializedName("school") val school: SchoolSummary? = null,
    @SerializedName("representatives") val representatives: List<Representative> = emptyList(),
    @SerializedName("groups") val groups: List<StudyGroup> = emptyList(),
    @SerializedName("sections") val sections: List<SchoolSection> = emptyList(),
) {
    val displayName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Ученик" }

    val fullName: String
        get() = listOf(lastName, firstName, middleName).filter { it.isNotBlank() }.joinToString(" ")

    val initials: String
        get() = buildString {
            firstName.firstOrNull()?.let { append(it.uppercaseChar()) }
            lastName.firstOrNull()?.let { append(it.uppercaseChar()) }
        }.ifBlank { "У" }
}

data class SchoolSummary(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String = "",
    @SerializedName("short_name") val shortName: String = "",
    @SerializedName("county") val county: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("principal") val principal: String? = null,
)

data class StudyGroup(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String = "",
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("is_fake") val isFake: Boolean = false,
)

data class SchoolSection(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String = "",
    @SerializedName("is_fake") val isFake: Boolean = false,
)

data class Representative(
    @SerializedName("first_name") val firstName: String = "",
    @SerializedName("last_name") val lastName: String = "",
    @SerializedName("middle_name") val middleName: String = "",
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("snils") val snils: String? = null,
) {
    val fullName: String
        get() = listOf(lastName, firstName, middleName).filter { it.isNotBlank() }.joinToString(" ")
}

// --- Schedule / Events ---

data class EventsPayload(
    @SerializedName("response") val response: List<ScheduleEvent> = emptyList(),
)

data class ScheduleEvent(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("title") val title: String? = null,
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("start_at") val startAt: String = "",
    @SerializedName("finish_at") val finishAt: String = "",
    @SerializedName("room_number") val roomNumber: String? = null,
    @SerializedName("building_name") val buildingName: String? = null,
    @SerializedName("source") val source: String? = null,
    @SerializedName("is_all_day") val isAllDay: Boolean? = false,
    @SerializedName("description") val description: String? = null,
    @SerializedName("conference_link") val conferenceLink: String? = null,
    @SerializedName("absence_reason_id") val absenceReasonId: Int? = null,
    @SerializedName("nonattendance_reason_id") val nonattendanceReasonId: Int? = null,
    @SerializedName("is_missed_lesson") val isMissedLesson: Boolean? = null,
    @SerializedName("lesson_type") val lessonType: String? = null,
    @SerializedName("course_lesson_type") val courseLessonType: JsonElement? = null,
    @SerializedName("lesson_form") val lessonForm: JsonElement? = null,
    @SerializedName("lesson_type_nsi") val lessonTypeNsi: JsonElement? = null,
    @SerializedName("lesson_education_type") val lessonEducationType: JsonElement? = null,
    @SerializedName("format_name") val formatName: JsonElement? = null,
    @SerializedName("cancelled") val cancelled: Boolean? = null,
    @SerializedName("control") val control: JsonElement? = null,
    @SerializedName("activities") val activities: JsonElement? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("homework") val homework: EventHomeworkSummary? = null,
    @SerializedName("marks") val marks: List<EventMark>? = null,
    val extraControlLabels: List<String>? = null,
) {
    val isLesson: Boolean
        get() = source in setOf("PLAN", "AE", "CE") || subjectId != null

    val isAbsent: Boolean
        get() = isMissedLesson == true || (absenceReasonId ?: 0) > 0 || (nonattendanceReasonId ?: 0) > 0

    val controlWorkLabels: List<String>
        get() = extractControlWorkLabels(
            courseLessonType = courseLessonType,
            lessonForm = lessonForm,
            lessonTypeNsi = lessonTypeNsi,
            lessonEducationType = lessonEducationType,
            formatName = formatName,
            control = control,
            activities = activities,
            controlFormName = controlFormName,
            marks = marks,
            extraLabels = extraControlLabels,
        )

    companion object {
        private val CONTROL_KEYWORDS = listOf(
            "контрольн",
            "самостоятельн",
            "проверочн",
            "диагностич",
            "диктант",
            "сочинен",
            "изложен",
            "зачёт",
            "зачет",
            "экзамен",
            "впр",
            "огэ",
            "егэ",
            "административн",
            "итогов",
            "рубежн",
            "тестирован",
            "практическ",
            "лабораторн",
        )

        internal fun isControlKeyword(text: String): Boolean {
            val l = text.lowercase(Locale.ROOT)
            return CONTROL_KEYWORDS.any { l.contains(it) }
        }

        internal fun mapCourseLessonTypeCode(raw: String): String? {
            val code = raw.trim().uppercase(Locale.ROOT)
            return when {
                code in setOf("THEMATIC_TEST", "MODULE_TEST", "CONTROL_WORK", "CONTROL", "FINAL_TEST", "TERM_TEST") ->
                    "Контрольная работа"
                code.contains("THEMATIC_TEST") || code.contains("MODULE_TEST") || code.contains("CONTROL_WORK") ->
                    "Контрольная работа"
                code.contains("DIAGNOSTIC") -> "Диагностическая работа"
                code.contains("INDEPENDENT") || code == "QUIZ" -> "Самостоятельная работа"
                code == "EXAM" || code.contains("FINAL_EXAM") -> "Экзамен"
                isControlKeyword(raw) -> raw.trim()
                else -> null
            }
        }

        internal fun extractControlWorkLabels(
            courseLessonType: JsonElement? = null,
            lessonForm: JsonElement? = null,
            lessonTypeNsi: JsonElement? = null,
            lessonEducationType: JsonElement? = null,
            formatName: JsonElement? = null,
            control: JsonElement? = null,
            activities: JsonElement? = null,
            controlFormName: String? = null,
            marks: List<EventMark>? = null,
            extraLabels: List<String>? = null,
        ): List<String> {
            val out = linkedSetOf<String>()
            fun collectElement(el: JsonElement?, requireKeyword: Boolean) {
                if (el == null || el.isJsonNull) return
                when {
                    el.isJsonPrimitive -> {
                        val s = el.asString.trim()
                        if (s.isNotBlank() && (!requireKeyword || isControlKeyword(s))) out += s
                    }
                    el.isJsonArray -> el.asJsonArray.forEach { collectElement(it, requireKeyword) }
                    el.isJsonObject -> {
                        val o = el.asJsonObject
                        for (k in listOf("control_form_name", "name", "title", "type_name", "label", "description")) {
                            val v = o.get(k)?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                            if (!v.isNullOrBlank() && (!requireKeyword || isControlKeyword(v))) {
                                out += v
                                break
                            }
                        }
                    }
                }
            }

            collectElement(lessonForm, requireKeyword = true)
            collectElement(lessonTypeNsi, requireKeyword = true)
            collectElement(control, requireKeyword = false)
            collectElement(activities, requireKeyword = true)
            collectElement(lessonEducationType, requireKeyword = true)
            collectElement(formatName, requireKeyword = true)
            controlFormName?.trim()?.takeIf { it.isNotBlank() && isControlKeyword(it) }?.let { out += it }
            extraLabels.orEmpty().forEach { lbl ->
                val clean = lbl.trim()
                if (clean.isNotBlank()) out += clean
            }
            if (courseLessonType != null && !courseLessonType.isJsonNull) {
                val rawCode = when {
                    courseLessonType.isJsonPrimitive -> courseLessonType.asString
                    courseLessonType.isJsonObject -> {
                        val o = courseLessonType.asJsonObject
                        o.get("name")?.takeIf { it.isJsonPrimitive }?.asString
                            ?: o.get("code")?.takeIf { it.isJsonPrimitive }?.asString
                            ?: o.get("type")?.takeIf { it.isJsonPrimitive }?.asString
                    }
                    else -> null
                }
                val mapped = rawCode?.let { mapCourseLessonTypeCode(it) }
                if (!mapped.isNullOrBlank() && out.none { it.equals(mapped, ignoreCase = true) }) {
                    out += mapped
                }
            }
            marks.orEmpty().forEach { m ->
                val f = m.controlFormName?.trim().orEmpty()
                if (f.isNotBlank() && (m.isExam || isControlKeyword(f))) {
                    out += f
                }
            }
            return out.toList()
        }
    }
}

data class EventHomeworkSummary(
    @SerializedName("descriptions") val descriptions: List<String>? = null,
    @SerializedName("materials") val materials: EventMaterialsCounter? = null,
    @SerializedName("entries") val entries: List<EventHomeworkEntry>? = null,
)

data class EventMaterialsCounter(
    @SerializedName("count_execute") val countExecute: Int = 0,
    @SerializedName("count_learn") val countLearn: Int = 0,
)

data class EventHomeworkEntry(
    @SerializedName("attachments") val attachments: List<Any?>? = null,
)

data class EventMark(
    @SerializedName(value = "id", alternate = ["mark_id", "markId"]) val id: Long = 0L,
    @SerializedName("value") val value: String = "",
    @SerializedName("weight") val weight: Int = 1,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("is_exam") val isExam: Boolean = false,
    @SerializedName("is_point") val isPoint: Boolean = false,
    @SerializedName("date") val date: String? = null,
)

// --- Marks ---

data class MarksByDatePayload(
    @SerializedName("payload") val payload: List<DateMark> = emptyList(),
)

data class DateMark(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("value") val value: String = "",
    @SerializedName("weight") val weight: Int = 1,
    @SerializedName("subject_id") val subjectId: Long = 0L,
    @SerializedName("subject_name") val subjectName: String = "",
    @SerializedName("control_form_name") val controlFormName: String = "",
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("date") val lessonDate: String = "",
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("is_exam") val isExam: Boolean = false,
    @SerializedName("is_point") val isPoint: Boolean = false,
) {
    val wasUpdatedAfterCreation: Boolean
        get() {
            val c = DateUtils.parseDateTime(createdAt) ?: return false
            val u = DateUtils.parseDateTime(updatedAt) ?: return false
            return java.time.temporal.ChronoUnit.SECONDS.between(c, u) > 120L
        }

    val effectivePlacedTimestamp: String?
        get() = when {
            wasUpdatedAfterCreation -> updatedAt
            !createdAt.isNullOrBlank() -> createdAt
            !updatedAt.isNullOrBlank() -> updatedAt
            else -> null
        }

    val placedDateIso: String
        get() {
            val dt = DateUtils.parseDateTime(effectivePlacedTimestamp)
            if (dt != null) return DateUtils.formatIso(dt.toLocalDate())
            val fromStr = effectivePlacedTimestamp?.take(10)?.takeIf { DateUtils.parseIsoDate(it) != null }
            return fromStr ?: lessonDate.take(10)
        }

    val placedTimeText: String
        get() = DateUtils.timeFromIso(effectivePlacedTimestamp)

    val placedSortMillis: Long
        get() {
            val ts = DateUtils.epochMillis(effectivePlacedTimestamp)
            if (ts > 0L) return ts
            val d = DateUtils.parseIsoDate(lessonDate) ?: return 0L
            return d.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
}

data class SubjectMarksPayload(
    @SerializedName("payload") val payload: List<SubjectMarks> = emptyList(),
)

data class SubjectMarks(
    @SerializedName("subject_id") val subjectId: Long = 0L,
    @SerializedName("subject_name") val subjectName: String = "",
    @SerializedName("average") val average: String = "",
    @SerializedName("average_by_all") val averageByAll: String = "",
    @SerializedName("dynamic") val dynamic: String = "",
    @SerializedName("year_mark") val yearMark: String? = null,
    @SerializedName("periods") val periods: List<SubjectPeriod>? = null,
)

data class SubjectPeriod(
    @SerializedName("title") val title: String = "",
    @SerializedName("start_iso") val startIso: String = "",
    @SerializedName("end_iso") val endIso: String = "",
    @SerializedName("value") val value: String = "",
    @SerializedName("fixed_value") val fixedValue: String? = null,
    @SerializedName("dynamic") val dynamic: String = "",
    @SerializedName("marks") val marks: List<GradeItem> = emptyList(),
)

data class GradeItem(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("value") val value: String = "",
    @SerializedName("weight") val weight: Int = 1,
    @SerializedName("date") val date: String = "",
    @SerializedName("control_form_name") val controlFormName: String = "",
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("is_exam") val isExam: Boolean = false,
    @SerializedName("is_point") val isPoint: Boolean = false,
)

data class MarkDetails(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("value") val value: String = "",
    @SerializedName("weight") val weight: Int = 1,
    @SerializedName("date") val date: String = "",
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("topic_name") val topicName: String? = null,
    @SerializedName("is_point") val isPoint: Boolean = false,
    @SerializedName("is_exam") val isExam: Boolean = false,
    @SerializedName("point_date") val pointDate: Any? = null,
    @SerializedName("activity") val activity: MarkActivity? = null,
    @SerializedName("teacher") val teacher: TeacherInfo? = null,
    @SerializedName("class_results") val classResults: MarkClassResults? = null,
) {
    val resolvedTopic: String?
        get() = listOfNotNull(topicName, activity?.lessonTopic)
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .firstOrNull { it.isNotBlank() }

    val resolvedPointDate: String?
        get() = (pointDate as? String)?.trim()?.takeIf { it.isNotBlank() }
}

data class MarkActivity(
    @SerializedName("schedule_item_id") val scheduleItemId: Long? = null,
    @SerializedName("lesson_topic") val lessonTopic: String? = null,
)

data class MarkClassResults(
    @SerializedName("total_students") val totalStudents: Int = 0,
    @SerializedName("marks_distributions") val marksDistributions: List<MarkDistributionItem>? = null,
) {
    val sortedDistributions: List<MarkDistributionItem>
        get() = marksDistributions
            .orEmpty()
            .filter { it.numberOfStudents > 0 || it.percentageOfStudents > 0.0 }
            .sortedByDescending { it.numericSortKey }

    val resolvedTotalStudents: Int
        get() = totalStudents.takeIf { it > 0 } ?: sortedDistributions.sumOf { it.numberOfStudents }

    val classAverage: Double
        get() {
            var weightedSum = 0.0
            var totalCount = 0
            sortedDistributions.forEach { item ->
                val grade = item.numericGrade
                if (grade != null && item.numberOfStudents > 0) {
                    weightedSum += grade * item.numberOfStudents
                    totalCount += item.numberOfStudents
                }
            }
            return if (totalCount > 0) weightedSum / totalCount else 0.0
        }
}

data class MarkDistributionItem(
    @SerializedName("mark_value") val markValue: MarkDistributionValue? = null,
    @SerializedName("number_of_students") val numberOfStudents: Int = 0,
    @SerializedName("percentage_of_students") val percentageOfStudents: Double = 0.0,
) {
    val numericGrade: Double?
        get() {
            val raw = markValue?.five
            val fromFive = (raw as? Number)?.toDouble() ?: raw?.toString()?.replace(',', '.')?.toDoubleOrNull()
            if (fromFive != null && fromFive > 0.0) return fromFive
            return markValue?.origin?.toString()?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it > 0.0 }
        }

    val displayLabel: String
        get() {
            val g = numericGrade
            if (g != null) {
                val asInt = g.toInt()
                return if (kotlin.math.abs(g - asInt) < 0.001) asInt.toString() else g.toString()
            }
            val orig = markValue?.origin?.toString()?.trim()
            if (!orig.isNullOrBlank()) return orig
            val from = markValue?.originalGradeFrom?.toString()?.trim()
            val to = markValue?.originalGradeTo?.toString()?.trim()
            if (!from.isNullOrBlank() && !to.isNullOrBlank()) return "$from–$to"
            return "?"
        }

    val numericSortKey: Double
        get() = numericGrade ?: -1.0

    fun resolvedPercentage(totalStudents: Int): Int {
        if (percentageOfStudents > 0.0) return kotlin.math.round(percentageOfStudents).toInt().coerceIn(0, 100)
        if (totalStudents > 0 && numberOfStudents > 0) {
            return kotlin.math.round(numberOfStudents * 100.0 / totalStudents).toInt().coerceIn(0, 100)
        }
        return 0
    }
}

data class MarkDistributionValue(
    @SerializedName("five") val five: Any? = null,
    @SerializedName("origin") val origin: Any? = null,
    @SerializedName("original_grade_from") val originalGradeFrom: Any? = null,
    @SerializedName("original_grade_to") val originalGradeTo: Any? = null,
)

// --- Homeworks & Lesson Details ---

data class HomeworksPayload(
    @SerializedName("payload") val payload: List<HomeworkItem> = emptyList(),
)

data class HomeworkItem(
    @SerializedName("homework_entry_id") val homeworkEntryId: Long = 0L,
    @SerializedName("homework_entry_student_id") val homeworkEntryStudentId: Long = 0L,
    @SerializedName("subject_id") val subjectId: Long = 0L,
    @SerializedName("subject_name") val subjectName: String = "",
    @SerializedName("date") val date: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("homework") val homework: String = "",
    @SerializedName("homework_created_at") val createdAt: String = "",
    @SerializedName("homework_updated_at") val updatedAt: String = "",
    @SerializedName("is_done") val isDone: Boolean = false,
    @SerializedName("materials") val materials: List<HomeworkMaterial> = emptyList(),
    @SerializedName("attachments") val attachments: List<Any?> = emptyList(),
)

data class HomeworkMaterial(
    @SerializedName("title") val title: String = "",
    @SerializedName("type") val type: String = "",
    @SerializedName("type_name") val typeName: String = "",
    @SerializedName("action_name") val actionName: String = "",
    @SerializedName("description") val description: Any? = null,
    @SerializedName("uuid") val uuid: String? = null,
    @SerializedName("urls") val urls: List<Any?> = emptyList(),
)

data class LessonDetails(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("subject_id") val subjectId: Long = 0L,
    @SerializedName("subject_name") val subjectName: String = "",
    @SerializedName("date") val date: String = "",
    @SerializedName("begin_time") val beginTime: String = "",
    @SerializedName("end_time") val endTime: String = "",
    @SerializedName("room_number") val roomNumber: String = "",
    @SerializedName("building_name") val buildingName: String = "",
    @SerializedName("topic") val topic: String? = null,
    @SerializedName("theme") val theme: String? = null,
    @SerializedName("lesson_theme") val lessonTheme: String? = null,
    @SerializedName("conference_link") val conferenceLink: String? = null,
    @SerializedName("is_missed_lesson") val isMissedLesson: Boolean? = null,
    @SerializedName("absence_reason_id") val absenceReasonId: Int? = null,
    @SerializedName("course_lesson_type") val courseLessonType: JsonElement? = null,
    @SerializedName("lesson_type_nsi") val lessonTypeNsi: JsonElement? = null,
    @SerializedName("lesson_form") val lessonForm: JsonElement? = null,
    @SerializedName("lesson_education_type") val lessonEducationType: JsonElement? = null,
    @SerializedName("control") val control: JsonElement? = null,
    @SerializedName("evaluation") val evaluation: JsonElement? = null,
    @SerializedName("comment") val comment: Any? = null,
    @SerializedName("teacher") val teacher: TeacherInfo? = null,
    @SerializedName("marks") val marks: List<EventMark> = emptyList(),
    @SerializedName("lesson_homeworks") val lessonHomeworks: List<LessonHomeworkItem> = emptyList(),
) {
    val resolvedTopic: String?
        get() = listOfNotNull(topic, theme, lessonTheme).firstOrNull { it.isNotBlank() }?.trim()

    val resolvedComment: String?
        get() = when (comment) {
            is String -> comment.trim().takeIf { it.isNotBlank() }
            else -> null
        }

    val isAbsent: Boolean
        get() = isMissedLesson == true || (absenceReasonId ?: 0) > 0

    val controlWorkLabels: List<String>
        get() = ScheduleEvent.extractControlWorkLabels(
            courseLessonType = courseLessonType,
            lessonForm = lessonForm,
            lessonTypeNsi = lessonTypeNsi,
            lessonEducationType = lessonEducationType,
            control = control,
            activities = evaluation,
            marks = marks,
        )
}

data class LessonHomeworkItem(
    @SerializedName("homework_entry_id") val homeworkEntryId: Long = 0L,
    @SerializedName("homework_entry_student_id") val homeworkEntryStudentId: Long = 0L,
    @SerializedName("homework") val homework: String = "",
    @SerializedName("homework_created_at") val createdAt: String = "",
    @SerializedName("homework_updated_at") val updatedAt: String = "",
    @SerializedName("is_done") val isDone: Boolean = false,
    @SerializedName("additional_materials") val additionalMaterials: List<HomeworkMaterial> = emptyList(),
    @SerializedName("attachments") val attachments: List<Any?> = emptyList(),
)

data class TeacherInfo(
    @SerializedName("first_name") val firstName: String? = null,
    @SerializedName("last_name") val lastName: String? = null,
    @SerializedName("middle_name") val middleName: String? = null,
    @SerializedName("subject_names") val subjectNames: List<String>? = null,
) {
    val fullName: String
        get() = listOfNotNull(lastName, firstName, middleName)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")

    val initials: String
        get() = buildString {
            firstName?.trim()?.firstOrNull()?.let { append(it.uppercaseChar()) }
            lastName?.trim()?.firstOrNull()?.let { append(it.uppercaseChar()) }
        }.ifBlank { "У" }
}

// --- Rankings ---

data class RankMember(
    @SerializedName("personId") val personId: String = "",
    @SerializedName("imageId") val imageId: Long? = null,
    @SerializedName("rank") val rank: RankInfo = RankInfo(),
)

data class SubjectRankItem(
    @SerializedName("subjectId") val subjectId: Long = 0L,
    @SerializedName("subjectName") val subjectName: String = "",
    @SerializedName("rank") val rank: RankInfo = RankInfo(),
)

data class RankInfo(
    @SerializedName("averageMarkFive") val averageMarkFive: Double = 0.0,
    @SerializedName("rankPlace") val rankPlace: Int = 0,
    @SerializedName("rankStatus") val rankStatus: String? = null,
    @SerializedName("trend") val trend: String? = null,
    @SerializedName("averageMarkFive30") val averageMarkFive30: Double? = null,
    @SerializedName("rankPlace30") val rankPlace30: Int? = null,
    @SerializedName("rankStatus30") val rankStatus30: String? = null,
    @SerializedName("trend30") val trend30: String? = null,
) {
    val hasMonthly: Boolean
        get() = (rankPlace30 ?: 0) > 0 || (averageMarkFive30 ?: 0.0) > 0.0

    val hasYearly: Boolean
        get() = rankPlace > 0 || averageMarkFive > 0.0

    fun place(monthly: Boolean): Int =
        if (monthly) (rankPlace30 ?: 0) else rankPlace

    fun average(monthly: Boolean): Double =
        if (monthly) (averageMarkFive30 ?: 0.0) else averageMarkFive

    fun trendFor(monthly: Boolean): String? {
        val raw = if (monthly) trend30 ?: rankStatus30 else trend ?: rankStatus
        return raw?.takeIf { it.equals("up", ignoreCase = true) || it.equals("down", ignoreCase = true) }
    }
}

// --- School & Classmates & Avatars ---

data class SchoolDetails(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("website_link") val websiteLink: String? = null,
    @SerializedName("address") val address: SchoolAddress? = null,
    @SerializedName("principal") val principal: String? = null,
    @SerializedName("classroom_teachers") val classroomTeachers: List<TeacherInfo>? = null,
    @SerializedName("teachers") val teachers: List<TeacherInfo>? = null,
)

data class SchoolAddress(
    @SerializedName("address") val address: String? = null,
    @SerializedName("district") val district: String? = null,
    @SerializedName("county") val county: String? = null,
)

data class ClassmateEntry(
    @SerializedName("person_id") val personId: String? = null,
    @SerializedName("user") val user: ClassmateUser? = null,
)

data class ClassmateUser(
    @SerializedName("first_name") val firstName: String = "",
    @SerializedName("last_name") val lastName: String = "",
    @SerializedName("middle_name") val middleName: String? = null,
) {
    val shortName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
}

data class AvatarItem(
    @SerializedName("id") val id: String? = null,
    @SerializedName("url") val url: String = "",
    @SerializedName("is_default") val isDefault: Boolean = false,
)

// --- Extended Server Data (Rank History, Notifications, Visits, Attendance, Buffet) ---

data class RankHistoryPoint(
    @SerializedName("date") val date: String = "",
    @SerializedName("rankPlace") val rankPlace: Int = 0,
)

data class ServerNotification(
    val id: String = "",
    val eventType: String = "",
    val subjectName: String = "",
    val title: String = "",
    val subtitle: String = "",
    val datetime: String = "",
    val markValue: String? = null,
    val oldMarkValue: String? = null,
)

data class SchoolVisitDay(
    val date: String = "",
    val inTime: String = "",
    val outTime: String = "",
    val duration: String = "",
)

data class AttendanceRecord(
    val date: String = "",
    val reason: String = "",
    val description: String = "",
)

data class BuffetItem(
    val name: String = "",
    val category: String = "",
    val price: String = "",
    val weight: String = "",
)

// --- Custom / Photo Schedule ---

data class CustomLesson(
    val number: Int = 1,
    val startTime: String = "",
    val endTime: String = "",
    val subject: String = "",
    val room: String = "",
)

data class CustomDaySchedule(
    val dateIso: String = "",
    val className: String = "",
    val photoPath: String? = null,
    val lessons: List<CustomLesson> = emptyList(),
    val updatedAtMs: Long = 0L,
)

// --- Offline Cache Snapshot ---

data class AppSnapshot(
    val regionId: String = Region.TATARSTAN.id,
    val syncedAtMs: Long = 0L,
    val profile: ProfilePayload = ProfilePayload(),
    val weekEvents: List<ScheduleEvent> = emptyList(),
    val marksByDate: List<DateMark> = emptyList(),
    val subjectMarks: List<SubjectMarks> = emptyList(),
    val homeworks: List<HomeworkItem> = emptyList(),
    val classRanking: List<RankMember> = emptyList(),
    val subjectRanking: List<SubjectRankItem> = emptyList(),
    val rankHistory: List<RankHistoryPoint> = emptyList(),
    val notifications: List<ServerNotification> = emptyList(),
    val visits: List<SchoolVisitDay> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val buffetMenu: List<BuffetItem> = emptyList(),
    val holidayDates: Map<String, String> = emptyMap(),
    val schoolDetails: SchoolDetails? = null,
    val classmates: List<ClassmateEntry> = emptyList(),
    val avatars: List<AvatarItem> = emptyList(),
    val upcomingEvents: List<ScheduleEvent> = emptyList(),
)
