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
TOY_BOX_STOP_STATE_DIR=.gradle/toy-box-hooks mise exec -- .claude/hooks/stop-kotlin-quality.sh
TOY_BOX_STOP_STATE_DIR=.gradle/toy-box-hooks mise exec -- .claude/hooks/stop-terraform-validate.sh
```

編集後の検査は前回から更新されたファイルだけを扱う。終了時の検査は同じ差分で一度失敗すると再実行を省く。スキップ時の終了コード 0 は修正確認には使えない。環境だけを直したときは `./gradlew check` などの検査を直接実行する。

Kotlin の型や参照エラーを編集途中で確かめるには `mise exec java -- ./gradlew :compileKotlin :compileTestKotlin` を使う。本番コードとテストのファイル・行番号が診断に出る。IDE での定義ジャンプや補完には、プロジェクトが mise で供給する JetBrains Kotlin LSP（`kotlin-lsp --stdio`）を使える。

## MCP とスキル

新規セッションの `/mcp` で Context7 と Terraform が表示されることを確認する。ライブラリ検索と provider 検索をそれぞれ試す。サーバーの版や接続先を変えるときは [Claude 用の定義](../.mcp.json) と [Codex 用の定義](../.codex/config.toml) を合わせる。Terraform MCP は Docker でレジストリを参照する。HCP の run を見る手順は下記を使う。

プロジェクト固有のスキルは `.agents/skills` から [.claude/skills](../.claude/skills) を参照する。Codex のスキル一覧で `issue-ops` や `run-frontend` を確認できる。追加の編集・レビュー支援が必要なときは、[Docker 公式スキル](https://github.com/docker/skills/tree/v0.3.0) と [Gradle 公式スキル](https://github.com/gradle/gradle-skills/tree/1.0.0) の Codex 導入手順を利用できる。

## GCP と HCP の参照

[プロジェクト設定](../.codex/config.toml) は Codex のシェルで gcloud と Google provider の viewer SA impersonation を指定する。人のシェルで認証を済ませ、Codex で `gcloud projects describe ptiringo-toy-box --format='value(projectId)'` を実行して viewer SA の警告と成功を確認する。アプリ deploy は GitHub Actions、infra apply は HCP run で行う。[GCP 操作規約](../.claude/rules/gcp-guardrails.md)

HCP の plan 確認には toy-box workspace の **Read 権限**を持つトークンを用意し、`TOY_BOX_HCP_READ_TOKEN` として [fnox](../.claude/rules/secrets.md) などで必要なプロセスに渡す。`scripts/codex-hcp-plan.sh <commit>` は run の参照が可能で、workspace の更新・run 開始・apply が不可の場合に、そのコミットの plan の状態と変更件数を返す。認証情報は個人のシークレット管理に置く。

Codex の [コマンドルール](../.codex/rules/cloud.rules) は sandbox 外での直接実行に適用される。引数の並びやシェルでのラップによって照合範囲が変わるため、API へのアクセスは viewer SA と HCP Read 資格情報で制限する。認証主体を差し替えるフラグや個人の書き込み用トークンを使用しない。

`toy-box` 権限プロファイルは workspace の `.env`・`.env.local`・`.env.*.local` の読み書きを制限する。Codex の `/status` で適用中のプロファイルを確認する。個人の旧 `sandbox_mode` 設定や管理ポリシーで別プロファイルが適用される場合は、その設定側で同じ制限を有効にする。sandbox 外で実行するコマンドはこのファイル制限の対象外なので、許可するコマンドの入力を確認する。
