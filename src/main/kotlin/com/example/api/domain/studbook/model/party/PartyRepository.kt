package com.example.api.domain.studbook.model.party

import com.example.api.domain.shared.WorldId
import org.jmolecules.ddd.annotation.Repository

@Repository
interface PartyRepository {
    fun insert(worldId: WorldId, party: Party): Party

    fun findById(worldId: WorldId, id: PartyId): Party?
}
