package ru.mikkikss.myschool.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.GradeCalculator
import ru.mikkikss.myschool.data.MarkClassResults
import ru.mikkikss.myschool.data.MarkDetails
import ru.mikkikss.myschool.data.MarkDistributionItem
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.theme.Palette

@Composable
fun MarkTile(
    value: String,
    weight: Int = 1,
    size: Dp = 44.dp,
    onClick: (() -> Unit)? = null,
) {
    val color = Palette.gradeColor(value)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape((size.value * 0.29f).coerceIn(8f, 15f).dp))
            .background(color.copy(alpha = 0.16f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = value,
            fontSize = (size.value * 0.40f).coerceIn(12f, 22f).sp,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        if (weight > 1) {
            Text(
                text = weight.toString(),
                fontSize = (size.value * 0.23f).coerceIn(8f, 12f).sp,
                fontWeight = FontWeight.Bold,
                color = color.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 2.dp),
            )
        }
    }
}

internal fun pluralStudents(count: Int): String {
    val m100 = count % 100
    val m10 = count % 10
    val word = when {
        m100 in 11..14 -> "учеников"
        m10 == 1 -> "ученик"
        m10 in 2..4 -> "ученика"
        else -> "учеников"
    }
    return "$count $word"
}

@Composable
fun MarkDetailSheetContent(
    markId: Long,
    subjectName: String,
    fallbackValue: String,
    fallbackWeight: Int,
    fallbackForm: String?,
    fallbackComment: String?,
    fallbackDate: String?,
    viewModel: MainViewModel,
    alternateMarkId: Long? = null,
) {
    var details by remember(markId, alternateMarkId) { mutableStateOf<MarkDetails?>(null) }
    var loading by remember(markId, alternateMarkId) {
        mutableStateOf(markId > 0L || (alternateMarkId != null && alternateMarkId > 0L))
    }
    var loadFailed by remember(markId, alternateMarkId) { mutableStateOf(false) }
    var retryTick by remember(markId, alternateMarkId) { mutableIntStateOf(0) }

    LaunchedEffect(markId, alternateMarkId, retryTick) {
        val idsToTry = listOfNotNull(
            markId.takeIf { it > 0L },
            alternateMarkId?.takeIf { it > 0L && it != markId },
        )
        if (idsToTry.isNotEmpty()) {
            loading = true
            loadFailed = false
            var best: MarkDetails? = null
            var anySuccess = false
            for (candidateId in idsToTry) {
                val res = viewModel.getMarkDetails(candidateId, forceRefresh = retryTick > 0)
                val data = res.getOrNull()
                if (data != null) {
                    anySuccess = true
                    if (best == null || !data.classResults?.sortedDistributions.isNullOrEmpty()) {
                        best = data
                    }
                    if (!data.classResults?.sortedDistributions.isNullOrEmpty()) break
                }
            }
            if (anySuccess) {
                details = best
            } else {
                loadFailed = true
            }
            loading = false
        }
    }

    val value = details?.value?.takeIf { it.isNotBlank() } ?: fallbackValue
    val weight = details?.weight ?: fallbackWeight
    val form = details?.controlFormName?.takeIf { it.isNotBlank() } ?: fallbackForm
    val comment = details?.comment?.takeIf { it.isNotBlank() } ?: fallbackComment
    val dateStr = details?.date?.takeIf { it.isNotBlank() } ?: fallbackDate
    val parsedDate = DateUtils.parseIsoDate(dateStr)
    val topic = details?.resolvedTopic
    val createdLabel = DateUtils.formatShortDateTime(details?.createdAt)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .animateContentSize(animationSpec = tween(260, easing = FastOutSlowInEasing))
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MarkTile(value = value, weight = weight, size = 54.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = subjectName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!form.isNullOrBlank()) {
                    Text(
                        text = form,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (details?.isExam == true || details?.isPoint == true) {
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (details?.isExam == true) {
                            MiniTagPill("Экзамен", Palette.MarkTwo)
                        }
                        if (details?.isPoint == true) {
                            val ptDate = DateUtils.parseIsoDate(details?.resolvedPointDate)
                                ?.let { "до ${DateUtils.shortDay(it)}" }
                            MiniTagPill(
                                text = if (ptDate != null) "Точка • $ptDate" else "Точка контроля",
                                color = Palette.MarkThree,
                            )
                        }
                    }
                }
            }
            if (loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }

        // Core mark metadata card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                DetailRow("Вес оценки", "×$weight")
                if (parsedDate != null) {
                    DetailRow("Дата урока", "${DateUtils.humanDay(parsedDate)} (${DateUtils.weekday(parsedDate)})")
                }
                if (!createdLabel.isNullOrBlank()) {
                    DetailRow("Выставлена", createdLabel)
                }
                val teacherName = details?.teacher?.fullName
                if (!teacherName.isNullOrBlank()) {
                    DetailRow("Учитель", teacherName)
                }
                if (!topic.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Тема урока",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = topic,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (!comment.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Комментарий учителя",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = comment,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Class results distribution card ("кто какую оценку получил в классе")
        val classResults = details?.classResults
        val distributions = classResults?.sortedDistributions.orEmpty()
        when {
            distributions.isNotEmpty() && classResults != null -> {
                ClassResultsCard(
                    results = classResults,
                    distributions = distributions,
                    myMarkValue = value,
                )
            }
            loading -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Загружаем оценки класса…",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            loadFailed -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Не удалось загрузить оценки класса",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { retryTick++ }) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Повторить", fontSize = 13.sp)
                        }
                    }
                }
            }
            else -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Статистика по классу для этой оценки не передана сервером",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassResultsCard(
    results: MarkClassResults,
    distributions: List<MarkDistributionItem>,
    myMarkValue: String,
) {
    val totalStudents = results.resolvedTotalStudents
    val classAvg = results.classAverage
    val myNumeric = myMarkValue.trim().replace(',', '.').toDoubleOrNull()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = Palette.AccentBlueSoft,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        text = "Оценки класса",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (totalStudents > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = pluralStudents(totalStudents),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (classAvg > 0.0) {
                        val avgColor = Palette.averageColor(classAvg)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = avgColor.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "ср. ${GradeCalculator.formatAverage(classAvg)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = avgColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Stacked proportional overview bar
            if (distributions.size >= 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    distributions.forEach { item ->
                        val weight = item.numberOfStudents
                            .takeIf { it > 0 }?.toFloat()
                            ?: item.percentageOfStudents.toFloat().coerceAtLeast(1f)
                        Box(
                            modifier = Modifier
                                .weight(weight)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(Palette.gradeColor(item.displayLabel)),
                        )
                    }
                }
            }

            // Per-grade breakdown rows
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                distributions.forEach { item ->
                    val label = item.displayLabel
                    val color = Palette.gradeColor(label)
                    val pct = item.resolvedPercentage(totalStudents)
                    val isMine = label.equals(myMarkValue.trim(), ignoreCase = true)
                    val animFraction by animateFloatAsState(
                        targetValue = (pct / 100f).coerceIn(0.03f, 1f),
                        animationSpec = tween(420, easing = FastOutSlowInEasing),
                        label = "dist_bar_$label",
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        color = if (isMine) color.copy(alpha = 0.10f) else Color.Transparent,
                        border = if (isMine) BorderStroke(1.dp, color.copy(alpha = 0.35f)) else null,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isMine) 10.dp else 2.dp, vertical = if (isMine) 8.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Grade tile
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(color.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = color,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (item.numberOfStudents > 0) {
                                            pluralStudents(item.numberOfStudents)
                                        } else {
                                            "$pct% класса"
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = if (isMine) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (isMine) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = color.copy(alpha = 0.22f),
                                        ) {
                                            Text(
                                                text = "Ты",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = color,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animFraction)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(color),
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "$pct%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = color,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(42.dp),
                            )
                        }
                    }
                }
            }

            // Comparison footnote vs class average
            if (myNumeric != null && classAvg > 0.0 && totalStudents > 1) {
                val (note, noteColor) = when {
                    myNumeric > classAvg + 0.15 -> "Твоя оценка выше среднего по классу" to Palette.MarkFive
                    myNumeric < classAvg - 0.15 -> "Ниже среднего по классу (${GradeCalculator.formatAverage(classAvg)})" to MaterialTheme.colorScheme.onSurfaceVariant
                    else -> "На уровне среднего по классу" to MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = note,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = noteColor,
                )
            }
        }
    }
}

@Composable
private fun MiniTagPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = color.copy(alpha = 0.16f),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
