package com.example.api.controller.ownership

import com.example.api.domain.shared.WorldId
import com.example.api.infrastructure.studbook.StudbookSeeder
import com.example.api.infrastructure.studbook.breeding.BreedingRegistrationSpringDataRepository
import com.example.api.infrastructure.studbook.horse.BloodHorseSpringDataRepository
import com.example.api.infrastructure.studbook.inspection.HorseInspectionSpringDataRepository
import com.example.api.support.PostgresContainerSupport
import com.example.api.support.TestJwt
import com.example.api.support.TestJwtDecoderConfiguration
import com.jayway.jsonpath.JsonPath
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
class OwnershipApiTest(
    private val http: RestTestClient,
    private val inspections: HorseInspectionSpringDataRepository,
    private val horses: BloodHorseSpringDataRepository,
    private val registrations: BreedingRegistrationSpringDataRepository,
    private val jdbc: JdbcClient,
) : PostgresContainerSupport() {
    private lateinit var world: String
    private lateinit var history: String
    private val token = TestJwt.bearerToken()

    @BeforeEach
    fun setUp() {
        world = provision(token)
        val seeder =
            StudbookSeeder(
                WorldId(UUID.fromString(world)),
                inspections,
                horses,
                registrations,
                jdbc,
            )
        history = "/api/worlds/$world/bloodHorses/${seeder.seedHorseRow()}/ownershipHistory"
    }

    private fun provision(bearer: String): String {
        http
            .post()
            .uri("/api/me:provision")
            .header(HttpHeaders.AUTHORIZATION, bearer)
            .exchange()
            .expectStatus()
            .is2xxSuccessful
        val body =
            get("/api/worlds", bearer).expectStatus().isOk.expectBody().returnResult().responseBody
        return JsonPath.read(String(body!!), "$[0].id")
    }

    private fun get(path: String, bearer: String = token) =
        http.get().uri(path).header(HttpHeaders.AUTHORIZATION, bearer).exchange()

    private fun post(path: String, data: Map<String, String>, bearer: String = token) =
        http
            .post()
            .uri(path)
            .header(HttpHeaders.AUTHORIZATION, bearer)
            .contentType(MediaType.APPLICATION_JSON)
            .body(data)
            .exchange()

    private fun register(kind: String, scope: String = world, bearer: String = token): String {
        val body =
            post(
                    "/api/worlds/$scope/parties",
                    mapOf("kind" to kind, "name" to "  青葉  "),
                    bearer,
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

    private fun entry(owner: String, reported: String = "2025-06-10") =
        mapOf(
            "ownerId" to owner,
            "effectiveOn" to "2025-05-31",
            "reportedOn" to reported,
        )

    @Test
    fun `当事者を区分とIDで読み戻し空白だけの名称は受け付けない`() {
        val parties = "/api/worlds/$world/parties"
        val person = register("INDIVIDUAL")
        val company = register("ORGANIZATION")
        assert(person != company)
        get("$parties/$company")
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.id")
            .isEqualTo(company)
            .jsonPath("$.kind")
            .isEqualTo("ORGANIZATION")
            .jsonPath("$.name")
            .isEqualTo("青葉")
        post(parties, mapOf("kind" to "INDIVIDUAL", "name" to "  "))
            .expectStatus()
            .isBadRequest
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("blank-party-name")
    }

    @Test
    fun `履歴なしから同一内容の再送と同日の異なる届出を区別する`() {
        val person = register("INDIVIDUAL")
        val company = register("ORGANIZATION")
        get(history).expectStatus().isOk.expectBody().jsonPath("$.records").isEmpty
        repeat(2) {
            post("$history:record", entry(person))
                .expectStatus()
                .isOk
                .expectBody()
                .jsonPath("$.records.length()")
                .isEqualTo(1)
                .jsonPath("$.records[0].ownerId")
                .isEqualTo(person)
        }
        post("$history:record", entry(company))
            .expectStatus()
            .isEqualTo(409)
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("conflicting-ownership")
        post("$history:record", entry(company, "2025-05-30"))
            .expectStatus()
            .isBadRequest
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("report-before-ownership")
        get(history)
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$.records.length()")
            .isEqualTo(1)
            .jsonPath("$.records[0].ownerId")
            .isEqualTo(person)
            .jsonPath("$.records[0].effectiveOn")
            .isEqualTo("2025-05-31")
            .jsonPath("$.records[0].reportedOn")
            .isEqualTo("2025-06-10")
    }

    @Test
    fun `別世界の当事者や馬を参照できずパスの不在と本文の参照先不在を区別する`() {
        val otherToken = TestJwt.bearerToken("other-user")
        val other = provision(otherToken)
        val owner = register("INDIVIDUAL", other, otherToken)
        get("/api/worlds/$world/parties/$owner")
            .expectStatus()
            .isNotFound
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("party-not-found")
        post("$history:record", entry(owner))
            .expectStatus()
            .isEqualTo(422)
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("owner-not-found")
        val wrongWorld = history.replace(world, other)
        get(wrongWorld, otherToken)
            .expectStatus()
            .isNotFound
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("horse-not-found")
        post("$wrongWorld:record", entry(owner), otherToken)
            .expectStatus()
            .isNotFound
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("horse-not-found")
        get(history).expectStatus().isOk.expectBody().jsonPath("$.records").isEmpty
    }
}
