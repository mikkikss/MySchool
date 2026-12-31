package ru.mikkikss.myschool.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import ru.mikkikss.myschool.data.FestiveSeason
import ru.mikkikss.myschool.data.TeacherInfo
import ru.mikkikss.myschool.ui.MainUiState
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.components.RankingMemberRow
import ru.mikkikss.myschool.ui.theme.Palette

private enum class ProfileSheet { AVATAR, PERSONAL, REPRESENTATIVES, CLASS, GROUPS, TEACHERS, SCHOOL, SWITCH_CHILD, ABOUT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val child = uiState.activeChild ?: return
    val avatarModel = uiState.activeAvatarModel
    val isFestive = FestiveSeason.isFestiveActive(uiState.settings.festiveThemeMode)
    val bgColor = MaterialTheme.colorScheme.background
    val cardColor = MaterialTheme.colorScheme.surfaceContainer
    var openedSheet by remember { mutableStateOf<ProfileSheet?>(null) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            viewModel.updateUserAvatar(uri)
        }
    }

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

            // Central overlapping avatar circle (clickable to change avatar)
            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(Palette.AvatarBlue)
                        .border(4.dp, bgColor, CircleShape)
                        .then(
                            if (isFestive) Modifier.border(
                                2.dp,
                                Palette.Gold.copy(alpha = 0.7f),
                                CircleShape,
                            ) else Modifier
                        )
                        .clickable {
                            viewModel.clearAvatarStatus()
                            openedSheet = ProfileSheet.AVATAR
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = "Аватарка профиля",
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
                    if (uiState.avatarUpdating) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = Color.White,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Palette.AccentBlue)
                        .border(2.5.dp, bgColor, CircleShape)
                        .clickable {
                            viewModel.clearAvatarStatus()
                            openedSheet = ProfileSheet.AVATAR
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PhotoCamera,
                        contentDescription = "Сменить аватарку",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        // Group 1: Personal, Avatar & Representatives
        ProfileGroupCard {
            ProfileMenuRow("Сменить аватарку", null, Icons.Rounded.PhotoCamera, Palette.AccentBlue) {
                viewModel.clearAvatarStatus()
                openedSheet = ProfileSheet.AVATAR
            }
            ProfileMenuRow("Личные данные", null, Icons.Rounded.Person, Color(0xFF4F8BFF)) {
                openedSheet = ProfileSheet.PERSONAL
            }
            ProfileMenuRow(
                title = "Представители",
                badge = child.representatives.size.takeIf { it > 0 }?.toString(),
                icon = Icons.Rounded.FamilyRestroom,
                tint = Color(0xFFE05A7A),
            ) {
                openedSheet = ProfileSheet.REPRESENTATIVES
            }
        }

        // Group 2: Class, Groups/Sections, Teachers & School (clearly separated!)
        val classCount = uiState.snapshot?.classRanking?.size?.takeIf { it > 0 }
        val groupsCount = (child.groups.count { !it.isFake } + child.sections.count { !it.isFake }).takeIf { it > 0 }
        val teachersCount = uiState.snapshot?.schoolDetails?.teachers?.size?.takeIf { it > 0 }
        ProfileGroupCard {
            ProfileMenuRow(
                title = if (child.className.isNotBlank()) "Класс ${child.className}" else "Класс",
                badge = classCount?.let { "$it уч." },
                icon = Icons.Rounded.Group,
                tint = Color(0xFF28B8A5),
            ) {
                openedSheet = ProfileSheet.CLASS
            }
            if (groupsCount != null) {
                ProfileMenuRow(
                    title = "Группы и секции",
                    badge = groupsCount.toString(),
                    icon = Icons.Rounded.Groups,
                    tint = Color(0xFF42C78E),
                ) {
                    openedSheet = ProfileSheet.GROUPS
                }
            }
            ProfileMenuRow(
                title = "Учителя",
                badge = teachersCount?.toString(),
                icon = Icons.Rounded.SupervisorAccount,
                tint = Color(0xFFF5A623),
            ) {
                openedSheet = ProfileSheet.TEACHERS
            }
            ProfileMenuRow("Школа", null, Icons.Rounded.School, Color(0xFF8B7CFF)) {
                openedSheet = ProfileSheet.SCHOOL
            }
        }

        // Group 3: App settings & About
        ProfileGroupCard {
            ProfileMenuRow("Настройки", null, Icons.Rounded.Settings, Palette.AccentBlueSoft) {
                viewModel.setSettingsVisible(true)
            }
            val updateBadge = uiState.availableUpdate?.let { "v${it.versionName}" }
            ProfileMenuRow("О приложении", updateBadge, Icons.Rounded.Info, Color(0xFF4DA3FF)) {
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
                ProfileSheet.AVATAR -> AvatarEditorSheet(
                    uiState = uiState,
                    onPickPhoto = { avatarPicker.launch("image/*") },
                    onRemovePhoto = { viewModel.removeUserAvatar() },
                )
                ProfileSheet.PERSONAL -> PersonalDataSheet(uiState)
                ProfileSheet.REPRESENTATIVES -> RepresentativesSheet(uiState)
                ProfileSheet.CLASS -> ClassSheet(uiState, viewModel)
                ProfileSheet.GROUPS -> GroupsAndSectionsSheet(uiState)
                ProfileSheet.TEACHERS -> TeachersSheet(uiState)
                ProfileSheet.SCHOOL -> SchoolInfoSheet(uiState)
                ProfileSheet.SWITCH_CHILD -> SwitchChildSheet(uiState, viewModel) { openedSheet = null }
                ProfileSheet.ABOUT -> AboutSectionContent(uiState, viewModel)
            }
        }
    }
}

