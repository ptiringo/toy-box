package com.example.api.application.studbook.horse

import com.example.api.application.studbook.party.RegisterPartyCommand
import com.example.api.application.studbook.party.RegisterPartyUseCase
import com.example.api.application.studbook.registration.ApplyForFoalRegistrationCommand
import com.example.api.application.studbook.registration.ApplyForFoalRegistrationUseCase
import com.example.api.application.studbook.registration.ReviewRefusalCommand
import com.example.api.application.studbook.registration.ReviewRefusalUseCase
import com.example.api.domain.shared.AccountId
import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.shared.UpdateConflict
import com.example.api.domain.shared.WorldId
import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.breeding.BreedingFixture
import com.example.api.domain.studbook.model.breeding.BreedingResultId
import com.example.api.domain.studbook.model.breeding.BreedingResultRepository
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorse
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseFixture
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseRepository
import com.example.api.domain.studbook.model.horse.bloodhorse.BreedType
import com.example.api.domain.studbook.model.horse.bloodhorse.CoatColor
import com.example.api.domain.studbook.model.horse.bloodhorse.FoalPosition
import com.example.api.domain.studbook.model.horse.bloodhorse.HorseName
import com.example.api.domain.studbook.model.horse.bloodhorse.PedigreeRegistrationNumber
import com.example.api.domain.studbook.model.horse.bloodhorse.Sex
import com.example.api.domain.studbook.model.inspection.DnaParentageResult
import com.example.api.domain.studbook.model.party.PartyKind
import com.example.api.infrastructure.studbook.StudbookSeeder
import com.example.api.infrastructure.studbook.breeding.BreedingRegistrationSpringDataRepository
import com.example.api.infrastructure.studbook.horse.BloodHorseSpringDataRepository
import com.example.api.infrastructure.studbook.horse.JdbcBloodHorseRepository
import com.example.api.infrastructure.studbook.inspection.HorseInspectionSpringDataRepository
import com.example.api.support.PostgresContainerSupport
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.unwrap
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.TestConstructor
import org.springframework.test.context.TestConstructor.AutowireMode

