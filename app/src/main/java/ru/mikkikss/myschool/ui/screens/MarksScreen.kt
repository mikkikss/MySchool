package ru.mikkikss.myschool.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mikkikss.myschool.data.DateMark
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.FinalsReportFormatter
import ru.mikkikss.myschool.data.GradeCalculator
import ru.mikkikss.myschool.data.GradeCalculator.WeightedGrade
import ru.mikkikss.myschool.data.GradeItem
import ru.mikkikss.myschool.data.MarksAnalytics
import ru.mikkikss.myschool.data.ShareReportFormatter
import ru.mikkikss.myschool.data.SubjectMarks
import ru.mikkikss.myschool.data.SubjectPeriod
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.components.MarkDetailSheetContent
import ru.mikkikss.myschool.ui.components.MarkTile
import ru.mikkikss.myschool.ui.components.SubjectRankingSheet
import ru.mikkikss.myschool.ui.theme.Palette

private data class CalcTarget(
    val subjectName: String,
    val periodTitle: String,
    val grades: List<WeightedGrade>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarksScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val subTab = uiState.marksSubTabIndex
    val subjects = uiState.snapshot?.subjectMarks.orEmpty()
    val dateMarks = uiState.snapshot?.marksByDate.orEmpty()
    val subjectRanks = remember(uiState.snapshot?.subjectRanking) {
        uiState.snapshot?.subjectRanking.orEmpty().associateBy { it.subjectId }
    }
    val threshold = uiState.settings.roundingThreshold

    var selectedMarkSheet by remember { mutableStateOf<Pair<String, GradeItem>?>(null) }
    var selectedDateMark by remember { mutableStateOf<DateMark?>(null) }
    var calcSheetTarget by remember { mutableStateOf<CalcTarget?>(null) }
    var rankSheetTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Capsule 3-mode toggle
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
            ) {
                listOf("По предмету", "По дате", "Калькулятор").forEachIndexed { idx, label ->
                    val active = subTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (active) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                            .clickable { viewModel.selectMarksSubTab(idx) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        when (subTab) {
            0 -> MarksBySubjectTab(
                subjects = subjects,
                subjectRanks = subjectRanks.mapValues { it.value.rank.rankPlace }.filterValues { it > 0 },
                threshold = threshold,
                cardScale = uiState.settings.subjectCardScale,
                onMarkClick = { s, g -> selectedMarkSheet = s to g },
                onCalcClick = { target -> calcSheetTarget = target },
                onRankClick = { id, name -> rankSheetTarget = id to name },
            )
            1 -> MarksByDateTab(
                marks = dateMarks,
                sortByPlaced = uiState.settings.marksDateSortByPlaced,
                onToggleSortByPlaced = { byPlaced ->
                    viewModel.updateSettings { it.copy(marksDateSortByPlaced = byPlaced) }
                },
                onMarkClick = { selectedDateMark = it },
            )
            else -> QuarterCalculatorTab(
                subjects = subjects,
                threshold = threshold,
                cardScale = uiState.settings.subjectCardScale,
                onThresholdChange = { t -> viewModel.updateSettings { it.copy(roundingThreshold = t) } },
                onOpenSubjectCalc = { target -> calcSheetTarget = target },
            )
        }
    }

    selectedMarkSheet?.let { (subj, g) ->
        ModalBottomSheet(
            onDismissRequest = { selectedMarkSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            MarkDetailSheetContent(
                markId = g.id,
                subjectName = subj,
                fallbackValue = g.value,
                fallbackWeight = g.weight,
                fallbackForm = g.controlFormName,
                fallbackComment = g.comment,
                fallbackDate = g.date,
                viewModel = viewModel,
            )
        }
    }

    selectedDateMark?.let { m ->
        ModalBottomSheet(
            onDismissRequest = { selectedDateMark = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            MarkDetailSheetContent(
                markId = m.id,
                subjectName = m.subjectName,
                fallbackValue = m.value,
                fallbackWeight = m.weight,
                fallbackForm = m.controlFormName,
                fallbackComment = m.comment,
                fallbackDate = m.lessonDate,
                viewModel = viewModel,
            )
        }
    }

    calcSheetTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { calcSheetTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            SubjectCalculatorSheet(
                target = target,
                initialThreshold = threshold,
                onThresholdChange = { t -> viewModel.updateSettings { it.copy(roundingThreshold = t) } },
            )
        }
    }

    rankSheetTarget?.let { (id, name) ->
        ModalBottomSheet(
            onDismissRequest = { rankSheetTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            SubjectRankingSheet(
                subjectId = id,
                subjectName = name,
                viewModel = viewModel,
                uiState = uiState,
            )
        }
    }
}

internal fun extractOrderedPeriods(subjects: List<SubjectMarks>): List<String> {
    val map = linkedMapOf<String, String>()
    subjects.forEach { s ->
        s.periods?.forEach { p ->
            val key = p.title.trim()
            if (key.isNotBlank() && !map.containsKey(key)) map[key] = p.startIso
        }
    }
    return map.entries.sortedBy { it.value }.map { it.key }
}

internal fun currentPeriodIndex(subjects: List<SubjectMarks>, periodTitles: List<String>): Int {
    val today = DateUtils.today()
    subjects.forEach { s ->
        s.periods?.forEach { p ->
            val st = DateUtils.parseIsoDate(p.startIso)
            val en = DateUtils.parseIsoDate(p.endIso)
            if (st != null && en != null && !today.isBefore(st) && !today.isAfter(en)) {
                val idx = periodTitles.indexOf(p.title.trim())
                if (idx >= 0) return idx
            }
        }
    }
    return (periodTitles.lastIndex).coerceAtLeast(0)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarksBySubjectTab(
    subjects: List<SubjectMarks>,
    subjectRanks: Map<Long, Int>,
    threshold: Float,
    cardScale: Float,
    onMarkClick: (String, GradeItem) -> Unit,
    onCalcClick: (CalcTarget) -> Unit,
    onRankClick: (Long, String) -> Unit,
) {
    val periods = remember(subjects) { extractOrderedPeriods(subjects) }
    var selectedIdx by remember(periods) { mutableIntStateOf(currentPeriodIndex(subjects, periods)) }
    val showFinals = selectedIdx == periods.size

    val clampedScale = cardScale.coerceIn(0.75f, 1.20f)
    val cardPadding = (14f * clampedScale).dp
    val cardSpacing = (12f * clampedScale).dp
    val titleSize = (16f * clampedScale).sp
    val pillTextSize = (13f * clampedScale).sp
    val tileSize = (42f * clampedScale).dp
    val actionBtnSize = (38f * clampedScale).dp
    val listGap = (12f * clampedScale).dp

    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            periods.forEachIndexed { idx, title ->
                item(key = title) {
                    FilterChip(
                        selected = selectedIdx == idx,
                        onClick = { selectedIdx = idx },
                        label = { Text(title, fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }
            item(key = "finals") {
                FilterChip(
                    selected = showFinals,
                    onClick = { selectedIdx = periods.size },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = if (showFinals) Palette.AccentBlueSoft else Palette.AccentBlue,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text("Итоговые", fontSize = 13.sp) },
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }

        if (subjects.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Оценок пока нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (showFinals) {
            FinalsTable(
                subjects = subjects,
                periods = periods,
                threshold = threshold,
                onSubjectClick = { subj ->
                    val latest = subj.periods?.lastOrNull { it.marks.isNotEmpty() } ?: subj.periods?.lastOrNull()
                    if (latest != null) {
                        onCalcClick(CalcTarget(subj.subjectName, latest.title, GradeCalculator.fromGradeItems(latest.marks)))
                    }
                },
            )
        } else {
            val context = LocalContext.current
            val activePeriodTitle = periods.getOrNull(selectedIdx)
            val rows = remember(subjects, activePeriodTitle, threshold) {
                subjects.mapNotNull { subj ->
                    val period: SubjectPeriod? = if (activePeriodTitle != null) {
                        subj.periods?.firstOrNull { it.title.trim() == activePeriodTitle }
                    } else subj.periods?.lastOrNull()
                    if (period == null || (period.marks.isEmpty() && period.fixedValue.isNullOrBlank())) null
                    else subj to period
                }.sortedByDescending { (_, p) ->
                    val w = GradeCalculator.fromGradeItems(p.marks)
                    if (w.isNotEmpty()) GradeCalculator.weightedAverage(w) else p.value.replace(',', '.').toDoubleOrNull() ?: 0.0
                }
            }
            val summary = remember(rows) { MarksAnalytics.summarizePeriod(rows) }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(listGap),
            ) {
                if (summary.totalMarks > 0 || summary.overallAvg > 0.0) {
                    item(key = "period_summary") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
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
                                    Column {
                                        Text(
                                            text = activePeriodTitle ?: "За период",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = GradeCalculator.formatAverage(summary.overallAvg),
                                                fontSize = 28.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Palette.averageColor(summary.overallAvg),
                                            )
                                            Text(
                                                text = "${summary.totalMarks} оц. • ${rows.size} предм.",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = 5.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            sharePlainText(
                                                context,
                                                ShareReportFormatter.formatGradesReport(activePeriodTitle.orEmpty(), rows, threshold),
                                                "Поделиться оценками",
                                            )
                                        },
                                    ) {
                                        Icon(
                                            Icons.Rounded.Share,
                                            contentDescription = "Поделиться сводкой",
                                            tint = Palette.AccentBlueSoft,
                                        )
                                    }
                                }

                                if (summary.totalMarks > 0) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                    ) {
                                        listOf(
                                            5 to Palette.MarkFive,
                                            4 to Palette.MarkFour,
                                            3 to Palette.MarkThree,
                                            2 to Palette.MarkTwo,
                                        ).forEach { (g, col) ->
                                            val c = summary.countByGrade[g] ?: 0
                                            if (c > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(c.toFloat())
                                                        .fillMaxSize()
                                                        .background(col),
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        listOf(
                                            5 to Palette.MarkFive,
                                            4 to Palette.MarkFour,
                                            3 to Palette.MarkThree,
                                            2 to Palette.MarkTwo,
                                        ).forEach { (g, col) ->
                                            val c = summary.countByGrade[g] ?: 0
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = col.copy(alpha = 0.14f),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    text = "$g: $c",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = col,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.padding(vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                    val best = summary.bestSubject
                                    val focus = summary.focusSubject
                                    if (best != null || focus != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (best != null) {
                                                Text(
                                                    text = "Лучший: ${best.first} (${GradeCalculator.formatAverage(best.second)})",
                                                    fontSize = 11.sp,
                                                    color = Palette.MarkFive,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (focus != null && focus.first != best?.first) {
                                                Text(
                                                    text = "Подтянуть: ${focus.first} (${GradeCalculator.formatAverage(focus.second)})",
                                                    fontSize = 11.sp,
                                                    color = Palette.MarkThree,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                items(rows, key = { it.first.subjectId }) { (subj, period) ->
                    val weighted = remember(period.marks) { GradeCalculator.fromGradeItems(period.marks) }
                    val avg = remember(weighted, period.value) {
                        if (weighted.isNotEmpty()) GradeCalculator.weightedAverage(weighted)
                        else period.value.replace(',', '.').toDoubleOrNull() ?: 0.0
                    }
                    val finalGrade = period.fixedValue?.takeIf { it.isNotBlank() }
                        ?: GradeCalculator.predictFinalGrade(avg, threshold).takeIf { it > 0 }?.let { "≈ $it" }
                    val finalColor = Palette.gradeColor(period.fixedValue ?: GradeCalculator.predictFinalGrade(avg, threshold).toString())
                    val rankPlace = subjectRanks[subj.subjectId]

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape((20f * clampedScale).coerceIn(14f, 22f).dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(cardPadding),
                            verticalArrangement = Arrangement.spacedBy(cardSpacing),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = subj.subjectName,
                                    fontSize = titleSize,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (avg > 0.0) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        ) {
                                            Text(
                                                text = GradeCalculator.formatAverage(avg),
                                                fontSize = pillTextSize,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = (9f * clampedScale).dp, vertical = (5f * clampedScale).dp),
                                            )
                                        }
                                    }
                                    if (finalGrade != null) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = finalColor.copy(alpha = 0.18f),
                                        ) {
                                            Text(
                                                text = finalGrade,
                                                fontSize = pillTextSize,
                                                fontWeight = FontWeight.Bold,
                                                color = finalColor,
                                                modifier = Modifier.padding(horizontal = (9f * clampedScale).dp, vertical = (5f * clampedScale).dp),
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy((7f * clampedScale).dp),
                                    verticalArrangement = Arrangement.spacedBy((7f * clampedScale).dp),
                                ) {
                                    period.marks.forEach { g ->
                                        MarkTile(value = g.value, weight = g.weight, size = tileSize) {
                                            onMarkClick(subj.subjectName, g)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = Palette.AccentBlue.copy(alpha = 0.16f),
                                        modifier = Modifier
                                            .size(actionBtnSize)
                                            .clip(RoundedCornerShape(11.dp))
                                            .clickable {
                                                onCalcClick(CalcTarget(subj.subjectName, period.title, weighted))
                                            },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Calculate,
                                                contentDescription = "Калькулятор",
                                                tint = Palette.AccentBlueSoft,
                                                modifier = Modifier.size((19f * clampedScale).dp),
                                            )
                                        }
                                    }
                                    if (rankPlace != null) {
                                        Surface(
                                            shape = RoundedCornerShape(11.dp),
                                            color = Palette.AccentBlue,
                                            modifier = Modifier
                                                .size(actionBtnSize)
                                                .clip(RoundedCornerShape(11.dp))
                                                .clickable { onRankClick(subj.subjectId, subj.subjectName) },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = rankPlace.toString(),
                                                    fontSize = (14f * clampedScale).sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinalsTable(
    subjects: List<SubjectMarks>,
    periods: List<String>,
    threshold: Float,
    onSubjectClick: (SubjectMarks) -> Unit,
) {
    val context = LocalContext.current
    val romans = listOf("I", "II", "III", "IV")
    val computedRows = remember(subjects, periods, threshold) {
        subjects.sortedBy { it.subjectName }.map { subj ->
            val periodFinals = periods.take(4).map { title ->
                val p = subj.periods?.firstOrNull { it.title.trim() == title }
                val fixed = p?.fixedValue?.takeIf { it.isNotBlank() }
                if (fixed != null) fixed to true
                else {
                    val w = p?.let { GradeCalculator.fromGradeItems(it.marks) }.orEmpty()
                    val pred = if (w.isNotEmpty()) GradeCalculator.predictFinalGrade(GradeCalculator.weightedAverage(w), threshold) else 0
                    (if (pred > 0) pred.toString() else "") to false
                }
            }
            val numericFinals = periodFinals.mapNotNull { it.first.toIntOrNull() }
            val yearText = subj.yearMark?.takeIf { it.isNotBlank() }
                ?: if (numericFinals.isNotEmpty()) GradeCalculator.predictFinalGrade(numericFinals.average(), threshold).toString() else ""
            val yearFixed = !subj.yearMark.isNullOrBlank()
            Triple(subj, periodFinals, yearText to yearFixed)
        }
    }
    val yearNumbers = remember(computedRows) { computedRows.mapNotNull { it.third.first.toIntOrNull() } }
    val yearAvg = remember(yearNumbers) { if (yearNumbers.isNotEmpty()) yearNumbers.average() else 0.0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (yearNumbers.isNotEmpty()) {
            item(key = "finals_summary") {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Итоговый балл (год)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = GradeCalculator.formatAverage(yearAvg),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Palette.averageColor(yearAvg),
                                )
                            }
                            IconButton(
                                onClick = {
                                    val reportRows = computedRows.map { (s, q, y) ->
                                        Triple(s.subjectName, q.map { it.first }, y.first)
                                    }
                                    sharePlainText(
                                        context,
                                        FinalsReportFormatter.formatFinalsReport(reportRows, yearAvg),
                                        "Поделиться итогами",
                                    )
                                },
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Поделиться итогами", tint = Palette.AccentBlueSoft)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                5 to Palette.MarkFive,
                                4 to Palette.MarkFour,
                                3 to Palette.MarkThree,
                                2 to Palette.MarkTwo,
                            ).forEach { (g, col) ->
                                val cnt = yearNumbers.count { it == g }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = col.copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = "$g: $cnt",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = col,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Предмет", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                periods.take(4).forEachIndexed { i, _ ->
                    Box(Modifier.width(42.dp), contentAlignment = Alignment.Center) {
                        Text(romans.getOrElse(i) { "${i + 1}" }, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                    Text("Год", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Palette.AccentBlueSoft)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        items(computedRows, key = { it.first.subjectId }) { (subj, periodFinals, yearPair) ->
            val (yearText, yearFixed) = yearPair
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSubjectClick(subj) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = subj.subjectName,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                )
                periodFinals.forEach { (valStr, isFixed) ->
                    Box(Modifier.width(42.dp), contentAlignment = Alignment.Center) {
                        if (valStr.isNotBlank()) {
                            SmallGradeBadge(valStr, outlined = !isFixed)
                        }
                    }
                }
                Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                    if (yearText.isNotBlank()) {
                        SmallGradeBadge(yearText, outlined = !yearFixed)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }
    }
}

@Composable
private fun SmallGradeBadge(value: String, outlined: Boolean) {
    val color = Palette.gradeColor(value)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (outlined) Color.Transparent else color.copy(alpha = 0.18f),
        border = if (outlined) BorderStroke(1.2.dp, color.copy(alpha = 0.8f)) else null,
        modifier = Modifier.size(34.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun MarksByDateTab(
    marks: List<DateMark>,
    sortByPlaced: Boolean,
    onToggleSortByPlaced: (Boolean) -> Unit,
    onMarkClick: (DateMark) -> Unit,
) {
    var gradeFilter by remember { mutableStateOf<Int?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val gradeCounts = remember(marks) {
        mapOf(
            5 to marks.count { it.value.trim().toIntOrNull() == 5 },
            4 to marks.count { it.value.trim().toIntOrNull() == 4 },
            3 to marks.count { it.value.trim().toIntOrNull() == 3 },
            2 to marks.count { it.value.trim().toIntOrNull() == 2 },
        )
    }

    val filteredMarks = remember(marks, gradeFilter, searchQuery) {
        MarksAnalytics.filterDateMarks(marks, gradeFilter, searchQuery)
    }

    val grouped = remember(filteredMarks, sortByPlaced) {
        if (sortByPlaced) {
            filteredMarks
                .sortedWith(
                    compareByDescending<DateMark> { it.placedSortMillis }
                        .thenByDescending { it.id }
                )
                .groupBy { it.placedDateIso }
                .entries
                .sortedByDescending { it.key }
        } else {
            filteredMarks
                .sortedWith(
                    compareByDescending<DateMark> { it.lessonDate.take(10) }
                        .thenByDescending { it.placedSortMillis }
                        .thenByDescending { it.id }
                )
                .groupBy { it.lessonDate.take(10) }
                .entries
                .sortedByDescending { it.key }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Two-mode date filter: "По выставлению" vs "По дате урока" + search toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = sortByPlaced,
                onClick = { onToggleSortByPlaced(true) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { Text("По выставлению", fontSize = 13.sp) },
                shape = RoundedCornerShape(12.dp),
            )
            FilterChip(
                selected = !sortByPlaced,
                onClick = { onToggleSortByPlaced(false) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Event,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { Text("По дате урока", fontSize = 13.sp) },
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = {
                    showSearch = !showSearch
                    if (!showSearch) searchQuery = ""
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "Поиск оценок",
                    modifier = Modifier.size(19.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Предмет, работа или комментарий...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "all") {
                FilterChip(
                    selected = gradeFilter == null,
                    onClick = { gradeFilter = null },
                    label = { Text("Все (${marks.size})", fontSize = 12.sp) },
                    shape = RoundedCornerShape(10.dp),
                )
            }
            listOf(5, 4, 3, 2).forEach { g ->
                item(key = "g_$g") {
                    val cnt = gradeCounts[g] ?: 0
                    FilterChip(
                        selected = gradeFilter == g,
                        onClick = { gradeFilter = if (gradeFilter == g) null else g },
                        label = {
                            Text(
                                text = "$g ($cnt)",
                                fontSize = 12.sp,
                                color = if (gradeFilter == g) Palette.gradeColor(g.toString()) else Color.Unspecified,
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                    )
                }
            }
        }

        if (grouped.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (marks.isEmpty()) "Оценок за последнее время пока нет"
                    else "По выбранному фильтру оценок нет",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(grouped, key = { "${sortByPlaced}_${it.key}" }) { (dateStr, dayMarks) ->
                    val date = DateUtils.parseIsoDate(dateStr) ?: DateUtils.today()
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column {
                                Text(
                                    text = DateUtils.humanDayUpper(date),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = DateUtils.relativeDaySubtitle(date),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                )
                            }
                            dayMarks.forEach { m ->
                                val lessonIso = m.lessonDate.take(10)
                                val placedIso = m.placedDateIso
                                val diffDays = lessonIso.isNotBlank() && placedIso.isNotBlank() && lessonIso != placedIso
                                val lessonShort = DateUtils.parseIsoDate(lessonIso)?.let { DateUtils.shortDay(it) }
                                val placedShort = DateUtils.parseIsoDate(placedIso)?.let { DateUtils.shortDay(it) }
                                val timeStr = m.placedTimeText

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onMarkClick(m) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MarkTile(value = m.value, weight = m.weight, size = 44.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = m.subjectName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (sortByPlaced) {
                                            val subtitleParts = buildList {
                                                if (diffDays && lessonShort != null) add("За $lessonShort")
                                                if (m.controlFormName.isNotBlank()) add(m.controlFormName)
                                            }
                                            if (subtitleParts.isNotEmpty()) {
                                                Text(
                                                    text = subtitleParts.joinToString(" • "),
                                                    fontSize = 13.sp,
                                                    color = if (diffDays) Palette.AccentBlueSoft else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        } else {
                                            val subtitleParts = buildList {
                                                if (m.controlFormName.isNotBlank()) add(m.controlFormName)
                                                if (diffDays && placedShort != null) add("выст. $placedShort")
                                            }
                                            if (subtitleParts.isNotEmpty()) {
                                                Text(
                                                    text = subtitleParts.joinToString(" • "),
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    if (sortByPlaced && timeStr.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (m.wasUpdatedAfterCreation) "обн. $timeStr" else timeStr,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (m.wasUpdatedAfterCreation) Palette.AccentBlueSoft
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        )
                                    }
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuarterCalculatorTab(
    subjects: List<SubjectMarks>,
    threshold: Float,
    cardScale: Float,
    onThresholdChange: (Float) -> Unit,
    onOpenSubjectCalc: (CalcTarget) -> Unit,
) {
    val clampedScale = cardScale.coerceIn(0.75f, 1.20f)
    val periods = remember(subjects) { extractOrderedPeriods(subjects) }
    var selectedPeriodIdx by remember(periods) { mutableIntStateOf(currentPeriodIndex(subjects, periods)) }
    var selectedWeight by remember { mutableIntStateOf(1) }
    val activeTitle = periods.getOrNull(selectedPeriodIdx)
    val addedMap = remember(activeTitle) { mutableStateMapOf<Long, List<WeightedGrade>>() }
    val subjectEntries = remember(subjects, activeTitle) {
        subjects.mapNotNull { s ->
            val p = if (activeTitle != null) s.periods?.firstOrNull { it.title.trim() == activeTitle }
            else s.periods?.lastOrNull()
            if (p == null) null else s to p
        }.filter { (_, p) -> p.marks.isNotEmpty() }
    }

    val computed = subjectEntries.map { (subj, period) ->
        val base = GradeCalculator.fromGradeItems(period.marks)
        val extra = addedMap[subj.subjectId].orEmpty()
        val all = base + extra
        val avg = GradeCalculator.weightedAverage(all)
        val pred = GradeCalculator.predictFinalGrade(avg, threshold)
        Triple(subj, period, Triple(all, avg, pred))
    }

    val overallAvg = if (computed.isNotEmpty()) computed.map { it.third.second }.average() else 0.0
    val overallFinals = if (computed.isNotEmpty()) computed.map { it.third.third.toDouble() }.average() else 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (periods.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    periods.forEachIndexed { idx, title ->
                        item(key = title) {
                            FilterChip(
                                selected = selectedPeriodIdx == idx,
                                onClick = {
                                    selectedPeriodIdx = idx
                                    addedMap.clear()
                                },
                                label = { Text(title, fontSize = 13.sp) },
                                shape = RoundedCornerShape(12.dp),
                            )
                        }
                    }
                }
            }
        }

        // Quarter Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Сводка за четверть", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = GradeCalculator.formatAverage(overallAvg),
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (overallFinals > 0.0) {
                                    Text(
                                        text = "итог ${GradeCalculator.formatAverage(overallFinals)}",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 6.dp),
                                    )
                                }
                            }
                        }
                        if (addedMap.isNotEmpty()) {
                            IconButton(onClick = { addedMap.clear() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Сбросить")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            5 to Palette.MarkFive,
                            4 to Palette.MarkFour,
                            3 to Palette.MarkThree,
                            2 to Palette.MarkTwo,
                        ).forEach { (grade, col) ->
                            val cnt = computed.count { it.third.third == grade }
                            Surface(shape = RoundedCornerShape(10.dp), color = col.copy(alpha = 0.16f)) {
                                Text(
                                    text = "$grade: $cnt",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = col,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Threshold + Weight Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Порог:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(0.50f to "x.50", 0.55f to "x.55", 0.60f to "x.60", 0.65f to "x.65").forEach { (v, label) ->
                        val active = kotlin.math.abs(threshold - v) < 0.01f
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable { onThresholdChange(v) },
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Вес:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(1, 2, 3).forEach { w ->
                        val active = selectedWeight == w
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable { selectedWeight = w },
                        ) {
                            Text(
                                text = "×$w",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Per-subject quick simulation cards
        items(computed, key = { it.first.subjectId }) { (subj, period, stats) ->
            val (allGrades, avg, pred) = stats
            val extraCount = addedMap[subj.subjectId]?.size ?: 0
            val fixedGrade = if (extraCount == 0) period.fixedValue?.takeIf { it.isNotBlank() } else null
            val finalLabel = fixedGrade ?: pred.takeIf { it > 0 }?.let { "≈ $it" }
            val predColor = Palette.gradeColor(fixedGrade ?: pred.toString())

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding((14f * clampedScale).dp),
                        verticalArrangement = Arrangement.spacedBy((12f * clampedScale).dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = subj.subjectName,
                                    fontSize = (16f * clampedScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (extraCount > 0) {
                                    Text(
                                        text = "+$extraCount добавлено • сбросить",
                                        fontSize = 12.sp,
                                        color = Palette.AccentBlueSoft,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { addedMap.remove(subj.subjectId) },
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (avg > 0.0) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            text = GradeCalculator.formatAverage(avg),
                                            fontSize = (13f * clampedScale).sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = (9f * clampedScale).dp, vertical = (5f * clampedScale).dp),
                                        )
                                    }
                                }
                                if (finalLabel != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = predColor.copy(alpha = 0.18f),
                                    ) {
                                        Text(
                                            text = finalLabel,
                                            fontSize = (13f * clampedScale).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = predColor,
                                            modifier = Modifier.padding(horizontal = (9f * clampedScale).dp, vertical = (5f * clampedScale).dp),
                                        )
                                    }
                                }
                            }
                        }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(
                            5 to Palette.MarkFive,
                            4 to Palette.MarkFour,
                            3 to Palette.MarkThree,
                            2 to Palette.MarkTwo,
                        ).forEach { (gVal, col) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = col.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val cur = addedMap[subj.subjectId].orEmpty()
                                        addedMap[subj.subjectId] = cur + WeightedGrade(gVal, selectedWeight, isSimulated = true)
                                    },
                            ) {
                                Text(
                                    text = "+$gVal",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = col,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 9.dp),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Palette.AccentBlue.copy(alpha = 0.16f),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onOpenSubjectCalc(CalcTarget(subj.subjectName, period.title, allGrades))
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Calculate, contentDescription = null, tint = Palette.AccentBlueSoft, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class EditableGrade(
    val uid: Long,
    val value: Int,
    val weight: Int,
    val isSimulated: Boolean = false,
    val isEdited: Boolean = false,
    val isRemoved: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectCalculatorSheet(
    target: CalcTarget,
    initialThreshold: Float,
    onThresholdChange: (Float) -> Unit,
) {
    var threshold by remember { mutableStateOf(initialThreshold) }
    var weight by remember { mutableIntStateOf(1) }
    var nextUid by remember(target) { mutableStateOf(target.grades.size.toLong() + 1L) }
    val editableGrades = remember(target) {
        mutableStateListOf<EditableGrade>().apply {
            target.grades.forEachIndexed { i, g ->
                add(EditableGrade(uid = i.toLong(), value = g.value, weight = g.weight, isSimulated = g.isSimulated))
            }
        }
    }
    var selectedUid by remember(target) { mutableStateOf<Long?>(null) }
    var lastSelectedGrade by remember(target) { mutableStateOf<EditableGrade?>(null) }

    val activeGrades = editableGrades.filter { !it.isRemoved }
    val grades = activeGrades.map { WeightedGrade(it.value, it.weight, it.isSimulated) }
    val isModified = editableGrades.any { it.isSimulated || it.isEdited || it.isRemoved }

    val initialAvg = remember(target) { GradeCalculator.weightedAverage(target.grades) }
    val avg = GradeCalculator.weightedAverage(grades)
    val deltaAvg = if (isModified && initialAvg > 0.0 && avg > 0.0) avg - initialAvg else 0.0
    val predicted = GradeCalculator.predictFinalGrade(avg, threshold)
    val predColor = Palette.gradeColor(predicted.toString())
    val advice = GradeCalculator.buildAdvice(grades, threshold, weight)
    val gapToNext = if (avg > 0.0 && predicted in 2..4) {
        val neededAvg = predicted + GradeCalculator.normalizeThreshold(threshold)
        (neededAvg - avg).takeIf { it > 0.004 }
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(target.subjectName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(target.periodTitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (isModified) {
                IconButton(onClick = {
                    selectedUid = null
                    lastSelectedGrade = null
                    editableGrades.clear()
                    target.grades.forEachIndexed { i, g ->
                        editableGrades.add(EditableGrade(uid = i.toLong(), value = g.value, weight = g.weight, isSimulated = g.isSimulated))
                    }
                }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Сбросить")
                }
            }
        }

        // Dark Hero Result Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Средний балл", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(GradeCalculator.formatAverage(avg), fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                        if (kotlin.math.abs(deltaAvg) >= 0.005) {
                            val dCol = if (deltaAvg > 0) Palette.MarkFive else Palette.MarkTwo
                            val sign = if (deltaAvg > 0) "+" else ""
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = dCol.copy(alpha = 0.16f),
                                modifier = Modifier.padding(bottom = 6.dp),
                            ) {
                                Text(
                                    text = String.format(java.util.Locale.US, "%s%.2f", sign, deltaAvg),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = dCol,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    if (gapToNext != null) {
                        Text(
                            text = String.format(
                                java.util.Locale.US,
                                "до %.2f не хватает +%.2f",
                                predicted + GradeCalculator.normalizeThreshold(threshold),
                                gapToNext,
                            ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = predColor.copy(alpha = 0.18f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Выходит", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = predColor)
                        Text(
                            text = if (predicted > 0) "≈ $predicted" else "—",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = predColor,
                        )
                    }
                }
            }
        }

        // Threshold row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Порог:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(0.50f to "x.50", 0.55f to "x.55", 0.60f to "x.60", 0.65f to "x.65").forEach { (v, label) ->
                val active = kotlin.math.abs(threshold - v) < 0.01f
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable {
                            threshold = v
                            onThresholdChange(v)
                        },
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }

        // Plain Russian Forecast Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing)),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (advice.isAchieved) Palette.MarkFive else Palette.AccentBlueSoft,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = advice.headline,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (advice.isAchieved) Palette.MarkFive else MaterialTheme.colorScheme.onSurface,
                    )
                }
                val noMargin = advice.detail.contains("Запаса нет")
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (noMargin) Palette.MarkThree else Palette.AccentBlue,
                        modifier = Modifier.padding(top = 2.dp).size(16.dp),
                    )
                    Text(
                        text = advice.detail,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = if (noMargin) Palette.MarkThree else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Editable grade tiles list (tap ANY grade to replace or remove with smooth enter & exit!)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Нажми на любую оценку, чтобы заменить или убрать её",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(240, easing = FastOutSlowInEasing)),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                editableGrades.forEach { g ->
                    key(g.uid) {
                        AnimatedVisibility(
                            visible = !g.isRemoved,
                            enter = scaleIn(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                initialScale = 0.65f,
                            ) + fadeIn(tween(180)) + expandHorizontally(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                            ),
                            exit = scaleOut(
                                animationSpec = tween(210, easing = FastOutSlowInEasing),
                                targetScale = 0.55f,
                            ) + fadeOut(tween(160)) + shrinkHorizontally(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                            ),
                        ) {
                            val isSel = selectedUid == g.uid
                            val borderColor by animateColorAsState(
                                targetValue = if (isSel) Palette.AccentBlue else Color.Transparent,
                                animationSpec = tween(180),
                                label = "tile_border",
                            )
                            Box(
                                modifier = Modifier.border(2.dp, borderColor, RoundedCornerShape(13.dp))
                            ) {
                                MarkTile(
                                    value = g.value.toString(),
                                    weight = g.weight,
                                    size = 44.dp,
                                    onClick = {
                                        selectedUid = if (isSel) null else g.uid
                                    },
                                )
                                if (g.isSimulated) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                val liveIdx = editableGrades.indexOfFirst { it.uid == g.uid && !it.isRemoved }
                                                if (liveIdx >= 0) {
                                                    editableGrades[liveIdx] = editableGrades[liveIdx].copy(isRemoved = true)
                                                }
                                                if (selectedUid == g.uid) selectedUid = null
                                            },
                                        contentAlignment = Alignment.TopEnd,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(17.dp)
                                                .clip(CircleShape)
                                                .background(Palette.AccentBlue),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Удалить оценку",
                                                tint = Color.White,
                                                modifier = Modifier.size(11.dp),
                                            )
                                        }
                                    }
                                } else if (g.isEdited) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(15.dp)
                                            .clip(CircleShape)
                                            .background(Palette.MarkThree),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(9.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inline selected grade editor with symmetric smooth enter & exit animations
        val currentSel = editableGrades.firstOrNull { !it.isRemoved && it.uid == selectedUid }
        if (currentSel != null) lastSelectedGrade = currentSel
        val shownSel = currentSel ?: lastSelectedGrade

        AnimatedVisibility(
            visible = currentSel != null,
            enter = expandVertically(
                animationSpec = tween(250, easing = FastOutSlowInEasing),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = tween(230, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(170)),
        ) {
            val sel = shownSel ?: return@AnimatedVisibility
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Palette.AccentBlue.copy(alpha = 0.45f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Изменить оценку ${sel.value} (×${sel.weight})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Palette.MarkTwo.copy(alpha = 0.18f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    val liveIdx = editableGrades.indexOfFirst { it.uid == sel.uid && !it.isRemoved }
                                    if (liveIdx >= 0) {
                                        editableGrades[liveIdx] = editableGrades[liveIdx].copy(isRemoved = true)
                                    }
                                    selectedUid = null
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Delete, null, tint = Palette.MarkTwo, modifier = Modifier.size(14.dp))
                                Text("Убрать", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Palette.MarkTwo)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Заменить:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf(
                            5 to Palette.MarkFive,
                            4 to Palette.MarkFour,
                            3 to Palette.MarkThree,
                            2 to Palette.MarkTwo,
                        ).forEach { (newVal, col) ->
                            val active = sel.value == newVal
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) col else col.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val liveIdx = editableGrades.indexOfFirst { it.uid == sel.uid && !it.isRemoved }
                                        if (liveIdx >= 0) {
                                            editableGrades[liveIdx] = editableGrades[liveIdx].copy(value = newVal, isEdited = true)
                                        }
                                    },
                            ) {
                                Text(
                                    text = newVal.toString(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else col,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text("Вес:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf(1, 2, 3, 4, 5).forEach { newW ->
                            val active = sel.weight == newW
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable {
                                        val liveIdx = editableGrades.indexOfFirst { it.uid == sel.uid && !it.isRemoved }
                                        if (liveIdx >= 0) {
                                            editableGrades[liveIdx] = editableGrades[liveIdx].copy(weight = newW, isEdited = true)
                                        }
                                    },
                            ) {
                                Text(
                                    text = "×$newW",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Weight selector for adding new marks
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Добавить (вес):", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(1, 2, 3, 4, 5).forEach { w ->
                val active = weight == w
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable { weight = w },
                ) {
                    Text(
                        text = "×$w",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }

        // Quick Add Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                5 to Palette.MarkFive,
                4 to Palette.MarkFour,
                3 to Palette.MarkThree,
                2 to Palette.MarkTwo,
            ).forEach { (v, col) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = col.copy(alpha = 0.18f),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            val id = nextUid++
                            editableGrades.add(EditableGrade(uid = id, value = v, weight = weight, isSimulated = true))
                        },
                ) {
                    Text(
                        text = "+$v",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = col,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 13.dp),
                    )
                }
            }
        }
    }
}
