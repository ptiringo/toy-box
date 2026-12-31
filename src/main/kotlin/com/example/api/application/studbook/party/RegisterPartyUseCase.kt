package com.example.api.application.studbook.party

import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.studbook.model.party.BlankPartyName
import com.example.api.domain.studbook.model.party.Party
import com.example.api.domain.studbook.model.party.PartyKind
import com.example.api.domain.studbook.model.party.PartyName
import com.example.api.domain.studbook.model.party.PartyRepository
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.map
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class RegisterPartyCommand(val kind: PartyKind, val name: String)

@Service
class RegisterPartyUseCase(private val parties: PartyRepository) {
    @Transactional
    operator fun invoke(
        actor: Actor,
        command: Command<RegisterPartyCommand>,
    ): Result<Party, BlankPartyName> =
        PartyName.create(command.payload.name).map { name ->
            parties.insert(actor.worldId, Party.register(command.payload.kind, name))
        }
}
