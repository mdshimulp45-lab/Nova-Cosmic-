package com.example

import com.example.data.backup.BackupManager
import com.example.data.model.CustomerEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.util.BanglaFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BakirKhataUnitTest {

    @Test
    fun `formatBanglaTaka formats South Asian grouping in Bangla digits`() {
        assertEquals("৳ ২,৮০০", BanglaFormatters.formatBanglaTaka(2800.0))
        assertEquals("৳ ১,২৫,০০০", BanglaFormatters.formatBanglaTaka(125000.0))
        assertEquals("৳ ০", BanglaFormatters.formatBanglaTaka(0.0))
        assertEquals("৳ ১,৫০০.৫", BanglaFormatters.formatBanglaTaka(1500.5))
    }

    @Test
    fun `parseAmount supports both English and Bangla digits`() {
        assertEquals(500.0, BanglaFormatters.parseAmount("500")!!, 0.001)
        assertEquals(1250.0, BanglaFormatters.parseAmount("১,২৫০")!!, 0.001)
        assertNull(BanglaFormatters.parseAmount("0"))
        assertNull(BanglaFormatters.parseAmount("-50"))
        assertNull(BanglaFormatters.parseAmount("abc"))
    }

    @Test
    fun `normalizeBdPhoneForWhatsApp normalizes 11 digit local numbers`() {
        assertEquals("8801712345678", BanglaFormatters.normalizeBdPhoneForWhatsApp("01712345678"))
        assertEquals("8801712345678", BanglaFormatters.normalizeBdPhoneForWhatsApp("+8801712-345678"))
        assertEquals("8801819876543", BanglaFormatters.normalizeBdPhoneForWhatsApp("০১৮১৯৮৭৬৫৪৩"))
    }

    @Test
    fun `backupManager round trip encodes and validates customers and transactions`() {
        val manager = BackupManager()
        val customers = listOf(
            CustomerEntity(id = 1L, name = "রহিমা বেগম", phone = "01819876543", createdAt = 1000L)
        )
        val transactions = listOf(
            TransactionEntity(
                id = 10L,
                customerId = 1L,
                type = TransactionType.CREDIT,
                amount = 1600.0,
                timestamp = 2000L,
                note = "চাল ও ডাল"
            )
        )
        val json = manager.encodeBackup(customers, transactions, exportedAt = 3000L)
        val decoded = manager.decodeBackup(json)
        assertEquals(1, decoded.customers.size)
        assertEquals("রহিমা বেগম", decoded.customers.first().name)
        assertEquals(1, decoded.transactions.size)
        assertEquals(1600.0, decoded.transactions.first().amount, 0.001)
    }
}
