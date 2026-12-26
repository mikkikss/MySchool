package ru.mikkikss.myschool.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.mikkikss.myschool.data.CustomDaySchedule
import ru.mikkikss.myschool.data.CustomLesson
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.LocalOcrProfile
import ru.mikkikss.myschool.data.LocalOcrProgress
import ru.mikkikss.myschool.data.LocalScheduleOcrEngine
import ru.mikkikss.myschool.data.PhotoScheduleParser
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.theme.Palette
import java.io.File
import java.time.LocalDate

@Composable
fun PhotoScheduleSheet(
    initialDate: LocalDate,
    uiState: MainUiState,
    viewModel: MainViewModel,
    onSaved: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var targetDateIso by remember(initialDate) { mutableStateOf(DateUtils.formatIso(initialDate)) }
    val initialExisting = uiState.customSchedules[DateUtils.formatIso(initialDate)]
    val existing = uiState.customSchedules[targetDateIso]

    var className by remember(initialDate) {
        mutableStateOf(
            initialExisting?.className?.takeIf { it.isNotBlank() }
                ?: uiState.activeChild?.className?.uppercase()?.takeIf { it.isNotBlank() }
                ?: "9А"
        )
    }
    // Keep photoPath & lessons decoupled from targetDateIso so auto-detected dates from OCR/AI/text
    // never wipe newly imported photos or parsed lessons!
    var photoPath by remember(initialDate) { mutableStateOf(initialExisting?.photoPath) }
    var hasUnsavedEdits by remember(initialDate) { mutableStateOf(false) }
    val lessons = remember(initialDate) {
        mutableStateListOf<CustomLesson>().apply {
            if (initialExisting != null) addAll(initialExisting.lessons)
        }
    }

    var isParsing by remember { mutableStateOf(false) }
    var parsingLocal by remember { mutableStateOf(false) }
    var localProgress by remember { mutableStateOf<LocalOcrProgress?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val activeLocalProfile = remember(uiState.settings.localOcrProfileId) {
        LocalOcrProfile.fromId(uiState.settings.localOcrProfileId)
    }
    var localModelsReady by remember(activeLocalProfile) {
        mutableStateOf(LocalScheduleOcrEngine.isProfileReady(context, activeLocalProfile))
    }
    var showPasteBox by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var showFullPhoto by remember { mutableStateOf(false) }
    var editingLessonIndex by remember { mutableStateOf<Int?>(null) } // -1 = new lesson

    val activeAiEndpoint = remember(uiState.settings.aiApiKey, uiState.settings.aiBaseUrl) {
        PhotoScheduleParser.resolveEndpoint(uiState.settings.aiApiKey, uiState.settings.aiBaseUrl)
    }
    val activeAiModel = uiState.settings.aiModel.trim().ifBlank { activeAiEndpoint.defaultModel }
    val isAiConfigured = uiState.settings.aiApiKey.isNotBlank() || uiState.settings.aiBaseUrl.isNotBlank()
    val preferLocal = uiState.settings.preferLocalPhotoOcr

    val knownSubjects = remember(uiState.snapshot?.subjectMarks) {
        uiState.snapshot?.subjectMarks.orEmpty().map { it.subjectName }.distinct().sorted()
    }

    fun runLocalRecognition(file: File) {
        scope.launch {
            isParsing = true
            parsingLocal = true
            errorMessage = null
            statusMessage = null
            localProgress = LocalOcrProgress("Подготовка локальной нейросети…", -1f)
            viewModel.parseSchedulePhotoLocally(
                photoFile = file,
                className = className,
                fallbackDateIso = targetDateIso,
                onProgress = { prog ->
                    scope.launch(Dispatchers.Main.immediate) {
                        localProgress = prog
                    }
                },
            ).onSuccess { parsed ->
                localModelsReady = LocalScheduleOcrEngine.isProfileReady(context, activeLocalProfile)
                targetDateIso = parsed.dateIso
                lessons.clear()
                lessons.addAll(parsed.lessons)
                hasUnsavedEdits = true
                val d = DateUtils.parseIsoDate(parsed.dateIso)
                statusMessage = "Локально найдено ${parsed.lessons.size} ур." +
                    if (d != null) " на ${DateUtils.shortDay(d)}" else ""
            }.onFailure { err ->
                statusMessage = null
                errorMessage = err.localizedMessage ?: "Не удалось распознать локально"
            }
            localProgress = null
            parsingLocal = false
            isParsing = false
        }
    }

    fun runAiRecognition(file: File) {
        scope.launch {
            isParsing = true
            parsingLocal = false
            errorMessage = null
            statusMessage = "ИИ ищет столбец $className на фото..."
            viewModel.parseSchedulePhotoWithAi(file, className, targetDateIso)
                .onSuccess { parsed ->
                    targetDateIso = parsed.dateIso
                    lessons.clear()
                    lessons.addAll(parsed.lessons)
                    hasUnsavedEdits = true
                    val d = DateUtils.parseIsoDate(parsed.dateIso)
                    statusMessage = "ИИ нашёл ${parsed.lessons.size} ур." +
                        if (d != null) " на ${DateUtils.shortDay(d)}" else ""
                }
                .onFailure { err ->
                    statusMessage = null
                    errorMessage = err.localizedMessage ?: "Не удалось распознать фото"
                }
            isParsing = false
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                errorMessage = null
                statusMessage = "Сжимаем фото..."
                viewModel.importSchedulePhoto(uri, targetDateIso)
                    .onSuccess { file ->
                        photoPath = file.absolutePath
                        hasUnsavedEdits = true
                        statusMessage = "Фото загружено"
                        if (preferLocal) {
                            runLocalRecognition(file)
                        } else if (isAiConfigured) {
                            runAiRecognition(file)
                        }
                    }
                    .onFailure {
                        statusMessage = null
                        errorMessage = it.localizedMessage ?: "Ошибка загрузки фото"
                    }
            }
        }
    }

    val parsedTargetDate = DateUtils.parseIsoDate(targetDateIso) ?: initialDate
    val today = remember { DateUtils.today() }
    val tomorrow = remember(today) { today.plusDays(1) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Фото-расписание", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "${DateUtils.humanDay(parsedTargetDate)} • ${DateUtils.weekday(parsedTargetDate)}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (existing != null) {
                TextButton(onClick = {
                    viewModel.deleteCustomSchedule(targetDateIso)
                    onDismiss()
                }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Quick date pills + class input
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                DateUtils.formatIso(initialDate) to DateUtils.shortDay(initialDate),
                DateUtils.formatIso(today) to "Сегодня",
                DateUtils.formatIso(tomorrow) to "Завтра",
            ).distinctBy { it.first }.forEach { (iso, label) ->
                val active = targetDateIso == iso
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .clickable {
                            targetDateIso = iso
                            if (!hasUnsavedEdits) {
                                val savedForDay = uiState.customSchedules[iso]
                                photoPath = savedForDay?.photoPath
                                lessons.clear()
                                if (savedForDay != null) lessons.addAll(savedForDay.lessons)
                            }
                        },
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            OutlinedTextField(
                value = className,
                onValueChange = { if (it.length <= 6) className = it },
                singleLine = true,
                label = { Text("Класс", fontSize = 11.sp) },
                modifier = Modifier.width(86.dp),
            )
        }

        // Photo preview / picker card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val pFile = photoPath?.let { File(it) }?.takeIf { it.exists() }
                if (pFile != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showFullPhoto = true },
                    ) {
                        AsyncImage(
                            model = pFile,
                            contentDescription = "Фото расписания",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.ZoomIn, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Text("Открыть крупно", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = { photoPicker.launch("image/*") },
                            enabled = !isParsing,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.95f),
                        ) {
                            Icon(Icons.Rounded.Image, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Другое",
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Button(
                            onClick = { runLocalRecognition(pFile) },
                            enabled = !isParsing,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Palette.MarkFive),
                            modifier = Modifier.weight(1.25f),
                        ) {
                            if (isParsing && parsingLocal) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(Icons.Rounded.Memory, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isParsing && parsingLocal) "Читаем…" else "Локально",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (!isAiConfigured) {
                                    onDismiss()
                                    viewModel.openAiSettings()
                                } else {
                                    runAiRecognition(pFile)
                                }
                            },
                            enabled = !isParsing,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.80f),
                        ) {
                            if (isParsing && !parsingLocal) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(15.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "ИИ",
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    localProgress?.let { prog ->
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = prog.stage,
                                fontSize = 12.sp,
                                color = Palette.AccentBlueSoft,
                                fontWeight = FontWeight.Medium,
                            )
                            if (prog.fraction >= 0f) {
                                LinearProgressIndicator(
                                    progress = { prog.fraction.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    color = Palette.MarkFive,
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    color = Palette.MarkFive,
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Palette.AccentBlue.copy(alpha = 0.12f))
                            .clickable { photoPicker.launch("image/*") }
                            .padding(vertical = 22.dp, horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Image, null, tint = Palette.AccentBlueSoft, modifier = Modifier.size(30.dp))
                            Text("Выбрать фото расписания из галереи", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Подойдёт фотка таблицы Excel с экрана или скрин из чата",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Active recognition mode bar with 1-tap shortcut to Settings -> AI & OCR
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onDismiss()
                            viewModel.openAiSettings()
                        },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (preferLocal) {
                                    if (localModelsReady) "${activeLocalProfile.title} • без лимитов"
                                    else "${activeLocalProfile.title} • скачается ${activeLocalProfile.approxSizeLabel}"
                                } else if (isAiConfigured) {
                                    "${activeAiEndpoint.providerName} • $activeAiModel"
                                } else {
                                    "Локально (${activeLocalProfile.title}) или ИИ"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Нажми, чтобы настроить локальный OCR или облачный ИИ",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Rounded.Settings, null, tint = Palette.AccentBlueSoft, modifier = Modifier.size(18.dp))
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(statusMessage!!, fontSize = 12.sp, color = Palette.MarkFive, fontWeight = FontWeight.Medium)
                }
                if (!errorMessage.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(errorMessage!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                        val retryFile = photoPath?.let { File(it) }?.takeIf { it.exists() }
                        if (!parsingLocal && retryFile != null && !isParsing) {
                            OutlinedButton(
                                onClick = { runLocalRecognition(retryFile) },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Rounded.Memory, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Распознать локально (без лимитов)", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Offline paste from class chat toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { showPasteBox = !showPasteBox },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Из текста чата", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = { editingLessonIndex = -1 },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Добавить урок", fontSize = 13.sp)
            }
        }

        AnimatedVisibility(visible = showPasteBox) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        minLines = 3,
                        maxLines = 6,
                        label = { Text("Вставь список уроков") },
                        placeholder = { Text("2. УК ИГ 174\n3. Физика 318\n4. Рус.яз 326") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val parsed = PhotoScheduleParser.parseFromText(pasteText, targetDateIso)
                            if (parsed.lessons.isNotEmpty()) {
                                targetDateIso = parsed.dateIso
                                lessons.clear()
                                lessons.addAll(parsed.lessons)
                                hasUnsavedEdits = true
                                statusMessage = "Разобрано ${parsed.lessons.size} ур. (оффлайн)"
                                errorMessage = null
                                showPasteBox = false
                            } else {
                                errorMessage = "Не удалось распознать строки — проверь формат"
                            }
                        },
                        enabled = pasteText.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Разобрать список")
                    }
                }
            }
        }

        // Lessons list preview/editor
        if (lessons.isNotEmpty()) {
            Text(
                text = "УРОКИ НА ${DateUtils.shortDay(parsedTargetDate).uppercase()} (${lessons.size})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    lessons.forEachIndexed { idx, l ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingLessonIndex = idx }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Palette.AccentBlue.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(l.number.toString(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Palette.AccentBlueSoft)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(l.subject, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = buildList {
                                    if (l.startTime.isNotBlank() && l.endTime.isNotBlank()) add("${l.startTime}–${l.endTime}")
                                    if (l.room.isNotBlank()) add(PhotoScheduleParser.formatRoomLabel(l.room))
                                }.joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { editingLessonIndex = idx }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Edit, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                            }
                            IconButton(onClick = { lessons.removeAt(idx) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Delete, null, tint = Palette.MarkTwo.copy(alpha = 0.85f), modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }

        // Save button
        Button(
            onClick = {
                val clean = CustomDaySchedule(
                    dateIso = targetDateIso,
                    className = className.trim(),
                    photoPath = photoPath,
                    lessons = lessons.sortedBy { it.number },
                )
                viewModel.saveCustomSchedule(clean)
                onSaved(parsedTargetDate)
            },
            enabled = lessons.isNotEmpty() || !photoPath.isNullOrBlank(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.AccentBlue),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Text(
                text = "Сохранить на ${DateUtils.shortDay(parsedTargetDate)}",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }

    if (showFullPhoto && !photoPath.isNullOrBlank()) {
        FullScreenPhotoDialog(photoPath = photoPath!!, onDismiss = { showFullPhoto = false })
    }

    editingLessonIndex?.let { idx ->
        val existingLesson = if (idx >= 0) lessons.getOrNull(idx) else null
        val defaultNum = existingLesson?.number ?: ((lessons.maxOfOrNull { it.number } ?: 0) + 1)
        LessonEditorDialog(
            initial = existingLesson ?: CustomLesson(
                number = defaultNum,
                startTime = PhotoScheduleParser.DEFAULT_BELL_SLOTS[defaultNum]?.first.orEmpty(),
                endTime = PhotoScheduleParser.DEFAULT_BELL_SLOTS[defaultNum]?.second.orEmpty(),
                subject = "",
                room = "",
            ),
            knownSubjects = knownSubjects,
            onDismiss = { editingLessonIndex = null },
            onSave = { updated ->
                if (idx >= 0 && idx < lessons.size) lessons[idx] = updated else lessons.add(updated)
                lessons.sortBy { it.number }
                editingLessonIndex = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonEditorDialog(
    initial: CustomLesson,
    knownSubjects: List<String>,
    onDismiss: () -> Unit,
    onSave: (CustomLesson) -> Unit,
) {
    var number by remember { mutableIntStateOf(initial.number) }
    var subject by remember { mutableStateOf(initial.subject) }
    var room by remember { mutableStateOf(initial.room) }
    var start by remember { mutableStateOf(initial.startTime) }
    var end by remember { mutableStateOf(initial.endTime) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Урок №$number", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Lesson number quick chips 0..8
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    (0..8).forEach { n ->
                        val active = number == n
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    number = n
                                    PhotoScheduleParser.DEFAULT_BELL_SLOTS[n]?.let { (s, e) ->
                                        start = s
                                        end = e
                                    }
                                },
                        ) {
                            Text(
                                text = "$n",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    singleLine = true,
                    label = { Text("Предмет") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (knownSubjects.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        knownSubjects.take(10).forEach { s ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { subject = s },
                            ) {
                                Text(
                                    text = s.take(16),
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it },
                        singleLine = true,
                        label = { Text("Начало") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it },
                        singleLine = true,
                        label = { Text("Конец") },
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    singleLine = true,
                    label = { Text("Кабинет (необязательно)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CustomLesson(
                            number = number,
                            startTime = start.trim(),
                            endTime = end.trim(),
                            subject = PhotoScheduleParser.expandAbbreviation(subject),
                            room = PhotoScheduleParser.normalizeRoom(room),
                        )
                    )
                },
                enabled = subject.isNotBlank(),
            ) {
                Text("Готово")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

@Composable
fun FullScreenPhotoDialog(
    photoPath: String,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.6f
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 6f)
                        scale = newScale
                        offset = if (newScale > 1f) offset + pan else Offset.Zero
                    }
                },
        ) {
            AsyncImage(
                model = File(photoPath),
                contentDescription = "Расписание",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    ),
            )
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(18.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color.White)
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp),
            ) {
                Text(
                    text = "Раздвинь пальцами для зума • двойной тап — сброс",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
