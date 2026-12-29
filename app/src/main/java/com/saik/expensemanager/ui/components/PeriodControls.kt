package com.saik.expensemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.*

enum class PeriodPickerMode { MONTH, DATE, CUSTOM }

fun dayStartMs(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

fun dayEndMs(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 23)
    set(Calendar.MINUTE, 59)
    set(Calendar.SECOND, 59)
    set(Calendar.MILLISECOND, 999)
}.timeInMillis

fun formatRangeTitle(fromMs: Long, toMs: Long): String {
    val sdf = SimpleDateFormat("d MMM yyyy", Locale.US)
    return "${sdf.format(Date(fromMs))} – ${sdf.format(Date(toMs))}"
}

fun formatShortDate(ms: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(ms))

fun formatWeekTitle(cal: Calendar): String {
    val start = (cal.clone() as Calendar).apply {
        set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = (start.clone() as Calendar).apply { add(Calendar.DATE, 6) }
    val sameMonth = start.get(Calendar.MONTH) == end.get(Calendar.MONTH) &&
            start.get(Calendar.YEAR) == end.get(Calendar.YEAR)
    return if (sameMonth) {
        val monthYear = SimpleDateFormat("MMM yyyy", Locale.US).format(end.time)
        "${start.get(Calendar.DAY_OF_MONTH)}–${end.get(Calendar.DAY_OF_MONTH)} $monthYear"
    } else {
        val sdf = SimpleDateFormat("d MMM", Locale.US)
        val endYear = SimpleDateFormat("yyyy", Locale.US).format(end.time)
        "${sdf.format(start.time)} – ${sdf.format(end.time)} $endYear"
    }
}

fun sameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

fun sameMonth(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.MONTH) == b.get(Calendar.MONTH)

fun sameWeek(a: Calendar, b: Calendar): Boolean {
    val ca = (a.clone() as Calendar).apply {
        set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val cb = (b.clone() as Calendar).apply {
        set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return ca.timeInMillis == cb.timeInMillis
}

@Composable
fun PeriodHeader(
    title: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    canGoPrev: Boolean = true,
    canGoNext: Boolean = true,
    onTitleClick: () -> Unit,
    modifier: Modifier = Modifier,
    showStepper: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingSmall, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showStepper) {
            IconButton(
                onClick = onPrev,
                enabled = canGoPrev,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Previous period")
            }
        }

        if (showStepper) {
            Surface(
                onClick = onTitleClick,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            )
        }

        if (showStepper) {
            IconButton(
                onClick = onNext,
                enabled = canGoNext,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next period")
            }
        }

        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun TodayFloatingButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodPickerBottomSheet(
    initialDateMs: Long,
    allowCustomRange: Boolean,
    onDismiss: () -> Unit,
    onSelectDate: (Long) -> Unit,
    onSelectCustomRange: ((Long, Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialCal = remember(initialDateMs) { Calendar.getInstance().apply { timeInMillis = initialDateMs } }
    val nowCal = remember { Calendar.getInstance() }

    var mode by rememberSaveable { mutableStateOf(PeriodPickerMode.DATE) }
    var year by rememberSaveable { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var month by rememberSaveable { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var fromMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var toMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectingTo by rememberSaveable { mutableStateOf(false) }

    val nowYear = nowCal.get(Calendar.YEAR)
    val nowMonth = nowCal.get(Calendar.MONTH)
    val todayEnd = remember { dayEndMs(nowCal.timeInMillis) }

    fun applyDate(ms: Long) {
        onSelectDate(ms)
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Jump to",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortcutChip("This month") {
                    applyDate(nowCal.timeInMillis)
                }
                ShortcutChip("Last month") {
                    val cal = (nowCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                    applyDate(cal.timeInMillis)
                }
                ShortcutChip("Last year") {
                    val cal = (nowCal.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
                    applyDate(cal.timeInMillis)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = mode == PeriodPickerMode.MONTH,
                    onClick = { mode = PeriodPickerMode.MONTH },
                    label = { Text("Month") }
                )
                FilterChip(
                    selected = mode == PeriodPickerMode.DATE,
                    onClick = { mode = PeriodPickerMode.DATE },
                    label = { Text("Exact date") }
                )
                if (allowCustomRange) {
                    FilterChip(
                        selected = mode == PeriodPickerMode.CUSTOM,
                        onClick = { mode = PeriodPickerMode.CUSTOM },
                        label = { Text("Custom range") }
                    )
                }
            }

            when (mode) {
                PeriodPickerMode.MONTH -> {
                    MonthYearStepper(
                        year = year,
                        canNextYear = year < nowYear,
                        onPrevYear = { year -= 1 },
                        onNextYear = { if (year < nowYear) year += 1 }
                    )
                    MonthGrid(
                        year = year,
                        nowYear = nowYear,
                        nowMonth = nowMonth,
                        onMonthSelected = { selectedMonth ->
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, selectedMonth)
                                set(
                                    Calendar.DAY_OF_MONTH,
                                    if (year == nowYear && selectedMonth == nowMonth) {
                                        nowCal.get(Calendar.DAY_OF_MONTH)
                                    } else {
                                        1
                                    }
                                )
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            applyDate(cal.timeInMillis)
                        }
                    )
                }

                PeriodPickerMode.DATE -> {
                    MonthStepper(
                        year = year,
                        month = month,
                        canNext = year < nowYear || (year == nowYear && month < nowMonth),
                        onPrev = {
                            if (month == 0) {
                                month = 11
                                year -= 1
                            } else {
                                month -= 1
                            }
                        },
                        onNext = {
                            if (year == nowYear && month >= nowMonth) return@MonthStepper
                            if (month == 11) {
                                month = 0
                                year += 1
                            } else {
                                month += 1
                            }
                        }
                    )
                    DayGrid(
                        year = year,
                        month = month,
                        selectedMs = initialDateMs,
                        rangeStartMs = null,
                        rangeEndMs = null,
                        maxAllowedMs = todayEnd,
                        onDaySelected = { applyDate(it) }
                    )
                }

                PeriodPickerMode.CUSTOM -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RangeField(
                            label = "From",
                            value = fromMs?.let { formatShortDate(it) },
                            selected = !selectingTo,
                            modifier = Modifier.weight(1f),
                            onClick = { selectingTo = false }
                        )
                        RangeField(
                            label = "To",
                            value = toMs?.let { formatShortDate(it) },
                            selected = selectingTo,
                            modifier = Modifier.weight(1f),
                            onClick = { selectingTo = true }
                        )
                    }

                    MonthStepper(
                        year = year,
                        month = month,
                        canNext = year < nowYear || (year == nowYear && month < nowMonth),
                        onPrev = {
                            if (month == 0) {
                                month = 11
                                year -= 1
                            } else {
                                month -= 1
                            }
                        },
                        onNext = {
                            if (year == nowYear && month >= nowMonth) return@MonthStepper
                            if (month == 11) {
                                month = 0
                                year += 1
                            } else {
                                month += 1
                            }
                        }
                    )

                    DayGrid(
                        year = year,
                        month = month,
                        selectedMs = if (selectingTo) toMs else fromMs,
                        rangeStartMs = fromMs,
                        rangeEndMs = toMs,
                        maxAllowedMs = todayEnd,
                        onDaySelected = { dayMs ->
                            if (!selectingTo) {
                                fromMs = dayMs
                                if (toMs != null && toMs!! < dayMs) toMs = null
                                selectingTo = true
                            } else {
                                val from = fromMs
                                if (from != null && dayMs >= from) {
                                    toMs = dayMs
                                    selectingTo = false
                                }
                            }
                        }
                    )

                    Button(
                        onClick = {
                            val from = fromMs
                            val to = toMs
                            if (from != null && to != null) {
                                onSelectCustomRange?.invoke(dayStartMs(from), dayEndMs(to))
                                onDismiss()
                            }
                        },
                        enabled = fromMs != null && toMs != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (fromMs == null || toMs == null) "Pick both dates" else "Apply range",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun MonthYearStepper(
    year: Int,
    canNextYear: Boolean,
    onPrevYear: () -> Unit,
    onNextYear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPrevYear, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Previous year")
        }
        Text(
            text = year.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = onNextYear, enabled = canNextYear, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next year")
        }
    }
}

@Composable
private fun MonthStepper(
    year: Int,
    month: Int,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Previous month")
        }
        val label = SimpleDateFormat("MMM yyyy", Locale.US)
            .format(Calendar.getInstance().apply { set(year, month, 1) }.time)
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = onNext, enabled = canNext, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next month")
        }
    }
}

@Composable
private fun MonthGrid(
    year: Int,
    nowYear: Int,
    nowMonth: Int,
    onMonthSelected: (Int) -> Unit
) {
    val months = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        months.chunked(3).forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEachIndexed { colIndex, label ->
                    val monthIndex = rowIndex * 3 + colIndex
                    val enabled = year < nowYear || (year == nowYear && monthIndex <= nowMonth)
                    Button(
                        onClick = { onMonthSelected(monthIndex) },
                        enabled = enabled,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeField(
    label: String,
    value: String?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 0.5.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value ?: "Select",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DayGrid(
    year: Int,
    month: Int,
    selectedMs: Long?,
    rangeStartMs: Long?,
    rangeEndMs: Long?,
    maxAllowedMs: Long,
    onDaySelected: (Long) -> Unit
) {
    val firstCal = remember(year, month) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val daysInMonth = firstCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = firstCal.get(Calendar.DAY_OF_WEEK)
    val blankCount = (firstDayOfWeek - Calendar.SUNDAY + 7) % 7

    val cells = remember(year, month, blankCount, daysInMonth) {
        val list = mutableListOf<Long?>()
        repeat(blankCount) { list.add(null) }
        for (d in 1..daysInMonth) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, d)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            list.add(cal.timeInMillis)
        }
        list
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                week.forEach { dayMs ->
                    if (dayMs == null) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val enabled = dayMs <= maxAllowedMs
                        val isSelected = selectedMs != null && sameDay(dayMs, selectedMs)
                        val inRange = rangeStartMs != null && rangeEndMs != null &&
                                dayMs >= dayStartMs(rangeStartMs) && dayMs <= dayEndMs(rangeEndMs)
                        val cal = Calendar.getInstance().apply { timeInMillis = dayMs }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        inRange -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable(enabled = enabled) { onDaySelected(dayMs) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cal.get(Calendar.DAY_OF_MONTH).toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (!enabled) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                } else if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
                repeat(7 - week.size) {
                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
    }
}