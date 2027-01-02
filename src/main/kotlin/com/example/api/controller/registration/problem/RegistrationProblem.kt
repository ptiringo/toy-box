package com.example.api.controller.registration.problem

import com.example.api.application.studbook.registration.RegistrationError
import com.example.api.controller.problem
import com.example.api.domain.studbook.model.registration.ApplyForRegistrationError
import com.example.api.domain.studbook.model.registration.RecognizeViolationError
import com.example.api.domain.studbook.model.registration.ReviewApplicationError
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail

fun RegistrationError.toProblemDetail(): ProblemDetail =
    when (this) {
        is RegistrationError.InvalidInput -> toProblemDetail()
        is RegistrationError.Conflict -> toProblemDetail()
        RegistrationError.NotFound ->
            problem(
                HttpStatus.NOT_FOUND,
                "registration-application-not-found",
                "Registration application not found",
                "血統登録申込みが存在しません。",
            )
        is RegistrationError.Application -> cause.toProblemDetail()
        is RegistrationError.Recognition -> cause.toProblemDetail()
        is RegistrationError.Review -> cause.toProblemDetail()
    }

private fun ApplyForRegistrationError.toProblemDetail(): ProblemDetail =
    when (this) {
        ApplyForRegistrationError.BroodmareMismatch ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "broodmare-mismatch",
                "Broodmare mismatch",
                "繁殖成績と母馬の履歴が一致しません。",
            )
        ApplyForRegistrationError.NoMatchingFoal ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "no-matching-foal",
                "No matching foal",
                "申告された生年月日の産駒がいません。",
            )
        ApplyForRegistrationError.BeforeBirth ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "application-before-birth",
                "Application before birth",
                "申込日が生年月日より前です。",
            )
    }

private fun RecognizeViolationError.toProblemDetail(): ProblemDetail =
    when (this) {
        RecognizeViolationError.OutcomePendingAtDeadline ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "outcome-pending-at-deadline",
                "Outcome pending at deadline",
                "期限時点で成績が未確定のため、確定後の遅滞を検討してください。",
            )
        RecognizeViolationError.DeadlineNotPassed ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "deadline-not-passed",
                "Deadline not passed",
                "報告期限を過ぎていません。",
            )
        RecognizeViolationError.SubmittedOnTime ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "submitted-on-time",
                "Submitted on time",
                "期限内に報告されています。",
            )
        RecognizeViolationError.OutcomeNotConfirmed ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "outcome-not-confirmed",
                "Outcome not confirmed",
                "認定日に成績が確定していません。",
            )

        is RecognizeViolationError.UnresolvedObligor ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "unresolved-obligor",
                "Unresolved obligor",
                "届出済みの所有履歴から報告義務者を特定できません。",
            )
    }

private fun ReviewApplicationError.toProblemDetail(): ProblemDetail =
    when (this) {
        ReviewApplicationError.AlreadyReviewed ->
            problem(
                HttpStatus.CONFLICT,
                "already-reviewed",
                "Already reviewed",
                "確定した拒否判断は変更できません。",
            )
        ReviewApplicationError.BeforeApplication ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "review-before-application",
                "Review before application",
                "判断日が申込日より前です。",
            )
        ReviewApplicationError.NoApplicableViolation ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "no-applicable-violation",
                "No applicable violation",
                "申込者本人に該当する認定がありません。",
            )
        ReviewApplicationError.DecisionRequired ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "refusal-decision-required",
                "Refusal decision required",
                "申込者本人に違反認定があるため、拒否または不拒否と理由を指定してください。",
            )
    }

private fun RegistrationError.InvalidInput.toProblemDetail(): ProblemDetail =
    when (this) {
        RegistrationError.UnknownApplicant ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "applicant-not-found",
                "Applicant not found",
                "産駒所有者が存在しません。",
            )
        RegistrationError.UnknownAgent ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "agent-not-found",
                "Agent not found",
                "代理人が存在しません。",
            )
        RegistrationError.UnknownResult ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "breeding-result-not-found",
                "Breeding result not found",
                "繁殖成績が存在しません。",
            )
        RegistrationError.InvalidBreeder ->
            problem(HttpStatus.BAD_REQUEST, "blank-breeder", "Blank breeder", "生産者名を指定してください。")
        RegistrationError.InvalidReason ->
            problem(
                HttpStatus.BAD_REQUEST,
                "blank-review-reason",
                "Blank review reason",
                "認定・判断の理由を指定してください。",
            )
        RegistrationError.InvalidDecision ->
            problem(
                HttpStatus.BAD_REQUEST,
                "incomplete-refusal-decision",
                "Incomplete refusal decision",
                "判断と理由は併せて指定してください。",
            )
        RegistrationError.KeyReused ->
            problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "idempotency-key-reused",
                "Idempotency key reused",
                "同じ冪等キーで異なる内容の申込みはできません。",
            )
    }

private fun RegistrationError.Conflict.toProblemDetail(): ProblemDetail =
    when (this) {
        RegistrationError.AlreadyRecognized ->
            problem(
                HttpStatus.CONFLICT,
                "violation-already-recognized",
                "Violation already recognized",
                "この繁殖成績には別の認定が記録されています。",
            )
        RegistrationError.Pending ->
            problem(
                HttpStatus.CONFLICT,
                "refusal-review-pending",
                "Refusal review pending",
                "登録拒否の判断が未確定です。",
            )
        RegistrationError.Refused ->
            problem(
                HttpStatus.CONFLICT,
                "registration-refused",
                "Registration refused",
                "この申込みは拒否されています。",
            )
        RegistrationError.AlreadyRegistered ->
            problem(
                HttpStatus.CONFLICT,
                "application-already-registered",
                "Application already registered",
                "この申込みは別の内容で登録済みです。",
            )
    }
