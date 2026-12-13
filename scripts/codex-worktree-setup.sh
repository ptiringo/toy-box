#!/usr/bin/env bash
# 信頼したローカル環境を選択したとき、worktree 単位で依存を用意する。
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
mise trust mise.toml
mise install --locked
mise run bootstrap
cd frontend
mise exec -- npm ci
mise exec -- npx --no-install playwright install chromium
