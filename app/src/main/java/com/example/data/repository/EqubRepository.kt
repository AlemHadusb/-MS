package com.example.data.repository

import com.example.data.local.AppPreferences
import com.example.data.local.CashierDao
import com.example.data.local.MemberDao
import com.example.data.local.PaymentLogDao
import com.example.data.local.SecuritySettingsState
import com.example.data.model.EqubCashier
import com.example.data.model.EqubMember
import com.example.data.model.PaymentLog
import com.example.data.remote.GoogleSheetSyncService
import com.example.data.remote.RemoteMemberDto
import com.example.data.remote.SyncResult
import com.example.security.FormatUtils
import com.example.security.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.Locale

data class BatchDailyPaymentResult(
    val updatedMembers: List<EqubMember>,
    val skippedCompletedCount: Int,
    val totalCollectedAmount: Long
)

class EqubRepository(
    private val memberDao: MemberDao,
    private val preferences: AppPreferences,
    private val syncService: GoogleSheetSyncService,
    private val cashierDao: CashierDao? = null,
    private val paymentLogDao: PaymentLogDao? = null
) {
    val membersFlow: Flow<List<EqubMember>> = memberDao.observeAllMembers()
    val settingsFlow: Flow<SecuritySettingsState> = preferences.settingsFlow
    val cashiersFlow: Flow<List<EqubCashier>> = cashierDao?.observeAllCashiers() ?: flowOf(emptyList())
    val paymentLogsFlow: Flow<List<PaymentLog>> = paymentLogDao?.observeAllLogs() ?: flowOf(emptyList())

    fun observeMember(id: Long): Flow<EqubMember?> = memberDao.observeMemberById(id)

    suspend fun initializeApp() {
        preferences.ensureDeviceBindingInitialized()
        val settings = preferences.getSnapshot()
        if (!settings.hasSeededDefault && memberDao.countMembers() == 0) {
            memberDao.insertMember(EqubMember.seedSampleMember())
            preferences.markSeededDefault()
        } else if (!settings.hasSeededDefault) {
            preferences.markSeededDefault()
        }
    }

    suspend fun getNextSerialAndMemberId(): Pair<Int, String> {
        val existingMembers = memberDao.getAllMembersOnce()
        val nextSerial = (existingMembers.maxOfOrNull { it.serial } ?: 0) + 1
        val existingIds = existingMembers.map { it.memberId.trim().uppercase() }.toSet()
        var candidateNum = nextSerial.coerceAtLeast(1)
        var candidateId = String.format(Locale.US, "%03d", candidateNum)
        while (existingIds.contains(candidateId)) {
            candidateNum++
            candidateId = String.format(Locale.US, "%03d", candidateNum)
        }
        return nextSerial to candidateId
    }

    suspend fun saveNewMember(
        serial: Int,
        name: String,
        memberId: String,
        phone: String,
        dailyRate: Long,
        taken: Long,
        serviceFee: Long
    ): Result<Long> {
        val cleanMemberId = memberId.trim()
        val existing = memberDao.findByMemberId(cleanMemberId)
        if (existing != null) {
            return Result.failure(IllegalArgumentException("መፍለይ ቁፅሪ '$cleanMemberId' ድሮ ኣሎ።"))
        }
        val serialConflict = memberDao.getAllMembersOnce().firstOrNull { it.serial == serial }
        if (serialConflict != null) {
            return Result.failure(IllegalArgumentException("ተራ ቁፅሪ '$serial' ብኻልእ ኣባል ተታሒዙ ኣሎ።"))
        }
        val member = EqubMember(
            serial = serial,
            name = name.trim(),
            memberId = cleanMemberId,
            phone = phone.trim(),
            dailyRate = dailyRate.coerceAtLeast(0L),
            days = emptyMap(),
            taken = taken.coerceAtLeast(0L),
            serviceFee = serviceFee.coerceAtLeast(0L),
            cycleStartMillis = FormatUtils.startOfDayMillis(System.currentTimeMillis()),
            updatedAt = System.currentTimeMillis()
        )
        return try {
            val id = memberDao.insertMember(member)
            preferences.removePendingDeletedMemberId(cleanMemberId)
            preferences.addPendingAdminEditedMemberId(cleanMemberId)
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMemberDetails(
        id: Long,
        serial: Int,
        name: String,
        memberId: String,
        phone: String,
        dailyRate: Long,
        taken: Long,
        serviceFee: Long
    ): Result<Unit> {
        val current = memberDao.getMemberById(id)
            ?: return Result.failure(IllegalStateException("ኣባል ኣይተረኸበን።"))
        val cleanMemberId = memberId.trim()
        val conflict = memberDao.findByMemberId(cleanMemberId)
        if (conflict != null && conflict.id != id) {
            return Result.failure(IllegalArgumentException("መፍለይ ቁፅሪ '$cleanMemberId' ብኻልእ ኣባል ተታሒዙ ኣሎ።"))
        }
        val serialConflict = memberDao.getAllMembersOnce().firstOrNull { it.serial == serial && it.id != id }
        if (serialConflict != null) {
            return Result.failure(IllegalArgumentException("ተራ ቁፅሪ '$serial' ብኻልእ ኣባል ተታሒዙ ኣሎ።"))
        }
        val now = maxOf(System.currentTimeMillis(), current.updatedAt + 1L)
        val updated = current.copy(
            serial = serial,
            name = name.trim(),
            memberId = cleanMemberId,
            phone = phone.trim(),
            dailyRate = dailyRate.coerceAtLeast(0L),
            taken = taken.coerceAtLeast(0L),
            serviceFee = serviceFee.coerceAtLeast(0L),
            updatedAt = now
        )
        return try {
            memberDao.updateMember(updated)
            if (!current.memberId.trim().equals(cleanMemberId, ignoreCase = true)) {
                preferences.addPendingDeletedMemberId(current.memberId)
            }
            preferences.removePendingDeletedMemberId(cleanMemberId)
            preferences.addPendingAdminEditedMemberId(cleanMemberId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordDayPayment(
        memberId: Long,
        day: Int,
        amount: Long,
        paymentTimestamp: Long = System.currentTimeMillis(),
        collectorName: String = "ኣመሓዳሪ",
        collectorUsername: String = "ADMIN",
        collectorRole: String = "ADMIN",
        isCashierRestricted: Boolean = false
    ): Result<EqubMember> {
        if (day !in 1..EqubMember.CYCLE_DAYS) {
            return Result.failure(IllegalArgumentException("መዓልቲ ካብ 1 ክሳብ ${EqubMember.CYCLE_DAYS} ክኸውን ኣለዎ።"))
        }
        val current = memberDao.getMemberById(memberId)
            ?: return Result.failure(IllegalStateException("ኣባል ኣይተረኸበን።"))

        val existingAmount = current.days[day] ?: 0L
        if (isCashierRestricted) {
            if (amount <= 0L) {
                return Result.failure(IllegalArgumentException("ካሸር ክፍሊት ጥራይ እዩ ዝቕበል (መጠን ካብ 0 ክዓቢ ኣለዎ)።"))
            }
            if (existingAmount > 0L) {
                return Result.failure(IllegalStateException("መዓልቲ $day ድሮ ተኸፊሉ ኣሎ፤ ዝተኸፈለ መዓልቲ ምቕያር ብኣመሓዳሪ ጥራይ ይፍቀድ።"))
            }
        }

        val newDays = current.days.toMutableMap()
        val newTimestamps = current.dayTimestamps.toMutableMap()
        if (amount <= 0L) {
            newDays.remove(day)
            newTimestamps.remove(day)
        } else {
            newDays[day] = amount
            newTimestamps[day] = paymentTimestamp
        }
        val resolvedStart = if (current.cycleStartMillis > 0L) {
            current.cycleStartMillis
        } else if (day == 1 && amount > 0L) {
            FormatUtils.startOfDayMillis(paymentTimestamp)
        } else {
            current.cycleStartMillis
        }
        val monotonicUpdatedAt = maxOf(paymentTimestamp, current.updatedAt + 1L)
        val updated = current.copy(
            days = newDays,
            dayTimestamps = newTimestamps,
            cycleStartMillis = resolvedStart,
            updatedAt = monotonicUpdatedAt
        )
        memberDao.updateMember(updated)
        if (!isCashierRestricted) {
            preferences.addPendingAdminEditedMemberId(updated.memberId)
        }
        if (amount > 0L) {
            paymentLogDao?.insertLog(
                PaymentLog(
                    memberDbId = updated.id,
                    memberId = updated.memberId,
                    memberName = updated.name,
                    day = day,
                    amount = amount,
                    collectorName = collectorName,
                    collectorUsername = collectorUsername,
                    collectorRole = collectorRole,
                    timestamp = paymentTimestamp
                )
            )
        }
        return Result.success(updated)
    }

    suspend fun recordMultiDayPayments(
        memberId: Long,
        days: Set<Int>,
        perDayAmount: Long,
        paymentTimestamp: Long = System.currentTimeMillis(),
        collectorName: String = "ኣመሓዳሪ",
        collectorUsername: String = "ADMIN",
        collectorRole: String = "ADMIN",
        isCashierRestricted: Boolean = false
    ): Result<EqubMember> {
        val sortedDays = days.sorted()
        if (sortedDays.isEmpty()) {
            return Result.failure(IllegalArgumentException("ዝተመረፁ መዓልታት የለዉን።"))
        }
        if (sortedDays.any { it !in 1..EqubMember.CYCLE_DAYS }) {
            return Result.failure(IllegalArgumentException("መዓልቲ ካብ 1 ክሳብ ${EqubMember.CYCLE_DAYS} ክኸውን ኣለዎ።"))
        }
        val current = memberDao.getMemberById(memberId)
            ?: return Result.failure(IllegalStateException("ኣባል ኣይተረኸበን።"))

        if (isCashierRestricted) {
            if (perDayAmount <= 0L) {
                return Result.failure(IllegalArgumentException("ካሸር ክፍሊት ጥራይ እዩ ዝቕበል (መጠን ካብ 0 ክዓቢ ኣለዎ)።"))
            }
            val alreadyPaid = sortedDays.firstOrNull { (current.days[it] ?: 0L) > 0L }
            if (alreadyPaid != null) {
                return Result.failure(IllegalStateException("መዓልቲ $alreadyPaid ድሮ ተኸፊሉ ኣሎ፤ ዝተኸፈለ መዓልቲ ምቕያር ብኣመሓዳሪ ጥራይ ይፍቀድ።"))
            }
        }

        val newDays = current.days.toMutableMap()
        val newTimestamps = current.dayTimestamps.toMutableMap()
        sortedDays.forEach { day ->
            if (perDayAmount <= 0L) {
                newDays.remove(day)
                newTimestamps.remove(day)
            } else {
                newDays[day] = perDayAmount
                newTimestamps[day] = paymentTimestamp
            }
        }

        val resolvedStart = if (current.cycleStartMillis > 0L) {
            current.cycleStartMillis
        } else if (1 in sortedDays && perDayAmount > 0L) {
            FormatUtils.startOfDayMillis(paymentTimestamp)
        } else {
            current.cycleStartMillis
        }

        val updated = current.copy(
            days = newDays,
            dayTimestamps = newTimestamps,
            cycleStartMillis = resolvedStart,
            updatedAt = maxOf(paymentTimestamp, current.updatedAt + 1L)
        )
        memberDao.updateMember(updated)
        if (!isCashierRestricted) {
            preferences.addPendingAdminEditedMemberId(updated.memberId)
        }
        if (perDayAmount > 0L) {
            sortedDays.forEach { day ->
                paymentLogDao?.insertLog(
                    PaymentLog(
                        memberDbId = updated.id,
                        memberId = updated.memberId,
                        memberName = updated.name,
                        day = day,
                        amount = perDayAmount,
                        collectorName = collectorName,
                        collectorUsername = collectorUsername,
                        collectorRole = collectorRole,
                        timestamp = paymentTimestamp
                    )
                )
            }
        }
        return Result.success(updated)
    }

    suspend fun recordBatchMembersDailyPayments(
        memberIds: Set<Long>,
        paymentTimestamp: Long = System.currentTimeMillis(),
        collectorName: String = "ኣመሓዳሪ",
        collectorUsername: String = "ADMIN",
        collectorRole: String = "ADMIN",
        isCashierRestricted: Boolean = false
    ): Result<BatchDailyPaymentResult> {
        if (memberIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("ዝተመረፁ ኣባላት የለዉን።"))
        }

        val membersToUpdate = mutableListOf<EqubMember>()
        val logsToInsert = mutableListOf<PaymentLog>()
        var skippedCompleted = 0
        var totalCollected = 0L

        val selectedMembers = memberIds.mapNotNull { memberDao.getMemberById(it) }
            .sortedBy { it.serial }

        if (selectedMembers.isEmpty()) {
            return Result.failure(IllegalStateException("ዝተመረፁ ኣባላት ኣይተረኸቡን።"))
        }

        selectedMembers.forEach { current ->
            val nextDay = (1..EqubMember.CYCLE_DAYS).firstOrNull { (current.days[it] ?: 0L) <= 0L }
            val dailyAmount = current.dailyRate
            if (nextDay == null || dailyAmount <= 0L) {
                skippedCompleted++
                return@forEach
            }

            val newDays = current.days.toMutableMap().apply {
                put(nextDay, dailyAmount)
            }
            val newTimestamps = current.dayTimestamps.toMutableMap().apply {
                put(nextDay, paymentTimestamp)
            }
            val resolvedStart = if (current.cycleStartMillis > 0L) {
                current.cycleStartMillis
            } else if (nextDay == 1) {
                FormatUtils.startOfDayMillis(paymentTimestamp)
            } else {
                current.cycleStartMillis
            }
            val updated = current.copy(
                days = newDays,
                dayTimestamps = newTimestamps,
                cycleStartMillis = resolvedStart,
                updatedAt = maxOf(paymentTimestamp, current.updatedAt + 1L)
            )
            membersToUpdate += updated
            totalCollected += dailyAmount
            logsToInsert += PaymentLog(
                memberDbId = updated.id,
                memberId = updated.memberId,
                memberName = updated.name,
                day = nextDay,
                amount = dailyAmount,
                collectorName = collectorName,
                collectorUsername = collectorUsername,
                collectorRole = collectorRole,
                timestamp = paymentTimestamp
            )
        }

        if (membersToUpdate.isEmpty()) {
            return Result.failure(IllegalStateException("ዝተመረፁ ኣባላት ኩሉ ${EqubMember.CYCLE_DAYS} መዓልቲ ዛዚሞም ኣለዉ።"))
        }

        memberDao.updateMembers(membersToUpdate)
        if (!isCashierRestricted) {
            membersToUpdate.forEach { updated ->
                preferences.addPendingAdminEditedMemberId(updated.memberId)
            }
        }
        if (logsToInsert.isNotEmpty()) {
            paymentLogDao?.insertLogs(logsToInsert)
        }
        return Result.success(
            BatchDailyPaymentResult(
                updatedMembers = membersToUpdate,
                skippedCompletedCount = skippedCompleted,
                totalCollectedAmount = totalCollected
            )
        )
    }

    suspend fun getNextCashierUsername(): String {
        val existing = cashierDao?.getAllCashiersOnce().orEmpty()
        val existingCodes = existing.map { it.username.trim().uppercase() }.toSet()
        var num = existing.size + 1
        var candidate = String.format(Locale.US, "C%03d", num)
        while (existingCodes.contains(candidate)) {
            num++
            candidate = String.format(Locale.US, "C%03d", num)
        }
        return candidate
    }

    suspend fun addCashier(
        name: String,
        username: String,
        phone: String,
        pin: String
    ): Result<Long> {
        val dao = cashierDao ?: return Result.failure(IllegalStateException("Cashier storage unavailable"))
        val cleanName = name.trim()
        val cleanUsername = username.trim().uppercase()
        val cleanPhone = phone.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("ሽም ካሸር የእትዉ።"))
        }
        if (cleanUsername.isBlank()) {
            return Result.failure(IllegalArgumentException("መፍለይ ቁፅሪ (Username) ካሸር የእትዉ።"))
        }
        if (cleanPhone.isBlank()) {
            return Result.failure(IllegalArgumentException("ስልኪ ቁፅሪ ካሸር የእትዉ።"))
        }
        if (pin.length != 4 || pin.any { !it.isDigit() }) {
            return Result.failure(IllegalArgumentException("PIN ካሸር 4 ኣሃዛት ክኸውን ኣለዎ።"))
        }
        val conflict = dao.findByUsername(cleanUsername)
        if (conflict != null) {
            return Result.failure(IllegalArgumentException("መፍለይ ቁፅሪ '$cleanUsername' ድሮ ኣሎ።"))
        }
        val normalizedPhone = SecurityUtils.normalizePhone(cleanPhone)
        val phoneConflict = dao.getAllCashiersOnce().firstOrNull {
            SecurityUtils.normalizePhone(it.phone) == normalizedPhone && normalizedPhone.isNotBlank()
        }
        if (phoneConflict != null) {
            return Result.failure(IllegalArgumentException("ስልኪ '$cleanPhone' ብኻልእ ካሸር ተታሒዙ ኣሎ።"))
        }
        return try {
            val id = dao.insertCashier(
                EqubCashier(
                    name = cleanName,
                    username = cleanUsername,
                    phone = cleanPhone,
                    pinHash = SecurityUtils.hashPin(pin),
                    isActive = true,
                    createdAt = System.currentTimeMillis()
                )
            )
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleCashierActive(cashier: EqubCashier, active: Boolean) {
        cashierDao?.updateCashier(cashier.copy(isActive = active))
    }

    suspend fun resetCashierPin(cashier: EqubCashier, newPin: String): Result<Unit> {
        if (newPin.length != 4 || newPin.any { !it.isDigit() }) {
            return Result.failure(IllegalArgumentException("ሓድሽ PIN 4 ኣሃዛት ክኸውን ኣለዎ።"))
        }
        cashierDao?.updateCashier(cashier.copy(pinHash = SecurityUtils.hashPin(newPin)))
        return Result.success(Unit)
    }

    suspend fun deleteCashier(cashier: EqubCashier) {
        cashierDao?.deleteCashier(cashier)
    }

    suspend fun loginCashier(identifier: String, pin: String): Result<EqubCashier> {
        val dao = cashierDao ?: return Result.failure(IllegalStateException("Cashier storage unavailable"))
        val cleanId = identifier.trim()
        if (cleanId.isBlank()) {
            return Result.failure(IllegalArgumentException("መፍለይ ቁፅሪ ወይ ስልኪ ካሸር የእትዉ።"))
        }
        if (pin.length != 4 || pin.any { !it.isDigit() }) {
            return Result.failure(IllegalArgumentException("4 ኣሃዛት PIN የእትዉ።"))
        }
        val normalizedPhone = SecurityUtils.normalizePhone(cleanId)
        val allCashiers = dao.getAllCashiersOnce()
        val match = allCashiers.firstOrNull {
            it.username.trim().equals(cleanId, ignoreCase = true) ||
                (normalizedPhone.isNotBlank() && SecurityUtils.normalizePhone(it.phone) == normalizedPhone)
        } ?: return Result.failure(IllegalArgumentException("ዝተኣተወ ካሸር ኣይተረኸበን።"))

        if (!match.isActive) {
            return Result.failure(IllegalStateException("እዚ ናይ ካሸር ኣካውንት ብኣመሓዳሪ ተዓፅዩ ኣሎ።"))
        }
        if (SecurityUtils.hashPin(pin) != match.pinHash) {
            return Result.failure(IllegalArgumentException("ዘእተውዎ PIN ጌጋ እዩ።"))
        }
        return Result.success(match)
    }

    suspend fun updateTakenAndServiceFee(
        memberId: Long,
        taken: Long,
        serviceFee: Long
    ): Result<EqubMember> {
        val current = memberDao.getMemberById(memberId)
            ?: return Result.failure(IllegalStateException("ኣባል ኣይተረኸበን።"))
        val updated = current.copy(
            taken = taken.coerceAtLeast(0L),
            serviceFee = serviceFee.coerceAtLeast(0L),
            updatedAt = maxOf(System.currentTimeMillis(), current.updatedAt + 1L)
        )
        memberDao.updateMember(updated)
        preferences.addPendingAdminEditedMemberId(updated.memberId)
        return Result.success(updated)
    }

    suspend fun deleteMember(member: EqubMember) {
        memberDao.deleteMember(member)
        preferences.addPendingDeletedMemberId(member.memberId)
    }

    suspend fun verifyAdminPin(pin: String): Boolean = preferences.verifyAdminPin(pin)

    suspend fun changeAdminPin(currentPin: String, newPin: String): Boolean {
        if (!preferences.verifyAdminPin(currentPin)) return false
        preferences.updateAdminPin(newPin)
        return true
    }

    suspend fun setAutoTimeCheckEnabled(enabled: Boolean) {
        preferences.setAutoTimeCheckEnabled(enabled)
    }

    suspend fun markUnlockedWithPinOnce() {
        preferences.markUnlockedWithPinOnce()
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        preferences.setBiometricEnabled(enabled)
    }

    suspend fun saveWebAppUrl(url: String) {
        preferences.saveWebAppUrl(url)
    }

    suspend fun rebindDevice() {
        preferences.rebindCurrentDevice()
    }

    suspend fun loginMember(
        memberIdInput: String,
        phoneInput: String,
        isOnline: Boolean
    ): Result<Pair<EqubMember, Boolean>> {
        val cleanId = memberIdInput.trim()
        val cleanPhone = SecurityUtils.normalizePhone(phoneInput)
        val settings = preferences.getSnapshot()

        // Try fetching latest from Google Sheet if online and URL is configured
        var fetchedFromOnline = false
        if (isOnline && settings.webAppUrl.isNotBlank()) {
            when (val result = syncService.fetchLatestMembers(settings.webAppUrl)) {
                is SyncResult.Success -> {
                    if (result.members.isNotEmpty()) {
                        mergeRemoteMembers(result.members)
                        preferences.updateLastSyncTimestamp(result.timestamp)
                    }
                    fetchedFromOnline = true
                }
                is SyncResult.Error -> {
                    // Fall back silently to offline Room cache
                }
            }
        }

        val allMembers = memberDao.getAllMembersOnce()
        val match = allMembers.firstOrNull {
            it.memberId.trim().equals(cleanId, ignoreCase = true) &&
                SecurityUtils.normalizePhone(it.phone) == cleanPhone
        }

        return if (match != null) {
            Result.success(match to fetchedFromOnline)
        } else {
            Result.failure(IllegalArgumentException("ዝተኣተወ መፍለይ ቁፅሪ ወይ ስልኪ ኣይተረኸበን።"))
        }
    }

    suspend fun refreshMemberFromRemote(memberId: String, phone: String): Result<EqubMember> {
        val settings = preferences.getSnapshot()
        if (settings.webAppUrl.isBlank()) {
            return Result.failure(IllegalStateException("Google Sheet URL ኣይተመዝገበን።"))
        }
        return when (val result = syncService.fetchLatestMembers(settings.webAppUrl)) {
            is SyncResult.Success -> {
                if (result.members.isNotEmpty()) {
                    mergeRemoteMembers(result.members)
                    preferences.updateLastSyncTimestamp(result.timestamp)
                }
                val updated = memberDao.getAllMembersOnce().firstOrNull {
                    it.memberId.trim().equals(memberId.trim(), ignoreCase = true) &&
                        SecurityUtils.normalizePhone(it.phone) == SecurityUtils.normalizePhone(phone)
                }
                if (updated != null) Result.success(updated)
                else Result.failure(IllegalStateException("ሓበሬታ ኣባል ኣይተረኸበን።"))
            }
            is SyncResult.Error -> Result.failure(IllegalStateException(result.message))
        }
    }

    suspend fun syncWithGoogleSheet(): Result<Int> {
        val settings = preferences.getSnapshot()
        if (settings.webAppUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("በጃኹም መጀመርያ ናይ Google Apps Script Web App URL የእትዉ።"))
        }

        val syncStartTs = System.currentTimeMillis()
        val preSyncDeletedIds = settings.pendingDeletedMemberIds
        val preSyncDirtyAdminIds = settings.pendingAdminEditedMemberIds

        // Step 1: Fetch remote members first and merge so offline Cashier payments
        // and unpushed Admin edits are preserved without reverting.
        when (val fetchResult = syncService.fetchLatestMembers(settings.webAppUrl)) {
            is SyncResult.Success -> {
                if (fetchResult.members.isNotEmpty()) {
                    mergeRemoteMembers(fetchResult.members)
                }
            }
            is SyncResult.Error -> {
                return Result.failure(IllegalStateException(fetchResult.message))
            }
        }

        val mergedLocalMembers = memberDao.getAllMembersOnce()
        return when (val result = syncService.syncBidirectional(
            webAppUrl = settings.webAppUrl,
            deviceId = settings.deviceId,
            localMembers = mergedLocalMembers,
            fetchAfterPost = false
        )) {
            is SyncResult.Success -> {
                preferences.removePendingDeletedMemberIds(preSyncDeletedIds)
                // Only clear dirty flags for members that were NOT edited again while sync was in-flight
                val latestById = memberDao.getAllMembersOnce()
                    .associateBy { it.memberId.trim().uppercase() }
                val idsToClear = preSyncDirtyAdminIds.filter { cleanId ->
                    val current = latestById[cleanId]
                    current == null || current.updatedAt <= syncStartTs
                }.toSet()
                preferences.removePendingAdminEditedMemberIds(idsToClear)

                if (result.members.isNotEmpty()) {
                    mergeRemoteMembers(result.members)
                }
                preferences.updateLastSyncTimestamp(result.timestamp)
                Result.success(memberDao.countMembers())
            }
            is SyncResult.Error -> Result.failure(IllegalStateException(result.message))
        }
    }

    internal suspend fun mergeRemoteMembers(remoteList: List<RemoteMemberDto>) {
        val nowMillis = System.currentTimeMillis()
        val snapshot = preferences.getSnapshot()
        val lastSyncTs = snapshot.lastSyncTimestamp
        val pendingDeletedIds = snapshot.pendingDeletedMemberIds
        val pendingAdminEditedIds = snapshot.pendingAdminEditedMemberIds
        val todayLogs = paymentLogDao?.getAllLogsOnce().orEmpty()
            .filter { FormatUtils.isSameCalendarDay(it.timestamp, nowMillis) }
        val existingMembers = memberDao.getAllMembersOnce()
        val existingByMemberId = existingMembers.associateBy { it.memberId.trim().uppercase() }
        val existingBySerial = existingMembers.associateBy { it.serial }

        val toUpdate = mutableListOf<EqubMember>()
        val toInsert = mutableListOf<EqubMember>()
        val occupiedSerialToDbId = existingMembers.associate { it.serial to it.id }.toMutableMap()

        remoteList
            .filter { dto ->
                val cleanId = dto.memberId.trim().uppercase()
                cleanId.isNotBlank() && dto.name.isNotBlank() && cleanId !in pendingDeletedIds
            }
            .forEach { dto ->
                val cleanId = dto.memberId.trim().uppercase()
                val existing = existingByMemberId[cleanId]
                val memberTodayLogs = todayLogs.filter { log ->
                    (existing != null && log.memberDbId == existing.id) ||
                        log.memberId.equals(dto.memberId.trim(), ignoreCase = true)
                }
                if (existing != null) {
                    val isLocallyDirtyAdmin = cleanId in pendingAdminEditedIds
                    val remoteStrictlyNewer = !isLocallyDirtyAdmin && dto.updatedAt > existing.updatedAt

                    if (remoteStrictlyNewer) {
                        val safeSerial = if (dto.serial > 0 &&
                            (occupiedSerialToDbId[dto.serial] == null || occupiedSerialToDbId[dto.serial] == existing.id)
                        ) {
                            occupiedSerialToDbId.remove(existing.serial)
                            occupiedSerialToDbId[dto.serial] = existing.id
                            dto.serial
                        } else {
                            existing.serial
                        }

                        val baseRemote = dto.toEntity(
                            existingId = existing.id,
                            existingDays = existing.days,
                            existingDayTimestamps = existing.dayTimestamps,
                            existingCycleStartMillis = existing.cycleStartMillis,
                            fallbackUpdatedAt = dto.updatedAt
                        ).copy(serial = safeSerial)
                        val mergedDays = baseRemote.days.toMutableMap()
                        val mergedTs = baseRemote.dayTimestamps.toMutableMap()

                        // Preserve any local day payment not yet on remote if recorded after dto.updatedAt,
                        // after lastSyncTs, or recorded today (prevents clock skew from wiping Cashier payments).
                        existing.days.forEach { (day, amt) ->
                            val localTs = existing.dayTimestamps[day] ?: 0L
                            val loggedToday = memberTodayLogs.any { it.day == day && it.amount == amt }
                            if (amt > 0L && !mergedDays.containsKey(day) &&
                                (localTs > dto.updatedAt || localTs > lastSyncTs || loggedToday || FormatUtils.isSameCalendarDay(localTs, nowMillis))
                            ) {
                                mergedDays[day] = amt
                                if (localTs > 0L) {
                                    mergedTs[day] = localTs
                                }
                            }
                        }

                        mergedDays.forEach { (day, amt) ->
                            if ((mergedTs[day] ?: 0L) <= 0L && amt > 0L) {
                                val existingTs = if (existing.days[day] == amt) (existing.dayTimestamps[day] ?: 0L) else 0L
                                val logTs = memberTodayLogs.lastOrNull { it.day == day && it.amount == amt }?.timestamp ?: 0L
                                val newlySyncedTodayTs = if ((existing.days[day] ?: 0L) <= 0L &&
                                    dto.updatedAt > 0L &&
                                    FormatUtils.isSameCalendarDay(dto.updatedAt, nowMillis)
                                ) dto.updatedAt else 0L
                                val resolvedTs = maxOf(existingTs, logTs, newlySyncedTodayTs)
                                if (resolvedTs > 0L) {
                                    mergedTs[day] = resolvedTs
                                }
                            }
                        }

                        toUpdate.add(
                            baseRemote.copy(
                                days = mergedDays,
                                dayTimestamps = mergedTs,
                                updatedAt = maxOf(baseRemote.updatedAt, existing.updatedAt, mergedTs.values.maxOrNull() ?: 0L)
                            )
                        )
                    } else {
                        // Local Admin edit is pending OR local is newer/equal: keep all Admin metadata and local day edits/clears!
                        // Only absorb remote-only new day payments recorded strictly after local update (e.g. from a Cashier).
                        val remoteEntity = dto.toEntity(existingId = existing.id)
                        val mergedDays = existing.days.toMutableMap()
                        val mergedTs = existing.dayTimestamps.toMutableMap()
                        remoteEntity.days.forEach { (day, amt) ->
                            val remoteTs = remoteEntity.dayTimestamps[day] ?: 0L
                            if (amt > 0L && remoteTs > existing.updatedAt && !mergedDays.containsKey(day)) {
                                mergedDays[day] = amt
                                mergedTs[day] = remoteTs
                            }
                        }
                        mergedDays.forEach { (day, amt) ->
                            if ((mergedTs[day] ?: 0L) <= 0L && amt > 0L) {
                                val logTs = memberTodayLogs.lastOrNull { it.day == day && it.amount == amt }?.timestamp ?: 0L
                                if (logTs > 0L) {
                                    mergedTs[day] = logTs
                                }
                            }
                        }
                        val mergedUpdatedAt = maxOf(existing.updatedAt, mergedTs.values.maxOrNull() ?: 0L)
                        if (mergedDays != existing.days || mergedTs != existing.dayTimestamps || mergedUpdatedAt != existing.updatedAt) {
                            toUpdate.add(
                                existing.copy(
                                    days = mergedDays,
                                    dayTimestamps = mergedTs,
                                    updatedAt = mergedUpdatedAt
                                )
                            )
                        }
                    }
                } else {
                    // Prevent inserting a new remote member onto a serial locked or occupied by another member
                    val serialOwner = existingBySerial[dto.serial]
                    val serialOwnerCleanId = serialOwner?.memberId?.trim()?.uppercase()
                    val serialLockedByLocal = serialOwner != null &&
                        (serialOwnerCleanId in pendingAdminEditedIds || serialOwner.updatedAt >= dto.updatedAt)
                    if (!serialLockedByLocal && dto.serial > 0 && !occupiedSerialToDbId.containsKey(dto.serial)) {
                        occupiedSerialToDbId[dto.serial] = -1L
                        toInsert.add(
                            dto.toEntity(
                                existingId = 0L,
                                fallbackUpdatedAt = if (dto.updatedAt > 0L) dto.updatedAt else nowMillis
                            )
                        )
                    }
                }
            }
        toUpdate.forEach { memberDao.updateMember(it) }
        if (toInsert.isNotEmpty()) {
            memberDao.insertAll(toInsert)
        }
    }

    suspend fun exportCsvString(): String {
        return CsvJsonBackupHelper.exportCsv(memberDao.getAllMembersOnce())
    }

    suspend fun exportXlsxBytes(filter: com.example.data.model.MemberFilter): ByteArray {
        return XlsxExportHelper.exportMembersToXlsx(memberDao.getAllMembersOnce(), filter)
    }

    suspend fun exportJsonString(): String {
        val settings = preferences.getSnapshot()
        return CsvJsonBackupHelper.exportJson(memberDao.getAllMembersOnce(), settings.deviceId)
    }

    suspend fun importJsonBackup(json: String): Result<Pair<Int, Boolean>> {
        val parsed = CsvJsonBackupHelper.parseJsonBackup(json)
            ?: return Result.failure(IllegalArgumentException("ቅርፂ JSON ፋይል ቅኑዕ ኣይኮነን።"))
        val settings = preferences.getSnapshot()
        val fromDifferentDevice = parsed.deviceId.isNotBlank() &&
            settings.deviceId.isNotBlank() &&
            parsed.deviceId != settings.deviceId

        val now = System.currentTimeMillis()
        val seenIds = mutableSetOf<String>()
        val usedSerials = mutableSetOf<Int>()
        var nextFreeSerial = 1
        val entities = mutableListOf<EqubMember>()

        parsed.members.forEach { dto ->
            val cleanId = dto.memberId.trim()
            val idKey = cleanId.uppercase()
            if (cleanId.isNotBlank() && dto.name.isNotBlank() && seenIds.add(idKey)) {
                var assignedSerial = dto.serial
                if (assignedSerial <= 0 || assignedSerial in usedSerials) {
                    while (nextFreeSerial in usedSerials) {
                        nextFreeSerial++
                    }
                    assignedSerial = nextFreeSerial
                }
                usedSerials.add(assignedSerial)
                entities.add(
                    dto.copy(serial = assignedSerial, memberId = cleanId).toEntity(
                        existingId = 0L,
                        fallbackUpdatedAt = now
                    ).copy(updatedAt = now)
                )
            }
        }
        if (entities.isEmpty()) {
            return Result.failure(IllegalArgumentException("ኣብቲ ፋይል ዝተመዝገቡ ኣባላት የለዉን።"))
        }
        memberDao.replaceAllMembers(entities)
        preferences.clearPendingDeletedMemberIds()
        preferences.setPendingAdminEditedMemberIds(entities.map { it.memberId }.toSet())
        preferences.markSeededDefault()
        return Result.success(entities.size to fromDifferentDevice)
    }

    suspend fun importXlsxBackup(bytes: ByteArray): Result<Int> {
        val rawParsed = XlsxImportHelper.parseMembersFromXlsx(bytes)
        if (rawParsed.isEmpty()) {
            return Result.failure(IllegalArgumentException("ቅርፂ Excel (.xlsx) Backup ፋይል ቅኑዕ ኣይኮነን ወይ ኣባላት የብሉን።"))
        }
        val seenIds = mutableSetOf<String>()
        val usedSerials = mutableSetOf<Int>()
        var nextFreeSerial = 1
        val normalizedEntities = mutableListOf<EqubMember>()

        rawParsed.forEach { member ->
            val cleanId = member.memberId.trim()
            val idKey = cleanId.uppercase()
            if (cleanId.isNotBlank() && member.name.isNotBlank() && seenIds.add(idKey)) {
                var assignedSerial = member.serial
                if (assignedSerial <= 0 || assignedSerial in usedSerials) {
                    while (nextFreeSerial in usedSerials) {
                        nextFreeSerial++
                    }
                    assignedSerial = nextFreeSerial
                }
                usedSerials.add(assignedSerial)
                normalizedEntities.add(
                    member.copy(
                        id = 0L,
                        serial = assignedSerial,
                        memberId = cleanId
                    )
                )
            }
        }

        if (normalizedEntities.isEmpty()) {
            return Result.failure(IllegalArgumentException("ኣብቲ Excel ፋይል ዝተመዝገቡ ኣባላት የለዉን።"))
        }

        memberDao.replaceAllMembers(normalizedEntities)
        preferences.clearPendingDeletedMemberIds()
        preferences.setPendingAdminEditedMemberIds(normalizedEntities.map { it.memberId }.toSet())
        preferences.markSeededDefault()
        return Result.success(normalizedEntities.size)
    }
}
