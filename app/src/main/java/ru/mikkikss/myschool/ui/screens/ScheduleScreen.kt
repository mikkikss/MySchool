package ru.mikkikss.myschool.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Room
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.launch
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.DiaryRepository
import ru.mikkikss.myschool.data.EventMark
import ru.mikkikss.myschool.data.HomeworkMaterial
import ru.mikkikss.myschool.data.LessonDetails
import ru.mikkikss.myschool.data.ScheduleEvent
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.components.MarkDetailSheetContent
import ru.mikkikss.myschool.ui.components.MarkTile
import ru.mikkikss.myschool.ui.theme.Palette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val WEEK_PAGER_CENTER = 50
private val WEEKDAY_SHORT = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val scope = rememberCoroutineScope()
    val today = remember { DateUtils.today() }
    val baseMonday = remember(today) { DateUtils.mondayOf(today) }
    val pagerState = rememberPagerState(initialPage = WEEK_PAGER_CENTER, pageCount = { WEEK_PAGER_CENTER * 2 + 1 })
    var selectedDayOfWeekIdx by rememberSaveable { mutableIntStateOf((today.dayOfWeek.value - 1).coerceIn(0, 6)) }
    var selectedLessonId by remember { mutableStateOf<Long?>(null) }
    var selectedMark by remember { mutableStateOf<Pair<String, EventMark>?>(null) }

    val currentWeekMonday = remember(pagerState.currentPage, baseMonday) {
        baseMonday.plusWeeks((pagerState.currentPage - WEEK_PAGER_CENTER).toLong())
    }
    val selectedDate = remember(currentWeekMonday, selectedDayOfWeekIdx) {
        currentWeekMonday.plusDays(selectedDayOfWeekIdx.toLong())
    }

    LaunchedEffect(currentWeekMonday) {
        viewModel.loadWeek(currentWeekMonday)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal Week Calendar Pager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val monday = baseMonday.plusWeeks((page - WEEK_PAGER_CENTER).toLong())
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                for (i in 0..6) {
                    val d = monday.plusDays(i.toLong())
                    val isSelected = page == pagerState.currentPage && i == selectedDayOfWeekIdx
                    val isSunday = d.dayOfWeek == DayOfWeek.SUNDAY
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedDayOfWeekIdx = i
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
                                .background(if (isSelected) Palette.AccentBlue else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = d.dayOfMonth.toString(),
                                fontSize = 15.sp,
                                fontWeight = if (isSelected || d == today) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isSelected -> Color.White
                                    isSunday -> Palette.MarkTwo
                                    d == today -> Palette.AccentBlueSoft
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }
        }

        // Month + Today + Week Arrows Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        text = DateUtils.monthTitle(selectedDate),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            selectedDayOfWeekIdx = (today.dayOfWeek.value - 1).coerceIn(0, 6)
                            scope.launch { pagerState.animateScrollToPage(WEEK_PAGER_CENTER) }
                        },
                ) {
                    Text(
                        text = "Сегодня",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (pagerState.currentPage > 0) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            }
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (pagerState.currentPage < WEEK_PAGER_CENTER * 2) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Следующая неделя")
                    }
                }
            }
        }

        // Day lessons list
        val weekKey = DateUtils.formatIso(currentWeekMonday)
        val weekEvents = uiState.weekEventsMap[weekKey]
        val dayStr = DateUtils.formatIso(selectedDate)
        val dayEvents = remember(weekEvents, dayStr) {
            weekEvents.orEmpty()
                .filter { it.startAt.startsWith(dayStr) }
                .sortedBy { it.startAt }
        }

        when {
            weekEvents == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            dayEvents.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Уроков нет",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${DateUtils.humanDay(selectedDate)} • ${DateUtils.weekday(selectedDate)}",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    dayEvents.forEachIndexed { idx, event ->
                        item(key = "${event.id}_$idx") {
                            LessonCard(
                                event = event,
                                lessonNumber = if (uiState.settings.showLessonNumbers && event.isLesson) idx + 1 else null,
                                onOpenLesson = { if (event.isLesson) selectedLessonId = event.id },
                                onOpenMark = { m -> selectedMark = (event.subjectName ?: event.title ?: "") to m },
                            )
                        }

                        if (uiState.settings.showBreaks && idx < dayEvents.lastIndex) {
                            val next = dayEvents[idx + 1]
                            val endDt = DateUtils.parseDateTime(event.finishAt)
                            val nextStartDt = DateUtils.parseDateTime(next.startAt)
                            if (endDt != null && nextStartDt != null) {
                                val mins = ChronoUnit.MINUTES.between(endDt, nextStartDt).toInt()
                                if (mins in 1..60) {
                                    item(key = "break_${event.id}_$idx") {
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
                                                text = "${DateUtils.timeFromIso(event.finishAt)}–${DateUtils.timeFromIso(next.startAt)}",
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(10.dp)) }
                }
            }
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
                onMarkClick = { subj, mark ->
                    selectedLessonId = null
                    selectedMark = subj to mark
                },
            )
        }
    }

    selectedMark?.let { (subj, mark) ->
        ModalBottomSheet(
            onDismissRequest = { selectedMark = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            MarkDetailSheetContent(
                markId = mark.id,
                subjectName = subj,
                fallbackValue = mark.value,
                fallbackWeight = mark.weight,
                fallbackForm = mark.controlFormName,
                fallbackComment = mark.comment,
                fallbackDate = mark.date,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun LessonCard(
    event: ScheduleEvent,
    lessonNumber: Int?,
    onOpenLesson: () -> Unit,
    onOpenMark: (EventMark) -> Unit,
) {
    val now = System.currentTimeMillis()
    val isCurrent = now in DateUtils.epochMillis(event.startAt)..DateUtils.epochMillis(event.finishAt)
    val stripeColor = when {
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

                    if (!event.marks.isNullOrEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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

                if (event.isLesson) {
                    val descs = event.homework?.descriptions?.filter { it.isNotBlank() }.orEmpty()
                    val matCount = (event.homework?.materials?.let { it.countExecute + it.countLearn } ?: 0) +
                        (event.homework?.entries?.sumOf { it.attachments?.size ?: 0 } ?: 0)

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Home,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Домашнее задание",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (descs.isNotEmpty()) descs.joinToString("\n") else "нет домашнего задания",
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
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

@Composable
private fun LessonDetailSheet(
    lessonId: Long,
    uiState: MainUiState,
    viewModel: MainViewModel,
    onMarkClick: (String, EventMark) -> Unit,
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
                            Text(info.subjectName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
                            if (info.marks.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(info.marks) { m ->
                                        MarkTile(m.value, m.weight) { onMarkClick(info.subjectName, m) }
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
