package com.dailykhata.app

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomMigrationSqlIntegrationTest {
    @Test
    fun legacyVersion1DatabaseUpgradesThroughVersion3WithoutLosingTransactions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountPaise INTEGER NOT NULL, kind TEXT NOT NULL, paymentMode TEXT NOT NULL, party TEXT NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL, fingerprint TEXT NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX index_transactions_fingerprint ON transactions(fingerprint)")
                        db.execSQL("INSERT INTO transactions (id, amountPaise, kind, paymentMode, party, note, createdAt, fingerprint) VALUES (3, 8750, 'EXPENSE', 'CASH', 'Sita', 'v1 preserved', 1690000000000, 'v1-fp')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            db.setForeignKeyConstraintsEnabled(true)
            KhataDatabase.MIGRATION_1_2.migrate(db)
            KhataDatabase.MIGRATION_2_3.migrate(db)

            db.query("SELECT amountPaise, party, fingerprint, category FROM transactions WHERE id = 3").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(8750L, cursor.getLong(0))
                assertEquals("Sita", cursor.getString(1))
                assertEquals("v1-fp", cursor.getString(2))
                assertEquals("OTHER", cursor.getString(3))
            }
            db.execSQL("INSERT INTO parties (id, name, mobile, notes, createdAt) VALUES (21, 'Sita', '', '', 1690000000000)")
            db.execSQL("INSERT INTO udhar_records (id, partyId, kind, amountPaise, dueAt, note, createdAt, status) VALUES (31, 21, 'UDHAR_GIVEN', 50000, NULL, '', 1690000000000, 'PENDING')")
            db.execSQL("INSERT INTO repayments (id, udharId, amountPaise, paidAt, paymentMode, note) VALUES (41, 31, 10000, 1690000001000, 'CASH', '')")
            db.query("PRAGMA foreign_key_check").use { cursor -> assertFalse(cursor.moveToFirst()) }
            db.query("PRAGMA foreign_key_list('udhar_records')").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("parties", cursor.getString(cursor.getColumnIndexOrThrow("table")))
                assertEquals("RESTRICT", cursor.getString(cursor.getColumnIndexOrThrow("on_delete")))
            }
            db.query("PRAGMA index_list('parties')").use { cursor ->
                var mobileIndexFound = false
                while (cursor.moveToNext()) {
                    if (cursor.getString(cursor.getColumnIndexOrThrow("name")) == "index_parties_mobile") {
                        mobileIndexFound = true
                        assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("unique")))
                    }
                }
                assertTrue(mobileIndexFound)
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration3To4AddsFinancialMetadataWithoutChangingLegacyRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountPaise INTEGER NOT NULL, kind TEXT NOT NULL, paymentMode TEXT NOT NULL, party TEXT NOT NULL, note TEXT NOT NULL, category TEXT NOT NULL, createdAt INTEGER NOT NULL, fingerprint TEXT NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX index_transactions_fingerprint ON transactions(fingerprint)")
                        db.execSQL("INSERT INTO transactions VALUES (17, 25000, 'INCOME', 'UPI', 'ग्राहक', 'पुराना रिकॉर्ड', 'SALES', 1700000000000, 'legacy-17')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        try {
            val db = helper.writableDatabase
            KhataDatabase.MIGRATION_3_4.migrate(db)
            db.query("SELECT amountPaise, party, fingerprint, reference, transactionStatus, source, businessReceipt FROM transactions WHERE id = 17").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(25000L, c.getLong(0))
                assertEquals("ग्राहक", c.getString(1))
                assertEquals("legacy-17", c.getString(2))
                assertTrue(c.isNull(3))
                assertEquals("SUCCESS", c.getString(4))
                assertEquals("MANUAL", c.getString(5))
                assertEquals(0, c.getInt(6))
            }
            db.execSQL("UPDATE transactions SET reference='UTR-123', transactionStatus='PENDING', businessReceipt=1 WHERE id=17")
            var uniqueReferenceIndexFound = false
            db.query("PRAGMA index_list('transactions')").use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(cursor.getColumnIndexOrThrow("name")) == "index_transactions_reference") {
                        uniqueReferenceIndexFound = true
                        assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("unique")))
                    }
                }
            }
            assertTrue(uniqueReferenceIndexFound)
            var duplicateReferenceRejected = false
            try {
                db.execSQL("INSERT INTO transactions (amountPaise, kind, paymentMode, party, note, category, createdAt, fingerprint, reference, transactionStatus, source, businessReceipt) VALUES (100, 'INCOME', 'UPI', '', '', 'OTHER', 1700000000001, 'legacy-18', 'UTR-123', 'SUCCESS', 'MANUAL', 0)")
            } catch (_: android.database.SQLException) { duplicateReferenceRejected = true }
            assertTrue(duplicateReferenceRejected)
            db.query("SELECT reference, transactionStatus, businessReceipt FROM transactions WHERE id = 17").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("UTR-123", c.getString(0))
                assertEquals("PENDING", c.getString(1))
                assertEquals(1, c.getInt(2))
            }
        } finally { helper.close() }
    }

    @Test
    fun migration2To3PreservesRowsAndReplacesUniqueMobileIndex() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountPaise INTEGER NOT NULL, kind TEXT NOT NULL, paymentMode TEXT NOT NULL, party TEXT NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL, fingerprint TEXT NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX index_transactions_fingerprint ON transactions(fingerprint)")
                        db.execSQL("CREATE TABLE parties (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, mobile TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX index_parties_name ON parties(name)")
                        db.execSQL("CREATE UNIQUE INDEX index_parties_mobile ON parties(mobile)")
                        db.execSQL("INSERT INTO transactions (id, amountPaise, kind, paymentMode, party, note, createdAt, fingerprint) VALUES (7, 12550, 'INCOME', 'CASH', 'Ramesh', 'legacy row', 1700000000000, 'legacy-fp')")
                        db.execSQL("INSERT INTO parties (id, name, mobile, notes, createdAt) VALUES (11, 'Ramesh', '9999999999', 'legacy party', 1700000000000)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            KhataDatabase.MIGRATION_2_3.migrate(db)

            db.query("SELECT amountPaise, party, fingerprint, category FROM transactions WHERE id = 7").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(12550L, cursor.getLong(0))
                assertEquals("Ramesh", cursor.getString(1))
                assertEquals("legacy-fp", cursor.getString(2))
                assertEquals("OTHER", cursor.getString(3))
            }
            db.query("SELECT name, mobile FROM parties WHERE id = 11").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Ramesh", cursor.getString(0))
                assertEquals("9999999999", cursor.getString(1))
            }
            db.query("PRAGMA index_list('parties')").use { cursor ->
                var mobileIndexFound = false
                while (cursor.moveToNext()) {
                    if (cursor.getString(cursor.getColumnIndexOrThrow("name")) == "index_parties_mobile") {
                        mobileIndexFound = true
                        assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("unique")))
                    }
                }
                assertTrue(mobileIndexFound)
            }
            db.execSQL("INSERT INTO parties (name, mobile, notes, createdAt) VALUES ('Another party', '9999999999', '', 1700000001000)")
            db.query("SELECT COUNT(*) FROM parties WHERE mobile = '9999999999'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
        } finally {
            helper.close()
        }
    }
}
