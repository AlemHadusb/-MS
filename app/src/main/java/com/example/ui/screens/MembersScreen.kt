package com.example.ui.screens

import com.example.ui.theme.EqubIcons

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EqubMember
import com.example.data.model.MemberFilter
import com.example.data.model.PaymentLog
import com.example.data.model.TodayPaymentFilter
import com.example.security.FormatUtils
import com.example.ui.components.BalanceText
import com.example.ui.components.BatchMembersDailyActionBar
import com.example.ui.components.BatchMembersDailyPaymentDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.balanceContainerColor
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.NegativeRedContainer
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PositiveGreenContainer
import com.example.ui.theme.SoftGreenContainer

@Composable
fun MembersScreen(
    allMembers: List<EqubMember>,
    filteredMembers: List<EqubMember>,
    searchQuery: String,
    activeFilter: MemberFilter,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (MemberFilter) -> Unit,
    onMemberClick: (Long) -> Unit,
    onAddMemberClick: () -> Unit,
    showAddMemberFab: Boolean = true,
    showHeader: Boolean = true,
    todayPaymentFilter: TodayPaymentFilter = TodayPaymentFilter.ALL,
    onTodayPaymentFilterChange: ((TodayPaymentFilter) -> Unit)? = null,
    paymentLogs: List<PaymentLog> = emptyList(),
    onBatchPayMembers: ((Set<Long>, () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var selectedMemberIds by remember { mutableStateOf(setOf<Long>()) }
    var showBatchPayDialog by remember { mutableStateOf(false) }

    LaunchedEffect(allMembers) {
        val validIds = allMembers.map { it.id }.toSet()
        if (selectedMemberIds.any { it !in validIds }) {
            selectedMemberIds = selectedMemberIds.filterTo(mutableSetOf()) { it in validIds }
        }
    }

    val isSelectionMode = onBatchPayMembers != null && selectedMemberIds.isNotEmpty()
    val selectedMembers = remember(allMembers, selectedMemberIds) {
        allMembers.filter { it.id in selectedMemberIds }
    }

    BackHandler(enabled = isSelectionMode) {
        selectedMemberIds = emptySet()
    }

    fun toggleMemberSelection(memberId: Long) {
        selectedMemberIds = if (memberId in selectedMemberIds) {
            selectedMemberIds - memberId
        } else {
            selectedMemberIds + memberId
        }
    }

    val allCount = allMembers.size
    val negativeCount = allMembers.count { it.balance < 0L }
    val positiveCount = allMembers.count { it.balance > 0L }
    val zeroCount = allMembers.count { it.balance == 0L }
    val filteredTotalBalance = filteredMembers.sumOf { it.balance }

    val nowMillis = remember(allMembers, paymentLogs) { System.currentTimeMillis() }
    val paidTodayCount = remember(allMembers, paymentLogs, nowMillis) {
        allMembers.count { it.hasPaidToday(nowMillis, paymentLogs) }
    }
    val unpaidTodayCount = remember(allMembers, paymentLogs, nowMillis) {
        allMembers.count { !it.hasPaidToday(nowMillis, paymentLogs) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (showHeader) 12.dp else 8.dp,
                bottom = when {
                    isSelectionMode -> 136.dp
                    showAddMemberFab -> 88.dp
                    else -> 16.dp
                }
            ),
            verticalArrangement = Arrangement.spacedBy(if (showHeader) 10.dp else 8.dp)
        ) {
            if (showHeader) {
                item(key = "members_header") {
                    SectionHeader(
                        title = "ኣባላት ዕቁብ",
                        subtitle = if (onBatchPayMembers != null) {
                            "ብሽም፣ ስልኪ ወይ መፍለይ ቁፅሪ ድለዩ • ብምንዋሕ (Long press) ብሓንሳብ ክፈሉ"
                        } else {
                            "ብሽም፣ ስልኪ ወይ መፍለይ ቁፅሪ ድለዩ"
                        }
                    )
                }
            }

            item(key = "members_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("ሽም፣ ስልኪ ወይ መፍለይ ቁፅሪ ድለ...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = "ድለ")
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "ኣፅሪ")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("members_search_input")
                )
            }

            // Four balance filter chips with live member counts (scrolls upward with list)
            item(key = "members_balance_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeFilter == MemberFilter.ALL,
                        onClick = { onFilterChange(MemberFilter.ALL) },
                        label = { Text("ኩሎም ($allCount)", fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DarkGreenPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("filter_chip_all")
                    )

                    FilterChip(
                        selected = activeFilter == MemberFilter.NEGATIVE,
                        onClick = { onFilterChange(MemberFilter.NEGATIVE) },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("ኣሉታ (<0)", fontWeight = FontWeight.SemiBold)
                                Badge(
                                    containerColor = if (activeFilter == MemberFilter.NEGATIVE) Color.White else NegativeRed,
                                    contentColor = if (activeFilter == MemberFilter.NEGATIVE) NegativeRed else Color.White
                                ) {
                                    Text(negativeCount.toString())
                                }
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = NegativeRedContainer.copy(alpha = 0.65f),
                            labelColor = NegativeRed,
                            selectedContainerColor = NegativeRed,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("filter_chip_negative")
                    )

                    FilterChip(
                        selected = activeFilter == MemberFilter.POSITIVE,
                        onClick = { onFilterChange(MemberFilter.POSITIVE) },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("ኣወንታ (>0)", fontWeight = FontWeight.SemiBold)
                                Badge(
                                    containerColor = if (activeFilter == MemberFilter.POSITIVE) Color.White else PositiveGreen,
                                    contentColor = if (activeFilter == MemberFilter.POSITIVE) PositiveGreen else Color.White
                                ) {
                                    Text(positiveCount.toString())
                                }
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = PositiveGreenContainer.copy(alpha = 0.8f),
                            labelColor = PositiveGreen,
                            selectedContainerColor = PositiveGreen,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("filter_chip_positive")
                    )

                    FilterChip(
                        selected = activeFilter == MemberFilter.ZERO,
                        onClick = { onFilterChange(MemberFilter.ZERO) },
                        label = { Text("ዜሮ (=0) ($zeroCount)", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("filter_chip_zero")
                    )
                }
            }

            // Compact summary strip showing filtered Balance AND (in Cashier/User view) Red/Green Today Paid/Unpaid filter pills
            item(key = "members_summary_strip") {
                Surface(
                    color = balanceContainerColor(filteredTotalBalance),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CardOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (onTodayPaymentFilterChange != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = "ድምር Balance (${filteredMembers.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                BalanceText(
                                    balance = filteredTotalBalance,
                                    fontSize = 15.sp,
                                    showPlusSign = true,
                                    modifier = Modifier.testTag("filtered_total_balance")
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TodayStatusFilterPill(
                                    label = "ሎሚ ዝኸፈሉ",
                                    count = paidTodayCount,
                                    selected = todayPaymentFilter == TodayPaymentFilter.PAID_TODAY,
                                    accentColor = PositiveGreen,
                                    containerColor = PositiveGreenContainer,
                                    onClick = { onTodayPaymentFilterChange(TodayPaymentFilter.PAID_TODAY) },
                                    testTag = "filter_chip_paid_today"
                                )
                                TodayStatusFilterPill(
                                    label = "ሎሚ ዘይከፈሉ",
                                    count = unpaidTodayCount,
                                    selected = todayPaymentFilter == TodayPaymentFilter.UNPAID_TODAY,
                                    accentColor = NegativeRed,
                                    containerColor = NegativeRedContainer,
                                    onClick = { onTodayPaymentFilterChange(TodayPaymentFilter.UNPAID_TODAY) },
                                    testTag = "filter_chip_unpaid_today"
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ድምር Balance (${filteredMembers.size} ኣባላት)፡",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            BalanceText(
                                balance = filteredTotalBalance,
                                fontSize = 16.sp,
                                showPlusSign = true,
                                modifier = Modifier.testTag("filtered_total_balance")
                            )
                        }
                    }
                }
            }

            if (filteredMembers.isEmpty()) {
                item(key = "members_empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = EqubIcons.PersonSearch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = when {
                                    todayPaymentFilter == TodayPaymentFilter.PAID_TODAY -> "ሎማዓንቲ ዝኸፈለ ኣባል የለን"
                                    todayPaymentFilter == TodayPaymentFilter.UNPAID_TODAY -> "ኩሎም ኣባላት ሎማዓንቲ ከፊሎም ኣለዉ"
                                    else -> "ዝተረኸበ ኣባል የለን"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "መድለዪ ወይ መምረፂ (Filter) ቀይርኩም ፈትኑ።",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredMembers, key = { it.id }) { member ->
                    val isSelected = member.id in selectedMemberIds
                    MemberListCard(
                        member = member,
                        showTodayStatusDot = onTodayPaymentFilterChange != null,
                        paidToday = member.hasPaidToday(nowMillis, paymentLogs),
                        compact = !showHeader,
                        isSelectionMode = isSelectionMode,
                        isSelected = isSelected,
                        onClick = {
                            if (isSelectionMode) {
                                toggleMemberSelection(member.id)
                            } else {
                                onMemberClick(member.id)
                            }
                        },
                        onLongClick = if (onBatchPayMembers != null) {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                toggleMemberSelection(member.id)
                            }
                        } else {
                            null
                        }
                    )
                }
            }
        }

        if (showAddMemberFab && !isSelectionMode) {
            FloatingActionButton(
                onClick = onAddMemberClick,
                containerColor = DarkGreenPrimary,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_member_fab")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "ሓድሽ ኣባል ወስኽ")
            }
        }

        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            BatchMembersDailyActionBar(
                selectedMembers = selectedMembers,
                totalVisibleCount = filteredMembers.size,
                onSelectAllVisible = {
                    selectedMemberIds = selectedMemberIds + filteredMembers.map { it.id }
                },
                onClearSelection = { selectedMemberIds = emptySet() },
                onPaySelectedClick = { showBatchPayDialog = true }
            )
        }
    }

    if (showBatchPayDialog && selectedMembers.isNotEmpty()) {
        BatchMembersDailyPaymentDialog(
            selectedMembers = selectedMembers,
            paymentLogs = paymentLogs,
            onDismiss = { showBatchPayDialog = false },
            onConfirm = { payableIds ->
                onBatchPayMembers?.invoke(payableIds) {
                    showBatchPayDialog = false
                    selectedMemberIds = emptySet()
                }
            }
        )
    }
}

