package ru.mikkikss.myschool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.MarkDetails
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.theme.Palette

@Composable
fun MarkTile(
    value: String,
    weight: Int = 1,
    size: Dp = 44.dp,
    onClick: (() -> Unit)? = null,
) {
    val color = Palette.gradeColor(value)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape((size.value * 0.29f).coerceIn(8f, 15f).dp))
            .background(color.copy(alpha = 0.16f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = value,
            fontSize = (size.value * 0.40f).coerceIn(12f, 22f).sp,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        if (weight > 1) {
            Text(
                text = weight.toString(),
                fontSize = (size.value * 0.23f).coerceIn(8f, 12f).sp,
                fontWeight = FontWeight.Bold,
                color = color.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 2.dp),
            )
        }
    }
}

@Composable
fun MarkDetailSheetContent(
    markId: Long,
    subjectName: String,
    fallbackValue: String,
    fallbackWeight: Int,
    fallbackForm: String?,
    fallbackComment: String?,
    fallbackDate: String?,
    viewModel: MainViewModel,
) {
    var details by remember(markId) { mutableStateOf<MarkDetails?>(null) }
    var loading by remember(markId) { mutableStateOf(markId > 0L) }

    LaunchedEffect(markId) {
        if (markId > 0L) {
            loading = true
            details = viewModel.getMarkDetails(markId).getOrNull()
            loading = false
        }
    }

    val value = details?.value?.takeIf { it.isNotBlank() } ?: fallbackValue
    val weight = details?.weight ?: fallbackWeight
    val form = details?.controlFormName?.takeIf { it.isNotBlank() } ?: fallbackForm
    val comment = details?.comment?.takeIf { it.isNotBlank() } ?: fallbackComment
    val dateStr = details?.date?.takeIf { it.isNotBlank() } ?: fallbackDate
    val parsedDate = DateUtils.parseIsoDate(dateStr)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MarkTile(value = value, weight = weight, size = 54.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = subjectName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!form.isNullOrBlank()) {
                    Text(
                        text = form,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailRow("Вес оценки", "×$weight")
                if (parsedDate != null) {
                    DetailRow("Дата", "${DateUtils.humanDay(parsedDate)} (${DateUtils.weekday(parsedDate)})")
                }
                val teacherName = details?.teacher?.fullName
                if (!teacherName.isNullOrBlank()) {
                    DetailRow("Учитель", teacherName)
                }
                if (!details?.topicName.isNullOrBlank()) {
                    DetailRow("Тема", details!!.topicName!!)
                }
                if (!comment.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Комментарий учителя",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = comment,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
