package ru.mikkikss.myschool.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mikkikss.myschool.data.RankMember
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.theme.Palette
import java.util.Locale

@Composable
fun RankingMemberRow(
    member: RankMember,
    viewModel: MainViewModel,
    uiState: MainUiState,
    monthly: Boolean = false,
    fallbackPlace: Int = member.rank.rankPlace,
) {
    val resolved = remember(member.personId, uiState.classmateNames, uiState.snapshot) {
        viewModel.resolvePerson(member.personId)
    }
    var showRenameDialog by remember { mutableStateOf(false) }

    val rawPlace = member.rank.place(monthly)
    val place = if (rawPlace > 0) rawPlace else fallbackPlace
    val average = member.rank.average(monthly)
    val trend = member.rank.trendFor(monthly)

    val (medalBg, medalFg) = Palette.medalColors(place)
    val badgeBg = if (medalBg == Color.Transparent) MaterialTheme.colorScheme.surfaceContainerHigh else medalBg
    val badgeFg = if (medalFg == Color.Unspecified) MaterialTheme.colorScheme.onSurface else medalFg
    val scoreColor = Palette.averageColor(average)
    val canRename = !resolved.isSelf && member.personId.isNotBlank()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = canRename) { showRenameDialog = true },
        shape = RoundedCornerShape(16.dp),
        border = if (resolved.isSelf) BorderStroke(1.5.dp, Palette.AccentBlue) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (resolved.isSelf) {
                Palette.AccentBlue.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = place.toString(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = badgeFg,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = resolved.name,
                        fontSize = 15.sp,
                        fontWeight = if (resolved.isSelf || resolved.isNamed) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (resolved.isNamed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (resolved.isSelf) {
                        Surface(shape = RoundedCornerShape(6.dp), color = Palette.AccentBlue) {
                            Text(
                                text = "Вы",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                if (!resolved.isNamed && canRename) {
                    Text(
                        text = "Нажми, чтобы подписать имя",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            when (trend?.lowercase(Locale.ROOT)) {
                "up" -> Icon(
                    Icons.AutoMirrored.Rounded.TrendingUp,
                    contentDescription = null,
                    tint = Palette.MarkFive,
                    modifier = Modifier.padding(end = 6.dp).size(16.dp),
                )
                "down" -> Icon(
                    Icons.AutoMirrored.Rounded.TrendingDown,
                    contentDescription = null,
                    tint = Palette.MarkTwo,
                    modifier = Modifier.padding(end = 6.dp).size(16.dp),
                )
            }

            if (average > 0.0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = scoreColor.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2f", average),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = scoreColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            if (canRename) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = "Подписать",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }

    if (showRenameDialog) {
        val current = uiState.classmateNames[member.personId].orEmpty()
        var input by remember(member.personId) { mutableStateOf(current) }

        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Подписать одноклассника", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "$place место • балл ${String.format(Locale.US, "%.2f", average)}\nИмя сохранится во всех топах (месяц, год и предметы).",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        label = { Text("Имя и фамилия") },
                        placeholder = { Text("Например, Артём Смирнов") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameClassmate(member.personId, input)
                    showRenameDialog = false
                }) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                Row {
                    if (current.isNotBlank()) {
                        TextButton(onClick = {
                            viewModel.renameClassmate(member.personId, "")
                            showRenameDialog = false
                        }) {
                            Text("Сбросить", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showRenameDialog = false }) {
                        Text("Отмена")
                    }
                }
            },
        )
    }
}

@Composable
fun ClassRankingSheet(
    initialMonthly: Boolean,
    queryDate: String,
    viewModel: MainViewModel,
    uiState: MainUiState,
) {
    var monthly by remember(initialMonthly) { mutableStateOf(initialMonthly) }

    LaunchedEffect(queryDate) {
        val existing = uiState.snapshot?.classRanking
        if (existing.isNullOrEmpty()) {
            viewModel.fetchQuarterRanking(queryDate)
        }
    }

    val rawMembers = uiState.snapshot?.classRanking?.takeIf { it.isNotEmpty() }
        ?: uiState.quarterRankings[queryDate]
    val failed = rawMembers == null && queryDate in uiState.quarterRankingFailed

    RankingSheetBody(
        title = if (monthly) "Топ класса • За месяц" else "Топ класса • За год",
        subtitle = if (monthly) "Рейтинг за последние 30 дней" else "Общий рейтинг с начала учебного года",
        rawMembers = rawMembers,
        monthly = monthly,
        onMonthlyChange = { monthly = it },
        errorText = if (failed) "Рейтинг сейчас недоступен" else null,
        showServerMismatchNote = true,
        viewModel = viewModel,
        uiState = uiState,
    )
}

@Composable
fun SubjectRankingSheet(
    subjectId: Long,
    subjectName: String,
    viewModel: MainViewModel,
    uiState: MainUiState,
    initialMonthly: Boolean = false,
) {
    var monthly by remember(subjectId, initialMonthly) { mutableStateOf(initialMonthly) }
    var members by remember(subjectId) { mutableStateOf<List<RankMember>?>(null) }
    var errorText by remember(subjectId) { mutableStateOf<String?>(null) }

    LaunchedEffect(subjectId) {
        viewModel.getSubjectRankingMembers(subjectId)
            .onSuccess { members = it }
            .onFailure { errorText = it.localizedMessage ?: "Не удалось загрузить рейтинг" }
    }

    RankingSheetBody(
        title = subjectName,
        subtitle = if (monthly) "Топ класса за последние 30 дней" else "Общий топ класса за год",
        rawMembers = members,
        monthly = monthly,
        onMonthlyChange = { monthly = it },
        errorText = errorText,
        showServerMismatchNote = true,
        viewModel = viewModel,
        uiState = uiState,
    )
}

@Composable
private fun RankingSheetBody(
    title: String,
    subtitle: String?,
    rawMembers: List<RankMember>?,
    monthly: Boolean,
    onMonthlyChange: (Boolean) -> Unit,
    errorText: String?,
    showServerMismatchNote: Boolean,
    viewModel: MainViewModel,
    uiState: MainUiState,
) {
    val hasMonthlyData = remember(rawMembers) { rawMembers?.any { it.rank.hasMonthly } == true }
    val filteredMembers = remember(rawMembers, monthly) {
        rawMembers
            ?.filter { if (monthly) it.rank.hasMonthly else it.rank.hasYearly }
            ?.sortedWith(
                compareBy<RankMember> {
                    val p = it.rank.place(monthly)
                    if (p > 0) p else Int.MAX_VALUE
                }.thenByDescending { it.rank.average(monthly) }
            )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 260.dp, max = 650.dp),
    ) {
        when {
            rawMembers == null && errorText == null -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text("Загружаем топ...", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            errorText != null -> {
                Text(
                    text = errorText,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            }
            else -> {
                val list = filteredMembers.orEmpty()
                val hasUnnamed = remember(list, uiState.classmateNames) {
                    list.any { !viewModel.resolvePerson(it.personId).isNamed }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                ) {
                    item {
                        Column(Modifier.padding(bottom = 12.dp)) {
                            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            Spacer(Modifier.height(12.dp))

                            // Month / Year toggle inside sheet
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.fillMaxWidth().padding(4.dp)) {
                                    listOf(true to "За месяц (30 дней)", false to "За год").forEach { (isMonthTab, label) ->
                                        val selected = monthly == isMonthTab
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(
                                                    if (selected) Palette.AccentBlue
                                                    else Color.Transparent
                                                )
                                                .clickable { onMonthlyChange(isMonthTab) }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 13.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }

                            if (showServerMismatchNote) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Palette.MarkThree.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, Palette.MarkThree.copy(alpha = 0.28f)),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 11.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = Palette.MarkThree,
                                            modifier = Modifier.padding(top = 1.dp).size(16.dp),
                                        )
                                        Text(
                                            text = "Балл в рейтинге может отличаться от калькулятора — это ошибка подсчёта на сервере «Моей школы» (сервер считает его не по четвертям и с задержкой).",
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            if (hasUnnamed && list.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = "Нажми на любого ученика, чтобы подписать имя — оно сохранится для всех топов.",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (list.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp, horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (monthly && !hasMonthlyData) {
                                        "Сервер не прислал рейтинг за последние 30 дней"
                                    } else {
                                        "За этот период рейтинга пока нет"
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (monthly && !hasMonthlyData) {
                                    TextButton(onClick = { onMonthlyChange(false) }) {
                                        Text("Показать рейтинг за год")
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(list, key = { _, m -> "${m.personId}_$monthly" }) { idx, m ->
                            RankingMemberRow(
                                member = m,
                                monthly = monthly,
                                fallbackPlace = idx + 1,
                                viewModel = viewModel,
                                uiState = uiState,
                            )
                        }
                    }
                }
            }
        }
    }
}
