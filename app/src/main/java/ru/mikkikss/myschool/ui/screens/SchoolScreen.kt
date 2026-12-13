package ru.mikkikss.myschool.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.GradeCalculator
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.components.ClassRankingSheet
import ru.mikkikss.myschool.ui.components.SubjectRankingSheet
import ru.mikkikss.myschool.ui.theme.Palette
import java.util.Locale

private data class SubjectTopItem(
    val subjectId: Long,
    val subjectName: String,
    val rankPlace: Int?,
    val average: Double?,
    val trend: String?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val today = remember { DateUtils.today() }
    val todayIso = remember(today) { DateUtils.formatIso(today) }
    val subjects = uiState.snapshot?.subjectMarks.orEmpty()
    val myPersonId = uiState.activeChild?.contingentGuid

    val classRanking = remember(uiState.snapshot?.classRanking, uiState.quarterRankings, todayIso) {
        uiState.snapshot?.classRanking?.takeIf { it.isNotEmpty() }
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

    val subjectRankingRaw = uiState.snapshot?.subjectRanking.orEmpty()
    val hasMonthlySubjects = remember(subjectRankingRaw) {
        subjectRankingRaw.any { it.rank.hasMonthly }
    }
    var subjectMonthly by remember(hasMonthlySubjects) { mutableStateOf(hasMonthlySubjects) }

    var openedClassTopMonthly by remember { mutableStateOf<Boolean?>(null) }
    var openedSubjectTop by remember { mutableStateOf<Pair<Long, String>?>(null) }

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

        // Honest explanation of server-side calculation bug in MySchool
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Palette.MarkThree.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, Palette.MarkThree.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = Palette.MarkThree,
                        modifier = Modifier.padding(top = 1.dp).size(17.dp),
                    )
                    Text(
                        text = "Балл в топе может отличаться от реального — это ошибка подсчёта на стороне «Моей школы» (сервер считает рейтинг не по четвертям и с задержкой). Точный балл за четверть смотри ниже в Калькуляторе.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
