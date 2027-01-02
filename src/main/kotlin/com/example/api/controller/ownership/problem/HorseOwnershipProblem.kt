package com.example.api.controller.ownership.problem

import com.example.api.application.studbook.horse.BloodHorseNotFound
import com.example.api.application.studbook.ownership.RecordOwnershipError
import com.example.api.controller.horse.problem.toProblemDetail
import com.example.api.controller.problem
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail

fun RecordOwnershipError.toProblemDetail(): ProblemDetail =
    when (this) {
        is RecordOwnershipError.HorseNotFound -> BloodHorseNotFound(horseId).toProblemDetail()
        is RecordOwnershipError.OwnerNotFound ->
            problem(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "owner-not-found",
                    "Owner not found",
                    "所有者として指定された当事者が存在しません。",
                )
                .apply { setProperty("ownerId", ownerId) }
        is RecordOwnershipError.InvalidDates ->
            problem(
                    HttpStatus.BAD_REQUEST,
                    "report-before-ownership",
                    "Report before ownership",
                    "届出日には所有開始日以降の日付を指定してください。",
                )
                .apply {
                    setProperty("effectiveOn", cause.effectiveOn)
                    setProperty("reportedOn", cause.reportedOn)
                }
        is RecordOwnershipError.Conflict ->
            problem(
                    HttpStatus.CONFLICT,
                    "conflicting-ownership",
                    "Conflicting ownership",
                    "同じ所有開始日に内容の異なる記録があります。届出を照合してください。",
                )
                .apply { setProperty("effectiveOn", cause.existing.effectiveOn) }
    }
