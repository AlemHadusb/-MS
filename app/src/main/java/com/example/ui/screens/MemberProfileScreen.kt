package com.example.ui.screens

import com.example.ui.theme.EqubIcons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.security.FormatUtils
import com.example.ui.components.BalanceText
import com.example.ui.components.BatchDayPaymentDialog
import com.example.ui.components.ConnectivityPill
import com.example.ui.components.DayDetailReadOnlyDialog
import com.example.ui.components.DayPaymentDialog
import com.example.ui.components.DeveloperInfoCard
import com.example.ui.components.EditTakenAndFeeDialog
import com.example.ui.components.EthiopianEqubCalendar
import com.example.ui.components.MemberFormDialog
import com.example.ui.components.RaayLogoAvatar
import com.example.ui.components.StatTileCard
import com.example.ui.components.balanceContainerColor
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.NeutralBalanceDark
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.ServiceFeeBlue
import com.example.ui.theme.SoftGreenContainer
import com.example.ui.theme.SoftOliveSurface

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MemberProfileScreen(
    member: EqubMember,
    isReadOnly: Boolean,
    isCashierMode: Boolean = false,
    isOnline: Boolean,
    isSyncing: Boolean,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onRefreshOnline: () -> Unit,
    onUpdateDayPayment: (day: Int, amount: Long) -> Unit,
    onUpdateMultiDayPayment: (days: Set<Int>, perDayAmount: Long) -> Unit = { _, _ -> },
    onUpdateTakenAndFee: (taken: Long, serviceFee: Long) -> Unit,
    onUpdateMemberInfo: (
        serial: Int,
        name: String,
        memberId: String,
        phone: String,
        dailyRate: Long,
        taken: Long,
        serviceFee: Long
    ) -> Unit,
    onDeleteMember: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isReadOnly) {
        BackHandler(onBack = onBack)
    }

    val haptic = LocalHapticFeedback.current
    val canEditMemberAdmin = !isReadOnly && !isCashierMode
    var selectedCalendarDay by remember(member.id) { mutableIntStateOf(member.nextEmptyDay()) }
    var useCalendarStyle by remember { mutableStateOf(true) }
    var selectedDayForEdit by remember { mutableStateOf<Int?>(null) }
    var selectedDayForDetail by remember { mutableStateOf<Int?>(null) }
    var multiSelectedDays by remember(member.id) { mutableStateOf(emptySet<Int>()) }
    var showBatchPaymentDialog by remember { mutableStateOf(false) }
    var showTakenFeeDialog by remember { mutableStateOf(false) }
    var showEditMemberDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val toggleMultiDaySelection: (Int) -> Unit = { day ->
        if (!isReadOnly && !(isCashierMode && (member.days[day] ?: 0L) > 0L)) {
            multiSelectedDays = if (day in multiSelectedDays) {
                multiSelectedDays - day
            } else {
                multiSelectedDays + day
            }
        }
    }

    val allDays = remember { (1..EqubMember.CYCLE_DAYS).toList() }
    val profileSummary = remember(member) { member.computeProfileSummary() }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 72.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isReadOnly) {
                            RaayLogoAvatar(size = 42.dp)
                        } else {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("profile_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "ተመለስ"
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ተራ #${member.serial} • ${member.memberId} • ${member.phone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isReadOnly) {
                            ConnectivityPill(isOnline = isOnline, compact = true)
                            IconButton(
                                onClick = onRefreshOnline,
                                enabled = isOnline && !isSyncing,
                                modifier = Modifier.testTag("member_refresh_button")
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "ኣሐድስ"
                                    )
                                }
                            }
                            IconButton(
                                onClick = onLogout,
                                modifier = Modifier.testTag("member_logout_button")
                            ) {
                                Icon(
                                    imageVector = EqubIcons.Logout,
                                    contentDescription = "ውፃእ",
                                    tint = DarkGreenPrimary
                                )
                            }
                        } else if (canEditMemberAdmin) {
                            IconButton(
                                onClick = { showEditMemberDialog = true },
                                modifier = Modifier.testTag("edit_member_info_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "ሓበሬታ ኣመሓይሽ",
                                    tint = DarkGreenPrimary
                                )
                            }
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("delete_member_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "ኣባል ሰርዝ",
                                    tint = NegativeRed
                                )
                            }
                        }
                    }
                }
            }

            if (isReadOnly) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        color = GoldContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "ናይ ተሳታፊ ገፅ (ንባብ ጥራይ) — ክፍሊት ንምምሕያሽ ምስ ኣመሓዳሪ ተራኸቡ።",
                            style = MaterialTheme.typography.labelMedium,
                            color = DarkGreenDeep,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            } else if (isCashierMode) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        color = SoftGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DarkGreenPrimary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "ናይ ካሸር ገፅ (ክፍሊት ምቕባል ጥራይ) — ንዘይተኸፈለ መዓልቲ ጥራይ ክፍሊት መዝግቡ።",
                            style = MaterialTheme.typography.labelMedium,
                            color = DarkGreenDeep,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Balance (Birr + Days) & 30-day Service Fee Profile Summary Card
            item(span = { GridItemSpan(maxLineSpan) }) {
                val daysColor = when {
                    profileSummary.displayDays > 0.004 -> PositiveGreen
                    profileSummary.displayDays < -0.004 -> NegativeRed
                    else -> NeutralBalanceDark
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CardOutline),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = balanceContainerColor(profileSummary.displayBalance),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Balance ብር",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    BalanceText(
                                        balance = profileSummary.displayBalance,
                                        fontSize = 22.sp,
                                        showPlusSign = true,
                                        modifier = Modifier.testTag("profile_balance_text")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = "መዓልቲ",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = daysColor
                                        )
                                        if (profileSummary.serviceFeeCycles > 0) {
                                            Text(
                                                text = "ግልጋሎት ክፍሊት +${profileSummary.serviceFeeCycles} መዓልቲ",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ServiceFeeBlue,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.testTag("profile_balance_service_fee_days_note")
                                            )
                                        }
                                    }
                                    Text(
                                        text = FormatUtils.formatDays(
                                            profileSummary.displayDays,
                                            showPlusSign = true
                                        ),
                                        color = daysColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("profile_balance_days_text")
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTileCard(
                                label = "ማዓልታዊ ክፍሊት",
                                value = FormatUtils.formatBirr(profileSummary.dailyPayment),
                                containerColor = SoftOliveSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_daily_payment_tile")
                            )
                            StatTileCard(
                                label = "ዝተኣከበ ብር",
                                value = FormatUtils.formatBirr(profileSummary.totalCollected),
                                valueColor = DarkGreenPrimary,
                                containerColor = SoftGreenContainer.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_total_collected_tile")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTileCard(
                                label = "ዝተኸፈለ መዓልቲ",
                                value = FormatUtils.formatDays(profileSummary.paidDays),
                                containerColor = SoftOliveSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_paid_days_tile")
                            )
                            StatTileCard(
                                label = "ግልጋሎት ክፍሊት (${profileSummary.serviceFeeCycles} መዓልቲ)",
                                value = FormatUtils.formatBirr(profileSummary.serviceFee),
                                valueColor = if (profileSummary.serviceFeeCycles > 0) ServiceFeeBlue else DarkGreenDeep,
                                containerColor = GoldContainer.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_service_fee_tile")
                            )
                        }

                        StatTileCard(
                            label = "መጠን ብር ዝወሰዶ",
                            value = FormatUtils.formatBirr(profileSummary.netAmountTaken),
                            containerColor = SoftOliveSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_amount_taken_tile")
                        )

                        Text(
                            text = "ግልጋሎት ክፍሊት፡ በቢ 30 መዓልቲ 1 መዓልቲ (መ-1፣ መ-31፣ መ-61...)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (canEditMemberAdmin) {
                            OutlinedButton(
                                onClick = { showTakenFeeDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("edit_taken_fee_button")
                            ) {
                                Icon(
                                    imageVector = EqubIcons.AccountBalanceWallet,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("ዝወሰዶ ብር ኣስተኻኽል")
                            }
                        }
                    }
                }
            }

            // 1-Year (365-Day) Calendar Header + Quick Pay Next Empty Day Button + Style Toggle
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "መዝገብ 1 ዓመት (${member.paidDaysCount}/${EqubMember.CYCLE_DAYS})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    isReadOnly -> "ዝተኸፈሉ መዓልታት ብነጥቢ ይረኣዩ"
                                    isCashierMode -> "ንምኽፋል ኣብ ዘይተኸፈለ መዓልቲ ጠውቑ (Long press ንብሓንሳብ)"
                                    else -> "ንምምዝጋብ ጠውቑ • ነዊሕ ጠዊቕኩም (Long press) ብሓንሳብ ክፈሉ"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!isReadOnly) {
                            val nextDay = member.nextEmptyDay()
                            val alreadyPaidNext = isCashierMode && (member.days[nextDay] ?: 0L) > 0L
                            Button(
                                onClick = {
                                    selectedCalendarDay = nextDay
                                    if (!alreadyPaidNext) {
                                        selectedDayForEdit = nextDay
                                    }
                                },
                                enabled = !alreadyPaidNext,
                                colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("profile_next_day_button")
                            ) {
                                Text("መዓልቲ $nextDay ክፈል")
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = useCalendarStyle,
                            onClick = { useCalendarStyle = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = EqubIcons.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("ዓውደ ኣዋርሕ", fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DarkGreenPrimary,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("calendar_style_toggle")
                        )
                        FilterChip(
                            selected = !useCalendarStyle,
                            onClick = { useCalendarStyle = false },
                            leadingIcon = {
                                Icon(
                                    imageVector = EqubIcons.GridView,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("ሰንጠረዥ 1–${EqubMember.CYCLE_DAYS}", fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DarkGreenPrimary,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("grid_style_toggle")
                        )
                    }
                }
            }

            if (!isReadOnly && multiSelectedDays.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_selection_action_card"),
                        colors = CardDefaults.cardColors(containerColor = GoldContainer),
                        border = BorderStroke(1.5.dp, GoldHighlight),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${multiSelectedDays.size} መዓልታት ተመሪፆም",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = DarkGreenDeep
                                    )
                                    Text(
                                        text = "ድምር (1x): ${FormatUtils.formatBirr(multiSelectedDays.size * member.dailyRate)} • ተወሳኺ መዓልቲ ጠውቑ",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkGreenDeep
                                    )
                                }
                                TextButton(
                                    onClick = { multiSelectedDays = emptySet() },
                                    modifier = Modifier.testTag("batch_pay_clear_button")
                                ) {
                                    Text("ስረዝ", color = NegativeRed, fontWeight = FontWeight.Bold)
                                }
                            }
                            Button(
                                onClick = { showBatchPaymentDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("batch_pay_confirm_button")
                            ) {
                                Text("ብሓንሳብ ክፈል (${multiSelectedDays.size} መዓልታት)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (useCalendarStyle) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EthiopianEqubCalendar(
                        member = member,
                        selectedEqubDay = selectedCalendarDay,
                        isReadOnly = isReadOnly,
                        isCashierMode = isCashierMode,
                        multiSelectedDays = multiSelectedDays,
                        onSelectEqubDay = { day -> selectedCalendarDay = day },
                        onPayOrEditEqubDay = { day ->
                            selectedCalendarDay = day
                            val existing = member.days[day] ?: 0L
                            if (!(isCashierMode && existing > 0L)) {
                                selectedDayForEdit = day
                            }
                        },
                        onLongPressEqubDay = toggleMultiDaySelection,
                        onToggleMultiDay = toggleMultiDaySelection
                    )
                }
            } else {
                // Optional 1..365 Overview Grid
                items(allDays, key = { it }) { day ->
                    val paidAmount = member.days[day] ?: 0L
                    val isPaid = paidAmount > 0L
                    val isMultiSelected = day in multiSelectedDays
                    val lockedForCashier = isCashierMode && isPaid
                    val daySnapshot = remember(member, day) {
                        if (isPaid) member.computeDaySnapshot(day) else null
                    }
                    val isServiceFeeDay = daySnapshot?.isServiceFeeDay == true
                    val cellBg = when {
                        isMultiSelected -> GoldContainer
                        isPaid -> SoftGreenContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val cellBorderColor = when {
                        isMultiSelected -> GoldHighlight
                        isServiceFeeDay -> ServiceFeeBlue
                        isPaid -> DarkGreenPrimary
                        else -> CardOutline
                    }
                    val cellModifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cellBg)
                        .border(
                            width = if (isPaid || isMultiSelected) 2.dp else 1.dp,
                            color = cellBorderColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .let { base ->
                            if (!isReadOnly && !lockedForCashier) {
                                base.combinedClickable(
                                    onClick = {
                                        selectedCalendarDay = day
                                        if (multiSelectedDays.isNotEmpty()) {
                                            toggleMultiDaySelection(day)
                                        } else {
                                            selectedDayForEdit = day
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedCalendarDay = day
                                        toggleMultiDaySelection(day)
                                    }
                                )
                            } else if (isPaid) {
                                base.combinedClickable(
                                    onClick = {
                                        selectedCalendarDay = day
                                        selectedDayForDetail = day
                                    },
                                    onLongClick = null
                                )
                            } else {
                                base
                            }
                        }
                        .testTag("day_cell_$day")

                    Column(
                        modifier = cellModifier.padding(horizontal = 3.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (isMultiSelected) "✓ መ-$day" else "መ-$day",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isMultiSelected -> DarkGreenDeep
                                isPaid -> DarkGreenPrimary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                        Text(
                            text = if (isPaid) FormatUtils.formatNumber(paidAmount) else "—",
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (isPaid) FontWeight.Bold else FontWeight.Normal,
                            color = if (isPaid) DarkGreenDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (daySnapshot != null) {
                            if (isServiceFeeDay) {
                                Text(
                                    text = "ግልጋሎት ክፍሊት",
                                    fontSize = 7.5.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ServiceFeeBlue,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("day_cell_service_fee_label_$day")
                                )
                            }
                            val snapBalanceColor = when {
                                daySnapshot.summary.balance > 0L -> PositiveGreen
                                daySnapshot.summary.balance < 0L -> NegativeRed
                                else -> NeutralBalanceDark
                            }
                            val snapDaysColor = when {
                                daySnapshot.cellDays > 0.004 -> PositiveGreen
                                daySnapshot.cellDays < -0.004 -> NegativeRed
                                else -> NeutralBalanceDark
                            }
                            Text(
                                text = FormatUtils.formatSignedNumber(
                                    daySnapshot.summary.balance,
                                    showPlusSign = true
                                ),
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = snapBalanceColor,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("day_cell_balance_$day")
                            )
                            Text(
                                text = FormatUtils.formatDaysShort(
                                    daySnapshot.cellDays,
                                    showPlusSign = true
                                ),
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = snapDaysColor,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("day_cell_days_$day")
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                DeveloperInfoCard(modifier = Modifier.padding(top = 6.dp))
            }
        }
    }

    if (!isReadOnly) {
        selectedDayForEdit?.let { day ->
            DayPaymentDialog(
                member = member,
                day = day,
                isCashierMode = isCashierMode,
                onDismiss = { selectedDayForEdit = null },
                onSave = { amount ->
                    onUpdateDayPayment(day, amount)
                    selectedDayForEdit = null
                }
            )
        }
    }

    selectedDayForDetail?.let { day ->
        DayDetailReadOnlyDialog(
            member = member,
            day = day,
            onDismiss = { selectedDayForDetail = null }
        )
    }

    if (!isReadOnly && showBatchPaymentDialog && multiSelectedDays.isNotEmpty()) {
        BatchDayPaymentDialog(
            member = member,
            selectedDays = multiSelectedDays.toList(),
            isCashierMode = isCashierMode,
            onDismiss = { showBatchPaymentDialog = false },
            onSave = { perDayAmount ->
                onUpdateMultiDayPayment(multiSelectedDays, perDayAmount)
                showBatchPaymentDialog = false
                multiSelectedDays = emptySet()
            }
        )
    }

    if (canEditMemberAdmin && showTakenFeeDialog) {
        EditTakenAndFeeDialog(
            member = member,
            onDismiss = { showTakenFeeDialog = false },
            onSave = { taken, fee ->
                onUpdateTakenAndFee(taken, fee)
                showTakenFeeDialog = false
            }
        )
    }

    if (canEditMemberAdmin && showEditMemberDialog) {
        MemberFormDialog(
            title = "ሓበሬታ ኣባል ኣመሓይሽ",
            initialSerial = member.serial,
            initialName = member.name,
            initialMemberId = member.memberId,
            initialPhone = member.phone,
            initialDailyRate = member.dailyRate,
            initialTaken = member.taken,
            initialServiceFee = profileSummary.serviceFee,
            autoServiceFee = true,
            onDismiss = { showEditMemberDialog = false },
            onConfirm = { serial, name, mId, phone, rate, taken, fee ->
                onUpdateMemberInfo(serial, name, mId, phone, rate, taken, fee)
                showEditMemberDialog = false
            }
        )
    }

    if (canEditMemberAdmin && showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("ኣባል ይሰረዝ ድዩ?", fontWeight = FontWeight.Bold) },
            text = { Text("${member.name} (${member.memberId}) ካብ መዝገብ ንሓዋሩ ክስረዝ እዩ።") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteMember()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NegativeRed),
                    modifier = Modifier.testTag("confirm_delete_member_button")
                ) {
                    Text("እወ፣ ሰርዝ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("ስረዝ")
                }
            }
        )
    }
}
