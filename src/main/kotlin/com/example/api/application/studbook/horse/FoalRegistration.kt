package com.example.api.application.studbook.horse

import com.example.api.application.studbook.registration.RegistrationError
import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseRepository
import com.example.api.domain.studbook.model.horse.bloodhorse.FoalIdentity
import com.example.api.domain.studbook.model.horse.bloodhorse.Origin
import com.example.api.domain.studbook.model.inspection.DnaParentageResult
import com.example.api.domain.studbook.model.inspection.HorseInspectionRepository
import com.example.api.domain.studbook.model.inspection.ParentageDetermination
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplication
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplicationRepository
import com.example.api.domain.studbook.model.registration.RefusalReview
import com.example.api.domain.studbook.model.registration.RegistrationApplicationId
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.binding
import com.github.michaelbull.result.toResultOr
import java.util.UUID

sealed interface FoalRegistrationCommand {
    val registrationApplicationId: UUID
    val microchipNumber: String
    val dnaParentage: DnaParentageResult
    val registrationNumber: String
}

internal data class PreparedRegistration(
    val application: FoalRegistrationApplication,
    val previous: RegisteredBloodHorse?,
) {
    val identity: FoalIdentity
        get() = with(application.form.foal) { FoalIdentity(sex, coatColor, breedType, breeder) }
}

/** 両経路で同じ判断を参照し、登録完了後は同じ経路・同じ入力の再送だけを受け付ける。 */
internal fun FoalRegistrationApplicationRepository.prepare(
    worldId: WorldId,
    input: FoalRegistrationCommand,
    horses: BloodHorseRepository,
    inspections: HorseInspectionRepository,
): Result<PreparedRegistration, RegistrationError> = binding {
    val application =
        findForUpdate(worldId, RegistrationApplicationId(input.registrationApplicationId))
            .toResultOr { RegistrationError.NotFound }
            .bind()
    if (application.review == RefusalReview.Pending) Err(RegistrationError.Pending).bind()
    if (!application.allowsRegistration) Err(RegistrationError.Refused).bind()
    val id = application.bloodHorseId ?: return@binding PreparedRegistration(application, null)
    val horse = checkNotNull(horses.findById(worldId, id))
    val inspection = checkNotNull(inspections.findById(worldId, horse.inspectionId))
    val sameRoute =
        when (input) {
            is RegisterFoalCommand -> horse.origin is Origin.Domestic
            is RegisterBroughtInFoalCommand -> horse.origin is Origin.BroughtIn
        }
    val same =
        sameRoute &&
            horse.registrationNumber.value == input.registrationNumber.trim() &&
            inspection.microchipNumber.value == input.microchipNumber.trim() &&
            inspection.parentage == ParentageDetermination.ByDna(input.dnaParentage)
    if (!same) Err(RegistrationError.AlreadyRegistered).bind()
    PreparedRegistration(application, RegisteredBloodHorse(horse, inspection))
}
