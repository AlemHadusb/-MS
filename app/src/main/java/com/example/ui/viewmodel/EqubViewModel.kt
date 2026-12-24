package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.EqubDatabase
import com.example.data.local.SecuritySettingsState
import com.example.data.model.EqubCashier
import com.example.data.model.EqubMember
import com.example.data.model.EqubSummary
import com.example.data.model.MemberFilter
import com.example.data.model.PaymentLog
import com.example.data.model.TodayPaymentFilter
import com.example.data.remote.GoogleSheetSyncService
import com.example.data.repository.EqubRepository
import com.example.security.FormatUtils
import com.example.security.SecurityUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthSession {
    data object LoggedOut : AuthSession
    data object Admin : AuthSession
    data class Cashier(
        val cashierId: Long,
        val name: String,
        val username: String,
        val phone: String
    ) : AuthSession
    data class MemberReadOnly(
        val memberId: String,
        val phone: String,
        val dbRowId: Long,
        val fetchedOnline: Boolean
    ) : AuthSession
}

enum class MainTab {
    DASHBOARD,
    MEMBERS,
    QUICK_PAYMENT,
    REPORT,
    SETTINGS
}

data class CollectorDailySummary(
    val username: String,
    val displayName: String,
    val role: String,
    val todayAmount: Long,
    val todayPaymentCount: Int
)

data class EqubUiState(
    val isInitialized: Boolean = false,
    val session: AuthSession = AuthSession.LoggedOut,
    val activeTab: MainTab = MainTab.DASHBOARD,
    val quickPaymentReturnTab: MainTab = MainTab.SETTINGS,
    val selectedMemberProfileId: Long? = null,
    val isOnline: Boolean = false,
    val isAutoTimeEnabled: Boolean = true,
    val loginError: String? = null,
    val isLoggingIn: Boolean = false,
    val isSyncing: Boolean = false,
    val snackbarMessage: String? = null,
    val searchQuery: String = "",
    val memberFilter: MemberFilter = MemberFilter.ALL,
    val todayPaymentFilter: TodayPaymentFilter = TodayPaymentFilter.ALL,
    val selectedCollectorFilter: String = EqubViewModel.COLLECTOR_FILTER_ALL,
    val settings: SecuritySettingsState = SecuritySettingsState()
)

class EqubViewModel(application: Application) : AndroidViewModel(application) {
    private val database = EqubDatabase.getInstance(application)
    private val preferences = AppPreferences(application)
    private val syncService = GoogleSheetSyncService()
    private val repository = EqubRepository(
        memberDao = database.memberDao(),
        preferences = preferences,
        syncService = syncService,
        cashierDao = database.cashierDao(),
        paymentLogDao = database.paymentLogDao()
    )

    private val _uiState = MutableStateFlow(EqubUiState())
    val uiState: StateFlow<EqubUiState> = _uiState.asStateFlow()

    val allMembers: StateFlow<List<EqubMember>> = repository.membersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cashiers: StateFlow<List<EqubCashier>> = repository.cashiersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentLogs: StateFlow<List<PaymentLog>> = repository.paymentLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val dayTicker = MutableStateFlow(System.currentTimeMillis())

    val summary: StateFlow<EqubSummary> = combine(
        allMembers,
        dayTicker
    ) { members, nowMillis ->
        computeSummary(members, nowMillis)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EqubSummary())

