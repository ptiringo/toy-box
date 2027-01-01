package com.example.api.controller.registration.request

import com.example.api.application.studbook.registration.RecognizeBreedingReportViolationCommand
import com.example.api.controller.registration.BreedingReportBreachDto
import com.example.api.domain.studbook.model.registration.BreedingReportBreach
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.util.UUID

@Schema(description = "繁殖成績報告義務の違反認定。義務者は所有履歴から特定する。")
data class RecognizeBreedingReportViolationRequest(
    val breedingResultId: UUID,
    val breach: BreedingReportBreachDto,
    val recognizedOn: LocalDate,
    val reason: String,
)

fun RecognizeBreedingReportViolationRequest.toCommand() =
    RecognizeBreedingReportViolationCommand(
        breedingResultId,
        when (breach) {
            BreedingReportBreachDto.MISSED_DEADLINE -> BreedingReportBreach.MISSED_DEADLINE
            BreedingReportBreachDto.DELAY_AFTER_CONFIRMATION ->
                BreedingReportBreach.DELAY_AFTER_CONFIRMATION
        },
        recognizedOn,
        reason,
    )
