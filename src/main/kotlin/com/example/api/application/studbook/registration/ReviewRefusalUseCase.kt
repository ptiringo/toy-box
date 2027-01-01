package com.example.api.application.studbook.registration

import com.example.api.domain.shared.Actor
import com.example.api.domain.shared.Command
import com.example.api.domain.studbook.model.registration.BlankReviewReason
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplication
import com.example.api.domain.studbook.model.registration.FoalRegistrationApplicationRepository
import com.example.api.domain.studbook.model.registration.RefusalDecision
import com.example.api.domain.studbook.model.registration.RefusalReview
import com.example.api.domain.studbook.model.registration.RegistrationApplicationId
import com.example.api.domain.studbook.model.registration.ReviewReason
import com.github.michaelbull.result.Result
import com.github.michaelbull.result.binding
import com.github.michaelbull.result.mapError
import com.github.michaelbull.result.toResultOr
import java.time.LocalDate
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

enum class RefusalChoice {
    REFUSE,
    DECLINE_TO_REFUSE,
}

data class ReviewRefusalCommand(
    val applicationId: UUID,
    val reviewedOn: LocalDate,
    val decision: RefusalChoice?,
    val reason: String?,
)

@Service
class ReviewRefusalUseCase(private val applications: FoalRegistrationApplicationRepository) {
    @Transactional
    operator fun invoke(
        actor: Actor,
        command: Command<ReviewRefusalCommand>,
    ): Result<FoalRegistrationApplication, RegistrationError> = binding {
        val input = command.payload
        val application =
            applications
                .findForUpdate(actor.worldId, RegistrationApplicationId(input.applicationId))
                .toResultOr { RegistrationError.NotFound }
                .bind()
        val decision = input.decision().bind()
        // 確定済みの判断は後から認定が増えても差し替えない。
        val same =
            when (val review = application.review) {
                RefusalReview.Pending -> false
                is RefusalReview.NotApplicable ->
                    review.reviewedOn == input.reviewedOn && decision == null
                is RefusalReview.Decided ->
                    review.reviewedOn == input.reviewedOn && decision == review.decision
            }
        if (same) return@binding application
        val violation =
            applications.latestViolation(actor.worldId, application.applicantId, input.reviewedOn)
        val reviewed =
            application
                .reviewRefusal(input.reviewedOn, violation, decision)
                .mapError { RegistrationError.Review(it) }
                .bind()
        applications.saveReview(actor.worldId, reviewed)
        reviewed
    }

    private fun ReviewRefusalCommand.decision(): Result<RefusalDecision?, RegistrationError> =
        binding {
            if (decision == null && reason == null) return@binding null
            val choice = decision.toResultOr { RegistrationError.InvalidDecision }.bind()
            val text = reason.toResultOr { RegistrationError.InvalidDecision }.bind()
            val rationale =
                ReviewReason.create(text)
                    .mapError { _: BlankReviewReason -> RegistrationError.InvalidReason }
                    .bind()
            when (choice) {
                RefusalChoice.REFUSE -> RefusalDecision.Refuse(rationale)
                RefusalChoice.DECLINE_TO_REFUSE -> RefusalDecision.DeclineToRefuse(rationale)
            }
        }
}
