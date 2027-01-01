package com.example.api.controller.horse

import com.example.api.application.studbook.horse.GetBloodHorseQuery
import com.example.api.application.studbook.horse.GetBloodHorseUseCase
import com.example.api.application.studbook.horse.ListBloodHorsesUseCase
import com.example.api.application.studbook.horse.NameHorseUseCase
import com.example.api.application.studbook.horse.RegisterBroughtInFoalUseCase
import com.example.api.application.studbook.horse.RegisterCarriedOverHorseUseCase
import com.example.api.application.studbook.horse.RegisterFoalUseCase
import com.example.api.application.studbook.horse.RegisterImportedHorseUseCase
import com.example.api.controller.CurrentActor
import com.example.api.controller.horse.problem.toProblemDetail
import com.example.api.controller.horse.request.RegisterBroughtInFoalRequest
import com.example.api.controller.horse.request.RegisterCarriedOverHorseRequest
import com.example.api.controller.horse.request.RegisterFoalRequest
import com.example.api.controller.horse.request.RegisterHorseNameRequest
import com.example.api.controller.horse.request.RegisterImportedHorseRequest
import com.example.api.controller.horse.request.toCommand
import com.example.api.controller.orThrowProblem
import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.github.michaelbull.result.mapError
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.parameters.RequestBody as OperationRequestBody
import io.swagger.v3.oas.annotations.responses.ApiResponse
import java.time.Clock
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * 軽種馬リソースの HTTP アダプター。
 *
 * 軽種馬の一覧・詳細取得と馬名登録（`:registerName`）を提供する。 産駒は分娩結果を記録した繁殖成績から登録する。国内種付は `:registerFoal`、海外種付（持込馬）は
 * `:registerBroughtIn` を使う。 父母不明の輸入馬は `:registerImported`、先行する登録原簿に血統登録済みの馬の移行は
 * `:registerCarriedOver` で扱う。
 *
 * 世界スコープ（`/api/worlds/{worldId}/...`、ADR-0067）配下に居る。ハンドラの `worldId` は OpenAPI に path parameter
 * を出すための宣言で、値の解決は `ActorArgumentResolver` がパスから行う。
 */
