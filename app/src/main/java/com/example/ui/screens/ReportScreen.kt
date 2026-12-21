package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.EqubSummary
import com.example.data.model.MemberFilter
import com.example.data.model.PaymentLog
import com.example.security.FormatUtils
import com.example.ui.components.BalanceText
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTileCard
import com.example.ui.components.balanceContainerColor
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.NegativeRedContainer
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PositiveGreenContainer
import com.example.ui.theme.SoftGreenContainer
import com.example.ui.theme.SoftOliveSurface
import com.example.ui.viewmodel.EqubViewModel

@Composable
fun ReportScreen(
    members: List<EqubMember>,
    summary: EqubSummary,
    cashiers: List<EqubCashier> = emptyList(),
    paymentLogs: List<PaymentLog> = emptyList(),
    selectedCollectorFilter: String = EqubViewModel.COLLECTOR_FILTER_ALL,
    onCollectorFilterChange: (String) -> Unit = {},
    onExportXlsxClick: (MemberFilter) -> Unit,
    onExportCsvClick: () -> Unit,
    onMemberClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val nowMillis = remember { System.currentTimeMillis() }
    val collectorSummaries = remember(cashiers, paymentLogs, nowMillis) {
        EqubViewModel.computeTodayCollectorSummaries(cashiers, paymentLogs, nowMillis)
    }
    val todayLogs = remember(paymentLogs, nowMillis) {
        paymentLogs.filter { FormatUtils.isSameCalendarDay(it.timestamp, nowMillis) }
    }
    val normalizedCollectorFilter = selectedCollectorFilter.trim().uppercase()
    val filteredTodayLogs = remember(todayLogs, normalizedCollectorFilter) {
        todayLogs.filter { EqubViewModel.matchesCollectorFilter(it, normalizedCollectorFilter) }
    }
    val filteredTodayTotal = remember(filteredTodayLogs) { filteredTodayLogs.sumOf { it.amount } }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "ፀብፃብን ሪፖርትን",
                    subtitle = "ሓፈሻዊ ሕሳብ 1 ዓመት (365 መዓልቲ) ዕቁብ"
                )
            }

            // Net Balance Hero Card
            item {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = balanceContainerColor(summary.netBalance),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Balance ብር (ጠቕላላ)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                BalanceText(
                                    balance = summary.netBalance,
                                    fontSize = 22.sp,
                                    showPlusSign = true,
                                    modifier = Modifier.testTag("report_net_balance")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTileCard(
                                label = "በዝሒ ኣባል ዕቁብ",
                                value = "${summary.totalMembers} ኣባላት",
                                containerColor = SoftOliveSurface,
                                modifier = Modifier.weight(1f)
                            )
                            StatTileCard(
                                label = "ማዓልታዊ ኣታዊ (ሎማዓንቲ)",
                                value = FormatUtils.formatBirr(summary.todayIncome),
                                valueColor = DarkGreenPrimary,
                                containerColor = SoftGreenContainer.copy(alpha = 0.6f),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTileCard(
                                label = "ዝተኣከበ ብር",
                                value = FormatUtils.formatBirr(summary.totalCollected),
                                valueColor = DarkGreenPrimary,
                                containerColor = SoftGreenContainer.copy(alpha = 0.6f),
                                modifier = Modifier.weight(1f)
                            )
                            StatTileCard(
                                label = "መጠን ብር ዝወሰዶ",
                                value = FormatUtils.formatBirr(summary.totalTaken),
                                containerColor = SoftOliveSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTileCard(
                                label = "ግልጋሎት ክፍሊት",
                                value = FormatUtils.formatBirr(summary.totalServiceFee),
                                containerColor = SoftOliveSurface,
                                modifier = Modifier.weight(1f)
                            )
                            StatTileCard(
                                label = "ዕለት (ኢትዮጵያ)",
                                value = FormatUtils.formatEthiopianDate(nowMillis),
                                containerColor = SoftOliveSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTileCard(
                                label = "ኣሉታ (<0)",
                                value = "${summary.negativeCount}",
                                valueColor = NegativeRed,
                                containerColor = NegativeRedContainer.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f)
                            )
                            StatTileCard(
                                label = "ኣወንታ (>0)",
                                value = "${summary.positiveCount}",
                                valueColor = PositiveGreen,
                                containerColor = PositiveGreenContainer.copy(alpha = 0.7f),
                                modifier = Modifier.weight(1f)
                            )
                            StatTileCard(
                                label = "ዜሮ (=0)",
                                value = "${summary.zeroCount}",
                                containerColor = SoftOliveSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Today's Collection by Cashiers (C001 / C002 / Admin Filter)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_cashier_filter_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, DarkGreenPrimary.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PointOfSale,
                                contentDescription = null,
                                tint = DarkGreenPrimary
                            )
                            Column {
                                Text(
                                    text = "ሎማዓንቲ ብካሸራት ዝተኣከበ (C001 / C002)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ነፍሲ ወከፍ ካሸር ሎማዓንቲ ክንደይ ብር ከም ዝኣከበ ብፊልተር ርኣዩ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Filter Chips: All, Registered Cashiers (C001, C002...), Admin
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = normalizedCollectorFilter == EqubViewModel.COLLECTOR_FILTER_ALL,
                                onClick = { onCollectorFilterChange(EqubViewModel.COLLECTOR_FILTER_ALL) },
                                label = {
                                    Text("ኩሎም (${todayLogs.size})", fontWeight = FontWeight.SemiBold)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DarkGreenPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("report_collector_chip_all")
                            )

                            collectorSummaries.forEach { collector ->
                                val selected = normalizedCollectorFilter == collector.username.uppercase()
                                val chipLabel = if (collector.role == "ADMIN") {
                                    "ኣመሓዳሪ (${collector.todayPaymentCount})"
                                } else {
                                    "${collector.username} • ${collector.displayName}"
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { onCollectorFilterChange(collector.username) },
                                    label = {
                                        Text(chipLabel, fontWeight = FontWeight.SemiBold)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SoftOliveSurface,
                                        selectedContainerColor = DarkGreenDeep,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("report_collector_chip_${collector.username}")
                                )
                            }
                        }

                        // Per-Cashier Today Collection Summary Tiles
                        if (collectorSummaries.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                collectorSummaries.forEach { collector ->
                                    val isSelected = normalizedCollectorFilter == collector.username.uppercase()
                                    val labelTitle = if (collector.role == "ADMIN") {
                                        "ኣመሓዳሪ"
                                    } else {
                                        "${collector.username} — ${collector.displayName}"
                                    }
                                    Surface(
                                        color = if (isSelected) SoftGreenContainer else SoftOliveSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) DarkGreenPrimary else CardOutline
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onCollectorFilterChange(collector.username) }
                                            .testTag("report_cashier_summary_row_${collector.username}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = labelTitle,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${collector.todayPaymentCount} ክፍሊት ሎማዓንቲ",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = FormatUtils.formatBirr(collector.todayAmount),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkGreenPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Highlighted Total for Active Cashier Filter + Itemized Today Logs
                        Surface(
                            color = SoftGreenContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DarkGreenPrimary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ድምር ሎማዓንቲ (${filteredTodayLogs.size} ክፍሊት)፡",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DarkGreenDeep,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = FormatUtils.formatBirr(filteredTodayTotal),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DarkGreenPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("report_collector_filtered_total")
                                )
                            }
                        }

                        if (filteredTodayLogs.isEmpty()) {
                            Text(
                                text = "ሎማዓንቲ በዚ መምረፂ ዝተመዝገበ ክፍሊት የለን።",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                filteredTodayLogs.take(25).forEach { log ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CardOutline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onMemberClick(log.memberDbId) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${log.memberName} (${log.memberId}) • መ-${log.day}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${log.collectorUsername} (${log.collectorName}) • ${FormatUtils.formatEthiopianTime(log.timestamp)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = FormatUtils.formatBirr(log.amount),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkGreenPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Export .xlsx for All, Negative, Positive, Zero + CSV backup
            item {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.TableChart,
                                contentDescription = null,
                                tint = DarkGreenPrimary
                            )
                            Column {
                                Text(
                                    text = "ናብ Excel (.xlsx) ኣውፅእ",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ኩሎም፣ ኣሉታ፣ ኣወንታ ወይ ዜሮ ዘለዎም ኣባላት ብ.xlsx ፋይል ኣውፅኡ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onExportXlsxClick(MemberFilter.ALL) },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("report_export_xlsx_all")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("ኩሎም .xlsx (${summary.totalMembers})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = { onExportXlsxClick(MemberFilter.NEGATIVE) },
                                border = BorderStroke(1.dp, NegativeRed.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NegativeRed),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("report_export_xlsx_negative")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("ኣሉታ .xlsx (${summary.negativeCount})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onExportXlsxClick(MemberFilter.POSITIVE) },
                                border = BorderStroke(1.dp, PositiveGreen.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PositiveGreen),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("report_export_xlsx_positive")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("ኣወንታ .xlsx (${summary.positiveCount})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = { onExportXlsxClick(MemberFilter.ZERO) },
                                border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.8f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = GoldContainer.copy(alpha = 0.35f),
                                    contentColor = DarkGreenDeep
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("report_export_xlsx_zero")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("ዜሮ .xlsx (${summary.zeroCount})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        OutlinedButton(
                            onClick = onExportCsvClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("ናብ CSV ኣውፅእ", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "ዝርዝር ፀብፃብ ኣባላት",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(members, key = { it.id }) { member ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMemberClick(member.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CardOutline),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${member.serial}. ${member.name} (${member.memberId})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            BalanceText(balance = member.balance, fontSize = 15.sp, showPlusSign = true)
                        }
                        HorizontalDivider(color = CardOutline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ዝተኣከበ: ${FormatUtils.formatNumber(member.collected)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "ዝወሰዶ: ${FormatUtils.formatNumber(member.taken)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "ግልጋሎት: ${FormatUtils.formatNumber(member.serviceFee)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

