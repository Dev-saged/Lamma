package com.devsaged.lamma.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import kotlinx.serialization.Serializable
import androidx.room.Index
import androidx.room.PrimaryKey

@Serializable
@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "sessions",
    indices = [Index("status"), Index("updatedAt")],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** e.g. TRIX_NORMAL, TRIX_COMPLEX_PARTNERSHIP, TARNEEB_CLASSIC, TARNEEB_CUSTOM:<rulesetId> */
    val gameKey: String,
    val family: String,
    /** Full rule set snapshot as JSON: sessions keep the rules they started with. */
    val rulesJson: String,
    /** Seat names + team mapping as JSON. */
    val seatsJson: String,
    val status: String,
    val kingdomOwnerSeat: Int = 0,
    val winnerTeam: Int? = null,
    @ColumnInfo(defaultValue = "1") val startingRound: Int = 1,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
@Entity(
    tableName = "rounds",
    indices = [Index("sessionId", "seq")],
)
data class RoundEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val seq: Int,
    /** trix_deal, tarneeb_round, undo:..., redo:..., correct-revert:..., correction */
    val kind: String,
    /** Engine entry payload as JSON (null for undo rows). */
    val payloadJson: String?,
    val deltasJson: String,
    val undoesSeq: Int? = null,
    val note: String = "",
    val createdAt: Long,
)

@Serializable
@Entity(tableName = "custom_rulesets")
data class RuleSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val family: String,
    val rulesJson: String,
    val createdAt: Long,
)
