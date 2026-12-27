package com.example.api.domain.studbook.model.horse.bloodhorse

import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.inspection.DnaParentageResult
import com.example.api.domain.studbook.model.inspection.HorseInspection
import com.example.api.domain.studbook.model.inspection.MicrochipNumber
import com.example.api.domain.studbook.model.inspection.ParentageDetermination
import com.github.michaelbull.result.unwrap
import java.time.LocalDate

/**
 * テスト用に [BloodHorse] / [StudBookEntry] を組み立てる Object Mother。
 *
 * 前提条件検証（父=雄・母=雌等）を経ずに任意の性・品種の馬を用意したい（例: [BloodHorse.create] へ渡す父・母、 種付の種牡馬・繁殖牝馬）。父母不明の輸入馬の生成口
 * [BloodHorse.createImported] は前提条件を持たず公開されているため、
 * これを使えば検証を通さずに任意の馬を組み立てられる（テスト上は原産国・揚陸日が付くだけで、性・品種・ID は自由に指定できる）。
 */
object BloodHorseFixture {
    /** 既定の確定済み審査を生成する。親子判定は上書き可能。 */
    fun inspection(
        parentage: ParentageDetermination =
            ParentageDetermination.ByDna(DnaParentageResult.CONSISTENT),
    ): HorseInspection =
        HorseInspection.create(
            microchipNumber = MicrochipNumber.create("392140000000001").unwrap(),
            parentage = parentage,
        )

    /** 既定値を持つ [StudBookEntry] を生成する。必要な属性のみ上書きする。 */
    fun studBookEntry(
        sex: Sex = Sex.MALE,
        coatColor: CoatColor = CoatColor.BAY,
        breedType: BreedType = BreedType.THOROUGHBRED,
    ): StudBookEntry =
        StudBookEntry(
            sex = sex,
            coatColor = coatColor,
            breedType = breedType,
            dateOfBirth = DateOfBirth(LocalDate.of(2023, 3, 15)),
            breeder = Breeder.create("ノーザンファーム").unwrap(),
        )

    /** 既定値を持つ [FoalIdentity] を生成する。必要な属性のみ上書きする。 */
    fun foalIdentity(
        sex: Sex = Sex.MALE,
        coatColor: CoatColor = CoatColor.BAY,
        breedType: BreedType = BreedType.THOROUGHBRED,
    ): FoalIdentity =
        FoalIdentity(
            sex = sex,
            coatColor = coatColor,
            breedType = breedType,
            breeder = Breeder.create("ノーザンファーム").unwrap(),
        )

    /**
     * 既定値を持つ [BloodHorse] を生成する。性・品種など必要な属性のみ上書きする。
     *
     * テストで父・母や種牡馬・繁殖牝馬として使う「既に登録済みの馬」を、前提条件検証を経ずに用意するためのもの。 検証を持たない [BloodHorse.createImported]
     * を経由するため、性・品種・ID は自由に指定できる。
     */
    fun bloodHorse(
        sex: Sex = Sex.MALE,
        coatColor: CoatColor = CoatColor.BAY,
        breedType: BreedType = BreedType.THOROUGHBRED,
        registrationNumber: String = "2023104567",
    ): BloodHorse =
        BloodHorse.createImported(
            entry = importedHorseEntry(sex = sex, coatColor = coatColor, breedType = breedType),
            inspection = inspection(parentage = ParentageDetermination.NotApplicable),
            registrationNumber = PedigreeRegistrationNumber.create(registrationNumber).unwrap(),
        )

    /** 既定値を持つ [ImportedHorseEntry]（輸入馬）を生成する。必要な属性のみ上書きする。 */
    fun importedHorseEntry(
        sex: Sex = Sex.MALE,
        coatColor: CoatColor = CoatColor.BAY,
        breedType: BreedType = BreedType.THOROUGHBRED,
        originCountry: String = "アイルランド",
    ): ImportedHorseEntry =
        ImportedHorseEntry(
            sex = sex,
            coatColor = coatColor,
            breedType = breedType,
            dateOfBirth = DateOfBirth(LocalDate.of(2020, 4, 10)),
            breeder = Breeder.create("Coolmore").unwrap(),
            originCountry = OriginCountry.create(originCountry).unwrap(),
            landingDate = LandingDate(LocalDate.of(2024, 9, 1)),
        )

