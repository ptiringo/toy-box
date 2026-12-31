package com.example.api.application.studbook.ownership

import com.example.api.application.studbook.horse.BloodHorseNotFound
import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.ownership.OwnershipRecord
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.toResultOr
import java.util.UUID
import org.jmolecules.architecture.cqrs.QueryModel
import org.springframework.stereotype.Service

data class GetHorseOwnershipHistoryQuery(val horseId: UUID)

@QueryModel
data class HorseOwnershipHistoryView(val horseId: UUID, val records: List<OwnershipRecord>)

interface HorseOwnershipHistoryQueries {
    fun findByHorseId(worldId: WorldId, horseId: BloodHorseId): HorseOwnershipHistoryView?
}

@Service
class GetHorseOwnershipHistoryUseCase(private val histories: HorseOwnershipHistoryQueries) {
    operator fun invoke(
        actor: Actor,
        query: GetHorseOwnershipHistoryQuery,
    ): Result<HorseOwnershipHistoryView, BloodHorseNotFound> =
        histories.findByHorseId(actor.worldId, BloodHorseId(query.horseId)).toResultOr {
            BloodHorseNotFound(query.horseId)
        }
}
