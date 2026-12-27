package com.example.api.domain.studbook.model.horse.bloodhorse

import com.example.api.domain.shared.Entity
import com.example.api.domain.shared.StateTransition
import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.inspection.HorseInspection
import com.example.api.domain.studbook.model.inspection.HorseInspectionId
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Ok
import com.github.michaelbull.result.Result
import java.util.UUID
import org.jmolecules.ddd.annotation.AggregateRoot
import org.jmolecules.ddd.annotation.Identity
import org.jmolecules.ddd.annotation.ValueObject

/** 軽種馬ID */
@ValueObject @JvmInline value class BloodHorseId(val value: UUID)

/**
 * 既に命名済みの軽種馬へ重ねて命名しようとした。
 *
 * 馬名登録は血統登録済みの個体に一度だけ行えるドメインイベントであり、二重命名は不変条件違反。
 *
 * @property currentName 既に付与されている馬名
 */
data class HorseAlreadyNamed(val currentName: HorseName)

/** 性 */
enum class Sex {
    /** 雄 */
    MALE,

    /** 雌 */
    FEMALE,
}

/**
 * 血統登録（[BloodHorse.create]）の前提条件違反。
 *
 * 失敗のしかたが複数あるため sealed interface とし、`when` の網羅性で漏れを防ぐ。
 */
sealed interface RegisterInStudBookError {
    /** 父として指定された馬が雄でない。 */
    data object SireNotMale : RegisterInStudBookError

    /** 母として指定された馬が雌でない。 */
    data object DamNotFemale : RegisterInStudBookError

    /** 申告された父母との DNA 型による親子判定に矛盾がある、または未検査である。 */
    data object ParentageNotConfirmed : RegisterInStudBookError

    /** 仔の品種が父母の品種と整合しない。 */
    data object BreedMismatch : RegisterInStudBookError

    /**
     * 芦毛以外の父母の間に生まれた仔を芦毛として登録しようとした（登録規程実施基準 第9条第1項(2)ア）。
     *
     * 父母のいずれかが芦毛または白毛なら該当しない（判定の詳細は [CoatColor.violatesGrayRule]）。
     */
    data object GrayFoalFromNonGrayParents : RegisterInStudBookError

    /**
     * 栗毛（栃栗毛を含む）同士の父母の間に生まれた仔を栗毛以外として登録しようとした （登録規程実施基準 第9条第1項(2)イ）。仔が白毛の場合は該当しない（判定の詳細は
     * [CoatColor.violatesChestnutRule]）。
     */
    data object NonChestnutFoalFromChestnutParents : RegisterInStudBookError
}

/**
 * 軽種馬を表す集約ルート。
 *
 * 血統登録（血統及び個体識別を明らかにする登録）の成立によって誕生する個体であり、ライフサイクル全体（繁殖登録・競走馬登録など）を通じて 同一の [BloodHorse]
 * が各ロール（繁殖牝馬・種牡馬・競走馬）を担う。
 *
 * 父・母は別個体（別集約）であり、参照は [BloodHorseId] 経由で表す。父=雄・母=雌・親子の DNA 整合・親仔の品種整合・親仔の毛色整合といった前提条件は集約をまたぐが、
 * 父・母を引数で受け取る生成ファクトリ [create] がその場で自己検証する（Jockey.create と同じく、検証を満たさなければ生成しない）。 コンストラクタは private
 * とし、生成は [create] / [createBroughtIn] / [createImported] / [createCarriedOver] のみに限る。
 *
 * 出自（内国産か輸入か移行取り込みか持込馬か）は [origin] に集約する。内国産馬は父・母の軽種馬ID（[Origin.Domestic]）を、 父母が当システムに存在しない個体
 * （輸入馬・基礎輸入馬）は原産国・揚陸日（[Origin.Imported]）を、先行原簿に血統記録済みの移行取り込みは追加の属性を持たない（[Origin.CarriedOver]）。
 * 持込馬は父である外国種牡馬の属性と母の軽種馬ID（[Origin.BroughtIn]）を持つ（ADR-0087）。 四者は相互排他であり、sealed [Origin]
 * で型として強制する（ADR-0020）。 内国産馬の生成は [create]、持込馬の生成は [createBroughtIn]、輸入馬の生成は
 * [createImported]、移行取り込みの生成は [createCarriedOver] が担い、経路を分ける。
 *
 * 状態はイミュータブルに扱う。出生時は血統登録のみで馬名を持たず（[name] は null）、後日の「馬名登録」で一度だけ命名される。 命名は [assignName] が 馬名を持つ新しい
 * [BloodHorse] を返すことで表し、同一性（[id]）は引き継ぐ。元のインスタンスは変更しない。
 *
 * @property id 軽種馬ID（生成時に自動採番し、以後の写像でも引き継ぐ）
 * @property registrationNumber 血統登録番号
 * @property sex 性
 * @property coatColor 毛色
 * @property breedType 品種
 * @property dateOfBirth 生年月日
 * @property breeder 生産者
 * @property inspectionId 個体識別・親子判定を行った審査（[HorseInspection]）の ID。識別子（マイクロチップ）は審査側が保持する
 * @property origin 出自（内国産＝父母ID／輸入＝原産国・揚陸日／移行取り込み＝属性なし）。相互排他を [Origin] で型強制する
 * @property name 馬名。未命名なら null。命名は [assignName] でのみ行う
 * @property bredFrom 生まれた繁殖成績と、その中での枠（[FoalSlot]）。繁殖成績から登録した産駒（内国産・持込馬）だけが持ち、
 *   輸入馬・移行取り込み・旧経路で直接登録した既存馬では null（ADR-0092、ADR-0099）
 */
