package com.example.api.controller.horse.problem

import com.example.api.controller.problem
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail

// 血統登録の各経路で共通のエラー応答を組み立てる。どの失敗をどの応答に写すかは BloodHorseProblem.kt に集約する。
internal fun invalidRegistrationNumber(): ProblemDetail =
    problem(
        status = HttpStatus.BAD_REQUEST,
        code = "invalid-registration-number",
        title = "Invalid registration number",
        detail = "registration_number は空であってはいけません。",
    )

internal fun invalidMicrochipNumber(): ProblemDetail =
    problem(
        status = HttpStatus.BAD_REQUEST,
        code = "invalid-microchip-number",
        title = "Invalid microchip number",
        detail = "microchip_number は 15 桁の数字でなければなりません。",
    )

internal fun blankBreeder(): ProblemDetail =
    problem(
        status = HttpStatus.BAD_REQUEST,
        code = "blank-breeder",
        title = "Breeder is blank",
        detail = "breeder は空であってはいけません。",
    )

internal fun referencedBreedingResultNotFound(breedingResultId: UUID): ProblemDetail =
    problem(
            status = HttpStatus.UNPROCESSABLE_CONTENT,
            code = "referenced-breeding-result-not-found",
            title = "Referenced breeding result not found",
            detail = "産駒が生じた繁殖成績として指定された繁殖成績が存在しません。",
        )
        .apply { setProperty("breeding_result_id", breedingResultId) }

internal fun breedingRegistrationNotFound(breedingRegistrationId: UUID): ProblemDetail =
    problem(
            status = HttpStatus.UNPROCESSABLE_CONTENT,
            code = "breeding-registration-not-found",
            title = "Breeding registration not found",
            detail = "繁殖成績が紐づく繁殖登録が存在しません。",
        )
        .apply { setProperty("breeding_registration_id", breedingRegistrationId) }

internal fun broodmareNotFound(damId: UUID): ProblemDetail =
    problem(
            status = HttpStatus.UNPROCESSABLE_CONTENT,
            code = "dam-not-found",
            title = "Dam not found",
            detail = "繁殖登録の繁殖牝馬として参照される軽種馬が存在しません。",
        )
        .apply { setProperty("dam_id", damId) }

internal fun notLiveFoal(): ProblemDetail =
    problem(
        status = HttpStatus.UNPROCESSABLE_CONTENT,
        code = "foaling-outcome-not-live-foal",
        title = "Foaling outcome is not a live foal",
        detail = "繁殖成績の分娩結果が生産として報告されていないため、登録できる産駒がありません。",
    )

internal fun foalLimitReached(limit: Int): ProblemDetail =
    problem(
            status = HttpStatus.CONFLICT,
            code = "foal-limit-reached",
            title = "Foal limit reached",
            detail = "この繁殖成績から登録できる産駒の頭数（双子なら 2 頭、そうでなければ 1 頭）に達しています。",
        )
        .apply { setProperty("limit", limit) }
