package com.example.myfinancetracker.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.myfinancetracker.data.dao.AccountDao
import com.example.myfinancetracker.data.dao.LoanDao
import com.example.myfinancetracker.data.dao.PendingTransactionDao
import com.example.myfinancetracker.data.dao.TransactionDao
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import com.example.myfinancetracker.data.model.SmsIdentifierEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.data.model.LoanRepaymentEntity
import com.example.myfinancetracker.data.model.CategoryBudgetEntity
import com.example.myfinancetracker.data.model.RecurringTemplateEntity
import com.example.myfinancetracker.data.model.ReconciliationEntity
import com.example.myfinancetracker.data.model.CategoryRuleEntity
import com.example.myfinancetracker.data.dao.FinanceExtrasDao

/**
 * The app's only database. It lives in this app's private storage at
 * /data/data/com.example.myfinancetracker/databases/finance.db, which other apps cannot read
 * without root. It is never backed up (android:allowBackup="false") and never transmitted
 * anywhere by this app.
 */
@Database(
    entities = [
        AccountEntity::class,
        SmsIdentifierEntity::class,
        TransactionEntity::class,
        PendingTransactionEntity::class,
        LoanEntity::class,
        TransferEntity::class,
        LoanRepaymentEntity::class,
        CategoryBudgetEntity::class,
        RecurringTemplateEntity::class,
        ReconciliationEntity::class,
        CategoryRuleEntity::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun pendingTransactionDao(): PendingTransactionDao
    abstract fun loanDao(): LoanDao
    abstract fun extrasDao(): FinanceExtrasDao

    companion object {
        const val CASH_ACCOUNT_NAME = "Cash"

        /**
         * Historical: added an isSettled flag to transactions when loans were briefly a
         * transaction category. That approach was replaced by the standalone `loans` table in
         * version 3, but the column stays (unused, always false) rather than risk a lossy
         * drop-column migration on devices with an older bundled SQLite.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN isSettled INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Adds the standalone lending/borrowing ledger; no existing data is touched. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `personName` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `type` TEXT NOT NULL,
                        `date` INTEGER NOT NULL,
                        `note` TEXT,
                        `isSettled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /** Adds the optional due date on loans; existing loans simply have none. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE loans ADD COLUMN dueDate INTEGER")
            }
        }

        /** Every migration, in order. Also used by the migration test. */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `transfers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fromAccountId` INTEGER NOT NULL, `toAccountId` INTEGER NOT NULL, `amount` REAL NOT NULL, `date` INTEGER NOT NULL, `note` TEXT, FOREIGN KEY(`fromAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`toAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_fromAccountId` ON `transfers` (`fromAccountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_toAccountId` ON `transfers` (`toAccountId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `loan_repayments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `loanId` INTEGER NOT NULL, `amount` REAL NOT NULL, `date` INTEGER NOT NULL, `note` TEXT, FOREIGN KEY(`loanId`) REFERENCES `loans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_repayments_loanId` ON `loan_repayments` (`loanId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `category_budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category` TEXT NOT NULL, `monthlyLimit` REAL NOT NULL, `alertEnabled` INTEGER NOT NULL, `lastAlertMonth` INTEGER)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_category_budgets_category` ON `category_budgets` (`category`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `recurring_templates` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountId` INTEGER NOT NULL, `amount` REAL NOT NULL, `type` TEXT NOT NULL, `category` TEXT, `note` TEXT, `nextDate` INTEGER NOT NULL, `frequency` TEXT NOT NULL, `active` INTEGER NOT NULL, `anchorDay` INTEGER NOT NULL, FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_templates_accountId` ON `recurring_templates` (`accountId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `reconciliations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `statementBalance` REAL NOT NULL, `ledgerBalance` REAL NOT NULL, `adjustmentTransactionId` INTEGER, FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reconciliations_accountId` ON `reconciliations` (`accountId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `category_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `matchText` TEXT NOT NULL, `matchField` TEXT NOT NULL, `category` TEXT NOT NULL, `priority` INTEGER NOT NULL, `enabled` INTEGER NOT NULL)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transfers ADD COLUMN sourceDedupeHash TEXT")
                db.execSQL("ALTER TABLE transfers ADD COLUMN counterpartDedupeHash TEXT")
            }
        }

        internal val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }
        }

        private fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "finance.db")
                .addMigrations(*MIGRATIONS)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Seed the built-in Cash account so manual cash entry always has a home.
                        // Written with raw SQL (not the DAO) because the database is still
                        // mid-creation here and the companion `instance` may not be set yet.
                        val values = ContentValues().apply {
                            put("name", CASH_ACCOUNT_NAME)
                            putNull("bankName")
                            put("type", "CASH")
                            putNull("accountLast4")
                            putNull("openingBalance")
                            putNull("openingBalanceDate")
                            put("archived", 0)
                            put("createdAt", System.currentTimeMillis())
                        }
                        db.insert("accounts", SQLiteDatabase.CONFLICT_IGNORE, values)
                    }
                })
                .build()
        }
    }
}
