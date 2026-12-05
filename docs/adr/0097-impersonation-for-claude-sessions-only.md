# 0097. viewer SA への impersonation を Claude Code セッションだけに掛ける

- Status: Accepted
- Date: 2026-12-03
- Deciders: Matsui

## Context（背景・課題）

[ADR-0036](0036-gcp-operation-guardrails.md) は、ローカルの GCP 操作を `roles/viewer` のみの `local-readonly` SA への impersonation で既定化した。配線（#475）は `mise.toml` の `[env]` で、人の対話シェル（`mise activate`）と Claude Code セッション（session-start hook の `mise hook-env`）の双方に効いていた。そのうえで、稀にローカルで変更が要るときは owner への「明示的な昇格」で行う道を残していた。

#1063 で昇格手順（`unset CLOUDSDK_AUTH_IMPERSONATE_SERVICE_ACCOUNT`）が効かないと分かり、手順を直す過程で次の問題が見えた。

- 昇格手順は Claude が読む `.claude/rules/gcp-guardrails.md` に書かれており、Claude にとっても「viewer を外す方法」の説明になっていた。実際、手順の検証中に Claude 自身が `--impersonate-service-account=` を付けて owner で読み取りを試みている（認証切れで不成立）。`gcloud projects describe *` は allow に入っているため、permissions は止めない。
- impersonation の目的は Claude の操作の被害範囲を絞ることで、人の手作業を縛る必要はない。人の対話シェルにまで掛けたせいで、人の側に昇格手順が要り、その手順が Claude への抜け道の説明を兼ねてしまっていた。

## Decision（決定）

- impersonation の env（`CLOUDSDK_AUTH_IMPERSONATE_SERVICE_ACCOUNT` / `GOOGLE_IMPERSONATE_SERVICE_ACCOUNT`）を `mise.toml` の `[env]` から `.claude/settings.json` の `env` へ移す。Claude Code セッションにだけ効き、人の対話シェルは owner のまま動く。
- 「owner への昇格」という手順を廃止する。人は昇格するまでもなく owner で、Claude は昇格しない。
- Claude が identity を差し替えるグローバルフラグ（`--impersonate-service-account` / `--account`）を `.claude/settings.json` の deny で塞ぐ。
- ADR-0036 のうち、impersonation の適用範囲（対話シェルにも掛ける）と「明示的な昇格」の記述をこの ADR で改める。permissions を強制の主体とする構成、正規の変更ルート（GitHub Actions / HCP Terraform run）は変えない。

## Consequences（結果・影響）

- 人がローカルの gcloud で変更系を叩くと、owner のまま無確認で通る。これは人の操作として受け入れる。事後検知は [ADR-0078](0078-audit-via-admin-activity-detect-only.md) の監査アラート（principal が SA でない変更で鳴る）が担う。
- Claude 側の viewer 既定は、env をシェルの外（Claude Code のプロセス環境）から与えるため、mise の再設定に左右されない。`unset` / `env -u` / `VAR= gcloud ...` のように先頭トークンを変える形は deny のマッチャに当たらず残る。これは env ランナーのラップと同じ既知の穴で、rules で禁じ、viewer SA と監査アラートを backstop とする。
- `settings.json` の `env` はセッション開始時に読まれるため、変更の反映にはセッションの再起動が要る。
- 運用手順は `.claude/rules/gcp-guardrails.md` に置く。
