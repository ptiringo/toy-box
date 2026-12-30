package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingFixture
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.breeding.TwinFoal
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseFixture
import com.example.api.domain.studbook.model.horse.bloodhorse.DateOfBirth
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.ownership.ownedBy
import com.example.api.domain.studbook.model.ownership.withOwner
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.getError
import com.github.michaelbull.result.unwrap
import java.time.LocalDate
import org.junit.jupiter.api.Test

class FoalRegistrationApplicationTest {
    private val owner = PartyId(generateId())
    private val appliedOn = LocalDate.of(2025, 6, 1)
    private val reviewedOn = LocalDate.of(2025, 7, 1)
    private val birth = LocalDate.of(2025, 4, 1)
    private val broodmare = BreedingFixture.breedingRegistration()
    private val history = broodmare.ownedBy(owner)
    private val form =
        FoalRegistrationForm(
            owner,
            appliedOn,
            BloodHorseFixture.foalIdentity().toStudBookEntry(DateOfBirth(birth)),
        )
    private val result =
        BreedingFixture.breedingResult(broodmare)
            .recordFoaling(FoalingOutcome.LiveFoal(birth))
            .unwrap()
    private val violation =
        BreedingReportViolation.recognize(
                result,
                broodmare,
                history,
                BreedingReportBreach.MISSED_DEADLINE,
                reviewedOn,
                ReviewReason.create("4月の分娩を期限までに報告せず").unwrap(),
            )
            .unwrap()
    private val refuse = RefusalDecision.Refuse(ReviewReason.create("督促後も未提出").unwrap())

    private fun apply(applicant: PartyId = owner, target: BreedingResult = result) =
        FoalRegistrationApplication.applyForRegistration(
                form.copy(ownerId = applicant),
                target,
                broodmare,
                history,
            )
            .unwrap()

    @Test
    fun `産駒の譲渡後に母馬の所有者が代理申込みしても譲受人を審査する`() {
        val buyer = PartyId(generateId())
        val delegated = form.copy(ownerId = buyer, agentId = owner)
        val changed = history.withOwner(PartyId(generateId()), birth.plusDays(1))
        val application =
            FoalRegistrationApplication.applyForRegistration(delegated, result, broodmare, changed)
                .unwrap()
        val reviewed = application.reviewRefusal(reviewedOn, violation).unwrap()

        assert(reviewed.applicantId == buyer)
        assert(reviewed.form.agentId == owner)
        assert(reviewed.damOwnerAtBirthId == owner)
        assert(reviewed.review == RefusalReview.NotApplicable(reviewedOn))
    }

    @Test
    fun `後日届いた異動で出生時の照会結果が変わっても申込時の記録は変わらない`() {
        val buyer = PartyId(generateId())
        val later = history.withOwner(buyer, birth, appliedOn.plusDays(1))
        val original =
            FoalRegistrationApplication.applyForRegistration(form, result, broodmare, later)
                .unwrap()
        val nextForm = form.copy(ownerId = buyer, appliedOn = appliedOn.plusDays(2))
        val next =
            FoalRegistrationApplication.applyForRegistration(nextForm, result, broodmare, later)
                .unwrap()

        assert(later.ownerOn(birth) == buyer)
        assert(original.damOwnerAtBirthId == owner)
        assert(original.applicantId == owner)
        assert(next.damOwnerAtBirthId == buyer)
        assert(next.applicantId == buyer)
    }

    @Test
    fun `双子は申込書に記載された各産駒の出生日で母馬所有者を照合する`() {
        val secondBirth = birth.plusDays(1)
        val buyer = PartyId(generateId())
        val changed = history.withOwner(buyer, secondBirth)
        val twins =
            BreedingFixture.breedingResult(broodmare)
                .recordFoaling(FoalingOutcome.LiveFoal(birth, TwinFoal(secondBirth)))
                .unwrap()
        val secondForm = form.copy(foal = form.foal.copy(dateOfBirth = DateOfBirth(secondBirth)))
        val first =
            FoalRegistrationApplication.applyForRegistration(form, twins, broodmare, changed)
                .unwrap()
        val second =
            FoalRegistrationApplication.applyForRegistration(secondForm, twins, broodmare, changed)
                .unwrap()

        assert(first.damOwnerAtBirthId == owner)
        assert(second.damOwnerAtBirthId == buyer)
        assert(second.applicantId == owner)
    }

    @Test
    fun `母馬の履歴がなくても産駒の所有者は申込書から特定する`() {
        val unknown = HorseOwnershipHistory.empty(broodmare.registeredHorseId)
        val application =
            FoalRegistrationApplication.applyForRegistration(form, result, broodmare, unknown)
                .unwrap()

        assert(application.damOwnerAtBirthId == null)
        assert(application.applicantId == owner)
    }

    @Test
    fun `別の繁殖登録の所有履歴を取り違えない`() {
        val other = BreedingFixture.breedingRegistration()
        val error =
            FoalRegistrationApplication.applyForRegistration(
                    form,
                    result,
                    other,
                    other.ownedBy(owner),
                )
                .getError()
        assert(error == ApplyForRegistrationError.BroodmareMismatch)
    }

    @Test
    fun `成績に該当する分娩日がなければ母馬所有者を特定しない`() {
        val pending = BreedingFixture.breedingResult(broodmare)
        val other = form.copy(foal = form.foal.copy(dateOfBirth = DateOfBirth(birth.plusDays(1))))
        val missing =
            FoalRegistrationApplication.applyForRegistration(form, pending, broodmare, history)
        val mismatch =
            FoalRegistrationApplication.applyForRegistration(other, result, broodmare, history)
        assert(missing.getError() == ApplyForRegistrationError.NoMatchingFoal)
        assert(mismatch.getError() == ApplyForRegistrationError.NoMatchingFoal)
    }

    @Test
    fun `出生前の日付では申込みを記録できない`() {
        val early = form.copy(appliedOn = birth.minusDays(1))
        val error =
            FoalRegistrationApplication.applyForRegistration(early, result, broodmare, history)
                .getError()
        assert(error == ApplyForRegistrationError.BeforeBirth)
    }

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
        assert(reviewed.form == form)
        assert(reviewed.damOwnerAtBirthId == owner)
        assert(reviewed.review == RefusalReview.Decided(reviewedOn, violation, refuse))
        assert(application.review == RefusalReview.Pending)
    }

    @Test
    fun `後から報告した本人の違反を根拠に今回は拒否しないと判断できる`() {
        val submitted = result.submitReport(reviewedOn.plusDays(1)).unwrap()
        val decision = RefusalDecision.DeclineToRefuse(ReviewReason.create("提出を確認").unwrap())
        val date = reviewedOn.plusDays(2)
        val application = apply(target = submitted)
        val reviewed = application.reviewRefusal(date, violation, decision).unwrap()

        assert(reviewed.review == RefusalReview.Decided(date, violation, decision))
    }

    @Test
    fun `同じ申込者なら別の馬についても拒否できるが判断は申込みごとに行う`() {
        val overseas =
            BreedingFixture.overseasBreedingResult(broodmare, coveringDate = birth.minusYears(1))
                .recordFoaling(FoalingOutcome.LiveFoal(birth))
                .unwrap()
        val other = apply(target = overseas)
        val reviewed = other.reviewRefusal(reviewedOn, violation, refuse).unwrap()
        val next = apply(target = overseas)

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
