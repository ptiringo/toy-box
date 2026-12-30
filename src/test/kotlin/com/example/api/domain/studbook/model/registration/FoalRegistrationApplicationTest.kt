package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingFixture
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseFixture
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.getError
import com.github.michaelbull.result.unwrap
import java.time.LocalDate
import org.junit.jupiter.api.Test

class FoalRegistrationApplicationTest {
    private val owner = PartyId(generateId())
    private val appliedOn = LocalDate.of(2025, 6, 1)
    private val reviewedOn = LocalDate.of(2025, 7, 1)
    private val result =
        BreedingFixture.breedingResult()
            .recordFoaling(FoalingOutcome.LiveFoal(LocalDate.of(2025, 4, 1)))
            .unwrap()
    private val violation =
        BreedingReportViolation.recognize(
                result,
                owner,
                BreedingReportBreach.MISSED_DEADLINE,
                reviewedOn,
                ReviewReason.create("4月の分娩を期限までに報告せず").unwrap(),
            )
            .unwrap()
    private val refuse = RefusalDecision.Refuse(ReviewReason.create("督促後も未提出").unwrap())

    private fun apply(applicant: PartyId = owner, resultId: BreedingResultId = result.id) =
        FoalRegistrationApplication.applyForRegistration(
            applicant,
            appliedOn,
            resultId,
            BloodHorseFixture.foalIdentity(),
        )

    @Test
    fun `報告が未提出でも違反の認定がなければ非該当になる`() {
        val application = apply()
        val reviewed = application.reviewRefusal(reviewedOn, violation = null).unwrap()

        assert(reviewed.review == RefusalReview.NotApplicable(reviewedOn))
        assert(application.review == RefusalReview.Pending)
    }

    @Test
    fun `報告義務違反者から産駒を譲り受けた申込者には事由が及ばない`() {
        val application = apply(PartyId(generateId()))
        val reviewed = application.reviewRefusal(reviewedOn, violation).unwrap()
        val error = application.reviewRefusal(reviewedOn, violation, refuse).getError()

        assert(reviewed.review == RefusalReview.NotApplicable(reviewedOn))
        assert(error == ReviewApplicationError.NoApplicableViolation)
    }

    @Test
    fun `本人の違反が認定されていても裁量判断を省略できない`() {
        val application = apply()
        val error = application.reviewRefusal(reviewedOn, violation).getError()

        assert(error == ReviewApplicationError.DecisionRequired)
        assert(application.review == RefusalReview.Pending)
    }

    @Test
    fun `本人の申込みを拒否した結果は申込内容と根拠とともに残る`() {
        val application = apply()
        val reviewed = application.reviewRefusal(reviewedOn, violation, refuse).unwrap()

        assert(reviewed.id == application.id)
        assert(reviewed.applicantId == owner)
        assert(reviewed.appliedOn == appliedOn)
        assert(reviewed.breedingResultId == result.id)
        assert(reviewed.foal == application.foal)
        assert(reviewed.review == RefusalReview.Decided(reviewedOn, violation, refuse))
        assert(application.review == RefusalReview.Pending)
    }

    @Test
    fun `後から報告した本人の違反を根拠に今回は拒否しないと判断できる`() {
        val submitted = result.submitReport(reviewedOn.plusDays(1)).unwrap()
        val decision = RefusalDecision.DeclineToRefuse(ReviewReason.create("提出を確認").unwrap())
        val date = reviewedOn.plusDays(2)
        val application = apply(resultId = submitted.id)
        val reviewed = application.reviewRefusal(date, violation, decision).unwrap()

        assert(reviewed.review == RefusalReview.Decided(date, violation, decision))
    }

    @Test
    fun `同じ申込者なら別の馬についても拒否できるが判断は申込みごとに行う`() {
        val other = apply(resultId = BreedingFixture.overseasBreedingResult().id)
        val reviewed = other.reviewRefusal(reviewedOn, violation, refuse).unwrap()
        val next = apply(resultId = other.breedingResultId)

        assert(reviewed.review == RefusalReview.Decided(reviewedOn, violation, refuse))
        assert(next.id != reviewed.id)
        assert(next.review == RefusalReview.Pending)
    }

    @Test
    fun `判断日より後の認定を根拠に拒否できない`() {
        val error = apply().reviewRefusal(appliedOn, violation, refuse).getError()
        assert(error == ReviewApplicationError.NoApplicableViolation)
    }

    @Test
    fun `申込日より前には判断できない`() {
        val error = apply().reviewRefusal(appliedOn.minusDays(1), null).getError()
        assert(error == ReviewApplicationError.BeforeApplication)
    }

    @Test
    fun `判断済みの申込みを再度判断できない`() {
        val reviewed = apply().reviewRefusal(reviewedOn, violation, refuse).unwrap()
        val error = reviewed.reviewRefusal(reviewedOn, null).getError()
        assert(error == ReviewApplicationError.AlreadyReviewed)
    }
}
