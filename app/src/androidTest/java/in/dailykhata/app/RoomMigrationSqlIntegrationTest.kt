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
            assertFalse(db.isWriteAheadLoggingEnabled)
        } finally {
            helper.close()
        }
    }
}
