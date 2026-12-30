package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.Entity
import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.horse.bloodhorse.FoalIdentity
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
    val applicantId: PartyId,
    val appliedOn: LocalDate,
    val breedingResultId: BreedingResultId,
    val foal: FoalIdentity,
    val review: RefusalReview,
) : Entity<RegistrationApplicationId>() {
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
        FoalRegistrationApplication(id, applicantId, appliedOn, breedingResultId, foal, result)

    companion object {
        fun applyForRegistration(
            applicantId: PartyId,
            appliedOn: LocalDate,
            breedingResultId: BreedingResultId,
            foal: FoalIdentity,
        ): FoalRegistrationApplication =
            FoalRegistrationApplication(
                RegistrationApplicationId(generateId()),
                applicantId,
                appliedOn,
                breedingResultId,
                foal,
                RefusalReview.Pending,
            )
    }
}
