package com.example.ui.components

import com.example.ui.theme.EqubIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EqubMember
import com.example.data.model.PaymentLog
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
import com.example.ui.theme.SoftOliveSurface

@Composable
fun MemberFormDialog(
    title: String,
    initialSerial: Int,
    initialName: String = "",
    initialMemberId: String,
    initialPhone: String = "",
    initialDailyRate: Long = 10_000L,
    initialTaken: Long = 0L,
    initialServiceFee: Long = 0L,
    autoServiceFee: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (
        serial: Int,
        name: String,
        memberId: String,
        phone: String,
        dailyRate: Long,
        taken: Long,
        serviceFee: Long
    ) -> Unit
) {
    var serialText by remember { mutableStateOf(initialSerial.toString()) }
    var name by remember { mutableStateOf(initialName) }
    var memberId by remember { mutableStateOf(initialMemberId) }
    var phone by remember { mutableStateOf(initialPhone) }
    var dailyRateText by remember { mutableStateOf(initialDailyRate.toString()) }
    var takenText by remember { mutableStateOf(initialTaken.toString()) }
    var serviceFeeText by remember { mutableStateOf(initialServiceFee.toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = serialText,
                        onValueChange = { serialText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("ተራ ቁፅሪ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.4f)
                            .testTag("member_serial_input")
                    )
                    OutlinedTextField(
                        value = memberId,
                        onValueChange = { memberId = it.uppercase() },
                        label = { Text("መፍለይ ቁፅሪ") },
                        placeholder = { Text("001") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.6f)
                            .testTag("member_id_input")
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ሙሉእ ሽም") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("ስልኪ") },
                    placeholder = { Text("09...") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_phone_input")
                )

                OutlinedTextField(
                    value = dailyRateText,
                    onValueChange = { dailyRateText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("ማዓልታዊ ክፍሊት (ብር)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_daily_rate_input")
                )

                if (autoServiceFee) {
                    OutlinedTextField(
                        value = takenText,
                        onValueChange = { takenText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("ዝወሰዶ ብር") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("member_taken_input")
                    )
                    Surface(
                        color = GoldContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ግልጋሎት ክፍሊት (ኣውቶ)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ServiceFeeBlue
                                )
                                Text(
                                    text = FormatUtils.formatBirr(initialServiceFee),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ServiceFeeBlue
                                )
                            }
                            Text(
                                text = "በቢ 30 መዓልቲ 1 መዓልቲ ብኣውቶማቲክ ይውሰድ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = takenText,
                            onValueChange = { takenText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("ዝወሰዶ ብር") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("member_taken_input")
                        )
                        OutlinedTextField(
                            value = serviceFeeText,
                            onValueChange = { serviceFeeText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("ግልጋሎት ክፍሊት") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("member_service_fee_input")
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = NegativeRed,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val s = serialText.toIntOrNull()
                    val rate = dailyRateText.toLongOrNull() ?: 0L
                    val taken = takenText.toLongOrNull() ?: 0L
                    val fee = if (autoServiceFee) initialServiceFee else (serviceFeeText.toLongOrNull() ?: 0L)
                    when {
                        s == null || s <= 0 -> errorMsg = "ቅኑዕ ተራ ቁፅሪ የእትዉ።"
                        memberId.isBlank() -> errorMsg = "መፍለይ ቁፅሪ የእትዉ።"
                        name.isBlank() -> errorMsg = "ሙሉእ ሽም የእትዉ።"
                        phone.isBlank() -> errorMsg = "ስልኪ ቁፅሪ የእትዉ።"
                        rate <= 0L -> errorMsg = "ማዓልታዊ ክፍሊት ካብ 0 ክዓቢ ኣለዎ።"
                        else -> onConfirm(s, name.trim(), memberId.trim(), phone.trim(), rate, taken, fee)
                    }
                },
                modifier = Modifier.testTag("save_member_button")
            ) {
                Text("ዓቅብ")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_member_button")
            ) {
                Text("ስረዝ")
            }
        }
    )
}

@Composable
fun DayPaymentDialog(
    member: EqubMember,
    day: Int,
    isCashierMode: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    val existingAmount = member.days[day] ?: 0L
    var amountText by remember {
        mutableStateOf(
            if (existingAmount > 0L) existingAmount.toString() else member.dailyRate.toString()
        )
    }
    val parsedAmount = amountText.toLongOrNull() ?: 0L
    val daySnapshot = remember(member, day, parsedAmount) {
        member.computeDaySnapshot(day, overrideDayAmount = parsedAmount)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "መ-$day — ${member.name}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ማዓልታዊ ክፍሊት፡ ${FormatUtils.formatBirr(member.dailyRate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("ዝተኸፈለ መጠን (ብር)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_payment_amount_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { amountText = member.dailyRate.toString() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("1x")
                    }
                    OutlinedButton(
                        onClick = { amountText = (member.dailyRate * 2).toString() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("2x")
                    }
                    if (!isCashierMode) {
                        OutlinedButton(
                            onClick = { amountText = "0" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("0 ብር")
                        }
                    }
                }

                DayLedgerSnapshotCard(
                    day = day,
                    snapshot = daySnapshot,
                    paidTimestamp = member.dayTimestamps[day] ?: 0L
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    onSave(amount)
                },
                enabled = !isCashierMode || parsedAmount > 0L,
                modifier = Modifier.testTag("confirm_day_payment_button")
            ) {
                Text("ኣፅድቕ")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isCashierMode && existingAmount > 0L) {
                    TextButton(
                        onClick = { onSave(0L) },
                        colors = ButtonDefaults.textButtonColors(contentColor = NegativeRed)
                    ) {
                        Text("ኣጥፍእ")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("ዕፀው")
                }
            }
        }
    )
}

@Composable
fun DayDetailReadOnlyDialog(
    member: EqubMember,
    day: Int,
    onDismiss: () -> Unit
) {
    val snapshot = remember(member, day) { member.computeDaySnapshot(day) }
    val paidTimestamp = member.dayTimestamps[day] ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ዝርዝር መ-$day — ${member.name}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ኣብ መ-$day ዝተኸፈለ፡",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (snapshot.dayAmount > 0L) FormatUtils.formatBirr(snapshot.dayAmount) else "ኣይተኸፈለን",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (snapshot.dayAmount > 0L) DarkGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DayLedgerSnapshotCard(
                    day = day,
                    snapshot = snapshot,
                    paidTimestamp = paidTimestamp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_day_detail_button")
            ) {
                Text("ዕፀው")
            }
        }
    )
}

@Composable
private fun DayLedgerSnapshotCard(
    day: Int,
    snapshot: com.example.data.model.DayLedgerSnapshot,
    paidTimestamp: Long
) {
    val summary = snapshot.summary
    val balanceColor = when {
        summary.balance > 0L -> PositiveGreen
        summary.balance < 0L -> NegativeRed
        else -> NeutralBalanceDark
    }
    val daysColor = when {
        snapshot.cellDays > 0.004 -> PositiveGreen
        snapshot.cellDays < -0.004 -> NegativeRed
        else -> NeutralBalanceDark
    }

    Surface(
        color = balanceContainerColor(summary.balance).copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, balanceColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("day_snapshot_card_$day")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ዝርዝር መረዳእታ ኣብ መ-$day",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = DarkGreenDeep
                )
                if (snapshot.isServiceFeeDay) {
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
            }
            SnapshotRow("ድምር ክሳብ መ-$day", FormatUtils.formatBirr(summary.totalCollected))
            SnapshotRow(
                "ግልጋሎት ክፍሊት (${summary.serviceFeeCycles} መዓልቲ)",
                FormatUtils.formatBirr(summary.serviceFee),
                valueColor = if (summary.serviceFeeCycles > 0) ServiceFeeBlue else MaterialTheme.colorScheme.onSurface
            )
            SnapshotRow("ቀሪ Balance", FormatUtils.formatBirr(summary.balance, showPlusSign = true), valueColor = balanceColor, bold = true)
            SnapshotRow(
                "ቀሪ መዓልቲ",
                FormatUtils.formatDays(snapshot.cellDays, showPlusSign = true),
                valueColor = daysColor,
                bold = true
            )
            if (summary.serviceFeeCycles > 0) {
                Text(
                    text = "ግልጋሎት ክፍሊት +${summary.serviceFeeCycles} መዓልቲ ተወሲኹ",
                    style = MaterialTheme.typography.labelSmall,
                    color = ServiceFeeBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (paidTimestamp > 0L && snapshot.dayAmount > 0L) {
                Text(
                    text = "ዝተመዝገበሉ፡ ${FormatUtils.formatTimestamp(paidTimestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SnapshotRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (bold) valueColor else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@Composable
fun EditTakenAndFeeDialog(
    member: EqubMember,
    onDismiss: () -> Unit,
    onSave: (taken: Long, serviceFee: Long) -> Unit
) {
    var takenText by remember { mutableStateOf(member.taken.toString()) }
    val previewTaken = takenText.toLongOrNull() ?: 0L
    val previewSummary = remember(member, previewTaken) {
        member.computeProfileSummary(overrideTaken = previewTaken)
    }
    val previewDaysColor = when {
        previewSummary.displayDays > 0.004 -> PositiveGreen
        previewSummary.displayDays < -0.004 -> NegativeRed
        else -> NeutralBalanceDark
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ዝወሰዶ ብር — ${member.name}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = takenText,
                    onValueChange = { takenText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("መጠን ብር ዝወሰዶ (ብር)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_taken_input")
                )

                Surface(
                    color = GoldContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ግልጋሎት ክፍሊት (${previewSummary.serviceFeeCycles} መዓልቲ)",
                                style = MaterialTheme.typography.bodySmall,
                                color = ServiceFeeBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = FormatUtils.formatBirr(previewSummary.serviceFee),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ServiceFeeBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "በቢ 30 መዓልቲ 1 መዓልቲ ብኣውቶማቲክ ይውሰድ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = SoftOliveSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("ሓድሽ Balance ብር፡", style = MaterialTheme.typography.bodySmall)
                            BalanceText(balance = previewSummary.displayBalance, showPlusSign = true)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("ሓድሽ መዓልቲ፡", style = MaterialTheme.typography.bodySmall, color = previewDaysColor)
                            Text(
                                text = FormatUtils.formatDays(previewSummary.displayDays, showPlusSign = true),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = previewDaysColor
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        previewTaken,
                        previewSummary.serviceFee
                    )
                },
                modifier = Modifier.testTag("save_taken_fee_button")
            ) {
                Text("ዓቅብ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ስረዝ")
            }
        }
    )
}

@Composable
fun BatchDayPaymentDialog(
    member: EqubMember,
    selectedDays: List<Int>,
    isCashierMode: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (perDayAmount: Long) -> Unit
) {
    val sortedDays = remember(selectedDays) { selectedDays.sorted() }
    var amountText by remember(sortedDays, member.id) {
        mutableStateOf(member.dailyRate.toString())
    }
    val parsedAmount = amountText.toLongOrNull() ?: 0L
    val totalAmount = parsedAmount * sortedDays.size
    val anyAlreadyPaid = remember(sortedDays, member.days) {
        sortedDays.any { (member.days[it] ?: 0L) > 0L }
    }
    val daysPreview = remember(sortedDays) {
        if (sortedDays.size <= 8) {
            sortedDays.joinToString(", ") { "መ-$it" }
        } else {
            sortedDays.take(6).joinToString(", ") { "መ-$it" } + " ... (+${sortedDays.size - 6})"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ብሓንሳብ ክፍሊት (${sortedDays.size} መዓልታት)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${member.name} • ማዓልታዊ፡ ${FormatUtils.formatBirr(member.dailyRate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "ዝተመረፁ፡ $daysPreview",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("ንሓደ መዓልቲ ክፍሊት (ብር)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_day_payment_amount_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { amountText = member.dailyRate.toString() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("1x")
                    }
                    OutlinedButton(
                        onClick = { amountText = (member.dailyRate * 2).toString() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("2x")
                    }
                    if (!isCashierMode) {
                        OutlinedButton(
                            onClick = { amountText = "0" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("0 ብር")
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ድምር ጠቕላላ (${sortedDays.size} መዓልቲ)፡",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = FormatUtils.formatBirr(totalAmount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsedAmount) },
                enabled = sortedDays.isNotEmpty() && (!isCashierMode || parsedAmount > 0L),
                modifier = Modifier.testTag("confirm_batch_day_payment_button")
            ) {
                Text("${sortedDays.size} መዓልቲ ኣፅድቕ")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isCashierMode && anyAlreadyPaid) {
                    TextButton(
                        onClick = { onSave(0L) },
                        colors = ButtonDefaults.textButtonColors(contentColor = NegativeRed)
                    ) {
                        Text("ኣጥፍእ")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("ዕፀው")
                }
            }
        }
    )
}

@Composable
fun BatchMembersDailyActionBar(
    selectedMembers: List<EqubMember>,
    totalVisibleCount: Int,
    onSelectAllVisible: () -> Unit,
    onClearSelection: () -> Unit,
    onPaySelectedClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val payableMembers = remember(selectedMembers) {
        selectedMembers.filter { member ->
            member.dailyRate > 0L &&
                (1..EqubMember.CYCLE_DAYS).any { (member.days[it] ?: 0L) <= 0L }
        }
    }
    val totalDailyDue = remember(payableMembers) {
        payableMembers.sumOf { it.dailyRate }
    }
    val allVisibleSelected = totalVisibleCount > 0 && selectedMembers.size >= totalVisibleCount

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("batch_members_action_bar"),
        shape = RoundedCornerShape(18.dp),
        color = DarkGreenDeep,
        contentColor = Color.White,
        shadowElevation = 8.dp,
        border = BorderStroke(1.5.dp, DarkGreenPrimary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.testTag("batch_members_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "ምምራፅ ኣቋርፅ",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedMembers.size} ኣባላት ተመሪፆም",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ጠቕላላ ማዓልታዊ፡ ${FormatUtils.formatBirr(totalDailyDue)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TextButton(
                    onClick = if (allVisibleSelected) onClearSelection else onSelectAllVisible,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("batch_members_select_all_button")
                ) {
                    Text(
                        text = if (allVisibleSelected) "ኣፅሪ" else "ኩሎም ምረፅ",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Button(
                onClick = onPaySelectedClick,
                enabled = payableMembers.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = DarkGreenDeep
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("batch_members_pay_button")
            ) {
                Icon(
                    imageVector = EqubIcons.Payments,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (payableMembers.isNotEmpty()) {
                        "ብሓንሳብ ክፈል (${payableMembers.size} • ${FormatUtils.formatBirr(totalDailyDue)})"
                    } else {
                        "ክኽፈል ዝኽእል ኣባል የለን"
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun BatchMembersDailyPaymentDialog(
    selectedMembers: List<EqubMember>,
    paymentLogs: List<PaymentLog> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (payableMemberIds: Set<Long>) -> Unit
) {
    val sortedMembers = remember(selectedMembers) { selectedMembers.sortedBy { it.serial } }
    val nowMillis = remember(sortedMembers, paymentLogs) { System.currentTimeMillis() }
    val memberEntries = remember(sortedMembers, paymentLogs, nowMillis) {
        sortedMembers.map { member ->
            val nextDay = (1..EqubMember.CYCLE_DAYS).firstOrNull { (member.days[it] ?: 0L) <= 0L }
            val payable = nextDay != null && member.dailyRate > 0L
            val paidToday = member.hasPaidToday(nowMillis, paymentLogs)
            Triple(member, nextDay, payable to paidToday)
        }
    }
    val payableMembers = remember(memberEntries) {
        memberEntries.filter { it.third.first }.map { it.first }
    }
    val totalAmount = remember(payableMembers) {
        payableMembers.sumOf { it.dailyRate }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = DarkGreenPrimary
                )
                Text(
                    text = "ብሓንሳብ ማዓልታዊ ክፍሊት",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ንነፍሲ ወከፍ ዝተመረፀ ኣባል ዝቕፅል ዘይተኸፈለ መዓልቲ በቲ ማዓልታዊ ክፍሊቱ ብሓንሳብ ክምዝገብ እዩ።",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(memberEntries, key = { it.first.id }) { (member, nextDay, flags) ->
                        val (isPayable, paidToday) = flags
                        Surface(
                            color = if (isPayable) SoftGreenContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CardOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "#${member.serial} ${member.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (nextDay != null) "መዓልቲ $nextDay" else "${EqubMember.CYCLE_DAYS}/${EqubMember.CYCLE_DAYS} ተዛዚሙ",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isPayable) DarkGreenDeep else NegativeRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (paidToday && isPayable) {
                                            Surface(
                                                color = GoldContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "ሎሚ ከፊሉ",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = DarkGreenDeep,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = if (isPayable) "+${FormatUtils.formatBirr(member.dailyRate)}" else "ተሓሊፉ",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPayable) DarkGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = SoftGreenContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ጠቕላላ (${payableMembers.size} ኣባላት)፡",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = DarkGreenDeep
                        )
                        Text(
                            text = FormatUtils.formatBirr(totalAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = DarkGreenPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(payableMembers.map { it.id }.toSet()) },
                enabled = payableMembers.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                modifier = Modifier.testTag("confirm_batch_members_pay_button")
            ) {
                Text("${payableMembers.size} ኣባላት ክፈል")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_batch_members_pay_button")
            ) {
                Text("ስረዝ")
            }
        }
    )
}