@Composable
private fun TodayStatusFilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    accentColor: Color,
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accentColor else containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, accentColor.copy(alpha = if (selected) 1f else 0.55f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (selected) Color.White else accentColor,
                        shape = CircleShape
                    )
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else accentColor,
                maxLines = 1,
                softWrap = false
            )
            Surface(
                shape = CircleShape,
                color = if (selected) Color.White else accentColor
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) accentColor else Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemberListCard(
    member: EqubMember,
    showTodayStatusDot: Boolean = false,
    paidToday: Boolean = false,
    compact: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val cardShape = RoundedCornerShape(16.dp)
    val clickModifier = if (onLongClick != null) {
        Modifier
            .clip(cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    } else {
        Modifier
            .clip(cardShape)
            .clickable(onClick = onClick)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickModifier)
            .testTag("member_card_${member.memberId}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                SoftGreenContainer.copy(alpha = 0.78f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) DarkGreenPrimary else CardOutline
        ),
        shape = cardShape,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = if (isSelected) DarkGreenPrimary else SoftGreenContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "#${member.serial}",
                            color = if (isSelected) Color.White else DarkGreenPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (showTodayStatusDot) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .background(
                                            color = if (paidToday) PositiveGreen else NegativeRed,
                                            shape = CircleShape
                                        )
                                        .testTag("member_today_status_dot_${member.memberId}")
                                )
                            }
                        }
                        Text(
                            text = "${member.memberId} • ${member.phone} • ማዓልታዊ ${FormatUtils.formatNumber(member.dailyRate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                when {
                    isSelected -> Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "ተመሪፁ",
                        tint = DarkGreenPrimary,
                        modifier = Modifier.testTag("member_selected_icon_${member.memberId}")
                    )
                    isSelectionMode -> Icon(
                        imageVector = EqubIcons.OutlinedRadioButtonUnchecked,
                        contentDescription = "ንምምራፅ ጠውቑ",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> Icon(
                        imageVector = EqubIcons.ChevronRight,
                        contentDescription = "መዝገብ ክፈት",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ዝተኣከበ: ${FormatUtils.formatBirr(member.collected)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "መዓልቲ: ${member.paidDaysCount}/${EqubMember.CYCLE_DAYS}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BalanceText(balance = member.balance, fontSize = 15.sp)
            }
        }
    }
}

