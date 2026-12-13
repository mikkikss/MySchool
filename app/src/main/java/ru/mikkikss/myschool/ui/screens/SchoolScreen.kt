package ru.mikkikss.myschool.ui.screens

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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.GradeCalculator
import ru.mikkikss.myschool.data.RankMember
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.components.ClassRankingSheet
import ru.mikkikss.myschool.ui.components.SubjectRankingSheet
import ru.mikkikss.myschool.ui.theme.Palette
import java.util.Locale

private data class QuarterPanel(
    val id: String,
    val title: String,
    val badge: String,
    val subtitle: String,
    val queryDate: String?,
    val isCurrent: Boolean,
    val isFuture: Boolean,
    val isYear: Boolean,
    val localAverage: Double?,
)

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

    var openedClassTop by remember { mutableStateOf<QuarterPanel?>(null) }
    var openedSubjectTop by remember { mutableStateOf<Pair<Long, String>?>(null) }

    val quarterPanels = remember(subjects, todayIso) {
        val periodsMap = linkedMapOf<String, Pair<String, String>>()
        subjects.forEach { s ->
            s.periods?.forEach { p ->
                val t = p.title.trim()
                if (t.isNotBlank() && !periodsMap.containsKey(t)) {
                    periodsMap[t] = p.startIso.take(10) to p.endIso.take(10)
                }
            }
        }
        val sorted = periodsMap.entries.sortedBy { it.value.first }
        val romans = listOf("I", "II", "III", "IV")

        val basePanels = if (sorted.isNotEmpty()) {
            sorted.mapIndexed { idx, (title, range) ->
                val (sIso, eIso) = range
                val sDate = DateUtils.parseIsoDate(sIso)
                val eDate = DateUtils.parseIsoDate(eIso)
                val isFuture = sDate != null && today.isBefore(sDate)
                val isCurrent = sDate != null && eDate != null && !today.isBefore(sDate) && !today.isAfter(eDate)

                val avgs = subjects.mapNotNull { subj ->
                    val p = subj.periods?.firstOrNull { it.title.trim() == title } ?: return@mapNotNull null
                    p.value.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                        ?: GradeCalculator.fromGradeItems(p.marks).takeIf { it.isNotEmpty() }
                            ?.let { GradeCalculator.weightedAverage(it) }
                }

                val qDate = when {
                    isFuture -> null
                    isCurrent -> todayIso
                    eIso.isNotBlank() -> minOf(eIso, todayIso)
                    else -> todayIso
                }

                val sub = when {
                    isFuture && sDate != null -> "с ${DateUtils.shortDay(sDate)}"
                    isCurrent -> "Текущий период"
                    eDate != null -> "до ${DateUtils.shortDay(eDate)}"
                    else -> ""
                }

                QuarterPanel(
                    id = "q_$idx",
                    title = title,
                    badge = romans.getOrElse(idx) { "${idx + 1}" },
                    subtitle = sub,
                    queryDate = qDate,
                    isCurrent = isCurrent,
                    isFuture = isFuture,
                    isYear = false,
                    localAverage = if (avgs.isNotEmpty()) avgs.average() else null,
                )
            }
        } else {
            listOf(
                QuarterPanel("q1", "1 четверть", "I", "Период 1", todayIso, false, false, false, null),
                QuarterPanel("q2", "2 четверть", "II", "Сейчас", todayIso, true, false, false, null),
            )
        }

        val yearAvgs = subjects.mapNotNull {
            it.averageByAll.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0.0 }
                ?: it.average.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0.0 }
        }

        basePanels + QuarterPanel(
            id = "year",
            title = "За год",
            badge = "★",
            subtitle = "Общий рейтинг",
            queryDate = todayIso,
            isCurrent = false,
            isFuture = false,
            isYear = true,
            localAverage = if (yearAvgs.isNotEmpty()) yearAvgs.average() else null,
        )
    }

    LaunchedEffect(quarterPanels) {
        quarterPanels.mapNotNull { it.queryDate }.distinct().forEach { dateIso ->
            viewModel.fetchQuarterRanking(dateIso)
        }
    }

    val subjectTopRows = remember(uiState.snapshot) {
        val ranked = uiState.snapshot?.subjectRanking.orEmpty()
        val rankedIds = ranked.map { it.subjectId }.toSet()
        val list = mutableListOf<SubjectTopItem>()
        ranked
            .sortedWith(compareBy<ru.mikkikss.myschool.data.SubjectRankItem> { it.rank.rankPlace }
                .thenByDescending { it.rank.averageMarkFive })
            .forEach { sr ->
                list += SubjectTopItem(sr.subjectId, sr.subjectName, sr.rank.rankPlace, sr.rank.averageMarkFive, sr.rank.trend)
            }
        subjects.filter { it.subjectId !in rankedIds }.sortedBy { it.subjectName }.forEach { s ->
            val avg = s.average.replace(',', '.').toDoubleOrNull()
            list += SubjectTopItem(s.subjectId, s.subjectName, null, avg, null)
        }
        list
    }

    val currentAvgText = remember(subjects) {
        val avgs = subjects.mapNotNull { s ->
            val p = s.periods?.lastOrNull { it.marks.isNotEmpty() } ?: return@mapNotNull null
            val w = GradeCalculator.fromGradeItems(p.marks)
            if (w.isEmpty()) null else GradeCalculator.weightedAverage(w)
        }
        if (avgs.isNotEmpty()) GradeCalculator.formatAverage(avgs.average()) else null
    }

    val rows = remember(quarterPanels) { quarterPanels.chunked(2) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ТОП ПО ЧЕТВЕРТЯМ И ЗА ГОД",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(Icons.Rounded.EmojiEvents, null, tint = Palette.Gold, modifier = Modifier.size(16.dp))
            }
        }

        rows.forEach { rowPanels ->
            item(key = rowPanels.joinToString("_") { it.id }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowPanels.forEach { panel ->
                        val rawRanking = panel.queryDate?.let { uiState.quarterRankings[it] }
                        val ranking = rawRanking?.takeIf { it.isNotEmpty() }
                            ?: if (panel.isCurrent || panel.isYear) uiState.snapshot?.classRanking?.takeIf { it.isNotEmpty() } else null
                        val failed = panel.queryDate != null && (panel.queryDate in uiState.quarterRankingFailed || (rawRanking != null && rawRanking.isEmpty()))
                        val me = ranking?.firstOrNull { it.personId == myPersonId }
                        QuarterTopCard(
                            panel = panel,
                            me = me,
                            total = ranking?.size,
                            isLoading = !panel.isFuture && panel.queryDate != null && ranking == null && !failed,
                            isWide = rowPanels.size == 1,
                            modifier = Modifier.weight(1f),
                            onClick = { if (!panel.isFuture) openedClassTop = panel },
                        )
                    }
                }
            }
        }

        // Quarter Calculator shortcut
        item {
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
                        Text("Прогноз оценок и сколько нужно до цели", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        // Top by subjects header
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
                Icon(Icons.Rounded.Leaderboard, null, tint = Palette.AccentBlueSoft, modifier = Modifier.size(16.dp))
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
                                        text = if (place != null) "$place место в классе" else "Открыть топ класса",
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

    openedClassTop?.let { panel ->
        ModalBottomSheet(
            onDismissRequest = { openedClassTop = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            ClassRankingSheet(
                title = "Топ класса • ${panel.title}",
                subtitle = panel.subtitle,
                queryDate = panel.queryDate,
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
                viewModel = viewModel,
                uiState = uiState,
            )
        }
    }
}

@Composable
private fun QuarterTopCard(
    panel: QuarterPanel,
    me: RankMember?,
    total: Int?,
    isLoading: Boolean,
    isWide: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val place = me?.rank?.rankPlace
    val avg = me?.rank?.averageMarkFive ?: panel.localAverage
    val accent = when {
        panel.isYear || place == 1 -> Palette.Gold
        place == 2 -> Palette.Silver
        place == 3 -> Palette.Bronze
        panel.isCurrent -> Palette.AccentBlue
        else -> Palette.AccentBlueSoft
    }
    val borderColor = when {
        panel.isYear -> Palette.Gold.copy(alpha = 0.35f)
        panel.isCurrent -> Palette.AccentBlue.copy(alpha = 0.45f)
        else -> Color.Transparent
    }

    Card(
        modifier = modifier
            .height(if (isWide) 104.dp else 138.dp)
            .alpha(if (panel.isFuture) 0.58f else 1f)
            .clip(RoundedCornerShape(22.dp))
            .then(if (borderColor != Color.Transparent) Modifier.border(1.2.dp, borderColor, RoundedCornerShape(22.dp)) else Modifier)
            .clickable(enabled = !panel.isFuture, onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Star, null, tint = accent, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(panel.title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        val line = buildString {
                            if (avg != null) append("Средний ${String.format(Locale.US, "%.2f", avg)}")
                            else append(panel.subtitle)
                            if (total != null && total > 0) append(" • из $total")
                        }
                        Text(line, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = when {
                                place != null -> "#$place"
                                isLoading -> "..."
                                else -> "—"
                            },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (place != null) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(if (place != null) "место" else "рейтинг", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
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
                        Text(panel.badge, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                    }
                    val pill = when {
                        panel.isCurrent -> "Сейчас"
                        panel.isFuture -> "Скоро"
                        else -> "Итог"
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (panel.isCurrent) Palette.AccentBlue.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = pill,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (panel.isCurrent) Palette.AccentBlueSoft else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }

                Text(
                    text = when {
                        panel.isFuture -> "—"
                        place != null -> "$place место"
                        isLoading -> "..."
                        else -> "Нет данных"
                    },
                    fontSize = if (place != null) 21.sp else 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = when {
                        panel.isFuture -> MaterialTheme.colorScheme.onSurfaceVariant
                        place != null && place <= 3 -> accent
                        place != null -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )

                Column {
                    Text(panel.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (avg != null) "Средний ${String.format(Locale.US, "%.2f", avg)}" else panel.subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
