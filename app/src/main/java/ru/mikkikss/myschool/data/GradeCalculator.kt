package ru.mikkikss.myschool.data

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

/**
 * Pure weighted grade calculator & goal/margin forecaster with natural Russian phrasing.
 */
object GradeCalculator {

    private const val EPS = 1e-6

    data class WeightedGrade(
        val value: Int,
        val weight: Int = 1,
        val isSimulated: Boolean = false,
    )

    data class GoalAdvice(
        val targetGrade: Int,
        val headline: String,
        val detail: String,
        val isAchieved: Boolean,
    )

    fun fromGradeItems(items: List<GradeItem>): List<WeightedGrade> =
        items.mapNotNull { item ->
            val numeric = item.value.trim().toIntOrNull() ?: return@mapNotNull null
            if (numeric in 1..5) WeightedGrade(numeric, item.weight.coerceAtLeast(1)) else null
        }

    fun normalizeThreshold(fraction: Float): Double =
        (round(fraction.coerceIn(0.45f, 0.75f) * 100.0) / 100.0)

    fun weightedAverage(grades: List<WeightedGrade>): Double {
        if (grades.isEmpty()) return 0.0
        var sum = 0.0
        var totalWeight = 0
        for (g in grades) {
            val w = g.weight.coerceAtLeast(1)
            sum += g.value * w
            totalWeight += w
        }
        return if (totalWeight == 0) 0.0 else sum / totalWeight
    }

    fun predictFinalGrade(average: Double, thresholdFraction: Float): Int {
        if (average <= 0.0) return 0
        val threshold = normalizeThreshold(thresholdFraction)
        val whole = floor(average + EPS).toInt()
        val frac = average - whole
        return if (frac + EPS >= threshold) (whole + 1).coerceIn(2, 5) else whole.coerceIn(2, 5)
    }

    fun formatAverage(average: Double): String =
        if (average <= 0.0) "—" else String.format(Locale.US, "%.2f", average)

    /**
     * How many grades of [gradeValue] (with [gradeWeight]) are needed to reach [targetGrade].
     * Returns 0 if already achieved, or null if mathematically unreachable (e.g. target > gradeValue).
     */
    fun gradesNeededForTarget(
        grades: List<WeightedGrade>,
        targetGrade: Int,
        thresholdFraction: Float,
        gradeValue: Int = 5,
        gradeWeight: Int = 1,
    ): Int? {
        if (targetGrade !in 3..5) return null
        val threshold = normalizeThreshold(thresholdFraction)
        val requiredAvg = (targetGrade - 1) + threshold
        val w = gradeWeight.coerceAtLeast(1)

        var sum = 0.0
        var totalW = 0
        for (g in grades) {
            val gw = g.weight.coerceAtLeast(1)
            sum += g.value * gw
            totalW += gw
        }
        if (totalW > 0 && sum / totalW + EPS >= requiredAvg) return 0
        if (gradeValue <= requiredAvg + EPS) return null

        val raw = (requiredAvg * totalW - sum) / (w * (gradeValue - requiredAvg))
        val count = ceil(raw - EPS).toInt().coerceAtLeast(1)
        return count.takeIf { it <= 50 }
    }

    /**
     * How many lower grades of [dropGradeValue] (with [dropGradeWeight]) a student can safely receive
     * while keeping [currentFinalGrade].
     */
    fun safetyMargin(
        grades: List<WeightedGrade>,
        currentFinalGrade: Int,
        thresholdFraction: Float,
        dropGradeValue: Int = currentFinalGrade - 1,
        dropGradeWeight: Int = 1,
    ): Int {
        if (grades.isEmpty() || currentFinalGrade !in 3..5) return 0
        if (dropGradeValue >= currentFinalGrade) return 0
        val threshold = normalizeThreshold(thresholdFraction)
        val minAvg = (currentFinalGrade - 1) + threshold
        val w = dropGradeWeight.coerceAtLeast(1)

        var sum = 0.0
        var totalW = 0
        for (g in grades) {
            val gw = g.weight.coerceAtLeast(1)
            sum += g.value * gw
            totalW += gw
        }
        if (totalW == 0 || sum / totalW + EPS < minAvg) return 0

        val raw = (sum - minAvg * totalW) / (w * (minAvg - dropGradeValue))
        return floor(raw + EPS).toInt().coerceAtLeast(0)
    }

