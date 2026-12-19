package com.hussain.carmind.data.ai

import android.content.ContentValues
import android.database.Cursor
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.domain.ai.AiChatMessage
import com.hussain.carmind.domain.ai.AiChatRole
import com.hussain.carmind.domain.ai.AiChatSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Contract for offline SQLite storage of CarMind AI multi-turn chat sessions and messages.
 */
interface AiChatRepository {
    fun observeSessionsForVehicle(vehicleId: Long): Flow<List<AiChatSession>>
    fun observeMessages(sessionId: Long): Flow<List<AiChatMessage>>
    suspend fun createSession(
        vehicleId: Long,
        title: String,
        reportId: Long? = null,
        contextSnapshotJson: String = ""
    ): AiChatSession

    suspend fun getSession(sessionId: Long): AiChatSession?
    suspend fun getMessagesOnce(sessionId: Long): List<AiChatMessage>
    suspend fun findLatestSessionForReport(vehicleId: Long, reportId: Long): AiChatSession?
    suspend fun appendMessage(
        sessionId: Long,
        role: AiChatRole,
        text: String,
        updatedTitleIfAuto: String? = null
    ): AiChatMessage

    suspend fun updateSessionTitle(sessionId: Long, newTitle: String)
    suspend fun deleteSession(sessionId: Long)
}

