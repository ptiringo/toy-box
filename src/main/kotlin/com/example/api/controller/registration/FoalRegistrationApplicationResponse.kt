package com.example.api.controller.registration

import com.example.api.application.studbook.registration.FoalRegistrationApplicationView
import com.example.api.controller.horse.BreedTypeDto
import com.example.api.controller.horse.CoatColorDto
import com.example.api.controller.horse.SexDto
import com.example.api.controller.horse.toApi
import com.example.api.domain.studbook.model.registration.BreedingReportBreach
import com.example.api.domain.studbook.model.registration.BreedingReportViolation
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplication
import com.example.api.domain.studbook.model.registration.RefusalDecision
import com.example.api.domain.studbook.model.registration.RefusalReview
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.util.UUID

@Schema(description = "第25条の違反区分")
enum class BreedingReportBreachDto {
    MISSED_DEADLINE,
    DELAY_AFTER_CONFIRMATION,
}

@Schema(description = "拒否の判断状況（未判断、非該当、拒否、不拒否）")
enum class RefusalReviewDto {
    PENDING,
    NOT_APPLICABLE,
    REFUSE,
    DECLINE_TO_REFUSE,
}

@Schema(description = "繁殖成績報告義務の違反認定")
data class BreedingReportViolationResponse(
    val breedingResultId: UUID,
    val liablePartyId: UUID,
    val breach: BreedingReportBreachDto,
    val recognizedOn: LocalDate,
    val reason: String,
)

@Schema(description = "産駒の血統登録申込書と拒否判断。登録後は登録馬IDを含む。")
data class FoalRegistrationApplicationResponse(
    val id: UUID,
    val breedingResultId: UUID,
    val ownerId: UUID,
    val agentId: UUID?,
    val damOwnerAtBirthId: UUID?,
    val appliedOn: LocalDate,
    val sex: SexDto,
    val coatColor: CoatColorDto,
    val breedType: BreedTypeDto,
    val dateOfBirth: LocalDate,
    val breeder: String,
    val review: RefusalReviewDto,
    val reviewedOn: LocalDate?,
    val violation: BreedingReportViolationResponse?,
    val decisionReason: String?,
    val bloodHorseId: UUID?,
)

fun BreedingReportViolation.toResponse() =
    BreedingReportViolationResponse(
        breedingResultId.value,
        liablePartyId.value,
        when (breach) {
            BreedingReportBreach.MISSED_DEADLINE -> BreedingReportBreachDto.MISSED_DEADLINE
            BreedingReportBreach.DELAY_AFTER_CONFIRMATION ->
                BreedingReportBreachDto.DELAY_AFTER_CONFIRMATION
        },
        recognizedOn,
        reason.value,
    )

fun FoalRegistrationApplication.toResponse() =
    FoalRegistrationApplicationView(
            id,
            form,
            breedingResultId,
            damOwnerAtBirthId,
            review,
            bloodHorseId,
        )
        .toResponse()

fun FoalRegistrationApplicationView.toResponse(): FoalRegistrationApplicationResponse {
    val decided = review as? RefusalReview.Decided
    val state =
        when (val current = review) {
            RefusalReview.Pending -> RefusalReviewDto.PENDING
            is RefusalReview.NotApplicable -> RefusalReviewDto.NOT_APPLICABLE
            is RefusalReview.Decided ->
                when (current.decision) {
                    is RefusalDecision.Refuse -> RefusalReviewDto.REFUSE
                    is RefusalDecision.DeclineToRefuse -> RefusalReviewDto.DECLINE_TO_REFUSE
                }
        }
    return FoalRegistrationApplicationResponse(
        id.value,
        breedingResultId.value,
        form.ownerId.value,
        form.agentId?.value,
        damOwnerAtBirthId?.value,
        form.appliedOn,
        form.foal.sex.toApi(),
        form.foal.coatColor.toApi(),
        form.foal.breedType.toApi(),
        form.foal.dateOfBirth.value,
        form.foal.breeder.name,
        state,
        decided?.reviewedOn ?: (review as? RefusalReview.NotApplicable)?.reviewedOn,
        decided?.violation?.toResponse(),
        decided?.decision?.reason?.value,
        bloodHorseId?.value,
    )
}
