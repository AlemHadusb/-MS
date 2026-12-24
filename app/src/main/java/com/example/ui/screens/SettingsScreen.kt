package com.example.ui.screens

import com.example.ui.theme.EqubIcons

import android.content.ClipData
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.EqubCashier
import com.example.data.model.MemberFilter
import com.example.data.model.PaymentLog
import com.example.ui.components.AddCashierDialog
import com.example.ui.components.CashiersManagementCard
import com.example.ui.components.ConnectivityPill
import com.example.ui.components.DeveloperInfoCard
import com.example.ui.components.ResetCashierPinDialog
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.PositiveGreen
import com.example.ui.viewmodel.EqubUiState

@Composable
fun SettingsScreen(
    uiState: EqubUiState,
    cashiers: List<EqubCashier>,
    paymentLogs: List<PaymentLog>,
    onOpenQuickPayment: () -> Unit,
    onRequestSuggestedCashierUsername: ((String) -> Unit) -> Unit,
    onAddCashier: (name: String, username: String, phone: String, pin: String, onSuccess: () -> Unit) -> Unit,
    onToggleCashierActive: (EqubCashier, Boolean) -> Unit,
    onResetCashierPin: (EqubCashier, String, (Boolean) -> Unit) -> Unit,
    onDeleteCashier: (EqubCashier) -> Unit,
    onSaveWebAppUrl: (String) -> Unit,
    onSyncNow: () -> Unit,
    onDownloadMemberMiniApp: (String) -> Unit,
    onShareMemberMiniApp: (String) -> Unit,
    onDownloadMemberMiniHtml: (String) -> Unit = {},
    onExportJsonBackup: () -> Unit,
    onExportXlsxFiltered: (MemberFilter) -> Unit,
    onImportBackup: () -> Unit,
    onToggleAutoTimeCheck: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onChangePin: (currentPin: String, newPin: String, onDone: (Boolean) -> Unit) -> Unit,
    onLogout: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showAddCashierDialog by remember { mutableStateOf(false) }
    var suggestedCashierUsername by remember { mutableStateOf("C001") }
    var cashierForPinReset by remember { mutableStateOf<EqubCashier?>(null) }
    var cashierForDelete by remember { mutableStateOf<EqubCashier?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "ተወሳኺን Syncን",
                        subtitle = "ምምስሳል Google Sheet፣ Backup፣ ደሕንነት",
                        modifier = Modifier.weight(1f)
                    )
                    ConnectivityPill(isOnline = uiState.isOnline)
                }
            }

            // Quick Payment Card moved from Bottom Navigation
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenQuickPayment)
                        .testTag("settings_quick_payment_card"),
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
                                color = com.example.ui.theme.SoftGreenContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = EqubIcons.AddCard,
                                    contentDescription = null,
                                    tint = DarkGreenPrimary,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "ክፍሊት (ቅልጡፍ ክፍሊት)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkGreenPrimary
                                )
                                Text(
                                    text = "መዓልታዊ ክፍሊት ኣባላት (1–365) ብቅልጡፍ መዝግቡ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = EqubIcons.ChevronRight,
                            contentDescription = "ክፍሊት ክፈት",
                            tint = DarkGreenPrimary
                        )
                    }
                }
            }

            // Cashiers (Payment-Only Users) Management Card
            item {
                CashiersManagementCard(
                    cashiers = cashiers,
                    paymentLogs = paymentLogs,
                    onAddCashierClick = {
                        onRequestSuggestedCashierUsername { suggested ->
                            suggestedCashierUsername = suggested
                            showAddCashierDialog = true
                        }
                    },
                    onToggleCashierActive = onToggleCashierActive,
                    onResetCashierPinClick = { cashierForPinReset = it },
                    onDeleteCashierClick = { cashierForDelete = it }
                )
            }

            // Member Mini App APK Download & Share Card
            item {
                val clipboard = LocalClipboard.current
                val copyScope = rememberCoroutineScope()
                val effectiveUrl = uiState.settings.webAppUrl.trim()
                val hasValidUrl = effectiveUrl.startsWith("https://") || effectiveUrl.startsWith("http://")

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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = EqubIcons.PhoneAndroid,
                                contentDescription = null,
                                tint = DarkGreenPrimary
                            )
                            Text(
                                text = "ናይ ተሳታፊ ሚኒ ኣፕ (.apk)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "ተሳተፍቲ ኣብ ስልኮም Install ገይሮም ናይ ባዕሎም መዝገብ ጥራይ (Read-Only) ዝርእይሉ APK ፋይል ኣውርዱ ወይ ስደዱ።",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!hasValidUrl) {
                            Text(
                                text = "ምኽሪ፡ ናይ Google Sheet መስመር ድሕሪ ምትእስሳር ተሳተፍቲ ብቀጥታ ክራኸቡ ይኽእሉ።",
                                style = MaterialTheme.typography.bodySmall,
                                color = NegativeRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (hasValidUrl && effectiveUrl != uiState.settings.webAppUrl) {
                                        onSaveWebAppUrl(effectiveUrl)
                                    }
                                    onDownloadMemberMiniApp(effectiveUrl)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("download_member_mini_app_button")
                            ) {
                                Icon(EqubIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("APK ኣውርድ")
                            }

                            OutlinedButton(
                                onClick = {
                                    if (hasValidUrl && effectiveUrl != uiState.settings.webAppUrl) {
                                        onSaveWebAppUrl(effectiveUrl)
                                    }
                                    onShareMemberMiniApp(effectiveUrl)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_member_mini_app_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("APK ስደድ")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    if (hasValidUrl) {
                                        copyScope.launch {
                                            clipboard.setClipEntry(
                                                ClipEntry(ClipData.newPlainText("equb_link", effectiveUrl))
                                            )
                                        }
                                        onShowMessage("ቋሚ ናይ ተሳታፊ ሊንክ ተቐዲሑ ኣሎ።")
                                    } else {
                                        onShowMessage("መጀመርያ ሊንክ ኣየተኣሳሰረን።")
                                    }
                                },
                                modifier = Modifier.testTag("copy_member_sync_url_button")
                            ) {
                                Icon(EqubIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("ሊንክ ቅዳሕ")
                            }

                            TextButton(
                                onClick = {
                                    if (hasValidUrl && effectiveUrl != uiState.settings.webAppUrl) {
                                        onSaveWebAppUrl(effectiveUrl)
                                    }
                                    onDownloadMemberMiniHtml(effectiveUrl)
                                },
                                enabled = hasValidUrl,
                                modifier = Modifier.testTag("download_member_mini_html_button")
                            ) {
                                Icon(EqubIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("HTML ኣውርድ")
                            }
                        }
                    }
                }
            }

            // Backup & Restore Card
            item {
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
                        Text(
                            text = "Backup ምውፃእን ምምላስን",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ሙሉእ መዝገብ ኣብ ስልኪ ብJSON ወይ Excel (.xlsx) ዓቅቡ ወይ ዝነበረ Backup መልሱ።",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "Excel (.xlsx) ብመደብ ኣውፅእ",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsXlsxFilterButton(
                                label = "ኩሎም .xlsx",
                                accentColor = DarkGreenPrimary,
                                onClick = { onExportXlsxFiltered(MemberFilter.ALL) },
                                testTag = "settings_export_xlsx_all"
                            )
                            SettingsXlsxFilterButton(
                                label = "ኣሉታ .xlsx",
                                accentColor = NegativeRed,
                                onClick = { onExportXlsxFiltered(MemberFilter.NEGATIVE) },
                                testTag = "settings_export_xlsx_negative"
                            )
                            SettingsXlsxFilterButton(
                                label = "ኣወንታ .xlsx",
                                accentColor = PositiveGreen,
                                onClick = { onExportXlsxFiltered(MemberFilter.POSITIVE) },
                                testTag = "settings_export_xlsx_positive"
                            )
                            SettingsXlsxFilterButton(
                                label = "ዜሮ .xlsx",
                                accentColor = DarkGreenDeep,
                                onClick = { onExportXlsxFiltered(MemberFilter.ZERO) },
                                testTag = "settings_export_xlsx_zero"
                            )
                        }

                        OutlinedButton(
                            onClick = onExportJsonBackup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_json_button")
                        ) {
                            Icon(EqubIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("JSON Backup ኣውፅእ")
                        }

                        Button(
                            onClick = onImportBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("import_backup_button")
                        ) {
                            Icon(EqubIcons.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Backup መልስ (JSON / .xlsx)")
                        }
                    }
                }
            }

            // Security & Device Card
            item {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(EqubIcons.Security, contentDescription = null, tint = DarkGreenPrimary)
                            Text(
                                text = "ውሕስነትን ምርግጋፅ መሳርሒን",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ኣውቶማቲክ ሰዓትን ዕለትን ኣረጋግፅ",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (uiState.isAutoTimeEnabled) {
                                        "ስልኪ ኣውቶማቲክ ሰዓት ወሊዑ ኣሎ (ቅኑዕ)"
                                    } else {
                                        "መጠንቀቕታ፡ ኣውቶማቲክ ሰዓት ስልኪ ኣይተኸፈተን"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (uiState.isAutoTimeEnabled) DarkGreenPrimary else NegativeRed
                                )
                            }
                            Switch(
                                checked = uiState.settings.autoTimeCheckEnabled,
                                onCheckedChange = onToggleAutoTimeCheck,
                                modifier = Modifier.testTag("auto_time_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = EqubIcons.Fingerprint,
                                    contentDescription = null,
                                    tint = DarkGreenPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "ብዓሸራ (Fingerprint) ምእታው",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "ድሕሪ PIN ምእታው ብዓሸራ ብቅልጡፍ ክትኣትዉ የኽእል",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.settings.biometricEnabled,
                                onCheckedChange = onToggleBiometric,
                                modifier = Modifier.testTag("biometric_switch")
                            )
                        }

                        Text(
                            text = "መፍለይ መሳርሒ (Device ID)፡ ${uiState.settings.deviceId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "ን5 ደቒቓ እንተዘይተንቀሳቐሱ ኣመሓዳሪ ብኣውቶማቲክ ይዕፆ።",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            onClick = { showChangePinDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("change_pin_button")
                        ) {
                            Icon(EqubIcons.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("PIN ኣመሓዳሪ ቀይር")
                        }

                        Button(
                            onClick = onLogout,
                            colors = ButtonDefaults.buttonColors(containerColor = NegativeRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_logout_button")
                        ) {
                            Icon(EqubIcons.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("ካብ ኣመሓዳሪ ውፃእ / ዓፁ")
                        }
                    }
                }
            }

            item {
                DeveloperInfoCard()
            }
        }
    }

    if (showChangePinDialog) {
        ChangePinDialog(
            onDismiss = { showChangePinDialog = false },
            onSubmit = { oldPin, newPin ->
                onChangePin(oldPin, newPin) { success ->
                    if (success) showChangePinDialog = false
                }
            }
        )
    }

    if (showAddCashierDialog) {
        AddCashierDialog(
            suggestedUsername = suggestedCashierUsername,
            onDismiss = { showAddCashierDialog = false },
            onConfirm = { name, username, phone, pin ->
                onAddCashier(name, username, phone, pin) {
                    showAddCashierDialog = false
                }
            }
        )
    }

    cashierForPinReset?.let { targetCashier ->
        ResetCashierPinDialog(
            cashier = targetCashier,
            onDismiss = { cashierForPinReset = null },
            onConfirm = { newPin ->
                onResetCashierPin(targetCashier, newPin) { ok ->
                    if (ok) cashierForPinReset = null
                }
            }
        )
    }

    cashierForDelete?.let { targetCashier ->
        AlertDialog(
            onDismissRequest = { cashierForDelete = null },
            title = { Text("ካሸር ይሰረዝ ድዩ?", fontWeight = FontWeight.Bold) },
            text = { Text("${targetCashier.name} (${targetCashier.username}) ክስረዝ እዩ።") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCashier(targetCashier)
                        cashierForDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NegativeRed)
                ) {
                    Text("እወ፣ ሰርዝ")
                }
            },
            dismissButton = {
                TextButton(onClick = { cashierForDelete = null }) {
                    Text("ስረዝ")
                }
            }
        )
    }
}

@Composable
private fun ChangePinDialog(
    onDismiss: () -> Unit,
    onSubmit: (currentPin: String, newPin: String) -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("4 ኣሃዛት PIN ቀይር", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 4) currentPin = it.filter { c -> c.isDigit() } },
                    label = { Text("ዘሎ PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4) newPin = it.filter { c -> c.isDigit() } },
                    label = { Text("ሓድሽ PIN (4 ኣሃዛት)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4) confirmPin = it.filter { c -> c.isDigit() } },
                    label = { Text("ሓድሽ PIN ኣረጋግፅ") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (localError != null) {
                    Text(localError!!, color = NegativeRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        currentPin.length != 4 -> localError = "ዘሎ 4 ኣሃዝ PIN የእትዉ።"
                        newPin.length != 4 -> localError = "ሓድሽ PIN 4 ኣሃዛት ክኸውን ኣለዎ።"
                        newPin != confirmPin -> localError = "ሓድሽ PIN ኣይተሰማምዐን።"
                        else -> onSubmit(currentPin, newPin)
                    }
                }
            ) {
                Text("ቀይር")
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
private fun SettingsXlsxFilterButton(
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = accentColor.copy(alpha = 0.08f),
            contentColor = accentColor
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = EqubIcons.Download,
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

