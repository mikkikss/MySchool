package ru.mikkikss.myschool.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.net.toUri
import ru.mikkikss.myschool.BuildConfig
import ru.mikkikss.myschool.data.AppUpdateChecker
import ru.mikkikss.myschool.data.AppUpdateInfo
import ru.mikkikss.myschool.data.AppUpdateInstaller
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.UpdateDownloadPhase
import ru.mikkikss.myschool.ui.UpdateInstallState
import ru.mikkikss.myschool.ui.theme.Palette

@Composable
fun UpdateDialog(
    update: AppUpdateInfo,
    installState: UpdateInstallState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val notes = remember(update.releaseNotes) { AppUpdateChecker.cleanReleaseNotes(update.releaseNotes) }
    val sizeLabel = remember(update.apkSizeBytes) { AppUpdateInstaller.formatSizeMb(update.apkSizeBytes) }

    Dialog(onDismissRequest = { viewModel.dismissUpdateDialog() }) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Palette.MarkFive.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = when (installState.phase) {
                                UpdateDownloadPhase.READY -> Icons.Rounded.SystemUpdate
                                UpdateDownloadPhase.ERROR -> Icons.Rounded.ErrorOutline
                                UpdateDownloadPhase.NEEDS_PERMISSION -> Icons.Rounded.Security
                                else -> Icons.Rounded.NewReleases
                            },
                            contentDescription = null,
                            tint = when (installState.phase) {
                                UpdateDownloadPhase.ERROR -> Palette.MarkTwo
                                UpdateDownloadPhase.NEEDS_PERMISSION -> Palette.MarkThree
                                else -> Palette.MarkFive
                            },
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = when (installState.phase) {
                                UpdateDownloadPhase.READY -> "Обновление готово"
                                UpdateDownloadPhase.DOWNLOADING -> "Скачиваем обновление"
                                UpdateDownloadPhase.NEEDS_PERMISSION -> "Нужно разрешение"
                                else -> "Доступно обновление"
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        val meta = buildList {
                            add("${BuildConfig.VERSION_NAME} → ${update.versionName}")
                            if (sizeLabel.isNotBlank()) add(sizeLabel)
                        }.joinToString(" • ")
                        Text(
                            text = meta,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (notes.isNotBlank() && installState.phase != UpdateDownloadPhase.NEEDS_PERMISSION) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                        ) {
                            Text(
                                text = notes,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                            )
                        }
                    }
                }

                when (installState.phase) {
                    UpdateDownloadPhase.IDLE -> {
                        Button(
                            onClick = { viewModel.startUpdateDownload(triggerInstallOnFinish = true) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Palette.MarkFive),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Rounded.CloudDownload, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Скачать и установить", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = {
                                val url = update.htmlUrl
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                            }) {
                                Text("Открыть GitHub", fontSize = 13.sp)
                            }
                            TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                                Text("Позже", fontSize = 13.sp)
                            }
                        }
                    }

                    UpdateDownloadPhase.DOWNLOADING -> {
                        val total = installState.totalBytes
                        val dl = installState.downloadedBytes
                        val fraction = if (total > 0L) (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (fraction >= 0f) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = Palette.MarkFive,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                val pct = (fraction * 100).toInt()
                                Text(
                                    text = "${AppUpdateInstaller.formatSizeMb(dl)} / ${AppUpdateInstaller.formatSizeMb(total)} ($pct%)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = Palette.MarkFive,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                Text(
                                    text = "Скачано: ${AppUpdateInstaller.formatSizeMb(dl)}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.cancelUpdateDownload() },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Отмена")
                            }
                            Button(
                                onClick = { viewModel.dismissUpdateDialog() },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Свернуть")
                            }
                        }
                    }

                    UpdateDownloadPhase.READY -> {
                        Button(
                            onClick = { viewModel.installReadyUpdate() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Palette.MarkFive),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Установить сейчас", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                                Text("Позже", fontSize = 13.sp)
                            }
                        }
                    }

                    UpdateDownloadPhase.NEEDS_PERMISSION -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Palette.MarkThree.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Разреши установку из «Моей Школы» в настройках Android. Как только вернёшься в приложение — установка запустится сама.",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        Button(
                            onClick = { viewModel.openInstallPermissionSettings() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Palette.AccentBlue),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Открыть настройки", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                                Text("Отмена", fontSize = 13.sp)
                            }
                        }
                    }

                    UpdateDownloadPhase.ERROR -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Palette.MarkTwo.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = installState.errorMessage ?: "Не удалось скачать обновление",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = Palette.MarkTwo,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        Button(
                            onClick = { viewModel.startUpdateDownload(triggerInstallOnFinish = true) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Palette.AccentBlue),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Повторить", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(onClick = {
                                val target = update.apkDownloadUrl ?: update.htmlUrl
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, target.toUri())) }
                            }) {
                                Text("В браузере", fontSize = 13.sp)
                            }
                            TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                                Text("Закрыть", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
