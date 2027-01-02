package com.example.api.infrastructure.studbook.party

import com.example.api.application.studbook.party.PartyQueries
import com.example.api.application.studbook.party.PartyView
import com.example.api.domain.shared.WorldId
import com.example.api.domain.studbook.model.party.Party
import com.example.api.domain.studbook.model.party.PartyId
import com.example.api.domain.studbook.model.party.PartyKind
import com.example.api.domain.studbook.model.party.PartyName
import com.example.api.domain.studbook.model.party.PartyRepository
import com.example.api.infrastructure.shared.orThrow
import java.util.UUID
import org.springframework.data.annotation.Id
import org.springframework.data.annotation.Version
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Table(schema = "studbook", name = "party")
data class PartyRow(
    @Id val id: UUID,
    val worldId: UUID,
    val kind: String,
    val name: String,
    @Version val version: Long? = null,
)

interface PartySpringDataRepository : CrudRepository<PartyRow, UUID> {
    fun findByWorldIdAndId(worldId: UUID, id: UUID): PartyRow?
}

@Repository
class JdbcPartyRepository(private val rows: PartySpringDataRepository) : PartyRepository {
    override fun insert(worldId: WorldId, party: Party): Party =
        rows
            .save(PartyRow(party.id.value, worldId.value, party.kind.name, party.name.value))
            .toDomain()

    override fun findById(worldId: WorldId, id: PartyId): Party? =
        rows.findByWorldIdAndId(worldId.value, id.value)?.toDomain()

    private fun PartyRow.toDomain() =
        Party.reconstitute(
            PartyId(id),
            PartyKind.valueOf(kind),
            PartyName.create(name).orThrow(),
            checkNotNull(version),
        )
}

@Repository
class JdbcPartyQueries(private val rows: PartySpringDataRepository) : PartyQueries {
    override fun findById(worldId: WorldId, id: PartyId): PartyView? =
        rows.findByWorldIdAndId(worldId.value, id.value)?.let {
            PartyView(it.id, PartyKind.valueOf(it.kind), it.name)
        }
}
