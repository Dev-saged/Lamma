package com.devsaged.lamma.data.repo

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.decodeFromString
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
        val backup = db.withTransaction {
            val sessions = db.sessions().all()
            BackupFile(
                exportedAt = System.currentTimeMillis(),
                players = db.players().all(),
                sessions = sessions,
                rounds = sessions.flatMap { db.rounds().forSession(it.id) },
                ruleSets = db.ruleSets().all(),
            )
        }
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

    /** Merge a backup atomically; old local sessions remain unchanged. */
    suspend fun restore(file: File): RestoreResult = withContext(Dispatchers.IO) {
        try {
            require(file.isFile && file.length() in 1L..25_000_000L)
            val backup = json.decodeFromString<BackupFile>(file.readText())
            validate(backup)
            db.withTransaction {
                val names = db.players().all().mapTo(mutableSetOf()) { it.name.trim() }
                for (player in backup.players) {
                    if (names.add(player.name.trim())) db.players().insert(player.copy(id = 0))
                }
                val rules = db.ruleSets().all().mapTo(mutableSetOf()) { Triple(it.name, it.family, it.rulesJson) }
                for (rule in backup.ruleSets) {
                    if (rules.add(Triple(rule.name, rule.family, rule.rulesJson))) {
                        db.ruleSets().insert(rule.copy(id = 0))
                    }
                }
                val sessionIds = backup.sessions.associate { session ->
                    session.id to db.sessions().insert(session.copy(id = 0))
                }
                for (round in backup.rounds.sortedWith(compareBy({ it.sessionId }, { it.seq }))) {
                    db.rounds().insert(round.copy(id = 0, sessionId = sessionIds.getValue(round.sessionId)))
                }
            }
            RestoreResult.Ok(backup.sessions.size, backup.rounds.size)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IllegalArgumentException) {
            RestoreResult.NotABackup("invalid_format")
        } catch (_: java.io.IOException) {
            RestoreResult.NotABackup("unreadable_file")
        }
    }

    private fun validate(backup: BackupFile) {
        require(backup.format == "lamma-backup" && backup.version == 1)
        require(backup.players.all { it.name.isNotBlank() })
        val repo = GameRepository(db)
        val sessions = backup.sessions.associateBy { it.id }
        require(sessions.size == backup.sessions.size && sessions.keys.all { it > 0 })
        for (session in backup.sessions) {
            repo.seatsOf(session)
            require(session.status in setOf("ACTIVE", "COMPLETED", "ARCHIVED"))
            require(session.kingdomOwnerSeat in 0..3)
            require(session.winnerTeam == null || session.winnerTeam in 0..1)
            when (session.family) {
                "TRIX" -> repo.trixRulesOf(session)
                "TARNEEB" -> repo.tarneebRulesOf(session)
                else -> throw IllegalArgumentException("Unknown game family")
            }
        }
        for ((id, rounds) in backup.rounds.groupBy { it.sessionId }) {
            require(id in sessions)
            val ordered = rounds.sortedBy { it.seq }
            val seen = mutableSetOf<Int>()
            for (round in ordered) {
                require(round.seq > 0 && round.seq !in seen)
                require(round.undoesSeq == null || round.undoesSeq in seen)
                val deltas = json.decodeFromString<List<Int>>(round.deltasJson)
                require(deltas.size == 4 && deltas.all { it in -1_000_000..1_000_000 })
                when (round.kind) {
                    "trix_deal" -> json.decodeFromString<com.devsaged.lamma.domain.trix.TrixDealEntry>(requireNotNull(round.payloadJson))
                    "tarneeb_round" -> json.decodeFromString<com.devsaged.lamma.domain.tarneeb.TarneebRoundEntry>(requireNotNull(round.payloadJson))
                }
                seen.add(round.seq)
            }
        }
    }
}
