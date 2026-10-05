package com.loadlift.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.loadlift.data.crypto.DatabaseKeyManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.util.concurrent.Executors

@Database(
    entities = [BillEntity::class, ReminderEntity::class, NotificationTokenEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LoadLiftDatabase : RoomDatabase() {
    abstract fun billDao(): BillDao
    abstract fun reminderDao(): ReminderDao
    abstract fun tokenDao(): NotificationTokenDao
}

/**
 * Single-writer discipline (framework §3.1): all DB writes from background
 * sources go through [DbWriteQueue.dispatcher] to avoid
 * SQLiteDatabaseLockedException. Room serializes the rest.
 */
object DbWriteQueue {
    val dispatcher: CoroutineDispatcher =
        Executors.newSingleThreadExecutor { r -> Thread(r, "loadlift-db-writer") }
            .asCoroutineDispatcher()
}

object DatabaseProvider {
    @Volatile
    private var instance: LoadLiftDatabase? = null

    fun get(context: Context): LoadLiftDatabase =
        instance ?: synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }

    private fun build(context: Context): LoadLiftDatabase {
        // SQLCipher via the verified net.zetetic factory; passphrase from Keystore-backed manager.
        val factory = SupportOpenHelperFactory(DatabaseKeyManager.getPassphrase(context))
        return Room.databaseBuilder(context, LoadLiftDatabase::class.java, "loadlift.db")
            .openHelperFactory(factory)
            .build()
    }
}
