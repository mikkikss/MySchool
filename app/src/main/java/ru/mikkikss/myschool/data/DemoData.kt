package ru.mikkikss.myschool.data

import java.time.LocalDate

/**
 * Self-contained realistic offline Demo dataset so anyone can explore the entire app without logging in.
 */
object DemoData {
    private const val ME_ID = "demo-student-0001"

    fun buildSnapshot(region: Region): AppSnapshot {
        val today = DateUtils.today()
        val monday = DateUtils.mondayOf(today)
        val tomorrow = today.plusDays(1)
        val dayAfter = today.plusDays(2)

        val child = StudentProfile(
            studentId = 1001L,
            contingentGuid = ME_ID,
            firstName = "Артём",
            lastName = "Соколов",
            middleName = "Дмитриевич",
            birthDate = "2011-05-14",
            className = "9А",
            classUnitId = 5001L,
            email = "demo@myschool.local",
            enrollmentDate = "2020-09-01",
            contractId = 47001L,
            school = SchoolSummary(
                id = 77L,
                name = "МБОУ «Лицей №14»",
                shortName = "Лицей №14",
                phone = "+7 (843) 000-14-14",
                principal = "Морозова Елена Викторовна",
            ),
            representatives = listOf(
                Representative("Дмитрий", "Соколов", "Андреевич", phone = "+7 (900) 000-00-01")
            ),
            groups = listOf(
                StudyGroup(1L, "Английский язык 9А (1 группа)", 5L),
                StudyGroup(2L, "Информатика 9А (1 группа)", 3L),
                StudyGroup(3L, "Труд (технология) 9А", 6L),
            ),
            sections = listOf(
                SchoolSection(10L, "Олимпиадное программирование на Python"),
                SchoolSection(11L, "Подготовка к ОГЭ по физике"),
            ),
        )

        val events = buildList {
            for (dOffset in listOf(0, 1, 2, 3, 4, 7)) {
                val d = monday.plusDays(dOffset.toLong())
                val ds = DateUtils.formatIso(d)
                add(
                    ScheduleEvent(
                        id = 100L + dOffset * 10 + 1,
                        subjectId = 5L,
                        subjectName = "Иностранный (английский) язык",
                        startAt = "${ds}T08:00:00",
                        finishAt = "${ds}T08:40:00",
                        roomNumber = "327,331",
                        source = "PLAN",
                        controlFormName = if (d == today || d == tomorrow) "Контрольная работа" else null,
                        homework = EventHomeworkSummary(
                            descriptions = listOf("Повторить лексику Unit 4, упр. 3 стр. 62")
                        ),
                    )
                )
                add(
                    ScheduleEvent(
                        id = 100L + dOffset * 10 + 2,
                        subjectId = 1L,
                        subjectName = "Алгебра",
                        startAt = "${ds}T08:50:00",
                        finishAt = "${ds}T09:30:00",
                        roomNumber = "314",
                        source = "PLAN",
                        homework = EventHomeworkSummary(
                            descriptions = listOf("Подготовиться к проверочной по уравнениям и задачам")
                        ),
                        marks = if (d == today) listOf(EventMark(901L, "5", 2, controlFormName = "Контрольная работа")) else emptyList()
                    )
                )
                add(
                    ScheduleEvent(
                        id = 100L + dOffset * 10 + 3,
                        subjectId = 2L,
                        subjectName = "Физика",
                        startAt = "${ds}T09:45:00",
                        finishAt = "${ds}T10:25:00",
                        roomNumber = "204",
                        source = "PLAN",
                        homework = EventHomeworkSummary(
                            descriptions = listOf("Колебательное движение и его характеристики"),
                            materials = EventMaterialsCounter(countExecute = 1, countLearn = 0)
                        )
                    )
                )
                add(
                    ScheduleEvent(
                        id = 100L + dOffset * 10 + 4,
                        subjectId = 3L,
                        subjectName = "Информатика",
                        startAt = "${ds}T10:40:00",
                        finishAt = "${ds}T11:20:00",
                        roomNumber = "412",
                        source = "PLAN",
                        homework = EventHomeworkSummary(
                            descriptions = listOf("Написать программу сортировки массива на Python")
                        ),
                        marks = if (d == today) listOf(EventMark(902L, "5", 1, controlFormName = "Практическая работа")) else emptyList()
                    )
                )
                add(
                    ScheduleEvent(
                        id = 100L + dOffset * 10 + 5,
                        subjectId = 4L,
                        subjectName = "Русский язык",
                        startAt = "${ds}T11:30:00",
                        finishAt = "${ds}T12:10:00",
                        roomNumber = "118",
                        source = "PLAN",
                        homework = EventHomeworkSummary(
                            descriptions = listOf("Упр. 184, повторить сложноподчинённые предложения")
                        )
                    )
                )
            }
        }

        val acadStart = if (today.monthValue >= 9) today.year else today.year - 1
        val q1Start = "$acadStart-09-01"
        val q1End = "$acadStart-10-25"
        val q2Start = "$acadStart-11-05"
        val q2End = "$acadStart-12-28"

        val subjects = listOf(
            SubjectMarks(
                subjectId = 3L,
                subjectName = "Информатика",
                average = "4.83",
                averageByAll = "4.88",
                dynamic = "UP",
                periods = listOf(
                    SubjectPeriod("1 четверть", q1Start, q1End, "5.00", "5", "UP", listOf(
                        GradeItem(11, "5", 1, q1Start, "Практическая"),
                        GradeItem(12, "5", 2, q1End, "Контрольная"),
                    )),
                    SubjectPeriod("2 четверть", q2Start, q2End, "4.83", null, "UP", listOf(
                        GradeItem(13, "5", 2, DateUtils.formatIso(today.minusDays(5)), "Проект"),
                        GradeItem(14, "4", 1, DateUtils.formatIso(today.minusDays(3)), "Опрос"),
                        GradeItem(15, "5", 2, DateUtils.formatIso(today), "Практическая работа"),
                    )),
                )
            ),
            SubjectMarks(
                subjectId = 2L,
                subjectName = "Физика",
                average = "4.50",
                averageByAll = "4.40",
                dynamic = "UP",
                periods = listOf(
                    SubjectPeriod("1 четверть", q1Start, q1End, "4.30", "4", "STABLE", listOf(
                        GradeItem(21, "4", 1, q1Start, "Ответ у доски"),
                        GradeItem(22, "5", 1, q1End, "Лабораторная"),
                    )),
                    SubjectPeriod("2 четверть", q2Start, q2End, "4.50", null, "UP", listOf(
                        GradeItem(23, "4", 1, DateUtils.formatIso(today.minusDays(6)), "Домашнее задание"),
                        GradeItem(24, "5", 2, DateUtils.formatIso(today.minusDays(2)), "Лабораторная работа"),
                        GradeItem(25, "4", 1, DateUtils.formatIso(today.minusDays(1)), "Тест"),
                    )),
                )
            ),
            SubjectMarks(
                subjectId = 1L,
                subjectName = "Алгебра",
                average = "4.60",
                averageByAll = "4.55",
                dynamic = "UP",
                periods = listOf(
                    SubjectPeriod("1 четверть", q1Start, q1End, "4.50", "5", "STABLE", listOf(
                        GradeItem(31, "5", 1, q1Start, "Самостоятельная"),
                        GradeItem(32, "4", 1, q1End, "Опрос"),
                    )),
                    SubjectPeriod("2 четверть", q2Start, q2End, "4.60", null, "UP", listOf(
                        GradeItem(33, "4", 1, DateUtils.formatIso(today.minusDays(8)), "Самостоятельная"),
                        GradeItem(34, "5", 2, DateUtils.formatIso(today.minusDays(4)), "Контрольная"),
                        GradeItem(35, "4", 1, DateUtils.formatIso(today.minusDays(1)), "Домашнее задание"),
                        GradeItem(36, "5", 1, DateUtils.formatIso(today), "Ответ у доски"),
                    )),
                )
            ),
            SubjectMarks(
                subjectId = 4L,
                subjectName = "Русский язык",
                average = "4.25",
                averageByAll = "4.20",
                dynamic = "STABLE",
                periods = listOf(
                    SubjectPeriod("1 четверть", q1Start, q1End, "4.15", "4", "STABLE", listOf(
                        GradeItem(41, "4", 1, q1Start, "Диктант"),
                    )),
                    SubjectPeriod("2 четверть", q2Start, q2End, "4.25", null, "STABLE", listOf(
                        GradeItem(42, "4", 2, DateUtils.formatIso(today.minusDays(7)), "Сочинение"),
                        GradeItem(43, "5", 1, DateUtils.formatIso(today.minusDays(3)), "Карточка"),
                        GradeItem(44, "4", 1, DateUtils.formatIso(today.minusDays(1)), "Упражнение"),
                    )),
                )
            ),
        )

        val dateMarks = listOf(
            DateMark(
                id = 24,
                value = "5",
                weight = 2,
                subjectId = 2L,
                subjectName = "Физика",
                controlFormName = "Лабораторная работа",
                comment = "Точные расчёты",
                lessonDate = DateUtils.formatIso(today.minusDays(4)),
                createdAt = "${DateUtils.formatIso(today)}T17:45:00",
                updatedAt = "${DateUtils.formatIso(today)}T17:45:00",
            ),
            DateMark(
                id = 15,
                value = "5",
                weight = 2,
                subjectId = 3L,
                subjectName = "Информатика",
                controlFormName = "Практическая работа",
                comment = "Отличное решение!",
                lessonDate = DateUtils.formatIso(today),
                createdAt = "${DateUtils.formatIso(today)}T13:20:00",
                updatedAt = "${DateUtils.formatIso(today)}T13:20:00",
            ),
            DateMark(
                id = 36,
                value = "5",
                weight = 1,
                subjectId = 1L,
                subjectName = "Алгебра",
                controlFormName = "Ответ у доски",
                comment = null,
                lessonDate = DateUtils.formatIso(today),
                createdAt = "${DateUtils.formatIso(today)}T10:15:00",
                updatedAt = "${DateUtils.formatIso(today)}T10:15:00",
            ),
            DateMark(
                id = 25,
                value = "4",
                weight = 1,
                subjectId = 2L,
                subjectName = "Физика",
                controlFormName = "Кратковременный тест",
                comment = null,
                lessonDate = DateUtils.formatIso(today.minusDays(1)),
                createdAt = "${DateUtils.formatIso(today.minusDays(1))}T14:50:00",
                updatedAt = "${DateUtils.formatIso(today.minusDays(1))}T14:50:00",
            ),
            DateMark(
                id = 44,
                value = "4",
                weight = 1,
                subjectId = 4L,
                subjectName = "Русский язык",
                controlFormName = "Учебное упражнение",
                comment = null,
                lessonDate = DateUtils.formatIso(today.minusDays(1)),
                createdAt = "${DateUtils.formatIso(today.minusDays(1))}T12:10:00",
                updatedAt = "${DateUtils.formatIso(today.minusDays(1))}T12:10:00",
            ),
        )

        val homeworks = listOf(
            HomeworkItem(
                homeworkEntryId = 501,
                homeworkEntryStudentId = 501,
                subjectId = 2L,
                subjectName = "Физика",
                date = DateUtils.formatIso(tomorrow),
                description = "Колебательное движение и его характеристики",
                createdAt = "${DateUtils.formatIso(today.minusDays(3))}T10:38:00",
                updatedAt = "${DateUtils.formatIso(today.minusDays(3))}T10:38:00",
                isDone = false,
                materials = listOf(
                    HomeworkMaterial(
                        title = "Закон сохранения механической энергии",
                        type = "test_spec_binding",
                        typeName = "Кратковременный тест",
                        actionName = "Пройти",
                        description = "Демо-тест МЭШ по теме «Механические колебания»",
                        uuid = "demo-test-1",
                        urls = listOf("https://uchebnik.mos.ru/")
                    )
                )
            ),
            HomeworkItem(
                homeworkEntryId = 502,
                homeworkEntryStudentId = 502,
                subjectId = 1L,
                subjectName = "Алгебра",
                date = DateUtils.formatIso(tomorrow),
                description = "Подготовиться к проверочной по уравнениям и задачам",
                createdAt = "${DateUtils.formatIso(today.minusDays(2))}T12:10:00",
                isDone = true,
            ),
            HomeworkItem(
                homeworkEntryId = 503,
                homeworkEntryStudentId = 503,
                subjectId = 3L,
                subjectName = "Информатика",
                date = DateUtils.formatIso(dayAfter),
                description = "Написать программу сортировки массива на Python",
                createdAt = "${DateUtils.formatIso(today)}T09:15:00",
                isDone = false,
            ),
        )

        val ranking = listOf(
            RankMember("demo-peer-3e14", null, RankInfo(4.86, 1, "active", "up", 4.78, 2, "active", "stable")),
            RankMember(ME_ID, null, RankInfo(4.62, 2, "active", "up", 4.82, 1, "active", "up")),
            RankMember("demo-peer-6f73", null, RankInfo(4.45, 3, "active", "stable", 4.50, 3, "active", "up")),
            RankMember("demo-peer-c59b", null, RankInfo(4.21, 4, "active", "down", 4.15, 4, "active", "down")),
            RankMember("demo-peer-2325", null, RankInfo(3.98, 5, "active", "stable", 4.02, 5, "active", "up")),
        )

        val subjectRankings = listOf(
            SubjectRankItem(3L, "Информатика", RankInfo(4.83, 1, "active", "up", 4.90, 1, "active", "up")),
            SubjectRankItem(1L, "Алгебра", RankInfo(4.60, 2, "active", "up", 4.75, 1, "active", "up")),
            SubjectRankItem(2L, "Физика", RankInfo(4.50, 3, "active", "up", 4.60, 2, "active", "up")),
            SubjectRankItem(4L, "Русский язык", RankInfo(4.25, 5, "active", "stable", 4.35, 4, "active", "up")),
        )

        val schoolDetails = SchoolDetails(
            id = 77L,
            name = "МБОУ «Лицей №14»",
            phone = "+7 (843) 000-14-14",
            address = SchoolAddress(address = "ул. Академическая, д. 14"),
            principal = "Морозова Елена Викторовна",
            classroomTeachers = listOf(TeacherInfo("Ольга", "Волкова", "Сергеевна")),
            teachers = listOf(
                TeacherInfo("Ольга", "Волкова", "Сергеевна", listOf("Алгебра", "Геометрия")),
                TeacherInfo("Игорь", "Смирнов", "Павлович", listOf("Физика")),
                TeacherInfo("Мария", "Кузнецова", "Олеговна", listOf("Информатика")),
            )
        )

        val rankHistory = listOf(
            RankHistoryPoint(DateUtils.formatIso(today.minusDays(25)), 5),
            RankHistoryPoint(DateUtils.formatIso(today.minusDays(20)), 4),
            RankHistoryPoint(DateUtils.formatIso(today.minusDays(15)), 4),
            RankHistoryPoint(DateUtils.formatIso(today.minusDays(10)), 3),
            RankHistoryPoint(DateUtils.formatIso(today.minusDays(5)), 2),
            RankHistoryPoint(DateUtils.formatIso(today), 2),
        )

        val notifications = listOf(
            ServerNotification("n1", "create_mark", "Информатика", "Новая оценка • Информатика", "Поставили 5 (Практическая работа)", "${DateUtils.formatIso(today)}T10:35:00", markValue = "5"),
            ServerNotification("n2", "update_mark", "Алгебра", "Изменена оценка • Алгебра", "Было 4 → стало 5", "${DateUtils.formatIso(today.minusDays(1))}T14:20:00", markValue = "5", oldMarkValue = "4"),
            ServerNotification("n3", "create_homework", "Физика", "Новое ДЗ • Физика", "Колебательное движение и его характеристики", "${DateUtils.formatIso(today.minusDays(2))}T10:38:00"),
        )

        val visits = listOf(
            SchoolVisitDay(DateUtils.formatIso(today), "07:58", "13:20", "5 ч 22 мин"),
            SchoolVisitDay(DateUtils.formatIso(today.minusDays(1)), "08:02", "14:10", "6 ч 08 мин"),
        )

        val demoHolidays = buildMap {
            val acadStart = if (today.monthValue >= 9) today.year else today.year - 1
            var d = LocalDate.of(acadStart, 12, 31)
            val end = LocalDate.of(acadStart + 1, 1, 10)
            while (!d.isAfter(end)) {
                put(DateUtils.formatIso(d), "Зимние каникулы")
                d = d.plusDays(1)
            }
            put(DateUtils.formatIso(LocalDate.of(acadStart + 1, 2, 23)), "День защитника Отечества")
            put(DateUtils.formatIso(LocalDate.of(acadStart + 1, 3, 8)), "Международный женский день")
        }

        return AppSnapshot(
            regionId = region.id,
            syncedAtMs = System.currentTimeMillis(),
            profile = ProfilePayload(
                profile = AccountOwner(1001L, child.firstName, child.lastName, child.middleName),
                children = listOf(child)
            ),
            weekEvents = events,
            marksByDate = dateMarks,
            subjectMarks = subjects,
            homeworks = homeworks,
            classRanking = ranking,
            subjectRanking = subjectRankings,
            rankHistory = rankHistory,
            notifications = notifications,
            visits = visits,
            holidayDates = demoHolidays,
            schoolDetails = schoolDetails,
        )
    }

