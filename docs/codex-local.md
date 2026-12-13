# Codex のローカル開発

## 新しい worktree

Desktop のローカル環境で `toy-box` を選ぶ。信頼したチェックアウトで [セットアップ](../scripts/codex-worktree-setup.sh) が mise のツール、Lefthook、フロントの npm 依存、Playwright Chromium を用意する。CLI ではリポジトリルートから同じスクリプトを実行する。Docker を起動し、コマンドからデーモンに到達できることを確認する。Gradle キャッシュへの書き込みや Docker 接続で実行許可を求められたら対象コマンドを確認する。

```bash
docker info --format '{{.ServerVersion}}'
mise exec java -- ./gradlew check --no-daemon
(cd frontend && mise exec -- npm run test:e2e)
```

実テナントでの手動ログインには、開発者が worktree の `frontend/.env.local` を用意する。値とコピー元は [フロントエンドのセットアップ](../frontend/README.md#セットアップ) を参照。自動 E2E はコミット済みの `.env.e2e` と Auth Emulator を使う。

## 編集・検証

初回と定義変更時は Codex の `/hooks` から [プロジェクトフック](../.codex/hooks.json) を確認して信頼する。patch とシェルでの編集後に EditorConfig、dprint、Terraform fmt、workflow lint が動く。ターン終了時は未コミットの Kotlin・Java 変更で Gradle check、Terraform 変更で validate と Trivy を実行する。重い検査だけを手で再現するコマンドは [開発ガイド](../AGENTS.md#開発コマンド) を参照。

Kotlin の型や参照エラーを編集途中で確かめるには `mise exec java -- ./gradlew :compileKotlin :compileTestKotlin` を使う。本番コードとテストのファイル・行番号が診断に出る。IDE での定義ジャンプや補完には、プロジェクトが mise で供給する JetBrains Kotlin LSP（`kotlin-lsp --stdio`）を使える。

## MCP とスキル

新規セッションの `/mcp` で Context7 と Terraform が表示されることを確認する。ライブラリ検索と provider 検索をそれぞれ試す。サーバーの版や接続先を変えるときは [Claude 用の定義](../.mcp.json) と [Codex 用の定義](../.codex/config.toml) を合わせる。Terraform MCP は Docker でレジストリを参照する。HCP の run を見る手順は下記を使う。

プロジェクト固有のスキルは `.agents/skills` から [.claude/skills](../.claude/skills) を参照する。Codex のスキル一覧で `issue-ops` や `run-frontend` を確認できる。追加の編集・レビュー支援が必要なときは、[Docker 公式スキル](https://github.com/docker/skills/tree/v0.3.0) と [Gradle 公式スキル](https://github.com/gradle/gradle-skills/tree/1.0.0) の Codex 導入手順を利用できる。

## GCP と HCP の参照

[プロジェクト設定](../.codex/config.toml) は Codex のシェルで gcloud と Google provider の viewer SA impersonation を指定する。人のシェルで認証を済ませ、Codex で `gcloud projects describe ptiringo-toy-box --format='value(projectId)'` を実行して viewer SA の警告と成功を確認する。アプリ deploy は GitHub Actions、infra apply は HCP run で行う。[GCP 操作規約](../.claude/rules/gcp-guardrails.md)

HCP の plan 確認には toy-box workspace の **Read 権限**を持つトークンを用意し、`TOY_BOX_HCP_READ_TOKEN` として [fnox](../.claude/rules/secrets.md) などで必要なプロセスに渡す。`scripts/codex-hcp-plan.sh <commit>` が workspace の更新・run 開始・apply 権限を確認し、そのコミットの plan の増減件数を返す。認証情報は個人のシークレット管理に置く。

Codex の [コマンドルール](../.codex/rules/cloud.rules) は sandbox 外での直接実行に適用される。引数の並びやシェルでのラップによって照合範囲が変わるため、API へのアクセスは viewer SA と HCP Read 資格情報で制限する。認証主体を差し替えるフラグや個人の書き込み用トークンを使用しない。

`toy-box` 権限プロファイルは workspace の `.env`・`.env.local`・`.env.*.local` の読み書きを制限する。Codex の `/status` で適用中のプロファイルを確認する。個人の旧 `sandbox_mode` 設定や管理ポリシーで別プロファイルが適用される場合は、その設定側で同じ制限を有効にする。sandbox 外で実行するコマンドはこのファイル制限の対象外なので、許可するコマンドの入力を確認する。