@AggregateRoot
class BloodHorse
private constructor(
    @field:Identity override val id: BloodHorseId,
    val registrationNumber: PedigreeRegistrationNumber,
    val sex: Sex,
    val coatColor: CoatColor,
    val breedType: BreedType,
    val dateOfBirth: DateOfBirth,
    val breeder: Breeder,
    val inspectionId: HorseInspectionId,
    val origin: Origin,
    val name: HorseName?,
    val bredFrom: FoalSlot? = null,
    override val version: Long? = null,
) : Entity<BloodHorseId>() {
    init {
        require(bredFrom == null || origin is Origin.Domestic || origin is Origin.BroughtIn) {
            "繁殖成績から生まれた産駒（bredFrom あり）の出自は内国産か持込馬でなければならない。"
        }
    }

    /**
     * 馬名を登録し、命名済みの新しい [BloodHorse] と発生した [HorseNamed] イベントを同梱して返す。
     *
     * 馬名登録は血統登録済みの個体に一度だけ行える状態遷移。成功時は [name] のみ差し替えた新インスタンスを作り （[id] を含む他の属性は引き継ぐ）、その遷移で「起きたこと」を表す
     * [HorseNamed] を併せて [StateTransition] で返す。イベントの発行は application 層に委ね、集約は純粋に保つ（収集・発行方式は
     * ADR-0029）。既に命名済みの個体への再命名は不変条件違反として [HorseAlreadyNamed] を返し、写像も イベント生成も行わない（元の [BloodHorse]
     * も不変）。
     *
     * @param horseName 付与する馬名
     * @return 命名済みの新しい [BloodHorse] と [HorseNamed] を同梱した [StateTransition]、既に命名済みなら
     *   [HorseAlreadyNamed]
     */
    fun assignName(
        horseName: HorseName,
    ): Result<StateTransition<BloodHorse, HorseNamed>, HorseAlreadyNamed> {
        val current = name
        return if (current != null) {
            Err(HorseAlreadyNamed(current))
        } else {
            val named = copy(name = horseName)
            Ok(StateTransition(named, HorseNamed(named.id, horseName)))
        }
    }

    /** [id] と未指定の属性を引き継ぎ、指定された属性だけを差し替えた新しい [BloodHorse] を返す。 */
    private fun copy(name: HorseName? = this.name): BloodHorse =
        BloodHorse(
            id = id,
            registrationNumber = registrationNumber,
            sex = sex,
            coatColor = coatColor,
            breedType = breedType,
            dateOfBirth = dateOfBirth,
            breeder = breeder,
            inspectionId = inspectionId,
            origin = origin,
            name = name,
            bredFrom = bredFrom,
            version = version,
        )

    companion object {
        /**
         * 血統及び個体識別を明らかにする血統登録を行い、[BloodHorse] を生成する。
         *
         * 父・母は既に血統登録済みの [BloodHorse] であり、本ファクトリは集約をまたぐ前提条件を自己検証してから生成する。 検証する前提条件:
         * - 父が雄であること
         * - 母が雌であること
         * - 確定済み審査の親子判定が申告父母を確認していること
         * - 仔の品種が父母の品種と整合すること
         * - 仔の毛色が父母の毛色と整合すること（芦毛・栗毛の遺伝ルール）
         *
         * 検証を満たさなければ生成せず [RegisterInStudBookError] を返す。生成された [BloodHorse] は父母を ID
         * （[BloodHorseId]）経由で参照する。生成直後は未命名（[name] は null）。
         *
         * @param sire 父（雄）の軽種馬
         * @param dam 母（雌）の軽種馬
         * @param entry 仔馬自身の個体識別情報（性・毛色・品種・生年月日・生産者）
         * @param inspection 確定済みの個体識別・親子判定審査（親子判定が確認済みであること）
         * @param registrationNumber 交付される血統登録番号
         * @param bredFrom 国内種付の繁殖成績から割り当てた登録枠（ADR-0099）
         * @return 生成された [BloodHorse]、または前提条件違反を表す [RegisterInStudBookError]
         */
        fun create(
            sire: BloodHorse,
            dam: BloodHorse,
            entry: StudBookEntry,
            inspection: HorseInspection,
            registrationNumber: PedigreeRegistrationNumber,
            bredFrom: FoalSlot,
        ): Result<BloodHorse, RegisterInStudBookError> {
            val violation =
                if (sire.sex != Sex.MALE) RegisterInStudBookError.SireNotMale
                else validateWithParents(sire.breedType, sire.coatColor, dam, entry, inspection)
            return if (violation != null) {
                Err(violation)
            } else {
                Ok(
                    registered(
                        entry,
                        inspection,
                        registrationNumber,
                        Origin.Domestic(sireId = sire.id, damId = dam.id),
                        bredFrom,
                    ),
                )
            }
        }

        /**
         * 持込馬（種付が外国で行われ、輸出国出国以降に生まれた馬。登録規程 第6条第1号）の血統登録を行い、[BloodHorse] を生成する。
         *
         * 父は日本の繁殖登録を持たない外国種牡馬（[ForeignSire]）で、軽種馬としては存在しない。持込馬にも母の繁殖登録・DNA 親子判定・ 毛色の親子整合は適用される（同
         * 第6条第3号・第15条第5号・第6号）ため、[create] と同じ前提条件を父の属性に対して 検証する。父が雄であることは [ForeignSire]
         * の型が表すので検証しない。
         *
         * @param sire 父である外国種牡馬
         * @param dam 母（雌）の軽種馬
         * @param entry 仔馬自身の個体識別情報（性・毛色・品種・生年月日・生産者）
         * @param inspection 確定済みの個体識別・親子判定審査（親子判定が確認済みであること）
         * @param registrationNumber 交付される血統登録番号
         * @return 生成された [BloodHorse]（出自は [Origin.BroughtIn]）、または前提条件違反を表す [RegisterInStudBookError]
         */
        fun createBroughtIn(
            sire: ForeignSire,
            dam: BloodHorse,
            entry: StudBookEntry,
            inspection: HorseInspection,
            registrationNumber: PedigreeRegistrationNumber,
            bredFrom: FoalSlot? = null,
        ): Result<BloodHorse, RegisterInStudBookError> {
            val violation =
                validateWithParents(sire.breedType, sire.coatColor, dam, entry, inspection)
            return if (violation != null) {
                Err(violation)
            } else {
                Ok(
                    registered(
                        entry,
                        inspection,
                        registrationNumber,
                        Origin.BroughtIn(sire = sire, damId = dam.id),
                        bredFrom,
                    ),
                )
            }
        }

        /**
         * 父母のある産駒（内国産・持込馬）に共通の前提条件を検証し、最初の違反を返す（無ければ null）。
         *
         * 父は軽種馬とは限らない（持込馬の父は外国種牡馬）ため、品種・毛色の属性だけを受け取る。
         */
        private fun validateWithParents(
            sireBreed: BreedType,
            sireCoat: CoatColor,
            dam: BloodHorse,
            entry: StudBookEntry,
            inspection: HorseInspection,
        ): RegisterInStudBookError? =
            when {
                dam.sex != Sex.FEMALE -> RegisterInStudBookError.DamNotFemale
                !inspection.parentage.confirmsDeclaredParents() ->
                    RegisterInStudBookError.ParentageNotConfirmed
                !entry.breedType.isConsistentWith(sireBreed, dam.breedType) ->
                    RegisterInStudBookError.BreedMismatch
                entry.coatColor.violatesGrayRule(sireCoat, dam.coatColor) ->
                    RegisterInStudBookError.GrayFoalFromNonGrayParents
                entry.coatColor.violatesChestnutRule(sireCoat, dam.coatColor) ->
                    RegisterInStudBookError.NonChestnutFoalFromChestnutParents
                else -> null
            }

        /** 検証を通った産駒を、未命名の新しい [BloodHorse] として組む。 */
        private fun registered(
            entry: StudBookEntry,
            inspection: HorseInspection,
            registrationNumber: PedigreeRegistrationNumber,
            origin: Origin,
            bredFrom: FoalSlot?,
        ): BloodHorse =
            BloodHorse(
                id = BloodHorseId(generateId()),
                registrationNumber = registrationNumber,
                sex = entry.sex,
                coatColor = entry.coatColor,
                breedType = entry.breedType,
                dateOfBirth = entry.dateOfBirth,
                breeder = entry.breeder,
                inspectionId = inspection.id,
                origin = origin,
                name = null,
                bredFrom = bredFrom,
            )

        /**
         * 父母不明の輸入馬・基礎輸入馬として [BloodHorse] を生成する。
         *
         * 父母が当システムに存在しないため父母 ID は持たず（出自は [Origin.Imported]）、代わりに原産国・揚陸日を持つ。 内国産馬の前提条件（父=雄・母=雌・DNA
         * 親子整合・親仔の品種整合・親仔の毛色整合）は適用されないため、本ファクトリは検証を持たず生成する。
         * 輸入馬固有の審査（承認海外機関の血統書による品種確定、親子判定の血液型・海外機関フォールバック）は別途のモデリングに委ねる。 生成直後は未命名（[name] は null）。
         */
        fun createImported(
            entry: ImportedHorseEntry,
            inspection: HorseInspection,
            registrationNumber: PedigreeRegistrationNumber,
        ): BloodHorse =
            BloodHorse(
                id = BloodHorseId(generateId()),
                registrationNumber = registrationNumber,
                sex = entry.sex,
                coatColor = entry.coatColor,
                breedType = entry.breedType,
                dateOfBirth = entry.dateOfBirth,
                breeder = entry.breeder,
                inspectionId = inspection.id,
                origin =
                    Origin.Imported(
                        originCountry = entry.originCountry,
                        landingDate = entry.landingDate,
                    ),
                name = null,
            )

        /**
         * 先行する登録原簿に血統登録済みの馬を、移行取り込み（carried-over）として [BloodHorse] に生成する。
         *
         * JAIRS の業務手続ではなくシステム境界の移行経路（#633 / ADR-0069）。父母・血統は先行原簿に
         * 記録済みで当システムには存在しないため、内国産馬の前提条件（父=雄・母=雌・DNA 親子整合・
         * 親仔の品種整合・親仔の毛色整合）は適用されず、本ファクトリは検証を持たず生成する。生成直後は未命名（[name] は null）。
         */
        fun createCarriedOver(
            entry: CarriedOverHorseEntry,
            inspection: HorseInspection,
            registrationNumber: PedigreeRegistrationNumber,
        ): BloodHorse =
            BloodHorse(
                id = BloodHorseId(generateId()),
                registrationNumber = registrationNumber,
                sex = entry.sex,
                coatColor = entry.coatColor,
                breedType = entry.breedType,
                dateOfBirth = entry.dateOfBirth,
                breeder = entry.breeder,
                inspectionId = inspection.id,
                origin = Origin.CarriedOver,
                name = null,
            )

        /**
         * 永続化層に保存済みの状態から [BloodHorse] を再構成（リハイドレート）する。
         *
         * 既に [create] / [createImported] / [createCarriedOver] を通過して保存された状態の復元であり、前提条件の 再検証も ID
         * の再採番も行わない。永続化アダプター（infrastructure 層）からの復元専用であり、新規生成には [create] / [createImported] /
         * [createCarriedOver] を使うこと。出自（[origin]）・馬名（[name]）も保存済みの 値をそのまま引き継ぐ。
         *
         * @param version DB の version 列の値（楽観ロック）
         */
        @Suppress("LongParameterList")
        fun reconstitute(
            id: BloodHorseId,
            registrationNumber: PedigreeRegistrationNumber,
            sex: Sex,
            coatColor: CoatColor,
            breedType: BreedType,
            dateOfBirth: DateOfBirth,
            breeder: Breeder,
            inspectionId: HorseInspectionId,
            origin: Origin,
            name: HorseName?,
            bredFrom: FoalSlot? = null,
            version: Long?,
        ): BloodHorse =
            BloodHorse(
                id = id,
                registrationNumber = registrationNumber,
                sex = sex,
                coatColor = coatColor,
                breedType = breedType,
                dateOfBirth = dateOfBirth,
                breeder = breeder,
                inspectionId = inspectionId,
                origin = origin,
                name = name,
                bredFrom = bredFrom,
                version = version,
            )
    }
}
