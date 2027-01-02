package com.example.api.domain.studbook.model.ownership

import com.example.api.domain.shared.Entity
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Ok
import com.github.michaelbull.result.Result
import java.time.LocalDate
import org.jmolecules.ddd.annotation.AggregateRoot
import org.jmolecules.ddd.annotation.Identity
import org.jmolecules.ddd.annotation.ValueObject

data class ReportBeforeOwnership(val effectiveOn: LocalDate, val reportedOn: LocalDate)

/** 届出で確認した所有者とその開始日。最初の記録も、所有者変更の記録も同じ形式で扱う。 */
@ValueObject
@ConsistentCopyVisibility
data class OwnershipRecord
private constructor(val ownerId: PartyId, val effectiveOn: LocalDate, val reportedOn: LocalDate) {
    companion object {
        fun create(
            ownerId: PartyId,
            effectiveOn: LocalDate,
            reportedOn: LocalDate,
        ): Result<OwnershipRecord, ReportBeforeOwnership> =
            if (reportedOn < effectiveOn) Err(ReportBeforeOwnership(effectiveOn, reportedOn))
            else Ok(OwnershipRecord(ownerId, effectiveOn, reportedOn))
    }
}

/** 同一日の記録が食い違う。届出の照合や更正は履歴への反映前に行う。 */
data class ConflictingOwnership(val existing: OwnershipRecord, val incoming: OwnershipRecord)

/**
 * 登録馬ごとに一つの届出上の所有履歴（登録規程第8条の2）。馬の ID をそのまま履歴の識別子に使う。
 *
 * 一つの異動について新旧所有者から届いた書類を照合する手続は #314 で扱う。 ここには確認した所有関係だけを記録し、管理者の転入・転出では所有者を変えない。
 */
@AggregateRoot
class HorseOwnershipHistory
private constructor(
    @field:Identity override val id: BloodHorseId,
    private val entries: List<OwnershipRecord>,
) : Entity<BloodHorseId>() {
    /** 所有開始日の古い順に並べた履歴。 */
    val records: List<OwnershipRecord>
        get() = entries.toList()

    /** 現在判明している履歴で、異動当日から新所有者を返す。最初の記録より前は不明。 */
    fun ownerOn(date: LocalDate): PartyId? = entries.lastOrNull { it.effectiveOn <= date }?.ownerId

    /** 基準日までに届出のあった記録に絞る。異動日が過去でも、後日届いた記録は含めない。 */
    fun reportedBy(date: LocalDate): HorseOwnershipHistory =
        HorseOwnershipHistory(id, entries.filter { it.reportedOn <= date })

    /** 遅れて届いた記録も異動日に挿入する。日単位で順序を決められない異動は上書きしない。 */
    fun record(entry: OwnershipRecord): Result<HorseOwnershipHistory, ConflictingOwnership> {
        val existing = entries.firstOrNull { it.effectiveOn == entry.effectiveOn }
        return when {
            existing == null ->
                Ok(HorseOwnershipHistory(id, (entries + entry).sortedBy { it.effectiveOn }))
            existing == entry -> Ok(this)
            else -> Err(ConflictingOwnership(existing, entry))
        }
    }

    companion object {
        fun empty(horseId: BloodHorseId): HorseOwnershipHistory =
            HorseOwnershipHistory(horseId, emptyList())

        /** DB から所有開始日順に取得した履歴を、届出順に依存せず復元する。 */
        fun reconstitute(
            horseId: BloodHorseId,
            records: List<OwnershipRecord>,
        ): HorseOwnershipHistory {
            require(records.zipWithNext().all { (a, b) -> a.effectiveOn < b.effectiveOn })
            return HorseOwnershipHistory(horseId, records.toList())
        }
    }
}