/**
 * 血統登録系ユースケースのトランザクション境界（#483）の統合テスト。
 *
 * 審査（HorseInspection）→ 軽種馬（BloodHorse）の 2 集約書き込みで、2 番目の save がインフラ障害で 失敗したとき、先行した審査 save
 * がロールバックされ孤児が残らないことを、実 PostgreSQL （Testcontainers）と実トランザクションマネージャで検証する。障害は BloodHorseRepository の
 * `@Primary` デコレータ Bean で注入する（microchip_number に一意制約が無く実 DB 制約では再現できないため）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestConstructor(autowireMode = AutowireMode.ALL)
class RegisterHorseTransactionRollbackTest(
    private val registerParty: RegisterPartyUseCase,
    private val applyForFoal: ApplyForFoalRegistrationUseCase,
    private val reviewRefusal: ReviewRefusalUseCase,
    private val registerFoal: RegisterFoalUseCase,
    private val breedingResults: BreedingResultRepository,
    private val registerImportedHorse: RegisterImportedHorseUseCase,
    private val failingRepository: FailingBloodHorseRepository,
    private val inspectionRows: HorseInspectionSpringDataRepository,
    private val bloodHorseRows: BloodHorseSpringDataRepository,
    private val registrationRows: BreedingRegistrationSpringDataRepository,
    private val jdbcClient: JdbcClient,
) : PostgresContainerSupport() {

    // WorldId は value class で lateinit を付けられないため、生 UUID を保持して都度包む
    private lateinit var worldIdValue: UUID
    private val worldId
        get() = WorldId(worldIdValue)

    private val actor
        get() = Actor(accountId = AccountId(generateId()), worldId = worldId)

    private lateinit var seeder: StudbookSeeder

    /** 基底クラスの TRUNCATE（@BeforeEach）の後に世界を作る必要があるため、フィールド初期化ではなくここで組む。 */
    @BeforeEach
    fun setUpWorld() {
        worldIdValue = createWorld()
        seeder =
            StudbookSeeder(worldId, inspectionRows, bloodHorseRows, registrationRows, jdbcClient)
    }

    @TestConfiguration
    class FailingSaveConfiguration {
        @Bean
        @Primary
        fun failingBloodHorseRepository(
            delegate: JdbcBloodHorseRepository,
        ): FailingBloodHorseRepository = FailingBloodHorseRepository(delegate)
    }

    @BeforeEach
    fun resetFailureInjection() {
        failingRepository.failOnSave = false
    }

    @Test
    fun `輸入馬血統登録で軽種馬の保存がインフラ障害で失敗すると先行する審査の保存もロールバックされる`() {
        failingRepository.failOnSave = true

        assertThrows<DataAccessResourceFailureException> {
            registerImportedHorse(actor, command(importedHorseCommand()))
        }

        assert(inspectionRows.count() == 0L) { "審査が孤児として残っている" }
        assert(bloodHorseRows.count() == 0L)
    }

    @Test
    fun `内国産血統登録で軽種馬の保存がインフラ障害で失敗すると先行する審査の保存もロールバックされる`() {
        // 血統登録番号は世界の中で一意（V22）なので、父・母・仔で別々の番号を振る
        val sireFixture =
            BloodHorseFixture.bloodHorse(sex = Sex.MALE, registrationNumber = "2018101111")
        val damFixture =
            BloodHorseFixture.bloodHorse(sex = Sex.FEMALE, registrationNumber = "2018102222")
        val sire = seeder.seedHorse(sireFixture)
        val dam = seeder.seedHorse(damFixture)
        val result =
            BreedingFixture.breedingResult(
                    broodmareRegistration =
                        seeder.seedRegistration(BreedingFixture.breedingRegistration(dam)),
                    stallionRegistration =
                        seeder.seedRegistration(BreedingFixture.stallionRegistration(sire)),
                )
                .recordFoaling(FoalingOutcome.LiveFoal(LocalDate.of(2025, 3, 1)))
                .unwrap()
        breedingResults.save(worldId, result).unwrap()
        val date = LocalDate.of(2025, 3, 1)
        val party =
            registerParty(actor, command(RegisterPartyCommand(PartyKind.INDIVIDUAL, "申込者")))
                .unwrap()
        val application =
            applyForFoal(
                    actor,
                    command(
                        ApplyForFoalRegistrationCommand(
                            result.id.value,
                            party.id.value,
                            null,
                            date,
                            Sex.MALE,
                            CoatColor.BAY,
                            BreedType.THOROUGHBRED,
                            date,
                            "ノーザンファーム",
                        ),
                    ),
                )
                .unwrap()
        reviewRefusal(actor, command(ReviewRefusalCommand(application.id.value, date, null, null)))
            .unwrap()
        failingRepository.failOnSave = true

        assertThrows<DataAccessResourceFailureException> {
            registerFoal(actor, command(domesticCommand(application.id.value)))
        }

        // 父・母の審査（seed 分の 2 行）は残り、ロールバックされた仔馬の審査は残らない
        assert(inspectionRows.count() == 2L) { "仔馬の審査が孤児として残っている" }
        assert(bloodHorseRows.count() == 2L) { "父・母の 2 頭だけが残るはず" }
    }

    private fun <T> command(payload: T) = Command(payload, Instant.parse("2026-07-03T00:00:00Z"))

    private fun importedHorseCommand() =
        RegisterImportedHorseCommand(
            sex = Sex.MALE,
            coatColor = CoatColor.BAY,
            breedType = BreedType.THOROUGHBRED,
            dateOfBirth = LocalDate.of(2020, 4, 10),
            breeder = "Coolmore",
            microchipNumber = "392140000000002",
            originCountry = "アイルランド",
            landingDate = LocalDate.of(2024, 9, 1),
            registrationNumber = "2020900002",
        )

    private fun domesticCommand(applicationId: UUID) =
        RegisterFoalCommand(
            registrationApplicationId = applicationId,
            microchipNumber = "392140000000003",
            dnaParentage = DnaParentageResult.CONSISTENT,
            registrationNumber = "2025100001",
        )
}

/**
 * 実装（[JdbcBloodHorseRepository]）へ委譲しつつ、指示されたとき save でインフラ障害を注入する テスト用デコレータ。トランザクションロールバックの検証に使う。
 */
class FailingBloodHorseRepository(private val delegate: BloodHorseRepository) :
    BloodHorseRepository {
    var failOnSave = false

    override fun findById(worldId: WorldId, id: BloodHorseId): BloodHorse? =
        delegate.findById(worldId, id)

    override fun findAllById(
        worldId: WorldId,
        ids: Set<BloodHorseId>,
    ): Map<BloodHorseId, BloodHorse> = delegate.findAllById(worldId, ids)

    override fun save(
        worldId: WorldId,
        bloodHorse: BloodHorse,
    ): Result<BloodHorse, UpdateConflict> {
        if (failOnSave) {
            throw DataAccessResourceFailureException("インフラ障害を注入（ロールバック検証用）")
        }
        return delegate.save(worldId, bloodHorse)
    }

    override fun existsByName(worldId: WorldId, name: HorseName): Boolean =
        delegate.existsByName(worldId, name)

    override fun existsByRegistrationNumber(
        worldId: WorldId,
        number: PedigreeRegistrationNumber,
    ): Boolean = delegate.existsByRegistrationNumber(worldId, number)

    override fun findBredFromPositions(
        worldId: WorldId,
        breedingResultId: BreedingResultId,
    ): Set<FoalPosition> = delegate.findBredFromPositions(worldId, breedingResultId)
}