    /** 既定値を持つ父母不明の輸入馬 [BloodHorse] を生成する。性・品種など必要な属性のみ上書きする。 */
    fun importedBloodHorse(
        sex: Sex = Sex.MALE,
        breedType: BreedType = BreedType.THOROUGHBRED,
    ): BloodHorse =
        BloodHorse.createImported(
            entry = importedHorseEntry(sex = sex, breedType = breedType),
            inspection = inspection(parentage = ParentageDetermination.NotApplicable),
            registrationNumber = PedigreeRegistrationNumber.create("2020900001").unwrap(),
        )

    /** 既定値を持つ [CarriedOverHorseEntry]（移行取り込み）を生成する。必要な属性のみ上書きする。 */
    fun carriedOverHorseEntry(
        sex: Sex = Sex.MALE,
        coatColor: CoatColor = CoatColor.BAY,
        breedType: BreedType = BreedType.THOROUGHBRED,
    ): CarriedOverHorseEntry =
        CarriedOverHorseEntry(
            sex = sex,
            coatColor = coatColor,
            breedType = breedType,
            dateOfBirth = DateOfBirth(LocalDate.of(2002, 3, 31)),
            breeder = Breeder.create("ノーザンファーム").unwrap(),
        )

    /** 既定値を持つ移行取り込みの [BloodHorse]（出自 [Origin.CarriedOver]）を生成する。 */
    fun carriedOverBloodHorse(sex: Sex = Sex.FEMALE): BloodHorse =
        BloodHorse.createCarriedOver(
            entry = carriedOverHorseEntry(sex = sex),
            inspection = inspection(parentage = ParentageDetermination.NotApplicable),
            registrationNumber = PedigreeRegistrationNumber.create("2002100501").unwrap(),
        )

    fun foalSlot() = FoalSlot(BreedingResultId(generateId()), FoalPosition.PRIMARY)

    /** 既定値を持つ内国産の [BloodHorse]（父母を ID 参照する [Origin.Domestic]）を生成する。 */
    fun domesticBloodHorse(): BloodHorse =
        BloodHorse.create(
                bredFrom = foalSlot(),
                sire = bloodHorse(sex = Sex.MALE),
                dam = bloodHorse(sex = Sex.FEMALE),
                entry = studBookEntry(),
                inspection = inspection(),
                registrationNumber = PedigreeRegistrationNumber.create("2023104567").unwrap(),
            )
            .unwrap()

    /** 既定値を持つ持込馬の [BloodHorse]（父が外国種牡馬の [Origin.BroughtIn]）を生成する。 */
    fun broughtInBloodHorse(): BloodHorse =
        BloodHorse.createBroughtIn(
                sire = foreignSire(),
                dam = bloodHorse(sex = Sex.FEMALE),
                entry = studBookEntry(sex = Sex.FEMALE),
                inspection = inspection(),
                registrationNumber = PedigreeRegistrationNumber.create("2000104567").unwrap(),
            )
            .unwrap()

    /** 既定値（Danehill・アメリカ・サラブレッド・鹿毛）を持つ外国種牡馬を生成する。必要な属性のみ上書きする。 */
    fun foreignSire(
        name: String = "Danehill",
        studBookCountry: String = "アメリカ",
        breedType: BreedType = BreedType.THOROUGHBRED,
        coatColor: CoatColor = CoatColor.BAY,
    ): ForeignSire =
        ForeignSire(
            name = ForeignSireName.create(name).unwrap(),
            studBookCountry = OriginCountry.create(studBookCountry).unwrap(),
            breedType = breedType,
            coatColor = coatColor,
        )
}
