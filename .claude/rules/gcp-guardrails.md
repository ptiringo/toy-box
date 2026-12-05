---
paths:
  - "infra/**"
  - ".claude/settings.json"
---

# GCP 操作のガードレール

Claude Code から Google Cloud（project `ptiringo-toy-box`）を扱うときの安全な既定。auto mode（bypassPermissions / acceptEdits）でも副作用ある操作が無確認で走らないようにする。決定経緯は [ADR-0036](../../docs/adr/0036-gcp-operation-guardrails.md)。

プロジェクト ID は**秘匿対象にしない**（利用者の ID トークンとログイン画面が既に配っており隠す効果が無い）。逆に請求先アカウント ID のような未開示の識別子は書かず、変数名で参照する（[ADR-0075](../../docs/adr/0075-gcp-project-id-not-a-secret.md)）。

## 2 層のガードレール

役割は**非対称**: **permissions＝強制**（アイデンティティ非依存で無確認変更を止める）、**viewer SA＝安全な既定＋多層防御**（owner は IAM でハード強制できない）。

1. **permissions（`.claude/settings.json`）**: `gcloud` / `terraform` / `tfctl` を動詞で 3 層に分ける。**変更・削除・課金を伴う動詞は deny（完全遮断・CI/HCP 専用）、状態を書き換えうる動詞は ask（auto mode でも確認強制）、read-only の動詞だけ allow**。優先順位は deny > ask > allow で、`deny` は bypassPermissions でも必ずブロックし、`ask` は auto mode でも必ずプロンプトを出す。**どのコマンドがどの層かの唯一の出所は `.claude/settings.json`**（ここには転記しない。列挙は必ず drift する）。
2. **最小権限の資格情報（Terraform `infra/modules/local-readonly/`）**: Claude Code セッションの gcloud / terraform は `roles/viewer` のみの `local-readonly` SA を impersonation で使う。**Claude は owner に昇格しない**。手元に owner の資格情報がある以上ハード強制はできないので、外す手段（フラグ）は permissions の deny で塞ぐ。人の対話シェルには掛けない（下記）。

## 正規の変更ルート

- アプリ deploy: GitHub Actions（`deploy.yml`、WIF + `deployer@`）。
- infra apply: HCP Terraform run（tfctl / HCP UI。[ADR-0034](../../docs/adr/0034-adopt-tfctl-cli.md)）。ローカルは `terraform plan` まで。
- 変更系を流したいときは ask の確認に従うか、上記の正規ルートに寄せる。

## viewer SA は Claude Code セッションにだけ効く（impersonation）

`.claude/settings.json` の `env` が `CLOUDSDK_AUTH_IMPERSONATE_SERVICE_ACCOUNT`（gcloud）と `GOOGLE_IMPERSONATE_SERVICE_ACCOUNT`（terraform の google / google-beta provider）を設定するため、**Claude Code が実行するコマンドは何も付けなくても viewer SA で走る**。人の対話シェル（`mise activate`）には掛からず、owner のまま動く。人が owner で直接変更すれば監査アラートが鳴る（下記）。決定経緯は [ADR-0097](../../docs/adr/0097-impersonation-for-claude-sessions-only.md)。

**Claude は impersonation を外さない**。`--impersonate-service-account` / `--account` は deny で塞いである。`unset` / `env -u` / `VAR= gcloud ...` のように先頭トークンが `gcloud` でなくなる形も、マッチャに当たらないまま走りうる（下記「変更系を env ランナーでラップしない」と同じ穴）ので使わない。viewer では見えない情報が要るときは、人に頼む。

前提は `local_readonly_impersonators`（HCP workspace の Terraform 変数）に自分の `user:<mail>` が入った状態で apply 済みであること。付与されていないと impersonation が解決できず、**Claude からの読み取りを含む全 gcloud が壊れる**。

変数は `list(string)` なので HCP UI で登録するときは **HCL フラグをオンにする**（`["user:foo@example.com"]`）。忘れると文字列として渡り run が型エラーで落ちる。付与対象は**実際に `gcloud config list` の `[core] account` になるアカウント**にすること（複数アカウントを使い分けているなら、切り替え先も入れておかないと切り替えた瞬間に全 gcloud が壊れる）。

効いているかは Claude Code セッションから次で確認する:

```bash
gcloud config list                          # [auth] impersonate_service_account に SA が出る
gcloud projects describe ptiringo-toy-box   # 通れば tokenCreator 付与まで含めて健全
```

impersonation が効いている間は実行のたびに `WARNING: This command is using service account impersonation.` が stderr へ出る（2 行出ることがある）。**正常動作の合図でエラーではない**ので、出力をパースするスクリプトでは stdout だけを見ること。

