package com.example.api.application.studbook.registration

import com.example.api.domain.studbook.model.registration.ApplyForRegistrationError
import com.example.api.domain.studbook.model.registration.RecognizeViolationError
import com.example.api.domain.studbook.model.registration.ReviewApplicationError

sealed interface RegistrationError {
    sealed interface InvalidInput : RegistrationError

    sealed interface Conflict : RegistrationError

    data object UnknownApplicant : InvalidInput

    data object UnknownAgent : InvalidInput

    data object UnknownResult : InvalidInput

    data object InvalidBreeder : InvalidInput

    data object InvalidReason : InvalidInput

    data object InvalidDecision : InvalidInput

    data object AlreadyRecognized : Conflict

    data object KeyReused : InvalidInput

    data object NotFound : RegistrationError

    data object Pending : Conflict

    data object Refused : Conflict

    data object AlreadyRegistered : Conflict

    data class Application(val cause: ApplyForRegistrationError) : RegistrationError

    data class Recognition(val cause: RecognizeViolationError) : RegistrationError

    data class Review(val cause: ReviewApplicationError) : RegistrationError
}
