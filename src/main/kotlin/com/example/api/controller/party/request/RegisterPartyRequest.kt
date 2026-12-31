package com.example.api.controller.party.request

import com.example.api.application.studbook.party.RegisterPartyCommand
import com.example.api.controller.party.PartyKindDto
import com.example.api.controller.party.toDomain
import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "当事者の区分（個人・法人）と届出上の氏名・名称")
data class RegisterPartyRequest(val kind: PartyKindDto, val name: String)

fun RegisterPartyRequest.toCommand() = RegisterPartyCommand(kind.toDomain(), name)
