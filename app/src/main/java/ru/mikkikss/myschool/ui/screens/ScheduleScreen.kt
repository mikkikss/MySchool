package ru.mikkikss.myschool.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Room
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.mikkikss.myschool.data.CustomDaySchedule
import ru.mikkikss.myschool.data.CustomLesson
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.DiaryRepository
import ru.mikkikss.myschool.data.EventMark
import ru.mikkikss.myschool.data.HomeworkMaterial
import ru.mikkikss.myschool.data.LessonDetails
import ru.mikkikss.myschool.data.LessonTimeHelper
import ru.mikkikss.myschool.data.PhotoScheduleParser
import ru.mikkikss.myschool.data.ScheduleEvent
import ru.mikkikss.myschool.data.ScheduleNavigationHelper
import ru.mikkikss.myschool.data.ShareReportFormatter
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.components.FullScreenPhotoDialog
import ru.mikkikss.myschool.ui.components.MarkDetailSheetContent
import ru.mikkikss.myschool.ui.components.MarkTile
import ru.mikkikss.myschool.ui.components.PhotoScheduleSheet
import ru.mikkikss.myschool.ui.theme.Palette
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

private const val WEEK_PAGER_CENTER = 50
private const val DAY_PAGER_CENTER = WEEK_PAGER_CENTER * 7
private val WEEKDAY_SHORT = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

