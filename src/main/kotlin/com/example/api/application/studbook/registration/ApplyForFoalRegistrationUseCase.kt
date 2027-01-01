package com.example.api.application.studbook.registration

import com.example.api.application.shared.idempotency.IdempotencyStore
import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.studbook.model.horse.bloodhorse.BlankBreeder
import com.example.api.domain.studbook.model.horse.bloodhorse.BreedType
import com.example.api.domain.studbook.model.horse.bloodhorse.Breeder
import com.example.api.domain.studbook.model.horse.bloodhorse.CoatColor
import com.example.api.domain.studbook.model.horse.bloodhorse.DateOfBirth
import com.example.api.domain.studbook.model.horse.bloodhorse.Sex
import com.example.api.domain.studbook.model.horse.bloodhorse.StudBookEntry
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.domain.studbook.model.party.PartyRepository
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplication
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplicationRepository
import com.example.api.domain.studbook.model.registration.FoalRegistrationForm
import com.example.api.domain.studbook.model.registration.RegistrationApplicationId
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.binding
import com.github.michaelbull.result.mapError
import com.github.michaelbull.result.toResultOr
import java.time.LocalDate
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class ApplyForFoalRegistrationCommand(
    val breedingResultId: UUID,
    val ownerId: UUID,
    val agentId: UUID?,
    val appliedOn: LocalDate,
    val sex: Sex,
    val coatColor: CoatColor,
    val breedType: BreedType,
    val dateOfBirth: LocalDate,
    val breeder: String,
)

@Service
class ApplyForFoalRegistrationUseCase(
    private val applications: FoalRegistrationApplicationRepository,
    private val parties: PartyRepository,
    private val reports: BreedingReportContextLoader,
    private val idempotencyStore: IdempotencyStore,
) {
    @Transactional
    operator fun invoke(
        actor: Actor,
        command: Command<ApplyForFoalRegistrationCommand>,
    ): Result<FoalRegistrationApplication, RegistrationError> = binding {
        val key = command.idempotency
        if (key != null) {
            val record = idempotencyStore.claim(actor.worldId, key.key, key.requestFingerprint)
            if (record.requestFingerprint != key.requestFingerprint)
                Err(RegistrationError.KeyReused).bind()
            record.resourceId?.let {
                return@binding checkNotNull(
                    applications.findById(actor.worldId, RegistrationApplicationId(it)),
                )
            }
        }
        val application = apply(actor, command.payload).bind()
        if (key != null)
            idempotencyStore.recordResource(actor.worldId, key.key, application.id.value)
        application
    }

    private fun apply(
        actor: Actor,
        input: ApplyForFoalRegistrationCommand,
    ): Result<FoalRegistrationApplication, RegistrationError> = binding {
        val owner = PartyId(input.ownerId)
        val agent = input.agentId?.let(::PartyId)
        parties
            .findById(actor.worldId, owner)
            .toResultOr { RegistrationError.UnknownApplicant }
            .bind()
        if (agent != null)
            parties
                .findById(actor.worldId, agent)
                .toResultOr { RegistrationError.UnknownAgent }
                .bind()
        val breeder =
            Breeder.create(input.breeder)
                .mapError { _: BlankBreeder -> RegistrationError.InvalidBreeder }
                .bind()
        val foal =
            StudBookEntry(
                input.sex,
                input.coatColor,
                input.breedType,
                DateOfBirth(input.dateOfBirth),
                breeder,
            )
        val form = FoalRegistrationForm(owner, input.appliedOn, foal, agent)
        val (result, broodmare, history) =
            reports.load(actor.worldId, input.breedingResultId).bind()
        val application =
            FoalRegistrationApplication.applyForRegistration(form, result, broodmare, history)
                .mapError { RegistrationError.Application(it) }
                .bind()
        applications.insert(actor.worldId, application)
        application
    }
}
