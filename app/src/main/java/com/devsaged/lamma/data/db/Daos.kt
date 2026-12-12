package com.devsaged.lamma.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {
    @Insert suspend fun insert(p: PlayerEntity): Long
    @Update suspend fun update(p: PlayerEntity)
    @Query("DELETE FROM players WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM players ORDER BY name") fun observeAll(): Flow<List<PlayerEntity>>
    @Query("SELECT * FROM players ORDER BY name") suspend fun all(): List<PlayerEntity>
}

@Dao
interface SessionDao {
    @Insert suspend fun insert(s: SessionEntity): Long
    @Update suspend fun update(s: SessionEntity)
    @Query("SELECT * FROM sessions WHERE id = :id") suspend fun byId(id: Long): SessionEntity?
    @Query("SELECT * FROM sessions ORDER BY updatedAt DESC") fun observeAll(): Flow<List<SessionEntity>>
    @Query("SELECT * FROM sessions ORDER BY updatedAt DESC") suspend fun all(): List<SessionEntity>
    @Query("SELECT * FROM sessions WHERE status = 'ACTIVE' ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latestActive(): SessionEntity?
    @Query("DELETE FROM sessions WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface RoundDao {
    @Insert suspend fun insert(r: RoundEntity): Long
    @Query("SELECT * FROM rounds WHERE sessionId = :sessionId ORDER BY seq") 
    suspend fun forSession(sessionId: Long): List<RoundEntity>
    @Query("DELETE FROM rounds WHERE sessionId = :sessionId") suspend fun deleteForSession(sessionId: Long)
    @Query("SELECT COALESCE(MAX(seq), 0) FROM rounds WHERE sessionId = :sessionId")
    suspend fun maxSeq(sessionId: Long): Int
}

@Dao
interface RuleSetDao {
    @Insert suspend fun insert(r: RuleSetEntity): Long
    @Query("DELETE FROM custom_rulesets WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM custom_rulesets ORDER BY name") fun observeAll(): Flow<List<RuleSetEntity>>
    @Query("SELECT * FROM custom_rulesets ORDER BY id") suspend fun all(): List<RuleSetEntity>
    @Query("SELECT * FROM custom_rulesets WHERE id = :id") suspend fun byId(id: Long): RuleSetEntity?
}