    fun buildAdvice(
        grades: List<WeightedGrade>,
        thresholdFraction: Float,
        selectedWeight: Int = 1,
    ): GoalAdvice {
        if (grades.isEmpty()) {
            return GoalAdvice(
                targetGrade = 5,
                headline = "Пока нет оценок",
                detail = "Нажимай +5, +4, +3 или +2, чтобы прикинуть балл за четверть",
                isAchieved = false,
            )
        }
        val avg = weightedAverage(grades)
        val predicted = predictFinalGrade(avg, thresholdFraction)
        val wTag = if (selectedWeight > 1) " (×$selectedWeight)" else ""

        if (predicted >= 5) {
            val margin4 = safetyMargin(grades, 5, thresholdFraction, 4, selectedWeight)
            val margin3 = safetyMargin(grades, 5, thresholdFraction, 3, selectedWeight)
            val detail = if (margin4 > 0) {
                buildString {
                    append("Запас$wTag: можно ещё ${pluralGrade(margin4, 4)} — пятёрка сохранится")
                    if (margin3 == 0) append("\nТройка сразу снизит итог до 4")
                }
            } else {
                "Запаса нет$wTag: следующая четвёрка снизит итог до 4"
            }
            return GoalAdvice(
                targetGrade = 5,
                headline = "Отлично! Уже выходит пятёрка",
                detail = detail,
                isAchieved = true,
            )
        }

        val nextTarget = (predicted + 1).coerceAtMost(5)
        val needed5 = gradesNeededForTarget(grades, nextTarget, thresholdFraction, gradeValue = 5, gradeWeight = selectedWeight)
        val needed4 = if (nextTarget <= 4) {
            gradesNeededForTarget(grades, nextTarget, thresholdFraction, gradeValue = 4, gradeWeight = selectedWeight)
        } else null

        val weightSuffix = if (selectedWeight > 1) " весом ×$selectedWeight" else ""
        val headline = if (needed5 != null) {
            "До $nextTarget нужно получить ${pluralGrade(needed5, 5)}$weightSuffix"
        } else {
            "Сейчас выходит $predicted"
        }

        val lines = mutableListOf<String>()
        if (needed4 != null && needed4 != needed5) {
            lines += "Или ${pluralGrade(needed4, 4)}$weightSuffix"
        }
        if (predicted >= 3) {
            val dropVal = predicted - 1
            val safe = safetyMargin(grades, predicted, thresholdFraction, dropVal, selectedWeight)
            val safe2 = if (dropVal > 2) {
                safetyMargin(grades, predicted, thresholdFraction, 2, selectedWeight)
            } else safe
            lines += if (safe > 0) {
                val extra = if (dropVal == 3 && safe2 == 0) " • двойка снизит до 3" else ""
                "Запас$wTag: можно ещё ${pluralGrade(safe, dropVal)} — $predicted сохранится$extra"
            } else {
                if (dropVal == 3) {
                    "Запаса нет$wTag: следующая тройка или двойка снизит до 3"
                } else {
                    "Запаса нет$wTag: следующая двойка снизит до 2"
                }
            }
        }
        val detail = lines.joinToString("\n").ifBlank {
            "Добавь будущие оценки ниже, чтобы проверить прогноз"
        }

        return GoalAdvice(
            targetGrade = nextTarget,
            headline = headline,
            detail = detail,
            isAchieved = false,
        )
    }

    fun pluralGrade(count: Int, grade: Int): String {
        val m100 = count % 100
        val m10 = count % 10
        val (one, few, many) = when (grade) {
            5 -> Triple("пятёрку", "пятёрки", "пятёрок")
            4 -> Triple("четвёрку", "четвёрки", "четвёрок")
            3 -> Triple("тройку", "тройки", "троек")
            else -> Triple("двойку", "двойки", "двоек")
        }
        val word = when {
            m100 in 11..14 -> many
            m10 == 1 -> one
            m10 in 2..4 -> few
            else -> many
        }
        return "$count $word"
    }
}
