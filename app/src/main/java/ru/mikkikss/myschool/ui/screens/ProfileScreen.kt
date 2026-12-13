package ru.mikkikss.myschool.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.theme.Palette

private enum class ProfileSheet { PERSONAL, SCHOOL, CLASS_REPS, SWITCH_CHILD, ABOUT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val child = uiState.activeChild ?: return
    val avatarUrl = uiState.snapshot?.avatars?.firstOrNull()?.url
    val bgColor = MaterialTheme.colorScheme.background
    val cardColor = MaterialTheme.colorScheme.surfaceContainer
    var openedSheet by remember { mutableStateOf<ProfileSheet?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Overlapping Circular Avatar Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 46.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cardColor),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 56.dp, bottom = 20.dp, start = 16.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = child.displayName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    val roleSub = buildString {
                        append("Ученик")
                        if (child.className.isNotBlank()) append(" • ${child.className}")
                        uiState.session?.region?.shortTitle?.let { append(" • $it") }
                    }
                    Text(
                        text = roleSub,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Flanking quick buttons (Settings + Profile switcher)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp, start = 52.dp, end = 52.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(cardColor)
                        .border(3.dp, bgColor, CircleShape)
                        .clickable { viewModel.setSettingsVisible(true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Настройки", tint = Palette.AccentBlueSoft, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(cardColor)
                        .border(3.dp, bgColor, CircleShape)
                        .clickable { openedSheet = ProfileSheet.SWITCH_CHILD },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = "Профиль", tint = Palette.AccentBlueSoft, modifier = Modifier.size(20.dp))
                }
            }

            // Central overlapping avatar circle
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(Palette.AvatarBlue)
                    .border(4.dp, bgColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = child.initials,
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Menu Group 1
        ProfileGroupCard {
            ProfileMenuRow("Личные данные", Icons.Rounded.Person, Color(0xFF4F8BFF)) {
                openedSheet = ProfileSheet.PERSONAL
            }
            ProfileMenuRow("Класс и представители", Icons.Rounded.Group, Color(0xFF28B8A5)) {
                openedSheet = ProfileSheet.CLASS_REPS
            }
            ProfileMenuRow("Школа и учителя", Icons.Rounded.School, Color(0xFF8B7CFF)) {
                openedSheet = ProfileSheet.SCHOOL
            }
        }

        // Menu Group 2
        ProfileGroupCard {
            ProfileMenuRow("Настройки", Icons.Rounded.Settings, Palette.AccentBlueSoft) {
                viewModel.setSettingsVisible(true)
            }
            ProfileMenuRow("О приложении", Icons.Rounded.Info, Color(0xFF4DA3FF)) {
                openedSheet = ProfileSheet.ABOUT
            }
        }
    }

    openedSheet?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { openedSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            when (sheet) {
                ProfileSheet.PERSONAL -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Личные данные", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        InfoCard {
                            InfoLine("ФИО", child.fullName)
                            if (child.birthDate.isNotBlank()) InfoLine("Дата рождения", child.birthDate)
                            if (child.className.isNotBlank()) InfoLine("Класс", child.className)
                            if (!child.phone.isNullOrBlank()) InfoLine("Телефон", child.phone)
                            if (!child.email.isNullOrBlank()) InfoLine("Email", child.email)
                            if (!child.snils.isNullOrBlank()) InfoLine("СНИЛС", child.snils)
                            uiState.session?.region?.let { InfoLine("Регион", "${it.title} (${it.code})") }
                        }
                    }
                }
                ProfileSheet.CLASS_REPS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Класс ${child.className}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        val ct = uiState.snapshot?.schoolDetails?.classroomTeachers.orEmpty()
                        if (ct.isNotEmpty()) {
                            InfoCard {
                                Text("Классный руководитель", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                ct.forEach { Text(it.fullName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                        if (child.representatives.isNotEmpty()) {
                            InfoCard {
                                Text("Представители", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                child.representatives.forEach { rep ->
                                    Text(rep.fullName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    if (!rep.phone.isNullOrBlank()) {
                                        Text(rep.phone, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                ProfileSheet.SCHOOL -> {
                    val school = uiState.snapshot?.schoolDetails
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(school?.name?.ifBlank { child.school?.name } ?: "Школа", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        InfoCard {
                            school?.address?.address?.takeIf { it.isNotBlank() }?.let { InfoLine("Адрес", it) }
                            school?.phone?.takeIf { it.isNotBlank() }?.let { InfoLine("Телефон", it) }
                            school?.principal?.fullName?.takeIf { it.isNotBlank() }?.let { InfoLine("Директор", it) }
                        }
                        val teachers = school?.teachers.orEmpty()
                        if (teachers.isNotEmpty()) {
                            Text("Учителя", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            InfoCard {
                                teachers.forEachIndexed { i, t ->
                                    Column {
                                        Text(t.fullName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        val subjs = t.subjectNames.orEmpty().joinToString(", ")
                                        if (subjs.isNotBlank()) {
                                            Text(subjs, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (i != teachers.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                    }
                                }
                            }
                        }
                    }
                }
                ProfileSheet.SWITCH_CHILD -> {
                    val children = uiState.snapshot?.profile?.children.orEmpty()
                    val activeIdx = uiState.session?.childIndex ?: 0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Профиль ученика", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        children.forEachIndexed { idx, c ->
                            Card(
                                onClick = {
                                    viewModel.switchChild(idx)
                                    openedSheet = null
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(c.displayName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                        Text(c.className.ifBlank { "Ученик" }, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (idx == activeIdx) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = Palette.AccentBlue)
                                    }
                                }
                            }
                        }
                    }
                }
                ProfileSheet.ABOUT -> {
                    AboutSectionContent()
                }
            }
        }
    }
}

@Composable
private fun ProfileGroupCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            content()
        }
    }
}

@Composable
private fun ProfileMenuRow(
    title: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        )
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
