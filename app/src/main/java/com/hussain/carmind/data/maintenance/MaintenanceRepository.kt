package com.hussain.carmind.data.maintenance

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.domain.maintenance.MaintenanceCategory
import com.hussain.carmind.domain.maintenance.MaintenanceLog
import com.hussain.carmind.domain.maintenance.MaintenanceReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Offline SQLite repository contract for consumable maintenance reminders and service/expense logs.
 */
interface MaintenanceRepository {
    val reminders: StateFlow<List<MaintenanceReminder>>
    val logs: StateFlow<List<MaintenanceLog>>

    suspend fun refreshAll()
    suspend fun saveReminder(reminder: MaintenanceReminder): Long
    suspend fun deleteReminder(reminderId: Long)
    suspend fun markReminderServiced(
        reminderId: Long,
        doneAtMs: Long,
        currentOdometerKm: Double,
        costSar: Float,
        shopName: String,
        notes: String
    ): Long
    suspend fun saveLog(log: MaintenanceLog): Long
    suspend fun deleteLog(logId: Long)
    fun release() {}
}

/**
 * Pure SQLiteOpenHelper implementation executing ALL database I/O strictly on [DispatcherProvider.io].
 */
class SqliteMaintenanceRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val dispatcherProvider: DispatcherProvider
) : MaintenanceRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val writeMutex = Mutex()

    private val _reminders = MutableStateFlow<List<MaintenanceReminder>>(emptyList())
    override val reminders: StateFlow<List<MaintenanceReminder>> = _reminders.asStateFlow()

    private val _logs = MutableStateFlow<List<MaintenanceLog>>(emptyList())
    override val logs: StateFlow<List<MaintenanceLog>> = _logs.asStateFlow()

    init {
        repoScope.launch {
            refreshAll()
        }
    }

    override suspend fun refreshAll() {
        val (loadedReminders, loadedLogs) = withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                queryRemindersLocked() to queryLogsLocked()
            }
        }
        _reminders.value = loadedReminders
        _logs.value = loadedLogs
    }

    override suspend fun saveReminder(reminder: MaintenanceReminder): Long =
        withContext(dispatcherProvider.io) {
            val sanitized = reminder.copy(
                vehicleId = reminder.vehicleId.coerceAtLeast(1L),
                title = reminder.title.trim().ifBlank { reminder.category.titleArabic },
                intervalKm = reminder.intervalKm?.takeIf { it > 0 },
                intervalMonths = reminder.intervalMonths?.takeIf { it > 0 },
                lastServiceOdometerKm = reminder.lastServiceOdometerKm.coerceAtLeast(0.0),
                notes = reminder.notes.trim()
            )
            var savedId = sanitized.id
            val refreshed = writeMutex.withLock {
                val db = dbHelper.writableDatabase
                if (sanitized.id <= 0L) {
                    savedId = db.insertOrThrow(
                        CarMindDatabaseHelper.TABLE_MAINTENANCE_REMINDERS,
                        null,
                        sanitized.toContentValues()
                    )
                } else {
                    val rows = db.update(
                        CarMindDatabaseHelper.TABLE_MAINTENANCE_REMINDERS,
                        sanitized.toContentValues(),
                        "id = ?",
                        arrayOf(sanitized.id.toString())
                    )
                    if (rows == 0) {
                        savedId = db.insertOrThrow(
                            CarMindDatabaseHelper.TABLE_MAINTENANCE_REMINDERS,
                            null,
                            sanitized.toContentValues()
                        )
                    }
                }
                queryRemindersLocked()
            }
            _reminders.value = refreshed
            savedId
        }

    override suspend fun deleteReminder(reminderId: Long) {
        val refreshed = withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.delete(
                    CarMindDatabaseHelper.TABLE_MAINTENANCE_REMINDERS,
                    "id = ?",
                    arrayOf(reminderId.toString())
                )
                queryRemindersLocked()
            }
        }
        _reminders.value = refreshed
    }

    override suspend fun markReminderServiced(
        reminderId: Long,
        doneAtMs: Long,
        currentOdometerKm: Double,
        costSar: Float,
        shopName: String,
        notes: String
    ): Long = withContext(dispatcherProvider.io) {
        val cleanOdo = currentOdometerKm.coerceAtLeast(0.0)
        val cleanCost = costSar.coerceAtLeast(0f)
        val cleanShop = shopName.trim()
        val cleanNotes = notes.trim()

        var insertedLogId = 0L
        val (refreshedReminders, refreshedLogs) = writeMutex.withLock {
            val db = dbHelper.writableDatabase
            val reminder = queryReminderByIdLocked(db, reminderId)
                ?: return@withLock queryRemindersLocked() to queryLogsLocked()
            db.beginTransaction()
            try {
                val reminderUpdate = ContentValues().apply {
                    put("last_done_odometer_km", cleanOdo)
                    put("last_done_at_ms", doneAtMs)
                }
                db.update(
                    CarMindDatabaseHelper.TABLE_MAINTENANCE_REMINDERS,
                    reminderUpdate,
                    "id = ?",
                    arrayOf(reminderId.toString())
                )

                val newLog = MaintenanceLog(
                    vehicleId = reminder.vehicleId,
                    reminderId = reminder.id,
                    category = reminder.category,
                    title = reminder.title,
                    costSar = cleanCost,
                    serviceDateMs = doneAtMs,
                    odometerKm = cleanOdo,
                    shopName = cleanShop,
                    notes = cleanNotes.ifBlank { "تجديد دوري: ${reminder.title}" }
                )
                insertedLogId = db.insertOrThrow(
                    CarMindDatabaseHelper.TABLE_MAINTENANCE_LOGS,
                    null,
                    newLog.toContentValues()
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            queryRemindersLocked() to queryLogsLocked()
        }
        _reminders.value = refreshedReminders
        _logs.value = refreshedLogs
        insertedLogId
    }

    override suspend fun saveLog(log: MaintenanceLog): Long =
        withContext(dispatcherProvider.io) {
            val sanitized = log.copy(
                vehicleId = log.vehicleId.coerceAtLeast(1L),
                title = log.title.trim().ifBlank { log.category.titleArabic },
                costSar = log.costSar.coerceAtLeast(0f),
                odometerKm = log.odometerKm.coerceAtLeast(0.0),
                shopName = log.shopName.trim(),
                notes = log.notes.trim()
            )
            var savedId = sanitized.id
            val refreshed = writeMutex.withLock {
                val db = dbHelper.writableDatabase
                if (sanitized.id <= 0L) {
                    savedId = db.insertOrThrow(
                        CarMindDatabaseHelper.TABLE_MAINTENANCE_LOGS,
                        null,
                        sanitized.toContentValues()
                    )
                } else {
                    val rows = db.update(
                        CarMindDatabaseHelper.TABLE_MAINTENANCE_LOGS,
                        sanitized.toContentValues(),
                        "id = ?",
                        arrayOf(sanitized.id.toString())
                    )
                    if (rows == 0) {
                        savedId = db.insertOrThrow(
                            CarMindDatabaseHelper.TABLE_MAINTENANCE_LOGS,
                            null,
                            sanitized.toContentValues()
                        )
                    }
                }
                queryLogsLocked()
            }
            _logs.value = refreshed
            savedId
        }

    override suspend fun deleteLog(logId: Long) {
        val refreshed = withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.delete(
                    CarMindDatabaseHelper.TABLE_MAINTENANCE_LOGS,
                    "id = ?",
                    arrayOf(logId.toString())
                )
                queryLogsLocked()
            }
        }
        _logs.value = refreshed
    }

    private fun queryRemindersLocked(): List<MaintenanceReminder> {
        val db = dbHelper.readableDatabase
        val out = ArrayList<MaintenanceReminder>(32)
        db.rawQuery(
            """
            SELECT * FROM ${CarMindDatabaseHelper.TABLE_MAINTENANCE_REMINDERS}
            ORDER BY created_at_ms DESC, id DESC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(cursor.toMaintenanceReminder())
            }
        }
        return out
    }

    private fun queryReminderByIdLocked(
        db: android.database.sqlite.SQLiteDatabase,
        reminderId: Long
    ): MaintenanceReminder? {
        db.rawQuery(
            "SELECT * FROM ${CarMindDatabaseHelper.TABLE_MAINTENANCE_REMINDERS} WHERE id = ? LIMIT 1",
            arrayOf(reminderId.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toMaintenanceReminder() else null
        }
    }

    private fun queryLogsLocked(): List<MaintenanceLog> {
        val db = dbHelper.readableDatabase
        val out = ArrayList<MaintenanceLog>(64)
        db.rawQuery(
            """
            SELECT * FROM ${CarMindDatabaseHelper.TABLE_MAINTENANCE_LOGS}
            ORDER BY done_at_ms DESC, id DESC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(cursor.toMaintenanceLog())
            }
        }
        return out
    }

    private fun MaintenanceReminder.toContentValues(): ContentValues = ContentValues().apply {
        put("vehicle_id", vehicleId)
        put("title", title)
        put("category", category.name)
        put("interval_km", intervalKm ?: 0)
        put("interval_months", intervalMonths ?: 0)
        put("last_done_odometer_km", lastServiceOdometerKm)
        put("last_done_at_ms", lastServiceDateMs)
        put("notes", notes)
        put("created_at_ms", createdAtMs)
    }

    private fun MaintenanceLog.toContentValues(): ContentValues = ContentValues().apply {
        put("vehicle_id", vehicleId)
        if (reminderId != null) put("reminder_id", reminderId) else putNull("reminder_id")
        put("category", category.name)
        put("title", title)
        put("cost_sar", costSar)
        put("done_at_ms", serviceDateMs)
        put("odometer_km", odometerKm)
        put("shop_name", shopName)
        put("notes", notes)
    }

    private fun Cursor.toMaintenanceReminder(): MaintenanceReminder {
        val rawIntervalKm = getInt(getColumnIndexOrThrow("interval_km"))
        val rawIntervalMonths = getInt(getColumnIndexOrThrow("interval_months"))
        return MaintenanceReminder(
            id = getLong(getColumnIndexOrThrow("id")),
            vehicleId = getLong(getColumnIndexOrThrow("vehicle_id")).coerceAtLeast(1L),
            title = getString(getColumnIndexOrThrow("title")).orEmpty(),
            category = MaintenanceCategory.fromStored(getString(getColumnIndexOrThrow("category"))),
            intervalKm = rawIntervalKm.takeIf { it > 0 },
            intervalMonths = rawIntervalMonths.takeIf { it > 0 },
            lastServiceOdometerKm = getDouble(getColumnIndexOrThrow("last_done_odometer_km")),
            lastServiceDateMs = getLong(getColumnIndexOrThrow("last_done_at_ms")),
            notes = getString(getColumnIndexOrThrow("notes")).orEmpty(),
            createdAtMs = getLong(getColumnIndexOrThrow("created_at_ms"))
        )
    }

    override fun release() {
        repoScope.cancel()
    }

    private fun Cursor.toMaintenanceLog(): MaintenanceLog {
        val remIdx = getColumnIndexOrThrow("reminder_id")
        return MaintenanceLog(
            id = getLong(getColumnIndexOrThrow("id")),
            vehicleId = getLong(getColumnIndexOrThrow("vehicle_id")).coerceAtLeast(1L),
            reminderId = if (isNull(remIdx)) null else getLong(remIdx),
            category = MaintenanceCategory.fromStored(getString(getColumnIndexOrThrow("category"))),
            title = getString(getColumnIndexOrThrow("title")).orEmpty(),
            costSar = getFloat(getColumnIndexOrThrow("cost_sar")),
            serviceDateMs = getLong(getColumnIndexOrThrow("done_at_ms")),
            odometerKm = getDouble(getColumnIndexOrThrow("odometer_km")),
            shopName = getString(getColumnIndexOrThrow("shop_name")).orEmpty(),
            notes = getString(getColumnIndexOrThrow("notes")).orEmpty()
        )
    }
}
