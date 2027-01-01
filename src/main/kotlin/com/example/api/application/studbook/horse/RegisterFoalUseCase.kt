package com.example.api.application.studbook.horse

import com.example.api.application.studbook.registration.RegistrationError
import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.studbook.model.breeding.BreedingRegistrationRepository
import com.example.api.domain.studbook.model.breeding.BreedingResult
import com.example.api.domain.studbook.model.breeding.BreedingResultRepository
import com.example.api.domain.studbook.model.breeding.Covering
import com.example.api.domain.studbook.model.horse.bloodhorse.BlankPedigreeRegistrationNumber
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorse
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseRepository
import com.example.api.domain.studbook.model.horse.bloodhorse.PedigreeRegistrationNumber
import com.example.api.domain.studbook.model.inspection.DnaParentageResult
import com.example.api.domain.studbook.model.inspection.HorseInspection
import com.example.api.domain.studbook.model.inspection.HorseInspectionRepository
import com.example.api.domain.studbook.model.inspection.InvalidMicrochipNumber
import com.example.api.domain.studbook.model.inspection.MicrochipNumber
import com.example.api.domain.studbook.model.inspection.ParentageDetermination
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplicationRepository
import com.example.api.domain.studbook.service.horse.RegisterFoalError
import com.example.api.domain.studbook.service.horse.ensurePedigreeRegistrationNumberAvailable
import com.example.api.domain.studbook.service.horse.registerFoal
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.binding
import com.github.michaelbull.result.getOrElse
import com.github.michaelbull.result.mapError
import com.github.michaelbull.result.toResultOr
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** 判断済みの申込書に、通常審査の結果と血統登録番号を加える。 */
data class RegisterFoalCommand(
    override val registrationApplicationId: UUID,
    override val microchipNumber: String,
    override val dnaParentage: DnaParentageResult,
    override val registrationNumber: String,
) : FoalRegistrationCommand

/** 生産産駒登録時に発生しうる業務ルール違反。 */
sealed interface RegisterFoalUseCaseError {
    /** 血統登録番号がブランク。 */
    data object InvalidRegistrationNumber : RegisterFoalUseCaseError

    /** 血統登録番号が既にこの世界の他の軽種馬に採番済み。 */
    data class RegistrationNumberAlreadyTaken(val registrationNumber: String) :
        RegisterFoalUseCaseError

    /** マイクロチップ番号が 15 桁の数字でない。 */
    data object InvalidMicrochipNumber : RegisterFoalUseCaseError

    data class Application(val cause: RegistrationError) : RegisterFoalUseCaseError

    /** 登録対象として指定された繁殖成績が存在しない。 */
    data class BreedingResultNotFound(val breedingResultId: UUID) : RegisterFoalUseCaseError

    /** 繁殖成績が紐づく繁殖登録が存在しない（母＝繁殖牝馬を解決できない）。 */
    data class BreedingRegistrationNotFound(val breedingRegistrationId: UUID) :
        RegisterFoalUseCaseError

    /** 父（種付の種牡馬）として参照される軽種馬が存在しない。 */
    data class SireNotFound(val sireId: UUID) : RegisterFoalUseCaseError

    /** 母（繁殖登録の繁殖牝馬）として参照される軽種馬が存在しない。 */
    data class DamNotFound(val damId: UUID) : RegisterFoalUseCaseError

    /**
     * ドメインサービス registerFoal の前提条件違反を application 層エラーに wrap したもの。
     *
     * 個別バリアント（分娩結果が生産でない・父が雄でない・品種不整合など）は [RegisterFoalError] を参照する。
     */
    data class PreconditionViolated(val cause: RegisterFoalError) : RegisterFoalUseCaseError
}

/**
 * 生産産駒登録ユースケース。
 *
 * 境界の生入力を VO に変換し（不正なら検証エラー）、繁殖成績・繁殖登録・父（種付の種牡馬）・母（繁殖牝馬）を 各ポートで引き当て、ドメインサービス registerFoal
 * で前提条件（分娩結果が生産であること、および委譲先 [BloodHorse.create] の父=雄・母=雌・DNA 親子整合・品種整合・毛色整合）を検証してから、誕生した
 * [BloodHorse] を永続化する。 Controller 層は本クラスのみに依存し、ポートやドメインサービスは知らない。
 *
 * 血統登録番号の一意性は、原簿を共有する以上どの登録経路でも等しく成り立つ必要があるため、他の登録経路と同じ ドメインサービス
 * [ensurePedigreeRegistrationNumberAvailable] で引き当てる（ADR-0022）。
 *
 * @return 登録された [RegisteredBloodHorse]、または業務ルール違反を表す [RegisterFoalUseCaseError]
 */
