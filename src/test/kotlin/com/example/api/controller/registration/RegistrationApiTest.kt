package com.example.api.controller.registration

import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.breeding.BreedingFixture
import com.example.api.domain.studbook.model.breeding.BreedingResultRepository
import com.example.api.domain.studbook.model.breeding.FoalingOutcome
import com.example.api.domain.studbook.model.breeding.TwinFoal
import com.example.api.domain.studbook.model.horse.bloodhorse.BloodHorseFixture
import com.example.api.domain.studbook.model.horse.bloodhorse.Sex
import com.example.api.infrastructure.studbook.StudbookSeeder
import com.example.api.infrastructure.studbook.breeding.BreedingRegistrationSpringDataRepository
import com.example.api.infrastructure.studbook.horse.BloodHorseSpringDataRepository
import com.example.api.infrastructure.studbook.inspection.HorseInspectionSpringDataRepository
import com.example.api.support.PostgresContainerSupport
import com.example.api.support.TestJwt
import com.example.api.support.TestJwtDecoderConfiguration
import com.github.michaelbull.result.unwrap
import com.jayway.jsonpath.JsonPath
import java.time.LocalDate
import java.util.UUID
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.TestConstructor
import org.springframework.test.context.TestConstructor.AutowireMode
import org.springframework.test.web.servlet.client.RestTestClient

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestJwtDecoderConfiguration::class)
@TestConstructor(autowireMode = AutowireMode.ALL)
class RegistrationApiTest(
    private val http: RestTestClient,
    private val inspections: HorseInspectionSpringDataRepository,
    private val horses: BloodHorseSpringDataRepository,
    private val registrations: BreedingRegistrationSpringDataRepository,
    private val results: BreedingResultRepository,
    private val jdbc: JdbcClient,
) : PostgresContainerSupport() {
    private lateinit var world: String
    private lateinit var history: String
    private lateinit var result: String
    private lateinit var owner: String
    private val root
        get() = "/api/worlds/$world"

    private val applications
        get() = "$root/foalRegistrationApplications"

    private val violations
        get() = "$root/breedingReportViolations"

    @BeforeEach
    fun setUp() {
        world = provision()
        val seeder =
            StudbookSeeder(
                WorldId(UUID.fromString(world)),
                inspections,
                horses,
                registrations,
                jdbc,
            )
        val sire =
            seeder.seedHorse(
                BloodHorseFixture.bloodHorse(sex = Sex.MALE, registrationNumber = "2018101111"),
            )
        val dam =
            seeder.seedHorse(
                BloodHorseFixture.bloodHorse(sex = Sex.FEMALE, registrationNumber = "2018102222"),
            )
        val broodmare = seeder.seedRegistration(BreedingFixture.breedingRegistration(dam))
        val stallion = seeder.seedRegistration(BreedingFixture.stallionRegistration(sire))
        val twins =
            FoalingOutcome.LiveFoal(
                LocalDate.parse("2025-03-20"),
                TwinFoal(LocalDate.parse("2025-03-21")),
            )
        val record =
            BreedingFixture.breedingResult(
                    broodmareRegistration = broodmare,
                    stallionRegistration = stallion,
                )
                .recordFoaling(twins)
                .unwrap()
        results.save(WorldId(UUID.fromString(world)), record).unwrap()
        result = record.id.value.toString()
        history = "$root/bloodHorses/" + dam.id.value + "/ownershipHistory:record"
        owner = register("INDIVIDUAL")
    }

    private fun provision(subject: String = "test-user"): String {
        http
            .post()
            .uri("/api/me:provision")
            .header(HttpHeaders.AUTHORIZATION, TestJwt.bearerToken(subject))
            .exchange()
            .expectStatus()
            .is2xxSuccessful
        val body =
            get("/api/worlds", subject).expectStatus().isOk.expectBody().returnResult().responseBody
        return JsonPath.read(String(body!!), "$[0].id")
    }

    private fun get(path: String, subject: String = "test-user") =
        http
            .get()
            .uri(path)
            .header(HttpHeaders.AUTHORIZATION, TestJwt.bearerToken(subject))
            .exchange()

    private fun post(
        path: String,
        data: Map<String, String>,
        subject: String = "test-user",
        key: String? = null,
    ) =
        http
            .post()
            .uri(path)
            .header(HttpHeaders.AUTHORIZATION, TestJwt.bearerToken(subject))
            .apply { if (key != null) header("Idempotency-Key", key) }
            .contentType(MediaType.APPLICATION_JSON)
            .body(data)
            .exchange()

    private fun register(
        kind: String,
        scope: String = world,
        subject: String = "test-user",
    ): String {
        val body =
            post(
                    "/api/worlds/$scope/parties",
                    mapOf("kind" to kind, "name" to "  青葉  "),
                    subject,
                )
                .expectStatus()
                .isCreated
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("青葉")
                .jsonPath("$.kind")
                .isEqualTo(kind)
                .returnResult()
                .responseBody
        return JsonPath.read(String(body!!), "$.id")
    }

    private fun form(birth: String = "2025-03-20") =
        mapOf(
            "ownerId" to owner,
            "breedingResultId" to result,
            "appliedOn" to "2025-06-01",
            "sex" to "FEMALE",
            "coatColor" to "BAY",
            "breedType" to "THOROUGHBRED",
            "dateOfBirth" to birth,
            "breeder" to "テスト牧場",
        )

    private val violation
        get() =
            mapOf(
                "breedingResultId" to result,
                "recognizedOn" to "2025-06-02",
                "reason" to "期限経過後も未提出",
                "breach" to "MISSED_DEADLINE",
            )

    private val review = mapOf("reviewedOn" to "2025-06-03")
    private val refusal = review + mapOf("decision" to "REFUSE", "reason" to "期限後の督促にも応じていない")
    private val decline = review + mapOf("decision" to "DECLINE_TO_REFUSE", "reason" to "事情を考慮")

    private fun file(fields: Map<String, String> = form(), key: String? = null): String {
        val data =
            post(applications, fields, key = key)
                .expectStatus()
                .isCreated
                .expectBody()
                .returnResult()
                .responseBody
        return JsonPath.read(String(data!!), "$.id")
    }

    private fun recordOwner() {
        post(
                history,
                mapOf(
                    "ownerId" to owner,
                    "effectiveOn" to "2024-01-01",
                    "reportedOn" to "2024-01-02",
                ),
            )
            .expectStatus()
            .isOk
    }

    private fun registration(id: String, number: String = "2025100001") =
        mapOf(
            "registrationApplicationId" to id,
            "microchipNumber" to "392140000000003",
            "registrationNumber" to number,
            "dnaParentage" to "CONSISTENT",
        )

    private fun submit(id: String, number: String = "2025100001") =
        post("$root/bloodHorses:registerFoal", registration(id, number))

    @Test
    fun `代理申込みでも所有者本人の違反認定に判断を要求し拒否は両経路で枠を消費しない`() {
        recordOwner()
        val agent = register("ORGANIZATION")
        val id = file(form() + ("agentId" to agent))
        submit(id)
            .expectStatus()
            .isEqualTo(409)
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("refusal-review-pending")
        repeat(2) {
            post(violations, violation)
                .expectStatus()
                .isCreated
                .expectBody()
                .jsonPath("$.liablePartyId")
                .isEqualTo(owner)
        }
        post(violations, violation + ("reason" to "差し替え")).expectStatus().isEqualTo(409)
        val path = "$applications/$id:reviewRefusal"
        post(path, review)
            .expectStatus()
            .isEqualTo(422)
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("refusal-decision-required")
        repeat(2) {
            post(path, refusal)
                .expectStatus()
                .isOk
                .expectBody()
                .jsonPath("$.review")
                .isEqualTo("REFUSE")
        }
        post(path, decline).expectStatus().isEqualTo(409)
        assertRefusal(id, agent)
        val next = file()
        assert(next != id)
        post("$applications/$next:reviewRefusal", decline).expectStatus().isOk
        post("$root/bloodHorses:registerBroughtIn", registration(next))
            .expectStatus()
            .isEqualTo(422)
        submit(next).expectStatus().isCreated
        get("$applications/$next")
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.review")
            .isEqualTo("DECLINE_TO_REFUSE")
            .jsonPath("$.bloodHorseId")
            .isNotEmpty
    }

    private fun assertRefusal(id: String, agent: String) {
        for (route in listOf("registerFoal", "registerBroughtIn")) {
            post("$root/bloodHorses:$route", registration(id))
                .expectStatus()
                .isEqualTo(409)
                .expectBody()
                .jsonPath("$.errorCode")
                .isEqualTo("registration-refused")
        }
        assert(horses.count() == 2L)
        assert(inspections.count() == 2L)
        get("$applications/$id")
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.ownerId")
            .isEqualTo(owner)
            .jsonPath("$.agentId")
            .isEqualTo(agent)
            .jsonPath("$.damOwnerAtBirthId")
            .isEqualTo(owner)
            .jsonPath("$.violation.reason")
            .isEqualTo(violation.getValue("reason"))
            .jsonPath("$.decisionReason")
            .isEqualTo(refusal.getValue("reason"))
            .jsonPath("$.reviewedOn")
            .isEqualTo("2025-06-03")
    }

    @Test
    fun `日付をまたぐ双子を逆順で登録し同じ申込みの再送と別の申込みを区別する`() {
        val fields = form("2025-03-21")
        val id = file(fields, "twin")
        assert(file(fields, "twin") == id)
        post(applications, form(), key = "twin").expectStatus().isEqualTo(422)
        repeat(2) { post("$applications/$id:reviewRefusal", review).expectStatus().isOk }
        val first =
            submit(id)
                .expectStatus()
                .isCreated
                .expectBody()
                .jsonPath("$.dateOfBirth")
                .isEqualTo("2025-03-21")
                .returnResult()
                .responseBody
        val horse = JsonPath.read<String>(String(first!!), "$.id")
        submit(id).expectStatus().isCreated.expectBody().jsonPath("$.id").isEqualTo(horse)
        submit(id, "2025100002").expectStatus().isEqualTo(409)
        post("$root/bloodHorses:registerBroughtIn", registration(id)).expectStatus().isEqualTo(409)
        val duplicate = file(fields)
        post("$applications/$duplicate:reviewRefusal", review).expectStatus().isOk
        submit(duplicate, "2025100002").expectStatus().isEqualTo(409)
        val primary = file()
        post("$applications/$primary:reviewRefusal", review).expectStatus().isOk
        submit(primary, "2025100002")
            .expectStatus()
            .isCreated
            .expectBody()
            .jsonPath("$.dateOfBirth")
            .isEqualTo("2025-03-20")
        assert(horses.count() == 4L)
        assert(inspections.count() == 4L)
    }

    @Test
    fun `代理人の違反と判断日より後の違反は該当せず非該当の確定後も変更されない`() {
        recordOwner()
        post(violations, violation).expectStatus().isCreated
        val other = register("INDIVIDUAL")
        val id = file(form() + mapOf("ownerId" to other, "agentId" to owner))
        val path = "$applications/$id:reviewRefusal"
        post(path, refusal).expectStatus().isEqualTo(422)
        post(path, review)
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.review")
            .isEqualTo("NOT_APPLICABLE")
        val earlier = file()
        val earlierPath = "$applications/$earlier:reviewRefusal"
        post(earlierPath, mapOf("reviewedOn" to "2025-06-01")).expectStatus().isOk
        post(earlierPath, refusal).expectStatus().isEqualTo(409)
        post("$root/bloodHorses:registerFoal", form()).expectStatus().isBadRequest
    }

    @Test
    fun `参照は同じ世界に限定し別世界の申込みや違反にはアクセスできない`() {
        val subject = "other-user"
        val other = provision(subject)
        val party = register("INDIVIDUAL", other, subject)
        val id = file()
        val path = "/api/worlds/$other/foalRegistrationApplications/$id"
        get(path, subject).expectStatus().isNotFound
        post("$path:reviewRefusal", review, subject).expectStatus().isNotFound
        post("/api/worlds/$other/bloodHorses:registerFoal", registration(id), subject)
            .expectStatus()
            .isEqualTo(422)
        post("/api/worlds/$other/breedingReportViolations", violation, subject)
            .expectStatus()
            .isEqualTo(422)
        post(applications, form() + ("ownerId" to party)).expectStatus().isEqualTo(422)
        post(applications, form() + ("agentId" to party)).expectStatus().isEqualTo(422)
    }

    @Test
    fun `申込日と生年月日と認定要件を検証し不正な判断は確定しない`() {
        post(applications, form() + ("appliedOn" to "2025-03-01")).expectStatus().isEqualTo(422)
        post(applications, form("2025-03-22")).expectStatus().isEqualTo(422)
        post(applications, form() + ("breeder" to " ")).expectStatus().isBadRequest
        post(violations, violation)
            .expectStatus()
            .isEqualTo(422)
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("unresolved-obligor")
        post(violations, violation + ("reason" to " ")).expectStatus().isBadRequest
        post(violations, violation + ("recognizedOn" to "2025-05-31")).expectStatus().isEqualTo(422)
        val id = file()
        val path = "$applications/$id:reviewRefusal"
        post(path, refusal - "reason").expectStatus().isBadRequest
        post(path, refusal - "decision").expectStatus().isBadRequest
        post(path, refusal + ("reason" to " ")).expectStatus().isBadRequest
        post(path, mapOf("reviewedOn" to "2025-05-31")).expectStatus().isEqualTo(422)
        get("$applications/$id")
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.review")
            .isEqualTo("PENDING")
    }

    @Test
    fun `別の母馬の違反も持込馬で照合し不拒否後の同一登録は一頭だけになる`() {
        recordOwner()
        post(violations, violation).expectStatus().isCreated
        val scope = WorldId(UUID.fromString(world))
        val seeder = StudbookSeeder(scope, inspections, horses, registrations, jdbc)
        val dam =
            seeder.seedHorse(
                BloodHorseFixture.bloodHorse(sex = Sex.FEMALE, registrationNumber = "2018103333"),
            )
        val broodmare =
            seeder.seedRegistration(BreedingFixture.breedingRegistration(dam, "B-2024-0003"))
        val record =
            BreedingFixture.overseasBreedingResult(
                    broodmare,
                    coveringDate = LocalDate.parse("2024-04-10"),
                )
                .recordFoaling(FoalingOutcome.LiveFoal(LocalDate.parse("2025-03-20")))
                .unwrap()
        results.save(scope, record).unwrap()
        val id = file(form() + ("breedingResultId" to record.id.value.toString()))
        val path = "$applications/$id:reviewRefusal"
        post(path, review).expectStatus().isEqualTo(422)
        post(path, decline)
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.violation.breedingResultId")
            .isEqualTo(result)
        repeat(2) {
            post("$root/bloodHorses:registerBroughtIn", registration(id))
                .expectStatus()
                .isCreated
                .expectBody()
                .jsonPath("$.origin.type")
                .isEqualTo("BROUGHT_IN")
        }
        assert(horses.count() == 4L)
    }

    @Test
    fun `同じ申込みへの同時登録で審査と馬を重複させない`() {
        val id = file()
        post("$applications/$id:reviewRefusal", review).expectStatus().isOk
        val barrier = java.util.concurrent.CyclicBarrier(2)
        val ids =
            java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor().use { pool ->
                List(2) {
                        pool.submit<String> {
                            barrier.await(10, java.util.concurrent.TimeUnit.SECONDS)
                            val body =
                                submit(id)
                                    .expectStatus()
                                    .isCreated
                                    .expectBody()
                                    .returnResult()
                                    .responseBody
                            JsonPath.read(String(body!!), "$.id")
                        }
                    }
                    .map { it.get(30, java.util.concurrent.TimeUnit.SECONDS) }
            }
        assert(ids.distinct().size == 1)
        assert(horses.count() == 3L)
        assert(inspections.count() == 3L)
    }

    @Test
    fun `出生当日の譲渡が後日届いても保存済みの母馬所有者と認定対象を変更しない`() {
        recordOwner()
        val id = file(key = "original")
        post(violations, violation).expectStatus().isCreated
        val buyer = register("ORGANIZATION")
        post(
                history,
                mapOf(
                    "ownerId" to buyer,
                    "effectiveOn" to "2025-03-20",
                    "reportedOn" to "2025-06-10",
                ),
            )
            .expectStatus()
            .isOk
        assert(file(key = "original") == id)
        post("$applications/$id:reviewRefusal", refusal + ("reviewedOn" to "2025-06-11"))
            .expectStatus()
            .isOk
        get("$applications/$id")
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.damOwnerAtBirthId")
            .isEqualTo(owner)
            .jsonPath("$.violation.liablePartyId")
            .isEqualTo(owner)
        val next = file(form() + ("appliedOn" to "2025-06-11"))
        get("$applications/$next")
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.damOwnerAtBirthId")
            .isEqualTo(buyer)
    }
}
