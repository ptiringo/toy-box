package com.example.api.controller.party

import com.example.api.application.studbook.party.PartyView
import com.example.api.domain.studbook.model.party.Party
import com.example.api.domain.studbook.model.party.PartyKind
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

@Schema(description = "届出上の個人・法人。同名の当事者は ID で区別する。")
data class PartyResponse(val id: UUID, val kind: PartyKindDto, val name: String)

enum class PartyKindDto {
    INDIVIDUAL,
    ORGANIZATION,
}

fun PartyKindDto.toDomain(): PartyKind =
    when (this) {
        PartyKindDto.INDIVIDUAL -> PartyKind.INDIVIDUAL
        PartyKindDto.ORGANIZATION -> PartyKind.ORGANIZATION
    }

fun PartyKind.toApi(): PartyKindDto =
    when (this) {
        PartyKind.INDIVIDUAL -> PartyKindDto.INDIVIDUAL
        PartyKind.ORGANIZATION -> PartyKindDto.ORGANIZATION
    }

fun Party.toResponse() = PartyResponse(id.value, kind.toApi(), name.value)

fun PartyView.toResponse() = PartyResponse(id, kind.toApi(), name)
