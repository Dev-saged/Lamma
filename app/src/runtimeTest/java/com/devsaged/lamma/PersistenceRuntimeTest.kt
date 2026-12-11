package com.devsaged.lamma

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.view.View
import java.util.Locale
import androidx.room.Room
import com.devsaged.lamma.data.db.LammaDatabase
import com.devsaged.lamma.data.db.RuleSetEntity
import com.devsaged.lamma.data.repo.BackupRepository
import com.devsaged.lamma.data.repo.GameRepository
import com.devsaged.lamma.domain.model.GameFamily
import com.devsaged.lamma.domain.model.SeatAssignment
import com.devsaged.lamma.domain.rules.RulePresets
import com.devsaged.lamma.domain.trix.TrixContract
import com.devsaged.lamma.domain.trix.TrixDealEntry
import com.devsaged.lamma.domain.trix.TrixRules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PersistenceRuntimeTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun open(name: String) = Room.databaseBuilder(context, LammaDatabase::class.java, name).build()

    @Test fun `Room migrates existing players and sessions from schema one`() = runBlocking {
        val name = "migration-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name)
        path.parentFile?.mkdirs()
        val schema = sequenceOf(
            java.io.File("schemas/com.devsaged.lamma.data.db.LammaDatabase/1.json"),
            java.io.File("app/schemas/com.devsaged.lamma.data.db.LammaDatabase/1.json"),
        ).first { it.exists() }.readText()
        val versionOne = kotlinx.serialization.json.Json.parseToJsonElement(schema) as kotlinx.serialization.json.JsonObject
        val database = versionOne.getValue("database") as kotlinx.serialization.json.JsonObject
        val tables = database.getValue("entities") as kotlinx.serialization.json.JsonArray
        val setup = database.getValue("setupQueries") as kotlinx.serialization.json.JsonArray
        fun text(value: kotlinx.serialization.json.JsonElement) = (value as kotlinx.serialization.json.JsonPrimitive).content
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path, null).use { raw ->
            for (entry in tables) {
                val table = entry as kotlinx.serialization.json.JsonObject
                val tableName = text(table.getValue("tableName"))
                fun execute(template: String) = raw.execSQL(template.replace("\${TABLE_NAME}", tableName))
                execute(text(table.getValue("createSql")))
                val indices = table["indices"] as? kotlinx.serialization.json.JsonArray ?: continue
                for (entryIndex in indices) execute(text((entryIndex as kotlinx.serialization.json.JsonObject).getValue("createSql")))
            }
            for (query in setup) raw.execSQL(text(query))
            raw.execSQL("INSERT INTO players (id,name,createdAt) VALUES (8,'A',1)")
            raw.execSQL("INSERT INTO sessions (id,gameKey,family,rulesJson,seatsJson,status,kingdomOwnerSeat,createdAt,updatedAt) VALUES (4,'TRIX_NORMAL','TRIX','{}','{}','ACTIVE',0,1,1)")
            raw.version = 1
        }
        try {
            open(name).use { db ->
                assertEquals("A", db.players().all().single().name)
                val migrated = db.sessions().byId(4)!!
                assertEquals(1, migrated.startingRound)
                assertEquals("TRIX_NORMAL", migrated.gameKey)
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun `both shipped resource sets provide correct reading direction and label`() {
        fun localized(language: String): Context = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) },
        )
        val ar = localized("ar")
        val en = localized("en")
        assertEquals(View.LAYOUT_DIRECTION_RTL, ar.resources.configuration.layoutDirection)
        assertEquals(View.LAYOUT_DIRECTION_LTR, en.resources.configuration.layoutDirection)
        assertEquals("لَمَّة", ar.getString(R.string.app_name))
        assertEquals("LAMMA", en.getString(R.string.app_name))
    }

    @Test fun `backup and restore preserve scores and redo history after reopening`() = runBlocking {
        val sourceName = "source-${UUID.randomUUID()}.db"
        val destName = "dest-${UUID.randomUUID()}.db"
        var source = open(sourceName)
        val dest = open(destName)
        try {
            val repo = GameRepository(source)
            val rules = repo.json.encodeToString(TrixRules.serializer(), RulePresets.trixNormal())
            val id = repo.createSession("TRIX_NORMAL", GameFamily.TRIX, rules, SeatAssignment(listOf("A", "B", "C", "D")))
            source.ruleSets().insert(RuleSetEntity(name = "Table test", family = "TRIX", rulesJson = rules, createdAt = 1L))
            val entry = TrixDealEntry(setOf(TrixContract.LTOOSH), tricks = listOf(5, 4, 3, 1))
            assertTrue(repo.recordTrixDeal(repo.session(id)!!, entry, expectedRevision = 0).isValid)
            assertFalse(repo.recordTrixDeal(repo.session(id)!!, entry, expectedRevision = 0).isValid)
            assertTrue(repo.undo(repo.session(id)!!))
            source.close()
            source = open(sourceName)
            val reopened = GameRepository(source)
            assertEquals(listOf(0, 0, 0, 0), reopened.totals(id))
            assertTrue(reopened.canRedo(id))
            val file = BackupRepository(context, source).export()
            try {
                val destRepo = GameRepository(dest)
                val existing = destRepo.createSession("TRIX_NORMAL", GameFamily.TRIX, rules, SeatAssignment(listOf("E", "F", "G", "H")))
                val importer = BackupRepository(context, dest)
                assertTrue(importer.restore(file) is BackupRepository.RestoreResult.Ok)
                val restored = dest.sessions().all().single { it.id != existing }
                assertEquals(1, dest.ruleSets().all().size)
                assertTrue(destRepo.redo(restored))
                assertEquals(listOf(-75, -60, -45, -15), destRepo.totals(restored.id))
                val original = destRepo.totals(restored.id)
                val revision = destRepo.revision(restored.id)
                val invalid = entry.copy(tricks = listOf(1, 1, 1, 1))
                assertFalse(destRepo.correctTrix(restored, invalid, revision).isValid)
                assertEquals(revision, destRepo.revision(restored.id))
                assertEquals(original, destRepo.totals(restored.id))
                assertTrue(destRepo.correctTrix(restored, entry.copy(tricks = listOf(4, 5, 3, 1)), revision).isValid)
                assertEquals(listOf(-60, -75, -45, -15), destRepo.totals(restored.id))
                assertEquals(1, destRepo.effectiveRounds(restored.id).size)
                assertEquals(revision + 2, destRepo.revision(restored.id))
                val first = destRepo.effectiveRounds(restored.id).single()
                val king = TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS),
                    king = com.devsaged.lamma.domain.trix.KingResult(0))
                assertTrue(destRepo.recordTrixDeal(destRepo.session(restored.id)!!, king).isValid)
                val historyVersion = destRepo.revision(restored.id)
                val historyTotals = destRepo.totals(restored.id)
                assertFalse(destRepo.correctTrix(restored, king, historyVersion, first.seq).isValid)
                assertEquals(historyVersion, destRepo.revision(restored.id))
                assertEquals(historyTotals, destRepo.totals(restored.id))
                assertTrue(destRepo.correctTrix(restored, entry, historyVersion, first.seq).isValid)
                assertEquals(listOf(-150, -60, -45, -15), destRepo.totals(restored.id))
                assertEquals(2, destRepo.effectiveRounds(restored.id).size)
                val format = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                val snapshot = format.decodeFromString(BackupRepository.BackupFile.serializer(), file.readText())
                val tampered = snapshot.copy(rounds = snapshot.rounds.mapIndexed { index, row ->
                    if (index == 0) row.copy(deltasJson = "[0,0,0,0]") else row
                })
                file.writeText(format.encodeToString(BackupRepository.BackupFile.serializer(), tampered))
                assertTrue(importer.restore(file) is BackupRepository.RestoreResult.NotABackup)
                assertEquals(2, dest.sessions().all().size)
                file.writeText("{\"format\":\"lamma-backup\"}")
                assertTrue(importer.restore(file) is BackupRepository.RestoreResult.NotABackup)
                assertEquals(2, dest.sessions().all().size)
            } finally { file.delete() }
        } finally {
            source.close(); dest.close()
            context.deleteDatabase(sourceName); context.deleteDatabase(destName)
        }
    }
}
