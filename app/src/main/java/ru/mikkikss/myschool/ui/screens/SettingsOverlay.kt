package ru.mikkikss.myschool.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.mikkikss.myschool.BuildConfig
import ru.mikkikss.myschool.R
import ru.mikkikss.myschool.data.AiModelInfo
import ru.mikkikss.myschool.data.AiModelTestResult
import ru.mikkikss.myschool.data.FestiveSeason
import ru.mikkikss.myschool.data.FestiveThemeMode
import ru.mikkikss.myschool.data.LocalOcrProfile
import ru.mikkikss.myschool.data.LocalOcrProgress
import ru.mikkikss.myschool.data.LocalScheduleOcrEngine
import ru.mikkikss.myschool.data.PhotoScheduleParser
import ru.mikkikss.myschool.data.ThemeMode
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.UpdateDownloadPhase
import ru.mikkikss.myschool.ui.components.MarkTile
import ru.mikkikss.myschool.ui.theme.Palette

private const val REPO_URL = "https://github.com/mikkikss/MySchool"
private const val RELEASES_URL = "$REPO_URL/releases"
private const val ISSUES_URL = "$REPO_URL/issues"

private enum class SettingsPage(val title: String) {
    ROOT("Настройки"),
    GENERAL("Общие"),
    AI("ИИ и распознавание"),
    NOTIFICATIONS("Уведомления"),
    APPEARANCE("Внешний вид"),
    ABOUT("О приложении"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsOverlay(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var page by remember {
        mutableStateOf(if (uiState.settingsOpenAiPage) SettingsPage.AI else SettingsPage.ROOT)
    }
    LaunchedEffect(uiState.settingsOpenAiPage) {
        if (uiState.settingsOpenAiPage) page = SettingsPage.AI
    }
    val settings = uiState.settings

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            topBar = {
                MediumTopAppBar(
                    title = { Text(page.title) },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (page == SettingsPage.ROOT) onDismiss() else page = SettingsPage.ROOT
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                        }
                    },
                    actions = {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .padding(end = 14.dp)
                                .clip(CircleShape)
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, ISSUES_URL.toUri()))
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "Сообщить о проблеме",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Icon(
                                    Icons.Rounded.BugReport,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                )
            }
        ) { padding ->
            AnimatedContent(
                targetState = page,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "settings_page",
                modifier = Modifier.padding(padding).fillMaxSize(),
            ) { current ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (current) {
                        SettingsPage.ROOT -> {
                            uiState.availableUpdate?.let { upd ->
                                val updState = uiState.updateInstallState
                                val updSubtitle = when (updState.phase) {
                                    UpdateDownloadPhase.DOWNLOADING -> {
                                        val pct = if (updState.totalBytes > 0L) {
                                            " (${((updState.downloadedBytes * 100L) / updState.totalBytes).toInt().coerceIn(0, 100)}%)"
                                        } else ""
                                        "Скачивается обновление$pct…"
                                    }
                                    UpdateDownloadPhase.READY -> "Скачано • нажми, чтобы установить"
                                    UpdateDownloadPhase.NEEDS_PERMISSION -> "Нужно разрешить установку в настройках"
                                    else -> "Нажми, чтобы скачать и установить прямо в приложении"
                                }
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable { viewModel.openUpdateDialog() },
                                    shape = RoundedCornerShape(22.dp),
                                    border = BorderStroke(1.2.dp, Palette.MarkFive.copy(alpha = 0.55f)),
                                    colors = CardDefaults.cardColors(containerColor = Palette.MarkFive.copy(alpha = 0.14f)),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.NewReleases,
                                            contentDescription = null,
                                            tint = Palette.MarkFive,
                                            modifier = Modifier.padding(end = 12.dp).size(24.dp),
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = "Доступна версия ${upd.versionName}",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Palette.MarkFive,
                                            )
                                            Text(
                                                text = updSubtitle,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Palette.MarkFive, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            SettingsCategoryCard(Icons.Rounded.Settings, "Общие", "Расписание, перемены, порог и данные") {
                                page = SettingsPage.GENERAL
                            }
                            val aiSummary = remember(settings.preferLocalPhotoOcr, settings.localOcrProfileId, settings.aiApiKey, settings.aiBaseUrl, settings.aiModel) {
                                if (settings.preferLocalPhotoOcr) {
                                    val prof = LocalOcrProfile.fromId(settings.localOcrProfileId)
                                    "Локально • ${prof.title}"
                                } else if (settings.aiApiKey.isBlank() && settings.aiBaseUrl.isBlank()) {
                                    "Локальный OCR, токен, ссылка API и модели"
                                } else {
                                    val ep = PhotoScheduleParser.resolveEndpoint(settings.aiApiKey, settings.aiBaseUrl)
                                    val m = settings.aiModel.ifBlank { ep.defaultModel }
                                    "${ep.providerName} • $m"
                                }
                            }
                            SettingsCategoryCard(Icons.Rounded.AutoAwesome, "ИИ и распознавание", aiSummary) {
                                page = SettingsPage.AI
                            }
                            SettingsCategoryCard(Icons.Rounded.Notifications, "Уведомления", "Фоновая проверка новых оценок") {
                                page = SettingsPage.NOTIFICATIONS
                            }
                            SettingsCategoryCard(Icons.Rounded.Brush, "Внешний вид", "Тёмная тема, AMOLED и размер предметов") {
                                page = SettingsPage.APPEARANCE
                            }
                            SettingsCategoryCard(Icons.Rounded.Info, "О приложении", "Авторы и ссылки на GitHub") {
                                page = SettingsPage.ABOUT
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                OutlinedButton(onClick = {
                                    onDismiss()
                                    viewModel.logout()
                                }) {
                                    Text("Выйти из аккаунта")
                                }
                            }
                        }

                        SettingsPage.GENERAL -> {
                            ToggleSettingCard(
                                title = "Номера уроков",
                                subtitle = "Показывать «1 урок, 2 урок...» в расписании",
                                checked = settings.showLessonNumbers,
                                onChecked = { v -> viewModel.updateSettings { it.copy(showLessonNumbers = v) } },
                            )
                            ToggleSettingCard(
                                title = "Перемены между уроками",
                                subtitle = "Показывать длительность перемен",
                                checked = settings.showBreaks,
                                onChecked = { v -> viewModel.updateSettings { it.copy(showBreaks = v) } },
                            )
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Порог округления оценок", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Используется в прогнозе итоговых оценок и калькуляторе",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(0.50f to "x.50", 0.55f to "x.55", 0.60f to "x.60", 0.65f to "x.65").forEach { (v, lbl) ->
                                            FilterChip(
                                                selected = kotlin.math.abs(settings.roundingThreshold - v) < 0.01f,
                                                onClick = { viewModel.updateSettings { it.copy(roundingThreshold = v) } },
                                                label = { Text(lbl) },
                                            )
                                        }
                                    }
                                }
                            }

                            // Auto-update toggles
                            ToggleSettingCard(
                                title = "Автопроверка обновлений",
                                subtitle = "Проверять новые релизы при запуске и возврате в приложение",
                                checked = settings.autoCheckUpdates,
                                onChecked = { v -> viewModel.updateSettings { it.copy(autoCheckUpdates = v) } },
                            )
                            AnimatedVisibility(visible = settings.autoCheckUpdates) {
                                ToggleSettingCard(
                                    title = "Автоматически скачивать APK",
                                    subtitle = "Тихо загружать новую версию в фоне и сразу предлагать установку",
                                    checked = settings.autoDownloadUpdates,
                                    onChecked = { v -> viewModel.updateSettings { it.copy(autoDownloadUpdates = v) } },
                                )
                            }

                            // Storage & data management card
                            StorageManagerCard(uiState = uiState, viewModel = viewModel)
                        }

                        SettingsPage.AI -> {
                            AiSettingsPageContent(uiState = uiState, viewModel = viewModel)
                        }

                        SettingsPage.NOTIFICATIONS -> {
                            ToggleSettingCard(
                                title = "Уведомления о новых оценках",
                                subtitle = "Фоновая проверка без лишней нагрузки на батарею",
                                checked = settings.notificationsEnabled,
                                onChecked = { v -> viewModel.updateSettings { it.copy(notificationsEnabled = v) } },
                            )
                            ToggleSettingCard(
                                title = "Проверять только по Wi-Fi",
                                subtitle = "Экономить мобильный трафик в фоне",
                                checked = settings.notifyWifiOnly,
                                onChecked = { v -> viewModel.updateSettings { it.copy(notifyWifiOnly = v) } },
                            )
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Интервал проверки", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(10, 15, 30, 60).forEach { mins ->
                                            FilterChip(
                                                selected = settings.notifyIntervalMinutes == mins,
                                                onClick = { viewModel.updateSettings { it.copy(notifyIntervalMinutes = mins) } },
                                                label = { Text("$mins мин") },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SettingsPage.APPEARANCE -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Тема оформления", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            ThemeMode.DARK to "Тёмная",
                                            ThemeMode.LIGHT to "Светлая",
                                            ThemeMode.SYSTEM to "Системная",
                                        ).forEach { (m, label) ->
                                            FilterChip(
                                                selected = settings.themeMode == m,
                                                onClick = { viewModel.updateSettings { it.copy(themeMode = m) } },
                                                label = { Text(label) },
                                            )
                                        }
                                    }
                                }
                            }

                            // New Year Festive Theme Card
                            val isFestiveNow = FestiveSeason.isFestiveActive(settings.festiveThemeMode)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                border = if (isFestiveNow) BorderStroke(1.dp, Palette.Gold.copy(alpha = 0.35f)) else null,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Новогоднее оформление", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Гирлянда, снежинки, праздничные иконки и поздравление. Авто: с 15 декабря по 15 января.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(
                                            FestiveThemeMode.AUTO to "Авто",
                                            FestiveThemeMode.ON to "Вкл",
                                            FestiveThemeMode.OFF to "Выкл",
                                        ).forEach { (m, label) ->
                                            FilterChip(
                                                selected = settings.festiveThemeMode == m,
                                                onClick = { viewModel.updateSettings { it.copy(festiveThemeMode = m) } },
                                                label = { Text(label) },
                                            )
                                        }
                                    }
                                    AnimatedVisibility(visible = isFestiveNow) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("Снегопад на фоне", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                                Switch(
                                                    checked = settings.festiveSnowEnabled,
                                                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(festiveSnowEnabled = v) } },
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    onDismiss()
                                                    viewModel.triggerFireworks()
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = Palette.Gold,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Запустить салют", color = Palette.Gold, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                            ToggleSettingCard(
                                title = "Режим AMOLED",
                                subtitle = "Абсолютно чёрный фон в тёмной теме",
                                checked = settings.amoledBlack,
                                onChecked = { v -> viewModel.updateSettings { it.copy(amoledBlack = v) } },
                            )
                            ToggleSettingCard(
                                title = "Динамические цвета (Material You)",
                                subtitle = "Подстраивать акценты под обои Android 12+",
                                checked = settings.dynamicColor,
                                onChecked = { v -> viewModel.updateSettings { it.copy(dynamicColor = v) } },
                            )

                            // Subject cards & text size with live preview
                            val clampedScale = settings.subjectCardScale.coerceIn(0.75f, 1.20f)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text("Размер текста и предметов", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "Масштаб карточек и оценок во вкладке «Оценки»",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Surface(shape = RoundedCornerShape(9.dp), color = Palette.AccentBlue.copy(alpha = 0.18f)) {
                                            Text(
                                                text = "${(clampedScale * 100).toInt()}%",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Palette.AccentBlueSoft,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            )
                                        }
                                    }

                                    // Live preview card
                                    Surface(
                                        shape = RoundedCornerShape((18f * clampedScale).coerceIn(13f, 20f).dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding((12f * clampedScale).dp),
                                            verticalArrangement = Arrangement.spacedBy((10f * clampedScale).dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "Информатика",
                                                    fontSize = (16f * clampedScale).sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    Surface(
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                                    ) {
                                                        Text(
                                                            text = "4.75",
                                                            fontSize = (13f * clampedScale).sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = (8f * clampedScale).dp, vertical = (4f * clampedScale).dp),
                                                        )
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = Palette.MarkFive.copy(alpha = 0.18f),
                                                    ) {
                                                        Text(
                                                            text = "≈ 5",
                                                            fontSize = (13f * clampedScale).sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Palette.MarkFive,
                                                            modifier = Modifier.padding(horizontal = (8f * clampedScale).dp, vertical = (4f * clampedScale).dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy((6f * clampedScale).dp)) {
                                                MarkTile("5", 2, size = (42f * clampedScale).dp)
                                                MarkTile("4", 1, size = (42f * clampedScale).dp)
                                                MarkTile("5", 1, size = (42f * clampedScale).dp)
                                                MarkTile("5", 1, size = (42f * clampedScale).dp)
                                            }
                                        }
                                    }

                                    Slider(
                                        value = clampedScale,
                                        onValueChange = { v ->
                                            val snapped = (v * 20).toInt() / 20f
                                            viewModel.updateSettings { it.copy(subjectCardScale = snapped) }
                                        },
                                        valueRange = 0.75f..1.20f,
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        listOf(
                                            0.80f to "Компакт",
                                            0.90f to "Меньше",
                                            1.00f to "Обычный",
                                            1.15f to "Крупный",
                                        ).forEach { (preset, lbl) ->
                                            val active = kotlin.math.abs(clampedScale - preset) < 0.03f
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { viewModel.updateSettings { it.copy(subjectCardScale = preset) } },
                                            ) {
                                                Text(
                                                    text = lbl,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    textAlign = TextAlign.Center,
                                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(vertical = 7.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        SettingsPage.ABOUT -> {
                            AboutSectionContent(uiState = uiState, viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiSettingsPageContent(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = uiState.settings

    var apiKey by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
    var baseUrl by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var selectedModel by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }

    var isLoadingModels by remember { mutableStateOf(false) }
    var discoveryStatus by remember { mutableStateOf<String?>(null) }
    var discoveryError by remember { mutableStateOf<String?>(null) }
    var discoveredModels by remember { mutableStateOf<List<AiModelInfo>>(emptyList()) }

    var searchQuery by remember { mutableStateOf("") }
    var visionOnly by remember { mutableStateOf(true) }
    var freeOnly by remember { mutableStateOf(false) }

    val testResults = remember { mutableStateMapOf<String, AiModelTestResult>() }
    val testingModels = remember { mutableStateMapOf<String, Boolean>() }

    val endpoint = remember(apiKey, baseUrl) {
        PhotoScheduleParser.resolveEndpoint(apiKey, baseUrl)
    }
    val effectiveModel = selectedModel.trim().ifBlank { endpoint.defaultModel }

    fun persist(k: String = apiKey, u: String = baseUrl, m: String = selectedModel) {
        viewModel.updateSettings {
            it.copy(aiApiKey = k.trim(), aiBaseUrl = u.trim(), aiModel = m.trim())
        }
    }

    fun runFetchModels() {
        persist()
        scope.launch {
            isLoadingModels = true
            discoveryError = null
            discoveryStatus = null
            PhotoScheduleParser.fetchAvailableModels(apiKey, baseUrl)
                .onSuccess { res ->
                    discoveredModels = res.models
                    val visCount = res.models.count { it.supportsVision }
                    discoveryStatus = "${res.endpoint.providerName}: найдено ${res.models.size} моделей ($visCount с фото) • ${res.latencyMs} мс"
                    // Auto-pick best vision model if user hasn't picked one yet or current isn't in list
                    if (selectedModel.isBlank() || res.models.none { it.id == selectedModel }) {
                        val best = res.models.firstOrNull { it.supportsVision && it.isFree }
                            ?: res.models.firstOrNull { it.supportsVision }
                            ?: res.models.firstOrNull()
                        if (best != null) {
                            selectedModel = best.id
                            persist(m = best.id)
                        }
                    }
                }
                .onFailure { err ->
                    discoveryError = err.localizedMessage ?: "Не удалось получить список моделей"
                }
            isLoadingModels = false
        }
    }

    fun runTestModel(modelId: String) {
        persist()
        scope.launch {
            testingModels[modelId] = true
            val res = PhotoScheduleParser.testModel(apiKey, baseUrl, modelId)
            testResults[modelId] = res
            testingModels.remove(modelId)
        }
    }

    // Local On-Device OCR (PP-OCRv5 ONNX) Card — 4 device tiers, zero limits, works offline!
    val activeProfile = remember(settings.localOcrProfileId) { LocalOcrProfile.fromId(settings.localOcrProfileId) }
    val recommendedProfile = remember { LocalScheduleOcrEngine.recommendedProfileForDevice(context) }
    val deviceRamGb = remember { LocalScheduleOcrEngine.deviceRamGb(context) }

    var refreshTick by remember { mutableStateOf(0) }
    val activeReady = remember(activeProfile, refreshTick) { LocalScheduleOcrEngine.isProfileReady(context, activeProfile) }
    val totalCachedMb = remember(refreshTick) { LocalScheduleOcrEngine.installedTotalSizeMb(context) }
    var localDownloading by remember { mutableStateOf(false) }
    var localProg by remember { mutableStateOf<LocalOcrProgress?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Palette.MarkFive.copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Memory, null, tint = Palette.MarkFive, modifier = Modifier.size(20.dp))
                    Text("Локальный OCR (без лимитов)", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (activeReady) Palette.MarkFive.copy(alpha = 0.16f) else Palette.AccentBlue.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = if (totalCachedMb >= 0.5) String.format(java.util.Locale.US, "Кэш %.1f МБ", totalCachedMb) else "Не скачано",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (activeReady) Palette.MarkFive else Palette.AccentBlueSoft,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = String.format(
                    java.util.Locale.US,
                    "Читает фото таблиц Excel прямо на телефоне без ключей, VPN и лимитов Gemini. ОЗУ устройства: ~%.1f ГБ — для тебя оптимальна «%s».",
                    deviceRamGb,
                    recommendedProfile.title,
                ),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Использовать локально по умолчанию", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = "Автоматически запускать при выборе фото",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.preferLocalPhotoOcr,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(preferLocalPhotoOcr = v) } },
                )
            }

            // 4 selectable device-tier OCR models
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                LocalOcrProfile.entries.forEach { prof ->
                    val isSelected = prof == activeProfile
                    val isProfReady = remember(prof, refreshTick) { LocalScheduleOcrEngine.isProfileReady(context, prof) }
                    val isDeviceRec = prof == recommendedProfile
                    val badgeColor = when (prof) {
                        LocalOcrProfile.LITE -> Color(0xFF28B8A5)
                        LocalOcrProfile.BALANCED -> Palette.MarkFive
                        LocalOcrProfile.CYRILLIC_HD -> Palette.AccentBlueSoft
                        LocalOcrProfile.ULTRA -> Palette.HomeworkOrange
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !localDownloading) {
                                viewModel.updateSettings { it.copy(localOcrProfileId = prof.id) }
                                localError = null
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) Palette.MarkFive.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (isSelected) BorderStroke(1.2.dp, Palette.MarkFive.copy(alpha = 0.6f)) else null,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = prof.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (isProfReady) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Скачано",
                                            tint = Palette.MarkFive,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(7.dp), color = badgeColor.copy(alpha = 0.16f)) {
                                        Text(
                                            text = prof.badge,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = prof.description,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isProfReady) "Скачано • готово оффлайн" else "Размер: ${prof.approxSizeLabel}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isProfReady) Palette.MarkFive else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isDeviceRec) {
                                    Text(
                                        text = "• оптимально для твоего телефона",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Palette.AccentBlueSoft,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            localProg?.let { p ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(p.stage, fontSize = 12.sp, color = Palette.MarkFive, fontWeight = FontWeight.Medium)
                    if (p.fraction >= 0f) {
                        LinearProgressIndicator(
                            progress = { p.fraction.coerceIn(0f, 1f) },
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

            if (!localError.isNullOrBlank()) {
                Text(localError!!, fontSize = 12.sp, color = Palette.MarkTwo)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            localDownloading = true
                            localError = null
                            localProg = LocalOcrProgress("Подключаемся к серверу моделей…", 0f)
                            LocalScheduleOcrEngine.ensureProfileDownloaded(context, activeProfile) { pr ->
                                scope.launch(Dispatchers.Main.immediate) { localProg = pr }
                            }.onSuccess {
                                refreshTick++
                                localProg = null
                            }.onFailure { err ->
                                localError = err.localizedMessage ?: "Ошибка скачивания"
                                localProg = null
                            }
                            localDownloading = false
                        }
                    },
                    enabled = !localDownloading && !activeReady,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.MarkFive),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.CloudDownload, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            localDownloading -> "Скачиваем…"
                            activeReady -> "Выбранная модель готова"
                            else -> "Скачать (${activeProfile.approxSizeLabel})"
                        },
                        fontSize = 12.sp,
                        color = Color.White,
                    )
                }
                if (totalCachedMb >= 0.5) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                LocalScheduleOcrEngine.deleteAllModels(context)
                                refreshTick++
                            }
                        },
                        enabled = !localDownloading,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Очистить кэш моделей", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    // Auto-detected provider summary card
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Palette.AccentBlue.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Palette.AccentBlueSoft, modifier = Modifier.size(18.dp))
                    Text("Определён: ${endpoint.providerName}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Surface(shape = RoundedCornerShape(8.dp), color = Palette.AccentBlue.copy(alpha = 0.16f)) {
                    Text(
                        text = if (endpoint.isGeminiNative) "Gemini API" else "OpenAI API",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Palette.AccentBlueSoft,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = "Адрес: ${endpoint.baseUrl}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Активная модель: $effectiveModel",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    // Credentials & Endpoint Card
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Подключение к ИИ", fontSize = 15.sp, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = apiKey,
                onValueChange = {
                    apiKey = it
                    persist(k = it)
                },
                singleLine = true,
                label = { Text("API-токен / ключ") },
                placeholder = { Text("sk-or-..., AIza..., gsk_..., sk-...") },
                trailingIcon = {
                    if (apiKey.isNotEmpty()) {
                        IconButton(onClick = {
                            apiKey = ""
                            persist(k = "")
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = baseUrl,
                onValueChange = {
                    baseUrl = it
                    persist(u = it)
                },
                singleLine = true,
                label = { Text("Ссылка на API (пусто = авто)") },
                placeholder = { Text("https://openrouter.ai/api/v1 или свой прокси") },
                trailingIcon = {
                    if (baseUrl.isNotEmpty()) {
                        IconButton(onClick = {
                            baseUrl = ""
                            persist(u = "")
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            // Quick URL presets
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "Авто" to "",
                    "OpenRouter" to "https://openrouter.ai/api/v1",
                    "Gemini" to "https://generativelanguage.googleapis.com/v1beta",
                    "Groq" to "https://api.groq.com/openai/v1",
                    "ProxyAPI" to "https://api.proxyapi.ru/openai/v1",
                ).forEach { (lbl, presetUrl) ->
                    val active = baseUrl.trim().equals(presetUrl, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = if (active) Palette.AccentBlue else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .clickable {
                                baseUrl = presetUrl
                                persist(u = presetUrl)
                            },
                    ) {
                        Text(
                            text = lbl,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = selectedModel,
                onValueChange = {
                    selectedModel = it
                    persist(m = it)
                },
                singleLine = true,
                label = { Text("Модель (пусто = ${endpoint.defaultModel})") },
                placeholder = { Text(endpoint.defaultModel) },
                modifier = Modifier.fillMaxWidth(),
            )

            // Action Buttons: Fetch Models + Test Selected Model
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { runFetchModels() },
                    enabled = !isLoadingModels && (apiKey.isNotBlank() || baseUrl.isNotBlank()),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.AccentBlue),
                    modifier = Modifier.weight(1.15f),
                ) {
                    if (isLoadingModels) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isLoadingModels) "Ищем..." else "Загрузить модели", fontSize = 12.sp, maxLines = 1)
                }

                val isTestingCurrent = testingModels[effectiveModel] == true
                OutlinedButton(
                    onClick = { runTestModel(effectiveModel) },
                    enabled = !isTestingCurrent && (apiKey.isNotBlank() || baseUrl.isNotBlank()),
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(0.95f),
                ) {
                    if (isTestingCurrent) {
                        CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(if (isTestingCurrent) "Тест..." else "Проверить", fontSize = 12.sp, maxLines = 1)
                }
            }

            // Active model test result banner
            testResults[effectiveModel]?.let { tr ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (tr.ok) Palette.MarkFive.copy(alpha = 0.14f) else Palette.MarkTwo.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (tr.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (tr.ok) Palette.MarkFive else Palette.MarkTwo,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${tr.modelId}: ${tr.message}",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (tr.ok) Palette.MarkFive else Palette.MarkTwo,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            if (!discoveryStatus.isNullOrBlank()) {
                Text(discoveryStatus!!, fontSize = 12.sp, color = Palette.MarkFive, fontWeight = FontWeight.Medium)
            }
            if (!discoveryError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Palette.MarkTwo.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = discoveryError!!,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = Palette.MarkTwo,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Helper links to get free keys
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://openrouter.ai/keys".toUri())) }
                    },
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Ключ OpenRouter", fontSize = 11.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://aistudio.google.com/apikey".toUri())) }
                    },
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Ключ Gemini", fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }

    // Discovered Models Selector
    AnimatedVisibility(visible = discoveredModels.isNotEmpty()) {
        val filtered = remember(discoveredModels, searchQuery, visionOnly, freeOnly) {
            val q = searchQuery.trim().lowercase()
            discoveredModels.filter { m ->
                (!visionOnly || m.supportsVision) &&
                    (!freeOnly || m.isFree) &&
                    (q.isBlank() || m.id.lowercase().contains(q) || m.displayName.lowercase().contains(q))
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ДОСТУПНЫЕ МОДЕЛИ (${filtered.size} из ${discoveredModels.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                    placeholder = { Text("Поиск (gemini, gpt-4o, qwen, llama...)", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visionOnly,
                        onClick = { visionOnly = !visionOnly },
                        label = { Text("Только с фото", fontSize = 12.sp) },
                    )
                    FilterChip(
                        selected = freeOnly,
                        onClick = { freeOnly = !freeOnly },
                        label = { Text("Бесплатные", fontSize = 12.sp) },
                    )
                }

                if (filtered.isEmpty()) {
                    Text(
                        text = "По фильтру моделей не найдено — попробуй отключить «Только с фото» или очистить поиск.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filtered.take(40).forEach { m ->
                            val isSelected = effectiveModel == m.id
                            val tr = testResults[m.id]
                            val isTesting = testingModels[m.id] == true
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) Palette.AccentBlue.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (isSelected) BorderStroke(1.3.dp, Palette.AccentBlue) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedModel = m.id
                                        persist(m = m.id)
                                    },
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = m.id,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (m.displayName != m.id) {
                                                Text(
                                                    text = m.displayName,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            if (m.supportsVision) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = Palette.MarkFive.copy(alpha = 0.18f)) {
                                                    Text(
                                                        text = "Фото",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Palette.MarkFive,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            if (m.isFree) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = Palette.AccentBlue.copy(alpha = 0.18f)) {
                                                    Text(
                                                        text = "Free",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Palette.AccentBlueSoft,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable(enabled = !isTesting) { runTestModel(m.id) },
                                            ) {
                                                if (isTesting) {
                                                    Box(Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                                        CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.8.dp)
                                                    }
                                                } else {
                                                    Text(
                                                        text = "Тест",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (tr != null) {
                                        Text(
                                            text = if (tr.ok) "✓ ${tr.message}" else "✕ ${tr.message}",
                                            fontSize = 11.sp,
                                            color = if (tr.ok) Palette.MarkFive else Palette.MarkTwo,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                        if (filtered.size > 40) {
                            Text(
                                text = "Показаны первые 40 из ${filtered.size} — уточни поиск сверху",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageManagerCard(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }
    var confirmClearPhotos by remember { mutableStateOf(false) }
    var confirmResetNames by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val photosMb = remember(tick, uiState.customSchedules.size) { viewModel.store.schedulePhotosSizeBytes() / (1024.0 * 1024.0) }
    val avatarsMb = remember(tick, uiState.customAvatars.size) { viewModel.store.avatarsSizeBytes() / (1024.0 * 1024.0) }
    val snapMb = remember(tick, uiState.snapshot?.syncedAtMs) { viewModel.store.snapshotSizeBytes() / (1024.0 * 1024.0) }
    val ocrMb = remember(tick) { LocalScheduleOcrEngine.installedTotalSizeMb(context) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Хранилище и данные", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = String.format(
                    java.util.Locale.US,
                    "Кэш дневника: %.2f МБ • Фото: %.1f МБ • Аватар: %.1f МБ • OCR: %.1f МБ",
                    snapMb, photosMb, avatarsMb, ocrMb,
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            statusText?.let {
                Text(it, fontSize = 12.sp, color = Palette.MarkFive, fontWeight = FontWeight.Medium)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        viewModel.clearDetailsMemoryCache()
                        statusText = "Временный кэш очищен"
                        tick++
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Очистить кэш", fontSize = 12.sp, maxLines = 1)
                }
                if (uiState.customSchedules.isNotEmpty() || photosMb >= 0.05) {
                    OutlinedButton(
                        onClick = { confirmClearPhotos = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Удалить фото", fontSize = 12.sp, color = Palette.MarkTwo, maxLines = 1)
                    }
                }
            }
            if (uiState.classmateNames.isNotEmpty()) {
                OutlinedButton(
                    onClick = { confirmResetNames = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Сбросить имена одноклассников (${uiState.classmateNames.size})",
                        fontSize = 12.sp,
                        color = Palette.MarkTwo,
                    )
                }
            }
            if (ocrMb >= 0.5) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            LocalScheduleOcrEngine.deleteAllModels(context)
                            statusText = "Локальные OCR-модели удалены"
                            tick++
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Удалить локальные OCR-модели", fontSize = 12.sp)
                }
            }
        }
    }

    if (confirmClearPhotos) {
        AlertDialog(
            onDismissRequest = { confirmClearPhotos = false },
            title = { Text("Удалить фото-расписания?", fontWeight = FontWeight.Bold) },
            text = { Text("Все сохранённые фотки и распознанные уроки будут удалены с телефона.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearPhotoSchedulesCache()
                        statusText = "Фото-расписания удалены"
                        confirmClearPhotos = false
                        tick++
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.MarkTwo),
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearPhotos = false }) { Text("Отмена") }
            },
        )
    }

    if (confirmResetNames) {
        AlertDialog(
            onDismissRequest = { confirmResetNames = false },
            title = { Text("Сбросить имена?", fontWeight = FontWeight.Bold) },
            text = { Text("Все вручную подписанные имена одноклассников будут очищены.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearClassmateNames()
                        statusText = "Имена сброшены"
                        confirmResetNames = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.MarkTwo),
                ) { Text("Сбросить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetNames = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
fun AboutSectionContent(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Hero App Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1C1D20)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        tint = Color(0xFFF1F2F4),
                        modifier = Modifier.size(56.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Моя Школа M3", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Версия ${BuildConfig.VERSION_NAME} • 12 регионов России",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Developers header
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Text(
                text = "Авторы",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AuthorCard(
                name = "mikkikss",
                role = "Автор и идея",
                icon = Icons.Rounded.Person,
                color = Palette.AccentBlue,
                modifier = Modifier.weight(1f),
                onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/mikkikss".toUri())) } },
            )
            AuthorCard(
                name = "Antigravity AI",
                role = "Код и дизайн",
                icon = Icons.Rounded.AutoAwesome,
                color = Color(0xFF8B5CF6),
                modifier = Modifier.weight(1f),
                onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, REPO_URL.toUri())) } },
            )
        }

        // Project links
        AboutLinkCard(Icons.Rounded.Code, Palette.AccentBlue, "Исходный код", "mikkikss/MySchool на GitHub") {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, REPO_URL.toUri())) }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val upd = uiState.availableUpdate
                val updState = uiState.updateInstallState
                Button(
                    onClick = {
                        when {
                            upd == null -> viewModel.checkForUpdates(manual = true)
                            updState.phase == UpdateDownloadPhase.READY -> viewModel.installReadyUpdate()
                            updState.phase == UpdateDownloadPhase.DOWNLOADING -> viewModel.openUpdateDialog()
                            else -> viewModel.openUpdateDialog()
                        }
                    },
                    enabled = !uiState.checkingUpdate,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (upd != null) Palette.MarkFive else Palette.AccentBlue,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (uiState.checkingUpdate) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Проверяем...", color = Color.White)
                    } else if (upd != null) {
                        val btnLabel = when (updState.phase) {
                            UpdateDownloadPhase.READY -> "Установить версию ${upd.versionName}"
                            UpdateDownloadPhase.DOWNLOADING -> "Скачивание ${upd.versionName}…"
                            else -> "Обновить до ${upd.versionName}"
                        }
                        Icon(Icons.Rounded.CloudDownload, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(btnLabel, color = Color.White, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.NewReleases, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Проверить обновления", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (upd != null) {
                    TextButton(
                        onClick = { viewModel.checkForUpdates(manual = true) },
                        enabled = !uiState.checkingUpdate,
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Проверить ещё раз", fontSize = 12.sp)
                    }
                }
                uiState.updateCheckMessage?.let { msg ->
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        color = if (upd != null) Palette.MarkFive else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        AboutLinkCard(Icons.Rounded.NewReleases, Palette.MarkFive, "Обновления и релизы", "Все версии на GitHub") {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, RELEASES_URL.toUri())) }
        }
        AboutLinkCard(Icons.Rounded.BugReport, Palette.HomeworkOrange, "Сообщить о проблеме", "Открыть Issue или идею на GitHub") {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, ISSUES_URL.toUri())) }
        }

        Text(
            text = "mikkikss × Antigravity AI",
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        )
    }
}

@Composable
private fun AuthorCard(
    name: String,
    role: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(color.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(role, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AboutLinkCard(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, modifier = Modifier.padding(end = 14.dp).size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ToggleSettingCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onChecked)
        }
    }
}
