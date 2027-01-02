package com.example.api.controller.ownership

import com.example.api.application.studbook.ownership.HorseOwnershipHistoryView
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistory
import com.example.api.domain.studbook.model.ownership.OwnershipRecord
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate
import java.util.UUID

@Schema(description = "登録馬の所有履歴。確認済みの記録を所有開始日の昇順で返す。")
data class HorseOwnershipHistoryResponse(
    val bloodHorseId: UUID,
    val records: List<OwnershipRecordResponse>,
)

@Schema(description = "確認済みの所有記録。所有開始日と、その所有関係を届け出た日を区別する。")
data class OwnershipRecordResponse(
    val ownerId: UUID,
    val effectiveOn: LocalDate,
    val reportedOn: LocalDate,
)

private fun OwnershipRecord.toResponse() =
    OwnershipRecordResponse(ownerId.value, effectiveOn, reportedOn)

fun HorseOwnershipHistory.toResponse() =
    HorseOwnershipHistoryResponse(id.value, records.map { it.toResponse() })

fun HorseOwnershipHistoryView.toResponse() =
    HorseOwnershipHistoryResponse(horseId, records.map { it.toResponse() })
