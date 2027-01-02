package com.example.api.application.studbook.registration

import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.studbook.model.registration.BlankReviewReason
import com.example.api.domain.studbook.model.registration.BreedingReportBreach
import com.example.api.domain.studbook.model.registration.BreedingReportViolation
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplicationRepository
import com.example.api.domain.studbook.model.registration.ReviewReason
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.binding
import com.github.michaelbull.result.mapError
import java.time.LocalDate
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class RecognizeBreedingReportViolationCommand(
    val breedingResultId: UUID,
    val breach: BreedingReportBreach,
    val recognizedOn: LocalDate,
    val reason: String,
)

@Service
class RecognizeBreedingReportViolationUseCase(
    private val applications: FoalRegistrationApplicationRepository,
    private val reports: BreedingReportContextLoader,
) {
    @Transactional
    operator fun invoke(
        actor: Actor,
        command: Command<RecognizeBreedingReportViolationCommand>,
    ): Result<BreedingReportViolation, RegistrationError> = binding {
        val input = command.payload
        val reason =
            ReviewReason.create(input.reason)
                .mapError { _: BlankReviewReason -> RegistrationError.InvalidReason }
                .bind()
        val (result, broodmare, history) =
            reports.load(actor.worldId, input.breedingResultId).bind()
        val violation =
            BreedingReportViolation.recognize(
                    result,
                    broodmare,
                    history,
                    input.breach,
                    input.recognizedOn,
                    reason,
                )
                .mapError { RegistrationError.Recognition(it) }
                .bind()
        val previous = applications.recordViolation(actor.worldId, violation)
        if (previous != violation) Err(RegistrationError.AlreadyRecognized).bind()
        previous
    }
}
