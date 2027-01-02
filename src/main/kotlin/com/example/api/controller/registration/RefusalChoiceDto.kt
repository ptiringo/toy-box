package com.example.api.controller.registration

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "第29条第2項の裁量判断", enumAsRef = true)
enum class RefusalChoiceDto {
    REFUSE,
    DECLINE_TO_REFUSE,
}