    val filteredMembers: StateFlow<List<EqubMember>> = combine(
        allMembers,
        paymentLogs,
        _uiState,
        dayTicker
    ) { members, logs, state, nowMillis ->
        val query = state.searchQuery.trim()
        val collectorFilter = state.selectedCollectorFilter.trim().uppercase()
        val applyCollectorFilter = state.session is AuthSession.Admin &&
            collectorFilter != COLLECTOR_FILTER_ALL

        val todayCollectedMemberDbIds = if (applyCollectorFilter) {
            logs.filter { log ->
                FormatUtils.isSameCalendarDay(log.timestamp, nowMillis) &&
                    matchesCollectorFilter(log, collectorFilter)
            }.map { it.memberDbId }.toSet()
        } else {
            emptySet()
        }

        members.filter { member ->
            val matchesFilter = when (state.memberFilter) {
                MemberFilter.ALL -> true
                MemberFilter.NEGATIVE -> member.balance < 0L
                MemberFilter.POSITIVE -> member.balance > 0L
                MemberFilter.ZERO -> member.balance == 0L
            }
            val matchesTodayPayment = if (state.session !is AuthSession.Cashier) {
                true
            } else {
                when (state.todayPaymentFilter) {
                    TodayPaymentFilter.ALL -> true
                    TodayPaymentFilter.PAID_TODAY -> member.hasPaidToday(nowMillis, logs)
                    TodayPaymentFilter.UNPAID_TODAY -> !member.hasPaidToday(nowMillis, logs)
                }
            }
            val matchesCollector = if (!applyCollectorFilter) {
                true
            } else {
                member.id in todayCollectedMemberDbIds
            }
            val matchesQuery = if (query.isEmpty()) {
                true
            } else {
                member.name.contains(query, ignoreCase = true) ||
                    member.memberId.contains(query, ignoreCase = true) ||
                    member.phone.contains(query, ignoreCase = true)
            }
            matchesFilter && matchesTodayPayment && matchesCollector && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var lastActivityElapsedMs: Long = System.currentTimeMillis()
    private var inactivityTickerJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var lastObservedOnline: Boolean? = null
    private var lastObservedUrl: String = ""
    private var pendingResyncAfterCurrent: Boolean = false
    private var pendingResyncSilent: Boolean = true

    init {
        viewModelScope.launch {
            repository.initializeApp()
            refreshAutoTimeStatus()
            _uiState.update { it.copy(isInitialized = true) }
            maybeAutoSync(silentSnackbar = true)
        }
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                val previousUrl = lastObservedUrl
                lastObservedUrl = settings.webAppUrl
                _uiState.update { it.copy(settings = settings) }
                if (settings.webAppUrl.isNotBlank() && settings.webAppUrl != previousUrl) {
                    maybeAutoSync(silentSnackbar = true)
                }
            }
        }
        observeConnectivity(application)
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                dayTicker.value = System.currentTimeMillis()
                maybeAutoSync(silentSnackbar = true)
            }
        }
    }

    private fun observeConnectivity(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val initialOnline = isCurrentlyConnected(cm)
        lastObservedOnline = initialOnline
        _uiState.update { it.copy(isOnline = initialOnline) }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                handleConnectivityChange(isCurrentlyConnected(cm))
            }

            override fun onLost(network: Network) {
                handleConnectivityChange(isCurrentlyConnected(cm))
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                handleConnectivityChange(isCurrentlyConnected(cm))
            }
        }
        networkCallback = callback
        try {
            cm.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
        } catch (_: Exception) {
            // Fallback to snapshot
        }
    }

    private fun handleConnectivityChange(nowOnline: Boolean) {
        val wasOnline = lastObservedOnline
        lastObservedOnline = nowOnline
        _uiState.update { it.copy(isOnline = nowOnline) }
        if ((wasOnline == null || !wasOnline) && nowOnline) {
            maybeAutoSync(silentSnackbar = false)
        }
    }

    private fun maybeAutoSync(silentSnackbar: Boolean = false) {
        val state = _uiState.value
        val eligibleRole = state.session is AuthSession.Cashier || state.session is AuthSession.Admin
        if (!eligibleRole ||
            !state.isInitialized ||
            !state.isOnline ||
            state.settings.webAppUrl.isBlank()
        ) {
            return
        }
        if (state.isSyncing) {
            pendingResyncAfterCurrent = true
            pendingResyncSilent = pendingResyncSilent && silentSnackbar
            return
        }
        syncWithGoogleSheet(isAuto = true, silentSnackbar = silentSnackbar)
    }

    private fun isCurrentlyConnected(cm: ConnectivityManager): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun refreshAutoTimeStatus() {
        val autoTimeOk = SecurityUtils.isAutomaticDateTimeEnabled(getApplication())
        _uiState.update { it.copy(isAutoTimeEnabled = autoTimeOk) }
    }

    fun recordUserActivity() {
        lastActivityElapsedMs = System.currentTimeMillis()
    }

    private fun startAdminInactivityWatcher() {
        inactivityTickerJob?.cancel()
        lastActivityElapsedMs = System.currentTimeMillis()
        inactivityTickerJob = viewModelScope.launch {
            while (true) {
                delay(5_000L)
                val currentSession = _uiState.value.session
                if (currentSession is AuthSession.Admin || currentSession is AuthSession.Cashier) {
                    val idleMs = System.currentTimeMillis() - lastActivityElapsedMs
                    if (idleMs >= ADMIN_IDLE_TIMEOUT_MS) {
                        logout(reason = "ን5 ደቒቓ ስለዘይተንቀሳቐሱ ንደሕንነት ተዓፅዩ ኣሎ።")
                        break
                    }
                } else {
                    break
                }
            }
        }
    }

    fun loginAdmin(pin: String) {
        viewModelScope.launch {
            refreshAutoTimeStatus()
            val state = _uiState.value

            if (!state.settings.isDeviceBindingValid) {
                _uiState.update {
                    it.copy(
                        loginError = "እዚ መሳርሒ ፍቓድ የብሉን (Device Binding ኣይተሰማምዐን)። ዝተቐድሐ ዳታ ብዘይፍቓድ ክኽፈት ኣይክእልን።"
                    )
                }
                return@launch
            }

            if (state.settings.autoTimeCheckEnabled && !state.isAutoTimeEnabled) {
                _uiState.update {
                    it.copy(
                        loginError = "ኣውቶማቲክ ሰዓትን ዕለትን ስልክኹም ኣይተኸፈተን። ንደሕንነት ኣመሓዳሪ መጀመርያ ኣብ Settings > Date & Time ኣውቶማቲክ ወልዑ።"
                    )
                }
                return@launch
            }

            if (pin.length != 4) {
                _uiState.update { it.copy(loginError = "በጃኹም 4 ኣሃዛት PIN የእትዉ።") }
                return@launch
            }

            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            val valid = repository.verifyAdminPin(pin)
            if (valid) {
                repository.markUnlockedWithPinOnce()
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        session = AuthSession.Admin,
                        activeTab = MainTab.DASHBOARD,
                        selectedMemberProfileId = null,
                        loginError = null
                    )
                }
                startAdminInactivityWatcher()
                maybeAutoSync(silentSnackbar = false)
            } else {
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginError = "ዘእተውዎ PIN ጌጋ እዩ። በጃኹም ደጊሞም ይፈትኑ።"
                    )
                }
            }
        }
    }

    fun loginAdminWithBiometric() {
        viewModelScope.launch {
            refreshAutoTimeStatus()
            val state = _uiState.value

            if (!state.settings.isDeviceBindingValid) {
                _uiState.update {
                    it.copy(
                        loginError = "እዚ መሳርሒ ፍቓድ የብሉን (Device Binding ኣይተሰማምዐን)። ዝተቐድሐ ዳታ ብዘይፍቓድ ክኽፈት ኣይክእልን።"
                    )
                }
                return@launch
            }

            if (state.settings.autoTimeCheckEnabled && !state.isAutoTimeEnabled) {
                _uiState.update {
                    it.copy(
                        loginError = "ኣውቶማቲክ ሰዓትን ዕለትን ስልክኹም ኣይተኸፈተን። ንደሕንነት ኣመሓዳሪ መጀመርያ ኣብ Settings > Date & Time ኣውቶማቲክ ወልዑ።"
                    )
                }
                return@launch
            }

            if (!state.settings.hasUnlockedWithPinOnce || !state.settings.biometricEnabled) {
                _uiState.update {
                    it.copy(loginError = "መጀመርያ ብPIN ምእታው የድሊ እዩ።")
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isLoggingIn = false,
                    session = AuthSession.Admin,
                    activeTab = MainTab.DASHBOARD,
                    selectedMemberProfileId = null,
                    loginError = null
                )
            }
            startAdminInactivityWatcher()
            maybeAutoSync(silentSnackbar = false)
        }
    }

    fun loginCashier(identifier: String, pin: String) {
        viewModelScope.launch {
            refreshAutoTimeStatus()
            val state = _uiState.value

            if (!state.settings.isDeviceBindingValid) {
                _uiState.update {
                    it.copy(
                        loginError = "እዚ መሳርሒ ፍቓድ የብሉን (Device Binding ኣይተሰማምዐን)።"
                    )
                }
                return@launch
            }

            if (state.settings.autoTimeCheckEnabled && !state.isAutoTimeEnabled) {
                _uiState.update {
                    it.copy(
                        loginError = "ኣውቶማቲክ ሰዓትን ዕለትን ስልክኹም ኣይተኸፈተን። መጀመርያ ኣብ Settings > Date & Time ኣውቶማቲክ ወልዑ።"
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            val result = repository.loginCashier(identifier, pin)
            result.fold(
                onSuccess = { cashier ->
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            session = AuthSession.Cashier(
                                cashierId = cashier.id,
                                name = cashier.name,
                                username = cashier.username,
                                phone = cashier.phone
                            ),
                            selectedMemberProfileId = null,
                            todayPaymentFilter = TodayPaymentFilter.ALL,
                            loginError = null
                        )
                    }
                    startAdminInactivityWatcher()
                    maybeAutoSync(silentSnackbar = false)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = error.message ?: "መእተዊ ካሸር ኣይተሳኽዐን።"
                        )
                    }
                }
            )
        }
    }

    fun getSuggestedCashierUsername(onResult: (String) -> Unit) {
        viewModelScope.launch {
            onResult(repository.getNextCashierUsername())
        }
    }

    fun addCashier(
        name: String,
        username: String,
        phone: String,
        pin: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_uiState.value.session !is AuthSession.Admin) {
            showMessage("ካሸር ምውሳኽ ብኣመሓዳሪ ጥራይ ይፍቀድ።")
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            val result = repository.addCashier(name, username, phone, pin)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(snackbarMessage = "ሓድሽ ካሸር '$name' ብዓወት ተወሲኹ ኣሎ።") }
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "ካሸር ምውሳኽ ኣይተኻእለን።") }
                }
            )
        }
    }

    fun toggleCashierActive(cashier: EqubCashier, active: Boolean) {
        if (_uiState.value.session !is AuthSession.Admin) return
        recordUserActivity()
        viewModelScope.launch {
            repository.toggleCashierActive(cashier, active)
            _uiState.update {
                it.copy(
                    snackbarMessage = if (active) {
                        "${cashier.name} ተኸፊቱ ኣሎ።"
                    } else {
                        "${cashier.name} ተዓፅዩ ኣሎ።"
                    }
                )
            }
        }
    }

    fun resetCashierPin(cashier: EqubCashier, newPin: String, onDone: (Boolean) -> Unit) {
        if (_uiState.value.session !is AuthSession.Admin) {
            onDone(false)
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            val result = repository.resetCashierPin(cashier, newPin)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(snackbarMessage = "PIN ናይ ${cashier.name} ተቐይሩ ኣሎ።") }
                    onDone(true)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "PIN ምቕያር ኣይተኻእለን።") }
                    onDone(false)
                }
            )
        }
    }

    fun deleteCashier(cashier: EqubCashier) {
        if (_uiState.value.session !is AuthSession.Admin) return
        recordUserActivity()
        viewModelScope.launch {
            repository.deleteCashier(cashier)
            _uiState.update { it.copy(snackbarMessage = "ካሸር ${cashier.name} ተሰሪዙ ኣሎ።") }
        }
    }

    fun loginMember(memberId: String, phone: String) {
        if (memberId.isBlank() || phone.isBlank()) {
            _uiState.update { it.copy(loginError = "በጃኹም መፍለይ ቁፅርን ስልክን የእትዉ።") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            val result = repository.loginMember(memberId, phone, _uiState.value.isOnline)
            result.fold(
                onSuccess = { (member, fetchedOnline) ->
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            session = AuthSession.MemberReadOnly(
                                memberId = member.memberId,
                                phone = member.phone,
                                dbRowId = member.id,
                                fetchedOnline = fetchedOnline
                            ),
                            selectedMemberProfileId = member.id,
                            loginError = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = error.message ?: "መእተዊ ሓበሬታ ኣይተረኸበን።"
                        )
                    }
                }
            )
        }
    }

    fun refreshReadOnlyMember() {
        val session = _uiState.value.session as? AuthSession.MemberReadOnly ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = repository.refreshMemberFromRemote(session.memberId, session.phone)
            result.fold(
                onSuccess = { member ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            session = session.copy(dbRowId = member.id, fetchedOnline = true),
                            snackbarMessage = "ዝተሓደሰ ሓበሬታ ካብ Google Sheet ተረኺቡ ኣሎ።"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            snackbarMessage = err.message ?: "ምሕዳስ ኣይተኻእለን።"
                        )
                    }
                }
            )
        }
    }

    fun logout(reason: String? = null) {
        inactivityTickerJob?.cancel()
        _uiState.update {
            it.copy(
                session = AuthSession.LoggedOut,
                selectedMemberProfileId = null,
                todayPaymentFilter = TodayPaymentFilter.ALL,
                selectedCollectorFilter = COLLECTOR_FILTER_ALL,
                loginError = reason
            )
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginError = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun selectTab(tab: MainTab) {
        recordUserActivity()
        _uiState.update {
            it.copy(
                activeTab = tab,
                selectedMemberProfileId = null
            )
        }
    }

    fun openQuickPayment(fromTab: MainTab) {
        recordUserActivity()
        _uiState.update {
            it.copy(
                quickPaymentReturnTab = fromTab,
                activeTab = MainTab.QUICK_PAYMENT,
                selectedMemberProfileId = null
            )
        }
    }

    fun closeQuickPayment() {
        recordUserActivity()
        _uiState.update {
            it.copy(
                activeTab = it.quickPaymentReturnTab,
                selectedMemberProfileId = null
            )
        }
    }

    fun openMemberProfile(memberDbId: Long) {
        recordUserActivity()
        _uiState.update { it.copy(selectedMemberProfileId = memberDbId) }
    }

    fun closeMemberProfile() {
        recordUserActivity()
        _uiState.update { it.copy(selectedMemberProfileId = null) }
    }

    fun updateSearchQuery(query: String) {
        recordUserActivity()
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun updateMemberFilter(filter: MemberFilter) {
        recordUserActivity()
        _uiState.update { it.copy(memberFilter = filter) }
    }

    fun updateTodayPaymentFilter(filter: TodayPaymentFilter) {
        recordUserActivity()
        _uiState.update { state ->
            val next = if (state.todayPaymentFilter == filter) TodayPaymentFilter.ALL else filter
            state.copy(todayPaymentFilter = next)
        }
    }

    fun updateCollectorFilter(collectorUsername: String) {
        recordUserActivity()
        _uiState.update {
            it.copy(selectedCollectorFilter = collectorUsername.trim().uppercase().ifBlank { COLLECTOR_FILTER_ALL })
        }
    }

    fun getSuggestedNextSerialAndId(onResult: (Int, String) -> Unit) {
        viewModelScope.launch {
            val (serial, memberId) = repository.getNextSerialAndMemberId()
            onResult(serial, memberId)
        }
    }

    fun addNewMember(
        serial: Int,
        name: String,
        memberId: String,
        phone: String,
        dailyRate: Long,
        taken: Long,
        serviceFee: Long,
        onSuccess: () -> Unit = {}
    ) {
        if (_uiState.value.session !is AuthSession.Admin) {
            showMessage("ሓድሽ ኣባል ምምዝጋብ ብኣመሓዳሪ ጥራይ ይፍቀድ።")
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            val result = repository.saveNewMember(
                serial = serial,
                name = name,
                memberId = memberId,
                phone = phone,
                dailyRate = dailyRate,
                taken = taken,
                serviceFee = serviceFee
            )
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(snackbarMessage = "ሓድሽ ኣባል '$name' ብዓወት ተመዝጊቡ ኣሎ።") }
                    onSuccess()
                    maybeAutoSync(silentSnackbar = true)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "ምምዝጋብ ኣይተኻእለን።") }
                }
            )
        }
    }

    fun updateMemberDetails(
        id: Long,
        serial: Int,
        name: String,
        memberId: String,
        phone: String,
        dailyRate: Long,
        taken: Long,
        serviceFee: Long,
        onSuccess: () -> Unit = {}
    ) {
        if (_uiState.value.session !is AuthSession.Admin) {
            showMessage("ሓበሬታ ኣባል ምምሕያሽ ብኣመሓዳሪ ጥራይ ይፍቀድ።")
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            val result = repository.updateMemberDetails(
                id = id,
                serial = serial,
                name = name,
                memberId = memberId,
                phone = phone,
                dailyRate = dailyRate,
                taken = taken,
                serviceFee = serviceFee
            )
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(snackbarMessage = "ሓበሬታ ኣባል ተመሓይሹ ኣሎ።") }
                    onSuccess()
                    maybeAutoSync(silentSnackbar = true)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "ምምሕያሽ ኣይተኻእለን።") }
                }
            )
        }
    }

    fun recordDayPayment(memberDbId: Long, day: Int, amount: Long, onDone: () -> Unit = {}) {
        val currentSession = _uiState.value.session
        val isCashier = currentSession is AuthSession.Cashier
        if (currentSession !is AuthSession.Admin && !isCashier) {
            showMessage("ክፍሊት ምምዝጋብ ኣይተፈቐደን።")
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            val result = repository.recordDayPayment(
                memberId = memberDbId,
                day = day,
                amount = amount,
                collectorName = if (currentSession is AuthSession.Cashier) currentSession.name else "ኣመሓዳሪ",
                collectorUsername = if (currentSession is AuthSession.Cashier) currentSession.username else "ADMIN",
                collectorRole = if (isCashier) "CASHIER" else "ADMIN",
                isCashierRestricted = isCashier
            )
            result.fold(
                onSuccess = { member ->
                    val msg = if (amount > 0L) {
                        "${member.name} — መዓልቲ $day (${amount} ብር) ተመዝጊቡ ኣሎ።"
                    } else {
                        "${member.name} — መዓልቲ $day ተሰሪዙ ኣሎ።"
                    }
                    _uiState.update { it.copy(snackbarMessage = msg) }
                    onDone()
                    maybeAutoSync(silentSnackbar = true)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "ክፍሊት ምምዝጋብ ኣይተኻእለን።") }
                }
            )
        }
    }

    fun recordMultiDayPayments(
        memberDbId: Long,
        days: Set<Int>,
        perDayAmount: Long,
        onDone: () -> Unit = {}
    ) {
        val currentSession = _uiState.value.session
        val isCashier = currentSession is AuthSession.Cashier
        if (currentSession !is AuthSession.Admin && !isCashier) {
            showMessage("ክፍሊት ምምዝጋብ ኣይተፈቐደን።")
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            val result = repository.recordMultiDayPayments(
                memberId = memberDbId,
                days = days,
                perDayAmount = perDayAmount,
                collectorName = if (currentSession is AuthSession.Cashier) currentSession.name else "ኣመሓዳሪ",
                collectorUsername = if (currentSession is AuthSession.Cashier) currentSession.username else "ADMIN",
                collectorRole = if (isCashier) "CASHIER" else "ADMIN",
                isCashierRestricted = isCashier
            )
            result.fold(
                onSuccess = { member ->
                    val count = days.size
                    val msg = if (perDayAmount > 0L) {
                        "${member.name} — $count መዓልታት (${FormatUtils.formatBirr(count * perDayAmount)}) ብሓንሳብ ተመዝጊቡ ኣሎ።"
                    } else {
                        "${member.name} — $count መዓልታት ተሰሪዙ ኣሎ።"
                    }
                    _uiState.update { it.copy(snackbarMessage = msg) }
                    onDone()
                    maybeAutoSync(silentSnackbar = true)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "ክፍሊት ምምዝጋብ ኣይተኻእለን።") }
                }
            )
        }
    }

    fun recordBatchMembersDailyPayments(
        memberDbIds: Set<Long>,
        onDone: () -> Unit = {}
    ) {
        val currentSession = _uiState.value.session
        val isCashier = currentSession is AuthSession.Cashier
        if (currentSession !is AuthSession.Admin && !isCashier) {
            showMessage("ክፍሊት ምምዝጋብ ኣይተፈቐደን።")
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            val result = repository.recordBatchMembersDailyPayments(
                memberIds = memberDbIds,
                collectorName = if (currentSession is AuthSession.Cashier) currentSession.name else "ኣመሓዳሪ",
                collectorUsername = if (currentSession is AuthSession.Cashier) currentSession.username else "ADMIN",
                collectorRole = if (isCashier) "CASHIER" else "ADMIN",
                isCashierRestricted = isCashier
            )
            result.fold(
                onSuccess = { batchResult ->
                    val paidCount = batchResult.updatedMembers.size
                    val skippedNote = if (batchResult.skippedCompletedCount > 0) {
                        " (${batchResult.skippedCompletedCount} ዝተዛዘሙ ተሓሊፎም)"
                    } else ""
                    val msg = "$paidCount ኣባላት (${FormatUtils.formatBirr(batchResult.totalCollectedAmount)}) ማዓልታዊ ክፍሊት ብሓንሳብ ተመዝጊቡ ኣሎ$skippedNote።"
                    _uiState.update { it.copy(snackbarMessage = msg) }
                    onDone()
                    maybeAutoSync(silentSnackbar = true)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "ብሓንሳብ ክፍሊት ምምዝጋብ ኣይተኻእለን።") }
                }
            )
        }
    }

    fun updateTakenAndServiceFee(memberDbId: Long, taken: Long, serviceFee: Long) {
        if (_uiState.value.session !is AuthSession.Admin) {
            showMessage("ዝወሰዶን ግልጋሎትን ምቕያር ብኣመሓዳሪ ጥራይ ይፍቀድ።")
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            val result = repository.updateTakenAndServiceFee(memberDbId, taken, serviceFee)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(snackbarMessage = "ዝወሰዶን ግልጋሎት ክፍሊትን ተሓዲሱ ኣሎ።") }
                    maybeAutoSync(silentSnackbar = true)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "ምሕዳስ ኣይተኻእለን።") }
                }
            )
        }
    }

    fun deleteMember(member: EqubMember) {
        if (_uiState.value.session !is AuthSession.Admin) {
            showMessage("ኣባል ምስራዝ ብኣመሓዳሪ ጥራይ ይፍቀድ።")
            return
        }
        recordUserActivity()
        viewModelScope.launch {
            repository.deleteMember(member)
            _uiState.update {
                it.copy(
                    selectedMemberProfileId = null,
                    snackbarMessage = "${member.name} ካብ መዝገብ ተሰሪዙ ኣሎ።"
                )
            }
            maybeAutoSync(silentSnackbar = true)
        }
    }

    fun saveWebAppUrl(url: String) {
        recordUserActivity()
        viewModelScope.launch {
            repository.saveWebAppUrl(url)
            _uiState.update { it.copy(snackbarMessage = "ናይ Google Sheet URL ተዓቂቡ ኣሎ።") }
            if (url.trim().isNotBlank()) {
                maybeAutoSync(silentSnackbar = false)
            }
        }
    }

    fun syncWithGoogleSheet(isAuto: Boolean = false, silentSnackbar: Boolean = false) {
        if (!isAuto) {
            recordUserActivity()
        }
        if (_uiState.value.isSyncing) {
            if (!isAuto) {
                pendingResyncAfterCurrent = true
                pendingResyncSilent = false
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = repository.syncWithGoogleSheet()
            result.fold(
                onSuccess = { count ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            snackbarMessage = if (silentSnackbar) {
                                it.snackbarMessage
                            } else if (isAuto) {
                                "ምስ Google Sheet ብኣውቶማቲክ ተመሳሲሉ ኣሎ ($count ኣባላት)።"
                            } else {
                                "ምስ Google Sheet ብዓወት ተመሳሲሉ ኣሎ ($count ኣባላት)።"
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            snackbarMessage = if (isAuto) {
                                it.snackbarMessage
                            } else {
                                err.message ?: "ምምስሳል ኣይተኻእለን።"
                            }
                        )
                    }
                }
            )
            if (pendingResyncAfterCurrent) {
                val followUpSilent = pendingResyncSilent
                pendingResyncAfterCurrent = false
                pendingResyncSilent = true
                maybeAutoSync(silentSnackbar = followUpSilent)
            }
        }
    }

    fun setAutoTimeCheckEnabled(enabled: Boolean) {
        recordUserActivity()
        viewModelScope.launch {
            repository.setAutoTimeCheckEnabled(enabled)
            _uiState.update {
                it.copy(
                    snackbarMessage = if (enabled) {
                        "ኣውቶማቲክ ሰዓትን ዕለትን ምርግጋፅ ተኸፊቱ ኣሎ።"
                    } else {
                        "ኣውቶማቲክ ሰዓትን ዕለትን ምርግጋፅ ተዓፅዩ ኣሎ።"
                    }
                )
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        recordUserActivity()
        viewModelScope.launch {
            repository.setBiometricEnabled(enabled)
            _uiState.update {
                it.copy(
                    snackbarMessage = if (enabled) {
                        "ብዓሸራ (Fingerprint) ምእታው ተኸፊቱ ኣሎ።"
                    } else {
                        "ብዓሸራ (Fingerprint) ምእታው ተዓፅዩ ኣሎ።"
                    }
                )
            }
        }
    }

    fun changeAdminPin(currentPin: String, newPin: String, onDone: (Boolean) -> Unit) {
        recordUserActivity()
        if (newPin.length != 4 || newPin.any { !it.isDigit() }) {
            _uiState.update { it.copy(snackbarMessage = "ሓድሽ PIN 4 ኣሃዛት ክኸውን ኣለዎ።") }
            onDone(false)
            return
        }
        viewModelScope.launch {
            val changed = repository.changeAdminPin(currentPin, newPin)
            if (changed) {
                _uiState.update { it.copy(snackbarMessage = "PIN ብዓወት ተቐይሩ ኣሎ።") }
            } else {
                _uiState.update { it.copy(snackbarMessage = "ዘሎ PIN ጌጋ እዩ።") }
            }
            onDone(changed)
        }
    }

    fun rebindCurrentDevice() {
        viewModelScope.launch {
            repository.rebindDevice()
            _uiState.update {
                it.copy(
                    loginError = null,
                    snackbarMessage = "መፍለይ መሳርሒ (Device ID) ተሓዲሱ ኣሎ።"
                )
            }
        }
    }

    suspend fun generateCsvContent(): String = repository.exportCsvString()

    suspend fun generateXlsxBytes(filter: MemberFilter): ByteArray = repository.exportXlsxBytes(filter)

    suspend fun generateJsonContent(): String = repository.exportJsonString()

    fun importBackupBytes(bytes: ByteArray, fileNameHint: String = "") {
        recordUserActivity()
        viewModelScope.launch {
            val isZipXlsx = (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) ||
                fileNameHint.endsWith(".xlsx", ignoreCase = true)
            if (isZipXlsx) {
                val result = repository.importXlsxBackup(bytes)
                result.fold(
                    onSuccess = { count ->
                        _uiState.update {
                            it.copy(snackbarMessage = "Excel (.xlsx) Backup ብዓወት ተመሊሱ ኣሎ ($count ኣባላት)።")
                        }
                        maybeAutoSync(silentSnackbar = true)
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(snackbarMessage = err.message ?: "Excel Backup ምምላስ ኣይተኻእለን።")
                        }
                    }
                )
            } else {
                val jsonText = bytes.toString(Charsets.UTF_8)
                val result = repository.importJsonBackup(jsonText)
                result.fold(
                    onSuccess = { (count, diffDevice) ->
                        val warning = if (diffDevice) {
                            " ($count ኣባላት ካብ ካልእ መሳርሒ ተወሲዶም ኣለዉ)"
                        } else {
                            " ($count ኣባላት)"
                        }
                        _uiState.update {
                            it.copy(snackbarMessage = "Backup ብዓወት ተመሊሱ ኣሎ$warning።")
                        }
                        maybeAutoSync(silentSnackbar = true)
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(snackbarMessage = err.message ?: "Backup ምምላስ ኣይተኻእለን።")
                        }
                    }
                )
            }
        }
    }

    fun importJsonBackup(jsonText: String) {
        importBackupBytes(jsonText.toByteArray(Charsets.UTF_8), "backup.json")
    }

    override fun onCleared() {
        super.onCleared()
        inactivityTickerJob?.cancel()
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val cb = networkCallback
        if (cm != null && cb != null) {
            try {
                cm.unregisterNetworkCallback(cb)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        const val ADMIN_IDLE_TIMEOUT_MS = 5 * 60 * 1000L
        const val COLLECTOR_FILTER_ALL = "ALL"
        const val COLLECTOR_FILTER_ADMIN = "ADMIN"

        fun matchesCollectorFilter(log: PaymentLog, collectorFilter: String): Boolean {
            val normalizedFilter = collectorFilter.trim().uppercase()
            return when {
                normalizedFilter.isBlank() || normalizedFilter == COLLECTOR_FILTER_ALL -> true
                normalizedFilter == COLLECTOR_FILTER_ADMIN ->
                    log.collectorRole.equals("ADMIN", ignoreCase = true) ||
                        log.collectorUsername.equals("ADMIN", ignoreCase = true)
                else -> log.collectorUsername.trim().uppercase() == normalizedFilter
            }
        }

        fun computeTodayCollectorSummaries(
            cashiers: List<EqubCashier>,
            paymentLogs: List<PaymentLog>,
            referenceMillis: Long = System.currentTimeMillis()
        ): List<CollectorDailySummary> {
            val todayLogs = paymentLogs.filter { FormatUtils.isSameCalendarDay(it.timestamp, referenceMillis) }
            val byCode = linkedMapOf<String, MutableList<PaymentLog>>()

            // Ensure every registered cashier appears (e.g., C001, C002) even with 0 collected today
            val cashierMap = cashiers.sortedBy { it.username.trim().uppercase() }
                .associateBy { it.username.trim().uppercase() }

            cashierMap.keys.forEach { code ->
                byCode[code] = mutableListOf()
            }

            todayLogs.forEach { log ->
                val code = if (log.collectorRole.equals("ADMIN", ignoreCase = true)) {
                    COLLECTOR_FILTER_ADMIN
                } else {
                    log.collectorUsername.trim().uppercase().ifBlank { COLLECTOR_FILTER_ADMIN }
                }
                byCode.getOrPut(code) { mutableListOf() }.add(log)
            }

            val summaries = mutableListOf<CollectorDailySummary>()
            byCode.forEach { (code, logs) ->
                val registered = cashierMap[code]
                val displayName = when {
                    registered != null -> registered.name
                    code == COLLECTOR_FILTER_ADMIN -> "ኣመሓዳሪ"
                    else -> logs.firstOrNull()?.collectorName?.ifBlank { code } ?: code
                }
                val role = if (code == COLLECTOR_FILTER_ADMIN) "ADMIN" else "CASHIER"
                summaries.add(
                    CollectorDailySummary(
                        username = code,
                        displayName = displayName,
                        role = role,
                        todayAmount = logs.sumOf { it.amount },
                        todayPaymentCount = logs.size
                    )
                )
            }

            return summaries.sortedWith(
                compareBy<CollectorDailySummary> { it.role != "CASHIER" }
                    .thenBy { it.username }
            )
        }

        fun computeSummary(
            members: List<EqubMember>,
            referenceMillis: Long = System.currentTimeMillis()
        ): EqubSummary {
            return EqubSummary(
                totalMembers = members.size,
                todayIncome = members.sumOf { it.collectedOnDay(referenceMillis) },
                totalCollected = members.sumOf { it.collected },
                totalTaken = members.sumOf { it.effectiveTaken },
                totalServiceFee = members.sumOf { it.effectiveServiceFee },
                netBalance = members.sumOf { it.balance },
                negativeCount = members.count { it.balance < 0L },
                positiveCount = members.count { it.balance > 0L },
                zeroCount = members.count { it.balance == 0L }
            )
        }
    }
}
