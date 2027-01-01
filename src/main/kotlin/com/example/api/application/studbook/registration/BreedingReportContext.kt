package com.example.api.application.studbook.registration

import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.breeding.BreedingRegistration
import com.example.api.domain.studbook.model.breeding.BreedingRegistrationRepository
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.breeding.BreedingResultRepository
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistoryRepository
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Ok
import com.github.michaelbull.result.Result
import java.util.UUID
import org.springframework.stereotype.Service

internal data class BreedingReportContext(
    val result: BreedingResult,
    val broodmare: BreedingRegistration,
    val history: HorseOwnershipHistory,
)

@Service
class BreedingReportContextLoader(
    private val results: BreedingResultRepository,
    private val registrations: BreedingRegistrationRepository,
    private val histories: HorseOwnershipHistoryRepository,
) {
    internal fun load(
        worldId: WorldId,
        resultId: UUID,
    ): Result<BreedingReportContext, RegistrationError> {
        val result =
            results.findById(worldId, BreedingResultId(resultId))
                ?: return Err(RegistrationError.UnknownResult)
        val broodmare = checkNotNull(registrations.findById(worldId, result.breedingRegistrationId))
        val history = checkNotNull(histories.findByHorseId(worldId, broodmare.registeredHorseId))
        return Ok(BreedingReportContext(result, broodmare, history))
    }
}
