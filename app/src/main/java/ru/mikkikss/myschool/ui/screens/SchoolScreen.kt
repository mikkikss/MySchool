package ru.mikkikss.myschool.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mikkikss.myschool.data.AttendanceRecord
import ru.mikkikss.myschool.data.BuffetItem
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.GradeCalculator
import ru.mikkikss.myschool.data.HolidayRange
import ru.mikkikss.myschool.data.HolidayRangeHelper
import ru.mikkikss.myschool.data.RankHistoryPoint
import ru.mikkikss.myschool.data.ScheduleEvent
import ru.mikkikss.myschool.data.SchoolVisitDay
import ru.mikkikss.myschool.data.ServerNotification
import ru.mikkikss.myschool.data.SubjectMarks
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.components.ClassRankingSheet
import ru.mikkikss.myschool.ui.components.MarkDetailSheetContent
import ru.mikkikss.myschool.ui.components.MarkTile
import ru.mikkikss.myschool.ui.components.SubjectRankingSheet
import ru.mikkikss.myschool.ui.theme.Palette
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

private data class SubjectTopItem(
    val subjectId: Long,
    val subjectName: String,
    val rankPlace: Int?,
    val average: Double?,
    val trend: String?,
)

private data class PeriodWindow(
    val title: String,
    val start: LocalDate,
    val end: LocalDate,
    val isCurrent: Boolean,
    val daysLeft: Int,
    val progress: Float,
)

private enum class SchoolExtraSheet { EVENTS, VISITS, PERIODS, BUFFET, RANK_HISTORY }

