package com.example.api.controller.ownership.request

import com.example.api.application.studbook.ownership.RecordOwnershipCommand
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.util.UUID

@Schema(description = "照合済みの所有者の当事者 ID、所有開始日、届出日")
data class RecordOwnershipRequest(
    val ownerId: UUID,
    val effectiveOn: LocalDate,
    val reportedOn: LocalDate,
)

fun RecordOwnershipRequest.toCommand(horseId: UUID) =
    RecordOwnershipCommand(horseId, ownerId, effectiveOn, reportedOn)