private data class ScheduleMarkSelection(
    val subjectId: Long?,
    val subjectName: String,
    val dateIso: String,
    val mark: EventMark,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var today by remember { mutableStateOf(DateUtils.today()) }
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowTime = LocalTime.now()
            val curDay = DateUtils.today()
            if (curDay != today) today = curDay
        }
    }
    val baseMonday = remember { DateUtils.mondayOf(DateUtils.today()) }
    val initialDayPage = remember { DAY_PAGER_CENTER + (DateUtils.today().dayOfWeek.value - 1).coerceIn(0, 6) }
    val totalDayPages = (WEEK_PAGER_CENTER * 2 + 1) * 7
    val todayDayPage = remember(today, baseMonday) {
        (DAY_PAGER_CENTER + ChronoUnit.DAYS.between(baseMonday, today).toInt()).coerceIn(0, totalDayPages - 1)
    }
    val todayWeekPage = remember(todayDayPage) {
        ScheduleNavigationHelper.weekPageForDayPage(todayDayPage, DAY_PAGER_CENTER, WEEK_PAGER_CENTER)
    }

    val weekPagerState = rememberPagerState(initialPage = WEEK_PAGER_CENTER, pageCount = { WEEK_PAGER_CENTER * 2 + 1 })
    val dayPagerState = rememberPagerState(initialPage = initialDayPage, pageCount = { totalDayPages })

    var selectedLessonId by remember { mutableStateOf<Long?>(null) }
    var selectedMark by remember { mutableStateOf<ScheduleMarkSelection?>(null) }
    var showPhotoSheet by remember { mutableStateOf(false) }
    var fullScreenPhotoPath by remember { mutableStateOf<String?>(null) }
    var preferDiaryDates by remember { mutableStateOf<Set<String>>(emptySet()) }

    suspend fun jumpToDay(targetPage: Int) {
        val clamped = targetPage.coerceIn(0, dayPagerState.pageCount - 1)
        if (clamped == dayPagerState.currentPage) return
        if (ScheduleNavigationHelper.shouldAnimateJump(dayPagerState.currentPage, clamped, maxAnimatedDistance = 2)) {
            dayPagerState.animateScrollToPage(clamped)
        } else {
            dayPagerState.scrollToPage(clamped)
        }
    }

    suspend fun jumpToWeek(targetWeekPage: Int) {
        val clamped = targetWeekPage.coerceIn(0, weekPagerState.pageCount - 1)
        if (clamped == weekPagerState.currentPage) return
        if (ScheduleNavigationHelper.shouldAnimateJump(weekPagerState.currentPage, clamped, maxAnimatedDistance = 1)) {
            weekPagerState.animateScrollToPage(clamped)
        } else {
            weekPagerState.scrollToPage(clamped)
        }
    }

    val selectedDate = remember(dayPagerState.currentPage, baseMonday) {
        baseMonday.plusDays((dayPagerState.currentPage - DAY_PAGER_CENTER).toLong())
    }
    val selectedDateIso = remember(selectedDate) { DateUtils.formatIso(selectedDate) }
    val selectedWeekKey = remember(selectedDate) { DateUtils.formatIso(DateUtils.mondayOf(selectedDate)) }
    val settledDate = remember(dayPagerState.settledPage, baseMonday) {
        baseMonday.plusDays((dayPagerState.settledPage - DAY_PAGER_CENTER).toLong())
    }
    val settledDateIso = remember(settledDate) { DateUtils.formatIso(settledDate) }
    val settledWeekMonday = remember(settledDate) { DateUtils.mondayOf(settledDate) }
    val settledWeekKey = remember(settledWeekMonday) { DateUtils.formatIso(settledWeekMonday) }
    val visibleWeekMonday = remember(weekPagerState.currentPage, baseMonday) {
        baseMonday.plusWeeks((weekPagerState.currentPage - WEEK_PAGER_CENTER).toLong())
    }
    val headerMonthDate = remember(visibleWeekMonday, selectedDate) {
        ScheduleNavigationHelper.headerMonthDate(visibleWeekMonday, selectedDate)
    }

    // Pre-index events, marks, and homeworks once for O(1) lookups during swipes
    val eventsByDateMap = remember(uiState.weekEventsMap) {
        val grouped = HashMap<String, MutableList<ScheduleEvent>>()
        uiState.weekEventsMap.values.forEach { week ->
            week.forEach { ev ->
                if (ev.startAt.length >= 10) {
                    val dIso = ev.startAt.take(10)
                    grouped.getOrPut(dIso) { mutableListOf() }.add(ev)
                }
            }
        }
        grouped.mapValues { (_, list) -> list.sortedBy { it.startAt } }
    }

    val marksByDateMap = remember(uiState.snapshot) {
        val map = HashMap<String, MutableList<Triple<Long, String, EventMark>>>()
        val seen = HashSet<Long>()
        uiState.snapshot?.marksByDate.orEmpty().forEach { m ->
            if (m.lessonDate.length >= 10 && seen.add(m.id)) {
                val dIso = m.lessonDate.take(10)
                map.getOrPut(dIso) { mutableListOf() }.add(
                    Triple(
                        m.subjectId,
                        m.subjectName,
                        EventMark(
                            id = m.id,
                            value = m.value,
                            weight = m.weight,
                            comment = m.comment,
                            controlFormName = m.controlFormName,
                            isExam = m.isExam,
                            isPoint = m.isPoint,
                            date = m.lessonDate,
                        ),
                    )
                )
            }
        }
        uiState.snapshot?.subjectMarks.orEmpty().forEach { s ->
            s.periods?.forEach { p ->
                p.marks.forEach { g ->
                    if (g.date.length >= 10 && seen.add(g.id)) {
                        val dIso = g.date.take(10)
                        map.getOrPut(dIso) { mutableListOf() }.add(
                            Triple(
                                s.subjectId,
                                s.subjectName,
                                EventMark(
                                    id = g.id,
                                    value = g.value,
                                    weight = g.weight,
                                    comment = g.comment,
                                    controlFormName = g.controlFormName,
                                    isExam = g.isExam,
                                    isPoint = g.isPoint,
                                    date = g.date,
                                ),
                            )
                        )
                    }
                }
            }
        }
        map
    }

    val homeworksByDateMap = remember(uiState.snapshot?.homeworks, uiState.homeworkDoneOverrides) {
        val map = HashMap<String, MutableList<Triple<Long, String, Boolean>>>()
        uiState.snapshot?.homeworks.orEmpty().forEach { hw ->
            if (hw.date.length >= 10) {
                val dIso = hw.date.take(10)
                map.getOrPut(dIso) { mutableListOf() }.add(
                    Triple(
                        hw.subjectId,
                        hw.subjectName,
                        uiState.homeworkDoneOverrides[hw.homeworkEntryStudentId] ?: hw.isDone,
                    )
                )
            }
        }
        map
    }

    val holidayDates = remember(uiState.snapshot?.holidayDates, uiState.weekEventsMap) {
        buildMap {
            putAll(uiState.snapshot?.holidayDates.orEmpty())
            uiState.weekEventsMap.values.flatten().forEach { ev ->
                val src = ev.source.orEmpty().uppercase()
                val tLow = (ev.title ?: ev.subjectName ?: "").lowercase()
                if (src.contains("HOLIDAY") || src.contains("VACATION") ||
                    (ev.isAllDay == true && (tLow.contains("каникул") || tLow.contains("праздн")))
                ) {
                    val dIso = ev.startAt.take(10)
                    if (dIso.length == 10) putIfAbsent(dIso, ev.title?.takeIf { it.isNotBlank() } ?: "Каникулы")
                }
            }
        }
    }

    val controlWorkDates = remember(uiState.weekEventsMap) {
        uiState.weekEventsMap.values
            .flatten()
            .filter { it.controlWorkLabels.isNotEmpty() && it.startAt.length >= 10 }
            .map { it.startAt.take(10) }
            .toSet()
    }

    // One-way sync: swiping the top week strip ONLY prefetches that week's events (never auto-selects a day).
    LaunchedEffect(weekPagerState.settledPage) {
        val visibleMon = baseMonday.plusWeeks((weekPagerState.settledPage - WEEK_PAGER_CENTER).toLong())
        viewModel.loadWeek(visibleMon)
    }

    // One-way sync: settling on a day ensures its week is loaded and aligns the top week strip if needed.
    LaunchedEffect(dayPagerState.settledPage) {
        val settledWeekPage = ScheduleNavigationHelper.weekPageForDayPage(
            dayPagerState.settledPage,
            DAY_PAGER_CENTER,
            WEEK_PAGER_CENTER,
        )
        viewModel.loadWeek(settledWeekMonday)
        if (weekPagerState.currentPage != settledWeekPage) {
            jumpToWeek(settledWeekPage)
        }
    }

    // Background control-work enrichment for the settled day (avoids spamming requests during swipe)
    val settledWeekEvents = uiState.weekEventsMap[settledWeekKey]
    LaunchedEffect(settledDateIso, settledWeekEvents?.size, uiState.snapshot?.syncedAtMs) {
        if (!settledWeekEvents.isNullOrEmpty()) {
            viewModel.enrichDayControlWorks(settledDateIso)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal Week Calendar Pager
        HorizontalPager(
            state = weekPagerState,
            key = { it },
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val monday = remember(page, baseMonday) {
                baseMonday.plusWeeks((page - WEEK_PAGER_CENTER).toLong())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                for (i in 0..6) {
                    val d = monday.plusDays(i.toLong())
                    val dIso = DateUtils.formatIso(d)
                    val targetDayPage = DAY_PAGER_CENTER + (page - WEEK_PAGER_CENTER) * 7 + i
                    val isSelected = dayPagerState.currentPage == targetDayPage
                    val isSunday = d.dayOfWeek == DayOfWeek.SUNDAY
                    val isVacationOrHoliday = holidayDates.containsKey(dIso)
                    val isRedDay = isSunday || isVacationOrHoliday
                    val hasPhotoSched = uiState.customSchedules.containsKey(dIso)
                    val hasControlWork = dIso in controlWorkDates

                    val circleBg = if (isSelected) Palette.AccentBlue else Color.Transparent

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                scope.launch { jumpToDay(targetDayPage) }
                            }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = WEEKDAY_SHORT[i],
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSunday) Palette.MarkTwo.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(circleBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = d.dayOfMonth.toString(),
                                fontSize = 15.sp,
                                fontWeight = if (isSelected || d == today) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isSelected -> Color.White
                                    isRedDay -> Palette.MarkTwo
                                    d == today -> Palette.AccentBlueSoft
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (hasPhotoSched) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(Palette.MarkFive),
                                )
                            }
                            if (hasControlWork) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(Palette.MarkThree),
                                )
                            }
                            if (!hasPhotoSched && !hasControlWork) {
                                Spacer(Modifier.size(5.dp))
                            }
                        }
                    }
                }
            }
        }

        // Month + Today + Photo + Week Arrows Row
        val hasSelectedCustom = uiState.customSchedules.containsKey(selectedDateIso)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        text = DateUtils.monthTitleAdaptive(headerMonthDate, today.year),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            scope.launch {
                                jumpToWeek(todayWeekPage)
                                jumpToDay(todayDayPage)
                            }
                        },
                ) {
                    Text(
                        text = "Сегодня",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasSelectedCustom) Palette.AccentBlue.copy(alpha = 0.22f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    border = if (hasSelectedCustom) BorderStroke(1.dp, Palette.AccentBlue.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showPhotoSheet = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Фото-расписание",
                            tint = if (hasSelectedCustom) Palette.AccentBlueSoft else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Фото",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasSelectedCustom) Palette.AccentBlueSoft else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val custom = uiState.customSchedules[selectedDateIso]
                            val rows = if (custom != null && selectedDateIso !in preferDiaryDates) {
                                custom.lessons.map { l ->
                                    val t = if (l.startTime.isNotBlank() && l.endTime.isNotBlank()) "${l.startTime}–${l.endTime}" else l.startTime
                                    Triple(t, l.subject, PhotoScheduleParser.formatRoomLabel(l.room))
                                }
                            } else {
                                eventsByDateMap[selectedDateIso].orEmpty()
                                    .map { ev ->
                                        val t = if (ev.isAllDay == true) "Весь день"
                                        else "${DateUtils.timeFromIso(ev.startAt)}–${DateUtils.timeFromIso(ev.finishAt)}"
                                        val extraParts = buildList {
                                            if (!ev.roomNumber.isNullOrBlank()) add("каб. ${ev.roomNumber}")
                                            if (ev.controlWorkLabels.isNotEmpty()) add(ev.controlWorkLabels.joinToString(", "))
                                        }
                                        Triple(t, ev.subjectName ?: ev.title.orEmpty(), extraParts.joinToString(" • "))
                                    }
                            }
                            sharePlainText(
                                context,
                                ShareReportFormatter.formatDayScheduleReport(selectedDate, rows),
                                "Поделиться расписанием",
                            )
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Поделиться днём",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            scope.launch { jumpToWeek(weekPagerState.currentPage - 1) }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Прошлая неделя")
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            scope.launch { jumpToWeek(weekPagerState.currentPage + 1) }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Следующая неделя")
                    }
                }
            }
        }

        // Smooth Horizontal Day-to-Day Swipe & Animated Pager!
        HorizontalPager(
            state = dayPagerState,
            key = { it },
            beyondViewportPageCount = 1,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val pageDate = remember(page, baseMonday) {
                baseMonday.plusDays((page - DAY_PAGER_CENTER).toLong())
            }
            val pageWeekMonday = remember(pageDate) { DateUtils.mondayOf(pageDate) }
            val pageWeekKey = remember(pageWeekMonday) { DateUtils.formatIso(pageWeekMonday) }
            val pageDateIso = remember(pageDate) { DateUtils.formatIso(pageDate) }

            val weekEventsLoaded = uiState.weekEventsMap.containsKey(pageWeekKey)
            val weekLoadFailed = pageWeekKey in uiState.weekLoadFailed
            val dayEvents = eventsByDateMap[pageDateIso].orEmpty()
            val daySnapshotMarks = marksByDateMap[pageDateIso].orEmpty()
            val customSchedule = uiState.customSchedules[pageDateIso]
            val showCustom = customSchedule != null && pageDateIso !in preferDiaryDates
            val dayHomeworks = homeworksByDateMap[pageDateIso].orEmpty()

            DaySchedulePage(
                date = pageDate,
                isToday = pageDate == today,
                nowTime = nowTime,
                holidayTitle = holidayDates[pageDateIso],
                weekEventsLoaded = weekEventsLoaded,
                weekLoadFailed = weekLoadFailed,
                onRetryWeek = { viewModel.loadWeek(pageWeekMonday, forceRetry = true) },
                dayEvents = dayEvents,
                daySnapshotMarks = daySnapshotMarks,
                dayHomeworks = dayHomeworks,
                customSchedule = customSchedule,
                showCustom = showCustom,
                showLessonNumbers = uiState.settings.showLessonNumbers,
                showBreaks = uiState.settings.showBreaks,
                onToggleMode = { wantCustom ->
                    preferDiaryDates = if (wantCustom) preferDiaryDates - pageDateIso else preferDiaryDates + pageDateIso
                },
                onOpenPhotoFullscreen = { path -> fullScreenPhotoPath = path },
                onOpenPhotoEditor = { showPhotoSheet = true },
                onOpenLesson = { id -> selectedLessonId = id },
                onOpenMark = { subjId, subj, m ->
                    selectedMark = ScheduleMarkSelection(
                        subjectId = subjId,
                        subjectName = subj,
                        dateIso = m.date?.take(10)?.takeIf { it.isNotBlank() } ?: pageDateIso,
                        mark = m,
                    )
                },
            )
        }
    }

    selectedLessonId?.let { id ->
        ModalBottomSheet(
            onDismissRequest = { selectedLessonId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            LessonDetailSheet(
                lessonId = id,
                uiState = uiState,
                viewModel = viewModel,
                onMarkClick = { subjId, subj, dateStr, mark ->
                    selectedLessonId = null
                    selectedMark = ScheduleMarkSelection(
                        subjectId = subjId,
                        subjectName = subj,
                        dateIso = mark.date?.take(10)?.takeIf { it.isNotBlank() } ?: dateStr.take(10),
                        mark = mark,
                    )
                },
            )
        }
    }

    selectedMark?.let { sel ->
        val (primaryId, altId) = remember(sel, uiState.snapshot) {
            viewModel.resolveScheduleMarkIds(
                rawMarkId = sel.mark.id,
                subjectId = sel.subjectId,
                subjectName = sel.subjectName,
                value = sel.mark.value,
                weight = sel.mark.weight,
                controlForm = sel.mark.controlFormName,
                dateIso = sel.dateIso,
            )
        }
        ModalBottomSheet(
            onDismissRequest = { selectedMark = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            MarkDetailSheetContent(
                markId = primaryId,
                alternateMarkId = altId,
                subjectName = sel.subjectName,
                fallbackValue = sel.mark.value,
                fallbackWeight = sel.mark.weight,
                fallbackForm = sel.mark.controlFormName,
                fallbackComment = sel.mark.comment,
                fallbackDate = sel.dateIso,
                viewModel = viewModel,
            )
        }
    }

    if (showPhotoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPhotoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            PhotoScheduleSheet(
                initialDate = selectedDate,
                uiState = uiState,
                viewModel = viewModel,
                onSaved = { savedDate ->
                    val savedIso = DateUtils.formatIso(savedDate)
                    preferDiaryDates = preferDiaryDates - savedIso
                    showPhotoSheet = false
                    val diffDays = ChronoUnit.DAYS.between(baseMonday, savedDate).toInt()
                    val targetPage = (DAY_PAGER_CENTER + diffDays).coerceIn(0, dayPagerState.pageCount - 1)
                    val targetWeek = ScheduleNavigationHelper.weekPageForDayPage(
                        targetPage,
                        DAY_PAGER_CENTER,
                        WEEK_PAGER_CENTER,
                    )
                    scope.launch {
                        jumpToWeek(targetWeek)
                        jumpToDay(targetPage)
                    }
                },
                onDismiss = { showPhotoSheet = false },
            )
        }
    }

    fullScreenPhotoPath?.let { p ->
        FullScreenPhotoDialog(photoPath = p, onDismiss = { fullScreenPhotoPath = null })
    }
}

