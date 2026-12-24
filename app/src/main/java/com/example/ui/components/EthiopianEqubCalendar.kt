package com.example.ui.components

import com.example.ui.theme.EqubIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EqubMember
import com.example.security.EthiopianDate
import com.example.security.FormatUtils
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.NeutralBalanceDark
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.ServiceFeeBlue
import com.example.ui.theme.ServiceFeeBlueContainer
import com.example.ui.theme.SoftGreenContainer

private val CalendarDarkSurface = Color(0xFF151718)
private val CalendarCellPaidTint = Color(0xFF1A2D22)
private val CalendarBorderDark = Color(0xFF2B302E)
private val CalendarCoralAccent = Color(0xFFFF5A5F)
private val CalendarGoldDot = Color(0xFFF4B400)
private val CalendarEmeraldDot = Color(0xFF4ADE80)
private val CalendarBlueDot = Color(0xFF38BDF8)
private val CalendarMutedDay = Color(0xFF6B7280)

private data class CalendarCellModel(
    val ethDate: EthiopianDate,
    val jdn: Int,
    val isCurrentMonth: Boolean,
    val equbDay: Int?,
    val paidAmount: Long
)

private data class CycleMonthOption(
    val year: Int,
    val month: Int,
    val label: String,
    val paidCount: Int,
    val totalCycleDaysInMonth: Int
)

