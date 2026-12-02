package com.dailykhata.app

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KhataMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        KhataDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migration1To2PreservesLegacyTransactionsAndCreatesIndexedRelations() {
        helper.createDatabase(DB_V1_TO_2, 1).apply {
            execSQL("""INSERT INTO transactions
                (id, amountPaise, kind, paymentMode, party, note, createdAt, fingerprint)
                VALUES (41, 12550, 'INCOME', 'CASH', 'पुराना ग्राहक', 'पुरानी बिक्री', 1700000000000, 'legacy-fp-41')""")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB_V1_TO_2, 2, true, KhataDatabase.MIGRATION_1_2)
        db.query("SELECT amountPaise, party, note, fingerprint FROM transactions WHERE id = 41").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(12550L, c.getLong(0))
            assertEquals("पुराना ग्राहक", c.getString(1))
            assertEquals("पुरानी बिक्री", c.getString(2))
            assertEquals("legacy-fp-41", c.getString(3))
        }
        assertTrue(tableExists(db, "parties"))
        assertTrue(tableExists(db, "udhar_records"))
        assertTrue(tableExists(db, "repayments"))
        assertTrue(tableExists(db, "upi_reviews"))
        assertTrue(tableExists(db, "app_settings"))
        assertTrue(indexExists(db, "index_parties_name"))
        assertTrue(indexExists(db, "index_parties_mobile"))
        assertTrue(indexExists(db, "index_udhar_records_partyId"))
        assertTrue(foreignKeyExists(db, "udhar_records", "parties", "partyId", "id", "RESTRICT"))
        assertTrue(foreignKeyExists(db, "repayments", "udhar_records", "udharId", "id", "CASCADE"))
        assertFalse(columnExists(db, "transactions", "category"))
        db.close()
    }

    @Test
    fun migration2To3PreservesPartiesUdharRepaymentsAndDefaultsCategory() {
        helper.createDatabase(DB_V2_TO_3, 2).apply {
            execSQL("INSERT INTO transactions (id, amountPaise, kind, paymentMode, party, note, createdAt, fingerprint) VALUES (52, 25000, 'INCOME', 'UPI', 'मोहन', 'v2 record', 1700000000052, 'v2-fp-52')")
            execSQL("INSERT INTO parties (id, name, mobile, notes, createdAt) VALUES (7, 'मोहन', '9876543210', 'पुराना नोट', 1700000000001)")
            execSQL("INSERT INTO udhar_records (id, partyId, kind, amountPaise, dueAt, note, createdAt, status) VALUES (9, 7, 'UDHAR_GIVEN', 50000, NULL, 'उधार सुरक्षित', 1700000000002, 'PARTIAL')")
            execSQL("INSERT INTO repayments (id, udharId, amountPaise, paidAt, paymentMode, note) VALUES (11, 9, 12000, 1700000000003, 'CASH', 'आंशिक वसूली')")
            execSQL("INSERT INTO upi_reviews (id, fingerprint, amountPaise, direction, counterparty, paymentApp, createdAt, status) VALUES (13, 'upi-v2-fp', 25000, 'UNKNOWN', 'मोहन', 'PhonePe', 1700000000004, 'PENDING')")
            execSQL("INSERT INTO app_settings (key, value) VALUES ('language', 'hi')")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB_V2_TO_3, 3, true, KhataDatabase.MIGRATION_2_3)
        db.query("SELECT amountPaise, category FROM transactions WHERE id = 52").use { c ->
            assertTrue(c.moveToFirst()); assertEquals(25000L, c.getLong(0)); assertEquals("OTHER", c.getString(1))
        }
        db.query("SELECT name, mobile, notes FROM parties WHERE id = 7").use { c ->
            assertTrue(c.moveToFirst()); assertEquals("मोहन", c.getString(0)); assertEquals("9876543210", c.getString(1)); assertEquals("पुराना नोट", c.getString(2))
        }
        db.query("SELECT partyId, amountPaise, status FROM udhar_records WHERE id = 9").use { c ->
            assertTrue(c.moveToFirst()); assertEquals(7L, c.getLong(0)); assertEquals(50000L, c.getLong(1)); assertEquals("PARTIAL", c.getString(2))
        }
        db.query("SELECT udharId, amountPaise, paymentMode FROM repayments WHERE id = 11").use { c ->
            assertTrue(c.moveToFirst()); assertEquals(9L, c.getLong(0)); assertEquals(12000L, c.getLong(1)); assertEquals("CASH", c.getString(2))
        }
        db.query("SELECT fingerprint, status FROM upi_reviews WHERE id = 13").use { c ->
            assertTrue(c.moveToFirst()); assertEquals("upi-v2-fp", c.getString(0)); assertEquals("PENDING", c.getString(1))
        }
        db.query("SELECT value FROM app_settings WHERE key = 'language'").use { c ->
            assertTrue(c.moveToFirst()); assertEquals("hi", c.getString(0))
        }
        assertTrue(indexExists(db, "index_transactions_fingerprint"))
        assertTrue(indexExists(db, "index_upi_reviews_fingerprint"))
        assertTrue(foreignKeyExists(db, "udhar_records", "parties", "partyId", "id", "RESTRICT"))
        assertTrue(foreignKeyExists(db, "repayments", "udhar_records", "udharId", "id", "CASCADE"))
        db.close()
    }

    @Test
    fun migration1ToLatestRunsBothRealMigrationsAndPreservesOldTransaction() {
        helper.createDatabase(DB_V1_TO_3, 1).apply {
            execSQL("""INSERT INTO transactions
                (id, amountPaise, kind, paymentMode, party, note, createdAt, fingerprint)
                VALUES (99, 9999, 'EXPENSE', 'UPI', 'पुरानी पार्टी', 'दो चरण अपग्रेड', 1700000000099, 'legacy-fp-99')""")
            close()
        }
        val db = helper.runMigrationsAndValidate(
            DB_V1_TO_3, 3, true, KhataDatabase.MIGRATION_1_2, KhataDatabase.MIGRATION_2_3
        )
        db.query("SELECT amountPaise, kind, party, category FROM transactions WHERE id = 99").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(9999L, c.getLong(0)); assertEquals("EXPENSE", c.getString(1))
            assertEquals("पुरानी पार्टी", c.getString(2)); assertEquals("OTHER", c.getString(3))
        }
        assertTrue(tableExists(db, "parties"))
        assertTrue(tableExists(db, "repayments"))
        db.close()
    }

    private fun tableExists(db: SupportSQLiteDatabase, name: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(name)).use { it.moveToFirst() }

    private fun indexExists(db: SupportSQLiteDatabase, name: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type='index' AND name=?", arrayOf(name)).use { it.moveToFirst() }

    private fun columnExists(db: SupportSQLiteDatabase, table: String, column: String): Boolean =
        db.query("PRAGMA table_info(`$table`)").use { c ->
            val index = c.getColumnIndex("name")
            while (c.moveToNext()) if (c.getString(index) == column) return true
            false
        }

    private fun foreignKeyExists(db: SupportSQLiteDatabase, table: String, target: String, from: String, to: String, onDelete: String): Boolean =
        db.query("PRAGMA foreign_key_list(`$table`)").use { c ->
            val ti = c.getColumnIndex("table"); val fi = c.getColumnIndex("from")
            val toi = c.getColumnIndex("to"); val di = c.getColumnIndex("on_delete")
            while (c.moveToNext()) {
                if (c.getString(ti) == target && c.getString(fi) == from &&
                    c.getString(toi) == to && c.getString(di).equals(onDelete, true)
                ) return true
            }
            false
        }

    companion object {
        private const val DB_V1_TO_2 = "dailykhata-migration-v1-v2"
        private const val DB_V2_TO_3 = "dailykhata-migration-v2-v3"
        private const val DB_V1_TO_3 = "dailykhata-migration-v1-v3"
    }
}
