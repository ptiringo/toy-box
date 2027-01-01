package com.example.api.controller.registration.request

import com.example.api.application.studbook.registration.ApplyForFoalRegistrationCommand
import com.example.api.controller.horse.BreedTypeDto
import com.example.api.controller.horse.CoatColorDto
import com.example.api.controller.horse.SexDto
import com.example.api.controller.horse.toDomain
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.util.UUID

@Schema(description = "産駒の血統登録申込書。所有者本人が申込者。")
data class ApplyForFoalRegistrationRequest(
    val breedingResultId: UUID,
    val ownerId: UUID,
    val agentId: UUID? = null,
    val appliedOn: LocalDate,
    val sex: SexDto,
    val coatColor: CoatColorDto,
    val breedType: BreedTypeDto,
    val dateOfBirth: LocalDate,
    val breeder: String,
)

fun ApplyForFoalRegistrationRequest.toCommand() =
    ApplyForFoalRegistrationCommand(
        breedingResultId,
        ownerId,
        agentId,
        appliedOn,
        sex.toDomain(),
        coatColor.toDomain(),
        breedType.toDomain(),
        dateOfBirth,
        breeder,
    )
