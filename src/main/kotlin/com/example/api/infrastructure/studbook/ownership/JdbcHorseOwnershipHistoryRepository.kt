package com.example.api.infrastructure.studbook.ownership

import com.example.api.application.studbook.ownership.HorseOwnershipHistoryQueries
import com.example.api.application.studbook.ownership.HorseOwnershipHistoryView
import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistoryRepository
import com.example.api.domain.studbook.model.ownership.OwnershipRecord
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.infrastructure.shared.orThrow
import java.time.LocalDate
import java.util.UUID
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import org.springframework.transaction.support.TransactionSynchronizationManager

@Repository
class JdbcHorseOwnershipHistoryRepository(private val jdbc: JdbcClient) :
    HorseOwnershipHistoryRepository {
    override fun findByHorseId(worldId: WorldId, horseId: BloodHorseId): HorseOwnershipHistory? =
        jdbc.ownershipRecords(worldId, horseId)?.let { records ->
            HorseOwnershipHistory.reconstitute(horseId, records)
        }

    override fun findForUpdate(worldId: WorldId, horseId: BloodHorseId): HorseOwnershipHistory? {
        check(TransactionSynchronizationManager.isActualTransactionActive()) {
            "所有履歴の追記にはトランザクションが必要です"
        }
        // 履歴がまだない初回も馬の行ならロックできる。待機中の追記を読むため取得後に別の文で照会する。
        val found =
            jdbc
                .sql(
                    """
                    SELECT id FROM studbook.blood_horse
                    WHERE world_id = :world AND id = :horse FOR UPDATE
                    """
                        .trimIndent(),
                )
                .param("world", worldId.value)
                .param("horse", horseId.value)
                .query(UUID::class.java)
                .optional()
                .isPresent
        return if (found) findByHorseId(worldId, horseId) else null
    }

    override fun append(worldId: WorldId, horseId: BloodHorseId, record: OwnershipRecord) {
        jdbc
            .sql(
                """
                INSERT INTO studbook.horse_ownership
                    (world_id, blood_horse_id, owner_id, effective_on, reported_on)
                VALUES (:world, :horse, :owner, :effective, :reported)
                """
                    .trimIndent(),
            )
            .param("world", worldId.value)
            .param("horse", horseId.value)
            .param("owner", record.ownerId.value)
            .param("effective", record.effectiveOn)
            .param("reported", record.reportedOn)
            .update()
    }
}

@Repository
class JdbcHorseOwnershipHistoryQueries(private val jdbc: JdbcClient) :
    HorseOwnershipHistoryQueries {
    override fun findByHorseId(
        worldId: WorldId,
        horseId: BloodHorseId,
    ): HorseOwnershipHistoryView? =
        jdbc.ownershipRecords(worldId, horseId)?.let {
            HorseOwnershipHistoryView(horseId.value, it)
        }
}

/** 馬が存在して履歴が空なら外部結合の結果は1行、馬が存在しなければ0行。 */
private fun JdbcClient.ownershipRecords(
    worldId: WorldId,
    horseId: BloodHorseId,
): List<OwnershipRecord>? {
    val rows =
        sql(
                """
                SELECT o.owner_id, o.effective_on, o.reported_on
                FROM studbook.blood_horse AS h
                LEFT JOIN studbook.horse_ownership AS o
                    ON o.world_id = h.world_id AND o.blood_horse_id = h.id
                WHERE h.world_id = :world AND h.id = :horse
                ORDER BY o.effective_on
                """
                    .trimIndent(),
            )
            .param("world", worldId.value)
            .param("horse", horseId.value)
            .query { rs, _ ->
                rs.getObject("owner_id", UUID::class.java)?.let { owner ->
                    OwnershipRecord.create(
                            PartyId(owner),
                            rs.getObject("effective_on", LocalDate::class.java),
                            rs.getObject("reported_on", LocalDate::class.java),
                        )
                        .orThrow()
                }
            }
            .list()
    return if (rows.isEmpty()) null else rows.filterNotNull()
}
