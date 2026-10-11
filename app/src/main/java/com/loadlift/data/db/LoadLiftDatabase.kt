package com.loadlift.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.loadlift.data.crypto.DatabaseKeyManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory
import java.util.concurrent.Executors

@Database(
    entities = [BillEntity::class, ReminderEntity::class, NotificationTokenEntity::class, MealEntity::class, OccasionEntity::class],
    version = 4,
    exportSchema = false
)
abstract class LoadLiftDatabase : RoomDatabase() {
    abstract fun billDao(): BillDao
    abstract fun reminderDao(): ReminderDao
    abstract fun tokenDao(): NotificationTokenDao
    abstract fun mealDao(): MealDao
    abstract fun occasionDao(): OccasionDao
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
        // Load the native library first — without this, nativeOpen stays
        // unregistered and every write dies with UnsatisfiedLinkError.
        SQLiteDatabase.loadLibs(context)
        val factory = SupportFactory(DatabaseKeyManager.getPassphrase(context))
        return Room.databaseBuilder(context, LoadLiftDatabase::class.java, "loadlift.db")
            .openHelperFactory(factory)
            // Pre-release: no production data to preserve yet.
            .fallbackToDestructiveMigration()
            .build()
    }
}
