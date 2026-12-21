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
        val updated = current.copy(
            serial = serial,
            name = name.trim(),
            memberId = cleanMemberId,
            phone = phone.trim(),
            dailyRate = dailyRate.coerceAtLeast(0L),
            taken = taken.coerceAtLeast(0L),
            serviceFee = serviceFee.coerceAtLeast(0L),
            updatedAt = System.currentTimeMillis()
        )
        return try {
            memberDao.updateMember(updated)
            preferences.removePendingDeletedMemberId(cleanMemberId)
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
        val updated = current.copy(
            days = newDays,
            dayTimestamps = newTimestamps,
            cycleStartMillis = resolvedStart,
            updatedAt = paymentTimestamp
        )
        memberDao.updateMember(updated)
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
            updatedAt = System.currentTimeMillis()
        )
        memberDao.updateMember(updated)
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

        // Step 1: Fetch remote members first and merge so offline Cashier payments
        // and newer Admin edits on Google Sheet are both preserved.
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
        return when (val result = syncService.syncBidirectional(settings.webAppUrl, settings.deviceId, mergedLocalMembers)) {
            is SyncResult.Success -> {
                preferences.clearPendingDeletedMemberIds()
                if (result.members.isNotEmpty()) {
                    mergeRemoteMembers(result.members)
                }
                preferences.updateLastSyncTimestamp(result.timestamp)
                Result.success(memberDao.countMembers())
            }
            is SyncResult.Error -> Result.failure(IllegalStateException(result.message))
        }
    }

    internal suspend fun mergeRemoteMembers(remoteList: List<com.example.data.remote.RemoteMemberDto>) {
        val nowMillis = System.currentTimeMillis()
        val snapshot = preferences.getSnapshot()
        val lastSyncTs = snapshot.lastSyncTimestamp
        val pendingDeletedIds = snapshot.pendingDeletedMemberIds
        val todayLogs = paymentLogDao?.getAllLogsOnce().orEmpty()
            .filter { FormatUtils.isSameCalendarDay(it.timestamp, nowMillis) }
        val existingByMemberId = memberDao.getAllMembersOnce().associateBy { it.memberId.trim().uppercase() }
        val toSave = remoteList
            .filter { dto ->
                val cleanId = dto.memberId.trim().uppercase()
                cleanId.isNotBlank() && dto.name.isNotBlank() && cleanId !in pendingDeletedIds
            }
            .map { dto ->
                val existing = existingByMemberId[dto.memberId.trim().uppercase()]
                val memberTodayLogs = todayLogs.filter { log ->
                    (existing != null && log.memberDbId == existing.id) ||
                        log.memberId.equals(dto.memberId.trim(), ignoreCase = true)
                }
                if (existing != null) {
                    if (dto.updatedAt >= existing.updatedAt) {
                        val baseRemote = dto.toEntity(
                            existingId = existing.id,
                            existingDays = existing.days,
                            existingDayTimestamps = existing.dayTimestamps,
                            existingCycleStartMillis = existing.cycleStartMillis
                        )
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

                        // Ensure timestamps are preserved from today's logs or today's remote DTO updates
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

                        baseRemote.copy(
                            days = mergedDays,
                            dayTimestamps = mergedTs,
                            updatedAt = maxOf(baseRemote.updatedAt, existing.updatedAt, mergedTs.values.maxOrNull() ?: 0L)
                        )
                    } else {
                        // Local is newer; still absorb any remote-only day payments made strictly after local update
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
                        existing.copy(
                            days = mergedDays,
                            dayTimestamps = mergedTs,
                            updatedAt = maxOf(existing.updatedAt, mergedTs.values.maxOrNull() ?: 0L)
                        )
                    }
                } else {
                    dto.toEntity(existingId = 0L)
                }
            }
        if (toSave.isNotEmpty()) {
            memberDao.insertAll(toSave)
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

        val entities = parsed.members
            .filter { it.memberId.isNotBlank() && it.name.isNotBlank() }
            .mapIndexed { idx, dto ->
                val safeSerial = if (dto.serial > 0) dto.serial else idx + 1
                dto.copy(serial = safeSerial).toEntity(existingId = 0L)
            }
        if (entities.isEmpty()) {
            return Result.failure(IllegalArgumentException("ኣብቲ ፋይል ዝተመዝገቡ ኣባላት የለዉን።"))
        }
        memberDao.deleteAll()
        memberDao.insertAll(entities)
        preferences.clearPendingDeletedMemberIds()
        preferences.markSeededDefault()
        return Result.success(entities.size to fromDifferentDevice)
    }
}
