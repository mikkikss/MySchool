package ru.mikkikss.myschool.data

import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val publishedAt: String,
    val apkSizeBytes: Long = 0L,
)

object AppUpdateChecker {
    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/mikkikss/MySchool/releases/latest"
    private val gson = Gson()
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Parses a version string like "v2.7.0", "2.6.5-test", or "2.10" into integer components.
     */
    fun parseSemverParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split('.').mapNotNull { it.trim().toIntOrNull() }
    }

    /**
     * Returns true strictly when [remoteTag] represents a newer release than [currentVersion].
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseSemverParts(remoteTag)
        val current = parseSemverParts(currentVersion)
        if (remote.isEmpty() || current.isEmpty()) return false
        val maxLen = maxOf(remote.size, current.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    fun parseReleaseJson(body: String, currentVersion: String): AppUpdateInfo? {
        val obj = runCatching { gson.fromJson(body, JsonObject::class.java) }.getOrNull() ?: return null
        val isDraft = obj.get("draft")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false
        val isPre = obj.get("prerelease")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false
        if (isDraft || isPre) return null

        val tag = obj.get("tag_name")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
        if (tag.isBlank() || !isNewerVersion(tag, currentVersion)) return null

        val htmlUrl = obj.get("html_url")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
            ?.takeIf { it.startsWith("https://") }
            ?: "https://github.com/mikkikss/MySchool/releases/latest"

        var apkUrl: String? = null
        var apkSize = 0L
        val assets = obj.get("assets")?.takeIf { it.isJsonArray }?.asJsonArray
        if (assets != null) {
            for (el in assets) {
                if (!el.isJsonObject) continue
                val asset = el.asJsonObject
                val name = asset.get("name")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                val dl = asset.get("browser_download_url")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                if (name.endsWith(".apk", ignoreCase = true) && !dl.isNullOrBlank() && dl.startsWith("https://")) {
                    apkUrl = dl
                    apkSize = asset.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L
                    break
                }
            }
        }

        val title = obj.get("name")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty().ifBlank { tag }
        val notes = obj.get("body")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
        val published = obj.get("published_at")?.takeIf { it.isJsonPrimitive }?.asString?.take(10).orEmpty()

        return AppUpdateInfo(
            tagName = tag,
            versionName = tag.removePrefix("v").removePrefix("V"),
            title = title,
            releaseNotes = notes,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            publishedAt = published,
            apkSizeBytes = apkSize,
        )
    }

    /**
     * Converts Markdown release notes into clean, readable plain text for the in-app update dialog.
     */
    fun cleanReleaseNotes(raw: String): String {
        if (raw.isBlank()) return ""
        return raw.lines()
            .map { line ->
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("### ") -> trimmed.removePrefix("### ").trim()
                    trimmed.startsWith("## ") -> trimmed.removePrefix("## ").trim()
                    trimmed.startsWith("# ") -> trimmed.removePrefix("# ").trim()
                    trimmed.startsWith("- ") -> "• " + trimmed.removePrefix("- ").trim()
                    trimmed.startsWith("* ") -> "• " + trimmed.removePrefix("* ").trim()
                    else -> trimmed
                }
                    .replace("**", "")
                    .replace("`", "")
            }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    suspend fun checkLatestRelease(currentVersion: String): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MySchool-M3/$currentVersion")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("GitHub API вернул HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                parseReleaseJson(body, currentVersion)
            }
        }
    }
}

enum class HomeworkFilterMode(val label: String) {
    ALL("Все"),
    PENDING("Осталось"),
    DONE("Выполнено"),
    WITH_MATERIALS("С материалами"),
}

object HomeworkFilterHelper {
    fun filter(
        items: List<HomeworkItem>,
        mode: HomeworkFilterMode,
        query: String,
        isDoneProvider: (HomeworkItem) -> Boolean,
    ): List<HomeworkItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        return items.filter { hw ->
            val done = isDoneProvider(hw)
            val hasMats = hw.materials.isNotEmpty() || hw.attachments.isNotEmpty()
            val matchesMode = when (mode) {
                HomeworkFilterMode.ALL -> true
                HomeworkFilterMode.PENDING -> !done
                HomeworkFilterMode.DONE -> done
                HomeworkFilterMode.WITH_MATERIALS -> hasMats
            }
            val matchesQuery = q.isEmpty() ||
                hw.subjectName.lowercase(Locale.ROOT).contains(q) ||
                hw.description.lowercase(Locale.ROOT).contains(q) ||
                hw.homework.lowercase(Locale.ROOT).contains(q)
            matchesMode && matchesQuery
        }
    }
}

data class PeriodMarksSummary(
    val totalMarks: Int,
    val countByGrade: Map<Int, Int>,
    val overallAvg: Double,
    val bestSubject: Pair<String, Double>?,
    val focusSubject: Pair<String, Double>?,
)

