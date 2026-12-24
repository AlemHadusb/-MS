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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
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
import com.example.data.model.EqubSummary
import com.example.data.model.PaymentLog
import com.example.security.FormatUtils
import com.example.ui.components.BalanceText
import com.example.ui.components.BatchMembersDailyActionBar
import com.example.ui.components.BatchMembersDailyPaymentDialog
import com.example.ui.components.ConnectivityPill
import com.example.ui.components.RaayLogoAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatTileCard
import com.example.ui.components.balanceContainerColor
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.SoftGreenContainer
import com.example.ui.theme.SoftOliveSurface

@Composable
fun DashboardScreen(
    members: List<EqubMember>,
    summary: EqubSummary,
    isOnline: Boolean,
    isSyncing: Boolean,
    hasWebAppUrl: Boolean,
    lastSyncTimestamp: Long,
    onQuickPaymentClick: () -> Unit,
    onAddMemberClick: () -> Unit,
    onSyncClick: () -> Unit,
    onOpenSettingsForSync: () -> Unit,
    onViewAllMembers: () -> Unit,
    onMemberClick: (Long) -> Unit,
    onLogout: () -> Unit,
    paymentLogs: List<PaymentLog> = emptyList(),
    onBatchPayMembers: ((Set<Long>, () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val haptic = LocalHapticFeedback.current
    var selectedMemberIds by remember { mutableStateOf(setOf<Long>()) }
    var showBatchPayDialog by remember { mutableStateOf(false) }

    LaunchedEffect(members) {
        val validIds = members.map { it.id }.toSet()
        if (selectedMemberIds.any { it !in validIds }) {
            selectedMemberIds = selectedMemberIds.filterTo(mutableSetOf()) { it in validIds }
        }
    }

    val isSelectionMode = onBatchPayMembers != null && selectedMemberIds.isNotEmpty()
    val previewMembers = remember(members) { members.take(5) }
    val selectedMembers = remember(members, selectedMemberIds) {
        members.filter { it.id in selectedMemberIds }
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

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = if (isSelectionMode) 136.dp else 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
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
                        RaayLogoAvatar(size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "እምነት ዕቁብ",
                                style = MaterialTheme.typography.titleLarge,
                                color = DarkGreenPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = EqubIcons.CalendarMonth,
                                    contentDescription = null,
                                    tint = DarkGreenPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = FormatUtils.formatTimestamp(nowMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        ConnectivityPill(isOnline = isOnline, compact = true)
                        IconButton(
                            onClick = {
                                if (hasWebAppUrl) onSyncClick() else onOpenSettingsForSync()
                            },
                            enabled = !isSyncing && (!hasWebAppUrl || isOnline),
                            modifier = Modifier.testTag("dashboard_header_sync_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = DarkGreenPrimary,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                val syncTint = when {
                                    !isOnline -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    hasWebAppUrl && lastSyncTimestamp > 0L -> DarkGreenPrimary
                                    hasWebAppUrl -> com.example.ui.theme.GoldDeep
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Icon(
                                    imageVector = EqubIcons.Sync,
                                    contentDescription = if (hasWebAppUrl) "ምስ Google Sheet ኣመሳስል" else "ናይ Sync URL ኣእቱ",
                                    tint = syncTint
                                )
                            }
                        }
                        IconButton(
                            onClick = onLogout,
                            modifier = Modifier.testTag("dashboard_logout_button")
                        ) {
                            Icon(
                                imageVector = EqubIcons.Logout,
                                contentDescription = "ውፃእ",
                                tint = DarkGreenPrimary
                            )
                        }
                    }
                }
            }

            // Hero Total Balance Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, DarkGreenPrimary.copy(alpha = 0.2f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ጠቕላላ Balance ብር",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                color = GoldContainer,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${summary.totalMembers} ኣባላት",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DarkGreenDeep,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(
                            color = balanceContainerColor(summary.netBalance),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                BalanceText(
                                    balance = summary.netBalance,
                                    fontSize = 26.sp,
                                    showPlusSign = true,
                                    modifier = Modifier.testTag("dashboard_net_balance")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatTileCard(
                                label = "ግልጋሎት ክፍሊት",
                                value = FormatUtils.formatBirr(summary.totalServiceFee),
                                containerColor = SoftOliveSurface,
                                modifier = Modifier.weight(1f)
                            )
                            StatTileCard(
                                label = "ማዓልታዊ ኣታዊ (ሎማዓንቲ)",
                                value = FormatUtils.formatBirr(summary.todayIncome),
                                valueColor = DarkGreenPrimary,
                                containerColor = SoftGreenContainer.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_daily_income_sum")
                            )
                        }

                        Text(
                            text = "መወዳእታ ምምስሳል፡ ${FormatUtils.formatTimestamp(lastSyncTimestamp)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onQuickPaymentClick,
                        colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("dashboard_quick_payment_button")
                    ) {
                        Icon(
                            imageVector = EqubIcons.AddCard,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "ቅልጡፍ ክፍሊት",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onAddMemberClick,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, DarkGreenPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("dashboard_add_member_button")
                    ) {
                        Icon(
                            imageVector = EqubIcons.GroupAdd,
                            contentDescription = null,
                            tint = DarkGreenPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "ሓድሽ ኣባል",
                            color = DarkGreenPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Members preview
            item {
                SectionHeader(
                    title = "ኣባላት ዕቁብ",
                    subtitle = if (onBatchPayMembers != null) {
                        "ዝርዝር ንምርኣይ ጠውቑ • ብምንዋሕ (Long press) ብሓንሳብ ክፈሉ"
                    } else {
                        "ዝርዝር ክፍሊት ንምርኣይ ኣብ ሽም ኣባል ጠውቑ"
                    },
                    trailing = {
                        TextButton(onClick = onViewAllMembers) {
                            Text("ኩሎም (${members.size})")
                        }
                    }
                )
            }

            items(previewMembers, key = { it.id }) { member ->
                val isSelected = member.id in selectedMemberIds
                DashboardMemberRow(
                    member = member,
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
                totalVisibleCount = previewMembers.size,
                onSelectAllVisible = {
                    selectedMemberIds = selectedMemberIds + previewMembers.map { it.id }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DashboardMemberRow(
    member: EqubMember,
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
            .testTag("dashboard_member_card_${member.memberId}"),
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
        shape = cardShape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${member.serial}. ${member.name}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${member.memberId} • ${member.phone} • ማዓልታዊ ${FormatUtils.formatNumber(member.dailyRate)} • ${member.paidDaysCount}/${EqubMember.CYCLE_DAYS}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BalanceText(balance = member.balance, fontSize = 15.sp)
                when {
                    isSelected -> Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "ተመሪፁ",
                        tint = DarkGreenPrimary,
                        modifier = Modifier.testTag("dashboard_member_selected_icon_${member.memberId}")
                    )
                    isSelectionMode -> Icon(
                        imageVector = EqubIcons.OutlinedRadioButtonUnchecked,
                        contentDescription = "ንምምራፅ ጠውቑ",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> Icon(
                        imageVector = EqubIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