private fun pluralRecords(n: Int): String {
    val mod100 = n % 100
    val mod10 = n % 10
    val word = when {
        mod100 in 11..14 -> "записей"
        mod10 == 1 -> "запись"
        mod10 in 2..4 -> "записи"
        else -> "записей"
    }
    return "$n $word"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val today = DateUtils.today()
    val todayIso = remember(today) { DateUtils.formatIso(today) }
    val snap = uiState.snapshot
    val subjects = snap?.subjectMarks.orEmpty()
    val myPersonId = uiState.activeChild?.contingentGuid

    val classRanking = remember(snap?.classRanking, uiState.quarterRankings, todayIso) {
        snap?.classRanking?.takeIf { it.isNotEmpty() }
            ?: uiState.quarterRankings[todayIso]
    }
    val rankingFailed = classRanking == null && todayIso in uiState.quarterRankingFailed
    val isRankingLoading = classRanking == null && !rankingFailed && uiState.isSyncing

    LaunchedEffect(todayIso, classRanking) {
        if (classRanking.isNullOrEmpty() && !rankingFailed) {
            viewModel.fetchQuarterRanking(todayIso)
        }
    }

    val meRank = remember(classRanking, myPersonId) {
        classRanking?.firstOrNull { it.personId == myPersonId }
    }
    val monthlyMembersCount = remember(classRanking) {
        classRanking?.count { it.rank.hasMonthly } ?: 0
    }
    val yearlyMembersCount = remember(classRanking) {
        classRanking?.count { it.rank.hasYearly } ?: 0
    }

    val subjectRankingRaw = snap?.subjectRanking.orEmpty()
    val hasMonthlySubjects = remember(subjectRankingRaw) {
        subjectRankingRaw.any { it.rank.hasMonthly }
    }
    var subjectMonthly by remember(hasMonthlySubjects) { mutableStateOf(hasMonthlySubjects) }

    var openedClassTopMonthly by remember { mutableStateOf<Boolean?>(null) }
    var openedSubjectTop by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var openedExtraSheet by remember { mutableStateOf<SchoolExtraSheet?>(null) }
    var openedMarkFactor by remember { mutableStateOf<DayMarkFactor?>(null) }

    val subjectTopRows = remember(subjectRankingRaw, subjects, subjectMonthly) {
        val rankedIds = mutableSetOf<Long>()
        val list = mutableListOf<SubjectTopItem>()
        subjectRankingRaw
            .mapNotNull { sr ->
                val place = sr.rank.place(subjectMonthly).takeIf { it > 0 }
                val avg = sr.rank.average(subjectMonthly).takeIf { it > 0.0 }
                if (place == null && avg == null) return@mapNotNull null
                rankedIds += sr.subjectId
                SubjectTopItem(
                    subjectId = sr.subjectId,
                    subjectName = sr.subjectName,
                    rankPlace = place,
                    average = avg,
                    trend = sr.rank.trendFor(subjectMonthly),
                )
            }
            .sortedWith(
                compareBy<SubjectTopItem> { it.rankPlace ?: Int.MAX_VALUE }
                    .thenByDescending { it.average ?: 0.0 }
            )
            .forEach { list += it }

        subjects.filter { it.subjectId !in rankedIds }.sortedBy { it.subjectName }.forEach { s ->
            val avg = s.average.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
            list += SubjectTopItem(s.subjectId, s.subjectName, null, avg, null)
        }
        list
    }

    // Exact same active quarter + average formula as MarksScreen -> QuarterCalculatorTab
    val activeQuarterStats = remember(subjects) {
        val periods = extractOrderedPeriods(subjects)
        val idx = currentPeriodIndex(subjects, periods)
        val activeTitle = periods.getOrNull(idx)
        val avgs = subjects.mapNotNull { s ->
            val p = if (activeTitle != null) {
                s.periods?.firstOrNull { it.title.trim() == activeTitle }
            } else {
                s.periods?.lastOrNull()
            } ?: return@mapNotNull null
            if (p.marks.isEmpty()) return@mapNotNull null
            val w = GradeCalculator.fromGradeItems(p.marks)
            if (w.isEmpty()) null else GradeCalculator.weightedAverage(w)
        }
        val avgText = if (avgs.isNotEmpty()) GradeCalculator.formatAverage(avgs.average()) else null
        activeTitle to avgText
    }

    // Academic quarter calendar from server periods
    val periodWindows = remember(subjects, today) {
        val map = linkedMapOf<String, Pair<LocalDate, LocalDate>>()
        subjects.forEach { s ->
            s.periods?.forEach { p ->
                val title = p.title.trim()
                val st = DateUtils.parseIsoDate(p.startIso)
                val en = DateUtils.parseIsoDate(p.endIso)
                if (title.isNotBlank() && st != null && en != null && !map.containsKey(title)) {
                    map[title] = st to en
                }
            }
        }
        map.entries.sortedBy { it.value.first }.map { (title, range) ->
            val (st, en) = range
            val totalDays = ChronoUnit.DAYS.between(st, en).coerceAtLeast(1).toFloat()
            val passed = ChronoUnit.DAYS.between(st, today).coerceIn(0, totalDays.toLong()).toFloat()
            val left = ChronoUnit.DAYS.between(today, en).toInt().coerceAtLeast(0)
            val isCur = !today.isBefore(st) && !today.isAfter(en)
            PeriodWindow(title, st, en, isCur, left, (passed / totalDays).coerceIn(0f, 1f))
        }
    }
    val currentWindow = remember(periodWindows) { periodWindows.firstOrNull { it.isCurrent } }
    val holidayRanges = remember(snap?.holidayDates) {
        HolidayRangeHelper.groupRanges(snap?.holidayDates.orEmpty())
    }
    val activeHolidayRange = remember(holidayRanges, today) {
        holidayRanges.firstOrNull { !today.isBefore(it.start) && !today.isAfter(it.end) }
    }
    val upcomingHolidayRanges = remember(holidayRanges, today) {
        holidayRanges.filter { !it.end.isBefore(today) }
    }

    val rankHistory = snap?.rankHistory.orEmpty()
    val notifications = snap?.notifications.orEmpty()
    val visits = snap?.visits.orEmpty()
    val attendance = snap?.attendance.orEmpty()
    val buffetMenu = snap?.buffetMenu.orEmpty()
    val weekAbsences = remember(uiState.weekEventsMap) {
        uiState.weekEventsMap.values.flatten().filter { it.isAbsent }.distinctBy { it.id }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Class rating header
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ТОП КЛАССА",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(Icons.Rounded.EmojiEvents, null, tint = Palette.Gold, modifier = Modifier.size(16.dp))
            }
        }

        // Two big panels: За месяц (30 дней) and За год
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val monthPlace = meRank?.rank?.rankPlace30?.takeIf { it > 0 }
                val monthAvg = meRank?.rank?.averageMarkFive30?.takeIf { it > 0.0 }
                RatingPeriodCard(
                    title = "За месяц",
                    pill = "30 дней",
                    icon = Icons.Rounded.CalendarMonth,
                    place = monthPlace,
                    average = monthAvg,
                    total = monthlyMembersCount.takeIf { it > 0 },
                    emptySubtitle = "Последние 30 дней",
                    accent = Palette.AccentBlue,
                    borderColor = Palette.AccentBlue.copy(alpha = 0.45f),
                    isLoading = isRankingLoading || (monthPlace == null && uiState.isSyncing),
                    modifier = Modifier.weight(1f),
                    onClick = { openedClassTopMonthly = true },
                )

                val yearPlace = meRank?.rank?.rankPlace?.takeIf { it > 0 }
                val yearAvg = meRank?.rank?.averageMarkFive?.takeIf { it > 0.0 }
                RatingPeriodCard(
                    title = "За год",
                    pill = "Весь год",
                    icon = Icons.Rounded.Star,
                    place = yearPlace,
                    average = yearAvg,
                    total = yearlyMembersCount.takeIf { it > 0 },
                    emptySubtitle = "Общий рейтинг",
                    accent = Palette.Gold,
                    borderColor = Palette.Gold.copy(alpha = 0.40f),
                    isLoading = isRankingLoading || (yearPlace == null && uiState.isSyncing),
                    modifier = Modifier.weight(1f),
                    onClick = { openedClassTopMonthly = false },
                )
            }
        }

        // 30-day Rank Dynamics Chart (clickable -> shows exact causes of every spike!)
        if (rankHistory.size >= 2) {
            item {
                RankHistoryChartCard(
                    history = rankHistory,
                    onClick = { openedExtraSheet = SchoolExtraSheet.RANK_HISTORY },
                )
            }
        }

        // Quarter Calculator shortcut (synced identically with QuarterCalculatorTab)
        item {
            val (quarterTitle, currentAvgText) = activeQuarterStats
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { viewModel.openQuarterCalculator() },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Palette.AccentBlue.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Calculate, null, tint = Palette.AccentBlue, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Калькулятор четверти", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (!quarterTitle.isNullOrBlank()) "$quarterTitle • точный балл и прогноз"
                            else "Точный балл и сколько нужно до цели",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (currentAvgText != null) {
                        Surface(shape = RoundedCornerShape(10.dp), color = Palette.AccentBlue.copy(alpha = 0.16f)) {
                            Text(
                                text = currentAvgText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Palette.AccentBlueSoft,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Current Quarter Progress or Active Vacation Card
        if (currentWindow != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { openedExtraSheet = SchoolExtraSheet.PERIODS },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.DateRange, null, tint = Palette.MarkFive, modifier = Modifier.size(18.dp))
                                Text(currentWindow.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "осталось ${currentWindow.daysLeft} дн. • до ${DateUtils.shortDay(currentWindow.end)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Palette.MarkFive,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { currentWindow.progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = Palette.MarkFive,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        )
                    }
                }
            }
        } else if (activeHolidayRange != null) {
            item {
                val daysLeft = ChronoUnit.DAYS.between(today, activeHolidayRange.end).toInt().coerceAtLeast(0)
                val passed = ChronoUnit.DAYS.between(activeHolidayRange.start, today).toInt().coerceAtLeast(0)
                val progress = ((passed + 1).toFloat() / activeHolidayRange.daysCount.toFloat()).coerceIn(0f, 1f)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { openedExtraSheet = SchoolExtraSheet.PERIODS },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Palette.MarkTwo.copy(alpha = 0.12f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.DateRange, null, tint = Palette.MarkTwo, modifier = Modifier.size(18.dp))
                                Text(activeHolidayRange.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.MarkTwo)
                            }
                            Text(
                                text = if (daysLeft > 0) "ещё $daysLeft дн. • до ${DateUtils.shortDay(activeHolidayRange.end)}"
                                else "последний день",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Palette.MarkTwo,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = Palette.MarkTwo,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        )
                    }
                }
            }
        }

        // Server Data Hub: Events Feed + Attendance/Visits (+ Buffet if supported by region)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SchoolMiniTile(
                    icon = Icons.Rounded.NotificationsActive,
                    tint = Color(0xFF8B7CFF),
                    title = "События",
                    subtitle = if (notifications.isNotEmpty()) pluralRecords(notifications.size) else "Лента дневника",
                    modifier = Modifier.weight(1f),
                    onClick = { openedExtraSheet = SchoolExtraSheet.EVENTS },
                )
                val visitsSummary = when {
                    visits.isNotEmpty() -> "вход ${visits.first().inTime}"
                    attendance.isNotEmpty() -> pluralRecords(attendance.size)
                    weekAbsences.isNotEmpty() -> "пропусков: ${weekAbsences.size}"
                    else -> "Входы и пропуски"
                }
                SchoolMiniTile(
                    icon = Icons.Rounded.DoorFront,
                    tint = Color(0xFF28B8A5),
                    title = "Посещаемость",
                    subtitle = visitsSummary,
                    modifier = Modifier.weight(1f),
                    onClick = { openedExtraSheet = SchoolExtraSheet.VISITS },
                )
            }
        }

        if (buffetMenu.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { openedExtraSheet = SchoolExtraSheet.BUFFET },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Palette.HomeworkOrange.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Restaurant, null, tint = Palette.HomeworkOrange, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Меню столовой", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Сегодня • ${buffetMenu.size} позиций", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Top by subjects header + Month/Year switch
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ТОП ПО ПРЕДМЕТАМ",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(Modifier.padding(3.dp)) {
                        listOf(true to "Месяц", false to "Год").forEach { (isMonth, label) ->
                            val selected = subjectMonthly == isMonth
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Palette.AccentBlue else Color.Transparent)
                                    .clickable { subjectMonthly = isMonth }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subject tops card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                if (subjectTopRows.isEmpty()) {
                    Text(
                        text = "Рейтинг по предметам появится после загрузки оценок",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        subjectTopRows.forEachIndexed { idx, row ->
                            val place = row.rankPlace
                            val (mBg, mFg) = if (place != null) Palette.medalColors(place) else (Color.Transparent to Color.Unspecified)
                            val badgeBg = if (mBg == Color.Transparent) MaterialTheme.colorScheme.surfaceContainerHigh else mBg
                            val badgeFg = if (mFg == Color.Unspecified) MaterialTheme.colorScheme.onSurface else mFg

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { openedSubjectTop = row.subjectId to row.subjectName }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(badgeBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = place?.toString() ?: "•",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeFg,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = row.subjectName,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (place != null) {
                                            if (subjectMonthly) "$place место за месяц" else "$place место в классе"
                                        } else {
                                            "Открыть топ класса"
                                        },
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                when (row.trend?.lowercase(Locale.ROOT)) {
                                    "up" -> Icon(
                                        Icons.AutoMirrored.Rounded.TrendingUp,
                                        null,
                                        tint = Palette.MarkFive,
                                        modifier = Modifier.padding(end = 6.dp).size(16.dp),
                                    )
                                    "down" -> Icon(
                                        Icons.AutoMirrored.Rounded.TrendingDown,
                                        null,
                                        tint = Palette.MarkTwo,
                                        modifier = Modifier.padding(end = 6.dp).size(16.dp),
                                    )
                                }
                                if (row.average != null && row.average > 0.0) {
                                    val c = Palette.averageColor(row.average)
                                    Surface(shape = RoundedCornerShape(9.dp), color = c.copy(alpha = 0.16f)) {
                                        Text(
                                            text = String.format(Locale.US, "%.2f", row.average),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                }
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (idx != subjectTopRows.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 60.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }

    openedClassTopMonthly?.let { isMonth ->
        ModalBottomSheet(
            onDismissRequest = { openedClassTopMonthly = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            ClassRankingSheet(
                initialMonthly = isMonth,
                queryDate = todayIso,
                viewModel = viewModel,
                uiState = uiState,
            )
        }
    }

    openedSubjectTop?.let { (id, name) ->
        ModalBottomSheet(
            onDismissRequest = { openedSubjectTop = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            SubjectRankingSheet(
                subjectId = id,
                subjectName = name,
                initialMonthly = subjectMonthly,
                viewModel = viewModel,
                uiState = uiState,
            )
        }
    }

    openedExtraSheet?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { openedExtraSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            when (sheet) {
                SchoolExtraSheet.EVENTS -> EventsFeedSheet(notifications)
                SchoolExtraSheet.VISITS -> VisitsAndAttendanceSheet(visits, attendance, weekAbsences)
                SchoolExtraSheet.PERIODS -> QuartersCalendarSheet(periodWindows, upcomingHolidayRanges)
                SchoolExtraSheet.BUFFET -> BuffetMenuSheet(buffetMenu)
                SchoolExtraSheet.RANK_HISTORY -> RankDynamicsSheet(
                    history = rankHistory,
                    subjects = subjects,
                    marksByDate = snap?.marksByDate.orEmpty(),
                    onOpenMark = { openedMarkFactor = it },
                )
            }
        }
    }

    openedMarkFactor?.let { mf ->
        ModalBottomSheet(
            onDismissRequest = { openedMarkFactor = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            MarkDetailSheetContent(
                markId = mf.markId,
                subjectName = mf.subjectName,
                fallbackValue = mf.value,
                fallbackWeight = mf.weight,
                fallbackForm = mf.form,
                fallbackComment = mf.comment,
                fallbackDate = mf.dateIso,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun RankHistoryChartCard(
    history: List<RankHistoryPoint>,
    onClick: () -> Unit,
) {
    val first = history.first().rankPlace
    val last = history.last().rankPlace
    val best = history.minOf { it.rankPlace }
    val delta = first - last // positive means moved UP in rank (lower place number!)
    val lineColor = when {
        delta > 0 -> Palette.MarkFive
        delta < 0 -> Palette.MarkTwo
        else -> Palette.AccentBlue
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ShowChart, null, tint = lineColor, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Динамика (30 дн.)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val badgeText = when {
                        delta > 0 -> "+$delta • топ #$best"
                        delta < 0 -> "$delta • топ #$best"
                        else -> "топ #$best"
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = lineColor.copy(alpha = 0.16f)) {
                        Text(
                            text = badgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = lineColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Подробнее",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                val minPlace = history.minOf { it.rankPlace }.toFloat()
                val maxPlace = history.maxOf { it.rankPlace }.toFloat()
                val span = (maxPlace - minPlace).coerceAtLeast(1f)
                val padX = 10.dp.toPx()
                val padY = 8.dp.toPx()
                val w = (size.width - padX * 2).coerceAtLeast(1f)
                val h = (size.height - padY * 2).coerceAtLeast(1f)

                val pts = history.mapIndexed { i, p ->
                    val x = padX + (i.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                    val norm = (p.rankPlace - minPlace) / span
                    val y = padY + norm * h
                    Offset(x, y)
                }

                val strokePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val cur = pts[i]
                        val cx = (prev.x + cur.x) / 2f
                        cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(pts.last().x, size.height)
                    lineTo(pts.first().x, size.height)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                    ),
                )
                drawPath(
                    path = strokePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = pts.last())
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = pts.last())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val d1 = DateUtils.parseIsoDate(history.first().date)?.let { DateUtils.shortDay(it) } ?: history.first().date
                val d2 = DateUtils.parseIsoDate(history.last().date)?.let { DateUtils.shortDay(it) } ?: history.last().date
                Text("$d1 (#$first)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Нажми, чтобы разобрать скачки", fontSize = 11.sp, color = Palette.AccentBlueSoft)
                Text("$d2 (#$last)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

private data class DayMarkFactor(
    val markId: Long,
    val dateIso: String,
    val subjectName: String,
    val value: String,
    val weight: Int,
    val form: String,
    val comment: String?,
)

private data class RankJumpEvent(
    val index: Int,
    val dateIso: String,
    val fromPlace: Int,
    val toPlace: Int,
    val delta: Int, // positive = climbed up!
)

@Composable
private fun RankDynamicsSheet(
    history: List<RankHistoryPoint>,
    subjects: List<SubjectMarks>,
    marksByDate: List<ru.mikkikss.myschool.data.DateMark>,
    onOpenMark: (DayMarkFactor) -> Unit,
) {
    // Combine all marks from both subjectMarks periods and marksByDate, deduplicated
    val allMarksByDate = remember(subjects, marksByDate) {
        val seen = HashSet<String>()
        val list = mutableListOf<DayMarkFactor>()
        marksByDate.forEach { m ->
            val d = m.lessonDate.take(10)
            val key = "${m.id}_${d}_${m.subjectName}_${m.value}"
            if (d.isNotBlank() && seen.add(key)) {
                list += DayMarkFactor(m.id, d, m.subjectName, m.value, m.weight, m.controlFormName, m.comment)
            }
        }
        subjects.forEach { subj ->
            subj.periods?.forEach { p ->
                p.marks.forEach { g ->
                    val d = g.date.take(10)
                    val key = "${g.id}_${d}_${subj.subjectName}_${g.value}"
                    if (d.isNotBlank() && seen.add(key)) {
                        list += DayMarkFactor(g.id, d, subj.subjectName, g.value, g.weight, g.controlFormName, g.comment)
                    }
                }
            }
        }
        list.groupBy { it.dateIso }
    }

    val jumps = remember(history) {
        buildList {
            for (i in 1 until history.size) {
                val prev = history[i - 1]
                val cur = history[i]
                if (prev.rankPlace != cur.rankPlace) {
                    add(
                        RankJumpEvent(
                            index = i,
                            dateIso = cur.date,
                            fromPlace = prev.rankPlace,
                            toPlace = cur.rankPlace,
                            delta = prev.rankPlace - cur.rankPlace,
                        )
                    )
                }
            }
        }.reversed()
    }

    // Default selection: latest jump (or last point) so the user immediately sees a meaningful change!
    var selectedIdx by remember(history) {
        mutableIntStateOf(jumps.firstOrNull()?.index ?: history.lastIndex.coerceAtLeast(0))
    }

    val selPoint = history.getOrNull(selectedIdx) ?: history.last()
    val prevPoint = history.getOrNull(selectedIdx - 1)
    val selDelta = if (prevPoint != null) prevPoint.rankPlace - selPoint.rankPlace else 0
    val selDate = DateUtils.parseIsoDate(selPoint.date)

    // Marks received on the selected date or 1 day prior (accounting for MySchool's ~1 day rating recalc lag)
    val influencingMarks = remember(selPoint.date, allMarksByDate) {
        val d = DateUtils.parseIsoDate(selPoint.date)
        if (d == null) {
            allMarksByDate[selPoint.date.take(10)].orEmpty()
        } else {
            val d0 = DateUtils.formatIso(d)
            val d1 = DateUtils.formatIso(d.minusDays(1))
            (allMarksByDate[d0].orEmpty() + allMarksByDate[d1].orEmpty())
                .sortedByDescending { it.dateIso }
        }
    }

    val minPlace = remember(history) { history.minOf { it.rankPlace } }
    val maxPlace = remember(history) { history.maxOf { it.rankPlace } }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp, max = 660.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("Динамика рейтинга", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Нажимай или веди пальцем по графику — покажем оценки за этот день",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Interactive scrubber chart
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dateTitle = selDate?.let { "${DateUtils.humanDay(it)} (${DateUtils.weekday(it)})" } ?: selPoint.date
                        Text(dateTitle, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(8.dp), color = Palette.AccentBlue.copy(alpha = 0.18f)) {
                                Text(
                                    text = "${selPoint.rankPlace} место",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Palette.AccentBlueSoft,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            if (selDelta != 0) {
                                val up = selDelta > 0
                                val c = if (up) Palette.MarkFive else Palette.MarkTwo
                                Surface(shape = RoundedCornerShape(8.dp), color = c.copy(alpha = 0.18f)) {
                                    Text(
                                        text = if (up) "▲ +$selDelta" else "▼ $selDelta",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            modifier = Modifier.height(126.dp).padding(end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End,
                        ) {
                            Text("#$minPlace", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Palette.MarkFive)
                            if (maxPlace - minPlace >= 2) {
                                Text("#${(minPlace + maxPlace) / 2}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("#$maxPlace", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(126.dp)
                                .pointerInput(history) {
                                    fun pickAtX(x: Float) {
                                        val padX = 12.dp.toPx()
                                        val w = (size.width - padX * 2).coerceAtLeast(1f)
                                        val frac = ((x - padX) / w).coerceIn(0f, 1f)
                                        selectedIdx = kotlin.math.round(frac * (history.size - 1)).toInt()
                                            .coerceIn(0, history.lastIndex)
                                    }
                                    detectTapGestures { offset -> pickAtX(offset.x) }
                                }
                                .pointerInput(history) {
                                    fun pickAtX(x: Float) {
                                        val padX = 12.dp.toPx()
                                        val w = (size.width - padX * 2).coerceAtLeast(1f)
                                        val frac = ((x - padX) / w).coerceIn(0f, 1f)
                                        selectedIdx = kotlin.math.round(frac * (history.size - 1)).toInt()
                                            .coerceIn(0, history.lastIndex)
                                    }
                                    detectHorizontalDragGestures { change, _ ->
                                        pickAtX(change.position.x)
                                    }
                                }
                        ) {
                            val span = (maxPlace - minPlace).coerceAtLeast(1).toFloat()
                            val padX = 12.dp.toPx()
                            val padY = 12.dp.toPx()
                            val w = (size.width - padX * 2).coerceAtLeast(1f)
                            val h = (size.height - padY * 2).coerceAtLeast(1f)

                            val pts = history.mapIndexed { i, p ->
                                val x = padX + (i.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                                val norm = (p.rankPlace - minPlace) / span
                                val y = padY + norm * h
                                Offset(x, y)
                            }

                            // Subtle horizontal grid lines
                            listOf(0f, 0.5f, 1f).forEach { f ->
                                val gy = padY + f * h
                                drawLine(
                                    color = Color.White.copy(alpha = 0.06f),
                                    start = Offset(padX, gy),
                                    end = Offset(size.width - padX, gy),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }

                            val strokePath = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                for (i in 1 until pts.size) {
                                    val prev = pts[i - 1]
                                    val cur = pts[i]
                                    val cx = (prev.x + cur.x) / 2f
                                    cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(strokePath)
                                lineTo(pts.last().x, size.height)
                                lineTo(pts.first().x, size.height)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    listOf(Palette.AccentBlue.copy(alpha = 0.28f), Color.Transparent)
                                ),
                            )
                            drawPath(
                                path = strokePath,
                                color = Palette.AccentBlue,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )

                            // Mark all jump days with subtle green/red dots
                            for (i in 1 until history.size) {
                                val d = history[i - 1].rankPlace - history[i].rankPlace
                                if (d != 0) {
                                    drawCircle(
                                        color = if (d > 0) Palette.MarkFive else Palette.MarkTwo,
                                        radius = 3.5.dp.toPx(),
                                        center = pts[i],
                                    )
                                }
                            }

                            // Selected scrubber vertical line + glowing ring
                            val selPt = pts[selectedIdx.coerceIn(0, pts.lastIndex)]
                            drawLine(
                                color = Color.White.copy(alpha = 0.30f),
                                start = Offset(selPt.x, padY * 0.5f),
                                end = Offset(selPt.x, size.height - 4.dp.toPx()),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                            drawCircle(color = Palette.AccentBlue.copy(alpha = 0.35f), radius = 10.dp.toPx(), center = selPt)
                            drawCircle(color = Palette.AccentBlueSoft, radius = 5.5.dp.toPx(), center = selPt)
                            drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = selPt)
                        }
                    }
                }
            }
        }

        // Influencing marks for the selected day
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        text = "ОЦЕНКИ ЗА ЭТОТ И ПРЕДЫДУЩИЙ ДЕНЬ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (influencingMarks.isEmpty()) {
                        Text(
                            text = if (selDelta != 0) {
                                "У тебя в эти дни оценок не было — изменение места произошло из-за оценок одноклассников или пересчёта за прошлые дни."
                            } else {
                                "В эти дни новых оценок не выставлялось."
                            },
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        influencingMarks.forEach { m ->
                            val md = DateUtils.parseIsoDate(m.dateIso)?.let { DateUtils.shortDay(it) } ?: m.dateIso
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenMark(m) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MarkTile(value = m.value, weight = m.weight, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(m.subjectName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val sub = listOf(md, m.form).filter { it.isNotBlank() }.joinToString(" • ")
                                    Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full timeline of every jump up or down
        if (jumps.isNotEmpty()) {
            item {
                Text(
                    text = "ВСЕ СКАЧКИ РЕЙТИНГА (${jumps.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            items(jumps, key = { "${it.dateIso}_${it.index}" }) { j ->
                val up = j.delta > 0
                val c = if (up) Palette.MarkFive else Palette.MarkTwo
                val isSel = selectedIdx == j.index
                val jd = DateUtils.parseIsoDate(j.dateIso)
                val dayMarks = remember(j.dateIso, allMarksByDate) {
                    if (jd == null) allMarksByDate[j.dateIso.take(10)].orEmpty()
                    else (allMarksByDate[DateUtils.formatIso(jd)].orEmpty() + allMarksByDate[DateUtils.formatIso(jd.minusDays(1))].orEmpty())
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .then(if (isSel) Modifier.border(1.3.dp, Palette.AccentBlue, RoundedCornerShape(16.dp)) else Modifier)
                        .clickable { selectedIdx = j.index },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSel) Palette.AccentBlue.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceContainer
                    ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = jd?.let { DateUtils.shortDay(it) } ?: j.dateIso,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "#${j.fromPlace} → #${j.toPlace}",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val summary = if (dayMarks.isNotEmpty()) {
                                dayMarks.take(3).joinToString(", ") { "${it.subjectName.take(12)} (${it.value})" }
                            } else {
                                "Сдвиг за счёт класса / пересчёт"
                            }
                            Text(
                                text = summary,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(9.dp), color = c.copy(alpha = 0.18f)) {
                            Text(
                                text = if (up) "▲ +${j.delta}" else "▼ ${j.delta}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = c,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolMiniTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun EventsFeedSheet(items: List<ServerNotification>) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 620.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("Лента событий", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Последние уведомления от сервера дневника", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
        }
        if (items.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Text(
                        text = "Новых событий с сервера пока нет (или этот регион не отдаёт ленту уведомлений).",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(items, key = { it.id }) { n ->
                val accent = when {
                    n.markValue != null -> Palette.gradeColor(n.markValue)
                    n.eventType.contains("homework", true) -> Palette.HomeworkOrange
                    else -> Palette.AccentBlueSoft
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (n.subtitle.isNotBlank()) {
                                Text(n.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (n.datetime.isNotBlank()) {
                                val d = DateUtils.parseIsoDate(n.datetime)
                                val t = DateUtils.timeFromIso(n.datetime)
                                val stamp = buildString {
                                    if (d != null) append(DateUtils.shortDay(d))
                                    if (t.isNotBlank()) append(if (isNotEmpty()) " в $t" else t)
                                }.ifBlank { n.datetime.take(16) }
                                Text(stamp, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisitsAndAttendanceSheet(
    visits: List<SchoolVisitDay>,
    attendance: List<AttendanceRecord>,
    weekAbsences: List<ScheduleEvent>,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 620.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Посещаемость и проходы", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        if (visits.isNotEmpty()) {
            item {
                Text("ТУРНИКЕТ (ВХОД / ВЫХОД)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(visits) { v ->
                val d = DateUtils.parseIsoDate(v.date)?.let { DateUtils.humanDay(it) } ?: v.date
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(d, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (v.duration.isNotBlank()) {
                                Text("В школе: ${v.duration}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            text = listOf(v.inTime, v.outTime).filter { it.isNotBlank() }.joinToString(" → "),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Palette.MarkFive,
                        )
                    }
                }
            }
        }
        if (attendance.isNotEmpty() || weekAbsences.isNotEmpty()) {
            item {
                Text("ПРОПУСКИ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(attendance) { a ->
                val d = DateUtils.parseIsoDate(a.date)?.let { DateUtils.humanDay(it) } ?: a.date
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.EventBusy, null, tint = Palette.MarkTwo, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("$d • ${a.reason}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (a.description.isNotBlank()) {
                                Text(a.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            items(weekAbsences) { ev ->
                val d = DateUtils.parseIsoDate(ev.startAt)?.let { DateUtils.shortDay(it) } ?: ""
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.EventBusy, null, tint = Palette.MarkTwo, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(ev.subjectName ?: ev.title ?: "Урок", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("$d • ${DateUtils.timeFromIso(ev.startAt)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (visits.isEmpty() && attendance.isEmpty() && weekAbsences.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Text(
                        text = "Пропусков не найдено, а данных турникета за последние 14 дней сервер не прислал.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuartersCalendarSheet(
    windows: List<PeriodWindow>,
    holidays: List<HolidayRange>,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 600.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Учебные периоды и каникулы", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        items(windows) { w ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (w.isCurrent) Palette.AccentBlue.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceContainer
                ),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(w.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${DateUtils.shortDay(w.start)} — ${DateUtils.shortDay(w.end)}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (w.isCurrent) {
                        Text(
                            text = "Идёт сейчас • осталось ${w.daysLeft} дн.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Palette.AccentBlueSoft,
                        )
                    }
                }
            }
        }
        if (holidays.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "КАНИКУЛЫ И ПРАЗДНИКИ",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            items(holidays, key = { "${it.start}_${it.title}" }) { h ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Palette.MarkTwo.copy(alpha = 0.10f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(h.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.MarkTwo)
                            if (h.daysCount > 1) {
                                Text("${h.daysCount} дн.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (h.start == h.end) DateUtils.shortDay(h.start)
                            else "${DateUtils.shortDay(h.start)} — ${DateUtils.shortDay(h.end)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BuffetMenuSheet(items: List<BuffetItem>) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 600.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("Меню столовой", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        items(items) { b ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        val sub = listOf(b.category, b.weight).filter { it.isNotBlank() }.joinToString(" • ")
                        if (sub.isNotBlank()) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (b.price.isNotBlank()) {
                        Text("${b.price} ₽", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.HomeworkOrange)
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingPeriodCard(
    title: String,
    pill: String,
    icon: ImageVector,
    place: Int?,
    average: Double?,
    total: Int?,
    emptySubtitle: String,
    accent: Color,
    borderColor: Color,
    isLoading: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val placeAccent = when (place) {
        1 -> Palette.Gold
        2 -> Palette.Silver
        3 -> Palette.Bronze
        else -> accent
    }

    Card(
        modifier = modifier
            .height(144.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.2.dp, borderColor, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = pill,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }

            Text(
                text = when {
                    place != null -> "$place место"
                    isLoading -> "..."
                    else -> "Нет данных"
                },
                fontSize = if (place != null) 22.sp else 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = when {
                    place != null && place <= 3 -> placeAccent
                    place != null -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
            )

            Column {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val subLine = buildString {
                    if (average != null) {
                        append("Балл ${String.format(Locale.US, "%.2f", average)}")
                        if (total != null && total > 0) append(" • из $total")
                    } else {
                        append(emptySubtitle)
                    }
                }
                Text(
                    text = subLine,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
