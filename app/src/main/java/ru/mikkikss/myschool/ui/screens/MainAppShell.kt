package ru.mikkikss.myschool.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HourglassFull
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.FestiveSeason
import ru.mikkikss.myschool.ui.MainTab
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.UpdateDownloadPhase
import ru.mikkikss.myschool.ui.components.FestiveGarlandStrip
import ru.mikkikss.myschool.ui.components.FestiveGreetingCard
import ru.mikkikss.myschool.ui.components.FestiveTabIcon
import ru.mikkikss.myschool.ui.components.FireworksOverlay
import ru.mikkikss.myschool.ui.components.WinterAtmosphereLayer
import ru.mikkikss.myschool.ui.theme.Palette

@Composable
fun MainAppShell(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    if (uiState.isInitialLoading && uiState.snapshot == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CircularProgressIndicator()
                Text("Загружаем дневник...", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    if (uiState.snapshot == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Не удалось загрузить данные", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (!uiState.syncError.isNullOrBlank()) {
                    Text(uiState.syncError, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { viewModel.refreshData(isBackground = false) }) {
                    Text("Повторить")
                }
            }
        }
        return
    }

    val isFestive = FestiveSeason.isFestiveActive(uiState.settings.festiveThemeMode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (isFestive) {
            WinterAtmosphereLayer(
                snowEnabled = uiState.settings.festiveSnowEnabled,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Scaffold(
            topBar = {
                if (uiState.activeTab != MainTab.PROFILE) {
                    Column(Modifier.statusBarsPadding()) {
                        if (isFestive) FestiveGarlandStrip()
                        StudentCompactTopBar(uiState = uiState, isFestive = isFestive, viewModel = viewModel)
                    }
                } else {
                    Column(Modifier.statusBarsPadding()) {
                        if (isFestive) FestiveGarlandStrip()
                    }
                }
            },
            bottomBar = {
                MySchoolBottomBar(
                    activeTab = uiState.activeTab,
                    hasUpdate = uiState.availableUpdate != null,
                    isFestive = isFestive,
                    onSelect = viewModel::selectTab,
                )
            },
            containerColor = if (isFestive) Color.Transparent else MaterialTheme.colorScheme.background,
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
            ) {
                if (!uiState.syncError.isNullOrBlank()) {
                    val syncTime = DateUtils.formatSyncTime(uiState.snapshot.syncedAtMs)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.refreshData(isBackground = true) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (syncTime.isNotBlank()) "Офлайн-режим • кэш от $syncTime" else "Офлайн-режим",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "Повторить",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Palette.AccentBlueSoft,
                            )
                        }
                    }
                }

                val availUpd = uiState.availableUpdate
                val updState = uiState.updateInstallState
                if (availUpd != null && !uiState.showUpdateDialog &&
                    (updState.phase == UpdateDownloadPhase.READY || updState.phase == UpdateDownloadPhase.DOWNLOADING)
                ) {
                    val isReady = updState.phase == UpdateDownloadPhase.READY
                    val pct = if (updState.totalBytes > 0L) {
                        ((updState.downloadedBytes * 100L) / updState.totalBytes).toInt().coerceIn(0, 100)
                    } else -1
                    Surface(
                        color = Palette.MarkFive.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (isReady) viewModel.installReadyUpdate() else viewModel.openUpdateDialog()
                            },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isReady) {
                                    "Обновление v${availUpd.versionName} готово"
                                } else if (pct >= 0) {
                                    "Скачивается обновление v${availUpd.versionName} • $pct%"
                                } else {
                                    "Скачивается обновление v${availUpd.versionName}…"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Palette.MarkFive,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (isReady) "Установить" else "Открыть",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Palette.MarkFive,
                            )
                        }
                    }
                }

                if (isFestive && uiState.activeTab == MainTab.SCHEDULE && !uiState.dismissedNewYearBanner) {
                    val (title, subtitle) = FestiveSeason.greetingCopy()
                    FestiveGreetingCard(
                        title = title,
                        subtitle = subtitle,
                        onFireworks = { viewModel.triggerFireworks() },
                        onDismiss = { viewModel.dismissNewYearBanner() },
                    )
                }

                AnimatedContent(
                    targetState = uiState.activeTab,
                    transitionSpec = {
                        (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.985f)) togetherWith
                            fadeOut(tween(140))
                    },
                    label = "main_tab",
                    modifier = Modifier.weight(1f),
                ) { tab ->
                    when (tab) {
                        MainTab.SCHEDULE -> ScheduleScreen(uiState, viewModel)
                        MainTab.MARKS -> MarksScreen(uiState, viewModel)
                        MainTab.HOMEWORKS -> HomeworksScreen(uiState, viewModel)
                        MainTab.SCHOOL -> SchoolScreen(uiState, viewModel)
                        MainTab.PROFILE -> ProfileScreen(uiState, viewModel)
                    }
                }
            }
        }

        FireworksOverlay(
            triggerKey = uiState.fireworksTrigger,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun StudentCompactTopBar(
    uiState: MainUiState,
    isFestive: Boolean,
    viewModel: MainViewModel,
) {
    val child = uiState.activeChild ?: return
    val avatarModel = uiState.activeAvatarModel

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable { viewModel.selectTab(MainTab.PROFILE) },
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Palette.AvatarBlue)
                    .then(
                        if (isFestive) Modifier.border(1.5.dp, Palette.Gold.copy(alpha = 0.65f), CircleShape)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarModel != null) {
                    AsyncImage(
                        model = avatarModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(child.initials, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = child.displayName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = buildString {
                    append("Ученик")
                    if (child.className.isNotBlank()) append(" • ${child.className}")
                }
                Text(
                    text = sub,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        IconButton(onClick = { viewModel.refreshData(isBackground = true) }) {
            if (uiState.isSyncing) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun tabIcons(tab: MainTab): Pair<ImageVector, ImageVector> = when (tab) {
    MainTab.SCHEDULE -> Icons.Rounded.HourglassFull to Icons.Outlined.HourglassEmpty
    MainTab.MARKS -> Icons.Rounded.Star to Icons.Outlined.StarBorder
    MainTab.HOMEWORKS -> Icons.Rounded.CheckCircle to Icons.Outlined.CheckCircle
    MainTab.SCHOOL -> Icons.Rounded.GridView to Icons.Outlined.GridView
    MainTab.PROFILE -> Icons.Rounded.Person to Icons.Outlined.Person
}

@Composable
private fun MySchoolBottomBar(
    activeTab: MainTab,
    hasUpdate: Boolean,
    isFestive: Boolean,
    onSelect: (MainTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val (filledIcon, outlinedIcon) = tabIcons(tab)
                val tint = when {
                    selected && isFestive -> Color(0xFFF5B731)
                    selected -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box {
                        if (isFestive) {
                            FestiveTabIcon(
                                tab = tab,
                                selected = selected,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Icon(
                                imageVector = if (selected) filledIcon else outlinedIcon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        if (hasUpdate && tab == MainTab.PROFILE) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Palette.MarkFive),
                            )
                        }
                    }
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