object MarksAnalytics {
    fun summarizePeriod(
        rows: List<Pair<SubjectMarks, SubjectPeriod>>,
    ): PeriodMarksSummary {
        val counts = mutableMapOf(5 to 0, 4 to 0, 3 to 0, 2 to 0)
        var totalMarks = 0
        val subjAverages = mutableListOf<Pair<String, Double>>()

        for ((subj, period) in rows) {
            val weighted = GradeCalculator.fromGradeItems(period.marks)
            for (g in weighted) {
                if (g.value in 2..5) {
                    counts[g.value] = (counts[g.value] ?: 0) + 1
                    totalMarks++
                }
            }
            val avg = if (weighted.isNotEmpty()) {
                GradeCalculator.weightedAverage(weighted)
            } else {
                period.value.replace(',', '.').toDoubleOrNull() ?: 0.0
            }
            if (avg > 0.0) {
                subjAverages += subj.subjectName to avg
            }
        }

        val overallAvg = if (subjAverages.isNotEmpty()) subjAverages.map { it.second }.average() else 0.0
        val best = subjAverages.maxByOrNull { it.second }
        val focus = subjAverages.minByOrNull { it.second }?.takeIf { subjAverages.size > 1 && it.second < 4.5 }
        return PeriodMarksSummary(
            totalMarks = totalMarks,
            countByGrade = counts,
            overallAvg = overallAvg,
            bestSubject = best,
            focusSubject = focus,
        )
    }

    fun filterDateMarks(
        marks: List<DateMark>,
        gradeFilter: Int?,
        query: String,
    ): List<DateMark> {
        val q = query.trim().lowercase(Locale.ROOT)
        return marks.filter { m ->
            val matchesGrade = gradeFilter == null || m.value.trim().toIntOrNull() == gradeFilter
            val matchesQuery = q.isEmpty() ||
                m.subjectName.lowercase(Locale.ROOT).contains(q) ||
                m.controlFormName.lowercase(Locale.ROOT).contains(q) ||
                m.comment.orEmpty().lowercase(Locale.ROOT).contains(q)
            matchesGrade && matchesQuery
        }
    }
}

object ShareReportFormatter {
    fun formatGradesReport(
        periodTitle: String,
        rows: List<Pair<SubjectMarks, SubjectPeriod>>,
        threshold: Float,
    ): String = buildString {
        append("Оценки")
        if (periodTitle.isNotBlank()) append(" • $periodTitle")
        append("\n")
        val summary = MarksAnalytics.summarizePeriod(rows)
        if (summary.overallAvg > 0.0) {
            append("Средний балл: ${GradeCalculator.formatAverage(summary.overallAvg)}")
            if (summary.totalMarks > 0) append(" (${summary.totalMarks} оценок)")
            append("\n")
        }
        append("\n")
        rows.forEach { (subj, period) ->
            val weighted = GradeCalculator.fromGradeItems(period.marks)
            val avg = if (weighted.isNotEmpty()) GradeCalculator.weightedAverage(weighted)
            else period.value.replace(',', '.').toDoubleOrNull() ?: 0.0
            val fixed = period.fixedValue?.takeIf { it.isNotBlank() }
            val pred = GradeCalculator.predictFinalGrade(avg, threshold).takeIf { it > 0 }?.let { "≈$it" }
            val marksStr = period.marks.joinToString(" ") { g ->
                if (g.weight > 1) "${g.value}(×${g.weight})" else g.value
            }
            append("${subj.subjectName}: ")
            if (avg > 0.0) append(GradeCalculator.formatAverage(avg))
            if (fixed != null) append(" [$fixed]")
            else if (pred != null) append(" [$pred]")
            if (marksStr.isNotBlank()) append(" — $marksStr")
            append("\n")
        }
    }.trim()

    fun formatDayScheduleReport(
        date: LocalDate,
        lessons: List<Triple<String, String, String>>, // (timeRange, subject, extra)
    ): String = buildString {
        append("Расписание на ${DateUtils.humanDay(date)} (${DateUtils.weekday(date)})\n\n")
        if (lessons.isEmpty()) {
            append("Уроков нет")
        } else {
            lessons.forEachIndexed { idx, (time, subj, extra) ->
                append("${idx + 1}. ")
                if (time.isNotBlank()) append("$time — ")
                append(subj)
                if (extra.isNotBlank()) append(" ($extra)")
                append("\n")
            }
        }
    }.trim()
}

object LessonTimeHelper {
    /**
     * Computes a compact Russian countdown pill for today's lesson card:
     * e.g. "идёт • 12 мин" while in progress, or "через 8 мин" when starting within 90 minutes.
     */
    fun liveBadge(startHm: String, endHm: String, now: LocalTime = LocalTime.now()): Pair<String, Boolean>? {
        val s = runCatching { LocalTime.parse(startHm.trim().padStart(5, '0')) }.getOrNull() ?: return null
        val e = runCatching { LocalTime.parse(endHm.trim().padStart(5, '0')) }.getOrNull() ?: return null
        return when {
            !now.isBefore(s) && !now.isAfter(e) -> {
                val left = ChronoUnit.MINUTES.between(now, e).toInt().coerceAtLeast(1)
                "идёт • $left мин" to true
            }
            now.isBefore(s) -> {
                val wait = ChronoUnit.MINUTES.between(now, s).toInt()
                if (wait in 1..90) "через $wait мин" to false else null
            }
            else -> null
        }
    }
}

