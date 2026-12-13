package ru.mikkikss.myschool

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mikkikss.myschool.data.GradeCalculator
import ru.mikkikss.myschool.data.GradeCalculator.WeightedGrade
import ru.mikkikss.myschool.data.RankMember
import ru.mikkikss.myschool.data.Region

class GradeCalculatorTest {

    @Test
    fun weightedAverageCalculatesCorrectly() {
        val grades = listOf(WeightedGrade(5, 2), WeightedGrade(4, 1))
        assertEquals(4.6666, GradeCalculator.weightedAverage(grades), 0.001)
    }

    @Test
    fun thresholdBoundaryRoundsUpAtExactThreshold() {
        assertEquals(5, GradeCalculator.predictFinalGrade(4.55, 0.55f))
        assertEquals(4, GradeCalculator.predictFinalGrade(4.54, 0.55f))
        assertEquals(5, GradeCalculator.predictFinalGrade(4.60, 0.60f))
        assertEquals(4, GradeCalculator.predictFinalGrade(4.59, 0.60f))
    }

    @Test
    fun gradesNeededForFiveCalculatesAccurately() {
        // Two 4s -> avg 4.00. To reach 4.55 with 5s: (8 + 5n)/(2 + n) >= 4.55 => 0.45n >= 1.1 => n = 3
        val grades = listOf(WeightedGrade(4, 1), WeightedGrade(4, 1))
        assertEquals(3, GradeCalculator.gradesNeededForTarget(grades, 5, 0.55f, gradeValue = 5, gradeWeight = 1))
        // With weight 2: n = 2
        assertEquals(2, GradeCalculator.gradesNeededForTarget(grades, 5, 0.55f, gradeValue = 5, gradeWeight = 2))
    }

    @Test
    fun impossibleTargetReturnsNull() {
        val grades = listOf(WeightedGrade(3, 1))
        assertNull(GradeCalculator.gradesNeededForTarget(grades, 5, 0.55f, gradeValue = 4))
    }

    @Test
    fun safetyMarginPreservesFive() {
        // Three 5s (sum=15, w=3), threshold 0.60 -> min avg 4.60
        // With 2 fours: (15 + 8)/5 = 4.60 >= 4.60 -> safe for 2 fours!
        val grades = listOf(WeightedGrade(5), WeightedGrade(5), WeightedGrade(5))
        assertEquals(2, GradeCalculator.safetyMargin(grades, 5, 0.60f, 4))
    }

    @Test
    fun russianAdvicePluralsAreNatural() {
        val grades = listOf(WeightedGrade(5), WeightedGrade(5), WeightedGrade(5))
        val advice = GradeCalculator.buildAdvice(grades, 0.60f)
        assertTrue(advice.isAchieved)
        assertTrue(advice.detail.contains("2 четвёрки"))
    }

    @Test
    fun allTwelveRegionsResolveByIssuer() {
        assertEquals(12, Region.entries.size)
        assertEquals(Region.TATARSTAN, Region.matchByIssuer("https://ms-edu.tatar.ru"))
        assertEquals(Region.TYUMEN, Region.matchByIssuer("https://myschool.72to.ru"))
        assertEquals(Region.MURMANSK, Region.matchByIssuer("https://edu.mso51.ru"))
    }

    @Test
    fun monthlyAndYearlyRanksParseIndependently() {
        val json = """
            {
              "personId": "p-1",
              "rank": {
                "averageMarkFive": 4.01,
                "rankPlace": 11,
                "trend": "NONE",
                "averageMarkFive30": 4.16,
                "rankPlace30": 6,
                "trend30": "UP"
              }
            }
        """.trimIndent()
        val parsed = Gson().fromJson(json, RankMember::class.java)
        assertTrue(parsed.rank.hasMonthly)
        assertTrue(parsed.rank.hasYearly)
        assertEquals(11, parsed.rank.place(monthly = false))
        assertEquals(4.01, parsed.rank.average(monthly = false), 0.001)
        assertEquals(6, parsed.rank.place(monthly = true))
        assertEquals(4.16, parsed.rank.average(monthly = true), 0.001)
        assertEquals("UP", parsed.rank.trendFor(monthly = true))

        val yearOnly = Gson().fromJson("""{"personId":"p-2","rank":{"averageMarkFive":4.5,"rankPlace":2}}""", RankMember::class.java)
        assertFalse(yearOnly.rank.hasMonthly)
        assertTrue(yearOnly.rank.hasYearly)
    }
}
