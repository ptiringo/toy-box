package com.example.api.application.studbook.party

import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.domain.studbook.model.party.PartyKind
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.toResultOr
import java.util.UUID
import org.jmolecules.architecture.cqrs.QueryModel
import org.springframework.stereotype.Service

data class GetPartyQuery(val id: UUID)

data class PartyNotFound(val id: UUID)

@QueryModel data class PartyView(val id: UUID, val kind: PartyKind, val name: String)

interface PartyQueries {
    fun findById(worldId: WorldId, id: PartyId): PartyView?
}

@Service
class GetPartyUseCase(private val parties: PartyQueries) {
    operator fun invoke(actor: Actor, query: GetPartyQuery): Result<PartyView, PartyNotFound> =
        parties.findById(actor.worldId, PartyId(query.id)).toResultOr { PartyNotFound(query.id) }
}