    fun demoMarkDetails(markId: Long): MarkDetails {
        val today = DateUtils.today()
        return MarkDetails(
            id = markId,
            value = if (markId % 2L == 0L) "4" else "5",
            weight = if (markId in setOf(13L, 15L, 24L, 34L, 42L, 901L)) 2 else 1,
            date = DateUtils.formatIso(today),
            createdAt = "${DateUtils.formatIso(today)}T14:25:00",
            controlFormName = "Практическая работа",
            comment = "Отличная работа на уроке!",
            activity = MarkActivity(
                scheduleItemId = 101L,
                lessonTopic = "Закон сохранения энергии и решение расчётных задач",
            ),
            teacher = TeacherInfo("Мария", "Кузнецова", "Олеговна"),
            classResults = MarkClassResults(
                totalStudents = 19,
                marksDistributions = listOf(
                    MarkDistributionItem(MarkDistributionValue(five = 5), numberOfStudents = 7, percentageOfStudents = 37.0),
                    MarkDistributionItem(MarkDistributionValue(five = 4), numberOfStudents = 8, percentageOfStudents = 42.0),
                    MarkDistributionItem(MarkDistributionValue(five = 3), numberOfStudents = 3, percentageOfStudents = 16.0),
                    MarkDistributionItem(MarkDistributionValue(five = 2), numberOfStudents = 1, percentageOfStudents = 5.0),
                ),
            ),
        )
    }

    fun demoLessonDetails(lessonId: Long): LessonDetails = LessonDetails(
        id = lessonId,
        subjectId = 2L,
        subjectName = "Физика",
        date = DateUtils.formatIso(LocalDate.now()),
        beginTime = "09:05",
        endTime = "09:45",
        roomNumber = "204",
        topic = "Закон сохранения механической энергии",
        teacher = TeacherInfo("Игорь", "Смирнов", "Павлович"),
        marks = listOf(EventMark(901L, "5", 2, controlFormName = "Лабораторная работа")),
        lessonHomeworks = listOf(
            LessonHomeworkItem(
                homeworkEntryId = 501,
                homeworkEntryStudentId = 501,
                homework = "Колебательное движение и его характеристики",
                additionalMaterials = listOf(
                    HomeworkMaterial(
                        title = "Закон сохранения механической энергии",
                        type = "test_spec_binding",
                        typeName = "Кратковременный тест",
                        actionName = "Пройти",
                        uuid = "demo-test-1",
                        urls = listOf("https://uchebnik.mos.ru/")
                    )
                )
            )
        )
    )
}