private val CalendarMultiSelectedTint = Color(0xFF2B2710)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EthiopianEqubCalendar(
    member: EqubMember,
    selectedEqubDay: Int,
    isReadOnly: Boolean,
    isCashierMode: Boolean,
    multiSelectedDays: Set<Int> = emptySet(),
    onSelectEqubDay: (Int) -> Unit,
    onPayOrEditEqubDay: (Int) -> Unit,
    onLongPressEqubDay: (Int) -> Unit = {},
    onToggleMultiDay: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val nowMillis = remember(member.id, member.days) { System.currentTimeMillis() }
    val todayJdn = remember(nowMillis) { FormatUtils.jdnFromTimestamp(nowMillis) }
    val startJdn = remember(member.cycleStartMillis, member.dayTimestamps, member.days) {
        member.effectiveStartJdn(nowMillis)
    }

    val selectedDayJdn = remember(startJdn, selectedEqubDay) {
        startJdn + (selectedEqubDay.coerceIn(1, EqubMember.CYCLE_DAYS) - 1)
    }
    val initialMonthDate = remember(selectedDayJdn) {
        FormatUtils.jdnToEthiopian(selectedDayJdn)
    }

    var displayYear by remember(member.id) { mutableIntStateOf(initialMonthDate.year) }
    var displayMonth by remember(member.id) { mutableIntStateOf(initialMonthDate.month) }
    var showMonthDropdown by remember { mutableStateOf(false) }

    // Keep displayed month synced when user taps "Pay Next Day" or jumps to an Equb day outside current month
    val targetMonthDate = remember(selectedDayJdn) { FormatUtils.jdnToEthiopian(selectedDayJdn) }
    androidx.compose.runtime.LaunchedEffect(selectedDayJdn) {
        displayYear = targetMonthDate.year
        displayMonth = targetMonthDate.month
    }

    val cycleMonthOptions = remember(startJdn, member.days) {
        val seen = linkedSetOf<Pair<Int, Int>>()
        val counts = mutableMapOf<Pair<Int, Int>, Pair<Int, Int>>() // (paid, total)
        for (d in 1..EqubMember.CYCLE_DAYS) {
            val eth = FormatUtils.jdnToEthiopian(startJdn + (d - 1))
            val key = eth.year to eth.month
            seen.add(key)
            val prev = counts[key] ?: (0 to 0)
            val isPaid = (member.days[d] ?: 0L) > 0L
            counts[key] = (prev.first + if (isPaid) 1 else 0) to (prev.second + 1)
        }
        seen.map { (y, m) ->
            val monthName = EthiopianDate.ETHIOPIAN_MONTHS.getOrElse(m - 1) { "" }
            val (paid, total) = counts[y to m] ?: (0 to 0)
            CycleMonthOption(
                year = y,
                month = m,
                label = "$monthName $y",
                paidCount = paid,
                totalCycleDaysInMonth = total
            )
        }
    }

    val cells = remember(displayYear, displayMonth, startJdn, member.days) {
        buildMonthGridCells(
            ethYear = displayYear,
            ethMonth = displayMonth,
            startJdn = startJdn,
            daysMap = member.days
        )
    }

    val movePrevMonth: () -> Unit = {
        if (displayMonth == 1) {
            displayYear -= 1
            displayMonth = 13
        } else {
            displayMonth -= 1
        }
    }

    val moveNextMonth: () -> Unit = {
        if (displayMonth == 13) {
            displayYear += 1
            displayMonth = 1
        } else {
            displayMonth += 1
        }
    }

    val selectedPaidAmount = member.days[selectedEqubDay] ?: 0L
    val selectedPaidTimestamp = member.dayTimestamps[selectedEqubDay] ?: 0L
    val selectedEthDate = remember(selectedDayJdn) { FormatUtils.jdnToEthiopian(selectedDayJdn) }
    val selectedDaySnapshot = remember(member, selectedEqubDay) {
        member.computeDaySnapshot(selectedEqubDay)
    }
    val serviceFeeDays = remember(member.days, member.dailyRate) {
        val result = mutableSetOf<Int>()
        if (member.dailyRate > 0L) {
            val cycleAmount = member.dailyRate * EqubMember.SERVICE_FEE_CYCLE_DAYS.toLong()
            var running = 0L
            var prevCycles = 0
            for (d in 1..EqubMember.CYCLE_DAYS) {
                val amt = (member.days[d] ?: 0L).coerceAtLeast(0L)
                if (amt > 0L) {
                    running += amt
                    val currCycles = ((running + cycleAmount - 1L) / cycleAmount).toInt()
                    if (currCycles > prevCycles) {
                        result.add(d)
                        prevCycles = currCycles
                    }
                }
            }
        }
        result
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Dark Calendar Card matching the requested Calendar Style
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ethiopian_calendar_card"),
            colors = CardDefaults.cardColors(containerColor = CalendarDarkSurface),
            border = BorderStroke(1.dp, CalendarBorderDark),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header: <   ታሕሳስ 2019 ▾   >
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = movePrevMonth,
                        modifier = Modifier.testTag("calendar_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "ዝሓለፈ ወርሒ",
                            tint = CalendarCoralAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Box {
                        val currentMonthName = EthiopianDate.ETHIOPIAN_MONTHS.getOrElse(displayMonth - 1) { "" }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showMonthDropdown = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("calendar_month_selector"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "$currentMonthName $displayYear",
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "ወርሒ ምረፅ",
                                tint = Color(0xFFB0B7B4)
                            )
                        }

                        DropdownMenu(
                            expanded = showMonthDropdown,
                            onDismissRequest = { showMonthDropdown = false }
                        ) {
                            cycleMonthOptions.forEach { opt ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = opt.label,
                                                fontWeight = if (opt.year == displayYear && opt.month == displayMonth) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = "${opt.paidCount}/${opt.totalCycleDaysInMonth}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = DarkGreenPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    },
                                    onClick = {
                                        displayYear = opt.year
                                        displayMonth = opt.month
                                        showMonthDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = moveNextMonth,
                        modifier = Modifier.testTag("calendar_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "ዝቕፅል ወርሒ",
                            tint = CalendarCoralAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Weekday headers: ሰኑ ሰሉ ሮብ ሓሙ ዓር ቀዳ ሰን
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    EthiopianDate.WEEKDAY_SHORT_LABELS.forEachIndexed { index, label ->
                        val isSunday = index == 6
                        Text(
                            text = label,
                            color = if (isSunday) CalendarCoralAccent else Color(0xFFE5E7EB),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp)
                                .testTag("calendar_weekday_header_$index")
                        )
                    }
                }

                HorizontalDivider(color = CalendarBorderDark.copy(alpha = 0.7f))

                // 7-column calendar rows
                val rows = cells.chunked(7)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    rows.forEach { weekCells ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            weekCells.forEach { cell ->
                                val isSelected = cell.equbDay == selectedEqubDay
                                val isMultiSelected = cell.equbDay != null && cell.equbDay in multiSelectedDays
                                val isToday = cell.jdn == todayJdn
                                val isPaid = cell.paidAmount > 0L
                                val inCycle = cell.equbDay != null
                                val canMutateCell = !isReadOnly && inCycle && !(isCashierMode && isPaid)

                                val cellBg = when {
                                    isMultiSelected -> CalendarMultiSelectedTint
                                    isPaid && cell.isCurrentMonth -> CalendarCellPaidTint
                                    isPaid -> CalendarCellPaidTint.copy(alpha = 0.55f)
                                    else -> Color.Transparent
                                }

                                val cellBorder = when {
                                    isMultiSelected -> BorderStroke(2.dp, CalendarGoldDot)
                                    isSelected -> BorderStroke(1.8.dp, CalendarCoralAccent)
                                    isToday -> BorderStroke(1.2.dp, CalendarGoldDot.copy(alpha = 0.7f))
                                    else -> null
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cellBg)
                                        .then(
                                            if (cellBorder != null) {
                                                Modifier.border(cellBorder, RoundedCornerShape(10.dp))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                if (!cell.isCurrentMonth) {
                                                    displayYear = cell.ethDate.year
                                                    displayMonth = cell.ethDate.month
                                                }
                                                val d = cell.equbDay ?: return@combinedClickable
                                                onSelectEqubDay(d)
                                                if (multiSelectedDays.isNotEmpty()) {
                                                    if (canMutateCell) {
                                                        onToggleMultiDay(d)
                                                    }
                                                } else if (canMutateCell) {
                                                    onPayOrEditEqubDay(d)
                                                }
                                            },
                                            onLongClick = {
                                                val d = cell.equbDay ?: return@combinedClickable
                                                if (canMutateCell) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onSelectEqubDay(d)
                                                    onLongPressEqubDay(d)
                                                }
                                            }
                                        )
                                        .testTag(
                                            if (cell.equbDay != null) "calendar_equb_day_${cell.equbDay}"
                                            else "calendar_cell_${cell.jdn}"
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    ) {
                                        if (inCycle) {
                                            Text(
                                                text = "መ-${cell.equbDay}",
                                                fontSize = 9.sp,
                                                lineHeight = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = when {
                                                    !cell.isCurrentMonth -> CalendarMutedDay.copy(alpha = 0.7f)
                                                    isPaid -> CalendarEmeraldDot
                                                    else -> Color(0xFF9CA3AF)
                                                },
                                                maxLines = 1
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.height(10.dp))
                                        }

                                        Text(
                                            text = cell.ethDate.day.toString(),
                                            fontSize = 16.sp,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = if (cell.isCurrentMonth) Color.White else CalendarMutedDay,
                                            textAlign = TextAlign.Center
                                        )

                                        // Status indicator dots below day number (matching Screenshot 1)
                                        Row(
                                            modifier = Modifier.height(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isPaid) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(CalendarGoldDot)
                                                )
                                                if (cell.equbDay in serviceFeeDays) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(CalendarBlueDot)
                                                    )
                                                } else if (cell.paidAmount > member.dailyRate && member.dailyRate > 0L) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(CalendarEmeraldDot)
                                                    )
                                                }
                                            } else if (isToday) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(CalendarBlueDot)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Compact Legend inside Calendar Card
                HorizontalDivider(color = CalendarBorderDark.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(CalendarGoldDot)
                            )
                            Text(
                                text = "ዝተኸፈለ",
                                color = Color(0xFFD1D5DB),
                                fontSize = 11.sp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .border(1.4.dp, CalendarCoralAccent, RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = "ዝተመረፀ",
                                color = Color(0xFFD1D5DB),
                                fontSize = 11.sp
                            )
                        }
                    }
                    Text(
                        text = "ዑደት: ${member.paidDaysCount}/${EqubMember.CYCLE_DAYS}",
                        color = CalendarEmeraldDot,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Selected Day Detail Card right below the calendar
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("selected_calendar_day_card"),
            colors = CardDefaults.cardColors(
                containerColor = if (selectedPaidAmount > 0L) SoftGreenContainer else MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(
                width = 1.dp,
                color = if (selectedPaidAmount > 0L) DarkGreenPrimary.copy(alpha = 0.45f) else CardOutline
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "መዓልቲ $selectedEqubDay / ${EqubMember.CYCLE_DAYS} • ${selectedEthDate.formatted()}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedPaidAmount > 0L) DarkGreenDeep else MaterialTheme.colorScheme.onSurface
                    )
                    if (selectedPaidAmount > 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = DarkGreenPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "ዝተኸፈለ፡ ${FormatUtils.formatBirr(selectedPaidAmount)}" +
                                    if (selectedPaidTimestamp > 0L) " (${FormatUtils.formatEthiopianTime(selectedPaidTimestamp)})" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkGreenPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Text(
                            text = "ክፍሊት ገና ኣይተመዝገበን (ማዓልታዊ፡ ${FormatUtils.formatBirr(member.dailyRate)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val snapSummary = selectedDaySnapshot.summary
                    val snapColor = when {
                        snapSummary.balance > 0L -> PositiveGreen
                        snapSummary.balance < 0L -> NegativeRed
                        else -> NeutralBalanceDark
                    }
                    if (selectedDaySnapshot.isServiceFeeDay) {
                        Surface(
                            color = ServiceFeeBlueContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "ግልጋሎት ክፍሊት",
                                style = MaterialTheme.typography.labelSmall,
                                color = ServiceFeeBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("calendar_selected_day_service_fee_badge")
                            )
                        }
                    }
                    Text(
                        text = "ቀሪ Balance፡ ${FormatUtils.formatBirr(snapSummary.balance, showPlusSign = true)} • ${FormatUtils.formatDays(selectedDaySnapshot.cellDays, showPlusSign = true)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = snapColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("calendar_selected_day_balance_snapshot")
                    )
                }

                if (!isReadOnly) {
                    val lockedForCashier = isCashierMode && selectedPaidAmount > 0L
                    if (lockedForCashier) {
                        Surface(
                            color = GoldContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "ተኸፊሉ",
                                    tint = DarkGreenDeep,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "ተኸፊሉ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DarkGreenDeep,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = { onPayOrEditEqubDay(selectedEqubDay) },
                            colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("calendar_selected_day_action_button")
                        ) {
                            Icon(
                                imageVector = EqubIcons.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (selectedPaidAmount > 0L) "ኣመሓይሽ" else "ክፈል")
                        }
                    }
                }
            }
        }
    }
}

