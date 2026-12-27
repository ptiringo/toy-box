package com.example.api.e2e

import com.example.api.support.PostgresContainerSupport
import com.example.api.support.TestJwt
import com.example.api.support.TestJwtDecoderConfiguration
import com.jayway.jsonpath.JsonPath
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.TestConstructor
import org.springframework.test.context.TestConstructor.AutowireMode
import org.springframework.test.web.servlet.client.RestTestClient

/**
 * 軽種馬 API のブラックボックス E2E。
 *
 * アプリを実 port で起動し（@SpringBootTest RANDOM_PORT）、Testcontainers PostgreSQL を
 * [PostgresContainerSupport] 経由で実配線したまま、[RestTestClient] で HTTP 越しに叩く（`JockeyApiE2eTest` と同型）。
 *
 * `/api` 配下は認証必須（ADR-0064）なので、各リクエストに Bearer トークンを載せる。`JwtDecoder` は [TestJwtDecoderConfiguration]
 * の HS256 実装に差し替え、実 JWKS を引かずに認証フィルタを本物のまま通す。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestJwtDecoderConfiguration::class)
@TestConstructor(autowireMode = AutowireMode.ALL)
class BloodHorseApiE2eTest(val restTestClient: RestTestClient) : PostgresContainerSupport() {

    private lateinit var worldId: String

    /**
     * ドメイン API は `/api/worlds/{worldId}/...` に居るため、各テストの前にアカウントと世界を用意して そのIDを控える（#705）。基底クラスの
     * TRUNCATE（@BeforeEach）は JUnit がスーパークラス側を先に走らせるため、 truncate → provision の順になる。
     */
    @BeforeEach
    fun provisionWorld() {
        worldId = restTestClient.provisionAndFirstWorldId()
    }

    @Test
    fun `存在しない ID の照会は 404 と RFC9457 problem+json を返す`() {
        val missingId = "00000000-0000-0000-0000-000000000000"
        restTestClient
            .get()
            .uri("/api/worlds/{worldId}/bloodHorses/{id}", worldId, missingId)
            .header(HttpHeaders.AUTHORIZATION, TestJwt.bearerToken())
            .exchange()
            .expectStatus()
            .isNotFound
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath("$.errorCode")
            .isEqualTo("horse-not-found")
            .jsonPath("$.status")
            .isEqualTo(404)
            .jsonPath("$.bloodHorseId")
            .isEqualTo(missingId)
    }

    @Test
    fun `軽種馬一覧の registrationNumber が登録時の番号を返す`() {
        val id = registerImportedHorse(sex = "FEMALE", registrationNumber = "E2E-LIST-001")

        restTestClient
            .get()
            .uri("/api/worlds/{worldId}/bloodHorses", worldId)
            .header(HttpHeaders.AUTHORIZATION, TestJwt.bearerToken())
            .exchange()
            .expectStatus()
            .isOk
            .expectBody()
            .jsonPath("$[0].id")
            .isEqualTo(id)
            .jsonPath("$[0].registrationNumber")
            .isEqualTo("E2E-LIST-001")
    }

    @Test
    fun `登録済みの父母と生年月日を指定しても繁殖成績を経ない直接登録は 405 になる`() {
        // 廃止前の入力契約を満たす申請で、直接登録経路が復活していないことを確かめる。
        val sireId = registerImportedHorse(sex = "MALE", registrationNumber = "E2E-SIRE-001")
        val damId = registerImportedHorse(sex = "FEMALE", registrationNumber = "E2E-DAM-001")

        restTestClient
            .post()
            .uri("/api/worlds/{worldId}/bloodHorses", worldId)
            .header(HttpHeaders.AUTHORIZATION, TestJwt.bearerToken())
            .contentType(MediaType.APPLICATION_JSON)
            .body(
                mapOf(
                    "sireId" to sireId,
                    "damId" to damId,
                    "sex" to "MALE",
                    "coatColor" to "BAY",
                    "breedType" to "THOROUGHBRED",
                    "dateOfBirth" to "2024-04-10",
                    "breeder" to "ノーザンファーム",
                    "microchipNumber" to "392140000000456",
                    "dnaParentage" to "CONSISTENT",
                    "registrationNumber" to "E2E-FOAL-001",
                ),
            )
            .exchange()
            .expectStatus()
            .isEqualTo(405)
    }

    private fun registerImportedHorse(sex: String, registrationNumber: String): String {
        val body =
            restTestClient
                .post()
                .uri("/api/worlds/{worldId}/bloodHorses:registerImported", worldId)
                .header(HttpHeaders.AUTHORIZATION, TestJwt.bearerToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                    mapOf(
                        "sex" to sex,
                        "coatColor" to "BAY",
                        "breedType" to "THOROUGHBRED",
                        "dateOfBirth" to "2015-03-20",
                        "breeder" to "Coolmore",
                        "microchipNumber" to "3921400000${if (sex == "MALE") "10001" else "10002"}",
                        "originCountry" to "アイルランド",
                        "landingDate" to "2020-09-01",
                        "registrationNumber" to registrationNumber,
                    ),
                )
                .exchange()
                .expectStatus()
                .isCreated
                .expectBody()
                .returnResult()
                .responseBody
        return JsonPath.read<String>(String(body!!), "$.id")
    }
}
