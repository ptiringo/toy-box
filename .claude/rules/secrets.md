---
paths:
  - "fnox.toml"
  - "mise.toml"
  - ".claude/rules/secrets.md"
---

# シークレット管理規約（mise + fnox）

ローカル開発で必要なシークレットは、平文で `~/.zshrc` 等に `export` せず、**暗号化保管／外部参照＋必要時だけ環境変数へ展開**する。仕組みは mise で管理する [fnox](https://fnox.jdx.dev/)（mise 作者 jdx 製）で統一する。

現在定義しているシークレットは **`TFE_TOKEN`（HCP Terraform の API トークン）だけ**で、使い手は読み取り専用の MCP サーバ `hcp-terraform`（`.mcp.json`）である。`.mcp.json` が `fnox exec -- docker run -e TFE_TOKEN ...` で起動するので、手で展開する場面は無い（[ADR-0098](../../docs/adr/0098-hcp-terraform-read-only-mcp.md)）。GitHub 操作は `gh` CLI の自前認証（[ADR-0001](../../docs/adr/0001-drop-github-mcp-use-gh-cli.md)）、tfctl は `tfctl auth login` の自前ストア（[ADR-0034](../../docs/adr/0034-adopt-tfctl-cli.md)）に委ねるので、どちらも fnox の対象外。

`TFE_TOKEN` には、HCP の User Settings → Tokens で発行した user token を 1Password に保存して使う（アイテム種別「API 認証情報」なら `credential` フィールドに入る）。参照先は `fnox.toml` の `TFE_TOKEN` を見る。自分の vault で別の場所に置くなら、`fnox.toml` は書き換えず、gitignore 済みの `fnox.local.toml` に同じキーで `op://` 参照を書いて上書きする（どのファイルが効いているかは `fnox list --sources`）。HCP 上の権限は発行者と同じなので、書き込みを防いでいるのは MCP 側で書き込み系の道具を登録しないことだけである。有効期限を付けて発行し、切れたら 1Password 側の値だけ差し替える（`fnox.toml` は変えない）。

## バックエンド: 1Password（案C）

シークレットの実体は 1Password の Vault に保管し、`fnox.toml` には **`op://` 参照のみ**を書く（平文も暗号化値も置かない）。fnox は値の解決時に 1Password CLI (`op`) を `op inject` 経由で呼び出す。

- **サービスアカウントトークンは不要**: `op` がサインイン済み（デスクトップアプリ連携 or `op signin`）であれば、`OP_SERVICE_ACCOUNT_TOKEN` なしで解決できる。これにより「トークンのブートストラップ（鶏卵問題）」と「個人プランでのサービスアカウント可用性」の懸念を回避している。
- `fnox.toml` は参照のみのため **git にコミットしてよい**（チーム共有時も各自の `op` セッションで解決される）。

## 前提セットアップ（初回のみ）

1. **1Password デスクトップアプリの CLI 連携を有効化**
   - 1Password アプリ → 設定 → 開発者 →「1Password CLI と連携」をオン（生体認証で `op` が解錠される）。
   - 確認: `op whoami`（サインイン済みアカウントが表示されること）。
2. **シークレットの実体を 1Password に保管**
   - 任意の Vault にシークレットを保存し、その参照（`op://<vault>/<item>/<field>`）を `fnox.toml` の `value` に設定する。
   - 例: `op://Private/GCP service account/credential`
   - 各シークレットは最小権限で発行する。

## 日常運用

### シークレットの確認・追加

```bash
# 定義済みシークレットの一覧（値は解決せず参照のみ表示）
fnox list

# 値が解決できるか確認（op サインインが必要）
fnox get <ENV_NAME>

# 設定の健全性チェック
fnox doctor

# 新しいシークレット参照を追加（実トークンは 1Password 側に保存済みにしておく）
fnox set <ENV_NAME> "op://<vault>/<item>/<field>" --provider onepass
```

> Claude Code の Bash サンドボックス内からは `op` がデスクトップアプリのソケットに到達できずエラーになる。`fnox` / `op` をローカルで実行・検証する際はサンドボックスを無効化して実行する（Claude Code では当該コマンドをサンドボックス無効で実行する）。

### プロセスへの env 供給

シークレットを必要とするプロセスには、`fnox exec` で**起動時のみ env に展開**して渡す（永続化しない）。

```bash
# このセッション/プロセスの間だけ env に展開され、終了後は環境に残らない
fnox exec -- <command>
```

**代替: cd 時の自動ロード（`fnox activate`）**

```bash
# ~/.zshrc
eval "$(fnox activate zsh)"
```

プロジェクトディレクトリに `cd` した時点で env が自動ロードされる。ただし対話シェルの環境に値が載るため、「必要時だけ展開し永続化しない」方針には `fnox exec` のほうが忠実。

> **GitHub 操作は対象外**: GitHub の issue / PR 操作は `gh` CLI で行う方針（[ADR-0001](../../docs/adr/0001-drop-github-mcp-use-gh-cli.md)）のため、PAT も env 補間も `fnox exec -- claude` も不要。

## git / gitleaks との整合

- `fnox.toml` は **コミット対象**（`op://` 参照のみで秘密情報を含まない）。`.gitignore` で除外しない。
- gitleaks は `op://` 参照を秘密として誤検知しない（pre-commit の gitleaks スキャンと整合）。
- 実トークンを誤って `fnox.toml` や設定ファイルに直接書かないこと（必ず参照 / env 補間を使う）。

## 関連ファイル

- `mise.toml` — fnox をツールとして管理
- `fnox.toml` — プロバイダ定義とシークレット参照（`op://`）。現状は `TFE_TOKEN` のみ
- `.claude/settings.local.json` — サンドボックス設定
