package com.example.api.application.studbook.ownership

import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.ownership.ConflictingOwnership
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistoryRepository
import com.example.api.domain.studbook.model.ownership.OwnershipRecord
import com.example.api.domain.studbook.model.ownership.ReportBeforeOwnership
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.domain.studbook.model.party.PartyRepository
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.binding
import com.github.michaelbull.result.mapError
import com.github.michaelbull.result.toResultOr
import java.time.LocalDate
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class RecordOwnershipCommand(
    val horseId: UUID,
    val ownerId: UUID,
    val effectiveOn: LocalDate,
    val reportedOn: LocalDate,
)

sealed interface RecordOwnershipError {
    data class HorseNotFound(val horseId: UUID) : RecordOwnershipError

    data class OwnerNotFound(val ownerId: UUID) : RecordOwnershipError

    data class InvalidDates(val cause: ReportBeforeOwnership) : RecordOwnershipError

    data class Conflict(val cause: ConflictingOwnership) : RecordOwnershipError
}

/** 照合を終えた届出を記録する。異動報告書自体の受付・照合は別の手続。 */
@Service
class RecordOwnershipUseCase(
    private val histories: HorseOwnershipHistoryRepository,
    private val parties: PartyRepository,
) {
    @Transactional
    operator fun invoke(
        actor: Actor,
        command: Command<RecordOwnershipCommand>,
    ): Result<HorseOwnershipHistory, RecordOwnershipError> = binding {
        val input = command.payload
        val horseId = BloodHorseId(input.horseId)
        val ownerId = PartyId(input.ownerId)
        val entry =
            OwnershipRecord.create(ownerId, input.effectiveOn, input.reportedOn)
                .mapError { RecordOwnershipError.InvalidDates(it) }
                .bind()
        val history =
            histories
                .findForUpdate(actor.worldId, horseId)
                .toResultOr { RecordOwnershipError.HorseNotFound(input.horseId) }
                .bind()
        parties
            .findById(actor.worldId, ownerId)
            .toResultOr { RecordOwnershipError.OwnerNotFound(input.ownerId) }
            .bind()
        val updated = history.record(entry).mapError { RecordOwnershipError.Conflict(it) }.bind()
        if (entry !in history.records) histories.append(actor.worldId, horseId, entry)
        updated
    }
}
