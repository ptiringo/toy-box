# toy-box 開発ガイド

## プロジェクト概要

Kotlin / Spring Boot (Spring MVC + Virtual Thread) の API と Vite / React のフロントエンドを開発する。複数のドメインモデル（軽種馬登録・競馬、エンターテイメント、テニス）を探索する sandbox として開発している。

Virtual Thread (`spring.threads.virtual.enabled=true`) を有効化し、ブロッキング JDBC 等の同期 IO を素直に書きながらスレッド占有を避ける（ビルド toolchain は JDK 25）。WebFlux / Reactor / coroutine ベースのリアクティブ流派は採らない（[ADR-0002](docs/adr/0002-virtual-thread-over-reactive.md)）。

## 作業前に読む規約

| 変更対象 | 参照先 |
| --- | --- |
| Kotlin の設計・実装 | [アーキテクチャ](.claude/rules/architecture.md) |
| HTTP API・エラー処理 | [API 設計](.claude/rules/api-design.md)、[エラーハンドリング](.claude/rules/error-handling.md) |
| Flyway マイグレーション | [マイグレーション規約](.claude/rules/migrations.md) |
| テスト・Gradle | [テスト戦略](.claude/rules/testing.md) |
| CI・lint・テストなどのゲート | [ゲートの非空振り規約](.claude/rules/gates.md) |
| フロントエンド | [フロントエンド README](frontend/README.md) |
| Terraform・GCP | [Terraform 規約](.claude/rules/terraform.md)、[GCP 操作のガードレール](.claude/rules/gcp-guardrails.md) |
| mise・fnox・シークレット | [シークレット管理](.claude/rules/secrets.md) |

## 開発コマンド

```bash
./gradlew build
./gradlew test
./gradlew check     # ktfmt + detekt + test + koverVerifyMature を一括
./gradlew bootRun
```

