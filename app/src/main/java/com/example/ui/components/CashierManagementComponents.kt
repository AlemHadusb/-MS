package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EqubCashier
import com.example.data.model.PaymentLog
import com.example.security.FormatUtils
import com.example.ui.theme.CardOutline
import com.example.ui.theme.DarkGreenDeep
import com.example.ui.theme.DarkGreenPrimary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.SoftGreenContainer
import com.example.ui.theme.SoftOliveSurface

@Composable
fun CashiersManagementCard(
    cashiers: List<EqubCashier>,
    paymentLogs: List<PaymentLog>,
    onAddCashierClick: () -> Unit,
    onToggleCashierActive: (EqubCashier, Boolean) -> Unit,
    onResetCashierPinClick: (EqubCashier) -> Unit,
    onDeleteCashierClick: (EqubCashier) -> Unit,
    modifier: Modifier = Modifier
) {
    val nowMillis = remember { System.currentTimeMillis() }
    val todayLogsByCashier = remember(paymentLogs, nowMillis) {
        paymentLogs
            .filter { it.collectorRole == "CASHIER" && FormatUtils.isSameCalendarDay(it.timestamp, nowMillis) }
            .groupBy { it.collectorUsername.trim().uppercase() }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, DarkGreenPrimary.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                        imageVector = Icons.Default.PointOfSale,
                        contentDescription = null,
                        tint = DarkGreenPrimary
                    )
                    Column {
                        Text(
                            text = "ተቀበልቲ ክፍሊት (Cashiers / Users)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ክፍሊት ጥራይ ክቕበሉ ዝኽእሉ ተጠቀምቲ ወስኹ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Button(
                onClick = onAddCashierClick,
                colors = ButtonDefaults.buttonColors(containerColor = DarkGreenPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_cashier_button")
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("ሓድሽ ካሸር ወስኽ (ክፍሊት ጥራይ)")
            }

            if (cashiers.isEmpty()) {
                Surface(
                    color = SoftOliveSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "ገና ዝተመዝገበ ካሸር የለን። ካሸራት እንተወሲኽኩም ብመፍለይ ቁፅሮምን PINኦምን ኣትዮም ክፍሊት ጥራይ ክቕበሉ ይኽእሉ።",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cashiers.forEach { cashier ->
                        val todayLogs = todayLogsByCashier[cashier.username.trim().uppercase()].orEmpty()
                        val todayCollected = todayLogs.sumOf { it.amount }
                        Surface(
                            color = if (cashier.isActive) SoftGreenContainer.copy(alpha = 0.45f) else SoftOliveSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CardOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cashier_item_${cashier.username}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = cashier.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Surface(
                                                color = if (cashier.isActive) GoldContainer else CardOutline,
                                                shape = RoundedCornerShape(50),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (cashier.isActive) GoldHighlight.copy(alpha = 0.5f) else CardOutline
                                                )
                                            ) {
                                                Text(
                                                    text = cashier.username,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = DarkGreenDeep,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "ስልኪ: ${cashier.phone} • ሎማዓንቲ: ${FormatUtils.formatBirr(todayCollected)} (${todayLogs.size})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Switch(
                                        checked = cashier.isActive,
                                        onCheckedChange = { onToggleCashierActive(cashier, it) },
                                        modifier = Modifier.testTag("cashier_active_switch_${cashier.username}")
                                    )
                                }

                                HorizontalDivider(color = CardOutline.copy(alpha = 0.6f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onResetCashierPinClick(cashier) },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("reset_cashier_pin_${cashier.username}")
                                    ) {
                                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("PIN ቀይር")
                                    }
                                    Spacer(modifier = Modifier.size(6.dp))
                                    IconButton(
                                        onClick = { onDeleteCashierClick(cashier) },
                                        modifier = Modifier.testTag("delete_cashier_${cashier.username}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "ካሸር ሰርዝ",
                                            tint = NegativeRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddCashierDialog(
    suggestedUsername: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, username: String, phone: String, pin: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var username by remember(suggestedUsername) { mutableStateOf(suggestedUsername) }
    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ሓድሽ ካሸር ወስኽ (ክፍሊት ጥራይ)",
                style = MaterialTheme.typography.titleMedium,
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
                Text(
                    text = "እዚ ተጠቃሚ ክፍሊት ምቕባል ጥራይ ይኽእል፤ ሓበሬታ ኣባል ክቕይር፣ ክስርዝ ወይ ናይ ኣመሓዳሪ ፀብፃብ ክርኢ ኣይኽእልን።",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ሙሉእ ሽም ካሸር") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cashier_name_input")
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.uppercase() },
                    label = { Text("መፍለይ ቁፅሪ (Username)") },
                    placeholder = { Text("C001") },
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cashier_username_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("ስልኪ") },
                    placeholder = { Text("09...") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cashier_phone_input")
                )

                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4) pin = it.filter { ch -> ch.isDigit() } },
                    label = { Text("4 ኣሃዛት PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cashier_pin_input")
                )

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
                    when {
                        name.isBlank() -> errorMsg = "ሙሉእ ሽም የእትዉ።"
                        username.isBlank() -> errorMsg = "መፍለይ ቁፅሪ (Username) የእትዉ።"
                        phone.isBlank() -> errorMsg = "ስልኪ ቁፅሪ የእትዉ።"
                        pin.length != 4 -> errorMsg = "PIN 4 ኣሃዛት ክኸውን ኣለዎ።"
                        else -> onConfirm(name.trim(), username.trim(), phone.trim(), pin)
                    }
                },
                modifier = Modifier.testTag("confirm_add_cashier_button")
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
fun ResetCashierPinDialog(
    cashier: EqubCashier,
    onDismiss: () -> Unit,
    onConfirm: (newPin: String) -> Unit
) {
    var newPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PIN ቀይር — ${cashier.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4) newPin = it.filter { ch -> ch.isDigit() } },
                    label = { Text("ሓድሽ 4 ኣሃዛት PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_cashier_pin_input")
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = NegativeRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length != 4) {
                        errorMsg = "PIN 4 ኣሃዛት ክኸውን ኣለዎ።"
                    } else {
                        onConfirm(newPin)
                    }
                },
                modifier = Modifier.testTag("confirm_reset_cashier_pin_button")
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
