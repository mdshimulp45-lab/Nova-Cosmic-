package com.example.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.backup.BackupPayload
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerLedgerSummary
import com.example.data.model.CustomerWithTransactions
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.data.repository.LedgerRepository
import com.example.util.BanglaFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class HomeUiState(
    val isLoading: Boolean = true,
    val totalDueAllCustomers: Double = 0.0,
    val todayCreditTotal: Double = 0.0,
    val todayCollectionTotal: Double = 0.0,
    val totalCustomerCount: Int = 0,
    val searchQuery: String = "",
    val customers: List<CustomerLedgerSummary> = emptyList()
)

data class CustomerDetailUiState(
    val customer: CustomerEntity,
    val totalCredit: Double,
    val totalPayment: Double,
    val currentDue: Double,
    val transactions: List<TransactionEntity>
)

data class PendingRestore(
    val payload: BackupPayload,
    val customerCount: Int,
    val transactionCount: Int
)

sealed class UiEvent {
    data class ShowSnackbar(val messageResId: Int) : UiEvent()
}

class LedgerViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCustomerId = MutableStateFlow<Long?>(null)
    val selectedCustomerId: StateFlow<Long?> = _selectedCustomerId.asStateFlow()

    private val _pendingRestore = MutableStateFlow<PendingRestore?>(null)
    val pendingRestore: StateFlow<PendingRestore?> = _pendingRestore.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSampleDataSeeded()
        }
    }

    val homeUiState: StateFlow<HomeUiState> = combine(
        repository.observeCustomersWithTransactions(),
        _searchQuery
    ) { allCustomers, query ->
        buildHomeUiState(allCustomers, query)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(isLoading = true)
    )

    @Suppress("OPT_IN_USAGE")
    val selectedCustomerDetail: StateFlow<CustomerDetailUiState?> = _selectedCustomerId
        .flatMapLatest { customerId ->
            if (customerId == null) {
                flowOf(null)
            } else {
                repository.observeCustomerWithTransactions(customerId).map { data ->
                    data?.toDetailState()
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private fun buildHomeUiState(
        allCustomers: List<CustomerWithTransactions>,
        query: String
    ): HomeUiState {
        val now = System.currentTimeMillis()
        var totalDueAll = 0.0
        var todayCredit = 0.0
        var todayCollection = 0.0

        val summaries = allCustomers.map { entry ->
            var credit = 0.0
            var payment = 0.0
            var lastActivity = entry.customer.createdAt

            for (tx in entry.transactions) {
                if (tx.type == TransactionType.CREDIT) {
                    credit += tx.amount
                    if (BanglaFormatters.isSameDay(tx.timestamp, now)) {
                        todayCredit += tx.amount
                    }
                } else {
                    payment += tx.amount
                    if (BanglaFormatters.isSameDay(tx.timestamp, now)) {
                        todayCollection += tx.amount
                    }
                }
                if (tx.timestamp > lastActivity) {
                    lastActivity = tx.timestamp
                }
            }

            val due = credit - payment
            totalDueAll += due

            CustomerLedgerSummary(
                customer = entry.customer,
                totalCredit = credit,
                totalPayment = payment,
                transactionCount = entry.transactions.size,
                lastActivityAt = lastActivity
            )
        }

        val sortedSummaries = summaries.sortedWith(
            compareByDescending<CustomerLedgerSummary> { it.currentDue }
                .thenByDescending { it.lastActivityAt }
                .thenBy { it.customer.name }
        )

        val trimmedQuery = query.trim()
        val filtered = if (trimmedQuery.isEmpty()) {
            sortedSummaries
        } else {
            val normalizedQueryDigits = BanglaFormatters.toEnglishDigits(trimmedQuery)
            sortedSummaries.filter { summary ->
                val nameMatches = summary.customer.name.contains(trimmedQuery, ignoreCase = true)
                val phoneNormalized = BanglaFormatters.toEnglishDigits(summary.customer.phone)
                val phoneMatches = summary.customer.phone.contains(trimmedQuery, ignoreCase = true) ||
                    (normalizedQueryDigits.isNotEmpty() && phoneNormalized.contains(normalizedQueryDigits))
                nameMatches || phoneMatches
            }
        }

        return HomeUiState(
            isLoading = false,
            totalDueAllCustomers = totalDueAll,
            todayCreditTotal = todayCredit,
            todayCollectionTotal = todayCollection,
            totalCustomerCount = allCustomers.size,
            searchQuery = query,
            customers = filtered
        )
    }

    private fun CustomerWithTransactions.toDetailState(): CustomerDetailUiState {
        var totalCredit = 0.0
        var totalPayment = 0.0
        for (tx in transactions) {
            if (tx.type == TransactionType.CREDIT) {
                totalCredit += tx.amount
            } else {
                totalPayment += tx.amount
            }
        }
        val orderedTransactions = transactions.sortedWith(
            compareByDescending<TransactionEntity> { it.timestamp }
                .thenByDescending { it.id }
        )
        return CustomerDetailUiState(
            customer = customer,
            totalCredit = totalCredit,
            totalPayment = totalPayment,
            currentDue = totalCredit - totalPayment,
            transactions = orderedTransactions
        )
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun selectCustomer(customerId: Long?) {
        _selectedCustomerId.value = customerId
    }

    fun addCustomer(name: String, phone: String, openAfterSave: Boolean = false) {
        viewModelScope.launch {
            val newId = withContext(Dispatchers.IO) {
                repository.addCustomer(name, phone)
            }
            if (openAfterSave) {
                _selectedCustomerId.value = newId
            }
            _events.emit(UiEvent.ShowSnackbar(R.string.customer_saved_message))
        }
    }

    fun updateCustomer(customer: CustomerEntity, name: String, phone: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.updateCustomer(customer, name, phone)
            }
            _events.emit(UiEvent.ShowSnackbar(R.string.customer_saved_message))
        }
    }

    fun deleteCustomer(customerId: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteCustomer(customerId)
            }
            if (_selectedCustomerId.value == customerId) {
                _selectedCustomerId.value = null
            }
        }
    }

    fun addTransaction(
        customerId: Long,
        type: TransactionType,
        amount: Double,
        timestamp: Long,
        note: String
    ) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.addTransaction(customerId, type, amount, timestamp, note)
            }
            _events.emit(UiEvent.ShowSnackbar(R.string.transaction_saved_message))
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteTransaction(transactionId)
            }
        }
    }

    fun exportBackupToUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val json = withContext(Dispatchers.IO) {
                    repository.exportBackupToJson()
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Cannot open output stream")
                }
                _events.emit(UiEvent.ShowSnackbar(R.string.backup_success_message))
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowSnackbar(R.string.backup_error_message))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun loadBackupForPreview(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val payload = withContext(Dispatchers.IO) {
                    val json = contentResolver.openInputStream(uri)?.use { inputStream ->
                        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).readText()
                    } ?: error("Cannot open input stream")
                    repository.parseBackupJson(json)
                }
                _pendingRestore.value = PendingRestore(
                    payload = payload,
                    customerCount = payload.customers.size,
                    transactionCount = payload.transactions.size
                )
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowSnackbar(R.string.restore_error_message))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun confirmRestore() {
        val pending = _pendingRestore.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withContext(Dispatchers.IO) {
                    repository.restoreFromBackup(pending.payload)
                }
                _pendingRestore.value = null
                _selectedCustomerId.value = null
                _events.emit(UiEvent.ShowSnackbar(R.string.restore_success_message))
            } catch (_: Exception) {
                _events.emit(UiEvent.ShowSnackbar(R.string.restore_error_message))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun dismissPendingRestore() {
        _pendingRestore.value = null
    }

    companion object {
        fun provideFactory(repository: LedgerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(LedgerViewModel::class.java)) {
                        return LedgerViewModel(repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
