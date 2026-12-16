package com.omarchy.launcher.ui.clock

import android.app.AlarmManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.theme.LocalOmarchyColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale

/**
 * Omarchy Quattro-inspired Interactive Clock & Calendar Popup.
 * Mirrors `/usr/share/omarchy/shell/plugins/panels/clock/Panel.qml`:
 * - Live ticking HH:mm:ss clock + ISO week number + Year Progress bar
 * - Interactive monthly calendar with < / > month navigation and Today highlight
 * - Live Next Alarm indicator + 1-tap Alarms & Timers shortcuts
 */
@Composable
fun ClockCalendarPopup(
    onOpenWidgets: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenTimers: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var nowTime by remember { mutableStateOf(LocalTime.now()) }

    val nextAlarmLabel = remember {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val next = am.nextAlarmClock
            if (next != null) {
                SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(next.triggerTime))
            } else {
                null
            }
        }.getOrNull()
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now()
            delay(1_000L)
        }
    }

    val timeWithSeconds = remember(nowTime) {
        nowTime.format(DateTimeFormatter.ofPattern("HH:mm:ss"))
    }
    val fullDateLabel = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault()))
    }
    val isoWeek = remember(today) {
        today.get(WeekFields.ISO.weekOfWeekBasedYear())
    }
    val yearProgress = remember(today) {
        today.dayOfYear.toFloat() / today.lengthOfYear().toFloat()
    }
    val monthHeader = remember(displayedMonth) {
        displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(top = 56.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.background.copy(alpha = 0.96f))
                .border(1.5.dp, c.accent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Row: Live HH:mm:ss + Week badge + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Text(
                        text = timeWithSeconds,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = 1.sp,
                        ),
                        color = c.brightForeground,
                    )
                    Text(
                        text = "$fullDateLabel  ·  W$isoWeek",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = "Open Widgets",
                        tint = c.accent,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onOpenWidgets),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = c.foreground.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onDismiss),
                    )
                }
            }

            // Year Progress Bar (signature Omarchy Quattro clock widget touch)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "YEAR ${today.year}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = c.foreground.copy(alpha = 0.6f),
                    )
                    Text(
                        text = "${(yearProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = c.accent,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(c.foreground.copy(alpha = 0.14f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(yearProgress.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(c.accent),
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))

            // Month Navigation Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous month",
                    tint = c.foreground,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { displayedMonth = displayedMonth.minusMonths(1) },
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = monthHeader.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        ),
                        color = c.brightForeground,
                    )
                    if (displayedMonth != YearMonth.from(today)) {
                        Text(
                            text = "[TODAY]",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = c.accent,
                            modifier = Modifier.clickable { displayedMonth = YearMonth.from(today) },
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next month",
                    tint = c.foreground,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { displayedMonth = displayedMonth.plusMonths(1) },
                )
            }

            // Weekday Headers (Mon..Sun)
            val weekdays = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = c.foreground.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Calendar Grid
            val firstDayOfMonth = displayedMonth.atDay(1)
            val leadingEmpty = firstDayOfMonth.dayOfWeek.value - 1 // Mon=1 -> 0
            val daysInMonth = displayedMonth.lengthOfMonth()
            val totalCells = leadingEmpty + daysInMonth
            val rows = (totalCells + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0 until rows) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNum = cellIndex - leadingEmpty + 1
                            if (dayNum in 1..daysInMonth) {
                                val cellDate = displayedMonth.atDay(dayNum)
                                val isToday = cellDate == today
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp)
                                        .background(if (isToday) c.accent else Color.Transparent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = if (isToday) c.darkerBackground else c.foreground,
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f).height(30.dp))
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))

            // Next Alarm + Alarms & Timers Quick Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .background(c.darkerBackground.copy(alpha = 0.75f))
                        .border(1.dp, c.accent.copy(alpha = 0.5f))
                        .clickable(onClick = onOpenAlarms)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = "Alarms",
                            tint = c.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (nextAlarmLabel != null) "Alarm · $nextAlarmLabel" else "Alarms",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.brightForeground,
                        )
                    }
                    Text(
                        text = "›",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent,
                    )
                }

                Row(
                    modifier = Modifier
                        .background(c.darkerBackground.copy(alpha = 0.75f))
                        .border(1.dp, c.foreground.copy(alpha = 0.18f))
                        .clickable(onClick = onOpenTimers)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Timers",
                        tint = c.cyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Timers",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.foreground,
                    )
                }
            }
        }
    }
}
