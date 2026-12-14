package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BakirKhataDatabase
import com.example.data.model.TransactionType
import com.example.data.repository.LedgerRepository
import com.example.util.IntentHelpers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: BakirKhataDatabase
    private lateinit var repository: LedgerRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("bakir_khata_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        database = Room.inMemoryDatabaseBuilder(context, BakirKhataDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LedgerRepository(database.ledgerDao(), context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches Bakir Khata in Bangla`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("বাকির খাতা", appName)
    }

    @Test
    fun `sample seeding creates 5 customers and backup restore preserves data`() = runTest {
        repository.ensureSampleDataSeeded()
        val customers = repository.observeCustomersWithTransactions().first()
        assertEquals(5, customers.size)

        val karim = customers.first { it.customer.name == "মোঃ করিম মিয়া" }
        val karimDue = karim.transactions.sumOf {
            if (it.type == TransactionType.CREDIT) it.amount else -it.amount
        }
        assertEquals(2800.0, karimDue, 0.01)

        // Export JSON, mutate DB, then restore from backup JSON
        val json = repository.exportBackupToJson()
        repository.addCustomer("নতুন ক্রেতা", "01700000000")
        assertEquals(6, repository.observeCustomersWithTransactions().first().size)

        val payload = repository.parseBackupJson(json)
        repository.restoreFromBackup(payload)
        val restored = repository.observeCustomersWithTransactions().first()
        assertEquals(5, restored.size)
    }

    @Test
    fun `whatsapp message includes customer name and bangla due amount`() {
        val msg = IntentHelpers.buildWhatsAppMessage(context, "মোঃ করিম মিয়া", 2800.0)
        assertTrue(msg.contains("মোঃ করিম মিয়া"))
        assertTrue(msg.contains("২,৮০০"))
        val uri = IntentHelpers.buildWhatsAppUri("01712345678", msg)
        assertTrue(uri.toString().startsWith("https://wa.me/8801712345678?text="))
    }
}