private fun buildMonthGridCells(
    ethYear: Int,
    ethMonth: Int,
    startJdn: Int,
    daysMap: Map<Int, Long>
): List<CalendarCellModel> {
    val firstDayJdn = FormatUtils.ethiopianToJdn(ethYear, ethMonth, 1)
    val leadingCount = FormatUtils.dayOfWeekIndexFromJdn(firstDayJdn) // 0=Mon..6=Sun
    val daysInThisMonth = FormatUtils.ethiopianDaysInMonth(ethYear, ethMonth)
    val totalCells = if (leadingCount + daysInThisMonth > 35) 42 else 35
    val gridStartJdn = firstDayJdn - leadingCount

    return (0 until totalCells).map { offset ->
        val jdn = gridStartJdn + offset
        val eth = FormatUtils.jdnToEthiopian(jdn)
        val isCurrentMonth = eth.year == ethYear && eth.month == ethMonth
        val diff = jdn - startJdn + 1
        val equbDay = if (diff in 1..EqubMember.CYCLE_DAYS) diff else null
        val paid = if (equbDay != null) (daysMap[equbDay] ?: 0L) else 0L
        CalendarCellModel(
            ethDate = eth,
            jdn = jdn,
            isCurrentMonth = isCurrentMonth,
            equbDay = equbDay,
            paidAmount = paid
        )
    }
}