- ツールバージョンは mise で管理する（`mise.toml`）。対話型シェル（`mise activate` 済み）と Claude Code セッション（`.claude/hooks/session-start-mise.sh` が `mise hook-env` を適用）では PATH に通るため直接実行できる。通っていない非対話シェルでは `mise exec -- <command>` を使う。Codex の worktree での JDK・Docker の確認は [README](README.md#codex-のローカル-worktree) を参照する。
- **Kotlin の変更は `test` ではなく `check` で締める**。ArchUnit の規約テスト・detekt カスタムルール・カバレッジゲート（`koverVerifyMature`）は focused なテスト実行では走らない。単一テストの実行方法を含め、詳細は `.claude/rules/testing.md`。
- フロントの変更は `frontend/` で `npm run lint`、`npm test`、`npm run build` を実行する。ログインから一覧までの確認には `npm run test:e2e` を使う（[フロントエンド README](frontend/README.md)）。
- Kotlin 以外の lint / 生成（sqlfluff・squawk・dprint・shellcheck・vacuum・tbls）は lefthook の pre-commit と CI が自動で走らせる。変更対象に応じて [Lefthook](lefthook.yml) と [GitHub Actions](.github/workflows/) の既存チェックを実行する。実行できなかった項目と理由は作業報告に記載する。
- ktfmt がフォーマッタ、detekt が静的解析（設定は `config/detekt/detekt.yml`、レポートは `build/reports/detekt/`）。プロジェクト固有のカスタムルール（例: ドメイン / アプリケーション層で `throw` しない）は `:detekt-rules` モジュールで定義する（`.claude/rules/architecture.md`）。依存の更新追従は Dependabot、設定ファイル（TOML/JSON/YAML）の整形は dprint（[ADR-0063](docs/adr/0063-dprint-config-file-formatting.md)）が担う。ビルド構成の健全性を機械強制する常設ツール（nebula.lint / dependency-analysis 等）は不採用（[ADR-0057](docs/adr/0057-gradle-build-health-tooling-not-adopted.md)）。

## アーキテクチャ

**Spring MVC の標準的な `@RestController` パターン**を採用する。Controller が HTTP エンドポイントを定義し、戻り値のオブジェクトを Jackson が JSON にシリアライズする。ドメインはフレームワーク非依存のピュアなモデルに保つ。リクエスト処理は Virtual Thread 上で走るため、原則 **同期コードで書く**（`suspend` / `Mono` / `Flux` を導入しない）。

オニオンアーキテクチャの 4 リング（domainModel / domainService / applicationService / adapter）構成。`domain` 配下は境界づけられたコンテキスト（`studbook` / `racing` / `sakamichi` / `tennis`）ごとに `model/` と `service/` へ分割し、adapter は `controller`（REST）/ `infrastructure`（永続化）/ `mcp` の 3 つ。**コンテキスト間の依存は層・リングをまたぐ場合も含めて禁止**（`domain.shared` は共有カーネルで対象外）。ドメインモデルには [jMolecules](https://github.com/xmolecules/jmolecules) のアノテーション（`@AggregateRoot` / `@ValueObject` / `@field:Identity` / `@Repository` / `@DomainEvent` 等）で DDD ビルディングブロックの役割を表明する。

各リングの責務・依存方向・Spring 依存可否、パッケージ構成、各パターン（Value Object は `@JvmInline value class`、Entity は ID 同一性＋自己検証ファクトリ＋イミュータブル、Command／Domain Event の封筒、軽量 CQRS の Query / Read Model）の規約とコード例は **`.claude/rules/architecture.md`**（`.kt` 編集時にロード）に集約している。規約は ArchUnit + jMolecules（`src/test/kotlin/com/example/api/architecture/`）と detekt カスタムルールで機械的に強制され、違反すると `./gradlew check` が落ちる。

決定経緯は ADR を参照: ID 生成 [ADR-0005](docs/adr/0005-time-based-uuid-generation.md) / イミュータブル集約 [ADR-0009](docs/adr/0009-immutable-aggregates.md) / 自己検証ファクトリ [ADR-0014](docs/adr/0014-self-validating-factory-over-confinement.md) / ドメインイベント [ADR-0029](docs/adr/0029-domain-events-via-state-transition-return.md) / イベント発行（publish-after-commit）[ADR-0050](docs/adr/0050-domain-event-publication-after-commit.md) / 軽量 CQRS [ADR-0031](docs/adr/0031-lightweight-cqrs-read-model.md) / MCP アダプタ [ADR-0035](docs/adr/0035-mcp-interface-adapter.md)。

## 永続化

Spring Data JDBC + PostgreSQL。集約と永続化 Row は別型に分けマッパーで写す（[ADR-0027](docs/adr/0027-persistence-spring-data-jdbc.md)）。InMemory 実装は持たず **JDBC 一本化**（[ADR-0030](docs/adr/0030-jdbc-only-persistence-retire-inmemory.md)）、本番 DB は Prisma Postgres（[ADR-0044](docs/adr/0044-adopt-prisma-postgres-for-production-db.md)）、スキーマはコンテキスト別に分ける（[ADR-0048](docs/adr/0048-per-context-db-schema-namespaces.md)）。集約 ⇔ テーブルの写し方は `.claude/rules/architecture.md`、Flyway マイグレーションの規約は **`.claude/rules/migrations.md`**（`db/migration` 編集時にロード）。

DB スキーマドキュメントは tbls が生成する（[ADR-0045](docs/adr/0045-tbls-db-schema-docs.md)）。`./gradlew generateDbDoc` で `dbdoc/` を再生成し、`./gradlew checkDbDoc` が鮮度とコメント必須を検査する（`check` ではなく、dbdoc に影響する変更の pre-push と CI で走る。#906）。

## コーディング規約

- **コメントとドキュメント**は日本語、**識別子（変数・関数・クラス名）**は英語で書く。命名は Kotlin 標準（ktfmt / detekt が強制する）。
- **コミットメッセージ**: 日本語・Conventional Commits 形式。ヘッダー（例: `feat: 新機能を追加`）の後に、ファイルごとの詳細な変更内容を書く。`fix` / `close` / `resolve` 系の type で Issue 番号を書くときは**末尾に置く**（`fix: 自動クローズを止める (#862)`）。先頭に置くと GitHub が closing keyword と解釈して未着手の Issue を閉じる（lefthook の `closing-keyword-check` が弾く）。
- **PR のマージ方式**: 必ず **merge commit**（`gh pr merge --merge`）を使う。squash / rebase は使わない（個々のコミット履歴を main に残す方針）。**`--admin` は付けない**。main の ruleset が required status check を要求しており、`--admin` はそれを迂回する。チェックが緑になるのを待ってからマージする（[ADR-0083](docs/adr/0083-merge-without-admin-bypass.md)）。
- **テスト**: 戦略（リング × テスト手法・カバレッジゲート）も記法（JUnit 5 / Power Assert / `@WebMvcTest` / 日本語ケース名）も **`.claude/rules/testing.md`**（`src/test` 編集時にロード）に集約している。
- **フォーマット**: `.editorconfig`（LF・末尾改行・行末空白削除・UTF-8）が出所で、editorconfig-checker が pre-commit と CI で強制する。

## 指示ファイル・スキルの記述方針

Claude Code と Codex の共通指示は `AGENTS.md` で管理する。Claude Code は `CLAUDE.md` の `@AGENTS.md` でこのファイルを読み込む。指示・規約・スキルはリポジトリで共有し、環境に依存しない手順を書く。

- **書かない例**: 個人マシンの sandbox 設定・許可ホスト・絶対パス・`PATH`、特定セッションのメモリへの参照（`[[...]]`）、自分の環境でしか成り立たない前提手順。
- **環境依存の設定そのもの**は各自のローカル設定（`.claude/settings.local.json` 等）や各自のメモリに置き、共有ファイルからは出所をリンクで指すに留める。
- **手順は self-contained に**書く。「なぜ・何を」を本文で完結させ、特定環境固有の前提（「この環境では X が PATH に無い」等）は一般化した表現にする。
- **常時ロードの footprint を小さく保つ**: 特定作業時に読む規約は上の表に記載する。Claude Code では `.claude/rules/*.md` の `paths:` でも読み込み対象を指定する。解決済みの経緯は ADR（`/adr` スキル）、手順はスキルへ逃がす。指示ファイルの棚卸しは `/tidy-memory`。

## 優先度管理

Issue の優先度は **GitHub Projects（`toy-box` = Project #4）の `Priority` single-select カスタムフィールド**で管理する（`P1: 今すぐ` / `P2: 近いうち` / `P3: いずれ` / `P4: 探索・保留` の 4 段階）。優先度ラベルは廃止済みで、出所はこのフィールド 1 つ（[ADR-0011](docs/adr/0011-priority-via-projects-custom-field.md)）。

- **作成した Issue は必ず Project（#4）に追加する**。Project に入れた Issue だけが `Priority` を持てるため、「Project へ追加 → `Priority` 設定」までを 1 セットで行う（優先度が即決でなくても Project には入れ、未定なら後から設定する）。
- **Issue の操作は [issue-ops](.claude/skills/issue-ops/SKILL.md) に集約**。次にやる Issue を選ぶ・一覧する・新規作成する・優先度を変える手順はそこにある。とくに候補選びは、`gh project item-list` がクローズ済みも含むため priority だけで拾うと実装済みの Issue を「未対応」として提案してしまう（再発実績あり）。
- **PR をマージして作業を締めるときは [issue-followup](.claude/skills/issue-followup/SKILL.md) を 1 回通す**。作業を通じて分かったこと（Issue の記述と実態のズレ・先送りした暫定対処・他の Issue に効く実測）を Issue へ書き戻す工程で、書き戻さなければその知見は消える。

## ツール管理

- **mise**: セットアップは `mise bootstrap`（`[tools]` の導入に続けて `[tasks.bootstrap]` = `lefthook install` まで一括で流す。ツールだけ入れ直したいときは `mise install`）、確認は `mise list`。管理対象のツール一覧は `mise.toml` が出所（ビルド用 JDK、各種 lint / 解析、tbls、lefthook、fnox、terraform / tfctl、kotlin-lsp 等）。JDK のバージョン要件は `build.gradle.kts` の Gradle toolchain で宣言し、実体は mise が供給する（toolchain auto-detection が `JAVA_HOME` / `PATH` 経由で検出する）。
  - **`mise.lock` は生成したホストの platform 分しか記録しない**。macOS で生成した lock のまま Linux CI で `--locked` すると解決できず落ちるので、必要な platform のエントリを揃える（`http` backend は `mise lock` が sha を永続化しないため、公式の SHA256SUMS から手で追記する）。
  - **CI で `mise-action` の `install_args` にツールを列挙するときは `mise.toml` の `[tools]` キー（backend 修飾名）と完全一致させる**。短縮名では `--locked` が解決できず落ちる。ローカルの `--dry-run` は既インストール済みだと見逃す。
- **Lefthook**: Git フックは `lefthook.yml` が出所（セットアップは `mise bootstrap` に含まれる。単体で張り直すなら `lefthook install`）。pre-commit で各種 lint、pre-push で全テスト、commit-msg で Conventional Commits 形式を検査する。フック全体の手動実行は `lefthook run pre-commit`、個別スキップは `LEFTHOOK_EXCLUDE=<name> git commit`。pre-push は Testcontainers を使うため Docker を要求し、到達できなければテストを起動する前に理由つきで落とす（[ADR-0071](docs/adr/0071-pre-push-docker-fail-fast-guard.md)、詳細は `.claude/rules/testing.md`）。

## MCP サーバー設定

必要な MCP は各自が `/plugin` 等でアドホックに入れず、**リポジトリ管理の設定ファイルに宣言**して共有する（[ADR-0003](docs/adr/0003-consolidate-mcp-config-in-repo.md)）。Claude Code 用は `.mcp.json`（採用は `context7`＝ライブラリ最新ドキュメント参照 / `terraform`＝レジストリ・プロバイダ参照）、VS Code・Copilot 用は `.vscode/mcp.json`（別フォーマットで併存。共通 MCP の接続先を同期する）。Codex 用は [プロジェクト設定](.codex/config.toml) に同じ2サーバーを宣言し、[ローカル開発手順](docs/codex-local.md) で疎通を確認する。`.mcp.json` を唯一の出所とし、グローバル設定や `/plugin` で同名サーバーを二重定義しない。

同じ方針で、**Claude Code の LSP プラグインは `.claude/settings.json` の `enabledPlugins` に宣言**する（`kotlin-lsp@claude-plugins-official`。要求バイナリは mise が供給。LSP はゲート（detekt / ArchUnit / `check`）を置き換えない補助。[ADR-0046](docs/adr/0046-adopt-kotlin-lsp-plugin.md)）。Docker 公式スキル集も同じく `extraKnownMarketplaces`（`docker/skills`、タグ固定）＋ `enabledPlugins`（`docker-skills@docker`）で宣言する。スキルの助言よりリポジトリの既存方針（本番イメージは Dockerfile ではなく `bootBuildImage`）を優先する（[ADR-0084](docs/adr/0084-adopt-docker-skills-plugin.md)）。Gradle 公式スキル集も同形（`gradle/gradle-skills`、タグ固定＋ `gradle-skills@gradle-skills`）。`gradle-best-practices` は指摘を人が選り分ける単発監査として使い、単一モジュール構成などの既存方針を優先する（[ADR-0085](docs/adr/0085-adopt-gradle-skills-plugin.md)）。

上記とは別に、**この API 自身も MCP サーバを公開する**（`/mcp`。`mcp` アダプタ）。これは開発者が自分の世界（セーブデータ）を覗くためのローカル探索ツールで、**`local` プロファイル限定**（既定は `spring.ai.mcp.server.enabled: false`）。`bootRun` は自動で `local` になるが、操作主体の解決に `MCP_SUBJECT_ID`（自分の Identity Platform の `sub`）を環境変数で渡す必要がある（[ADR-0073](docs/adr/0073-mcp-adapter-local-only-world-scoped.md)）。

**GitHub 操作は MCP ではなく `gh` CLI で行う**（[ADR-0001](docs/adr/0001-drop-github-mcp-use-gh-cli.md)）。

Codex で `gh` などの通信が必要なコマンドには、`with_additional_permissions` で `additional_permissions.network.enabled = true` を申請する。読み取り禁止ルールがあると `require_escalated` でも通信制限は残る（[権限と疎通確認](docs/codex-local.md#権限と疎通確認)）。

## シークレット管理（fnox + 1Password）

ローカル開発のシークレットは平文で shell profile に `export` せず、**1Password に保管＋必要時だけ `fnox exec -- <command>` で env へ展開**する（`fnox.toml` は `op://` 参照のみで秘密を含まずコミット可。現状 `[secrets]` は空）。選定経緯は [ADR-0004](docs/adr/0004-secrets-fnox-1password.md)、運用手順・前提セットアップは **`.claude/rules/secrets.md`**（`fnox.toml` / `mise.toml` 編集時にロード）。

## API（OpenAPI・エラー・Actuator）

`springdoc-openapi` で API ドキュメントを自動生成する（Swagger UI: `/swagger-ui.html`、OpenAPI JSON: `/v3/api-docs`）。全体定義 `@OpenAPIDefinition`（タイトル・タグ等）は `ApiApplication.kt` に置く。仕様の品質（summary 記述漏れ・operationId 命名等）は vacuum の lint で CI ゲートする（[ADR-0054](docs/adr/0054-vacuum-openapi-lint.md)）。前の版からの変化は lint では見えないので、PR ごとに merge-base との差分を oasdiff で Job Summary に出す（可視化のみ。[ADR-0093](docs/adr/0093-openapi-spec-diff-in-pr.md)）。リソース設計（Google AIP 準拠）とエラー描画（RFC 9457）の規約は **`.claude/rules/api-design.md`** / **`.claude/rules/error-handling.md`**（`controller` / `application` / `domain` 編集時にロード）。

ヘルスチェックは `/actuator/health` のみ公開する（`info` / `metrics` 等は非公開。Cloud Run のヘルスチェックが使う）。

## 認証（OAuth2 リソースサーバ）

認証は GCP Identity Platform に委譲し、この API は **OAuth2 リソースサーバとして ID トークン（JWT）を検証するだけ**とする（資格情報を保持しない）。設定は `SecurityConfig`（**`controller` パッケージ**に置く。RFC 9457 の `problem()` ビルダが adapter リングにあり、内側から参照するとオニオン規約に反するため）と `application.yml` の `spring.security.oauth2.resourceserver.jwt.issuer-uri` / `.audiences`。issuer が OIDC discovery を公開しているため `JwtDecoder` は自前で書かない。決定経緯は [ADR-0064](docs/adr/0064-authn-via-identity-platform-authz-in-app.md)。

- **`permitAll` は運用・CI が壊れるエンドポイントに限る**: `/actuator/health`（Cloud Run のヘルスチェックと uptime check。Google の ID トークンが付くので、専用チェーンで Bearer 検証も外す。[ADR-0089](docs/adr/0089-production-monitoring-uptime-and-deploy-failure.md)）、`/v3/api-docs` 配下と Swagger UI（`generateOpenApiDocs` が forked bootRun 経由で取得するため、認証を掛けると OpenAPI lint のゲートが壊れる）、MCP エンドポイント（**`local` プロファイル限定**。既定では `spring.ai.mcp.server.enabled: false` で口ごと開かない。[ADR-0073](docs/adr/0073-mcp-adapter-local-only-world-scoped.md)）。それ以外は `authenticated`
  （`/api/worlds` も `/api/me:provision` も含む）。
- **認可（何をしてよいか）はフィルタ層で判断しない**。ロール・権限の出所は自前 DB で、認可は application 層が担う。
  自前 DB に持たせる中身は「ロールと権限」ではなく**「プレイヤーごとの世界（セーブデータ）の所有関係」**（テナント
  分離）。唯一の認可判断は「この世界はあなたのものか」で、`iam` コンテキストの `Account` / `World` が担う
  （[ADR-0067](docs/adr/0067-per-player-world-tenant-isolation.md)）。
- 本番（Cloud Run）は `GCP_PROJECT_ID` を環境変数で受け取る（`deploy.yml`）。注入されないと issuer が既定値に落ち、全トークンが 401 になる。

## Google Cloud 操作のガードレール

Codex は [ローカル開発手順](docs/codex-local.md#gcp-と-hcp-の参照) に従い、GCP は viewer SA で参照する。HCP Terraform は Claude Code と `tfctl auth login` の認証を共用し、run / plan の確認は [hcp-run-inspect](.claude/skills/hcp-run-inspect/SKILL.md) の読み取り操作に限る。認証主体を切り替えず、直接の deploy / apply は行わない。`.env`・`.env.local`・`.env.*.local` は読み書きしない。

Claude Code から GCP を触るときは、変更・削除・課金を伴う操作を deny（CI/HCP 専用）/ ask（確認強制）で抑え、Claude Code セッションは最小権限 viewer SA の impersonation で読み取りに限定する（人の対話シェルには掛けない。[ADR-0097](docs/adr/0097-impersonation-for-claude-sessions-only.md)）。強制の実体は `.claude/settings.json` の permissions で、語彙・手順は `.claude/rules/gcp-guardrails.md`、決定経緯は [ADR-0036](docs/adr/0036-gcp-operation-guardrails.md)。**変更系は正規ルート（アプリ deploy は GitHub Actions、infra apply は HCP Terraform run）に寄せる**。予防をすり抜けた変更は事後に検知する（Admin Activity ログと、正規ルート外の変更を知らせるアラート。[ADR-0078](docs/adr/0078-audit-via-admin-activity-detect-only.md)）。

## インフラストラクチャ（Terraform）

`infra/` に Terraform 構成（HCP Terraform バックエンド、cicd / cloudrun モジュール）を管理する。ディレクトリ構成・モジュール・コマンドの詳細は **`.claude/rules/terraform.md`**（`infra/**` 編集時にロード）。
