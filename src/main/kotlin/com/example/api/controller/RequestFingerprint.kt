package com.example.api.controller

import java.security.MessageDigest
import org.springframework.stereotype.Component
import tools.jackson.databind.PropertyNamingStrategies
import tools.jackson.databind.json.JsonMapper

/**
 * リクエスト DTO から「同じリクエストか」を判定するための指紋を計算する（ADR-0072 / #750）。
 *
 * 冪等キーが別内容のリクエストで使い回されたことを検出するために使う。算出をアダプタ層に置くのは、 直列化フォーマット（DTO をどうバイト列へ落とすか）が転送レイヤの関心であり、ドメイン /
 * アプリケーション層の 業務ロジックには属さないためであって、機械強制のゲートがあるからではない。
 *
 * HTTP の命名規約変更後も、保存済みの冪等キーで同じ申請を再送できるようにする（#1167）。 指紋用の直列化だけは従来の snake_case を維持し、HTTP 用の
 * [JsonMapper] には影響させない。
 */
@Component
class RequestFingerprint(jsonMapper: JsonMapper) {
    private val fingerprintMapper =
        jsonMapper.rebuild().propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build()

    /** [request] の SHA-256 を hex 64 文字で返す。 */
    fun of(request: Any): String =
        MessageDigest.getInstance("SHA-256")
            .digest(fingerprintMapper.writeValueAsBytes(request))
            .joinToString(separator = "") { byte -> "%02x".format(byte) }
}
