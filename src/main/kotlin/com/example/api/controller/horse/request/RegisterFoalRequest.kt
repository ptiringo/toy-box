package com.example.api.controller.horse.request

import com.example.api.application.studbook.horse.RegisterFoalCommand
import com.example.api.controller.horse.DnaParentageResultDto
import com.example.api.controller.horse.toDomain
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

@Schema(description = "国内種付の産駒の血統登録リクエスト")
data class RegisterFoalRequest(
    @field:Schema(description = "拒否判断を終えた血統登録申込ID") val registrationApplicationId: UUID,
    val microchipNumber: String,
    val dnaParentage: DnaParentageResultDto,
    val registrationNumber: String,
)

/** リクエストボディを国内種付の産駒の血統登録ユースケースの入力コマンドへ変換する。境界 DTO ↔ コマンドのフィールド対応はここに集約する。 */
fun RegisterFoalRequest.toCommand(): RegisterFoalCommand =
    RegisterFoalCommand(
        registrationApplicationId = registrationApplicationId,
        microchipNumber = microchipNumber,
        dnaParentage = dnaParentage.toDomain(),
        registrationNumber = registrationNumber,
    )