@RestController
class BloodHorseController(
    private val registerImportedHorse: RegisterImportedHorseUseCase,
    private val registerCarriedOverHorse: RegisterCarriedOverHorseUseCase,
    private val registerFoalUseCase: RegisterFoalUseCase,
    private val registerBroughtInFoal: RegisterBroughtInFoalUseCase,
    private val nameHorse: NameHorseUseCase,
    private val listBloodHorses: ListBloodHorsesUseCase,
    private val getBloodHorse: GetBloodHorseUseCase,
    private val clock: Clock,
) {
    @Operation(
        operationId = "listBloodHorses",
        summary = "軽種馬の一覧を取得する",
        description = "登録済みの軽種馬を id 昇順（登録順）でサマリ表現の配列として返す。該当が無ければ空配列を返す。",
        tags = ["BloodHorse"],
        responses =
            [
                ApiResponse(
                    responseCode = "200",
                    description = "軽種馬サマリの一覧（該当なしは空配列）",
                    content =
                        [
                            Content(
                                array =
                                    ArraySchema(
                                        schema =
                                            Schema(
                                                implementation = BloodHorseSummaryResponse::class,
                                            ),
                                    ),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
            ],
    )
    @GetMapping("/api/worlds/{worldId}/bloodHorses")
    fun list(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
    ): List<BloodHorseSummaryResponse> = listBloodHorses(actor).map { it.toSummaryResponse() }

    @Operation(
        operationId = "getBloodHorse",
        summary = "軽種馬を ID で取得する",
        description =
            "指定された ID の軽種馬を、マイクロチップ番号と出自を含むリソース表現で返す。存在しない場合は RFC 9457 形式の problem+json を 404 で返す。",
        tags = ["BloodHorse"],
        responses =
            [
                ApiResponse(
                    responseCode = "200",
                    description = "軽種馬リソースの表現",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = BloodHorseResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "404",
                    description = "指定 ID の軽種馬が存在しない",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
            ],
    )
    @GetMapping("/api/worlds/{worldId}/bloodHorses/{id}")
    fun get(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @Parameter(description = "取得する軽種馬の生 UUID") @PathVariable id: UUID,
    ): BloodHorseResponse =
        getBloodHorse(actor, GetBloodHorseQuery(id))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        summary = "父母不明の輸入馬を血統登録する",
        description =
            "父母が当システムに存在しない輸入馬・基礎輸入馬を、原産国・揚陸日とともに血統登録し、誕生した軽種馬を返す。" +
                "業務ルール違反時は RFC 9457 形式の problem+json を返す。",
        tags = ["BloodHorse"],
        responses =
            [
                ApiResponse(
                    responseCode = "201",
                    description = "血統登録成功（登録された軽種馬リソースを返す）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = BloodHorseResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "入力値が不正（登録番号・マイクロチップ・生産者・原産国など）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
            ],
    )
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/api/worlds/{worldId}/bloodHorses:registerImported")
    fun registerImported(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @OperationRequestBody(description = "血統登録する輸入馬・基礎輸入馬の登録申請フォーム")
        @RequestBody
        request: RegisterImportedHorseRequest,
    ): BloodHorseResponse =
        registerImportedHorse(actor, Command.now(request.toCommand(), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        summary = "既登録馬を移行取り込みで血統登録する",
        description =
            "先行する登録原簿に血統登録済みの馬（内国産の基礎繁殖馬など）を、システム境界の移行経路として取り込む。" +
                "JAIRS の登録手続ではないため父母・原産国・揚陸日を受け取らない。業務ルール違反時は RFC 9457 形式の problem+json を返す。",
        tags = ["BloodHorse"],
        responses =
            [
                ApiResponse(
                    responseCode = "201",
                    description = "血統登録成功（登録された軽種馬リソースを返す）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = BloodHorseResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "入力値が不正（登録番号・マイクロチップ・生産者など）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
            ],
    )
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/api/worlds/{worldId}/bloodHorses:registerCarriedOver")
    fun registerCarriedOver(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @OperationRequestBody(description = "移行取り込みで血統登録する馬の入力")
        @RequestBody
        request: RegisterCarriedOverHorseRequest,
    ): BloodHorseResponse =
        registerCarriedOverHorse(actor, Command.now(request.toCommand(), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        summary = "国内種付の産駒を血統登録する",
        description =
            "国内種付の繁殖成績に生産として報告された産駒を血統登録し、登録した軽種馬を返す。" +
                "非該当または不拒否の申込書に基づき通常審査を行う。" +
                "業務ルール違反時は RFC 9457 形式の problem+json を返す。",
        tags = ["BloodHorse"],
        responses =
            [
                ApiResponse(
                    responseCode = "201",
                    description = "血統登録成功（登録された軽種馬リソースを返す）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = BloodHorseResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "入力値が不正（登録番号・マイクロチップなど）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "409",
                    description =
                        "申込みが未判断・拒否・別内容で登録済み、" +
                            "血統登録番号が既に他の軽種馬に採番済み（registration-number-already-taken）、" +
                            "または繁殖成績から登録できる頭数（双子なら 2 頭・そうでなければ 1 頭）を超えた（foal-limit-reached）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "422",
                    description =
                        "申込み・繁殖成績・繁殖登録・父母が存在しない、海外種付である（not-domestic-covering）、" +
                            "分娩結果が生産でない、または親子判定・品種・毛色などの前提条件を満たさない",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
            ],
    )
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/api/worlds/{worldId}/bloodHorses:registerFoal")
    fun registerFoal(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @OperationRequestBody(description = "国内種付の産駒の血統登録申請")
        @RequestBody
        request: RegisterFoalRequest,
    ): BloodHorseResponse =
        registerFoalUseCase(actor, Command.now(request.toCommand(), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        summary = "持込馬を血統登録する",
        description =
            "海外種付の繁殖成績に生産として報告された産駒を、持込馬として血統登録し、誕生した軽種馬を返す。" +
                "非該当または不拒否の申込書に基づき通常審査を行う。" +
                "業務ルール違反時は RFC 9457 形式の problem+json を返す。",
        tags = ["BloodHorse"],
        responses =
            [
                ApiResponse(
                    responseCode = "201",
                    description = "血統登録成功（登録された軽種馬リソースを返す）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = BloodHorseResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "入力値が不正（登録番号・マイクロチップなど）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "409",
                    description =
                        "申込みが未判断・拒否・別内容で登録済み、" +
                            "血統登録番号が既に他の軽種馬に採番済み（registration-number-already-taken）、" +
                            "または繁殖成績から登録できる頭数（双子なら 2 頭・そうでなければ 1 頭）を超えた（foal-limit-reached）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "422",
                    description =
                        "申込み・繁殖成績・繁殖登録・母が存在しない、種付が海外種付でない、分娩結果が生産でない、" +
                            "または母が雌でない・品種や毛色が整合しないなどの前提条件を満たさない",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
            ],
    )
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/api/worlds/{worldId}/bloodHorses:registerBroughtIn")
    fun registerBroughtIn(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @OperationRequestBody(description = "血統登録する持込馬の登録申請フォーム")
        @RequestBody
        request: RegisterBroughtInFoalRequest,
    ): BloodHorseResponse =
        registerBroughtInFoal(actor, Command.now(request.toCommand(), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        summary = "軽種馬に馬名を登録する",
        description = "血統登録済みの軽種馬に馬名を付与する。二重命名や対象不在などの業務ルール違反時は RFC 9457 形式の problem+json を返す。",
        tags = ["BloodHorse"],
        responses =
            [
                ApiResponse(
                    responseCode = "200",
                    description = "馬名登録成功（更新後の軽種馬リソースを返す）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = BloodHorseResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "馬名が不正（カタカナ2〜9文字でない）",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "404",
                    description = "命名対象の軽種馬が存在しない",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "409",
                    description = "対象が既に命名済み（二重命名）、または他の更新と競合した",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = ProblemDetail::class),
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            ),
                        ],
                ),
            ],
    )
    @ResponseStatus(HttpStatus.OK)
    @PostMapping("/api/worlds/{worldId}/bloodHorses/{bloodHorseId}:registerName")
    fun registerName(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @Parameter(description = "馬名を登録する軽種馬の生 UUID") @PathVariable bloodHorseId: UUID,
        @OperationRequestBody(description = "馬名") @RequestBody request: RegisterHorseNameRequest,
    ): BloodHorseResponse =
        nameHorse(actor, Command.now(request.toCommand(bloodHorseId), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()
}
