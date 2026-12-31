package com.example.api.controller.party.problem

import com.example.api.application.studbook.party.PartyNotFound
import com.example.api.controller.problem
import com.example.api.domain.studbook.model.party.BlankPartyName
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail

fun BlankPartyName.toProblemDetail(): ProblemDetail =
    problem(
        HttpStatus.BAD_REQUEST,
        "blank-party-name",
        "Blank party name",
        "当事者の氏名または名称を入力してください。",
    )

fun PartyNotFound.toProblemDetail(): ProblemDetail =
    problem(
            HttpStatus.NOT_FOUND,
            "party-not-found",
            "Party not found",
            "指定された当事者が存在しません。",
        )
        .apply { setProperty("partyId", id) }
