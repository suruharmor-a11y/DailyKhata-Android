package com.dailykhata.app

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "transactions", indices = [Index(value = ["fingerprint"], unique = true), Index(value = ["reference"], unique = true), Index(value = ["transferGroupId"])])
data class KhataTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountPaise: Long,
    val kind: String,
    val paymentMode: String,
    val party: String = "",
    val note: String = "",
    val category: String = "OTHER",
    val createdAt: Long = System.currentTimeMillis(),
    val fingerprint: String = "",
    val reference: String? = null,
    @ColumnInfo(defaultValue = "'SUCCESS'") val transactionStatus: String? = "SUCCESS",
    val receiptUri: String? = null,
    @ColumnInfo(defaultValue = "'MANUAL'") val source: String? = "MANUAL",
    val businessReceipt: Boolean = false,
    val transferGroupId: String? = null
)

@Entity(tableName = "parties", indices = [Index(value = ["name"]), Index(value = ["mobile"])])
data class Party(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mobile: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "udhar_records",
    foreignKeys = [ForeignKey(entity = Party::class, parentColumns = ["id"], childColumns = ["partyId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index(value = ["partyId"]), Index(value = ["createdAt"]), Index(value = ["status"])]
)
data class UdharRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partyId: Long,
    val kind: String,
    val amountPaise: Long,
    val dueAt: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "PENDING"
)

@Entity(
    tableName = "repayments",
    foreignKeys = [ForeignKey(entity = UdharRecord::class, parentColumns = ["id"], childColumns = ["udharId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["udharId"]), Index(value = ["paidAt"])]
)
data class Repayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val udharId: Long,
    val amountPaise: Long,
    val paidAt: Long = System.currentTimeMillis(),
    val paymentMode: String = "CASH",
    val note: String = ""
)

@Entity(tableName = "upi_reviews", indices = [Index(value = ["fingerprint"], unique = true), Index(value = ["createdAt"])])
data class UpiReview(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val amountPaise: Long,
    val direction: String = "UNKNOWN",
    val counterparty: String = "",
    val paymentApp: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "PENDING"
)

@Entity(tableName = "app_settings")
data class AppSetting(@PrimaryKey val key: String, val value: String)

@Dao
interface KhataDao {
    @Query("SELECT * FROM transactions ORDER BY createdAt DESC") fun observeAll(): Flow<List<KhataTransaction>>
    @Query("SELECT * FROM transactions ORDER BY createdAt DESC") suspend fun all(): List<KhataTransaction>
    @Query("SELECT * FROM transactions WHERE party = :partyName ORDER BY createdAt DESC") fun observeTransactionsForParty(partyName: String): Flow<List<KhataTransaction>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(item: KhataTransaction): Long
    @Update suspend fun update(item: KhataTransaction)
    @Delete suspend fun delete(item: KhataTransaction)

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertParty(item: Party): Long
    @Update suspend fun updateParty(item: Party)
    @Delete suspend fun deleteParty(item: Party)
    @Query("SELECT * FROM parties ORDER BY name COLLATE NOCASE") fun observeParties(): Flow<List<Party>>
    @Query("SELECT * FROM parties WHERE name LIKE '%' || :query || '%' OR mobile LIKE '%' || :query || '%' ORDER BY name") suspend fun searchParties(query: String): List<Party>
    @Query("SELECT * FROM parties WHERE id = :partyId LIMIT 1") suspend fun party(partyId: Long): Party?

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertUdhar(item: UdharRecord): Long
    @Update suspend fun updateUdhar(item: UdharRecord)
    @Query("SELECT * FROM udhar_records WHERE partyId = :partyId ORDER BY createdAt DESC") fun observeUdharForParty(partyId: Long): Flow<List<UdharRecord>>
    @Query("SELECT * FROM udhar_records ORDER BY createdAt DESC") fun observeAllUdhar(): Flow<List<UdharRecord>>
    @Query("SELECT * FROM udhar_records WHERE id = :id LIMIT 1") suspend fun udhar(id: Long): UdharRecord?

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertRepayment(item: Repayment): Long
    @Update suspend fun updateRepayment(item: Repayment)
    @Delete suspend fun deleteRepayment(item: Repayment)
    @Query("SELECT * FROM repayments WHERE udharId = :udharId ORDER BY paidAt DESC") fun observeRepayments(udharId: Long): Flow<List<Repayment>>
    @Query("SELECT * FROM repayments ORDER BY paidAt DESC") fun observeAllRepayments(): Flow<List<Repayment>>
    @Query("SELECT * FROM repayments WHERE id = :id LIMIT 1") suspend fun repayment(id: Long): Repayment?
    @Query("SELECT COALESCE(SUM(amountPaise), 0) FROM repayments WHERE udharId = :udharId") suspend fun repaidAmount(udharId: Long): Long
    @Query("SELECT COALESCE(SUM(r.amountPaise), 0) FROM repayments r INNER JOIN udhar_records u ON r.udharId = u.id WHERE u.partyId = :partyId AND u.kind = 'UDHAR_GIVEN'") fun observePartyRecovered(partyId: Long): Flow<Long>
    @Query("SELECT COALESCE(SUM(r.amountPaise), 0) FROM repayments r INNER JOIN udhar_records u ON r.udharId = u.id WHERE u.partyId = :partyId AND u.kind = 'UDHAR_TAKEN'") fun observePartyPaid(partyId: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertUpiReview(item: UpiReview): Long
    @Query("SELECT * FROM upi_reviews WHERE id = :id LIMIT 1") suspend fun upiReview(id: Long): UpiReview?
    @Query("SELECT * FROM upi_reviews WHERE status = 'PENDING' ORDER BY createdAt DESC") fun observePendingUpiReviews(): Flow<List<UpiReview>>
    @Query("SELECT * FROM upi_reviews ORDER BY createdAt DESC") fun observeAllUpiReviews(): Flow<List<UpiReview>>
    @Update suspend fun updateUpiReview(item: UpiReview)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSetting(item: AppSetting)
    @Query("SELECT * FROM app_settings ORDER BY key") fun observeSettings(): Flow<List<AppSetting>>
    @Query("SELECT * FROM parties ORDER BY id") suspend fun allParties(): List<Party>
    @Query("SELECT * FROM udhar_records ORDER BY id") suspend fun allUdhar(): List<UdharRecord>
    @Query("SELECT * FROM repayments ORDER BY id") suspend fun allRepayments(): List<Repayment>
    @Query("SELECT * FROM upi_reviews ORDER BY id") suspend fun allUpiReviews(): List<UpiReview>
    @Query("SELECT * FROM app_settings ORDER BY key") suspend fun allSettings(): List<AppSetting>
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertTransactions(items: List<KhataTransaction>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertParties(items: List<Party>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertUdharRecords(items: List<UdharRecord>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertRepayments(items: List<Repayment>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertUpiReviews(items: List<UpiReview>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertSettings(items: List<AppSetting>)
    @Query("DELETE FROM repayments") suspend fun clearRepayments()
    @Query("DELETE FROM udhar_records") suspend fun clearUdhar()
    @Query("DELETE FROM parties") suspend fun clearParties()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM upi_reviews") suspend fun clearUpiReviews()
    @Query("DELETE FROM app_settings") suspend fun clearSettings()
}

@Database(
    entities = [KhataTransaction::class, Party::class, UdharRecord::class, Repayment::class, UpiReview::class, AppSetting::class],
    version = 4,
    exportSchema = true
)
abstract class KhataDatabase : RoomDatabase() {
    abstract fun dao(): KhataDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS parties (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, mobile TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_parties_name ON parties(name)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_parties_mobile ON parties(mobile)")
                db.execSQL("CREATE TABLE IF NOT EXISTS udhar_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, partyId INTEGER NOT NULL, kind TEXT NOT NULL, amountPaise INTEGER NOT NULL, dueAt INTEGER, note TEXT NOT NULL, createdAt INTEGER NOT NULL, status TEXT NOT NULL, FOREIGN KEY(partyId) REFERENCES parties(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_udhar_records_partyId ON udhar_records(partyId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_udhar_records_createdAt ON udhar_records(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_udhar_records_status ON udhar_records(status)")
                db.execSQL("CREATE TABLE IF NOT EXISTS repayments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, udharId INTEGER NOT NULL, amountPaise INTEGER NOT NULL, paidAt INTEGER NOT NULL, paymentMode TEXT NOT NULL, note TEXT NOT NULL, FOREIGN KEY(udharId) REFERENCES udhar_records(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_repayments_udharId ON repayments(udharId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_repayments_paidAt ON repayments(paidAt)")
                db.execSQL("CREATE TABLE IF NOT EXISTS upi_reviews (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, fingerprint TEXT NOT NULL, amountPaise INTEGER NOT NULL, direction TEXT NOT NULL, counterparty TEXT NOT NULL, paymentApp TEXT NOT NULL, createdAt INTEGER NOT NULL, status TEXT NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_upi_reviews_fingerprint ON upi_reviews(fingerprint)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_upi_reviews_createdAt ON upi_reviews(createdAt)")
                db.execSQL("CREATE TABLE IF NOT EXISTS app_settings (key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v2 enforced unique mobile numbers; v3 intentionally permits shared/blank numbers.
                // Rebuild the index before Room validates the v3 schema.
                db.execSQL("DROP INDEX IF EXISTS index_parties_mobile")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_parties_mobile ON parties(mobile)")
                // Rebuild without a SQL DEFAULT so the persisted v3 schema matches the Room entity.
                // Preserve primary keys, timestamps, fingerprints and all historical transaction values.
                db.execSQL("CREATE TABLE IF NOT EXISTS transactions_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountPaise INTEGER NOT NULL, kind TEXT NOT NULL, paymentMode TEXT NOT NULL, party TEXT NOT NULL, note TEXT NOT NULL, category TEXT NOT NULL, createdAt INTEGER NOT NULL, fingerprint TEXT NOT NULL)")
                db.execSQL("INSERT INTO transactions_new (id, amountPaise, kind, paymentMode, party, note, category, createdAt, fingerprint) SELECT id, amountPaise, kind, paymentMode, party, note, 'OTHER', createdAt, fingerprint FROM transactions")
                db.execSQL("DROP TABLE transactions")
                db.execSQL("ALTER TABLE transactions_new RENAME TO transactions")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_fingerprint ON transactions(fingerprint)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN reference TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN transactionStatus TEXT DEFAULT 'SUCCESS'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN receiptUri TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN source TEXT DEFAULT 'MANUAL'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN businessReceipt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN transferGroupId TEXT")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_reference ON transactions(reference)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transferGroupId ON transactions(transferGroupId)")
            }
        }

        @Volatile private var instance: KhataDatabase? = null
        fun get(context: Context): KhataDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, KhataDatabase::class.java, "dailykhata.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build().also { instance = it }
        }
    }
}

object MoneyMath {
    fun balance(rows: List<KhataTransaction>): Long = rows.asSequence()
        .filter { it.transactionStatus == "SUCCESS" }
        .fold(0L) { total, row ->
            Math.addExact(total, when (row.kind) {
                "INCOME", "UDHAR_TAKEN", "REPAYMENT_IN", "TRANSFER_IN" -> row.amountPaise
                "EXPENSE", "UDHAR_GIVEN", "REPAYMENT_OUT", "TRANSFER_OUT" -> -row.amountPaise
                else -> 0L
            })
        }
    fun total(rows: List<KhataTransaction>, kind: String): Long =
        rows.asSequence().filter { it.kind == kind && it.transactionStatus == "SUCCESS" }
            .fold(0L) { total, row -> Math.addExact(total, row.amountPaise) }
}