`gcloud auth login` 等の auth 系は impersonation の影響を受けない（資格情報の取得自体はローカル identity で行う）。sandbox 外で人が実行する。

terraform 側の `GOOGLE_IMPERSONATE_SERVICE_ACCOUNT` が効くのは **provider がローカルで認証するときだけ**。`infra/` は HCP Terraform（`cloud` ブロック）なので `plan` / `apply` は HCP 上で HCP の資格情報で走り、この env は渡らない。ローカルの多層防御（将来のローカル実行・別ディレクトリでの provider 利用）として置いてある。`gcloud config list` の `[core] account` も **owner のまま表示される**（impersonation は実行時に被さるだけでアクティブアカウントを置き換えない）ので、これを見て「効いていない」と誤読しないこと。

## 監査（何が記録され、何が鳴るか）

記録は **Admin Activity ログ**が担う。常時有効・無効化不可で、既定シンクにより `_Required` バケット（保持 400 日・`locked` で変更不可・課金対象外）へ入る。**Data Access ログは有効化していない**ので、読み取りと impersonation のトークン発行（`GenerateAccessToken`）は記録されない。決定経緯と実測値は [ADR-0078](../../docs/adr/0078-audit-via-admin-activity-detect-only.md)。

**呼び出し元は `principalEmail` ではなく delegation 側で見る**。正規ルートの変更は principal が SA になるため、人間や CI を突き止めるには `protoPayload.authenticationInfo.serviceAccountDelegationInfo[].principalSubject` を読む。ここに WIF の subject が入り、GitHub Actions ならリポジトリと environment、HCP Terraform なら workspace と `run_phase` まで分かる。

```bash
gcloud logging read 'log_id("cloudaudit.googleapis.com/activity")' --project=ptiringo-toy-box \
  --limit=10 --freshness=7d \
  --format='value(protoPayload.authenticationInfo.principalEmail,protoPayload.methodName)'
```

**アラートが鳴る条件は「Admin Activity の principal が SA ではない」**（`infra/modules/audit/`）。正規ルート（GitHub Actions の `deployer@` / HCP run の `tfc-service-account@`）はすべて SA なので鳴らない。鳴るのは **人が owner のまま行った直接変更**（ローカルの gcloud・Console 操作）で、平時は無音なので鳴ったこと自体が信号になる。閲覧では鳴らない（Data Access 側のため）。通知先は HCP workspace の sensitive 変数 `audit_alert_email` で供給する。

## メンテナンス

- 新しい変更系コマンド（別ツールや新サブコマンド）を使い始めたら、deny/ask 語彙へ追記する。read-only は allow に足してよい（下記の形で）。`gsutil` / `bq` は現状未列挙なので、使い始めたら同様に追記する。
- **allow に中間ワイルドカードを使わない**: `gcloud * list *` のように動詞の手前へ `*` を置くと、その位置に挿し込まれたグローバルフラグ（`--account=` / `--impersonate-service-account=`）ごと無確認で通り、viewer SA の既定を黙って上書きできてしまう（Claude Code が起動時に警告する）。allow は `gcloud <group> <verb> *` の形で group から明示列挙し、`*` は末尾だけに置く。列挙は drift するので、プロンプトが出たら塞ぐのではなく足りない行を足す。
- **deny/ask は中間ワイルドカードのままでよい**（`gcloud * delete *`）。`gcloud` は動詞が引数末尾に来るため、遮断側は広くマッチするほど安全側に倒れる。マッチ不良が出たら動詞別の列挙へ切り替える。
- **identity を差し替えるグローバルフラグは deny で塞ぐ**（`gcloud * --impersonate-service-account*` / `gcloud * --account*`）。deny は allow に優先するので、`gcloud projects list --account=...` のように allow の末尾 `*` へ足しても止まる。
- **変更系を env ランナーでラップしない**: `mise exec -- <cmd>` / `docker exec` 等はマッチャの前で剥離されないため、`mise exec -- terraform apply` のようにラップすると deny/ask を迂回して無確認実行されうる（`timeout` 等のラッパーは剥離されるので当たる）。変更系は直接呼ぶか正規ルート（CI/HCP）に寄せる。列挙では塞ぎきれないため、viewer SA と CI が backstop。
- sandbox 下では `gcloud auth` / `tfctl auth` / 操作系は 1Password・ブラウザ・認証に到達できないため `!` プレフィックス等で sandbox 外実行する（[ADR-0034](../../docs/adr/0034-adopt-tfctl-cli.md) と整合）。
