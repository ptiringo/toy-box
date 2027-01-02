package com.example.api.infrastructure.studbook.ownership

import com.example.api.application.studbook.ownership.RecordOwnershipCommand
import com.example.api.application.studbook.ownership.RecordOwnershipError
import com.example.api.application.studbook.ownership.RecordOwnershipUseCase
import com.example.api.domain.shared.AccountId
import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.shared.WorldId
import com.example.api.domain.shared.generateId
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseId
import com.example.api.domain.studbook.model.ownership.HorseOwnershipHistoryRepository
import com.example.api.domain.studbook.model.ownership.OwnershipRecord
import com.example.api.domain.studbook.model.party.Party
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.domain.studbook.model.party.PartyKind
import com.example.api.domain.studbook.model.party.PartyName
import com.example.api.domain.studbook.model.party.PartyRepository
import com.example.api.infrastructure.studbook.StudbookSeeder
import com.example.api.infrastructure.studbook.breeding.BreedingRegistrationSpringDataRepository
import com.example.api.infrastructure.studbook.horse.BloodHorseSpringDataRepository
import com.example.api.infrastructure.studbook.inspection.HorseInspectionSpringDataRepository
import com.example.api.support.PostgresContainerSupport
import com.github.michaelbull.result.getError
import com.github.michaelbull.result.unwrap
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.TestConstructor
import org.springframework.test.context.TestConstructor.AutowireMode

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestConstructor(autowireMode = AutowireMode.ALL)
class HorseOwnershipPersistenceTest(
    private val histories: HorseOwnershipHistoryRepository,
    private val parties: PartyRepository,
    private val record: RecordOwnershipUseCase,
    private val inspections: HorseInspectionSpringDataRepository,
    private val horses: BloodHorseSpringDataRepository,
    private val registrations: BreedingRegistrationSpringDataRepository,
    private val jdbc: JdbcClient,
) : PostgresContainerSupport() {
    private lateinit var actor: Actor
    private lateinit var seeder: StudbookSeeder
    private val world
        get() = actor.worldId

    private val day = LocalDate.of(2025, 5, 31)

    @BeforeEach
    fun setUp() {
        actor = Actor(AccountId(generateId()), WorldId(createWorld()))
        seeder = StudbookSeeder(world, inspections, horses, registrations, jdbc)
    }

    private fun owner(scope: WorldId = world) =
        parties
            .insert(
                scope,
                Party.register(PartyKind.INDIVIDUAL, PartyName.create("所有者").unwrap()),
            )
            .id

    private fun command(horse: BloodHorseId, owner: PartyId, since: LocalDate, on: LocalDate) =
        Command.now(
            RecordOwnershipCommand(horse.value, owner.value, since, on),
            Clock.systemUTC(),
        )

    @Test
    fun `遅れた届出を追記しても当時の履歴と現在判明している所有者を区別できる`() {
        val horse = BloodHorseId(seeder.seedHorseRow())
        val a = owner()
        val b = owner()
        assert(a != b)
        assert(histories.findByHorseId(world, horse)!!.records.isEmpty())
        record(actor, command(horse, a, day.minusMonths(1), day.minusMonths(1))).unwrap()
        record(actor, command(horse, a, day.plusDays(5), day.plusDays(5))).unwrap()
        val delayed = command(horse, b, day, day.plusDays(10))
        record(actor, delayed).unwrap()
        record(actor, delayed).unwrap()
        val history = histories.findByHorseId(world, horse)!!
        assert(history.records.map { it.ownerId } == listOf(a, b, a))
        assert(history.reportedBy(day).ownerOn(day) == a)
        assert(history.reportedBy(day.plusDays(10)).ownerOn(day) == b)
        assert(history.ownerOn(day.plusDays(5)) == a)
        val error = record(actor, command(horse, b, day, day)).getError()
        assert(error is RecordOwnershipError.Conflict)
    }

    @Test
    fun `初回の同日届出が競合しても勝った所有記録だけが残る`() {
        val horse = BloodHorseId(seeder.seedHorseRow())
        val gate = CyclicBarrier(2)
        val tasks =
            listOf(owner(), owner()).map { party ->
                Callable {
                    gate.await(10, TimeUnit.SECONDS)
                    record(actor, command(horse, party, day, day))
                }
            }
        val results =
            Executors.newFixedThreadPool(2).use {
                it.invokeAll(tasks, 30, TimeUnit.SECONDS).map { future -> future.get() }
            }
        val accepted = results.single { it.isOk }.unwrap()
        val conflict = results.single { it.isErr }.getError() as RecordOwnershipError.Conflict
        val persisted = histories.findByHorseId(world, horse)!!.records
        assert(persisted == accepted.records)
        assert(persisted.single() == conflict.cause.existing)
        assert(conflict.cause.incoming.ownerId != persisted.single().ownerId)
    }

    @Test
    fun `世界外の馬と当事者を参照できず複合外部キーも拒否する`() {
        val other = WorldId(createWorld())
        val horse = BloodHorseId(seeder.seedHorseRow())
        val foreignOwner = owner(other)
        assert(histories.findByHorseId(other, horse) == null)
        assert(parties.findById(world, foreignOwner) == null)
        val entry = OwnershipRecord.create(foreignOwner, day, day).unwrap()
        assertThrows<DataIntegrityViolationException> { histories.append(world, horse, entry) }
        assertThrows<DataIntegrityViolationException> { histories.append(other, horse, entry) }
        assert(histories.findByHorseId(world, horse)!!.records.isEmpty())
    }

    @Test
    fun `所有開始日前の届出はDBへ直接挿入しても失敗する`() {
        val horse = seeder.seedHorseRow()
        val party = owner()
        assertThrows<DataIntegrityViolationException> {
            jdbc
                .sql(
                    """
                    INSERT INTO studbook.horse_ownership
                        (world_id, blood_horse_id, owner_id, effective_on, reported_on)
                    VALUES (:world, :horse, :owner, DATE '2025-05-31', DATE '2025-05-30')
                    """
                        .trimIndent(),
                )
                .param("world", world.value)
                .param("horse", horse)
                .param("owner", party.value)
                .update()
        }
    }

    @Test
    fun `トランザクション外での追記用の読み取りを拒否する`() {
        assertThrows<IllegalStateException> {
            histories.findForUpdate(world, BloodHorseId(seeder.seedHorseRow()))
        }
    }
}
