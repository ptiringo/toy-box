# toy-box 開発ガイド

Kotlin / Spring Boot / PostgreSQL の API と、Vite / React のフロントエンドを開発する。全体の設計と運用方針は [CLAUDE.md](CLAUDE.md)、決定の経緯は [ADR](docs/adr/README.md) を参照する。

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

コメントとドキュメントは日本語、識別子は英語で書く。コミットメッセージは日本語の Conventional Commits 形式とし、本文にファイルごとの変更内容を書く。GitHub 操作には `gh` を使う。Issue の起票や優先度変更は [Issue 操作手順](.claude/skills/issue-ops/SKILL.md) を参照する。

## 開発と検証

- 初回セットアップと mise の実行方法は [README](README.md#前提) を参照する。JDK 25 と Docker の疎通は [Codex の worktree の手順](README.md#codex-のローカル-worktree) で確認する。
- Kotlin の変更はルートで `./gradlew check` を実行する。作業中にテストを絞る場合は `./gradlew :test --tests 'クラス名'` を使う。DB ドキュメントに影響する変更では `./gradlew generateDbDoc` で再生成し、`./gradlew checkDbDoc` で検証する。
- フロントの変更は `frontend/` で `npm run lint`、`npm test`、`npm run build` を実行する。ログインから一覧までの確認には `npm run test:e2e` を使う。
- 変更対象に応じて [Lefthook](lefthook.yml) と [GitHub Actions](.github/workflows/) の既存チェックを実行する。実行できなかった項目と理由は作業報告に記載する。
- GCP の確認には読み取り用の認証を使う。アプリのデプロイは GitHub Actions、インフラの適用は HCP Terraform の正規ルートを使う。
