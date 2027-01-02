package com.example.api.controller.party

import com.example.api.application.studbook.party.GetPartyQuery
import com.example.api.application.studbook.party.GetPartyUseCase
import com.example.api.application.studbook.party.RegisterPartyUseCase
import com.example.api.controller.CurrentActor
import com.example.api.controller.orThrowProblem
import com.example.api.controller.party.problem.toProblemDetail
import com.example.api.controller.party.request.RegisterPartyRequest
import com.example.api.controller.party.request.toCommand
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
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class PartyController(
    private val getParty: GetPartyUseCase,
    private val registerParty: RegisterPartyUseCase,
    private val clock: Clock,
) {
    @Operation(
        operationId = "getParty",
        summary = "当事者を取得する",
        description = "世界内の当事者を ID で取得する。",
        tags = ["Party"],
        responses =
            [
                ApiResponse(
                    responseCode = "200",
                    description = "当事者",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = PartyResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "404",
                    description = "当事者が存在しない",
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
    @GetMapping("/api/worlds/{worldId}/parties/{id}")
    fun get(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @Parameter(description = "当事者ID") @PathVariable id: UUID,
    ): PartyResponse =
        getParty(actor, GetPartyQuery(id))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()

    @Operation(
        operationId = "registerParty",
        summary = "当事者を登録する",
        description = "届出上の個人・法人を登録する。同名でも別の当事者として扱う。",
        tags = ["Party"],
        responses =
            [
                ApiResponse(
                    responseCode = "201",
                    description = "当事者",
                    content =
                        [
                            Content(
                                schema = Schema(implementation = PartyResponse::class),
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                            ),
                        ],
                ),
                ApiResponse(
                    responseCode = "400",
                    description = "氏名・名称や区分が不正",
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
    @PostMapping("/api/worlds/{worldId}/parties")
    fun register(
        @Parameter(description = "操作対象の世界のID") @PathVariable worldId: UUID,
        @Parameter(hidden = true) @CurrentActor actor: Actor,
        @OperationRequestBody(description = "当事者の区分と氏名・名称")
        @RequestBody
        request: RegisterPartyRequest,
    ): PartyResponse =
        registerParty(actor, Command.now(request.toCommand(), clock))
            .mapError { it.toProblemDetail() }
            .orThrowProblem()
            .toResponse()
}
