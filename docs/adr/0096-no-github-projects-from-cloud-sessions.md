# 0096. クラウドのセッションからは GitHub Project を操作せず、REST で済む操作だけを任せる

- Status: Accepted
- Date: 2026-11-30
- Deciders: ptiringo

## Context（背景・課題）

[ADR-0066](0066-gh-cli-via-gh-token-on-web.md) は、Claude Code のクラウドのセッションでも、環境の Secrets に置いた自前の PAT を `GH_TOKEN` として `gh` に使わせれば、Issue / PR・Projects #4・PR のマージまで回せると見込んだ。そのとき GraphQL が 403 になったのは「実装セッション固有のプロキシ制限」で、ユーザーが開くセッションでは起きない見込み、としていた。

ところが、Issue の Priority をクラウドで付けられない場面が続いた（#1037）。2026-11-30 に、クラウドの環境「デフォルト」で動く routine のセッションで、読むだけの切り分けをした。結果は次のとおり。

- `GH_TOKEN` と `GITHUB_TOKEN` には、Secrets に置いた PAT ではなく、14 文字の差し替え用の値（先頭 `prox`）が入っている。プロキシがトークンを差し替えている
- REST の `gh api user` は 200 で `ptiringo` として通る。`X-Oauth-Scopes` は空（ADR-0066 の時点では `repo, project, ...` が出ていた）
- GraphQL は 403。プロキシが本文で次のように明示している: "GitHub GraphQL is not available from Claude Code sessions; use the REST API"
- トークンを外して `gh` で叩いても、素の `curl` で叩いても、GraphQL は 403
- `gh auth status` の「token is invalid」は、この GraphQL の 403 を受けた表示にすぎない

GitHub Projects（v2）の API は GraphQL しかない。したがって、**クラウドのセッションから Project を操作する手段は、こちら側の設定（PAT の発行し直し・スコープ・許可ドメイン）では作れない**。原因は PAT の失効ではない（[ADR-0095](0095-periodic-refactor-via-routines.md) はそう推測していたが、誤りだった）。

取りうる道は 3 つあった。

| 案 | 内容 | 判断 |
| --- | --- | --- |
| **A. クラウドでは Project を操作しない** ← 採用 | Project への追加は組み込みの自動追加に任せ、Priority は手元のセッションで付ける | 運用の変更が最小。困るのは Priority を付ける作業だけ |
| B. Priority を Project のフィールドからラベルへ戻す | REST で付けられる | 廃止した優先度ラベル（[ADR-0011](0011-priority-via-projects-custom-field.md)）に戻ることになり、出所が二重になる |
| C. GitHub Actions に Project の操作を代行させる | クラウドから REST でワークフローを起動する | `GITHUB_TOKEN` はユーザー所有の Project を操作できず（#1019）、PAT を Actions の Secret に置く必要がある。得るものに比べて重い |

## Decision（決定）

- **クラウドのセッションからは GitHub Project を操作しない**。Project への追加は組み込みの自動追加（#1019）が担う。Priority は手元のセッションで `/issue-ops` を回すときに付ける。Priority をフィールドで管理する方針（ADR-0011）は変えない
- **クラウドのセッションに任せる GitHub の操作は、REST の `gh api` で済むものに限る**。PR の作成・コメント・check-runs の参照などが該当する。`gh pr create` / `gh issue list` / `gh project ...` のように GraphQL を使うサブコマンドは使えない前提で手順を書く（先例: `periodic-refactor` スキル）
- **環境の Secrets に置いた `GH_TOKEN`（自前の PAT）に、クラウドで Project を操作させる役目は期待しない**。プロキシが差し替えるため、セッションには届かない。Secrets から外すかどうかは各自の判断とする
- ADR-0066 のうち、`gh` を `mise.toml` で入れる導入方式は引き続き有効とする。「`GH_TOKEN` で Projects・PR のマージまで回せる」という見込みは、この ADR で改める

## Consequences（結果・影響）

- クラウドのセッションが作った Issue（作る場合）や、Actions が立てた Issue は、Priority が未設定のまま Project に入る。手元で `/issue-ops` の一覧を見るときに、「未設定」の段を拾って付ける
- クラウドのセッションは、気づいたことを Issue にせず PR 本文に書く運用（ADR-0095）と噛み合う
- プロキシの方針が変わって GraphQL が通るようになれば、この判断を見直す。その確認は、クラウドで `gh api graphql -f query='{viewer{login}}'` を 1 回叩けば済む
- 実測の詳細は [docs/claude-code-on-the-web.md](../claude-code-on-the-web.md) の「gh CLI（GitHub 操作）」節に置く
