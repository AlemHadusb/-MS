package com.example.ui.screens

import com.example.ui.theme.EqubIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EqubMember
import com.example.data.model.MemberFilter
import com.example.data.model.PaymentLog
import com.example.data.model.TodayPaymentFilter
import com.example.security.FormatUtils
import com.example.ui.components.ConnectivityPill
import com.example.ui.components.RaayLogoAvatar
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.SoftGreenContainer
import com.example.ui.viewmodel.AuthSession

@Composable
fun CashierHomeScreen(
    session: AuthSession.Cashier,
    allMembers: List<EqubMember>,
    filteredMembers: List<EqubMember>,
    paymentLogs: List<PaymentLog>,
    selectedProfileMember: EqubMember?,
    searchQuery: String,
    activeFilter: MemberFilter,
    todayPaymentFilter: TodayPaymentFilter,
    isOnline: Boolean,
    isSyncing: Boolean,
    hasWebAppUrl: Boolean,
    lastSyncTimestamp: Long,
    snackbarHostState: SnackbarHostState,
    onRecordUserActivity: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (MemberFilter) -> Unit,
    onTodayPaymentFilterChange: (TodayPaymentFilter) -> Unit,
    onOpenMemberProfile: (Long) -> Unit,
    onCloseMemberProfile: () -> Unit,
    onSavePayment: (memberDbId: Long, day: Int, amount: Long, onDone: () -> Unit) -> Unit,
    onSaveMultiDayPayment: (memberDbId: Long, days: Set<Int>, perDayAmount: Long, onDone: () -> Unit) -> Unit = { _, _, _, _ -> },
    onSaveBatchMembersDailyPayment: (memberDbIds: Set<Long>, onDone: () -> Unit) -> Unit = { _, _ -> },
    onSyncClick: () -> Unit,
    onLogout: () -> Unit
) {
    val nowMillis = remember(paymentLogs) { System.currentTimeMillis() }
    val todayMyLogs = remember(paymentLogs, session.username, nowMillis) {
        paymentLogs.filter {
            it.collectorRole == "CASHIER" &&
                it.collectorUsername.equals(session.username, ignoreCase = true) &&
                FormatUtils.isSameCalendarDay(it.timestamp, nowMillis)
        }
    }
    val todayMyTotal = remember(todayMyLogs) { todayMyLogs.sumOf { it.amount } }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                        onRecordUserActivity()
                    }
                }
            },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (selectedProfileMember == null) {
                // Cashier Top Bar with Sync button right beside Online pill
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, CardOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                RaayLogoAvatar(size = 40.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ካሸር፡ ${session.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = DarkGreenPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${session.username} • ክፍሊት ምቕባል ጥራይ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = onSyncClick,
                                    enabled = !isSyncing && isOnline,
                                    modifier = Modifier.testTag("cashier_header_sync_button")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            color = DarkGreenPrimary,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .testTag("cashier_header_sync_progress"),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        val syncTint = when {
                                            !isOnline -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                            hasWebAppUrl && lastSyncTimestamp > 0L -> DarkGreenPrimary
                                            hasWebAppUrl -> GoldDeep
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Icon(
                                            imageVector = EqubIcons.Sync,
                                            contentDescription = "ምስ Google Sheet ኣመሳስል",
                                            tint = syncTint
                                        )
                                    }
                                }
                                ConnectivityPill(isOnline = isOnline)
                                IconButton(
                                    onClick = onLogout,
                                    modifier = Modifier.testTag("cashier_logout_button")
                                ) {
                                    Icon(
                                        imageVector = EqubIcons.Logout,
                                        contentDescription = "ውፃእ",
                                        tint = DarkGreenPrimary
                                    )
                                }
                            }
                        }

                        Surface(
                            color = SoftGreenContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DarkGreenPrimary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = EqubIcons.PointOfSale,
                                            contentDescription = null,
                                            tint = DarkGreenPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "ሎማዓንቲ ዝተቐበልካዮ (${todayMyLogs.size})፡",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DarkGreenDeep,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = FormatUtils.formatBirr(todayMyTotal),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DarkGreenPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (hasWebAppUrl && lastSyncTimestamp > 0L) {
                                    Text(
                                        text = "መወዳእታ Sync፡ ${FormatUtils.formatTimestamp(lastSyncTimestamp)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DarkGreenDeep.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                if (selectedProfileMember != null) {
                    MemberProfileScreen(
                        member = selectedProfileMember,
                        isReadOnly = false,
                        isCashierMode = true,
                        isOnline = isOnline,
                        isSyncing = isSyncing,
                        onBack = onCloseMemberProfile,
                        onLogout = onLogout,
                        onRefreshOnline = {},
                        onUpdateDayPayment = { day, amount ->
                            onSavePayment(selectedProfileMember.id, day, amount) {}
                        },
                        onUpdateMultiDayPayment = { days, perDayAmount ->
                            onSaveMultiDayPayment(selectedProfileMember.id, days, perDayAmount) {}
                        },
                        onUpdateTakenAndFee = { _, _ -> },
                        onUpdateMemberInfo = { _, _, _, _, _, _, _ -> },
                        onDeleteMember = {}
                    )
                } else {
                    MembersScreen(
                        allMembers = allMembers,
                        filteredMembers = filteredMembers,
                        searchQuery = searchQuery,
                        activeFilter = activeFilter,
                        todayPaymentFilter = todayPaymentFilter,
                        onTodayPaymentFilterChange = onTodayPaymentFilterChange,
                        onSearchQueryChange = onSearchQueryChange,
                        onFilterChange = onFilterChange,
                        onMemberClick = onOpenMemberProfile,
                        onAddMemberClick = {},
                        showAddMemberFab = false,
                        showHeader = false,
                        paymentLogs = paymentLogs,
                        onBatchPayMembers = onSaveBatchMembersDailyPayment
                    )
                }
            }
        }
    }
}