data class HolidayRange(
    val title: String,
    val start: LocalDate,
    val end: LocalDate,
) {
    val daysCount: Int get() = (ChronoUnit.DAYS.between(start, end).toInt() + 1).coerceAtLeast(1)
}

object HolidayRangeHelper {
    /**
     * Groups individual ISO holiday dates ("2026-12-31" -> "Зимние каникулы") into contiguous
     * ranges so the user sees clean spans like "31 дек — 10 янв • Зимние каникулы".
     */
    fun groupRanges(holidayDates: Map<String, String>): List<HolidayRange> {
        val parsed = holidayDates.entries
            .mapNotNull { (iso, label) ->
                val d = DateUtils.parseIsoDate(iso) ?: return@mapNotNull null
                val title = label.trim().ifBlank { "Каникулы" }
                d to title
            }
            .sortedBy { it.first }
        if (parsed.isEmpty()) return emptyList()

        val out = mutableListOf<HolidayRange>()
        var curStart = parsed[0].first
        var curEnd = parsed[0].first
        var curTitle = parsed[0].second

        for (i in 1 until parsed.size) {
            val (d, title) = parsed[i]
            val contiguous = d == curEnd.plusDays(1)
            val sameGroup = title.equals(curTitle, ignoreCase = true) ||
                (title.contains("каникул", true) && curTitle.contains("каникул", true))
            if (contiguous && sameGroup) {
                curEnd = d
                if (curTitle.equals("Каникулы", true) && !title.equals("Каникулы", true)) {
                    curTitle = title
                }
            } else {
                out += HolidayRange(curTitle, curStart, curEnd)
                curStart = d
                curEnd = d
                curTitle = title
            }
        }
        out += HolidayRange(curTitle, curStart, curEnd)
        return out
    }
}

object FinalsReportFormatter {
    fun formatFinalsReport(
        rows: List<Triple<String, List<String>, String>>, // (subjectName, quarterMarks, yearMark)
        yearAvg: Double,
    ): String = buildString {
        append("Итоговые оценки за год")
        if (yearAvg > 0.0) append(" • ср. ${GradeCalculator.formatAverage(yearAvg)}")
        append("\n\n")
        rows.forEach { (subj, quarters, year) ->
            val qStr = quarters.mapIndexedNotNull { idx, v ->
                if (v.isBlank()) null else "${idx + 1}ч:$v"
            }.joinToString(" ")
            append("$subj: ")
            if (year.isNotBlank()) append("год $year")
            if (qStr.isNotBlank()) {
                if (year.isNotBlank()) append(" (")
                append(qStr)
                if (year.isNotBlank()) append(")")
            }
            append("\n")
        }
    }.trim()
}

object ScheduleNavigationHelper {
    fun weekPageForDayPage(dayPage: Int, dayCenter: Int, weekCenter: Int): Int =
        weekCenter + Math.floorDiv(dayPage - dayCenter, 7)

    fun shouldAnimateJump(currentPage: Int, targetPage: Int, maxAnimatedDistance: Int = 2): Boolean =
        kotlin.math.abs(targetPage - currentPage) in 1..maxAnimatedDistance

    fun headerMonthDate(visibleWeekMonday: LocalDate, selectedDate: LocalDate): LocalDate =
        if (DateUtils.mondayOf(selectedDate) == visibleWeekMonday) selectedDate else visibleWeekMonday.plusDays(3)
}

object FestiveSeason {
    fun isWinterHolidayWindow(date: LocalDate = DateUtils.today()): Boolean =
        (date.monthValue == 12 && date.dayOfMonth >= 15) ||
            (date.monthValue == 1 && date.dayOfMonth <= 15)

    fun isFestiveActive(
        mode: FestiveThemeMode,
        date: LocalDate = DateUtils.today(),
    ): Boolean = when (mode) {
        FestiveThemeMode.ON -> true
        FestiveThemeMode.OFF -> false
        FestiveThemeMode.AUTO -> isWinterHolidayWindow(date)
    }

    fun greetingCopy(date: LocalDate = DateUtils.today()): Pair<String, String> = when (date.monthValue) {
        1 -> "С Новым ${date.year} годом!" to "Пусть оценки радуют, а каникулы пройдут отлично"
        12 -> {
            val nextYear = date.year + 1
            val daysLeft = ChronoUnit.DAYS.between(date, LocalDate.of(nextYear, 1, 1)).toInt().coerceAtLeast(1)
            "Скоро Новый $nextYear год" to "До праздника осталось $daysLeft дн. • зимний режим включён"
        }
        else -> "Зимнее настроение" to "Новогоднее оформление активно в настройках"
    }
}