@Service
class RegisterFoalUseCase(
    private val breedingResultRepository: BreedingResultRepository,
    private val breedingRegistrationRepository: BreedingRegistrationRepository,
    private val bloodHorseRepository: BloodHorseRepository,
    private val applications: FoalRegistrationApplicationRepository,
    private val horseInspectionRepository: HorseInspectionRepository,
) {
    @Transactional
    operator fun invoke(
        actor: Actor,
        command: Command<RegisterFoalCommand>,
    ): Result<RegisteredBloodHorse, RegisterFoalUseCaseError> = binding {
        val input = command.payload

        val registrationNumber =
            PedigreeRegistrationNumber.create(input.registrationNumber)
                .mapError { _: BlankPedigreeRegistrationNumber ->
                    RegisterFoalUseCaseError.InvalidRegistrationNumber
                }
                .bind()
        val prepared =
            applications
                .prepare(actor.worldId, input, bloodHorseRepository, horseInspectionRepository)
                .mapError { RegisterFoalUseCaseError.Application(it) }
                .bind()
        prepared.previous?.let {
            return@binding it
        }
        register(actor, input, registrationNumber, prepared).bind()
    }

    private fun register(
        actor: Actor,
        input: RegisterFoalCommand,
        registrationNumber: PedigreeRegistrationNumber,
        prepared: PreparedRegistration,
    ): Result<RegisteredBloodHorse, RegisterFoalUseCaseError> = binding {
        val application = prepared.application
        ensurePedigreeRegistrationNumberAvailable(
                actor.worldId,
                registrationNumber,
                bloodHorseRepository,
            )
            .mapError { RegisterFoalUseCaseError.RegistrationNumberAlreadyTaken(it.number.value) }
            .bind()
        // 審査をメモリ内で組み立てる。前提条件検証（registerFoal）を通った後にのみ永続化し、
        // 業務ルール違反での却下時に孤児レコードが残るのを防ぐ。
        val inspection = buildInspection(input).bind()

        val breedingResult =
            breedingResultRepository
                .findById(actor.worldId, application.breedingResultId)
                .toResultOr {
                    RegisterFoalUseCaseError.BreedingResultNotFound(
                        application.breedingResultId.value,
                    )
                }
                .bind()

        val breedingRegistration =
            breedingRegistrationRepository
                .findById(actor.worldId, breedingResult.breedingRegistrationId)
                .toResultOr {
                    RegisterFoalUseCaseError.BreedingRegistrationNotFound(
                        breedingResult.breedingRegistrationId.value,
                    )
                }
                .bind()

        val sire = resolveSire(actor, breedingResult).bind()

        val damId = breedingRegistration.registeredHorseId
        val dam =
            bloodHorseRepository
                .findById(actor.worldId, damId)
                .toResultOr { RegisterFoalUseCaseError.DamNotFound(damId.value) }
                .bind()

        // 登録頭数の上限（双子なら 2 頭・そうでなければ 1 頭）を数えるため、登録済みの枠を読む（#625）
        val taken = bloodHorseRepository.findBredFromPositions(actor.worldId, breedingResult.id)
        val bloodHorse =
            registerFoal(
                    breedingResult,
                    sire,
                    dam,
                    prepared.identity,
                    inspection,
                    registrationNumber,
                    taken,
                    application.form.foal.dateOfBirth.value,
                )
                .mapError { RegisterFoalUseCaseError.PreconditionViolated(it) }
                .bind()

        // 審査と軽種馬の 2 集約書き込みは invoke の @Transactional 境界内で原子的に行う（#483）。
        horseInspectionRepository.save(actor.worldId, inspection)
        val saved =
            bloodHorseRepository.save(actor.worldId, bloodHorse).getOrElse {
                error("新規の軽種馬の保存で楽観ロック競合はありえない: id=${bloodHorse.id.value}")
            }
        applications.complete(actor.worldId, application.id, saved.id)
        RegisteredBloodHorse(saved, inspection)
    }

    /** 審査を組み立てる（マイクロチップ番号を VO 検証）。形式不正は 400 系の入力エラーにマップする。 */
    private fun buildInspection(
        input: RegisterFoalCommand,
    ): Result<HorseInspection, RegisterFoalUseCaseError> = binding {
        val microchipNumber =
            MicrochipNumber.create(input.microchipNumber)
                .mapError { _: InvalidMicrochipNumber ->
                    RegisterFoalUseCaseError.InvalidMicrochipNumber
                }
                .bind()
        HorseInspection.create(
            microchipNumber = microchipNumber,
            parentage = ParentageDetermination.ByDna(input.dnaParentage),
        )
    }

    /**
     * 繁殖成績から父（種付の種牡馬）を解決する。
     *
     * 種付せず（covering が無い）の年次成績からは産駒が生じず父も定まらないため、父の解決前に、ドメインサービスと
     * 同じ「生産でない」前提条件違反（[RegisterFoalError.NotLiveFoal]）へ寄せて短絡する。種付がある場合のみ種牡馬を [BloodHorseRepository]
     * で引き当てる。海外種付の父は外国種牡馬で引き当てる軽種馬が無いため、引き当て前に [RegisterFoalError.NotDomesticCovering]
     * で短絡する（持込馬は別経路。#624）。
     */
    private fun resolveSire(
        actor: Actor,
        breedingResult: BreedingResult,
    ): Result<BloodHorse, RegisterFoalUseCaseError> = binding {
        val covering =
            breedingResult.covering
                .toResultOr {
                    RegisterFoalUseCaseError.PreconditionViolated(
                        RegisterFoalError.NotLiveFoal(breedingResult.outcome),
                    )
                }
                .bind()
        val sireId =
            when (covering) {
                is Covering.Domestic -> covering.stallionId
                is Covering.Overseas ->
                    Err(
                            RegisterFoalUseCaseError.PreconditionViolated(
                                RegisterFoalError.NotDomesticCovering,
                            ),
                        )
                        .bind()
            }
        bloodHorseRepository
            .findById(actor.worldId, sireId)
            .toResultOr { RegisterFoalUseCaseError.SireNotFound(sireId.value) }
            .bind()
    }
}