@Composable
private fun AvatarEditorSheet(
    uiState: MainUiState,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
) {
    val child = uiState.activeChild ?: return
    val avatarModel = uiState.activeAvatarModel

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Фото профиля",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
        )

        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .background(Palette.AvatarBlue)
                .clickable(enabled = !uiState.avatarUpdating) { onPickPhoto() },
            contentAlignment = Alignment.Center,
        ) {
            if (avatarModel != null) {
                AsyncImage(
                    model = avatarModel,
                    contentDescription = "Текущая аватарка",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = child.initials,
                    color = Color.White,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (uiState.avatarUpdating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp,
                        color = Color.White,
                    )
                }
            }
        }

        uiState.avatarStatusMessage?.let { status ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Palette.MarkFive.copy(alpha = 0.14f),
            ) {
                Text(
                    text = status,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Palette.MarkFive,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Button(
            onClick = onPickPhoto,
            enabled = !uiState.avatarUpdating,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.AccentBlue),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Icon(Icons.Rounded.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (uiState.avatarUpdating) "Загружаем…" else "Выбрать фото из галереи",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }

        if (avatarModel != null) {
            OutlinedButton(
                onClick = onRemovePhoto,
                enabled = !uiState.avatarUpdating,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = Palette.MarkTwo, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Удалить аватарку",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Palette.MarkTwo,
                )
            }
        }
    }
}

