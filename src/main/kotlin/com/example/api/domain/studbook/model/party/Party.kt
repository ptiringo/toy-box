package com.example.api.domain.studbook.model.party

import com.example.api.domain.shared.Entity
import com.example.api.domain.shared.createNonBlank
import com.example.api.domain.shared.generateId
import com.github.michaelbull.result.Result
import org.jmolecules.ddd.annotation.AggregateRoot
import org.jmolecules.ddd.annotation.Identity
import org.jmolecules.ddd.annotation.ValueObject

enum class PartyKind {
    INDIVIDUAL,
    ORGANIZATION,
}

data object BlankPartyName

@ValueObject
@JvmInline
value class PartyName private constructor(val value: String) {
    companion object {
        fun create(raw: String): Result<PartyName, BlankPartyName> =
            createNonBlank(raw, BlankPartyName, ::PartyName)
    }
}

/** 届出上の個人・法人。同じ氏名・名称であっても異なる当事者を同一視しない。 */
@AggregateRoot
class Party
private constructor(
    @field:Identity override val id: PartyId,
    val kind: PartyKind,
    val name: PartyName,
    override val version: Long?,
) : Entity<PartyId>() {
    companion object {
        fun register(kind: PartyKind, name: PartyName): Party =
            Party(PartyId(generateId()), kind, name, null)

        fun reconstitute(id: PartyId, kind: PartyKind, name: PartyName, version: Long): Party =
            Party(id, kind, name, version)
    }
}
