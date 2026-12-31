package ru.mikkikss.myschool

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mikkikss.myschool.data.CustomLesson
import ru.mikkikss.myschool.data.DateMark
import ru.mikkikss.myschool.data.EventMark
import ru.mikkikss.myschool.data.GradeCalculator
import ru.mikkikss.myschool.data.GradeCalculator.WeightedGrade
import ru.mikkikss.myschool.data.LocalOcrProfile
import ru.mikkikss.myschool.data.LocalScheduleOcrEngine
import ru.mikkikss.myschool.data.MarkDetails
import ru.mikkikss.myschool.data.PhotoScheduleParser
import ru.mikkikss.myschool.data.RankMember
import ru.mikkikss.myschool.data.Region
import ru.mikkikss.myschool.data.ScheduleEvent
import ru.mikkikss.myschool.widget.WidgetScheduleResolver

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

        // Real English 3.67 -> +3 -> 3.62 case at threshold x.60
        val eng = listOf(5, 5, 5, 2, 3, 4, 3, 3, 3, 4, 3, 4).map { WeightedGrade(it) }
        assertEquals(4.0 / 12.0 + 3.3333333333, GradeCalculator.weightedAverage(eng), 0.001)
        val adv1 = GradeCalculator.buildAdvice(eng, 0.60f)
        assertTrue(adv1.detail.contains("можно ещё 1 тройку"))
        assertTrue(adv1.detail.contains("двойка снизит до 3"))

        // Weight x2 leaves 0 threes safe at 3.67
        assertEquals(0, GradeCalculator.safetyMargin(eng, 4, 0.60f, dropGradeValue = 3, dropGradeWeight = 2))
        val adv1W2 = GradeCalculator.buildAdvice(eng, 0.60f, selectedWeight = 2)
        assertTrue(adv1W2.detail.contains("Запаса нет (×2)"))

        val engPlus3 = eng + WeightedGrade(3)
        val adv2 = GradeCalculator.buildAdvice(engPlus3, 0.60f)
        assertTrue(adv2.detail.contains("Запаса нет"))
        assertTrue(adv2.detail.contains("снизит до 3"))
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

    @Test
    fun photoScheduleTextAndAiJsonParseAccurately() {
        val chatText = """
            Расписание на 14.12.2026
            0. Разговоры о важном
            2. УК ИГ 174
            3) Физика каб. 318
            4. Рус.яз (326)
            5. Физ-ра
            6. Литер 326
        """.trimIndent()
        val parsed = PhotoScheduleParser.parseFromText(chatText, "2026-12-01")
        assertEquals("2026-12-14", parsed.dateIso)
        assertEquals(6, parsed.lessons.size)
        assertEquals("Физика", parsed.lessons[2].subject)
        assertEquals("318", parsed.lessons[2].room)
        assertEquals("10:00", parsed.lessons[2].startTime)
        assertEquals("Русский язык", parsed.lessons[3].subject)
        assertEquals("326", parsed.lessons[3].room)
        assertEquals("Физкультура", parsed.lessons[4].subject)

        val aiJson = """
            ```json
            {"date":"2026-12-14","lessons":[{"number":0,"start":"07:55","end":"08:10","subject":"Разговоры о важном","room":""},{"number":1,"start":"08:15","end":"08:55","subject":"","room":""},{"number":2,"start":"09:05","end":"09:45","subject":"УК ИГ","room":"174"},{"number":3,"start":"10:00","end":"10:40","subject":"Физика","room":"318"},{"number":5,"start":"11:45","end":"12:25","subject":"Физ-ра","room":"С"}]}
            ```
        """.trimIndent()
        val aiParsed = PhotoScheduleParser.parseAiJsonPayload(aiJson, "2026-12-01")
        assertEquals("2026-12-14", aiParsed.dateIso)
        assertEquals(4, aiParsed.lessons.size)
        assertEquals("174", aiParsed.lessons[1].room)
        assertEquals("Спортзал", aiParsed.lessons[3].room)
        assertEquals("Спортзал", PhotoScheduleParser.formatRoomLabel("Спортзал"))
        assertEquals("каб. 318", PhotoScheduleParser.formatRoomLabel("318"))

        val matched = PhotoScheduleParser.matchDiaryEvent(
            parsed.lessons[3],
            listOf(ScheduleEvent(id = 42L, subjectName = "Русский язык", startAt = "2026-12-14T10:55:00")),
        )
        assertEquals(42L, matched?.id)
    }

    @Test
    fun aiEndpointDetectionNormalizesProvidersAndUrls() {
        val gem = PhotoScheduleParser.resolveEndpoint("AIzaSyDummyKey123", "")
        assertEquals("Google Gemini", gem.providerName)
        assertTrue(gem.isGeminiNative)

        val or = PhotoScheduleParser.resolveEndpoint("sk-or-v1-abc", "")
        assertEquals("OpenRouter", or.providerName)
        assertFalse(or.isGeminiNative)
        assertEquals("https://openrouter.ai/api/v1", or.baseUrl)

        val custom = PhotoScheduleParser.resolveEndpoint("sk-123", "api.proxyapi.ru/openai/v1/chat/completions")
        assertEquals("ProxyAPI", custom.providerName)
        assertEquals("https://api.proxyapi.ru/openai/v1", custom.baseUrl)
        assertFalse(custom.isGeminiNative)

        assertTrue(PhotoScheduleParser.isLikelyVisionModel("google/gemini-2.5-flash"))
        assertTrue(PhotoScheduleParser.isLikelyVisionModel("meta-llama/llama-4-scout-17b-16e-instruct"))
        assertFalse(PhotoScheduleParser.isLikelyVisionModel("text-embedding-3-large"))
    }

    @Test
    fun markClassResultsAndActivityTopicParseAccurately() {
        val json = """
            {
              "id": 2424114085,
              "value": "5",
              "weight": 1,
              "control_form_name": "Домашнее задание",
              "created_at": "2026-12-15T18:19:00",
              "date": "2026-12-15",
              "activity": {
                "schedule_item_id": 449543990,
                "lesson_topic": "Средства визуализации данных\n\n"
              },
              "class_results": {
                "total_students": 15,
                "marks_distributions": [
                  {
                    "percentage_of_students": 27,
                    "number_of_students": 4,
                    "mark_value": { "five": 4, "origin": null }
                  },
                  {
                    "percentage_of_students": 73,
                    "number_of_students": 11,
                    "mark_value": { "five": 5, "origin": null }
                  }
                ]
              }
            }
        """.trimIndent()
        val parsed = Gson().fromJson(json, MarkDetails::class.java)
        assertEquals("Средства визуализации данных", parsed.resolvedTopic)
        val cr = parsed.classResults!!
        assertEquals(15, cr.resolvedTotalStudents)
        assertEquals(2, cr.sortedDistributions.size)
        assertEquals("5", cr.sortedDistributions[0].displayLabel)
        assertEquals(11, cr.sortedDistributions[0].numberOfStudents)
        assertEquals(73, cr.sortedDistributions[0].resolvedPercentage(15))
        assertEquals("4", cr.sortedDistributions[1].displayLabel)
        assertEquals((11 * 5.0 + 4 * 4.0) / 15.0, cr.classAverage, 0.001)
    }

    @Test
    fun widgetSubjectFormattingFixesCasingAndLongNames() {
        assertEquals("Английский", WidgetScheduleResolver.formatWidgetSubject("английский"))
        assertEquals("Английский", WidgetScheduleResolver.formatWidgetSubject("Иностранный (английский) язык"))
        assertEquals("ОБЗР", WidgetScheduleResolver.formatWidgetSubject("Основы безопасности и защиты Родины"))
        assertEquals("Татарский", WidgetScheduleResolver.formatWidgetSubject("Государственный (татарский) язык Республики Татарстан"))
        assertEquals("Химия", WidgetScheduleResolver.formatWidgetSubject("химия"))
        assertEquals("Труд", WidgetScheduleResolver.formatWidgetSubject("Труд (технология)"))
        assertEquals("ОГЭ математика", WidgetScheduleResolver.formatWidgetSubject("Пробный ОГЭ математика"))
    }

    @Test
    fun aiParserBackfillsMergedSpansAndSplitsEmbeddedRooms() {
        val (s1, r1) = PhotoScheduleParser.splitMergedSubjectAndRoom("Род.яз 247,248,103,315,218,биб,331", "")
        assertEquals("Родной язык", s1)
        assertEquals("247,248,103,315,218,биб,331", r1)

        val (s2, r2) = PhotoScheduleParser.splitMergedSubjectAndRoom("Род.лит247,248,103,218,313", "")
        assertEquals("Родная литература", s2)
        assertEquals("247,248,103,218,313", r2)

        val aiJson = """
            {
              "date": "2026-12-16",
              "class_found": "9А",
              "merged_spans": [
                {
                  "rows": [1, 2],
                  "classes": "9А-9И",
                  "covers_target": true,
                  "subject": "Пробный ОГЭ математика 316, 318, 340, 315, 1к",
                  "room": ""
                },
                {
                  "rows": [5],
                  "classes": "9А-9И",
                  "covers_target": true,
                  "subject": "Род.яз 247,248,103,315,218,биб,331",
                  "room": ""
                }
              ],
              "lessons": [
                {"number": 1, "start": "08:00", "end": "08:40", "subject": "", "room": ""},
                {"number": 2, "start": "08:50", "end": "09:30", "subject": "", "room": ""},
                {"number": 3, "start": "09:45", "end": "10:25", "subject": "Рус.яз", "room": "326"},
                {"number": 5, "start": "11:30", "end": "12:30", "subject": "", "room": ""}
              ]
            }
        """.trimIndent()
        val parsed = PhotoScheduleParser.parseAiJsonPayload(aiJson, "2026-12-15")
        assertEquals("2026-12-16", parsed.dateIso)
        assertEquals(4, parsed.lessons.size)
        assertEquals(1, parsed.lessons[0].number)
        assertEquals("08:00", parsed.lessons[0].startTime)
        assertEquals("Пробный ОГЭ математика", parsed.lessons[0].subject)
        assertEquals("316, 318, 340, 315, 1к", parsed.lessons[0].room)
        assertEquals(2, parsed.lessons[1].number)
        assertEquals("Пробный ОГЭ математика", parsed.lessons[1].subject)
        assertEquals("Русский язык", parsed.lessons[2].subject)
        assertEquals(5, parsed.lessons[3].number)
        assertEquals("11:30", parsed.lessons[3].startTime)
        assertEquals("12:30", parsed.lessons[3].endTime)
        assertEquals("Родной язык", parsed.lessons[3].subject)
        assertEquals("247,248,103,315,218,биб,331", parsed.lessons[3].room)
    }

    @Test
    fun photoSubjectsMatchPeAndCompoundSubgroupsAndEventMarkAlternates() {
        assertTrue(PhotoScheduleParser.subjectsMatch("Физкультура", "Физическая культура"))
        assertTrue(PhotoScheduleParser.subjectsMatch("Физ-ра", "Физическая культура"))
        assertFalse(PhotoScheduleParser.subjectsMatch("Физкультура", "Физика"))
        assertFalse(PhotoScheduleParser.subjectsMatch("Физика", "Физическая культура"))
        assertTrue(PhotoScheduleParser.subjectsMatch("Ин.яз / Информатика", "Информатика"))
        assertTrue(PhotoScheduleParser.subjectsMatch("Ин.яз / Информатика", "Иностранный (английский) язык"))
        assertTrue(PhotoScheduleParser.subjectsMatch("Родной язык", "Государственный (татарский) язык Республики Татарстан"))

        val peLesson = CustomLesson(5, "11:45", "12:25", "Физкультура", "Спортзал")
        val peEvent = ScheduleEvent(
            id = 77L,
            subjectId = 9L,
            subjectName = "Физическая культура",
            startAt = "2026-12-15T11:45:00",
            marks = listOf(EventMark(id = 555L, value = "5", weight = 1)),
        )
        val matched = PhotoScheduleParser.matchDayLessons(listOf(peLesson), listOf(peEvent))
        assertEquals(77L, matched[0]?.id)
        assertEquals("5", matched[0]?.marks?.firstOrNull()?.value)

        val altMark = Gson().fromJson("""{"mark_id":987654,"value":"5","weight":2}""", EventMark::class.java)
        assertEquals(987654L, altMark.id)
    }

    @Test
    fun dateMarkPlacedVsLessonDateSortingWorks() {
        val retroactive = Gson().fromJson(
            """{"id":1,"value":"5","subject_name":"Физика","date":"2026-12-05","created_at":"2026-12-15T18:10:00","updated_at":"2026-12-15T18:10:00"}""",
            DateMark::class.java,
        )
        val regular = Gson().fromJson(
            """{"id":2,"value":"4","subject_name":"Алгебра","date":"2026-12-15","created_at":"2026-12-15T10:30:00"}""",
            DateMark::class.java,
        )
        val updatedLater = Gson().fromJson(
            """{"id":3,"value":"5","subject_name":"Химия","date":"2026-12-10","created_at":"2026-12-10T12:00:00","updated_at":"2026-12-15T19:05:00"}""",
            DateMark::class.java,
        )

        assertEquals("2026-12-15", retroactive.placedDateIso)
        assertEquals("18:10", retroactive.placedTimeText)
        assertFalse(retroactive.wasUpdatedAfterCreation)

        assertTrue(updatedLater.wasUpdatedAfterCreation)
        assertEquals("2026-12-15", updatedLater.placedDateIso)
        assertEquals("19:05", updatedLater.placedTimeText)

        val byPlaced = listOf(regular, retroactive, updatedLater).sortedByDescending { it.placedSortMillis }
        assertEquals(listOf(3L, 1L, 2L), byPlaced.map { it.id })

        val byLesson = listOf(regular, retroactive, updatedLater).sortedByDescending { it.lessonDate }
        assertEquals(listOf(2L, 3L, 1L), byLesson.map { it.id })
    }

    @Test
    fun localOcrCleanupAndControlWorkLabelsWork() {
        assertEquals("УК ИГ", LocalScheduleOcrEngine.cleanOcrSubject("YKHT"))
        assertEquals("Физкультура", LocalScheduleOcrEngine.cleanOcrSubject("\u03A6mpa", isMaroonCell = true))
        assertEquals("Литература", LocalScheduleOcrEngine.cleanOcrSubject("Lurep"))
        assertEquals("Английский язык", LocalScheduleOcrEngine.cleanOcrSubject("Hn."))
        assertEquals("Ин.яз / Информатика", LocalScheduleOcrEngine.cleanOcrSubject("Hn/Hnф"))
        assertEquals("Химия", LocalScheduleOcrEngine.cleanOcrSubject("Xмя"))
        assertEquals("Труд", LocalScheduleOcrEngine.cleanOcrSubject("Tpyx"))
        assertEquals("Биология", LocalScheduleOcrEngine.cleanOcrSubject("Бшалог"))
        assertEquals("Родной язык", LocalScheduleOcrEngine.cleanOcrSubject("Poд.m"))
        assertEquals("Пробный ОГЭ математика", LocalScheduleOcrEngine.cleanOcrSubject("Пробй ОГЭ математика"))

        assertEquals("327,331", LocalScheduleOcrEngine.cleanOcrRoom("327331"))
        assertEquals("Спортзал", LocalScheduleOcrEngine.cleanOcrRoom("C"))
        assertEquals("", LocalScheduleOcrEngine.cleanOcrRoom("x"))
        assertEquals("", LocalScheduleOcrEngine.cleanOcrRoom("ОРЫ О"))
        assertEquals("247,248,биб,331", LocalScheduleOcrEngine.cleanOcrRoom("247,248,6m6,331"))

        assertEquals("08:50" to "09:30", LocalScheduleOcrEngine.parseOcrTimeRange("0S 50-09.30"))
        assertEquals("07:55" to "08:10", LocalScheduleOcrEngine.parseOcrTimeRange("0 07.5508.10"))

        val evWithControl = Gson().fromJson(
            """{"id":1,"subject_name":"Английский","control":{"name":"Контрольная работа"}}""",
            ScheduleEvent::class.java,
        )
        assertEquals(listOf("Контрольная работа"), evWithControl.controlWorkLabels)

        val evWithMarkControl = ScheduleEvent(
            id = 2,
            subjectName = "Алгебра",
            marks = listOf(EventMark(id = 10, value = "5", controlFormName = "Самостоятельная работа")),
        )
        assertEquals(listOf("Самостоятельная работа"), evWithMarkControl.controlWorkLabels)

        val evThematicTest = Gson().fromJson(
            """{"id":3,"subject_name":"Иностранный (английский) язык","course_lesson_type":"THEMATIC_TEST"}""",
            ScheduleEvent::class.java,
        )
        assertEquals(listOf("Контрольная работа"), evThematicTest.controlWorkLabels)

        val evLessonFormObj = Gson().fromJson(
            """{"id":4,"subject_name":"Физика","lesson_form":{"name":"Контрольная работа"},"course_lesson_type":"THEMATIC_TEST"}""",
            ScheduleEvent::class.java,
        )
        assertEquals(listOf("Контрольная работа"), evLessonFormObj.controlWorkLabels)

        val detailsWithNsi = Gson().fromJson(
            """{"id":5,"subject_name":"Химия","lesson_type_nsi":{"name":"Проверочная работа"}}""",
            ru.mikkikss.myschool.data.LessonDetails::class.java,
        )
        assertEquals(listOf("Проверочная работа"), detailsWithNsi.controlWorkLabels)

        // Ensure AvatarItem accepts both numeric and UUID string IDs
        val avNum = Gson().fromJson("""{"id":98765,"url":"https://example.com/a.jpg","is_default":true}""", ru.mikkikss.myschool.data.AvatarItem::class.java)
        assertEquals("98765", avNum.id)
        val avStr = Gson().fromJson("""{"id":"abc-123","url":"https://example.com/b.jpg"}""", ru.mikkikss.myschool.data.AvatarItem::class.java)
        assertEquals("abc-123", avStr.id)

        assertEquals(4, LocalOcrProfile.entries.size)
        assertEquals(LocalOcrProfile.LITE, LocalOcrProfile.fromId("lite"))
        assertEquals(LocalOcrProfile.BALANCED, LocalOcrProfile.fromId("unknown"))
        assertEquals(LocalOcrProfile.ULTRA, LocalOcrProfile.fromId("ultra"))
        assertTrue(LocalOcrProfile.entries.all { it.detUrls.size >= 2 && it.recUrls.size >= 2 })
    }

    @Test
    fun localOcrMultiRowMergedExpansionAndRoomParsingWork() {
        // 3-row Пробный ОГЭ with 7 rooms (normal + fused OCR variants)
        val (s1, r1) = LocalScheduleOcrEngine.parseMergedBandText("Пробный ОГЭ 328, 313, 322, 320, 327, 228, 331")
        assertEquals("Пробный ОГЭ", s1)
        assertEquals("328, 313, 322, 320, 327, 228, 331", r1)

        val (s2, r2) = LocalScheduleOcrEngine.parseMergedBandText("Про6mмi 0F9328, 313, 322, 320, 327, 228,331.")
        assertEquals("Пробный ОГЭ", s2)
        assertEquals("328, 313, 322, 320, 327, 228, 331", r2)

        val (s3, r3) = LocalScheduleOcrEngine.parseMergedBandText("Пробный ОГЭ 328 313 322")
        assertEquals("Пробный ОГЭ", s3)
        assertEquals("328, 313, 322", r3)

        val (s4, r4) = LocalScheduleOcrEngine.parseMergedBandText("Poд.m 247,248,103_315,218,6m6,331")
        assertEquals("Родной язык", s4)
        assertEquals("247,248,103,315,218,биб,331", r4)

        // Reject false merged clusters combining separate class columns
        val (sBad, rBad) = LocalScheduleOcrEngine.parseMergedBandText("Рус.яз 227 Обществ 322 Алгебра 316")
        assertEquals("", sBad)
        assertEquals("", rBad)

        // Flexible OCR time recovery for Row 1 / Row 2
        assertEquals("08:00" to "08:40", LocalScheduleOcrEngine.parseOcrTimeRange("05.00-08.4U"))
        assertEquals("08:00" to "08:40", LocalScheduleOcrEngine.parseOcrTimeRange("0500-08.40"))
        assertEquals("08:50" to "09:30", LocalScheduleOcrEngine.parseOcrTimeRange("2 0850-09.30"))
        assertEquals("08:50" to "09:30", LocalScheduleOcrEngine.parseOcrTimeRange("2 0850.09.30"))
        assertEquals("10:40" to "11:20", LocalScheduleOcrEngine.parseOcrTimeRange("10.40-11 20"))

        // 3-row vertical expansion from center anchor (rows 0, 1, 2 share merged fill; row 3 has border/subject)
        val expanded3 = LocalScheduleOcrEngine.expandMergedRowIndices(
            anchorIdx = 1,
            rowCount = 6,
            allowExpand = true,
            isRowEmpty = { i -> i <= 2 },
            canBridgeRows = { u, l -> u >= 0 && l <= 2 },
        )
        assertEquals(listOf(0, 1, 2), expanded3)

        // 4-row vertical expansion (e.g. Пробный ЕГЭ across rows 3..6)
        val expanded4 = LocalScheduleOcrEngine.expandMergedRowIndices(
            anchorIdx = 5,
            rowCount = 8,
            allowExpand = true,
            isRowEmpty = { i -> i >= 3 },
            canBridgeRows = { u, l -> u >= 3 && l <= 6 },
        )
        assertEquals(listOf(3, 4, 5, 6), expanded4)

        // Single-row banner (Разговоры о важном) must never expand into empty row 1
        val singleBanner = LocalScheduleOcrEngine.expandMergedRowIndices(
            anchorIdx = 0,
            rowCount = 6,
            allowExpand = false,
            isRowEmpty = { true },
            canBridgeRows = { _, _ -> true },
        )
        assertEquals(listOf(0), singleBanner)

        // Saturday 26.12 short banners & class hour OCR cleanup
        val (linS, linR) = LocalScheduleOcrEngine.parseMergedBandText("Линейка, спортзал")
        assertEquals("Линейка", linS)
        assertEquals("Спортзал", linR)

        val (linS2, linR2) = LocalScheduleOcrEngine.parseMergedBandText("Линейка,спортал")
        assertEquals("Линейка", linS2)
        assertEquals("Спортзал", linR2)

        val (clS, clR) = LocalScheduleOcrEngine.parseMergedBandText("Уборка кабинетов")
        assertEquals("Уборка кабинетов", clS)
        assertEquals("", clR)

        assertEquals("Классный час", LocalScheduleOcrEngine.cleanOcrSubject("Клчас]"))
        assertEquals("Классный час", LocalScheduleOcrEngine.cleanOcrSubject("Кл.час"))
        assertEquals("Классный час", LocalScheduleOcrEngine.cleanOcrSubject("KLч"))
        assertEquals("Классный час", LocalScheduleOcrEngine.cleanOcrSubject("Клчк"))
        assertEquals("08:00" to "08:40", LocalScheduleOcrEngine.parseOcrTimeRange("08.00-03.40"))
        assertEquals("Актовый зал", LocalScheduleOcrEngine.cleanOcrRoom("АЗ"))
        assertEquals("Спортзал", LocalScheduleOcrEngine.cleanOcrRoom("спортал"))
    }

    @Test
    fun updateCheckerComparesSemverAndParsesReleaseJson() {
        assertTrue(ru.mikkikss.myschool.data.AppUpdateChecker.isNewerVersion("v2.7.0", "2.6.5"))
        assertTrue(ru.mikkikss.myschool.data.AppUpdateChecker.isNewerVersion("v2.10.0", "2.9.9"))
        assertTrue(ru.mikkikss.myschool.data.AppUpdateChecker.isNewerVersion("v3.0.0", "2.7.0-test"))
        assertFalse(ru.mikkikss.myschool.data.AppUpdateChecker.isNewerVersion("v2.6.5", "2.6.5"))
        assertFalse(ru.mikkikss.myschool.data.AppUpdateChecker.isNewerVersion("v2.6.4", "2.6.5"))

        val releaseJson = """
            {
              "tag_name": "v2.8.0",
              "name": "MySchool M3 v2.8.0",
              "body": "Новые фишки",
              "html_url": "https://github.com/mikkikss/MySchool/releases/tag/v2.8.0",
              "draft": false,
              "prerelease": false,
              "published_at": "2027-01-05T12:00:00Z",
              "assets": [
                { "name": "MySchool-2.8.0-release.apk", "size": 22085632, "browser_download_url": "https://github.com/mikkikss/MySchool/releases/download/v2.8.0/MySchool-2.8.0-release.apk" }
              ]
            }
        """.trimIndent()
        val info = ru.mikkikss.myschool.data.AppUpdateChecker.parseReleaseJson(releaseJson, "2.7.0")!!
        assertEquals("2.8.0", info.versionName)
        assertEquals("2027-01-05", info.publishedAt)
        assertEquals(22085632L, info.apkSizeBytes)
        assertTrue(info.apkDownloadUrl!!.endsWith(".apk"))

        val cleanedNotes = ru.mikkikss.myschool.data.AppUpdateChecker.cleanReleaseNotes(
            "## Что нового\n- **Фикс** бага `foo`\n\n\n\n### Ещё\n* Пункт"
        )
        assertEquals("Что нового\n• Фикс бага foo\n\nЕщё\n• Пункт", cleanedNotes)

        val tmpDir = java.nio.file.Files.createTempDirectory("apk_test").toFile()
        try {
            val tiny = java.io.File(tmpDir, "tiny.apk").apply { writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04)) }
            assertFalse(ru.mikkikss.myschool.data.AppUpdateInstaller.isValidApkFile(tiny))

            val badMagic = java.io.File(tmpDir, "bad.apk").apply { writeBytes(ByteArray(1_100_000) { 0x41 }) }
            assertFalse(ru.mikkikss.myschool.data.AppUpdateInstaller.isValidApkFile(badMagic))

            val validBytes = ByteArray(1_100_000) { 0x00 }.apply { this[0] = 0x50; this[1] = 0x4B }
            val valid = java.io.File(tmpDir, "good.apk").apply { writeBytes(validBytes) }
            assertTrue(ru.mikkikss.myschool.data.AppUpdateInstaller.isValidApkFile(valid, expectedBytes = 1_100_000L))
            assertFalse(ru.mikkikss.myschool.data.AppUpdateInstaller.isValidApkFile(valid, expectedBytes = 1_200_000L))
        } finally {
            tmpDir.deleteRecursively()
        }

        assertNull(ru.mikkikss.myschool.data.AppUpdateChecker.parseReleaseJson(releaseJson, "2.8.0"))
        val preJson = releaseJson.replace("\"prerelease\": false", "\"prerelease\": true")
        assertNull(ru.mikkikss.myschool.data.AppUpdateChecker.parseReleaseJson(preJson, "2.7.0"))
    }

    @Test
    fun homeworkFilterMarksAnalyticsReportAndLiveBadgeWork() {
        val hw1 = ru.mikkikss.myschool.data.HomeworkItem(homeworkEntryStudentId = 1, subjectName = "Алгебра", description = "№123", isDone = false)
        val hw2 = ru.mikkikss.myschool.data.HomeworkItem(
            homeworkEntryStudentId = 2,
            subjectName = "Физика",
            description = "Пройти тест",
            isDone = true,
            materials = listOf(ru.mikkikss.myschool.data.HomeworkMaterial(title = "Тест")),
        )
        val items = listOf(hw1, hw2)
        assertEquals(2, ru.mikkikss.myschool.data.HomeworkFilterHelper.filter(items, ru.mikkikss.myschool.data.HomeworkFilterMode.ALL, "") { it.isDone }.size)
        assertEquals(listOf(1L), ru.mikkikss.myschool.data.HomeworkFilterHelper.filter(items, ru.mikkikss.myschool.data.HomeworkFilterMode.PENDING, "") { it.isDone }.map { it.homeworkEntryStudentId })
        assertEquals(listOf(2L), ru.mikkikss.myschool.data.HomeworkFilterHelper.filter(items, ru.mikkikss.myschool.data.HomeworkFilterMode.DONE, "") { it.isDone }.map { it.homeworkEntryStudentId })
        assertEquals(listOf(2L), ru.mikkikss.myschool.data.HomeworkFilterHelper.filter(items, ru.mikkikss.myschool.data.HomeworkFilterMode.WITH_MATERIALS, "") { it.isDone }.map { it.homeworkEntryStudentId })
        assertEquals(listOf(1L), ru.mikkikss.myschool.data.HomeworkFilterHelper.filter(items, ru.mikkikss.myschool.data.HomeworkFilterMode.ALL, "алгеб") { it.isDone }.map { it.homeworkEntryStudentId })

        val dm1 = DateMark(id = 1, value = "5", subjectName = "Алгебра", controlFormName = "Самостоятельная")
        val dm2 = DateMark(id = 2, value = "3", subjectName = "Химия", controlFormName = "Тест")
        assertEquals(listOf(1L), ru.mikkikss.myschool.data.MarksAnalytics.filterDateMarks(listOf(dm1, dm2), 5, "").map { it.id })
        assertEquals(listOf(2L), ru.mikkikss.myschool.data.MarksAnalytics.filterDateMarks(listOf(dm1, dm2), null, "тест").map { it.id })

        val live = ru.mikkikss.myschool.data.LessonTimeHelper.liveBadge("08:50", "09:30", java.time.LocalTime.of(9, 10))
        assertEquals("идёт • 20 мин" to true, live)
        val soon = ru.mikkikss.myschool.data.LessonTimeHelper.liveBadge("09:45", "10:25", java.time.LocalTime.of(9, 30))
        assertEquals("через 15 мин" to false, soon)
        assertNull(ru.mikkikss.myschool.data.LessonTimeHelper.liveBadge("08:00", "08:40", java.time.LocalTime.of(9, 30)))

        val schedReport = ru.mikkikss.myschool.data.ShareReportFormatter.formatDayScheduleReport(
            java.time.LocalDate.of(2026, 12, 26),
            listOf(Triple("08:50–09:30", "Классный час", "каб. 328")),
        )
        assertTrue(schedReport.contains("08:50–09:30 — Классный час (каб. 328)"))

        val ranges = ru.mikkikss.myschool.data.HolidayRangeHelper.groupRanges(
            mapOf(
                "2026-12-31" to "Зимние каникулы",
                "2027-01-01" to "Новогодние каникулы",
                "2027-01-02" to "Новогодние каникулы",
                "2027-02-23" to "День защитника Отечества",
            )
        )
        assertEquals(2, ranges.size)
        assertEquals(3, ranges[0].daysCount)
        assertEquals(java.time.LocalDate.of(2026, 12, 31), ranges[0].start)
        assertEquals(java.time.LocalDate.of(2027, 1, 2), ranges[0].end)
        assertEquals(1, ranges[1].daysCount)

        val finalsReport = ru.mikkikss.myschool.data.FinalsReportFormatter.formatFinalsReport(
            listOf(Triple("Алгебра", listOf("5", "4"), "5")),
            4.75,
        )
        assertTrue(finalsReport.contains("Алгебра: год 5 (1ч:5 2ч:4)"))
    }

    @Test
    fun scheduleNavigationHelpersComputeWeekAndJumpBehavior() {
        val dayCenter = 350
        val weekCenter = 50
        assertEquals(50, ru.mikkikss.myschool.data.ScheduleNavigationHelper.weekPageForDayPage(350, dayCenter, weekCenter))
        assertEquals(50, ru.mikkikss.myschool.data.ScheduleNavigationHelper.weekPageForDayPage(356, dayCenter, weekCenter))
        assertEquals(51, ru.mikkikss.myschool.data.ScheduleNavigationHelper.weekPageForDayPage(357, dayCenter, weekCenter))
        assertEquals(49, ru.mikkikss.myschool.data.ScheduleNavigationHelper.weekPageForDayPage(349, dayCenter, weekCenter))
        assertEquals(49, ru.mikkikss.myschool.data.ScheduleNavigationHelper.weekPageForDayPage(343, dayCenter, weekCenter))
        assertEquals(48, ru.mikkikss.myschool.data.ScheduleNavigationHelper.weekPageForDayPage(342, dayCenter, weekCenter))

        assertFalse(ru.mikkikss.myschool.data.ScheduleNavigationHelper.shouldAnimateJump(350, 350))
        assertTrue(ru.mikkikss.myschool.data.ScheduleNavigationHelper.shouldAnimateJump(350, 351))
        assertTrue(ru.mikkikss.myschool.data.ScheduleNavigationHelper.shouldAnimateJump(350, 348))
        assertFalse(ru.mikkikss.myschool.data.ScheduleNavigationHelper.shouldAnimateJump(350, 357))
        assertFalse(ru.mikkikss.myschool.data.ScheduleNavigationHelper.shouldAnimateJump(350, 340))

        val visibleMon = java.time.LocalDate.of(2026, 12, 28)
        val sameWeekDay = java.time.LocalDate.of(2026, 12, 30)
        assertEquals(sameWeekDay, ru.mikkikss.myschool.data.ScheduleNavigationHelper.headerMonthDate(visibleMon, sameWeekDay))
        val otherWeekSelected = java.time.LocalDate.of(2026, 12, 24)
        assertEquals(java.time.LocalDate.of(2026, 12, 31), ru.mikkikss.myschool.data.ScheduleNavigationHelper.headerMonthDate(visibleMon, otherWeekSelected))
    }

    @Test
    fun festiveSeasonLogicWorksForAllModesAndDates() {
        val dec14 = java.time.LocalDate.of(2026, 12, 14)
        val dec15 = java.time.LocalDate.of(2026, 12, 15)
        val dec28 = java.time.LocalDate.of(2026, 12, 28)
        val jan1 = java.time.LocalDate.of(2027, 1, 1)
        val jan15 = java.time.LocalDate.of(2027, 1, 15)
        val jan16 = java.time.LocalDate.of(2027, 1, 16)

        assertFalse(ru.mikkikss.myschool.data.FestiveSeason.isWinterHolidayWindow(dec14))
        assertTrue(ru.mikkikss.myschool.data.FestiveSeason.isWinterHolidayWindow(dec15))
        assertTrue(ru.mikkikss.myschool.data.FestiveSeason.isWinterHolidayWindow(jan1))
        assertTrue(ru.mikkikss.myschool.data.FestiveSeason.isWinterHolidayWindow(jan15))
        assertFalse(ru.mikkikss.myschool.data.FestiveSeason.isWinterHolidayWindow(jan16))

        assertTrue(ru.mikkikss.myschool.data.FestiveSeason.isFestiveActive(ru.mikkikss.myschool.data.FestiveThemeMode.AUTO, jan1))
        assertFalse(ru.mikkikss.myschool.data.FestiveSeason.isFestiveActive(ru.mikkikss.myschool.data.FestiveThemeMode.AUTO, jan16))
        assertTrue(ru.mikkikss.myschool.data.FestiveSeason.isFestiveActive(ru.mikkikss.myschool.data.FestiveThemeMode.ON, jan16))
        assertFalse(ru.mikkikss.myschool.data.FestiveSeason.isFestiveActive(ru.mikkikss.myschool.data.FestiveThemeMode.OFF, jan1))

        assertEquals("С Новым 2027 годом!", ru.mikkikss.myschool.data.FestiveSeason.greetingCopy(jan1).first)
        assertEquals("Скоро Новый 2027 год", ru.mikkikss.myschool.data.FestiveSeason.greetingCopy(dec28).first)
    }
}
