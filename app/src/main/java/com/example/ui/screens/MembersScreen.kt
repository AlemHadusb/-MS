package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EqubCashier
import com.example.data.model.EqubMember
import com.example.data.model.MemberFilter
import com.example.data.model.PaymentLog
import com.example.data.model.TodayPaymentFilter
import com.example.security.FormatUtils
import com.example.ui.components.BalanceText
import com.example.ui.components.SectionHeader
import com.example.ui.components.balanceContainerColor
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.NegativeRedContainer
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PositiveGreenContainer
import com.example.ui.theme.SoftGreenContainer
import com.example.ui.theme.SoftOliveSurface
import com.example.ui.viewmodel.EqubViewModel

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
    cashiers: List<EqubCashier> = emptyList(),
    paymentLogs: List<PaymentLog> = emptyList(),
    selectedCollectorFilter: String = EqubViewModel.COLLECTOR_FILTER_ALL,
    onCollectorFilterChange: ((String) -> Unit)? = null,
    onExportXlsx: ((MemberFilter) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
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
    val collectorSummaries = remember(cashiers, paymentLogs, nowMillis) {
        EqubViewModel.computeTodayCollectorSummaries(cashiers, paymentLogs, nowMillis)
    }
    val todayLogs = remember(paymentLogs, nowMillis) {
        paymentLogs.filter { FormatUtils.isSameCalendarDay(it.timestamp, nowMillis) }
    }
    val normalizedCollectorFilter = selectedCollectorFilter.trim().uppercase()
    val isCollectorFiltered = onCollectorFilterChange != null &&
        normalizedCollectorFilter != EqubViewModel.COLLECTOR_FILTER_ALL
    val todayLogsForSelectedCollector = remember(todayLogs, normalizedCollectorFilter, isCollectorFiltered) {
        if (!isCollectorFiltered) {
            todayLogs
        } else {
            todayLogs.filter { EqubViewModel.matchesCollectorFilter(it, normalizedCollectorFilter) }
        }
    }
    val todayTotalForSelectedCollector = remember(todayLogsForSelectedCollector) {
        todayLogsForSelectedCollector.sumOf { it.amount }
    }
    val todayCollectedByMemberForCollector = remember(todayLogsForSelectedCollector, isCollectorFiltered) {
        if (!isCollectorFiltered) {
            emptyMap()
        } else {
            todayLogsForSelectedCollector.groupBy { it.memberDbId }
                .mapValues { (_, list) -> list.sumOf { it.amount } }
        }
    }
    val selectedCollectorSummary = collectorSummaries.firstOrNull {
        it.username.equals(normalizedCollectorFilter, ignoreCase = true)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = if (showHeader) 12.dp else 6.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (showHeader) 10.dp else 7.dp)
            ) {
                if (showHeader) {
                    SectionHeader(
                        title = "ኣባላት ዕቁብ",
                        subtitle = "ብሽም፣ ስልኪ ወይ መፍለይ ቁፅሪ ድለዩ"
                    )
                }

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

                // Four filter chips with live member counts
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

                // Admin 1-tap Export to .xlsx bar for All / Negative / Positive / Zero
                if (onExportXlsx != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        XlsxQuickExportButton(
                            label = "ኩሎም .xlsx",
                            isHighlighted = activeFilter == MemberFilter.ALL,
                            accentColor = DarkGreenPrimary,
                            onClick = { onExportXlsx(MemberFilter.ALL) },
                            testTag = "members_export_xlsx_all"
                        )
                        XlsxQuickExportButton(
                            label = "ኣሉታ .xlsx",
                            isHighlighted = activeFilter == MemberFilter.NEGATIVE,
                            accentColor = NegativeRed,
                            onClick = { onExportXlsx(MemberFilter.NEGATIVE) },
                            testTag = "members_export_xlsx_negative"
                        )
                        XlsxQuickExportButton(
                            label = "ኣወንታ .xlsx",
                            isHighlighted = activeFilter == MemberFilter.POSITIVE,
                            accentColor = PositiveGreen,
                            onClick = { onExportXlsx(MemberFilter.POSITIVE) },
                            testTag = "members_export_xlsx_positive"
                        )
                        XlsxQuickExportButton(
                            label = "ዜሮ .xlsx",
                            isHighlighted = activeFilter == MemberFilter.ZERO,
                            accentColor = DarkGreenDeep,
                            onClick = { onExportXlsx(MemberFilter.ZERO) },
                            testTag = "members_export_xlsx_zero"
                        )
                    }
                }

                // Admin Today Cashier Collection Filter (C001, C002, Admin)
                if (onCollectorFilterChange != null && (collectorSummaries.isNotEmpty() || todayLogs.isNotEmpty())) {
                    val totalTodayAllCollectors = todayLogs.sumOf { it.amount }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !isCollectorFiltered,
                            onClick = { onCollectorFilterChange(EqubViewModel.COLLECTOR_FILTER_ALL) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PointOfSale,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "ሎማዓንቲ ኩሎም (${FormatUtils.formatNumber(totalTodayAllCollectors)} ብር)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DarkGreenPrimary,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("members_collector_chip_all")
                        )

                        collectorSummaries.forEach { collector ->
                            val selected = normalizedCollectorFilter == collector.username.uppercase()
                            val shortCode = if (collector.role == "ADMIN") "ኣመሓዳሪ" else collector.username
                            FilterChip(
                                selected = selected,
                                onClick = { onCollectorFilterChange(collector.username) },
                                label = {
                                    Text(
                                        text = "$shortCode (${FormatUtils.formatNumber(collector.todayAmount)} ብር)",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SoftOliveSurface,
                                    selectedContainerColor = DarkGreenDeep,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("members_collector_chip_${collector.username}")
                            )
                        }
                    }
                }

                // Compact summary strip showing filtered Balance AND (in Cashier/User view) Red/Green Today Paid/Unpaid filter pills
                Surface(
                    color = if (isCollectorFiltered) SoftGreenContainer else balanceContainerColor(filteredTotalBalance),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CardOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (onTodayPaymentFilterChange != null) 10.dp else 14.dp,
                                vertical = if (onTodayPaymentFilterChange != null) 8.dp else 10.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isCollectorFiltered) {
                            val collectorLabel = selectedCollectorSummary?.let {
                                if (it.role == "ADMIN") "ኣመሓዳሪ" else "${it.username} (${it.displayName})"
                            } ?: normalizedCollectorFilter
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ሎማዓንቲ ብ $collectorLabel ዝተኣከበ (${todayLogsForSelectedCollector.size})፡",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DarkGreenDeep,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = FormatUtils.formatBirr(todayTotalForSelectedCollector),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DarkGreenPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("members_selected_collector_today_total")
                                )
                            }
                        }

                        if (onTodayPaymentFilterChange != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                modifier = Modifier.fillMaxWidth(),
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
            }

            if (filteredMembers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonSearch,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = when {
                                isCollectorFiltered -> "ሎማዓንቲ በዚ ካሸር ዝተኸፈለ ክፍሊት የለን"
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
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (showHeader) 0.dp else 2.dp,
                        bottom = if (showAddMemberFab) 88.dp else 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (showHeader) 10.dp else 8.dp)
                ) {
                    items(filteredMembers, key = { it.id }) { member ->
                        MemberListCard(
                            member = member,
                            collectedTodayBySelectedCollector = todayCollectedByMemberForCollector[member.id],
                            showTodayStatusDot = onTodayPaymentFilterChange != null,
                            paidToday = member.hasPaidToday(nowMillis, paymentLogs),
                            compact = !showHeader,
                            onClick = { onMemberClick(member.id) }
                        )
                    }
                }
            }
        }

        if (showAddMemberFab) {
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
    }
}

@Composable
private fun XlsxQuickExportButton(
    label: String,
    isHighlighted: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = accentColor.copy(alpha = if (isHighlighted) 0.9f else 0.45f)
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isHighlighted) accentColor.copy(alpha = 0.10f) else Color.Transparent,
            contentColor = accentColor
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Default.Download,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.size(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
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

@Composable
private fun MemberListCard(
    member: EqubMember,
    collectedTodayBySelectedCollector: Long? = null,
    showTodayStatusDot: Boolean = false,
    paidToday: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("member_card_${member.memberId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CardOutline),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                        color = SoftGreenContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "#${member.serial}",
                            color = DarkGreenPrimary,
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
                            text = "${member.memberId} • ${member.phone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "መዝገብ ክፈት",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (collectedTodayBySelectedCollector != null && collectedTodayBySelectedCollector > 0L) {
                Surface(
                    color = SoftGreenContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "ሎማዓንቲ በዚ ካሸር፡ ${FormatUtils.formatBirr(collectedTodayBySelectedCollector)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = DarkGreenPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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

