#!/usr/bin/env bash
# 信頼したローカル環境を選択したとき、worktree 単位で依存を用意する。
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
for tool in mise python3 jq; do
    if ! command -v "$tool" >/dev/null; then
        echo "セットアップと品質フックに必要な ${tool} が見つかりません。" >&2
        exit 1
    fi
done
mise trust mise.toml
# 個人の mise 設定にあるツールは worktree の導入対象に含めない。
missing=$(mise ls --local --missing --json | jq -r 'keys[]')
while IFS= read -r tool; do
    [[ -n "$tool" ]] || continue
    if [[ "$tool" == http:kotlin-lsp || "$tool" == http:tfctl ]]; then
        # OS 別の URL・checksum は mise.toml にも固定されている（#762）。
        MISE_LOCKFILE=0 mise install "$tool"
    else
        mise install --locked "$tool"
    fi
done <<< "$missing"
mise run --skip-tools bootstrap
cd frontend
mise exec node npm:npm -- npm ci
mise exec node npm:npm -- npx --no-install playwright install chromium
