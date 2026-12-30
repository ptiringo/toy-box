package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingFixture
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.ownership.ownedBy
import com.example.api.domain.studbook.model.ownership.withOwner
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.getError
import com.github.michaelbull.result.unwrap
import java.time.LocalDate
import org.junit.jupiter.api.Test

class ReportingObligorTest {
    private val broodmare = BreedingFixture.breedingRegistration()
    private val owner = PartyId(generateId())
    private val buyer = PartyId(generateId())
    private val history = broodmare.ownedBy(owner)
    private val birth = LocalDate.of(2025, 4, 1)
    private val deadline = LocalDate.of(2025, 5, 31)
    private val recognizedOn = deadline.plusDays(10)
    private val result =
        BreedingFixture.breedingResult(broodmare)
            .recordFoaling(FoalingOutcome.LiveFoal(birth))
            .unwrap()

    private fun resolve(
        ownership: HorseOwnershipHistory,
        target: BreedingResult = result,
    ) = ReportingObligor.resolve(target, broodmare, ownership, recognizedOn)

    private fun recognize(ownership: HorseOwnershipHistory) =
        BreedingReportViolation.recognize(
            result,
            broodmare,
            ownership,
            BreedingReportBreach.MISSED_DEADLINE,
            recognizedOn,
            ReviewReason.create("4月の分娩を期限までに報告せず").unwrap(),
        )

    @Test
    fun `種付日から同じ所有者ならその人を特定する`() {
        val covering = LocalDate.of(2024, 4, 1)
        val changed = history.withOwner(buyer, covering)
        assert(resolve(changed) == ReportingObligor.Identified(buyer))
    }

    @Test
    fun `種付せずの年は繁殖年の年初から履歴を確認する`() {
        val uncovered = BreedingFixture.uncoveredBreedingResult(broodmare)
        assert(resolve(history, uncovered) == ReportingObligor.Identified(owner))
        val partial = broodmare.ownedBy(owner, since = LocalDate.of(2024, 1, 2))
        assert(resolve(partial, uncovered) == ReportingObligor.OwnershipUnknown)
    }

    @Test
    fun `出生時の所有者だけでは報告義務者を推定しない`() {
        val partial = broodmare.ownedBy(owner, since = birth)
        assert(
            recognize(partial).getError() ==
                RecognizeViolationError.UnresolvedObligor(ReportingObligor.OwnershipUnknown),
        )
    }

    @Test
    fun `期限当日の異動が6月に届いたとき新旧どちらにも自動で違反を認定しない`() {
        val changed = history.withOwner(buyer, deadline, recognizedOn)
        assert(changed.ownerOn(deadline) == buyer)
        assert(
            recognize(changed).getError() ==
                RecognizeViolationError.UnresolvedObligor(ReportingObligor.OwnershipChanged),
        )
    }

    @Test
    fun `期間中の譲渡は買い戻しても要確認とする`() {
        val changed = history.withOwner(buyer, birth).withOwner(owner, deadline.minusDays(1))
        assert(resolve(changed) == ReportingObligor.OwnershipChanged)
    }

    @Test
    fun `6月に成績が確定する前の譲渡も要確認とする`() {
        val late =
            BreedingFixture.breedingResult(broodmare)
                .recordFoaling(FoalingOutcome.LiveFoal(deadline.plusDays(5)))
                .unwrap()
        val changed = history.withOwner(buyer, deadline.plusDays(1))
        assert(resolve(changed, late) == ReportingObligor.OwnershipChanged)
    }

    @Test
    fun `提出後の譲渡は提出済みの報告義務者を変えない`() {
        val submitted = result.submitReport(deadline).unwrap()
        val changed = history.withOwner(buyer, deadline.plusDays(1))
        assert(resolve(changed, submitted) == ReportingObligor.Identified(owner))
        assert(
            resolve(history.withOwner(buyer, deadline), submitted) ==
                ReportingObligor.OwnershipChanged,
        )
    }

    @Test
    fun `認定後に届いた記録で過去の所有者が変わっても違反者は変わらない`() {
        val later = history.withOwner(buyer, birth, recognizedOn.plusDays(1))
        val violation = recognize(later).unwrap()
        val reviewed = ReportingObligor.resolve(result, broodmare, later, recognizedOn.plusDays(1))

        assert(later.ownerOn(birth) == buyer)
        assert(reviewed == ReportingObligor.OwnershipChanged)
        assert(violation.liablePartyId == owner)
    }

    @Test
    fun `別の馬の履歴や種牡馬の登録を照合に使えない`() {
        val other = BreedingFixture.breedingRegistration()
        val stallion = BreedingFixture.stallionRegistration()
        assert(resolve(other.ownedBy(owner)) == ReportingObligor.BroodmareMismatch)
        assert(
            ReportingObligor.resolve(result, stallion, history, recognizedOn) ==
                ReportingObligor.BroodmareMismatch,
        )
    }
}
