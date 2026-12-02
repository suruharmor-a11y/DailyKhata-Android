package com.dailykhata.app
import androidx.room.*
import kotlinx.coroutines.flow.Flow
@Entity(tableName="transactions", indices=[Index(value=["fingerprint"], unique=true)])
data class KhataTransaction(@PrimaryKey(autoGenerate=true) val id:Long=0, val amountPaise:Long, val kind:String, val paymentMode:String, val party:String="", val note:String="", val createdAt:Long=System.currentTimeMillis(), val fingerprint:String="")
@Dao interface KhataDao {
 @Query("SELECT * FROM transactions ORDER BY createdAt DESC") fun observeAll():Flow<List<KhataTransaction>>
 @Query("SELECT * FROM transactions ORDER BY createdAt DESC") suspend fun all():List<KhataTransaction>
 @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun insert(item:KhataTransaction):Long
 @Update suspend fun update(item:KhataTransaction)
 @Delete suspend fun delete(item:KhataTransaction)
}
@Database(entities=[KhataTransaction::class],version=1,exportSchema=true)
abstract class KhataDatabase:RoomDatabase() {
 abstract fun dao():KhataDao
 companion object {
  @Volatile private var instance:KhataDatabase?=null
  fun get(context:android.content.Context):KhataDatabase = instance ?: synchronized(this) { instance ?: Room.databaseBuilder(context.applicationContext,KhataDatabase::class.java,"dailykhata.db").build().also { instance=it } }
 }
}
object MoneyMath {
 fun balance(rows:List<KhataTransaction>):Long=rows.fold(0L) { total, row -> Math.addExact(total, when(row.kind) { "INCOME","UDHAR_TAKEN","REPAYMENT_IN" -> row.amountPaise; "EXPENSE","UDHAR_GIVEN","REPAYMENT_OUT" -> -row.amountPaise; else -> 0L }) }
 fun total(rows:List<KhataTransaction>,kind:String):Long=rows.filter { it.kind==kind }.sumOf { it.amountPaise }
}
