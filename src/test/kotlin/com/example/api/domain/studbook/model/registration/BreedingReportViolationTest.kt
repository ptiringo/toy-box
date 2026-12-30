package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingFixture
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.breeding.TwinFoal
import com.example.api.domain.studbook.model.ownership.ownedBy
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.getError
import com.github.michaelbull.result.unwrap
import java.time.LocalDate
import org.junit.jupiter.api.Test

class BreedingReportViolationTest {
    private val owner = PartyId(generateId())
    private val broodmare = BreedingFixture.breedingRegistration()
    private val history = broodmare.ownedBy(owner)
    private val deadline = LocalDate.of(2025, 5, 31)
    private val june = LocalDate.of(2025, 6, 10)
    private val reason = ReviewReason.create("期限までに確定していた成績を未報告").unwrap()

    private fun missedDeadline(result: BreedingResult, on: LocalDate = june) =
        BreedingReportViolation.recognize(
            result,
            broodmare,
            history,
            BreedingReportBreach.MISSED_DEADLINE,
            on,
            reason,
        )

    @Test
    fun `期限当日まで未提出でも違反を認定できない`() {
        val result = BreedingFixture.uncoveredBreedingResult(broodmare)
        assert(
            missedDeadline(result, deadline).getError() ==
                RecognizeViolationError.DeadlineNotPassed,
        )
    }

    @Test
    fun `期限当日に提出済みなら後日も違反を認定できない`() {
        val result =
            BreedingFixture.uncoveredBreedingResult(broodmare).submitReport(deadline).unwrap()
        assert(missedDeadline(result).getError() == RecognizeViolationError.SubmittedOnTime)
    }

    @Test
    fun `期限を過ぎても成績が未確定なら違反を認定できない`() {
        val result = BreedingFixture.breedingResult(broodmare)
        assert(missedDeadline(result).getError() == RecognizeViolationError.OutcomeNotConfirmed)
    }

    @Test
    fun `6月分娩の翌日に提出した報告を5月末の期限違反にできない`() {
        val result =
            BreedingFixture.breedingResult(broodmare)
                .recordFoaling(FoalingOutcome.LiveFoal(june))
                .unwrap()
                .submitReport(june.plusDays(1))
                .unwrap()

        assert(result.reportSubmittedLate == true)
        assert(
            missedDeadline(result, june.plusDays(2)).getError() ==
                RecognizeViolationError.OutcomePendingAtDeadline,
        )
    }

    @Test
    fun `双子の片方が6月生まれなら両方の分娩を待ち5月末の期限違反にしない`() {
        val result =
            BreedingFixture.breedingResult(broodmare)
                .recordFoaling(FoalingOutcome.LiveFoal(deadline, TwinFoal(deadline.plusDays(1))))
                .unwrap()

        assert(
            missedDeadline(result).getError() == RecognizeViolationError.OutcomePendingAtDeadline,
        )
    }

    @Test
    fun `6月分娩後の遅滞は理由を付して別途認定できる`() {
        val result =
            BreedingFixture.breedingResult(broodmare)
                .recordFoaling(FoalingOutcome.LiveFoal(june))
                .unwrap()
        val delay = ReviewReason.create("分娩後も督促に応じず未提出").unwrap()
        val recognizedOn = LocalDate.of(2025, 8, 1)
        val violation =
            BreedingReportViolation.recognize(
                    result,
                    broodmare,
                    history,
                    BreedingReportBreach.DELAY_AFTER_CONFIRMATION,
                    recognizedOn,
                    delay,
                )
                .unwrap()

        assert(violation.breedingResultId == result.id)
        assert(violation.liablePartyId == owner)
        assert(violation.recognizedOn == recognizedOn)
        assert(violation.reason == delay)
        assert(violation.breach == BreedingReportBreach.DELAY_AFTER_CONFIRMATION)
    }

    @Test
    fun `認定や裁量判断の理由を空白にできない`() {
        assert(ReviewReason.create("  ").getError() == BlankReviewReason)
    }
}
