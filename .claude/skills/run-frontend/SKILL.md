---
name: run-frontend
description: toy-box のフロントをローカルで起動するとき、ログインから馬一覧までを Playwright と Auth Emulator で確認するとき、実テナントで手動確認するときに使う。「フロントを起動」「npm run dev」「画面が真っ白」「ログイン画面が出ない」等が合図。
---

# フロント（Vite+React SPA）をローカル起動・駆動する

`frontend/` の軽量 SPA（#612。Firebase Auth でログイン → `GET /api/worlds/{worldId}/bloodHorses` で馬一覧）を起動して動作確認するレシピ。人間向けの詳細は `frontend/README.md` が出所。ここは「起動して駆動する」ときの要点。

## 自動 E2E（ログイン → 世界作成 → 馬一覧）

通しの動作確認には [Playwright E2E](../../../frontend/README.md#自動のブラウザ-e2enpm-run-teste2e) を使う。Docker を起動し、リポジトリルートで次を実行する。Codex の [worktree セットアップ](../../../docs/codex-local.md#新しい-worktree) を済ませていれば、依存と Chromium は導入済み。

```bash
(cd frontend && mise exec java node npm:npm -- npm run test:e2e)
```

Playwright が Auth Emulator・`bootTestRun`・`vite preview` を起動するので、実テナントも `.env.local` も不要。`.env.e2e` を使う。ローカルでは起動済みのサーバーを再利用するため、手動用のサーバーとポートが重複していないか確認する。

## 実テナントで手動起動

開発者が [セットアップ](../../../frontend/README.md#セットアップ) に従って `frontend/.env.local` を用意する。エージェントはこのファイルを読み書きしない。

```bash
cd frontend
npm ci                       # 依存が未導入の場合
npm run dev                  # http://localhost:5173（/api/* を :8080 へ proxy）
```

Node は `mise.toml` の `node`（`mise install` で入る）。

## 最重要の罠: `.env.local` 無し ＝ 白画面

`.env.local`（`VITE_FIREBASE_API_KEY` / `_AUTH_DOMAIN` / `_PROJECT_ID`）が無いと **root div が空のまま＝画面が真っ白**になる。firebase の初期化が config 無しで失敗し、React アプリのマウントごと落ちるため。**dev server のログは正常（`ready in ...`）なのに画面が空**、が指紋。「ビルド失敗」と誤診せず、まず `.env.local` を疑う。config があれば「認証状態を確認中…」→ 未ログインなら `/login` のフォームが出る。

## ブラウザで駆動して確認する

ブラウザで `http://localhost:5173/` を開き、JavaScript 実行後の表示を確認する。

- root が空（`<div id="root"></div>`）→ `.env.local` 欠如か JS エラー（白画面）。
- root に「認証状態を確認中…」や「ログイン」→ React はマウント済み（起動成功）。

dev server は `npm run dev` をバックグラウンド起動し、`curl --retry ... http://localhost:5173/` で ready を待ってから叩く。

## 完全 E2E（実ログイン → 一覧）

フロント単体では一覧データは出ない。追加で3つ要る:

1. **ローカル Postgres**: バックの datasource は実行環境が外部供給する（ADR-0044）。DB を1つ用意し `SPRING_DATASOURCE_URL` / `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` を渡す（Flyway が起動時に schema を作る）。
2. **バック起動**（リポジトリルートで）: `GCP_PROJECT_ID=<projectId> ./gradlew bootRun`（:8080、実 issuer で JWT 検証）。
3. **実 Identity Platform テナント**: email/password サインインを有効化しテストユーザーを作成、その Web config を `.env.local` に。**`projectId` はバックの `GCP_PROJECT_ID` と一致させる**（issuer を揃えないとトークンが 401 になる）。

`localhost:5173` → ログイン → 一覧、で右上のステータスが未ログイン `401` → ログイン後 `200` に変わる（これが PR の手動 E2E）。

## Common Mistakes

| 症状 | 原因・対処 |
|---|---|
| 画面が真っ白・root が空 | `.env.local` 欠如（firebase 初期化失敗）。dev server ログは正常なのが指紋。 |
| 「認証状態を確認中…」で固まる | ダミー/実在しない `projectId`。onAuthStateChanged が解決しない。実テナントが要る。 |
| 一覧が空 / 401 のまま | バック未起動・DB 未接続・トークン不正（フロント `projectId` とバック `GCP_PROJECT_ID` の不一致）。 |
| `npm run dev` が node 無しで落ちる | `mise install` で `node` を入れる。 |