/**
 * SQLite implementation executing all database operations strictly on [DispatcherProvider.io].
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SqliteAiChatRepository(
    private val dbHelper: CarMindDatabaseHelper,
    private val dispatcherProvider: DispatcherProvider
) : AiChatRepository {

    private val changeTick = MutableStateFlow(0L)
    private val writeMutex = Mutex()

    override fun observeSessionsForVehicle(vehicleId: Long): Flow<List<AiChatSession>> =
        changeTick.flatMapLatest {
            flow { emit(querySessionsForVehicle(vehicleId)) }
        }.flowOn(dispatcherProvider.io)

    override fun observeMessages(sessionId: Long): Flow<List<AiChatMessage>> =
        changeTick.flatMapLatest {
            flow { emit(if (sessionId <= 0L) emptyList() else getMessagesOnce(sessionId)) }
        }.flowOn(dispatcherProvider.io)

    override suspend fun createSession(
        vehicleId: Long,
        title: String,
        reportId: Long?,
        contextSnapshotJson: String
    ): AiChatSession = withContext(dispatcherProvider.io) {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "محادثة CarMind AI" }
        val newId = writeMutex.withLock {
            val cv = ContentValues().apply {
                put("vehicle_id", vehicleId)
                put("title", cleanTitle)
                if (reportId != null) put("report_id", reportId) else putNull("report_id")
                put("context_snapshot_json", contextSnapshotJson)
                put("created_at", now)
                put("updated_at", now)
            }
            dbHelper.writableDatabase.insertOrThrow(CarMindDatabaseHelper.TABLE_AI_CHAT_SESSIONS, null, cv)
        }
        changeTick.value++
        AiChatSession(
            id = newId,
            vehicleId = vehicleId,
            title = cleanTitle,
            reportId = reportId,
            contextSnapshotJson = contextSnapshotJson,
            createdAtMs = now,
            updatedAtMs = now,
            lastMessagePreview = ""
        )
    }

    override suspend fun getSession(sessionId: Long): AiChatSession? =
        withContext(dispatcherProvider.io) {
            if (sessionId <= 0L) return@withContext null
            val db = dbHelper.readableDatabase
            db.rawQuery(
                """
                SELECT s.id, s.vehicle_id, s.title, s.report_id, s.context_snapshot_json,
                       s.created_at, s.updated_at,
                       COALESCE(
                           (SELECT m.text FROM ${CarMindDatabaseHelper.TABLE_AI_CHAT_MESSAGES} m
                            WHERE m.session_id = s.id
                            ORDER BY m.timestamp_ms DESC, m.id DESC LIMIT 1),
                           ''
                       ) AS last_msg
                FROM ${CarMindDatabaseHelper.TABLE_AI_CHAT_SESSIONS} s
                WHERE s.id = ?
                LIMIT 1
                """.trimIndent(),
                arrayOf(sessionId.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.toChatSession() else null
            }
        }

    override suspend fun getMessagesOnce(sessionId: Long): List<AiChatMessage> =
        withContext(dispatcherProvider.io) {
            if (sessionId <= 0L) return@withContext emptyList()
            val list = ArrayList<AiChatMessage>()
            val db = dbHelper.readableDatabase
            db.rawQuery(
                """
                SELECT id, session_id, role, text, timestamp_ms
                FROM ${CarMindDatabaseHelper.TABLE_AI_CHAT_MESSAGES}
                WHERE session_id = ?
                ORDER BY timestamp_ms ASC, id ASC
                """.trimIndent(),
                arrayOf(sessionId.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    list.add(
                        AiChatMessage(
                            id = cursor.getLong(0),
                            sessionId = cursor.getLong(1),
                            role = AiChatRole.fromDb(cursor.getString(2)),
                            text = cursor.getString(3).orEmpty(),
                            timestampMs = cursor.getLong(4)
                        )
                    )
                }
            }
            list
        }

    override suspend fun findLatestSessionForReport(vehicleId: Long, reportId: Long): AiChatSession? =
        withContext(dispatcherProvider.io) {
            val db = dbHelper.readableDatabase
            db.rawQuery(
                """
                SELECT s.id, s.vehicle_id, s.title, s.report_id, s.context_snapshot_json,
                       s.created_at, s.updated_at,
                       COALESCE(
                           (SELECT m.text FROM ${CarMindDatabaseHelper.TABLE_AI_CHAT_MESSAGES} m
                            WHERE m.session_id = s.id
                            ORDER BY m.timestamp_ms DESC, m.id DESC LIMIT 1),
                           ''
                       ) AS last_msg
                FROM ${CarMindDatabaseHelper.TABLE_AI_CHAT_SESSIONS} s
                WHERE s.vehicle_id = ? AND s.report_id = ?
                ORDER BY s.updated_at DESC
                LIMIT 1
                """.trimIndent(),
                arrayOf(vehicleId.toString(), reportId.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.toChatSession() else null
            }
        }

    override suspend fun appendMessage(
        sessionId: Long,
        role: AiChatRole,
        text: String,
        updatedTitleIfAuto: String?
    ): AiChatMessage = withContext(dispatcherProvider.io) {
        val now = System.currentTimeMillis()
        val msgId = writeMutex.withLock {
            val db = dbHelper.writableDatabase
            db.beginTransaction()
            try {
                val msgCv = ContentValues().apply {
                    put("session_id", sessionId)
                    put("role", role.dbValue)
                    put("text", text)
                    put("timestamp_ms", now)
                }
                val id = db.insertOrThrow(CarMindDatabaseHelper.TABLE_AI_CHAT_MESSAGES, null, msgCv)
                val sessCv = ContentValues().apply {
                    put("updated_at", now)
                    if (!updatedTitleIfAuto.isNullOrBlank()) {
                        put("title", updatedTitleIfAuto.trim().take(60))
                    }
                }
                db.update(
                    CarMindDatabaseHelper.TABLE_AI_CHAT_SESSIONS,
                    sessCv,
                    "id = ?",
                    arrayOf(sessionId.toString())
                )
                db.setTransactionSuccessful()
                id
            } finally {
                db.endTransaction()
            }
        }
        changeTick.value++
        AiChatMessage(
            id = msgId,
            sessionId = sessionId,
            role = role,
            text = text,
            timestampMs = now
        )
    }

    override suspend fun updateSessionTitle(sessionId: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isBlank() || sessionId <= 0L) return
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val cv = ContentValues().apply { put("title", clean.take(60)) }
                dbHelper.writableDatabase.update(
                    CarMindDatabaseHelper.TABLE_AI_CHAT_SESSIONS,
                    cv,
                    "id = ?",
                    arrayOf(sessionId.toString())
                )
            }
        }
        changeTick.value++
    }

    override suspend fun deleteSession(sessionId: Long) {
        if (sessionId <= 0L) return
        withContext(dispatcherProvider.io) {
            writeMutex.withLock {
                val db = dbHelper.writableDatabase
                db.beginTransaction()
                try {
                    db.delete(
                        CarMindDatabaseHelper.TABLE_AI_CHAT_MESSAGES,
                        "session_id = ?",
                        arrayOf(sessionId.toString())
                    )
                    db.delete(
                        CarMindDatabaseHelper.TABLE_AI_CHAT_SESSIONS,
                        "id = ?",
                        arrayOf(sessionId.toString())
                    )
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
        }
        changeTick.value++
    }

    private fun querySessionsForVehicle(vehicleId: Long): List<AiChatSession> {
        val result = ArrayList<AiChatSession>()
        val db = dbHelper.readableDatabase
        db.rawQuery(
            """
            SELECT s.id, s.vehicle_id, s.title, s.report_id, s.context_snapshot_json,
                   s.created_at, s.updated_at,
                   COALESCE(
                       (SELECT m.text FROM ${CarMindDatabaseHelper.TABLE_AI_CHAT_MESSAGES} m
                        WHERE m.session_id = s.id
                        ORDER BY m.timestamp_ms DESC, m.id DESC LIMIT 1),
                       ''
                   ) AS last_msg
            FROM ${CarMindDatabaseHelper.TABLE_AI_CHAT_SESSIONS} s
            WHERE s.vehicle_id = ?
            ORDER BY s.updated_at DESC
            LIMIT 100
            """.trimIndent(),
            arrayOf(vehicleId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toChatSession())
            }
        }
        return result
    }

    private fun Cursor.toChatSession(): AiChatSession =
        AiChatSession(
            id = getLong(0),
            vehicleId = getLong(1),
            title = getString(2).orEmpty(),
            reportId = if (isNull(3)) null else getLong(3),
            contextSnapshotJson = getString(4).orEmpty(),
            createdAtMs = getLong(5),
            updatedAtMs = getLong(6),
            lastMessagePreview = getString(7).orEmpty().replace('\n', ' ').trim().take(120)
        )
}
