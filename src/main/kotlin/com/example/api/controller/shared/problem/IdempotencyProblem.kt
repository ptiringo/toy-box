package com.example.api.controller.shared.problem

import com.example.api.controller.problem
import com.example.api.domain.shared.Idempotency
import com.example.api.domain.shared.IdempotencyKeyValidationError
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail

/**
 * [IdempotencyKeyValidationError]（`Idempotency-Key` ヘッダの形式不備）を 400 Bad Request の [ProblemDetail] に
 * 変換する。
 *
 * DB 列幅（`VARCHAR(255)`）超過をそのまま INSERT に流すと PostgreSQL の 22001 が `DataIntegrityViolationException`
 * 経由で想定外例外の 500 に落ちてしまうため、Controller で先に弾く。
 */
fun IdempotencyKeyValidationError.toProblemDetail(): ProblemDetail =
    when (this) {
        IdempotencyKeyValidationError.Blank ->
            problem(
                status = HttpStatus.BAD_REQUEST,
                code = "idempotency-key-blank",
                title = "Idempotency key is blank",
                detail = "Idempotency-Key ヘッダは空であってはいけません。",
            )
        IdempotencyKeyValidationError.TooLong ->
            problem(
                status = HttpStatus.BAD_REQUEST,
                code = "idempotency-key-too-long",
                title = "Idempotency key is too long",
                detail = "Idempotency-Key ヘッダは ${Idempotency.MAX_KEY_LENGTH} 文字以内で指定してください。",
            )
    }
