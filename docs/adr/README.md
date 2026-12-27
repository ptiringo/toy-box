# Architecture Decision Records

このディレクトリは、設計・運用上の意思決定を記録する ADR（Architecture Decision Record）を管理する。

- 1 決定 1 ファイル。ファイル名は `NNNN-ケバブケースのタイトル.md`（4 桁ゼロ詰めの連番）。
- 本文は日本語。フォーマット・運用は `.claude/skills/adr/SKILL.md` を参照（`/adr` スキルで新規作成できる）。
- AGENTS.md / `.claude/rules/` には**結論（守るべきルール）**を置き、「なぜそう決めたか」の経緯はこの ADR に残す。

## 一覧

| # | タイトル | Status |
|---|---------|--------|
| [0001](0001-drop-github-mcp-use-gh-cli.md) | GitHub MCP を撤去し gh CLI 直接利用へ切り替え | Accepted |
| [0002](0002-virtual-thread-over-reactive.md) | Virtual Thread を採用し、リアクティブ流派を採らない | Accepted |
| [0003](0003-consolidate-mcp-config-in-repo.md) | MCP サーバー設定をリポジトリ管理ファイルに集約する | Accepted |
| [0004](0004-secrets-fnox-1password.md) | シークレット管理を fnox + 1Password（参照のみ）で行う | Accepted |
| [0005](0005-time-based-uuid-generation.md) | エンティティ識別子をタイムベース UUID（UUIDv7 相当）に統一する | Accepted |
| [0006](0006-kover-over-jacoco.md) | カバレッジ計測に Kover を採用し、成熟領域のみゲートする | Accepted（運用詳細は [0040](0040-coverage-gate-operation-model.md) で更新） |
| [0007](0007-wire-enum-dto-decoupling.md) | HTTP 契約の enum をドメインから分離し Dto enum + マッパーで往復する | Accepted |
| [0008](0008-uniform-resource-representation-response.md) | REST リソース操作の成功レスポンスは一律でリソース表現を返す | Accepted |
| [0009](0009-immutable-aggregates.md) | ドメイン集約はイミュータブルに保ち、状態遷移は新インスタンスで表す | Accepted |
| [0010](0010-confine-aggregate-creation-to-domain-service.md) | 集約をまたぐ前提条件を持つ生成口はドメインサービスに封じ込める | Superseded by [0014](0014-self-validating-factory-over-confinement.md) |
| [0011](0011-priority-via-projects-custom-field.md) | Issue 優先度を GitHub Projects のカスタムフィールドで管理する（ラベル運用を廃止） | Accepted |
| [0012](0012-rest-naming-convention.md) | REST 命名規約を URL=camelCase / ボディ=snake_case に確定する | Superseded by [0098](0098-rest-json-camel-case.md) |
| [0013](0013-racehorse-registration-as-separate-context.md) | 競走馬登録(JRA)を JAIRS 中心ドメインから別の境界づけられたコンテキストとして分離する | Accepted |
| [0014](0014-self-validating-factory-over-confinement.md) | 集約をまたぐ前提条件は自己検証ファクトリで検証し、生成口の封じ込めを行わない | Accepted |
| [0015](0015-gradle-build-performance-tuning.md) | Gradle ビルド性能チューニング（build cache 採用・並列フォーク見送り）を実測で決める | Accepted |
| [0016](0016-not-covered-as-foaling-outcome-variant.md) | 「種付せず」を FoalingOutcome の区分として表し covering を nullable 化する | Accepted |
| [0017](0017-terraform-quality-gates-tflint-trivy-defer-opa.md) | Terraform 品質ゲートに tflint と Trivy を採用し policy-as-code（OPA）は当面見送る | Accepted |
| [0018](0018-uncovered-via-discriminated-single-create.md) | 「種付せず」の記録入口を covering 有無で判別する単一 Create にする | Accepted |
| [0019](0019-compiler-warnings-as-errors.md) | コンパイラ警告をエラー化して警告ゼロ運用を強制する（allWarningsAsErrors） | Accepted |
| [0020](0020-sealed-origin-and-discriminated-origin-subobject.md) | 出自を sealed Origin に統合し、リソース表現に discriminated 部分オブジェクトを許す | Accepted |
| [0021](0021-parent-not-found-unprocessable-entity.md) | 父母不在（sire/dam 参照先不在）を 422 Unprocessable Entity で確定する | Accepted |
| [0022](0022-domain-service-repository-for-set-invariants.md) | ドメインサービスは集合制約の検証に限りリポジトリポートを受け取ってよい | Accepted |
| [0023](0023-covering-validity-via-stud-certificate.md) | 種付の有効性（種畜証明書の有効区域・有効期間）をファクトリの段階導入前提条件として検証する | Accepted |
| [0024](0024-split-studbook-and-racing-contexts.md) | horseracing を studbook（JAIRS 登録）と racing（JRA 騎手・競走）の 2 コンテキストへ分割する | Accepted |
| [0025](0025-defer-spring-modulith-adoption.md) | Spring Modulith は現時点では採用せず、永続化とコンテキスト間連携の実需要が出た時点で再評価する | Accepted |
| [0026](0026-request-validation-vo-centric-defer-bean-validation.md) | API リクエストバリデーションは VO 中心を維持し Bean Validation を当面採らない | Accepted |
| [0027](0027-persistence-spring-data-jdbc.md) | 永続化アクセスに Spring Data JDBC を主軸採用し PostgreSQL / Flyway / Testcontainers で構成する | Accepted（一部 [0030](0030-jdbc-only-persistence-retire-inmemory.md) で改訂） |
| [0028](0028-controller-adapter-dto-packaging.md) | controller アダプターの DTO を役割別サブパッケージ（request/ + problem/）へ整理する | Accepted |
| [0029](0029-domain-events-via-state-transition-return.md) | イミュータブル集約のドメインイベントは状態遷移の戻り値に同梱して収集する | Accepted |
| [0030](0030-jdbc-only-persistence-retire-inmemory.md) | 永続化実装を JDBC 一本に統一し InMemory リポジトリを廃止する（datasource を H2↔PostgreSQL で差し替える） | Accepted |
| [0031](0031-lightweight-cqrs-read-model.md) | 読み取りを集約非経由の Read Model 経路で実装する（軽量 CQRS / L2・レイヤー先） | Accepted |
| [0032](0032-sql-lint-squawk-sqlfluff.md) | SQL lint に squawk + sqlfluff を採用する | Accepted |
| [0033](0033-defer-production-db-selection.md) | 本番 DB プロダクトの選定を遅延し、当面ランタイムは H2 据え置きで進める | Superseded by [0044](0044-adopt-prisma-postgres-for-production-db.md) |
| [0034](0034-adopt-tfctl-cli.md) | HCP Terraform 操作 CLI として tfctl を採用する | Accepted |
| [0035](0035-mcp-interface-adapter.md) | REST と並ぶ MCP インターフェースアダプタを adapter リングに追加する | Accepted |
| [0036](0036-gcp-operation-guardrails.md) | Claude Code からの GCP 操作ガードレールを permissions + 最小権限 SA で構成する | Accepted（impersonation の適用範囲と昇格は [0097](0097-impersonation-for-claude-sessions-only.md) で改めた） |
| [0037](0037-devcontainer-egress-firewall.md) | devcontainer の egress を firewall で default-deny + 許可リストに制限する | Accepted |
| [0038](0038-inspection-subdomain-aggregate.md) | 審査（個体識別・親子判定）を独立集約とし識別子の出所を審査側へ一本化する | Accepted |
| [0039](0039-e2e-api-tests-with-karate.md) | ブラックボックス API E2E テストに Karate を採用する | Superseded by ADR-0056 |
| [0040](0040-coverage-gate-operation-model.md) | カバレッジゲートの運用モデルを excludes 反転 + LINE/BRANCH 2 ボーンド + 手動ラチェットで構成する | Accepted |
| [0041](0041-immutable-data-model-as-modeling-discipline.md) | イミュータブルデータモデルを永続化機構ではなくモデリング規律として部分採用する | Accepted |
| [0042](0042-defer-external-id-policy-keep-raw-uuid.md) | 外部公開 ID は当面 生 UUID 据え置きとし、不透明化・別 ID 体系の導入を遅延する | Accepted |
| [0043](0043-aggregate-to-table-mapping-guidelines.md) | 集約⇔テーブルのマッピング指針（sealed/埋め込み VO のフラット化・CHECK 必須・子テーブル化の境界）を定める | Accepted |
| [0044](0044-adopt-prisma-postgres-for-production-db.md) | 本番 DB プロダクトに Prisma Postgres を採用する（H2 脱却・東京リージョン・標準 JDBC） | Accepted |
| [0045](0045-tbls-db-schema-docs.md) | DB スキーマドキュメントに tbls を採用し CI でドリフトとコメント必須をゲートする | Accepted |
| [0046](0046-adopt-kotlin-lsp-plugin.md) | Claude Code の Kotlin LSP プラグインを採用し kotlin-lsp を mise http バックエンドで配布する | Accepted |
| [0047](0047-aggregate-version-for-optimistic-locking.md) | 楽観ロックの version は集約が保持し save を一本化する | Accepted |
| [0048](0048-per-context-db-schema-namespaces.md) | DB スキーマ名前空間を境界づけられたコンテキスト別に分割する | Accepted |
| [0049](0049-decline-atlas-keep-flyway-toolchain.md) | Atlas（schema-as-code）を現時点では不採用とし Flyway 中心のスキーマツールチェーンを維持する | Accepted |
| [0050](0050-domain-event-publication-after-commit.md) | ドメインイベントは ApplicationEventPublisher で発行し AFTER_COMMIT で購読する | Accepted |
| [0051](0051-transactional-use-case-boundary.md) | トランザクション境界は application 層ユースケースの宣言的 @Transactional で置く | Accepted |
| [0052](0052-validate-constraint-in-separate-migration.md) | VALIDATE CONSTRAINT は後続の別マイグレーションへ分離する | Accepted |
| [0053](0053-foreign-key-backstop-across-aggregates.md) | 集約間の ID 参照に外部キー制約を backstop として張る | Accepted |
| [0054](0054-vacuum-openapi-lint.md) | OpenAPI 仕様の lint に vacuum を採用し CI でドキュメント品質をゲートする | Accepted |
| [0055](0055-patch-coverage-diff-cover-gate.md) | 差分カバレッジ（patch coverage）を diff-cover で 90% ハードゲートする | Accepted |
| [0056](0056-drop-karate-native-resttestclient-e2e.md) | E2E から Karate を撤退し RestTestClient で書き直す | Accepted |
| [0057](0057-gradle-build-health-tooling-not-adopted.md) | Gradle build 健全性チェックの常設ツールは現時点で採用しない | Accepted |
| [0058](0058-non-senbatsu-formation-role.md) | 非選抜（アンダー）を作品単位の Formation ロールとしてモデル化する | Superseded by [0061](0061-sakamichi-non-senbatsu-tracks.md) |
| [0059](0059-sakamichi-tracklist-and-headline-track.md) | 収録曲をトラックリストで持ち見出し曲をトラックの一種として表現する | Accepted |
| [0060](0060-gradle-enhanced-cache-provider-and-cc-persistence.md) | setup-gradle は既定の enhanced キャッシュプロバイダを使う（configuration cache の CI 持ち越しは断念） | Accepted |
| [0061](0061-sakamichi-non-senbatsu-tracks.md) | 非選抜曲をトラック × 編成の 0..\* コレクションとしてモデル化する | Accepted |
| [0062](0062-unique-backstop-plain-add-constraint.md) | 既存テーブルへの UNIQUE backstop は素の ADD CONSTRAINT で行う | Accepted |
| [0063](0063-dprint-config-file-formatting.md) | 設定ファイル（TOML/JSON/YAML）の整形に dprint を採用し lefthook / CI でゲートする | Accepted（一部 [0086](0086-dprint-plugins-via-npm-with-cooldown.md) で改訂） |
| [0064](0064-authn-via-identity-platform-authz-in-app.md) | 認証は GCP Identity Platform に委譲し、認可の権限は自前 DB に持つ | Accepted |
| [0065](0065-claude-code-on-the-web-support.md) | Claude Code on the web を軽量変更ワークフローとして最小サポートする | Accepted |
| [0066](0066-gh-cli-via-gh-token-on-web.md) | Claude Code on the web で gh CLI を GH_TOKEN 認証で使う | Accepted（Project の操作は [0096](0096-no-github-projects-from-cloud-sessions.md) で改めた） |
| [0067](0067-per-player-world-tenant-isolation.md) | プレイヤーごとの世界によるテナント分離 | Accepted |
| [0068](0068-manual-infra-apply-with-notification.md) | infra の HCP Terraform apply を手動承認 + 通知にする（auto_apply 無効化） | Accepted |
| [0069](0069-carried-over-registration-path.md) | 内国産既存馬はシステム境界の移行取り込み経路で血統登録する | Accepted |
| [0070](0070-db-test-cleanup-via-truncate-not-transactional.md) | DB を触るテストの後始末は基底クラスの TRUNCATE に一元化し、@Transactional 分離は採らない | Accepted |
| [0071](0071-pre-push-docker-fail-fast-guard.md) | pre-push の Docker 依存は fail fast ガードで扱い、テストの切り分けは行わない | Accepted |
| [0072](0072-idempotency-key-header-trial.md) | Idempotency-Key ヘッダを 1 エンドポイントで試作する | Accepted |
| [0073](0073-mcp-adapter-local-only-world-scoped.md) | MCP アダプタを local プロファイル限定の世界スコープ探索ツールとして再導入する | Accepted |
| [0074](0074-billing-guardrails-spend-cap-and-budget-alert.md) | 課金ガードレールを Cloud Run spend cap（手設定）と budget alert（Terraform）の二段構えにする | Accepted |
| [0075](0075-gcp-project-id-not-a-secret.md) | GCP プロジェクト ID は秘匿対象にせず、識別子の扱いは開示済みかどうかで分ける | Accepted |
| [0076](0076-browser-e2e-playwright-auth-emulator-boottestrun.md) | ブラウザ E2E を Playwright + Auth Emulator + bootTestRun で組み、ゲート外の独立ワークフローで回す | Accepted |
| [0077](0077-consolidate-web-test-contexts-trading-jwt-decoder-assurance.md) | web 環境を要するテストコンテキストを 1 つに畳み、本番 JwtDecoder Bean 生成の担保を手放す | Accepted |
| [0078](0078-audit-via-admin-activity-detect-only.md) | GCP の監査は Admin Activity ログに委ね、正規ルート外の変更検知だけを足す | Accepted |
| [0079](0079-in-jvm-class-level-test-parallelism.md) | テストを JVM 内のクラス間並列で走らせる（DB / WebMvc は逐次のまま） | Accepted |
| [0080](0080-docker-guard-on-gradle-test-tasks.md) | Docker 到達性ガードを Gradle の Test タスクへ広げる | Accepted |
| [0081](0081-world-id-immutability-via-trigger.md) | world_id の不変性を BEFORE UPDATE トリガで強制する | Accepted |
| [0082](0082-ci-path-filter-rules.md) | CI の paths フィルタは required なワークフローに掛けず、掛けるなら denylist で自身を含める | Accepted |
| [0083](0083-merge-without-admin-bypass.md) | PR は --admin を付けずにマージし、required status check を迂回しない | Accepted |
| [0084](0084-adopt-docker-skills-plugin.md) | Docker 公式の Agent Skills（docker/skills）をプラグインとしてリポジトリ管理で宣言する | Accepted |
| [0085](0085-adopt-gradle-skills-plugin.md) | Gradle 公式の Agent Skills（gradle/gradle-skills）をプラグインとしてリポジトリ管理で宣言する | Accepted |
| [0086](0086-dprint-plugins-via-npm-with-cooldown.md) | dprint プラグインを npm 指定子でピンし、更新時に公開後 7 日の cooldown を置く | Accepted |
| [0087](0087-brought-in-horse-modeling.md) | 持込馬を sealed な種付と出自のバリアントで表し、外国種牡馬は値として埋め込む | Accepted |
| [0088](0088-track-paketo-builder-with-dependabot.md) | Paketo builder をバージョン固定のまま Dependabot で週次更新する | Accepted |
| [0089](0089-production-monitoring-uptime-and-deploy-failure.md) | 本番の監視をサービス停止とデプロイ失敗の検知から始める | Accepted |
| [0090](0090-misuse-detection-via-costly-operation-alerts.md) | 不正利用には、乗っ取りの予防と高くつく操作の即時検知で備える | Accepted |
| [0091](0091-no-preflight-for-data-dependent-migrations.md) | データ依存のマイグレーションに事前検証を設けない | Accepted |
| [0092](0092-twin-live-foals-and-foal-slots.md) | 双子の生産を「産駒あり」の中の印で表し、繁殖成績ごとの登録枠で頭数を縛る | Accepted |
| [0093](0093-openapi-spec-diff-in-pr.md) | PR で OpenAPI 仕様の差分を oasdiff で可視化する（落とすかは保留） | Accepted |
| [0094](0094-prisma-usage-monitoring-via-management-api.md) | 本番 DB の operations の使用量を Management API で毎日見て、閾値で Issue を立てる | Accepted |
| [0095](0095-periodic-refactor-via-routines.md) | 意味の劣化を、routines の週次実行が出す小さなリファクタリング PR で直し続ける | Accepted |
| [0096](0096-no-github-projects-from-cloud-sessions.md) | クラウドのセッションからは GitHub Project を操作せず、REST で済む操作だけを任せる | Accepted |
| [0097](0097-impersonation-for-claude-sessions-only.md) | viewer SA への impersonation を Claude Code セッションだけに掛ける | Accepted |
| [0098](0098-rest-json-camel-case.md) | REST API の JSON プロパティを camelCase に統一する | Accepted |
| [0099](0099-retire-direct-studbook-registration.md) | 国内種付の産駒の血統登録を繁殖成績からの登録に一本化する | Accepted |
| [0100](0100-foal-registration-independent-of-breeding-report.md) | 産駒の血統登録に繁殖成績報告書の提出済みを要求しない | Accepted |
