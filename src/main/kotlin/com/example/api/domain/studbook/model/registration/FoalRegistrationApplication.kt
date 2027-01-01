package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.Entity
import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingRegistration
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.horse.bloodhorse.StudBookEntry
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Ok
import com.github.michaelbull.result.Result
import java.time.LocalDate
import java.util.UUID
import org.jmolecules.ddd.annotation.AggregateRoot
import org.jmolecules.ddd.annotation.Identity
import org.jmolecules.ddd.annotation.ValueObject

@ValueObject @JvmInline value class RegistrationApplicationId(val value: UUID)

/** 様式第4号の申込内容。代理申込みでは様式第15号で委任を確認した代理人を別に記録する。 */
@ValueObject
data class FoalRegistrationForm(
    val ownerId: PartyId,
    val appliedOn: LocalDate,
    val foal: StudBookEntry,
    val agentId: PartyId? = null,
)

sealed interface ApplyForRegistrationError {
    data object BroodmareMismatch : ApplyForRegistrationError

    data object NoMatchingFoal : ApplyForRegistrationError

    data object BeforeBirth : ApplyForRegistrationError
}

/** 登録規程第29条第2項に該当する申込みについての裁量判断。 */
sealed interface RefusalDecision {
    val reason: ReviewReason

    data class Refuse(override val reason: ReviewReason) : RefusalDecision

    data class DeclineToRefuse(override val reason: ReviewReason) : RefusalDecision
}

/** 第25条の違反認定と照合した結果。非該当・不拒否でも通常の登録要件の審査は残る。 */
sealed interface RefusalReview {
    data object Pending : RefusalReview

    data class NotApplicable(val reviewedOn: LocalDate) : RefusalReview

    data class Decided(
        val reviewedOn: LocalDate,
        val violation: BreedingReportViolation,
        val decision: RefusalDecision,
    ) : RefusalReview
}

sealed interface ReviewApplicationError {
    data object AlreadyReviewed : ReviewApplicationError

    data object BeforeApplication : ReviewApplicationError

    data object NoApplicableViolation : ReviewApplicationError

    data object DecisionRequired : ReviewApplicationError
}

/**
 * 国内種付・持込馬の産駒の血統登録申込み。申込時の所有者を [applicantId] に記録する。
 * 繁殖成績と申告された産駒の情報は今回の申込内容であり、再申込み時の個体の同定には使わない（#1177）。
 */
@AggregateRoot
class FoalRegistrationApplication
private constructor(
    @field:Identity override val id: RegistrationApplicationId,
    val form: FoalRegistrationForm,
    val breedingResultId: BreedingResultId,
    val damOwnerAtBirthId: PartyId?,
    val review: RefusalReview,
    val bloodHorseId: BloodHorseId? = null,
) : Entity<RegistrationApplicationId>() {
    val allowsRegistration: Boolean
        get() =
            when (val result = review) {
                RefusalReview.Pending -> false
                is RefusalReview.NotApplicable -> true
                is RefusalReview.Decided -> result.decision is RefusalDecision.DeclineToRefuse
            }

    val applicantId: PartyId
        get() = form.ownerId

    val appliedOn: LocalDate
        get() = form.appliedOn

    /**
     * 今回照合する認定がなければ [violation] は null。対象馬にかかわらず申込者本人の認定を照合する。 該当する場合だけ [decision]
     * が必要で、拒否も判断が成立した結果として返す。
     */
    fun reviewRefusal(
        reviewedOn: LocalDate,
        violation: BreedingReportViolation?,
        decision: RefusalDecision? = null,
    ): Result<FoalRegistrationApplication, ReviewApplicationError> {
        val applicable = violation?.takeIf {
            it.liablePartyId == applicantId && it.recognizedOn <= reviewedOn
        }
        return when {
            review != RefusalReview.Pending -> Err(ReviewApplicationError.AlreadyReviewed)
            reviewedOn < appliedOn -> Err(ReviewApplicationError.BeforeApplication)
            applicable == null && decision != null ->
                Err(ReviewApplicationError.NoApplicableViolation)
            applicable == null -> Ok(withReview(RefusalReview.NotApplicable(reviewedOn)))
            decision == null -> Err(ReviewApplicationError.DecisionRequired)
            else -> Ok(withReview(RefusalReview.Decided(reviewedOn, applicable, decision)))
        }
    }

    private fun withReview(result: RefusalReview) =
        FoalRegistrationApplication(id, form, breedingResultId, damOwnerAtBirthId, result)

    companion object {
        /** 申込み時点の届出内容と、確定済みの判断をそのまま復元する。 */
        fun reconstitute(
            id: RegistrationApplicationId,
            form: FoalRegistrationForm,
            breedingResultId: BreedingResultId,
            damOwnerAtBirthId: PartyId?,
            review: RefusalReview,
            bloodHorseId: BloodHorseId?,
        ) =
            FoalRegistrationApplication(
                id,
                form,
                breedingResultId,
                damOwnerAtBirthId,
                review,
                bloodHorseId,
            )

        /** 申告された生年月日を分娩結果と照合する。出生時の母馬所有者が不明でも申込者は特定できる。 */
        fun applyForRegistration(
            form: FoalRegistrationForm,
            result: BreedingResult,
            broodmare: BreedingRegistration,
            history: HorseOwnershipHistory,
        ): Result<FoalRegistrationApplication, ApplyForRegistrationError> {
            val birth = form.foal.dateOfBirth.value
            val outcome = result.outcome as? FoalingOutcome.LiveFoal
            return when {
                !broodmare.matchesBroodmare(result, history) ->
                    Err(ApplyForRegistrationError.BroodmareMismatch)
                outcome == null ||
                    (birth != outcome.foalingDate && birth != outcome.twin?.foalingDate) ->
                    Err(ApplyForRegistrationError.NoMatchingFoal)
                form.appliedOn < birth -> Err(ApplyForRegistrationError.BeforeBirth)
                else ->
                    Ok(
                        FoalRegistrationApplication(
                            RegistrationApplicationId(generateId()),
                            form,
                            result.id,
                            history.reportedBy(form.appliedOn).ownerOn(birth),
                            RefusalReview.Pending,
                        ),
                    )
            }
        }
    }
}
