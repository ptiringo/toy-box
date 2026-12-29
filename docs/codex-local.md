# Codex のローカル開発

## 新しい worktree

Git、mise、Python 3、jq と Docker Compose を使える環境で Docker を起動する。Desktop のローカル環境で `toy-box` を選ぶと、[セットアップ](../scripts/codex-worktree-setup.sh) がこのリポジトリの mise ツール、Lefthook、フロントの npm 依存、Playwright Chromium を用意する。CLI ではリポジトリルートで `bash scripts/codex-worktree-setup.sh` を実行する。スクリプトが `mise.toml` を信頼するため、実行前にチェックアウトの内容を確認する。

準備ができたら次のコマンドで Docker 接続、バックエンド、ブラウザを確認する。Gradle キャッシュへの書き込みや Docker 接続で実行許可を求められたら対象コマンドを確認する。

```bash
docker info --format '{{.ServerVersion}}'
mise exec java -- ./gradlew check --no-daemon
(cd frontend && mise exec java node npm:npm -- npm run test:e2e)
```

実テナントでの手動ログインには、開発者が worktree の `frontend/.env.local` を用意する。値とコピー元は [フロントエンドのセットアップ](../frontend/README.md#セットアップ) を参照。自動 E2E はコミット済みの `.env.e2e` と Auth Emulator を使う。

## 編集・検証

初回と定義変更時は Codex の `/hooks` で [プロジェクトフック](../.codex/hooks.json) のコマンドと呼び出し先を確認して信頼する。`PostToolUse` 1 件と `Stop` 2 件が対象。リンクされた worktree では [Codex がメインのチェックアウト側の定義を参照する場合がある](https://developers.openai.com/codex/hooks/)。一覧が空ならメイン側にも定義が入っているか確認し、更新後に新しいセッションを開く。

patch とシェルでの編集後に EditorConfig、dprint、Terraform fmt、workflow lint が動く。ターン終了時は未コミットの Kotlin・Java 変更で Gradle check、Terraform 変更で validate と Trivy を実行する。未追跡の新規ファイルも対象。自動実行できない場合はリポジトリルートで次のコマンドを実行する。

```bash
mise exec -- python3 scripts/codex-post-edit.py
ORG_GRADLE_PROJECT_useTemporaryBuildDir=true TOY_BOX_STOP_STATE_DIR=.gradle/toy-box-hooks mise exec -- .claude/hooks/stop-kotlin-quality.sh
TOY_BOX_STOP_STATE_DIR=.gradle/toy-box-hooks mise exec -- .claude/hooks/stop-terraform-validate.sh
```

編集後の検査は前回から更新されたファイルだけを扱う。終了時の検査は同じ差分で一度失敗すると再実行を省く。スキップ時の終了コード 0 は修正確認には使えない。環境だけを直したときは `./gradlew check` などの検査を直接実行する。

Kotlin の型や参照エラーを編集途中で確かめるには `mise exec java -- ./gradlew :compileKotlin :compileTestKotlin` を使う。本番コードとテストのファイル・行番号が診断に出る。IDE での定義ジャンプや補完には、プロジェクトが mise で供給する JetBrains Kotlin LSP（`kotlin-lsp --stdio`）を使える。

### macOS の Codex での Gradle 出力先

ワークスペース内のシークレットを再帰的に保護すると、macOS のサンドボックスでは空のディレクトリの削除も拒否されることがある（[上流の報告](https://github.com/openai/codex/issues/61761)）。Kotlin の再コンパイルやテスト結果の更新時にこの制限に触れるため、Codex では Gradle のプロジェクトプロパティ `useTemporaryBuildDir` を有効にして JVM の一時領域に出力する。

手動実行と Lefthook には [.codex/config.toml](../.codex/config.toml) の `shell_environment_policy.set` から `ORG_GRADLE_PROJECT_useTemporaryBuildDir=true` を渡す。Stop フックにはシェルの設定が引き継がれない場合があるため、[.codex/hooks.json](../.codex/hooks.json) の Kotlin 検査にも同じ値を指定する。

[Gradle の設定](../settings.gradle.kts) は macOS で `CI` が未設定かつプロパティが `true` のときだけ一時領域を使う。通常のターミナルでは `./gradlew check -PuseTemporaryBuildDir=true` で同じ動作を試せる。既定の出力先と CI の出力先はリポジトリ内の `build/` と `detekt-rules/build/` のまま。

Codex 内でも `./gradlew check` などの実行方法は同じ。出力先は worktree の絶対パスごとに分かれる。成果物を探すときは実行した環境で次のコマンドを使う。

```bash
./gradlew -q :properties --property buildDir
./gradlew -q :detekt-rules:properties --property buildDir
```

テスト結果や Kover のレポート、`openapi.json`、`reports/replay/reconciliation.md` は表示されたルートプロジェクトの出力先から辿る。片付けるときは同じ環境で `./gradlew clean` を実行する。一時領域は OS が削除することがあるため、残したいレポートは別途保存する。

## MCP とスキル

新規セッションの `/mcp` で Context7 と Terraform が表示されることを確認する。ライブラリ検索と provider 検索をそれぞれ試す。サーバーの版や接続先を変えるときは [Claude 用の定義](../.mcp.json) と [Codex 用の定義](../.codex/config.toml) を合わせる。Terraform MCP は Docker でレジストリを参照する。HCP の run を見る手順は下記を使う。

プロジェクト固有のスキルは `.agents/skills` から [.claude/skills](../.claude/skills) を参照する。Codex のスキル一覧で `issue-ops` や `run-frontend` を確認できる。追加の編集・レビュー支援が必要なときは、[Docker 公式スキル](https://github.com/docker/skills/tree/v0.3.0) と [Gradle 公式スキル](https://github.com/gradle/gradle-skills/tree/1.0.0) の Codex 導入手順を利用できる。

## 権限と疎通確認

`toy-box` 権限プロファイルは workspace の `.env`・`.env.local`・`.env.*.local` の読み書きを制限する。Codex の `/status` で適用中のプロファイルを確認する。個人の旧 `sandbox_mode` 設定や管理ポリシーで別プロファイルが適用される場合は、その設定側で同じ制限を有効にする。sandbox 外で実行するコマンドはこのファイル制限の対象外なので、許可するコマンドの入力を確認する。

読み取り禁止ルールがあると、[Codex は昇格後も読み取り禁止と通信制限を維持する](https://github.com/openai/codex/pull/49353)。このため `require_escalated` を承認しても `gh` が名前解決に失敗することがある。[プロジェクト設定](../.codex/config.toml) の `exec_permission_approvals` で、既定の通信制限を保ちつつコマンドごとに通信を申請できるようにしている。

設定変更後は新しい Codex セッションで `gh api rate_limit --jq .resources.graphql.remaining` の実行を依頼する。Codex は `exec_command` に `sandbox_permissions: "with_additional_permissions"` と `additional_permissions: {"network":{"enabled":true}}` を指定する。残り回数が数値で返れば GitHub API への接続に成功している。申請方法が選べない場合は、リポジトリルートで `codex features list` の `exec_permission_approvals` が `true` か確認する。この機能は開発中で、クライアントによっては利用できない。

## GCP と HCP の参照

[プロジェクト設定](../.codex/config.toml) は Codex のシェルで gcloud と Google provider の viewer SA impersonation を指定する。人のシェルで認証を済ませ、Codex で `gcloud projects describe ptiringo-toy-box --format='value(projectId)'` を実行して viewer SA の警告と成功を確認する。アプリ deploy は GitHub Actions、infra apply は HCP run で行う。[GCP 操作規約](../.claude/rules/gcp-guardrails.md)

HCP Terraform は Claude Code と同じ `tfctl auth login` の認証を使う（[ADR-0034](adr/0034-adopt-tfctl-cli.md)）。ログイン済みなら追加設定は不要。未認証の場合は開発者が端末で `tfctl auth login` を実行する。Codex で `tfctl get workspaces -o ptiringo-tech` に `toy-box` が表示されることを確認し、[hcp-run-inspect](../.claude/skills/hcp-run-inspect/SKILL.md) に沿って run の状態や plan の変更件数を取得する。

共用の認証にはログインしたユーザーの権限がある。run / plan の確認には `tfctl get`、`tfctl run status`、`tfctl api` の GET だけを使う。Codex の [コマンドルール](../.codex/rules/cloud.rules) は sandbox 外での直接実行に適用される。引数の並びやシェルでのラップによって照合範囲が変わるため、コマンドを直接実行し、許可時に対象と操作を確認する。
