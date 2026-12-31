package com.example.api.domain.studbook.model.ownership

import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.getError
import com.github.michaelbull.result.unwrap
import java.time.LocalDate
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class HorseOwnershipHistoryTest {
    private val horseId = BloodHorseId(generateId())
    private val firstOwner = PartyId(generateId())
    private val buyer = PartyId(generateId())
    private val start = LocalDate.of(2025, 4, 1)
    private val transfer = LocalDate.of(2025, 5, 31)
    private val empty = HorseOwnershipHistory.empty(horseId)
    private val initial = OwnershipRecord.create(firstOwner, start, start).unwrap()
    private val history = empty.record(initial).unwrap()

    @Test
    fun `復元時は開始日の重複や順序の崩れを見逃さない`() {
        val sale = OwnershipRecord.create(buyer, transfer, transfer).unwrap()
        assertThrows<IllegalArgumentException> {
            HorseOwnershipHistory.reconstitute(horseId, listOf(initial, initial))
        }
        assertThrows<IllegalArgumentException> {
            HorseOwnershipHistory.reconstitute(horseId, listOf(sale, initial))
        }
    }

    @Test
    fun `最初の記録より前の所有者は推定しない`() {
        assert(empty.ownerOn(start) == null)
        assert(history.ownerOn(start.minusDays(1)) == null)
        assert(history.ownerOn(start) == firstOwner)
    }

    @Test
    fun `6月に届け出た5月末の譲渡は異動当日から新所有者となる`() {
        val reportedOn = transfer.plusDays(10)
        val sale = OwnershipRecord.create(buyer, transfer, reportedOn).unwrap()
        val updated = history.record(sale).unwrap()

        assert(updated.id == horseId)
        assert(updated.ownerOn(transfer.minusDays(1)) == firstOwner)
        assert(updated.ownerOn(transfer) == buyer)
        assert(updated.ownerOn(reportedOn) == buyer)
        assert(updated.records.last().reportedOn == reportedOn)
        assert(history.ownerOn(transfer) == firstOwner)
        assert(history.records == listOf(initial))
    }

    @Test
    fun `遅れて判明した譲渡はその後の買い戻しを上書きしない`() {
        val repurchasedOn = transfer.plusDays(5)
        val repurchase = OwnershipRecord.create(firstOwner, repurchasedOn, repurchasedOn).unwrap()
        val sale = OwnershipRecord.create(buyer, transfer, repurchasedOn.plusDays(1)).unwrap()
        val updated = history.record(repurchase).unwrap().record(sale).unwrap()

        assert(updated.records == listOf(initial, sale, repurchase))
        assert(updated.ownerOn(transfer.minusDays(1)) == firstOwner)
        assert(updated.ownerOn(transfer) == buyer)
        assert(updated.ownerOn(repurchasedOn.minusDays(1)) == buyer)
        assert(updated.ownerOn(repurchasedOn) == firstOwner)
    }

    @Test
    fun `同一の記録を再度反映しても履歴が増えない`() {
        val repeated = history.record(initial).unwrap()
        assert(repeated.records == listOf(initial))
    }

    @Test
    fun `同じ日に異なる所有者の記録があれば両方を示して照合を求める`() {
        val other = OwnershipRecord.create(buyer, start, start.plusDays(1)).unwrap()
        val error = history.record(other).getError()

        assert(error == ConflictingOwnership(initial, other))
        assert(history.ownerOn(start) == firstOwner)
    }

    @Test
    fun `所有者と開始日が同じでも届出日が異なる記録を上書きしない`() {
        val other = OwnershipRecord.create(firstOwner, start, start.plusDays(2)).unwrap()
        assert(history.record(other).getError() == ConflictingOwnership(initial, other))
    }

    @Test
    fun `所有開始日より前の届出は受け付けない`() {
        val reportedOn = start.minusDays(1)
        val error = OwnershipRecord.create(firstOwner, start, reportedOn).getError()
        assert(error == ReportBeforeOwnership(start, reportedOn))
    }
}
