# 0098. HCP Terraform の run / plan を読み取り専用の MCP で読む（PR の run 探しと属性の差分は tfctl のまま）

- Status: Accepted
- Date: 2026-12-10
- Deciders: Matsui

## Context（背景・課題）

HCP Terraform の run / plan の確認は tfctl（[ADR-0034](0034-adopt-tfctl-cli.md)）で行ってきた。手順はスキル `hcp-run-inspect` にあるが、`tfctl api` に URL と jq を毎回組み立てて渡す必要があり、確認のたびに手間がかかる。そこで #1064 で、terraform-mcp-server の HCP Terraform 用の道具（terraform toolset）に寄せられないかを評価した。

評価は 2026-12-09 に、その時点の最新版 v1.4.1 で実際に呼び出して行った。分かったことは次のとおり。

- **run の ID が分かれば、状態と変更数は読める**。`get_run_details` / `get_plan_details` は、PR の speculative run も含めて読めた。`get_plan_logs` は、どのリソースにどの操作（update 等）が計画されているかまで出す。ただし refresh の行が大半を占め、1 回で約 60KB ある。
- **PR の speculative run は見つけられない**。`list_runs` の絞り込みは `workspace_name` / `vcs_username` / `status` だけで、commit では絞れない。HCP の既定の run 一覧は post-merge run しか返さない（PR #1133 の run も出なかった）。未リリースの main（v1.5.0 相当）の実装を読んでも、引数は同じだった。HCP が GitHub に付けるコミットステータスのリンクも集約ページ（`acs-…`）止まりで、run の ID はたどれない。
- **どの属性が変わるかは、安全に読む手段がない**。読めるのは `get_plan_json_output` だけだが、これは plan の JSON をそのまま返す。plan の JSON には sensitive な変数値と属性値が平文で入る。MCP の応答は会話と transcript にそのまま残るため、使えない。
- **既定設定のままだと、書き込み系の道具も登録されうる**。v1.4.1 の `--toolsets` の既定は `all` で、トークンが渡れば HCP 用の道具（書き込み系を含む）が全部登録される。トークンは `TFE_TOKEN` のほか `~/.terraform.d/credentials.tfrc.json` からも読む。既存の `terraform`（registry 用）サーバは、何も指定せずに起動していた（docker で起動しているので、今はホストの資格情報ファイルはコンテナから見えない）。

tfctl 側も確認した。v0.4.0 が最新で、`tfctl get runs` も commit では絞れない。同梱のエージェント向けスキル（`tfctl harness`）にも、speculative run や plan の JSON を扱う手順は無い。

検討した代替案と、採らなかった理由:

- **PR 番号から属性の差分までを 1 本でたどるスクリプトを作る**: 上の 2 つの穴を直接埋められる。しかし tfctl も MCP も pre-1.0 か、それに近い速さで動いており、上流が改善したときに古い迂回策だけが残りやすい。不便は手順を知っていれば回せる程度なので、固定化は見送った。
- **MCP を入れない**: run の状態・変更数・ログを、会話の中で URL と jq を組まずに読めるという利点を捨てることになる。読み取りに限れば、上流の変化に追従するのは MCP 側の責務になる。

## Decision（決定）

HCP Terraform 用の MCP サーバ `hcp-terraform` を `.mcp.json` に追加し、**読み取り専用の道具だけを登録する**。tfctl は、MCP でできない 2 か所（PR の run を探す・属性の差分を見る）と、操作に引き続き使う。

### 登録する道具は `--tools` で列挙する（書き込み系は登録しない）

`--tools` に列挙した道具だけが登録される。書き込み系（create / update / delete / attach / `create_run` など）は列挙しないので、サーバに存在しない。`ENABLE_TF_OPERATIONS` のような実行時フラグに頼らない。列挙の出所は `.mcp.json` で、ここには転記しない。

読み取り系でも、次の 3 つは列挙しない。

- `get_plan_json_output`: sensitive な値が平文で入る（上記）。
- `get_sentinel_mock`: plan のデータを元にしたモックで、同じく変数値を含みうる。
- `list_state_versions` / `get_state_version`: state にはリソースの秘密値が平文で入る。

### トークンは fnox + 1Password で渡す

`TFE_TOKEN` の `op://` 参照を `fnox.toml` に置き、サーバは `fnox exec -- docker run -e TFE_TOKEN ...` で起動する（[ADR-0004](0004-secrets-fnox-1password.md)）。トークンは起動時にだけ env に展開され、コンテナには `-e TFE_TOKEN` で名前だけ渡すので、コマンドラインに値が出ない。

ADR-0034 は「tfctl のトークンは fnox の対象外」としていた。tfctl についてはそのまま有効である。MCP サーバは「他プロセスへ env で注入するシークレット」そのもので、ADR-0034 が fnox に残した役割に当たる。

トークンは HCP の user token で、HCP 上の権限は発行者と同じになる。書き込みを防いでいるのは、MCP サーバに書き込み系の道具を登録しないことだけである。

### 既存の `terraform`（registry 用）サーバは `--toolsets=registry` に絞る

既定の `all` のままだと、将来トークンを渡したりファイルをマウントしたりしたときに、HCP 用の道具（書き込み系を含む）が黙って登録される。registry の道具だけを使う意図を明示しておく。あわせてイメージを `hcp-terraform` と同じ v1.4.1 に揃える。

### ADR-0034 の「MCP との棲み分け」を改訂する

ADR-0034 の「MCP = レジストリの読み、tfctl = 操作」を、次のように改める。

- MCP（`terraform`）: レジストリ / プロバイダ / モジュールのドキュメント参照
- MCP（`hcp-terraform`）: run / plan / apply / workspace / 変数の読み取り（ID か workspace 名が分かっているもの）
- tfctl: PR の speculative run を commit で探す（`search[commit]`）、属性の差分を見る（plan の JSON を手元に落として読み、読んだら消す）、操作

ADR-0034 のそれ以外（tfctl の採用、mise の http バックエンドでの管理、tfctl 自身の認証）は変えない。

## Consequences（結果・影響）

- run の状態・変更数・ログ・apply の結果を、会話の中で道具を呼ぶだけで読めるようになる。
- PR の run 探しと属性の差分は、従来どおり tfctl の手順（スキル `hcp-run-inspect`）で行う。2 本立てになる。
- **再評価の条件**: 次のどちらかが上流で入ったら、tfctl の手順を MCP に寄せられないか見直す（#1064 で追う）。
  - `list_runs` が commit（または speculative run）で絞れるようになる
  - plan の JSON から sensitive な値を伏せて返せるようになる
- **起動の前提**: `fnox` と `op`（1Password のデスクトップ連携）と Docker が要る。揃わない環境（クラウドのセッション等）では `hcp-terraform` は起動に失敗するだけで、`terraform`（registry）はトークン無しで動く。サーバを分けたのはこのため。
- **HCP に届かないとき**: サーバは起動するが、HCP 用の道具は 1 つも登録されない（エラーにはならず、道具が無い状態になる）。障害時に道具が見えないのは、この挙動による。
- **保守コスト**: 道具の名前が変わると、`--tools` の列挙から外れて静かに消える。イメージを上げるときは、MCP の `tools/list` で列挙どおりに登録されることを確かめる。
- 各開発者は HCP の user token を発行して 1Password に保存し、`fnox.toml` の参照先に合わせる（運用は `.claude/rules/secrets.md`）。
