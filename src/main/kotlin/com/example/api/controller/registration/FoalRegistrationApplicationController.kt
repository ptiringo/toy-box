package com.example.api.controller.registration

import com.example.api.application.studbook.registration.ApplyForFoalRegistrationUseCase
import com.example.api.application.studbook.registration.GetFoalRegistrationApplicationQuery
import com.example.api.application.studbook.registration.GetFoalRegistrationApplicationUseCase
import com.example.api.application.studbook.registration.RecognizeBreedingReportViolationUseCase
import com.example.api.application.studbook.registration.ReviewRefusalUseCase
import com.example.api.controller.CurrentActor
import com.example.api.controller.RequestFingerprint
import com.example.api.controller.orThrowProblem
import com.example.api.controller.registration.problem.toProblemDetail
import com.example.api.controller.registration.request.ApplyForFoalRegistrationRequest
import com.example.api.controller.registration.request.RecognizeBreedingReportViolationRequest
import com.example.api.controller.registration.request.ReviewRefusalRequest
import com.example.api.controller.registration.request.toCommand
import com.example.api.controller.shared.problem.toProblemDetail
import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.shared.Idempotency
import com.github.michaelbull.result.mapError
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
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
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class FoalRegistrationApplicationController(
    private val apply: ApplyForFoalRegistrationUseCase,
    private val recognizeBreedingReportViolationUseCase: RecognizeBreedingReportViolationUseCase,
    private val reviewRefusalUseCase: ReviewRefusalUseCase,
    private val getFoalRegistrationApplicationUseCase: GetFoalRegistrationApplicationUseCase,
    private val fingerprint: RequestFingerprint,
    private val clock: Clock,
) {

    @Operation(
        operationId = "applyForFoalRegistration",
        summary = "産駒の血統登録を申し込む",
        description = "国内種付と持込馬に共通の申込書を記録する。代理人がいる場合も申込者は産駒の所有者。",
        tags = ["FoalRegistrationApplication"],
        responses =
            [
                ApiResponse(
                    responseCode = "201",
                    description = "作成したリソース",
                    content =
                        [
                            Content(
                                schema =
                                    Schema(
                                        implementation = FoalRegistrationApplicationResponse::class,
                                    ),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "入力形式または必須項目が不正",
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
                    description = "参照先が存在しない、または業務上の要件を満たさない",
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
    @PostMapping("/api/worlds/{worldId}/foalRegistrationApplications")
    @ResponseStatus(HttpStatus.CREATED)
    fun applyForFoalRegistration(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @OperationRequestBody(description = "申込時の産駒所有者と産駒の申告内容")
        @RequestBody
        request: ApplyForFoalRegistrationRequest,
        @Parameter(description = "再送を識別するキー。再申込みでは新しいキーを使う。")
        @RequestHeader(name = "Idempotency-Key", required = false)
        idempotencyKey: String?,
    ): FoalRegistrationApplicationResponse {
        val key = idempotencyKey?.let {
            Idempotency.create(it, fingerprint.of(request))
                .mapError { error -> error.toProblemDetail() }
                .orThrowProblem()
        }
        return apply(actor, Command.now(request.toCommand(), clock, key))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()
    }

    @Operation(
        operationId = "getFoalRegistrationApplication",
        summary = "血統登録申込みを取得する",
        description = "申込時点の内容、拒否判断の根拠・理由、登録済みなら登録馬IDを返す。",
        tags = ["FoalRegistrationApplication"],
        responses =
            [
                ApiResponse(
                    responseCode = "200",
                    description = "判断結果を含む申込内容",
                    content =
                        [
                            Content(
                                schema =
                                    Schema(
                                        implementation = FoalRegistrationApplicationResponse::class,
                                    ),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "404",
                    description = "申込みが存在しない",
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
    @GetMapping("/api/worlds/{worldId}/foalRegistrationApplications/{id}")
    fun getFoalRegistrationApplication(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @Parameter(description = "申込ID") @PathVariable id: UUID,
    ): FoalRegistrationApplicationResponse =
        getFoalRegistrationApplicationUseCase(actor, GetFoalRegistrationApplicationQuery(id))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        operationId = "reviewRefusal",
        summary = "登録拒否の判断を確定する",
        description = "判断日までの申込者本人の最新の違反認定を照合する。該当時のみ判断と理由が必要。" + "拒否も判断結果として返し、通常審査には進めない。",
        tags = ["FoalRegistrationApplication"],
        responses =
            [
                ApiResponse(
                    responseCode = "200",
                    description = "判断結果を含む申込内容",
                    content =
                        [
                            Content(
                                schema =
                                    Schema(
                                        implementation = FoalRegistrationApplicationResponse::class,
                                    ),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "入力形式または必須項目が不正",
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
                    description = "申込みが存在しない",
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
                    description = "確定済みの記録と矛盾する",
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
                    description = "参照先が存在しない、または業務上の要件を満たさない",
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
    @PostMapping("/api/worlds/{worldId}/foalRegistrationApplications/{id}:reviewRefusal")
    fun reviewRefusal(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @Parameter(description = "申込ID") @PathVariable id: UUID,
        @OperationRequestBody(description = "判断日と、違反認定に該当する場合の裁量判断と理由")
        @RequestBody
        request: ReviewRefusalRequest,
    ): FoalRegistrationApplicationResponse =
        reviewRefusalUseCase(actor, Command.now(request.toCommand(id), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        operationId = "recognizeBreedingReportViolation",
        summary = "繁殖成績報告義務の違反を認定する",
        description = "認定日までの母馬の所有履歴から義務者を特定し、繁殖成績ごとに認定を記録する。",
        tags = ["BreedingReportViolation"],
        responses =
            [
                ApiResponse(
                    responseCode = "201",
                    description = "作成したリソース",
                    content =
                        [
                            Content(
                                schema =
                                    Schema(implementation = BreedingReportViolationResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "入力形式または必須項目が不正",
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
                    description = "確定済みの記録と矛盾する",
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
                    description = "参照先が存在しない、または業務上の要件を満たさない",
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
    @PostMapping("/api/worlds/{worldId}/breedingReportViolations")
    @ResponseStatus(HttpStatus.CREATED)
    fun recognizeBreedingReportViolation(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @OperationRequestBody(description = "年次繁殖成績に対する違反の区分、認定日と理由")
        @RequestBody
        request: RecognizeBreedingReportViolationRequest,
    ): BreedingReportViolationResponse =
        recognizeBreedingReportViolationUseCase(actor, Command.now(request.toCommand(), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()
}
