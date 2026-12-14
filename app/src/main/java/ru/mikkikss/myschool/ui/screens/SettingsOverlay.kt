package ru.mikkikss.myschool.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import ru.mikkikss.myschool.BuildConfig
import ru.mikkikss.myschool.R
import ru.mikkikss.myschool.data.ThemeMode
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.theme.Palette

private const val REPO_URL = "https://github.com/mikkikss/MySchool"
private const val RELEASES_URL = "$REPO_URL/releases"
private const val ISSUES_URL = "$REPO_URL/issues"

private enum class SettingsPage(val title: String) {
    ROOT("Настройки"),
    GENERAL("Общие"),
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
    var page by remember { mutableStateOf(SettingsPage.ROOT) }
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
                            SettingsCategoryCard(Icons.Rounded.Settings, "Общие", "Расписание, перемены, порог округления") {
                                page = SettingsPage.GENERAL
                            }
                            SettingsCategoryCard(Icons.Rounded.Notifications, "Уведомления", "Фоновая проверка новых оценок") {
                                page = SettingsPage.NOTIFICATIONS
                            }
                            SettingsCategoryCard(Icons.Rounded.Brush, "Внешний вид", "Тёмная тема, AMOLED и Material You") {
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
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                var keyDraft by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("ИИ для фото-расписания", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Бесплатный ключ Gemini (AIza...), OpenRouter (sk-or-...) или Groq (gsk_...) для автоматического чтения фото таблиц расписания",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = keyDraft,
                                        onValueChange = {
                                            keyDraft = it
                                            viewModel.updateSettings { s -> s.copy(aiApiKey = it.trim()) }
                                        },
                                        singleLine = true,
                                        label = { Text("API-ключ") },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedButton(onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, "https://aistudio.google.com/apikey".toUri()))
                                        }
                                    }) {
                                        Text("Получить бесплатный ключ Google AI Studio", fontSize = 12.sp)
                                    }
                                }
                            }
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
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Размер карточек предметов", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${(settings.subjectCardScale * 100).toInt()}%",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Palette.AccentBlueSoft,
                                        )
                                    }
                                    Slider(
                                        value = settings.subjectCardScale.coerceIn(0.75f, 1.20f),
                                        onValueChange = { v ->
                                            val snapped = (v * 20).toInt() / 20f
                                            viewModel.updateSettings { it.copy(subjectCardScale = snapped) }
                                        },
                                        valueRange = 0.75f..1.20f,
                                    )
                                }
                            }
                        }

                        SettingsPage.ABOUT -> {
                            AboutSectionContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutSectionContent() {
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
        AboutLinkCard(Icons.Rounded.NewReleases, Palette.MarkFive, "Обновления и релизы", "Скачать свежий APK") {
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
            Column {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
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