@Composable
private fun DaySchedulePage(
    date: LocalDate,
    isToday: Boolean,
    nowTime: LocalTime,
    holidayTitle: String?,
    weekEventsLoaded: Boolean,
    weekLoadFailed: Boolean,
    onRetryWeek: () -> Unit,
    dayEvents: List<ScheduleEvent>,
    daySnapshotMarks: List<Triple<Long, String, EventMark>>,
    dayHomeworks: List<Triple<Long, String, Boolean>>,
    customSchedule: CustomDaySchedule?,
    showCustom: Boolean,
    showLessonNumbers: Boolean,
    showBreaks: Boolean,
    onToggleMode: (Boolean) -> Unit,
    onOpenPhotoFullscreen: (String) -> Unit,
    onOpenPhotoEditor: () -> Unit,
    onOpenLesson: (Long) -> Unit,
    onOpenMark: (Long?, String, EventMark) -> Unit,
) {
    val customLessons = customSchedule?.lessons.orEmpty()
    val matchedEvents = remember(customLessons, dayEvents) {
        if (customLessons.isEmpty()) emptyList()
        else PhotoScheduleParser.matchDayLessons(customLessons, dayEvents)
    }
    val perLessonMarks = remember(customLessons, matchedEvents, daySnapshotMarks) {
        if (customLessons.isEmpty()) emptyList()
        else {
            val usedFallbackMarkIds = mutableSetOf<Long>()
            customLessons.mapIndexed { idx, lesson ->
                val matched = matchedEvents.getOrNull(idx)
                val fromEvent = matched?.marks.orEmpty()
                if (fromEvent.isNotEmpty()) {
                    fromEvent.forEach { if (it.id > 0L) usedFallbackMarkIds += it.id }
                    fromEvent
                } else {
                    val extra = daySnapshotMarks.filter { (_, subjName, m) ->
                        m.id !in usedFallbackMarkIds && PhotoScheduleParser.subjectsMatch(lesson.subject, subjName)
                    }
                    extra.forEach { usedFallbackMarkIds += it.third.id }
                    extra.map { it.third }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!holidayTitle.isNullOrBlank()) {
            item(key = "holiday_banner_$date") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Palette.MarkTwo.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Palette.MarkTwo.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Palette.MarkTwo),
                        )
                        Text(
                            text = holidayTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Palette.MarkTwo,
                        )
                    }
                }
            }
        }
        if (customSchedule != null) {
            item(key = "custom_banner_${customSchedule.dateIso}") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, Palette.AccentBlue.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(Modifier.padding(3.dp)) {
                                listOf(true to "По фото", false to "Дневник").forEach { (isPhoto, lbl) ->
                                    val active = showCustom == isPhoto
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) Palette.AccentBlue else Color.Transparent)
                                            .clickable { onToggleMode(isPhoto) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = lbl,
                                            fontSize = 12.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val pPath = customSchedule.photoPath
                            if (!pPath.isNullOrBlank() && File(pPath).exists()) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = Palette.AccentBlue.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { onOpenPhotoFullscreen(pPath) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.Image, null, tint = Palette.AccentBlueSoft, modifier = Modifier.size(15.dp))
                                        Text("Фото", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Palette.AccentBlueSoft)
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onOpenPhotoEditor() },
                            ) {
                                Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Изменить", modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCustom && customSchedule != null) {
            if (customSchedule.lessons.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onOpenPhotoEditor() },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Фото прикреплено", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Нажми «Фото» сверху, чтобы открыть таблицу крупно, или нажми сюда, чтобы распознать ИИ / вписать уроки.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                customSchedule.lessons.forEachIndexed { idx, lesson ->
                    val matched = matchedEvents.getOrNull(idx)
                    val displayMarks = perLessonMarks.getOrNull(idx).orEmpty()
                    val matchedHws = dayHomeworks.filter { (hwSubjId, hwSubjName, _) ->
                        (matched?.subjectId != null && matched.subjectId == hwSubjId) ||
                            PhotoScheduleParser.subjectsMatch(lesson.subject, hwSubjName)
                    }
                    val isHwDone = matchedHws.isNotEmpty() && matchedHws.all { it.third }
                    item(key = "custom_${customSchedule.dateIso}_${lesson.number}_$idx") {
                        CustomLessonCard(
                            lesson = lesson,
                            isToday = isToday,
                            nowTime = nowTime,
                            showLessonNumber = showLessonNumbers,
                            matchedDiaryEvent = matched,
                            displayMarks = displayMarks,
                            isHwDone = isHwDone,
                            onOpenLesson = { if (matched != null && matched.isLesson) onOpenLesson(matched.id) },
                            onOpenMark = { m -> onOpenMark(matched?.subjectId, matched?.subjectName ?: lesson.subject, m) },
                        )
                    }
                    if (showBreaks && idx < customSchedule.lessons.lastIndex) {
                        val next = customSchedule.lessons[idx + 1]
                        val mins = minutesBetweenTimes(lesson.endTime, next.startTime)
                        if (mins in 1..60) {
                            item(key = "cbreak_${lesson.number}_$idx") {
                                BreakRow(mins = mins, range = "${lesson.endTime}–${next.startTime}")
                            }
                        }
                    }
                }
            }
        } else {
            when {
                !weekEventsLoaded && weekLoadFailed -> {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Не удалось загрузить расписание",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Button(onClick = onRetryWeek, shape = RoundedCornerShape(12.dp)) {
                                Text("Повторить")
                            }
                        }
                    }
                }
                !weekEventsLoaded -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(vertical = 72.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                dayEvents.isEmpty() -> {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Уроков нет",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${DateUtils.humanDay(date)} • ${DateUtils.weekday(date)}",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                else -> {
                    dayEvents.forEachIndexed { idx, event ->
                        val matchedHws = dayHomeworks.filter { (hwSubjId, hwSubjName, _) ->
                            (event.subjectId != null && event.subjectId == hwSubjId) ||
                                (!event.subjectName.isNullOrBlank() && PhotoScheduleParser.subjectsMatch(event.subjectName, hwSubjName))
                        }
                        val isHwDone = matchedHws.isNotEmpty() && matchedHws.all { it.third }
                        item(key = "${event.id}_$idx") {
                            LessonCard(
                                event = event,
                                isToday = isToday,
                                nowTime = nowTime,
                                isHwDone = isHwDone,
                                lessonNumber = if (showLessonNumbers && event.isLesson) idx + 1 else null,
                                onOpenLesson = { if (event.isLesson) onOpenLesson(event.id) },
                                onOpenMark = { m -> onOpenMark(event.subjectId, event.subjectName ?: event.title ?: "", m) },
                            )
                        }
                        if (showBreaks && idx < dayEvents.lastIndex) {
                            val next = dayEvents[idx + 1]
                            val endDt = DateUtils.parseDateTime(event.finishAt)
                            val nextStartDt = DateUtils.parseDateTime(next.startAt)
                            if (endDt != null && nextStartDt != null) {
                                val mins = ChronoUnit.MINUTES.between(endDt, nextStartDt).toInt()
                                if (mins in 1..60) {
                                    item(key = "break_${event.id}_$idx") {
                                        BreakRow(
                                            mins = mins,
                                            range = "${DateUtils.timeFromIso(event.finishAt)}–${DateUtils.timeFromIso(next.startAt)}",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}

private fun minutesBetweenTimes(t1: String, t2: String): Int {
    val p1 = runCatching { LocalTime.parse(t1.padStart(5, '0')) }.getOrNull() ?: return -1
    val p2 = runCatching { LocalTime.parse(t2.padStart(5, '0')) }.getOrNull() ?: return -1
    return ChronoUnit.MINUTES.between(p1, p2).toInt()
}

private fun isNowInRange(start: String, end: String, now: LocalTime = LocalTime.now()): Boolean {
    val s = runCatching { LocalTime.parse(start.padStart(5, '0')) }.getOrNull() ?: return false
    val e = runCatching { LocalTime.parse(end.padStart(5, '0')) }.getOrNull() ?: return false
    return !now.isBefore(s) && !now.isAfter(e)
}

@Composable
private fun BreakRow(mins: Int, range: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Rounded.DirectionsRun,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "перемена $mins мин",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = range,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CustomLessonCard(
    lesson: CustomLesson,
    isToday: Boolean,
    nowTime: LocalTime,
    showLessonNumber: Boolean,
    matchedDiaryEvent: ScheduleEvent?,
    displayMarks: List<EventMark>,
    isHwDone: Boolean,
    onOpenLesson: () -> Unit,
    onOpenMark: (EventMark) -> Unit,
) {
    val isCurrent = isToday && isNowInRange(lesson.startTime, lesson.endTime, nowTime)
    val stripeColor = if (isCurrent) Palette.AccentBlue else Palette.MarkFive.copy(alpha = 0.75f)
    val canOpen = matchedDiaryEvent != null && matchedDiaryEvent.isLesson

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = canOpen, onClick = onOpenLesson),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
                .padding(end = 16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(stripeColor),
            )
            Spacer(Modifier.width(14.dp))

            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val meta = buildList {
                        if (showLessonNumber) add("${lesson.number} урок")
                        if (lesson.startTime.isNotBlank() && lesson.endTime.isNotBlank()) add("${lesson.startTime} – ${lesson.endTime}")
                        if (lesson.room.isNotBlank()) add(PhotoScheduleParser.formatRoomLabel(lesson.room))
                    }.joinToString("  ")

                    Text(
                        text = meta,
                        fontSize = 13.sp,
                        color = if (isCurrent) Palette.AccentBlueSoft else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    if (displayMarks.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            displayMarks.forEach { m ->
                                MarkTile(value = m.value, weight = m.weight, size = 34.dp) { onOpenMark(m) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = lesson.subject,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                val controlTags = matchedDiaryEvent?.controlWorkLabels.orEmpty()
                val liveBadge = if (isToday) LessonTimeHelper.liveBadge(lesson.startTime, lesson.endTime, nowTime) else null
                if (controlTags.isNotEmpty() || liveBadge != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (liveBadge != null) {
                            val badgeColor = if (liveBadge.second) Palette.AccentBlue else Color(0xFF38B2AC)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeColor.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = liveBadge.first,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (controlTags.isNotEmpty()) {
                            ControlWorkBadgesRow(controlTags)
                        }
                    }
                }

                val descs = matchedDiaryEvent?.homework?.descriptions?.filter { it.isNotBlank() }.orEmpty()
                if (descs.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isHwDone) Icons.Rounded.CheckCircle else Icons.Rounded.Home,
                            contentDescription = null,
                            tint = if (isHwDone) Palette.MarkFive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isHwDone) "Домашнее задание выполнено" else "ДЗ из дневника",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isHwDone) Palette.MarkFive else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = descs.joinToString("\n"),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (isHwDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonCard(
    event: ScheduleEvent,
    isToday: Boolean,
    nowTime: LocalTime,
    isHwDone: Boolean,
    lessonNumber: Int?,
    onOpenLesson: () -> Unit,
    onOpenMark: (EventMark) -> Unit,
) {
    val isCurrent = isToday && event.isAllDay != true &&
        isNowInRange(DateUtils.timeFromIso(event.startAt), DateUtils.timeFromIso(event.finishAt), nowTime)
    val stripeColor = when {
        event.isAbsent -> Palette.MarkTwo
        isCurrent -> Palette.AccentBlue
        event.source == "EVENTS" -> Palette.HomeworkOrange
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = event.isLesson, onClick = onOpenLesson),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
                .padding(end = 16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(stripeColor),
            )
            Spacer(Modifier.width(14.dp))

            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val meta = buildList {
                        if (lessonNumber != null) add("$lessonNumber урок")
                        if (event.isAllDay == true) add("Весь день")
                        else add("${DateUtils.timeFromIso(event.startAt)} – ${DateUtils.timeFromIso(event.finishAt)}")
                        if (!event.roomNumber.isNullOrBlank()) add("каб. ${event.roomNumber}")
                    }.joinToString("  ")

                    Text(
                        text = meta,
                        fontSize = 13.sp,
                        color = if (isCurrent) Palette.AccentBlueSoft else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (event.isAbsent) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Palette.MarkTwo.copy(alpha = 0.2f),
                            ) {
                                Text(
                                    text = "Н",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Palette.MarkTwo,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (!event.marks.isNullOrEmpty()) {
                            event.marks.forEach { m ->
                                MarkTile(value = m.value, weight = m.weight, size = 34.dp) { onOpenMark(m) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = event.subjectName ?: event.title.orEmpty(),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                val liveBadge = if (isToday && event.isLesson && event.isAllDay != true) {
                    LessonTimeHelper.liveBadge(DateUtils.timeFromIso(event.startAt), DateUtils.timeFromIso(event.finishAt), nowTime)
                } else null
                val controlTags = event.controlWorkLabels
                if (controlTags.isNotEmpty() || liveBadge != null) {
                    Spacer(Modifier.height(7.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (liveBadge != null) {
                            val badgeColor = if (liveBadge.second) Palette.AccentBlue else Color(0xFF38B2AC)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeColor.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = liveBadge.first,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (controlTags.isNotEmpty()) {
                            ControlWorkBadgesRow(controlTags)
                        }
                    }
                }

                if (event.isLesson) {
                    val descs = event.homework?.descriptions?.filter { it.isNotBlank() }.orEmpty()
                    val matCount = (event.homework?.materials?.let { it.countExecute + it.countLearn } ?: 0) +
                        (event.homework?.entries?.sumOf { it.attachments?.size ?: 0 } ?: 0)

                    Spacer(Modifier.height(10.dp))
                    val showDone = isHwDone && descs.isNotEmpty()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (showDone) Icons.Rounded.CheckCircle else Icons.Rounded.Home,
                            contentDescription = null,
                            tint = if (showDone) Palette.MarkFive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (showDone) "Домашнее задание выполнено" else "Домашнее задание",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showDone) Palette.MarkFive else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (descs.isNotEmpty()) descs.joinToString("\n") else "нет домашнего задания",
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (showDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (descs.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                    if (matCount > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = DateUtils.formatMaterialsCount(matCount),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Palette.HomeworkOrange,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlWorkBadgesRow(labels: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        labels.forEach { label ->
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun LessonDetailSheet(
    lessonId: Long,
    uiState: MainUiState,
    viewModel: MainViewModel,
    onMarkClick: (Long?, String, String, EventMark) -> Unit,
) {
    val context = LocalContext.current
    var details by remember(lessonId) { mutableStateOf<LessonDetails?>(null) }
    var errorText by remember(lessonId) { mutableStateOf<String?>(null) }
    val (btnBg, btnFg) = tintedActionButtonColors()

    LaunchedEffect(lessonId) {
        viewModel.getLessonDetails(lessonId)
            .onSuccess { details = it }
            .onFailure { errorText = it.localizedMessage ?: "Не удалось загрузить урок" }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 200.dp, max = 640.dp),
    ) {
        when {
            details != null -> {
                val info = details!!
                val parsedDate = DateUtils.parseIsoDate(info.date)
                val dateLabel = buildString {
                    if (parsedDate != null) append("${DateUtils.humanDay(parsedDate)} • ")
                    append("${info.beginTime} – ${info.endTime}")
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(info.subjectName, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (info.isAbsent) {
                                    Surface(shape = RoundedCornerShape(9.dp), color = Palette.MarkTwo.copy(alpha = 0.2f)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Rounded.EventBusy, null, tint = Palette.MarkTwo, modifier = Modifier.size(14.dp))
                                            Text("Пропуск", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Palette.MarkTwo)
                                        }
                                    }
                                }
                            }
                            if (info.controlWorkLabels.isNotEmpty()) {
                                ControlWorkBadgesRow(info.controlWorkLabels)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                Text(dateLabel, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val teacherName = info.teacher?.fullName
                            if (!teacherName.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Person, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(8.dp))
                                    Text(teacherName, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (info.roomNumber.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Room, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Кабинет ${info.roomNumber}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (info.buildingName.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocationCity, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(8.dp))
                                    Text(info.buildingName, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (!info.resolvedTopic.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.padding(top = 2.dp).size(16.dp), tint = Palette.AccentBlueSoft)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Тема: ${info.resolvedTopic}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            if (!info.resolvedComment.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(Icons.AutoMirrored.Rounded.Notes, null, Modifier.padding(top = 2.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(8.dp))
                                    Text(info.resolvedComment!!, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (!info.conferenceLink.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Button(
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, info.conferenceLink.toUri())) }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Palette.AccentBlue),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.Videocam, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Подключиться к онлайн-уроку")
                                }
                            }
                            if (info.marks.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(info.marks) { m ->
                                        MarkTile(m.value, m.weight) { onMarkClick(info.subjectId, info.subjectName, info.date, m) }
                                    }
                                }
                            }
                        }
                    }

                    info.lessonHomeworks.forEach { hw ->
                        val isDone = uiState.homeworkDoneOverrides[hw.homeworkEntryStudentId] ?: hw.isDone
                        val attachments = remember(hw.attachments) { DiaryRepository.extractAttachments(hw.attachments) }
                        val totalMats = hw.additionalMaterials.size + attachments.size

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                    MySchoolCheckbox(
                                        checked = isDone,
                                        onToggle = { viewModel.toggleHomeworkDone(hw.homeworkEntryStudentId, !isDone) },
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = hw.homework.ifBlank { "Без текстового описания" },
                                            fontSize = 15.sp,
                                            lineHeight = 21.sp,
                                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (totalMats > 0) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = DateUtils.formatMaterialsCount(totalMats),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Palette.HomeworkOrange,
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = { sharePlainText(context, "${info.subjectName}\n${hw.homework}", "Поделиться заданием") },
                                    modifier = Modifier.fillMaxWidth().height(44.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = btnBg, contentColor = btnFg),
                                ) {
                                    Text("Поделиться", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (totalMats > 0) {
                            MaterialsHeader(totalMats)
                            hw.additionalMaterials.forEach { mat ->
                                MaterialItemCard(hw.homeworkEntryId, mat, viewModel)
                            }
                            attachments.forEach { (name, url) ->
                                MaterialItemCard(
                                    homeworkEntryId = hw.homeworkEntryId,
                                    material = HomeworkMaterial(
                                        title = name,
                                        type = "attachments",
                                        typeName = "Вложение",
                                        actionName = "Открыть файл",
                                        urls = listOf(url),
                                    ),
                                    viewModel = viewModel,
                                )
                            }
                        }
                    }
                }
            }
            errorText != null -> {
                Text(
                    text = errorText!!,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            }
            else -> {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}
