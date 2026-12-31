package com.example.api.controller.ownership

import com.example.api.application.studbook.ownership.GetHorseOwnershipHistoryQuery
import com.example.api.application.studbook.ownership.GetHorseOwnershipHistoryUseCase
import com.example.api.application.studbook.ownership.RecordOwnershipUseCase
import com.example.api.controller.CurrentActor
import com.example.api.controller.horse.problem.toProblemDetail
import com.example.api.controller.orThrowProblem
import com.example.api.controller.ownership.problem.toProblemDetail
import com.example.api.controller.ownership.request.RecordOwnershipRequest
import com.example.api.controller.ownership.request.toCommand
import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.github.michaelbull.result.mapError
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.parameters.RequestBody as OperationRequestBody
import io.swagger.v3.oas.annotations.responses.ApiResponse
import java.time.Clock
import java.util.UUID
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class HorseOwnershipHistoryController(
    private val getHorseOwnershipHistory: GetHorseOwnershipHistoryUseCase,
    private val recordOwnership: RecordOwnershipUseCase,
    private val clock: Clock,
) {
    @Operation(
        operationId = "getHorseOwnershipHistory",
        summary = "登録馬の所有履歴を取得する",
        description = "所有開始日順に返す。登録馬に届出がない場合は空の履歴を返す。",
        tags = ["HorseOwnershipHistory"],
        responses =
            [
                ApiResponse(
                    responseCode = "200",
                    description = "所有履歴",
                    content =
                        [
                            Content(
                                schema =
                                    Schema(implementation = HorseOwnershipHistoryResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "404",
                    description = "馬が存在しない",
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
    @GetMapping("/api/worlds/{worldId}/bloodHorses/{bloodHorseId}/ownershipHistory")
    fun get(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @Parameter(description = "軽種馬ID") @PathVariable bloodHorseId: UUID,
    ): HorseOwnershipHistoryResponse =
        getHorseOwnershipHistory(actor, GetHorseOwnershipHistoryQuery(bloodHorseId))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        operationId = "recordOwnership",
        summary = "確認済みの所有記録を追記する",
        description = "所有開始日と届出日を分けて記録する。同一内容の再送では履歴を増やさない。",
        tags = ["HorseOwnershipHistory"],
        responses =
            [
                ApiResponse(
                    responseCode = "200",
                    description = "所有履歴",
                    content =
                        [
                            Content(
                                schema =
                                    Schema(implementation = HorseOwnershipHistoryResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "所有開始日より前の届出など入力が不正",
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
                    description = "馬が存在しない",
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
                    description = "同じ所有開始日に異なる記録がある",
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
                    description = "所有者が存在しない",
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
    @PostMapping("/api/worlds/{worldId}/bloodHorses/{bloodHorseId}/ownershipHistory:record")
    fun record(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @Parameter(description = "軽種馬ID") @PathVariable bloodHorseId: UUID,
        @OperationRequestBody(description = "確認済みの所有記録")
        @RequestBody
        request: RecordOwnershipRequest,
    ): HorseOwnershipHistoryResponse =
        recordOwnership(actor, Command.now(request.toCommand(bloodHorseId), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()
}
