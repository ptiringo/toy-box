package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.createNonBlank
import com.example.api.domain.studbook.model.breeding.BreedingRegistration
import com.example.api.domain.studbook.model.breeding.BreedingReportDeadline
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Ok
import com.github.michaelbull.result.Result
import java.time.LocalDate
import org.jmolecules.ddd.annotation.ValueObject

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

    data class UnresolvedObligor(val cause: ReportingObligor.Unresolved) : RecognizeViolationError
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
        /** 保存済みの認定を復元する。後日の届出で義務者を再計算しない。 */
        fun reconstitute(
            breedingResultId: BreedingResultId,
            liablePartyId: PartyId,
            breach: BreedingReportBreach,
            recognizedOn: LocalDate,
            reason: ReviewReason,
        ) = BreedingReportViolation(breedingResultId, liablePartyId, breach, recognizedOn, reason)

        /** ただし書きの適用も検討した上で、違反と判断した場合に限り呼び出す。 */
        fun recognize(
            result: BreedingResult,
            broodmare: BreedingRegistration,
            history: HorseOwnershipHistory,
            breach: BreedingReportBreach,
            recognizedOn: LocalDate,
            reason: ReviewReason,
        ): Result<BreedingReportViolation, RecognizeViolationError> {
            val error = checkBreach(result, breach, recognizedOn)
            if (error != null) return Err(error)

            val obligor = ReportingObligor.resolve(result, broodmare, history, recognizedOn)
            return when (obligor) {
                is ReportingObligor.Unresolved ->
                    Err(RecognizeViolationError.UnresolvedObligor(obligor))
                is ReportingObligor.Identified ->
                    Ok(
                        BreedingReportViolation(
                            result.id,
                            obligor.partyId,
                            breach,
                            recognizedOn,
                            reason,
                        ),
                    )
            }
        }

        private fun checkBreach(
            result: BreedingResult,
            breach: BreedingReportBreach,
            recognizedOn: LocalDate,
        ): RecognizeViolationError? {
            val deadline = BreedingReportDeadline.of(result.breedingYear)
            val outcome = result.outcome
            // 双子は両方の分娩を終えるまで年次成績が確定しない。
            val lastFoaling =
                (outcome as? FoalingOutcome.LiveFoal)?.let {
                    maxOf(it.foalingDate, it.twin?.foalingDate ?: it.foalingDate)
                }
            return when {
                !deadline.isMissedBy(recognizedOn) -> RecognizeViolationError.DeadlineNotPassed
                result.reportSubmittedLate == false -> RecognizeViolationError.SubmittedOnTime
                outcome == null || (lastFoaling != null && lastFoaling > recognizedOn) ->
                    RecognizeViolationError.OutcomeNotConfirmed
                breach == BreedingReportBreach.MISSED_DEADLINE &&
                    lastFoaling != null &&
                    deadline.isMissedBy(lastFoaling) ->
                    RecognizeViolationError.OutcomePendingAtDeadline
                else -> null
            }
        }
    }
}
