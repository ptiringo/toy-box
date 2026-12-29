package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.createNonBlank
import com.example.api.domain.studbook.model.breeding.BreedingReportDeadline
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Ok
import com.github.michaelbull.result.Result
import java.time.LocalDate
import java.util.UUID
import org.jmolecules.ddd.annotation.ValueObject

/** 届出上の個人・法人。報告義務者と申込者を同じ識別子で照合する。操作アカウントとは別に扱う。 */
@ValueObject @JvmInline value class PartyId(val value: UUID)

data object BlankReviewReason

/** 違反の認定や登録拒否の裁量判断に付す理由。 */
@ValueObject
@JvmInline
value class ReviewReason private constructor(val value: String) {
    companion object {
        fun create(value: String): Result<ReviewReason, BlankReviewReason> =
            createNonBlank(value, BlankReviewReason, ::ReviewReason)
    }
}

/** 第25条本文の期限違反と、ただし書きの成績確定後の遅滞を区別する。 */
enum class BreedingReportBreach {
    MISSED_DEADLINE,
    DELAY_AFTER_CONFIRMATION,
}

sealed interface RecognizeViolationError {
    data object OutcomePendingAtDeadline : RecognizeViolationError

    data object DeadlineNotPassed : RecognizeViolationError

    data object SubmittedOnTime : RecognizeViolationError

    data object OutcomeNotConfirmed : RecognizeViolationError
}

/**
 * 登録規程第25条の種雌馬の繁殖成績報告義務について、当時の義務者に対する違反の認定。
 *
 * 5月31日を過ぎても、成績未確定であれば確定後の速やかな提出が認められる。 「速やかに」の評価は認定者に委ね、提出日のみから認定を生成しない。後日の提出でも認定は書き換えない。
 */
@ValueObject
@ConsistentCopyVisibility
data class BreedingReportViolation
private constructor(
    val breedingResultId: BreedingResultId,
    val liablePartyId: PartyId,
    val breach: BreedingReportBreach,
    val recognizedOn: LocalDate,
    val reason: ReviewReason,
) {
    companion object {
        /** ただし書きの適用も検討した上で、違反と判断した場合に限り呼び出す。 */
        fun recognize(
            result: BreedingResult,
            liablePartyId: PartyId,
            breach: BreedingReportBreach,
            recognizedOn: LocalDate,
            reason: ReviewReason,
        ): Result<BreedingReportViolation, RecognizeViolationError> {
            val deadline = BreedingReportDeadline.of(result.breedingYear)
            val outcome = result.outcome
            // 双子は両方の分娩を終えるまで年次成績が確定しない。
            val lastFoaling =
                (outcome as? FoalingOutcome.LiveFoal)?.let {
                    maxOf(it.foalingDate, it.twin?.foalingDate ?: it.foalingDate)
                }
            return when {
                !deadline.isMissedBy(recognizedOn) -> Err(RecognizeViolationError.DeadlineNotPassed)
                result.reportSubmittedLate == false -> Err(RecognizeViolationError.SubmittedOnTime)
                outcome == null || (lastFoaling != null && lastFoaling > recognizedOn) ->
                    Err(RecognizeViolationError.OutcomeNotConfirmed)
                breach == BreedingReportBreach.MISSED_DEADLINE &&
                    lastFoaling != null &&
                    deadline.isMissedBy(lastFoaling) ->
                    Err(RecognizeViolationError.OutcomePendingAtDeadline)
                else ->
                    Ok(
                        BreedingReportViolation(
                            result.id,
                            liablePartyId,
                            breach,
                            recognizedOn,
                            reason,
                        ),
                    )
            }
        }
    }
}
