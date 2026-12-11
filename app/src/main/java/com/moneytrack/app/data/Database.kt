package com.moneytrack.app.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

object Kind {
    const val EXPENSE = "EXPENSE"
    const val CREDIT = "CREDIT"
}

object Freq {
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"
    const val YEARLY = "YEARLY"
}

/** A user-defined source: "Metro fee", "Internet bill", "Salary", ... */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val kind: String,
    val weeklyLimit: Double? = null,
    val monthlyLimit: Double? = null,
    val archived: Boolean = false
)

/** Where the money lives: Cash, Bank, Mobile wallet... */
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val openingBalance: Double = 0.0,
    val archived: Boolean = false
)

@Entity(
    tableName = "transactions",
    foreignKeys = [ForeignKey(
        entity = Category::class,
        parentColumns = ["id"],
        childColumns = ["categoryId"],
        onDelete = ForeignKey.RESTRICT
    )],
    indices = [Index("categoryId"), Index("dateMillis"), Index("accountId")]
)
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val amount: Double,
    val categoryId: Long,
    val purpose: String,
    val place: String,
    val dateMillis: Long,
    val accountId: Long = 1
)

/** A bill that repeats (internet, rent...). Posted automatically when due. */
@Entity(tableName = "recurring")
data class Recurring(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val categoryId: Long,
    val accountId: Long,
    val purpose: String,
    val place: String,
    val frequency: String,
    val nextDueMillis: Long,
    val active: Boolean = true
)

data class AccountNet(val accountId: Long, val net: Double)

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY name") fun observeActive(): Flow<List<Category>>
    @Query("SELECT * FROM categories") fun observeAll(): Flow<List<Category>>
    @Query("SELECT * FROM categories") suspend fun all(): List<Category>
    @Query("SELECT * FROM categories WHERE id = :id") suspend fun get(id: Long): Category?
    @Query("SELECT COUNT(*) FROM categories") suspend fun count(): Int
    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :id") suspend fun usage(id: Long): Int
    @Insert suspend fun insert(c: Category): Long
    @Insert suspend fun insertAll(list: List<Category>)
    @Update suspend fun update(c: Category)
    @Delete suspend fun delete(c: Category)
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY id") fun observeActive(): Flow<List<Account>>
    @Query("SELECT * FROM accounts") fun observeAll(): Flow<List<Account>>
    @Query("SELECT * FROM accounts") suspend fun all(): List<Account>
    @Query("SELECT COUNT(*) FROM accounts") suspend fun count(): Int
    @Query("SELECT COUNT(*) FROM accounts WHERE archived = 0") suspend fun activeCount(): Int
    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :id") suspend fun usage(id: Long): Int
    @Insert suspend fun insert(a: Account): Long
    @Insert suspend fun insertAll(list: List<Account>)
    @Update suspend fun update(a: Account)
    @Delete suspend fun delete(a: Account)
}

@Dao
interface TxnDao {
    @Query("SELECT * FROM transactions WHERE dateMillis BETWEEN :from AND :to ORDER BY dateMillis DESC, id DESC")
    fun observeRange(from: Long, to: Long): Flow<List<Txn>>

    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, id DESC") suspend fun all(): List<Txn>

    @Query("SELECT accountId AS accountId, SUM(CASE WHEN kind = 'CREDIT' THEN amount ELSE -amount END) AS net FROM transactions GROUP BY accountId")
    fun observeAccountNets(): Flow<List<AccountNet>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE kind = 'EXPENSE' AND categoryId = :cat AND dateMillis BETWEEN :from AND :to")
    suspend fun spent(cat: Long, from: Long, to: Long): Double

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE kind = 'EXPENSE' AND dateMillis BETWEEN :from AND :to")
    suspend fun spentTotal(from: Long, to: Long): Double

    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun get(id: Long): Txn?
    @Insert suspend fun insert(t: Txn): Long
    @Update suspend fun update(t: Txn)
    @Delete suspend fun delete(t: Txn)
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring ORDER BY nextDueMillis") fun observeAll(): Flow<List<Recurring>>
    @Query("SELECT * FROM recurring WHERE active = 1") suspend fun activeList(): List<Recurring>
    @Insert suspend fun insert(r: Recurring): Long
    @Update suspend fun update(r: Recurring)
    @Delete suspend fun delete(r: Recurring)
}

/**
 * UPGRADE NOTE: when you change an entity, bump `version` and add a Migration.
 * Never use destructive migration - it would wipe the user's money history.
 */
@Database(
    entities = [Category::class, Account::class, Txn::class, Recurring::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun accountDao(): AccountDao
    abstract fun txnDao(): TxnDao
    abstract fun recurringDao(): RecurringDao

    companion object {
        /** v1 (categories + transactions) -> v2 (accounts + recurring bills). Keeps all old data. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, emoji TEXT NOT NULL, openingBalance REAL NOT NULL, archived INTEGER NOT NULL)")
                db.execSQL("INSERT INTO accounts (id, name, emoji, openingBalance, archived) VALUES (1, 'Cash', '\uD83D\uDCB5', 0, 0)")
                db.execSQL("ALTER TABLE transactions ADD COLUMN accountId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_accountId ON transactions (accountId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS recurring (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amount REAL NOT NULL, categoryId INTEGER NOT NULL, accountId INTEGER NOT NULL, purpose TEXT NOT NULL, place TEXT NOT NULL, frequency TEXT NOT NULL, nextDueMillis INTEGER NOT NULL, active INTEGER NOT NULL)")
            }
        }

        fun build(ctx: Context): AppDatabase =
            Room.databaseBuilder(ctx, AppDatabase::class.java, "moneytrack.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
