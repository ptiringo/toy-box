package com.example.api.application.studbook.registration

import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.domain.studbook.model.registration.FoalRegistrationForm
import com.example.api.domain.studbook.model.registration.RefusalReview
import com.example.api.domain.studbook.model.registration.RegistrationApplicationId
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.toResultOr
import java.util.UUID
import org.jmolecules.architecture.cqrs.QueryModel
import org.springframework.stereotype.Service

data class GetFoalRegistrationApplicationQuery(val applicationId: UUID)

@QueryModel
data class FoalRegistrationApplicationView(
    val id: RegistrationApplicationId,
    val form: FoalRegistrationForm,
    val breedingResultId: BreedingResultId,
    val damOwnerAtBirthId: PartyId?,
    val review: RefusalReview,
    val bloodHorseId: BloodHorseId?,
)

interface FoalRegistrationApplicationQueries {
    fun findApplication(
        worldId: WorldId,
        id: RegistrationApplicationId,
    ): FoalRegistrationApplicationView?
}

@Service
class GetFoalRegistrationApplicationUseCase(
    private val applications: FoalRegistrationApplicationQueries,
) {
    operator fun invoke(
        actor: Actor,
        query: GetFoalRegistrationApplicationQuery,
    ): Result<FoalRegistrationApplicationView, RegistrationError> =
        applications
            .findApplication(actor.worldId, RegistrationApplicationId(query.applicationId))
            .toResultOr { RegistrationError.NotFound }
}
