package ru.mikkikss.myschool.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object DateUtils {
    private val RU = Locale.forLanguageTag("ru-RU")
    private val ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE
    private val HUMAN_DAY = DateTimeFormatter.ofPattern("d MMMM", RU)
    private val SHORT_DAY = DateTimeFormatter.ofPattern("d MMM", RU)
    private val WEEKDAY = DateTimeFormatter.ofPattern("EEEE", RU)
    private val MONTH_NAME = DateTimeFormatter.ofPattern("LLLL", RU)
    private val SHORT_MONTH_YEAR = DateTimeFormatter.ofPattern("LLL yyyy", RU)
    private val TIME_HM = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val HUMAN_DATE_TIME = DateTimeFormatter.ofPattern("dd MMM 'в' HH:mm", RU)

    fun today(): LocalDate = LocalDate.now()

    fun formatIso(date: LocalDate): String = date.format(ISO_DATE)

    fun parseIsoDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw.take(10), ISO_DATE) }.getOrNull()
    }

    fun parseDateTime(raw: String?): LocalDateTime? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
        }.getOrElse {
            runCatching { LocalDateTime.parse(raw.take(19)) }.getOrNull()
        }
    }

    fun mondayOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun daysBetweenToday(date: LocalDate): Int =
        ChronoUnit.DAYS.between(today(), date).toInt()

    fun humanDayUpper(date: LocalDate): String =
        date.format(HUMAN_DAY).uppercase(RU)

    fun humanDay(date: LocalDate): String =
        date.format(HUMAN_DAY)

    fun shortDay(date: LocalDate): String =
        date.format(SHORT_DAY)

    fun weekday(date: LocalDate): String =
        date.format(WEEKDAY).lowercase(RU)

    fun relativeDaySubtitle(date: LocalDate): String = when (daysBetweenToday(date)) {
        0 -> "сегодня"
        1 -> "завтра"
        -1 -> "вчера"
        else -> weekday(date)
    }

    fun monthTitle(date: LocalDate): String =
        date.format(MONTH_NAME).replaceFirstChar { it.uppercaseChar() }

    fun monthTitleAdaptive(date: LocalDate, referenceYear: Int = today().year): String =
        if (date.year != referenceYear) {
            date.format(SHORT_MONTH_YEAR).replaceFirstChar { it.uppercaseChar() }
        } else {
            monthTitle(date)
        }

    fun timeFromIso(raw: String?): String =
        parseDateTime(raw)?.format(TIME_HM) ?: raw?.substringAfter('T', "")?.take(5).orEmpty()

    fun epochMillis(raw: String?): Long =
        parseDateTime(raw)?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: 0L

    fun formatSyncTime(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val dt = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDateTime()
        return dt.format(TIME_HM)
    }

    fun formatShortDateTime(raw: String?): String? =
        parseDateTime(raw)?.format(HUMAN_DATE_TIME)

    fun formatHomeworkTimestamp(createdAt: String?, updatedAt: String?): String? {
        val c = parseDateTime(createdAt) ?: return null
        val cStr = c.format(HUMAN_DATE_TIME)
        val u = parseDateTime(updatedAt)
        return if (u != null && kotlin.math.abs(ChronoUnit.SECONDS.between(c, u)) > 60) {
            "Задано $cStr • обновлено ${u.format(HUMAN_DATE_TIME)}"
        } else {
            "Задание добавлено $cStr"
        }
    }

    fun formatMaterialsCount(count: Int): String {
        val m100 = count % 100
        val m10 = count % 10
        val word = when {
            m100 in 11..14 -> "материалов"
            m10 == 1 -> "материал"
            m10 in 2..4 -> "материала"
            else -> "материалов"
        }
        return "$count $word к ДЗ"
    }
}
