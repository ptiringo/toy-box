package com.example.api.controller.registration.request

import com.example.api.application.studbook.registration.RefusalChoice
import com.example.api.application.studbook.registration.ReviewRefusalCommand
import com.example.api.controller.registration.RefusalChoiceDto
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.util.UUID

@Schema(description = "拒否の判断日と、該当する認定がある場合の判断・理由")
data class ReviewRefusalRequest(
    val reviewedOn: LocalDate,
    val decision: RefusalChoiceDto? = null,
    val reason: String? = null,
)

fun ReviewRefusalRequest.toCommand(id: UUID) =
    ReviewRefusalCommand(
        id,
        reviewedOn,
        when (decision) {
            RefusalChoiceDto.REFUSE -> RefusalChoice.REFUSE
            RefusalChoiceDto.DECLINE_TO_REFUSE -> RefusalChoice.DECLINE_TO_REFUSE
            null -> null
        },
        reason,
    )
