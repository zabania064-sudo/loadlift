package com.loadlift.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

// ---------------------------------------------------------------------------
// Bills — detected from notifications, confirmed by the user.
// Money is stored in minor units (centavos); never floats.
// ---------------------------------------------------------------------------
@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val currencyCode: String,   // ISO-4217, e.g. "PHP"
    val dueDay: Int,            // day of month
    val sourcePackage: String,  // metadata only: which app sent the notification
    val detectedAt: Long,       // epoch millis
    val isPaid: Boolean = false,
    // Smart v2: auto-detection provenance.
    val isAutoDetected: Boolean = false,
    val confidence: String = "MANUAL" // MANUAL | HIGH | MEDIUM
)

@Dao
interface BillDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bill: BillEntity): Long

    @Query("SELECT * FROM bills WHERE isPaid = 0 ORDER BY dueDay ASC")
    suspend fun unpaid(): List<BillEntity>

    @Query("SELECT * FROM bills WHERE isPaid = 1 ORDER BY dueDay ASC")
    suspend fun paid(): List<BillEntity>

    @Query("UPDATE bills SET isPaid = 1 WHERE id = :id")
    suspend fun markPaid(id: Long)

    @Query("SELECT * FROM bills ORDER BY dueDay ASC")
    suspend fun all(): List<BillEntity>

    @Query("DELETE FROM bills WHERE id = :id")
    suspend fun delete(id: Long)
}

// ---------------------------------------------------------------------------
// Reminders — smart reminders with escalation + audit trail (framework §6).
// ---------------------------------------------------------------------------
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val triggerAt: Long,             // epoch millis
    val isCantIgnore: Boolean = false,
    val snoozeCount: Int = 0,
    val state: String = "SCHEDULED", // SCHEDULED | SNOOZED | MISSED | DONE
    val auditTrail: String = ""      // append-only log of snoozes / misses
)

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity): Long

    @Query("SELECT * FROM reminders WHERE state IN ('SCHEDULED','SNOOZED') AND triggerAt <= :now ORDER BY triggerAt ASC")
    suspend fun due(now: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE state IN ('SCHEDULED','SNOOZED') ORDER BY triggerAt ASC")
    suspend fun upcoming(): List<ReminderEntity>

    @Query("UPDATE reminders SET state = :state, auditTrail = auditTrail || :logLine WHERE id = :id")
    suspend fun transition(id: Long, state: String, logLine: String)
}

// ---------------------------------------------------------------------------
// Meals — weekly planner, manual entries (framework §6: brief recipe steps).
// Price estimates land with the backend price tables; manual est. cost for now.
// ---------------------------------------------------------------------------
@Entity(tableName = "meals")
data class MealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayOfWeek: Int,          // 1 = Monday … 7 = Sunday
    val name: String,
    val notes: String = "",      // brief steps
    val estimatedCostMinor: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface MealDao {
    @Insert
    suspend fun insert(meal: MealEntity): Long

    @Query("SELECT * FROM meals ORDER BY dayOfWeek ASC, createdAt ASC")
    suspend fun all(): List<MealEntity>

    @Query("DELETE FROM meals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM meals")
    suspend fun clearAll()
}

// ---------------------------------------------------------------------------
// Notification tokens — the ONLY thing notification ingestion may store.
// Raw and sanitized text are discarded in memory; see Sanitizer (framework §3.1).
// ---------------------------------------------------------------------------
@Entity(tableName = "notification_tokens")
data class NotificationTokenEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val intent: String,         // BILL_DUE | REMINDER | PROMO | AUTH_CODE | OTHER
    val merchant: String?,      // sanitized merchant name only
    val dayOfMonth: Int?,
    val sourcePackage: String,  // metadata, never raw text
    val receivedAt: Long
)

@Dao
interface NotificationTokenDao {
    @Insert
    suspend fun insert(token: NotificationTokenEntity)

    @Query("SELECT * FROM notification_tokens ORDER BY receivedAt DESC LIMIT :limit")
    suspend fun recent(limit: Int = 50): List<NotificationTokenEntity>

    @Query("DELETE FROM notification_tokens WHERE receivedAt < :before")
    suspend fun prune(before: Long)
}

// ---------------------------------------------------------------------------
// Occasions — birthdays, school events, anniversaries (unified calendar).
// Month/day recurrence; the year is irrelevant until scheduled.
// ---------------------------------------------------------------------------
@Entity(tableName = "occasions")
data class OccasionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val month: Int,          // 1-12
    val day: Int,            // 1-31
    val type: String = "EVENT", // BIRTHDAY | EVENT | ANNIVERSARY
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface OccasionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(o: OccasionEntity): Long

    @Query("SELECT * FROM occasions ORDER BY month ASC, day ASC")
    suspend fun all(): List<OccasionEntity>

    @Query("DELETE FROM occasions WHERE id = :id")
    suspend fun delete(id: Long)
}
