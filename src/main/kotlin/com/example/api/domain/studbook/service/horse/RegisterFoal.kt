package com.example.api.domain.studbook.service.horse

import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.Covering
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorse
import com.example.api.domain.studbook.model.horse.bloodhorse.DateOfBirth
import com.example.api.domain.studbook.model.horse.bloodhorse.FoalIdentity
import com.example.api.domain.studbook.model.horse.bloodhorse.FoalPosition
import com.example.api.domain.studbook.model.horse.bloodhorse.PedigreeRegistrationNumber
import com.example.api.domain.studbook.model.horse.bloodhorse.RegisterInStudBookError
import com.example.api.domain.studbook.model.inspection.HorseInspection
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.mapError
import java.time.LocalDate

/**
 * 生産産駒（生まれた仔馬）を血統登録し、軽種馬（[BloodHorse]）を誕生させる。
 *
 * 繁殖成績（[BreedingResult]）の分娩結果が生産（[FoalingOutcome.LiveFoal]＝産駒あり）である場合に、その産駒を
 * 血統登録する入口。父・母は繁殖記録から定まり、[BloodHorse.create] へ橋渡しする:
 * - 父（[sire]）= 種付（`covering.stallionId`）の種牡馬
 * - 母（[dam]）= 繁殖登録（`breedingRegistration.registeredHorseId`、ロールは繁殖牝馬）の繁殖牝馬
 * - 出生日 = 分娩結果（[FoalingOutcome.LiveFoal.foalingDate]）。申請者入力ではなく繁殖記録から確定する
 *
 * 産駒が生まれていない帰結（不受胎・流産・死産など [FoalingOutcome.LiveFoal] 以外）からは登録できず [RegisterFoalError.NotLiveFoal]
 * を返す。父=雄・母=雌・DNA 親子整合・親仔の品種整合・親仔の毛色整合といった前提条件の検証は委譲先の [BloodHorse.create] が担う。
 *
 * 父母が当システムに存在しない輸入馬・基礎輸入馬の登録経路は本サービスの対象外であり、別途設計する（#267）。
 * 海外種付（[Covering.Overseas]）の産駒＝持込馬は父が日本の繁殖登録を持たないため、本サービスでは登録せず
 * [RegisterFoalError.NotDomesticCovering] を返す（持込馬の経路は registerBroughtInFoal。#624）。
 *
 * 繁殖成績報告書の提出状況だけで産駒の登録を拒否しない（ADR-0100）。
 *
 * @param breedingResult 産駒が生じた繁殖成績（分娩結果が報告済みであること）
 * @param sire 父（雄）の軽種馬。`breedingResult.covering.stallionId` に対応する個体を上位で解決して渡す
 * @param dam 母（雌）の軽種馬。繁殖登録の `registeredHorseId` に対応する個体を上位で解決して渡す
 * @param foalIdentity 申請者が持ち込む仔馬自身の個体識別情報（生年月日を除く）
 * @param inspection 確定済みの個体識別・親子判定審査
 * @param registrationNumber 交付される血統登録番号
 * @param dateOfBirth 申込書の生年月日。日をまたぐ双子の登録順は任意。
 * @param takenPositions この繁殖成績から登録済みの産駒が占めている枠（上位で永続化ポートから読んで渡す。#625）
 * @return 生成された [BloodHorse]、または前提条件違反を表す [RegisterFoalError]
 */
fun registerFoal(
    breedingResult: BreedingResult,
    sire: BloodHorse,
    dam: BloodHorse,
    foalIdentity: FoalIdentity,
    inspection: HorseInspection,
    registrationNumber: PedigreeRegistrationNumber,
    takenPositions: Set<FoalPosition>,
    dateOfBirth: LocalDate? = null,
): Result<BloodHorse, RegisterFoalError> {
    val outcome = breedingResult.outcome
    return when {
        breedingResult.covering is Covering.Overseas -> Err(RegisterFoalError.NotDomesticCovering)
        outcome !is FoalingOutcome.LiveFoal -> Err(RegisterFoalError.NotLiveFoal(outcome))
        else -> {
            val slot = allocateFoalSlot(breedingResult.id, outcome, takenPositions, dateOfBirth)
            if (slot == null) {
                Err(RegisterFoalError.FoalLimitReached(outcome.foalLimit))
            } else {
                val dateOfBirth = DateOfBirth(outcome.foalingDateOf(slot.position))
                val entry = foalIdentity.toStudBookEntry(dateOfBirth)
                BloodHorse.create(sire, dam, entry, inspection, registrationNumber, slot).mapError {
                    RegisterFoalError.RegistrationFailed(it)
                }
            }
        }
    }
}

/**
 * 生産産駒の血統登録の前提条件違反。
 *
 * 失敗のしかたが複数あるため sealed interface とし、`when` の網羅性で漏れを防ぐ。
 */
sealed interface RegisterFoalError {
    /**
     * 繁殖成績の種付が海外種付（[Covering.Overseas]）であり、国内の産駒登録の経路では扱えない。
     *
     * 父が日本の繁殖登録を持たない外国種牡馬のため、父を軽種馬として引き当てられない。持込馬の経路で登録する。
     */
    data object NotDomesticCovering : RegisterFoalError

    /**
     * 繁殖成績の分娩結果が生産（[FoalingOutcome.LiveFoal]）でない、または未報告（null）であり、登録できる産駒が存在しない。
     *
     * @property current 報告されている分娩結果。未報告なら null
     */
    data class NotLiveFoal(val current: FoalingOutcome?) : RegisterFoalError

    /**
     * その繁殖成績から登録できる産駒の上限（双子なら 2 頭・そうでなければ 1 頭）に達している（#625 / ADR-0092）。
     *
     * @property limit その繁殖成績の上限
     */
    data class FoalLimitReached(val limit: Int) : RegisterFoalError

    /**
     * 委譲先の血統登録（[BloodHorse.create]）の前提条件違反を wrap したもの。
     *
     * 個別バリアント（父が雄でない・品種不整合など）は [RegisterInStudBookError] を参照する。
     */
    data class RegistrationFailed(val cause: RegisterInStudBookError) : RegisterFoalError
}
