package me.rerere.zeroagent.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.repository.ScheduledJobRunRepository
import org.koin.compose.koinInject

@Composable
internal fun AutomationActivityChart(agentId: String? = null) {
    val repository: ScheduledJobRunRepository = koinInject()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val firstDay = today.minusDays(6)
    val runs = remember(repository, agentId, today, zone) {
        repository.observeStartTimes(
            agentId,
            firstDay.atStartOfDay(zone).toInstant().toEpochMilli(),
            today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
    }
    val starts by runs.collectAsStateWithLifecycle(emptyList())
    val counts = remember(starts, firstDay, zone) {
        val byDate = starts.groupingBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.eachCount()
        List(7) { index -> byDate[firstDay.plusDays(index.toLong())] ?: 0 }
    }
    val colors = MaterialTheme.colorScheme
    val description = remember(firstDay, counts) {
        counts.mapIndexed { index, count -> "${firstDay.plusDays(index.toLong())}: $count" }.joinToString()
    }
    ZeroHairlineCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.zero_automation_activity_week), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.zero_automation_activity_attempts, counts.sum()), color = colors.onSurfaceVariant)
            Spacer(Modifier.fillMaxWidth().height(58.dp).semantics { contentDescription = description }.drawWithCache {
                val cell = size.width / counts.size
                val width = cell * 0.46f
                val largest = (counts.maxOrNull() ?: 0).coerceAtLeast(1).toFloat()
                val radius = CornerRadius(3.dp.toPx())
                onDrawBehind {
                    counts.forEachIndexed { index, count ->
                        val height = if (count == 0) 3.dp.toPx() else (size.height * count / largest).coerceAtLeast(5.dp.toPx())
                        drawRoundRect(
                            color = if (count == 0) colors.outlineVariant else colors.primary,
                            topLeft = Offset(cell * index + (cell - width) / 2f, size.height - height),
                            size = Size(width, height),
                            cornerRadius = radius,
                        )
                    }
                }
            })
            val format = remember { DateTimeFormatter.ofPattern("M/d") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(firstDay.format(format), style = MaterialTheme.typography.labelSmall)
                Text(today.format(format), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
