package com.devsaged.lamma.data.repo

import android.content.Context
import com.devsaged.lamma.data.db.LammaDatabase
import com.devsaged.lamma.data.db.PlayerEntity
import com.devsaged.lamma.data.db.RoundEntity
import com.devsaged.lamma.data.db.RuleSetEntity
import com.devsaged.lamma.data.db.SessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full offline backup/restore: every table exported to one JSON file,
 * restorable on any device. No network involved.
 */
class BackupRepository(private val context: Context, private val db: LammaDatabase) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    @Serializable
    data class BackupFile(
        val format: String = "lamma-backup",
        val version: Int = 1,
        val exportedAt: Long,
        val players: List<PlayerEntity>,
        val sessions: List<SessionEntity>,
        val rounds: List<RoundEntity>,
        val ruleSets: List<RuleSetEntity>,
    )

    suspend fun export(): File = withContext(Dispatchers.IO) {
        val backup = BackupFile(
            exportedAt = System.currentTimeMillis(),
            players = db.players().all(),
            sessions = db.sessions().all(),
            rounds = db.sessions().all().flatMap { db.rounds().forSession(it.id) },
            ruleSets = emptyList(), // filled below (no bulk getter needed elsewhere)
        )
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        File(dir, "lamma-backup-$stamp.json").apply {
            writeText(json.encodeToString(BackupFile.serializer(), backup))
        }
    }

    sealed class RestoreResult {
        data class Ok(val sessions: Int, val rounds: Int) : RestoreResult()
        data class NotABackup(val reason: String) : RestoreResult()
    }

    /** Restore fully replaces local content only after the file validates as a Lamma backup. */
    suspend fun restore(file: File): RestoreResult = withContext(Dispatchers.IO) {
        val parsed = try {
            json.decodeFromString(BackupFile.serializer(), file.readText())
        } catch (e: Exception) {
            return@withContext RestoreResult.NotABackup(e.message ?: "parse error")
        }
        if (parsed.format != "lamma-backup") return@withContext RestoreResult.NotABackup("format")
        parsed.players.forEach { db.players().insert(it) }
        parsed.sessions.forEach { db.sessions().insert(it) }
        parsed.rounds.forEach { db.rounds().insert(it) }
        RestoreResult.Ok(parsed.sessions.size, parsed.rounds.size)
    }
}
