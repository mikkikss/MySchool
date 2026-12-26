package ru.mikkikss.myschool.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.DiaryRepository
import ru.mikkikss.myschool.data.HomeworkFilterHelper
import ru.mikkikss.myschool.data.HomeworkFilterMode
import ru.mikkikss.myschool.data.HomeworkItem
import ru.mikkikss.myschool.data.HomeworkMaterial
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.theme.Palette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeworksScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val homeworks = uiState.snapshot?.homeworks.orEmpty()
    var selectedHomework by remember { mutableStateOf<HomeworkItem?>(null) }
    var filterMode by remember { mutableStateOf(HomeworkFilterMode.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }

    val totalCount = homeworks.size
    val doneCount = remember(homeworks, uiState.homeworkDoneOverrides) {
        homeworks.count { uiState.homeworkDoneOverrides[it.homeworkEntryStudentId] ?: it.isDone }
    }

    val filtered = remember(homeworks, filterMode, searchQuery, uiState.homeworkDoneOverrides) {
        HomeworkFilterHelper.filter(
            items = homeworks,
            mode = filterMode,
            query = searchQuery,
            isDoneProvider = { uiState.homeworkDoneOverrides[it.homeworkEntryStudentId] ?: it.isDone },
        )
    }

    val groupedByDay = remember(filtered) {
        filtered
            .sortedBy { it.date }
            .groupBy { it.date }
            .entries
            .toList()
    }

    if (homeworks.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "На ближайшую неделю заданий пока нет",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hw_header_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Выполнено $doneCount из $totalCount",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    val pct = if (totalCount > 0) (doneCount * 100 / totalCount) else 0
                                    Text(
                                        text = "$pct%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (pct == 100) Palette.MarkFive else Palette.AccentBlueSoft,
                                    )
                                    IconButton(
                                        onClick = {
                                            showSearch = !showSearch
                                            if (!showSearch) searchQuery = ""
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                            contentDescription = "Поиск заданий",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { if (totalCount > 0) doneCount.toFloat() / totalCount else 0f },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                color = if (doneCount == totalCount && totalCount > 0) Palette.MarkFive else Palette.AccentBlue,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                        }
                    }

                    if (showSearch) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Поиск по предмету или тексту...") },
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
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HomeworkFilterMode.entries) { mode ->
                            FilterChip(
                                selected = filterMode == mode,
                                onClick = { filterMode = mode },
                                label = { Text(mode.label, fontSize = 12.sp) },
                                shape = RoundedCornerShape(12.dp),
                            )
                        }
                    }
                }
            }

            if (groupedByDay.isEmpty()) {
                item(key = "hw_empty_filtered") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when (filterMode) {
                                HomeworkFilterMode.PENDING -> "Все задания выполнены!"
                                HomeworkFilterMode.DONE -> "Пока нет выполненных заданий"
                                HomeworkFilterMode.WITH_MATERIALS -> "Заданий с материалами не найдено"
                                HomeworkFilterMode.ALL -> "Ничего не найдено"
                            },
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(groupedByDay, key = { it.key }) { (dateStr, itemsForDay) ->
                val date = DateUtils.parseIsoDate(dateStr) ?: DateUtils.today()
                val diffDays = DateUtils.daysBetweenToday(date)
                val showClock = diffDays == 0 || diffDays == 1
                val dayUpper = DateUtils.humanDayUpper(date)
                val subtitle = DateUtils.relativeDaySubtitle(date)
                val dayDoneCount = itemsForDay.count { uiState.homeworkDoneOverrides[it.homeworkEntryStudentId] ?: it.isDone }
                val bySubject = remember(itemsForDay) { itemsForDay.groupBy { it.subjectName } }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                if (showClock) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Palette.HomeworkOrange),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Rounded.AccessTimeFilled,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column {
                                    Text(
                                        text = dayUpper,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = subtitle,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (dayDoneCount == itemsForDay.size) Palette.MarkFive.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = "$dayDoneCount/${itemsForDay.size}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (dayDoneCount == itemsForDay.size) Palette.MarkFive
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val shareBody = buildString {
                                            append("ДЗ на $dayUpper ($subtitle)\n\n")
                                            bySubject.forEach { (subj, list) ->
                                                append("$subj:\n")
                                                list.forEach { hw ->
                                                    append("• ${hw.description.ifBlank { hw.homework }}\n")
                                                }
                                                append("\n")
                                            }
                                        }.trim()
                                        sharePlainText(context, shareBody, "Поделиться ДЗ")
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Share,
                                        contentDescription = "Поделиться",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        bySubject.forEach { (subjectName, subjHomeworks) ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = subjectName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(8.dp))
                                subjHomeworks.forEachIndexed { idx, hw ->
                                    val isDone = uiState.homeworkDoneOverrides[hw.homeworkEntryStudentId] ?: hw.isDone
                                    val materialsCount = hw.materials.size + hw.attachments.size

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedHomework = hw }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        MySchoolCheckbox(
                                            checked = isDone,
                                            onToggle = {
                                                viewModel.toggleHomeworkDone(hw.homeworkEntryStudentId, !isDone)
                                            },
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = hw.description.ifBlank { hw.homework }.ifBlank { "нет домашнего задания" },
                                                fontSize = 15.sp,
                                                lineHeight = 20.sp,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis,
                                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant
                                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                            )
                                            if (materialsCount > 0) {
                                                Spacer(Modifier.height(4.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = DateUtils.formatMaterialsCount(materialsCount),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Palette.HomeworkOrange,
                                                    )
                                                    Spacer(Modifier.width(2.dp))
                                                    Icon(
                                                        Icons.Rounded.ChevronRight,
                                                        contentDescription = null,
                                                        tint = Palette.HomeworkOrange,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (idx != subjHomeworks.lastIndex) {
                                        Spacer(Modifier.height(10.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Показаны задания на ближайшую неделю",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }

    selectedHomework?.let { hw ->
        ModalBottomSheet(
            onDismissRequest = { selectedHomework = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            HomeworkDetailSheet(
                homework = hw,
                uiState = uiState,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
internal fun MySchoolCheckbox(checked: Boolean, onToggle: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(top = 2.dp)
            .size(23.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (checked) Palette.AccentBlue else Color.Transparent)
            .border(
                width = 1.8.dp,
                color = if (checked) Palette.AccentBlue else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(7.dp),
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
internal fun tintedActionButtonColors(): Pair<Color, Color> {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f || isSystemInDarkTheme()
    return if (isDark) Color(0xFF263560) to Color(0xFF86ACFF)
    else Color(0xFFE4ECFF) to Palette.AccentBlue
}

internal fun sharePlainText(context: Context, text: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, chooserTitle)) }
}

@Composable
internal fun MaterialsHeader(count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    ) {
        Text(
            text = "МАТЕРИАЛЫ К ДЗ",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Palette.HomeworkOrange),
            contentAlignment = Alignment.Center,
        ) {
            Text(count.toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

private fun materialStyle(type: String): Pair<ImageVector, Color> = when (type) {
    "test_spec_binding" -> Icons.Rounded.Checklist to Color(0xFFE04F33)
    "attachments" -> Icons.Rounded.AttachFile to Palette.AccentBlue
    "lesson_template" -> Icons.Rounded.NoteAlt to Color(0xFF8B5CF6)
    "atomic_object" -> Icons.AutoMirrored.Rounded.MenuBook to Color(0xFF22C55E)
    "game_app" -> Icons.Rounded.SportsEsports to Color(0xFF06B6D4)
    else -> Icons.Rounded.Description to Palette.HomeworkOrange
}

@Composable
internal fun MaterialItemCard(
    homeworkEntryId: Long,
    material: HomeworkMaterial,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (icon, iconBg) = remember(material.type) { materialStyle(material.type) }
    val (btnBg, btnFg) = tintedActionButtonColors()
    val directUrls = remember(material.urls) { DiaryRepository.extractDirectUrls(material.urls) }
    var launching by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val label = material.actionName.ifBlank {
        when (material.type) {
            "attachments" -> "Открыть"
            "test_spec_binding" -> "Пройти"
            else -> "Открыть"
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
                }
                Text(
                    text = material.typeName.ifBlank { "Материал МЭШ" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = material.title.ifBlank { material.typeName.ifBlank { "Материал к ДЗ" } },
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            val desc = material.description as? String
            if (!desc.isNullOrBlank()) {
                Text(text = desc, fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (errorText != null) {
                Text(text = errorText!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    errorText = null
                    if (material.type == "attachments") {
                        val fileUrl = directUrls.firstOrNull { it.first == "file_link" }?.second
                            ?: directUrls.firstOrNull()?.second
                        if (!fileUrl.isNullOrBlank()) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, fileUrl.toUri())) }
                                .onFailure { errorText = "Не удалось открыть файл" }
                        } else {
                            errorText = "Ссылка на файл не найдена"
                        }
                        return@Button
                    }

                    launching = true
                    scope.launch {
                        viewModel.launchMaterialUrl(homeworkEntryId, material.uuid, directUrls)
                            .onSuccess { url ->
                                launching = false
                                viewModel.openMaterialWeb(material.title, url)
                            }
                            .onFailure { err ->
                                launching = false
                                errorText = err.localizedMessage ?: "Не удалось открыть материал"
                            }
                    }
                },
                enabled = !launching,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = btnBg, contentColor = btnFg),
            ) {
                if (launching) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = btnFg)
                    Spacer(Modifier.width(10.dp))
                    Text("Открываем...", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun HomeworkDetailSheet(
    homework: HomeworkItem,
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val isDone = uiState.homeworkDoneOverrides[homework.homeworkEntryStudentId] ?: homework.isDone
    val date = DateUtils.parseIsoDate(homework.date) ?: DateUtils.today()
    val dateLabel = "${DateUtils.humanDay(date)} • ${DateUtils.relativeDaySubtitle(date)}"
    val hwText = homework.description.ifBlank { homework.homework }
    val attachments = remember(homework.attachments) { DiaryRepository.extractAttachments(homework.attachments) }
    val totalMaterials = homework.materials.size + attachments.size
    val timestamp = remember(homework.createdAt, homework.updatedAt) {
        DateUtils.formatHomeworkTimestamp(homework.createdAt, homework.updatedAt)
    }
    val (btnBg, btnFg) = tintedActionButtonColors()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text(homework.subjectName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(dateLabel, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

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
                        onToggle = { viewModel.toggleHomeworkDone(homework.homeworkEntryStudentId, !isDone) },
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = hwText.ifBlank { "Без текстового описания" },
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface,
                        )
                        if (totalMaterials > 0) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = DateUtils.formatMaterialsCount(totalMaterials),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Palette.HomeworkOrange,
                            )
                        }
                    }
                }

                if (!timestamp.isNullOrBlank()) {
                    Text(timestamp, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Button(
                    onClick = { sharePlainText(context, "${homework.subjectName} ($dateLabel)\n$hwText", "Поделиться заданием") },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = btnBg, contentColor = btnFg),
                ) {
                    Text("Поделиться", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (totalMaterials > 0) {
            MaterialsHeader(totalMaterials)
            homework.materials.forEach { mat ->
                MaterialItemCard(homework.homeworkEntryId, mat, viewModel)
            }
            attachments.forEach { (name, url) ->
                MaterialItemCard(
                    homeworkEntryId = homework.homeworkEntryId,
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
