package com.example.api.domain.studbook.model.registration

import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.party.PartyId
import java.time.LocalDate
import org.jmolecules.ddd.annotation.Repository

@Repository
interface FoalRegistrationApplicationRepository {
    fun insert(worldId: WorldId, application: FoalRegistrationApplication)

    fun findById(worldId: WorldId, id: RegistrationApplicationId): FoalRegistrationApplication?

    /** 判断の確定と、同じ繁殖成績に対する産駒枠の割当を直列化する。 */
    fun findForUpdate(worldId: WorldId, id: RegistrationApplicationId): FoalRegistrationApplication?

    fun saveReview(worldId: WorldId, application: FoalRegistrationApplication)

    fun complete(worldId: WorldId, id: RegistrationApplicationId, horseId: BloodHorseId)

    /** 年次成績ごとに認定を一度だけ記録し、既にあれば先の認定を返す。 */
    fun recordViolation(
        worldId: WorldId,
        violation: BreedingReportViolation,
    ): BreedingReportViolation

    /** 審査日までの申込者本人の認定を、対象馬を限定せず照合する。 */
    fun latestViolation(
        worldId: WorldId,
        applicantId: PartyId,
        reviewedOn: LocalDate,
    ): BreedingReportViolation?
}
