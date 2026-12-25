# 0098. REST API の JSON プロパティを camelCase に統一する

- Status: Accepted
- Date: 2026-12-22
- Deciders: ptiringo

## Context（背景・課題）

[ADR-0012](0012-rest-naming-convention.md) で JSON ボディに snake_case を採用し、Jackson に一括変換を設定した。
産駒登録の [PR #1160](https://github.com/ptiringo/toy-box/pull/1160) で、springdoc が生成する OpenAPI にはこの変換が反映されていないと分かった。
例えば軽種馬一覧の登録番号は、仕様書では `registrationNumber`、実際の応答では `registration_number` だった。

OpenAPI に snake_case を個別指定する方法では、DTO ごとにプロパティ名を二重管理し、vacuum の
`camel-case-properties` にも例外を追加し続けることになる。Kotlin・OpenAPI・TypeScript で同じ名前を使えば、変換と例外を省ける。

## Decision（決定）

[ADR-0012](0012-rest-naming-convention.md) を置き換え、REST API のリクエストとレスポンスの JSON プロパティを
lowerCamelCase に統一する。Jackson は既定の命名を使う。URL のコレクション名とカスタムメソッド動詞も引き続き lowerCamelCase とする。

Problem Details の拡張メンバーも `errorCode` や `sireId` のように命名する。
[RFC 9457 §4](https://www.rfc-editor.org/rfc/rfc9457.html#section-4) は拡張名の文字種と長さを推奨し、単語の区切り方は規定していない。
標準メンバー、エラーコードの値、列挙値、URL、DB の列名は変えない。

## Consequences（結果・影響）

- 旧名を使うクライアントには破壊的変更となる。旧名を併用する期間は設けず、同梱のフロントエンドも同時に移行する。
- 既存の冪等キーで同じ申請を再送できるよう、リクエストの指紋を計算するときだけ従来の snake_case で直列化する。
- 以前から OpenAPI は camelCase を示していたため、仕様差分には実際のキー変更が現れない。軽種馬一覧の `registrationNumber` を OpenAPI と HTTP の両方で検証する。
- 現行の命名規約は [API 設計](../../.claude/rules/api-design.md) に置く。
