package com.example.api.application.studbook.horse

import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.horse.bloodhorse.BreedType
import com.example.api.domain.studbook.model.horse.bloodhorse.Breeder
import com.example.api.domain.studbook.model.horse.bloodhorse.CoatColor
import com.example.api.domain.studbook.model.horse.bloodhorse.DateOfBirth
import com.example.api.domain.studbook.model.horse.bloodhorse.Sex
import com.example.api.domain.studbook.model.horse.bloodhorse.StudBookEntry
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplication
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplicationRepository
import com.example.api.domain.studbook.model.registration.FoalRegistrationForm
import com.example.api.domain.studbook.model.registration.RefusalReview
import com.example.api.domain.studbook.model.registration.RegistrationApplicationId
import com.github.michaelbull.result.unwrap
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate

/** 登録側のテストでは申込IDと繁殖成績IDに同じUUIDを使い、判断済みの申込書を返す。 */
internal fun reviewedApplications(birth: LocalDate, breed: BreedType = BreedType.THOROUGHBRED) =
    mockk<FoalRegistrationApplicationRepository>(relaxUnitFun = true) {
        every { findForUpdate(any(), any()) } answers
            {
                val id = secondArg<RegistrationApplicationId>()
                val entry =
                    StudBookEntry(
                        Sex.FEMALE,
                        CoatColor.BAY,
                        breed,
                        DateOfBirth(birth),
                        Breeder.create("ノーザンファーム").unwrap(),
                    )
                FoalRegistrationApplication.reconstitute(
                    id,
                    FoalRegistrationForm(PartyId(generateId()), birth, entry),
                    BreedingResultId(id.value),
                    null,
                    RefusalReview.NotApplicable(birth),
                    null,
                )
            }
    }
