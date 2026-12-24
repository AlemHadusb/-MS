package com.example.ui.screens

import com.example.ui.theme.EqubIcons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EqubMember
import com.example.security.FormatUtils
import com.example.ui.components.BalanceText
import com.example.ui.components.EthiopianEqubCalendar
import com.example.ui.components.SectionHeader
import com.example.ui.components.balanceContainerColor
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.NegativeRedContainer
import com.example.ui.theme.NeutralBalanceDark
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.ServiceFeeBlue
import com.example.ui.theme.ServiceFeeBlueContainer
import com.example.ui.theme.SoftGreenContainer

@Composable
fun QuickPaymentScreen(
    members: List<EqubMember>,
    onBack: () -> Unit,
    onSavePayment: (memberDbId: Long, day: Int, amount: Long, onDone: () -> Unit) -> Unit,
    onAddMemberClick: () -> Unit,
    isCashierMode: Boolean = false,
    showBackButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    var selectedMemberId by remember { mutableStateOf<Long?>(members.firstOrNull()?.id) }
    val selectedMember = members.firstOrNull { it.id == selectedMemberId } ?: members.firstOrNull()

    var selectedDay by remember { mutableIntStateOf(selectedMember?.nextEmptyDay() ?: 1) }
    var amountText by remember { mutableStateOf(selectedMember?.dailyRate?.toString() ?: "") }
    var showMemberPicker by remember { mutableStateOf(false) }
    var showDayCalendarPicker by remember { mutableStateOf(false) }

    LaunchedEffect(selectedMember?.id) {
        if (selectedMember != null) {
            selectedMemberId = selectedMember.id
            val nextDay = selectedMember.nextEmptyDay()
            selectedDay = nextDay
            val existing = selectedMember.days[nextDay] ?: 0L
            amountText = if (existing > 0L) existing.toString() else selectedMember.dailyRate.toString()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("quick_payment_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "ተመለስ"
                        )
                    }
                }
                SectionHeader(
                    title = "ቅልጡፍ ክፍሊት (መዓልቲ 1–${EqubMember.CYCLE_DAYS})",
                    subtitle = if (isCashierMode) {
                        "ካሸር — ንዘይተኸፈለ መዓልቲ ክፍሊት ጥራይ መዝግቡ"
                    } else {
                        "ኣባልን መዓልትን መሪፅኩም ብቅልጡፍ መዝግቡ"
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (selectedMember == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CardOutline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("ዝተመዝገበ ኣባል የለን", fontWeight = FontWeight.Bold)
                        if (!isCashierMode) {
                            Button(onClick = onAddMemberClick) {
                                Text("ሓድሽ ኣባል ወስኽ")
                            }
                        }
                    }
                }
                return@Column
            }

            // 1. Member Selector Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showMemberPicker = true }
                    .testTag("quick_payment_member_selector"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, DarkGreenPrimary.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = SoftGreenContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = DarkGreenPrimary,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "1. ኣባል ምረፅ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${selectedMember.serial}. ${selectedMember.name} (${selectedMember.memberId})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ማዓልታዊ: ${FormatUtils.formatBirr(selectedMember.dailyRate)} • ዝተኣከበ: ${FormatUtils.formatBirr(selectedMember.collected)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = EqubIcons.ExpandMore,
                        contentDescription = "ኣባል ቀይር",
                        tint = DarkGreenPrimary
                    )
                }
            }

            // 2. Day Selector Card (Ethiopian Calendar Picker)
            val existingForDay = selectedMember.days[selectedDay] ?: 0L
            val selectedEthDate = remember(selectedMember.id, selectedDay, selectedMember.cycleStartMillis) {
                FormatUtils.jdnToEthiopian(selectedMember.jdnForEqubDay(selectedDay))
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, CardOutline),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "2. መዓልቲ ምረፅ (ዓውደ ኣዋርሕ)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ዝቕፅል ባዶ መዓልቲ፡ መዓልቲ ${selectedMember.nextEmptyDay()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkGreenPrimary
                            )
                        }
                        OutlinedButton(
                            onClick = { showDayCalendarPicker = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_day_grid_button")
                        ) {
                            Icon(
                                imageVector = EqubIcons.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("ዓውደ ኣዋርሕ")
                        }
                    }

                    Surface(
                        color = SoftGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable { showDayCalendarPicker = true }
                            .testTag("selected_day_pill")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "መዓልቲ $selectedDay / ${EqubMember.CYCLE_DAYS} • ${selectedEthDate.formatted()}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DarkGreenDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }

                    if (existingForDay > 0L) {
                        if (isCashierMode) {
                            Surface(
                                color = NegativeRedContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NegativeRed.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = NegativeRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "መዓልቲ $selectedDay ድሮ ${FormatUtils.formatBirr(existingForDay)} ተኸፊሉ ኣሎ። ካሸር ክፍሊት ዝቕበል ንዘይተኸፈለ መዓልቲ ጥራይ እዩ።",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NegativeRed,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = GoldContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "መዘኻኸሪ፡ ኣብ መዓልቲ $selectedDay ድሮ ${FormatUtils.formatBirr(existingForDay)} ተኸፊሉ ኣሎ። ምዕቃብ ነዚ መጠን ክቕይሮ እዩ።",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkGreenDeep,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Amount Card
            val enteredAmount = amountText.toLongOrNull() ?: 0L
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, CardOutline),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "3. መጠን ክፍሊት (ብር)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("ዝኽፈል መጠን (ብር)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_payment_amount_input")
                    )

                    // Live Preview using the automatic 30-day service fee rule
                    val dayPreview = remember(selectedMember, selectedDay, enteredAmount) {
                        selectedMember.computeDaySnapshot(selectedDay, overrideDayAmount = enteredAmount)
                    }
                    val previewSummary = dayPreview.summary
                    val simulatedCollected = (selectedMember.collected - existingForDay) + enteredAmount
                    val simulatedSummary = remember(selectedMember, simulatedCollected) {
                        EqubMember.computeSummaryForCollected(
                            dailyPayment = selectedMember.dailyRate,
                            totalCollected = simulatedCollected,
                            amountTaken = selectedMember.taken
                        )
                    }
                    val previewDaysColor = when {
                        simulatedSummary.displayDays > 0.004 -> PositiveGreen
                        simulatedSummary.displayDays < -0.004 -> NegativeRed
                        else -> NeutralBalanceDark
                    }

                    Surface(
                        color = balanceContainerColor(simulatedSummary.displayBalance),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (dayPreview.isServiceFeeDay) {
                                Surface(
                                    color = ServiceFeeBlueContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "ግልጋሎት ክፍሊት",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ServiceFeeBlue,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("ሓድሽ ዝተኣከበ ብር፡", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = FormatUtils.formatBirr(simulatedCollected),
                                    fontWeight = FontWeight.Bold,
                                    color = DarkGreenPrimary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "ግልጋሎት ክፍሊት (${simulatedSummary.serviceFeeCycles} መዓልቲ)፡",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ServiceFeeBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = FormatUtils.formatBirr(simulatedSummary.serviceFee),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ServiceFeeBlue
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("ሓድሽ Balance ብር፡", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                BalanceText(balance = simulatedSummary.displayBalance, fontSize = 16.sp, showPlusSign = true)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("ሓድሽ መዓልቲ፡", style = MaterialTheme.typography.bodySmall, color = previewDaysColor)
                                Text(
                                    text = FormatUtils.formatDays(simulatedSummary.displayDays, showPlusSign = true),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = previewDaysColor
                                )
                            }
                            if (simulatedSummary.serviceFeeCycles > 0 && previewSummary.serviceFeeCycles > 0) {
                                Text(
                                    text = "በቢ 30 መዓልቲ 1 መዓልቲ ብኣውቶማቲክ ይውሰድ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            val canSave = if (isCashierMode) {
                existingForDay <= 0L && enteredAmount > 0L
            } else {
                true
            }

            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    onSavePayment(selectedMember.id, selectedDay, amount) {
                        val updatedNext = (selectedDay + 1).coerceAtMost(EqubMember.CYCLE_DAYS)
                        selectedDay = updatedNext
                        val nextExisting = selectedMember.days[updatedNext] ?: 0L
                        amountText = if (nextExisting > 0L) nextExisting.toString() else selectedMember.dailyRate.toString()
                    }
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_quick_payment_button")
            ) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "ክፍሊት ዓቅብ (መዓልቲ $selectedDay)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showMemberPicker) {
        MemberPickerDialog(
            members = members,
            onDismiss = { showMemberPicker = false },
            onSelect = { chosen ->
                selectedMemberId = chosen.id
                val nextDay = chosen.nextEmptyDay()
                selectedDay = nextDay
                val existing = chosen.days[nextDay] ?: 0L
                amountText = if (existing > 0L) existing.toString() else chosen.dailyRate.toString()
                showMemberPicker = false
            }
        )
    }

    if (showDayCalendarPicker && selectedMember != null) {
        DayCalendarPickerDialog(
            member = selectedMember,
            currentSelectedDay = selectedDay,
            isCashierMode = isCashierMode,
            onDismiss = { showDayCalendarPicker = false },
            onSelectDay = { day ->
                selectedDay = day
                val existing = selectedMember.days[day] ?: 0L
                amountText = if (existing > 0L) existing.toString() else selectedMember.dailyRate.toString()
                showDayCalendarPicker = false
            }
        )
    }
}

@Composable
private fun MemberPickerDialog(
    members: List<EqubMember>,
    onDismiss: () -> Unit,
    onSelect: (EqubMember) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(members, query) {
        val q = query.trim()
        if (q.isEmpty()) members
        else members.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.memberId.contains(q, ignoreCase = true) ||
                it.phone.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ኣባል ምረፅ", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("ሽም ወይ መፍለይ ቁፅሪ...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { member ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(member) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CardOutline),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${member.serial}. ${member.name}",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${member.memberId} • ${member.phone}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BalanceText(balance = member.balance, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("ዕፀው")
            }
        }
    )
}

@Composable
private fun DayCalendarPickerDialog(
    member: EqubMember,
    currentSelectedDay: Int,
    isCashierMode: Boolean,
    onDismiss: () -> Unit,
    onSelectDay: (Int) -> Unit
) {
    var pickedDay by remember { mutableIntStateOf(currentSelectedDay) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("መዓልቲ ምረፅ (${member.name})", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                EthiopianEqubCalendar(
                    member = member,
                    selectedEqubDay = pickedDay,
                    isReadOnly = false,
                    isCashierMode = isCashierMode,
                    onSelectEqubDay = { day ->
                        pickedDay = day
                        onSelectDay(day)
                    },
                    onPayOrEditEqubDay = { day ->
                        pickedDay = day
                        onSelectDay(day)
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("ዕፀው")
            }
        }
    )
}
