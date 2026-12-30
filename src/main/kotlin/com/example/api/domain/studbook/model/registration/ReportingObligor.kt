package com.example.api.domain.studbook.model.registration

import com.example.api.domain.studbook.model.breeding.BreedingRegistration
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.BreedingRole
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.party.PartyId
import java.time.LocalDate
import java.time.Month

/** 成績が参照する繁殖登録を経由して母馬を照合する。 */
internal fun BreedingRegistration.matchesBroodmare(
    result: BreedingResult,
    history: HorseOwnershipHistory,
): Boolean =
    role == BreedingRole.BROODMARE &&
        id == result.breedingRegistrationId &&
        registeredHorseId == history.id

/** 種雌馬の年次の繁殖成績報告義務者。特定できない場合は個人・法人への違反認定を保留する。 */
sealed interface ReportingObligor {
    data class Identified(val partyId: PartyId) : ReportingObligor

    sealed interface Unresolved : ReportingObligor

    data object BroodmareMismatch : Unresolved

    data object OwnershipUnknown : Unresolved

    data object OwnershipChanged : Unresolved

    companion object {
        /**
         * 第25条に異動時の義務の帰属は明記されていない。モデルでは種付日（種付なしは繁殖年の年初）から 提出日（未提出なら判断日）まで同一の所有者を確認できた場合に限り特定する。
         * 途中で譲渡して買い戻した場合も、両端だけを見て同一人と判断しない。
         */
        fun resolve(
            result: BreedingResult,
            broodmare: BreedingRegistration,
            history: HorseOwnershipHistory,
            asOf: LocalDate,
        ): ReportingObligor {
            if (!broodmare.matchesBroodmare(result, history)) return BroodmareMismatch
            val start =
                result.covering?.coveringDate
                    ?: LocalDate.of(result.breedingYear.value, Month.JANUARY, 1)
            val end = result.reportSubmittedOn?.takeIf { it <= asOf } ?: asOf
            val known = history.reportedBy(asOf)
            val owner = known.ownerOn(start)
            return when {
                owner == null || end < start -> OwnershipUnknown
                known.records.any {
                    it.effectiveOn > start && it.effectiveOn <= end && it.ownerId != owner
                } -> OwnershipChanged
                else -> Identified(owner)
            }
        }
    }
}
