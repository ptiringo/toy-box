package com.example.api.domain.studbook.model.ownership

import com.example.api.domain.studbook.model.breeding.BreedingRegistration
import com.example.api.domain.studbook.model.party.PartyId
import com.github.michaelbull.result.unwrap
import java.time.LocalDate

/** 登録審査で照合する馬の所有履歴を組み立てる。 */
fun BreedingRegistration.ownedBy(
    owner: PartyId,
    since: LocalDate = LocalDate.of(2024, 1, 1),
): HorseOwnershipHistory = HorseOwnershipHistory.empty(registeredHorseId).withOwner(owner, since)

fun HorseOwnershipHistory.withOwner(
    owner: PartyId,
    effectiveOn: LocalDate,
    reportedOn: LocalDate = effectiveOn,
): HorseOwnershipHistory =
    record(OwnershipRecord.create(owner, effectiveOn, reportedOn).unwrap()).unwrap()
