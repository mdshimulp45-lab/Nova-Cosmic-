package com.example

import com.example.data.local.LedgerDao
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerWithTransactions
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.data.repository.LedgerRepository
import com.example.data.repository.SeedFlagStore
import com.example.ui.LedgerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dao: FakeLedgerDao
    private lateinit var seedStore: FakeSeedFlagStore
    private lateinit var repository: LedgerRepository
    private lateinit var viewModel: LedgerViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        dao = FakeLedgerDao()
        seedStore = FakeSeedFlagStore()
        repository = LedgerRepository(dao, seedStore)
        viewModel = LedgerViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial seeding populates 5 customers sorted by highest due and computes daily metrics`() = runTest {
        val state = viewModel.homeUiState.first { !it.isLoading && it.customers.size == 5 }

        assertEquals(5, state.totalCustomerCount)
        assertEquals(6900.0, state.totalDueAllCustomers, 0.01)
        assertEquals(1400.0, state.todayCreditTotal, 0.01)
        assertEquals(2500.0, state.todayCollectionTotal, 0.01)

        // Sorted by highest due: করিম (2800), রহিমা (2000), জামাল (1200), সুমন (900), কাশেম (0)
        assertEquals("মোঃ করিম মিয়া", state.customers[0].customer.name)
        assertEquals(2800.0, state.customers[0].currentDue, 0.01)
        assertEquals("রহিমা বেগম", state.customers[1].customer.name)
        assertEquals(2000.0, state.customers[1].currentDue, 0.01)
        assertEquals("হাজী আবুল কাশেম", state.customers[4].customer.name)
        assertEquals(0.0, state.customers[4].currentDue, 0.01)
    }

    @Test
    fun `search filters customers by Bangla name or phone number`() = runTest {
        viewModel.homeUiState.first { !it.isLoading && it.customers.size == 5 }

        viewModel.onSearchQueryChange("রহিমা")
        val byName = viewModel.homeUiState.first { it.searchQuery == "রহিমা" }
        assertEquals(1, byName.customers.size)
        assertEquals("রহিমা বেগম", byName.customers.first().customer.name)

        viewModel.onSearchQueryChange("০১৯১১")
        val byBanglaPhone = viewModel.homeUiState.first { it.searchQuery == "০১৯১১" }
        assertEquals(1, byBanglaPhone.customers.size)
        assertEquals("জামাল উদ্দিন", byBanglaPhone.customers.first().customer.name)
    }

    @Test
    fun `adding credit and payment updates customer detail and backup restore works`() = runTest {
        val initial = viewModel.homeUiState.first { !it.isLoading && it.customers.size == 5 }
        val jamalId = initial.customers.first { it.customer.name == "জামাল উদ্দিন" }.customer.id

        viewModel.selectCustomer(jamalId)
        val detailBefore = viewModel.selectedCustomerDetail.first { it != null }
        assertNotNull(detailBefore)
        assertEquals(1200.0, detailBefore!!.currentDue, 0.01)

        viewModel.addTransaction(
            customerId = jamalId,
            type = TransactionType.CREDIT,
            amount = 300.0,
            timestamp = System.currentTimeMillis(),
            note = "নতুন বাকি"
        )
        advanceUntilIdle()

        val detailAfterCredit = viewModel.selectedCustomerDetail.first {
            it != null && it.currentDue == 1500.0
        }
        assertEquals(1500.0, detailAfterCredit!!.currentDue, 0.01)

        // Backup & restore round-trip
        val json = repository.exportBackupToJson()
        repository.addCustomer("টেস্ট ক্রেতা", "01799999999")
        assertEquals(6, dao.getCustomerCount())

        val payload = repository.parseBackupJson(json)
        repository.restoreFromBackup(payload)
        assertEquals(5, dao.getCustomerCount())
    }
}

private class FakeSeedFlagStore : SeedFlagStore {
    private var seeded = false
    override fun isSampleSeeded(): Boolean = seeded
    override fun markSampleSeeded() {
        seeded = true
    }
}

private class FakeLedgerDao : LedgerDao {
    private var nextCustomerId = 1L
    private var nextTxId = 1L
    private val customersFlow = MutableStateFlow<List<CustomerEntity>>(emptyList())
    private val transactionsFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())

    private fun combinedList(): List<CustomerWithTransactions> {
        val txsByCustomer = transactionsFlow.value.groupBy { it.customerId }
        return customersFlow.value.map { c ->
            CustomerWithTransactions(customer = c, transactions = txsByCustomer[c.id].orEmpty())
        }
    }

    override fun observeCustomersWithTransactions(): Flow<List<CustomerWithTransactions>> =
        transactionsFlow.map { combinedList() }

    override fun observeCustomerWithTransactions(customerId: Long): Flow<CustomerWithTransactions?> =
        transactionsFlow.map { combinedList().firstOrNull { it.customer.id == customerId } }

    override suspend fun getAllCustomersOnce(): List<CustomerEntity> = customersFlow.value

    override suspend fun getAllTransactionsOnce(): List<TransactionEntity> = transactionsFlow.value

    override suspend fun getCustomerCount(): Int = customersFlow.value.size

    override suspend fun insertCustomer(customer: CustomerEntity): Long {
        val assignedId = if (customer.id == 0L) nextCustomerId++ else customer.id
        val saved = customer.copy(id = assignedId)
        customersFlow.value = customersFlow.value.filterNot { it.id == assignedId } + saved
        transactionsFlow.value = transactionsFlow.value.toList()
        return assignedId
    }

    override suspend fun updateCustomer(customer: CustomerEntity) {
        customersFlow.value = customersFlow.value.map { if (it.id == customer.id) customer else it }
        transactionsFlow.value = transactionsFlow.value.toList()
    }

    override suspend fun deleteCustomerById(customerId: Long) {
        customersFlow.value = customersFlow.value.filterNot { it.id == customerId }
        transactionsFlow.value = transactionsFlow.value.filterNot { it.customerId == customerId }
    }

    override suspend fun insertTransaction(transaction: TransactionEntity): Long {
        val assignedId = if (transaction.id == 0L) nextTxId++ else transaction.id
        val saved = transaction.copy(id = assignedId)
        transactionsFlow.value = transactionsFlow.value.filterNot { it.id == assignedId } + saved
        return assignedId
    }

    override suspend fun deleteTransactionById(transactionId: Long) {
        transactionsFlow.value = transactionsFlow.value.filterNot { it.id == transactionId }
    }

    override suspend fun deleteAllTransactions() {
        transactionsFlow.value = emptyList()
    }

    override suspend fun deleteAllCustomers() {
        customersFlow.value = emptyList()
    }

    override suspend fun insertCustomers(customers: List<CustomerEntity>) {
        customers.forEach { insertCustomer(it) }
    }

    override suspend fun insertTransactions(transactions: List<TransactionEntity>) {
        transactions.forEach { insertTransaction(it) }
    }
}
