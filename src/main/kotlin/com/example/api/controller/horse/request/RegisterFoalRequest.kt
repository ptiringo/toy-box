package com.example.api.controller.horse.request

import com.example.api.application.studbook.horse.RegisterFoalCommand
import com.example.api.controller.horse.BreedTypeDto
import com.example.api.controller.horse.CoatColorDto
import com.example.api.controller.horse.DnaParentageResultDto
import com.example.api.controller.horse.SexDto
import com.example.api.controller.horse.toDomain
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

/**
 * `POST /api/worlds/{worldId}/bloodHorses:registerFoal` のリクエストボディ。
 *
 * 父母と生年月日は繁殖成績から定めるため、申請者からは受け取らない。 海外種付の産駒は [RegisterBroughtInFoalRequest] で登録する。
 *
 * @property breedingResultId 産駒が生じた繁殖成績ID（国内種付で、分娩結果が生産として報告済みであること）
 * @property sex 性
 * @property coatColor 毛色
 * @property breedType 品種
 * @property breeder 生産者名
 * @property microchipNumber マイクロチップ番号
 * @property dnaParentage 申告された父母との DNA 型による親子判定結果
 * @property registrationNumber 交付される血統登録番号
 */
@Suppress("LongParameterList") // 登録申請フォーム相当の境界入力であり、項目の分割はかえって意味を損なう
@Schema(description = "国内種付の産駒の血統登録リクエスト")
data class RegisterFoalRequest(
    @field:Schema(name = "breeding_result_id") val breedingResultId: UUID,
    val sex: SexDto,
    @field:Schema(name = "coat_color") val coatColor: CoatColorDto,
    @field:Schema(name = "breed_type") val breedType: BreedTypeDto,
    val breeder: String,
    @field:Schema(name = "microchip_number") val microchipNumber: String,
    @field:Schema(name = "dna_parentage") val dnaParentage: DnaParentageResultDto,
    @field:Schema(name = "registration_number") val registrationNumber: String,
)

/** リクエストボディを国内種付の産駒の血統登録ユースケースの入力コマンドへ変換する。境界 DTO ↔ コマンドのフィールド対応はここに集約する。 */
fun RegisterFoalRequest.toCommand(): RegisterFoalCommand =
    RegisterFoalCommand(
        breedingResultId = breedingResultId,
        sex = sex.toDomain(),
        coatColor = coatColor.toDomain(),
        breedType = breedType.toDomain(),
        breeder = breeder,
        microchipNumber = microchipNumber,
        dnaParentage = dnaParentage.toDomain(),
        registrationNumber = registrationNumber,
    )