@Composable
private fun PersonalDataSheet(uiState: MainUiState) {
    val context = LocalContext.current
    val child = uiState.activeChild ?: return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Личные данные", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        InfoCard {
            InfoLine("ФИО", child.fullName, onClick = { copyToClipboard(context, "ФИО", child.fullName) })
            if (child.birthDate.isNotBlank()) InfoLine("Дата рождения", child.birthDate)
            if (child.className.isNotBlank()) InfoLine("Класс", child.className)
            if (!child.enrollmentDate.isNullOrBlank()) InfoLine("Дата зачисления", child.enrollmentDate)
            if (child.contractId != null && child.contractId > 0L) {
                InfoLine("№ договора / лицевого счёта", child.contractId.toString(), onClick = {
                    copyToClipboard(context, "№ договора", child.contractId.toString())
                })
            }
            if (!child.phone.isNullOrBlank()) {
                InfoLine("Телефон", child.phone, accent = true, onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:${child.phone}".toUri())) }
                })
            }
            if (!child.email.isNullOrBlank()) {
                InfoLine("Email", child.email, accent = true, onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, "mailto:${child.email}".toUri())) }
                })
            }
            if (!child.snils.isNullOrBlank()) {
                InfoLine("СНИЛС", child.snils, onClick = { copyToClipboard(context, "СНИЛС", child.snils) })
            }
            uiState.session?.region?.let { InfoLine("Регион", "${it.title} (${it.code})") }
        }
        Text(
            text = "Нажми на поле, чтобы скопировать или открыть контакт",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun RepresentativesSheet(uiState: MainUiState) {
    val context = LocalContext.current
    val reps = uiState.activeChild?.representatives.orEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Представители", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (reps.isEmpty()) {
            InfoCard {
                Text("Нет данных о представителях", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            reps.forEach { rep ->
                InfoCard {
                    Text(rep.fullName, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (!rep.phone.isNullOrBlank()) {
                        InfoLine("Телефон", rep.phone, accent = true, onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:${rep.phone}".toUri())) }
                        })
                    }
                    if (!rep.email.isNullOrBlank()) {
                        InfoLine("Email", rep.email, accent = true, onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, "mailto:${rep.email}".toUri())) }
                        })
                    }
                    if (!rep.snils.isNullOrBlank()) {
                        InfoLine("СНИЛС", rep.snils, onClick = { copyToClipboard(context, "СНИЛС", rep.snils) })
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupsAndSectionsSheet(uiState: MainUiState) {
    val child = uiState.activeChild ?: return
    val groups = child.groups.filter { !it.isFake && it.name.isNotBlank() }
    val sections = child.sections.filter { !it.isFake && it.name.isNotBlank() }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 620.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Группы и секции", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        if (sections.isNotEmpty()) {
            item {
                Text("КРУЖКИ И СЕКЦИИ (${sections.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(sections, key = { "sec_${it.id}_${it.name}" }) { s ->
                InfoCard {
                    Text(s.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (groups.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text("УЧЕБНЫЕ ГРУППЫ (${groups.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(groups, key = { "grp_${it.id}_${it.name}" }) { g ->
                InfoCard {
                    Text(g.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun ClassSheet(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val child = uiState.activeChild ?: return
    val school = uiState.snapshot?.schoolDetails
    val classTeachers = school?.classroomTeachers.orEmpty().filter { it.fullName.isNotBlank() }
    val rankingMembers = remember(uiState.snapshot?.classRanking) {
        uiState.snapshot?.classRanking.orEmpty().sortedBy { it.rank.rankPlace }
    }
    val serverClassmates = remember(uiState.snapshot?.classmates) {
        uiState.snapshot?.classmates.orEmpty().filter { !it.user?.shortName.isNullOrBlank() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = if (child.className.isNotBlank()) "Класс ${child.className}" else "Мой класс",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                )
                val sub = buildString {
                    val schoolName = school?.name?.takeIf { it.isNotBlank() } ?: child.school?.shortName
                    if (!schoolName.isNullOrBlank()) append(schoolName)
                    if (rankingMembers.isNotEmpty()) {
                        if (isNotEmpty()) append(" • ")
                        append("${rankingMembers.size} учеников")
                    }
                }
                if (sub.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (classTeachers.isNotEmpty()) {
            item {
                InfoCard {
                    Text("Классный руководитель", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    classTeachers.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Palette.AccentBlue.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(t.initials, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Palette.AccentBlueSoft)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(t.fullName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (rankingMembers.isNotEmpty()) {
            item {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "СОСТАВ КЛАССА (${rankingMembers.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            items(rankingMembers, key = { it.personId }) { m ->
                RankingMemberRow(member = m, viewModel = viewModel, uiState = uiState)
            }
        } else if (serverClassmates.isNotEmpty()) {
            item {
                Text(
                    text = "ОДНОКЛАССНИКИ (${serverClassmates.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            items(serverClassmates) { c ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Text(
                        text = c.user?.shortName.orEmpty(),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        } else {
            item {
                InfoCard {
                    Text(
                        text = "Список одноклассников появится после обновления рейтинга класса",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TeachersSheet(uiState: MainUiState) {
    val school = uiState.snapshot?.schoolDetails
    val classTeachers = school?.classroomTeachers.orEmpty().filter { it.fullName.isNotBlank() }
    val allTeachers = remember(school) {
        school?.teachers.orEmpty()
            .filter { it.fullName.isNotBlank() }
            .sortedBy { it.fullName }
    }
    var query by remember { mutableStateOf("") }
    val filtered = remember(allTeachers, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allTeachers
        else allTeachers.filter { t ->
            t.fullName.lowercase().contains(q) ||
                t.subjectNames.orEmpty().any { it.lowercase().contains(q) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("Учителя", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                if (allTeachers.isNotEmpty()) {
                    Text(
                        text = "Всего преподавателей: ${allTeachers.size}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (classTeachers.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Palette.AccentBlue.copy(alpha = 0.14f)),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(7.dp), color = Palette.AccentBlue) {
                            Text(
                                text = "Классный руководитель",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        classTeachers.forEach { t ->
                            Text(t.fullName, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (allTeachers.size > 5) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Поиск учителя или предмета...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                InfoCard {
                    Text(
                        text = if (allTeachers.isEmpty()) "Сервер не вернул список учителей — попробуй нажать обновить (↻) вверху экрана"
                        else "По запросу «$query» никого не найдено",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(filtered, key = { "${it.fullName}_${it.subjectNames?.joinToString()}" }) { teacher ->
                TeacherCard(teacher)
            }
        }
    }
}

@Composable
private fun TeacherCard(teacher: TeacherInfo) {
    val subjects = teacher.subjectNames.orEmpty().filter { it.isNotBlank() }.distinct()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF5A623).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = teacher.initials,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF5A623),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = teacher.fullName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (subjects.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subjects.joinToString(" • "),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SchoolInfoSheet(uiState: MainUiState) {
    val context = LocalContext.current
    val child = uiState.activeChild
    val school = uiState.snapshot?.schoolDetails

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = school?.name?.takeIf { it.isNotBlank() } ?: child?.school?.name ?: "Школа",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
        )
        InfoCard {
            (school?.principal?.takeIf { it.isNotBlank() } ?: child?.school?.principal?.takeIf { it.isNotBlank() })?.let { InfoLine("Директор", it) }
            school?.address?.address?.takeIf { it.isNotBlank() }?.let { addr ->
                InfoLine("Адрес", addr, onClick = { copyToClipboard(context, "Адрес", addr) })
            }
            (school?.address?.district?.takeIf { it.isNotBlank() } ?: child?.school?.county?.takeIf { it.isNotBlank() })?.let { InfoLine("Район / округ", it) }
            (school?.phone?.takeIf { it.isNotBlank() } ?: child?.school?.phone?.takeIf { it.isNotBlank() })?.let { phone ->
                InfoLine("Телефон", phone, accent = true, onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$phone".toUri())) }
                })
            }
            school?.email?.takeIf { it.isNotBlank() }?.let { mail ->
                InfoLine("Email", mail, accent = true, onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, "mailto:$mail".toUri())) }
                })
            }
            school?.websiteLink?.takeIf { it.isNotBlank() }?.let { site ->
                InfoLine("Сайт", site, accent = true, onClick = {
                    val url = if (site.startsWith("http")) site else "https://$site"
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                })
            }
        }
    }
}

@Composable
private fun SwitchChildSheet(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onDone: () -> Unit,
) {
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
                    onDone()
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
    badge: String?,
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
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!badge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = badge,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            )
        }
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
private fun InfoLine(
    label: String,
    value: String,
    accent: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = if (onClick != null) {
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 2.dp)
        } else Modifier.fillMaxWidth(),
    ) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (accent) Palette.AccentBlueSoft else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "Скопировано: $label", Toast.LENGTH_SHORT).show()
}
