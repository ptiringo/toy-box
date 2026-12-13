#!/usr/bin/env bash
# HCP の Read トークンを渡したプロセス内で、対象コミットの plan 件数だけを取得する。
set -euo pipefail
sha=$(git rev-parse --verify --end-of-options "${1:-HEAD}^{commit}")
: "${TOY_BOX_HCP_READ_TOKEN:?toy-box workspace の Read トークンをこのコマンドに渡してください}"
export TFCTL_TOKEN="$TOY_BOX_HCP_READ_TOKEN"
export TFCTL_HOSTNAME=app.terraform.io
export TFCTL_CONFIG_DIR
TFCTL_CONFIG_DIR=$(mktemp -d)
export TFCTL_SKIP_MIGRATE=1
trap 'rm -r -- "$TFCTL_CONFIG_DIR"' EXIT

workspace=$(tfctl api /organizations/ptiringo-tech/workspaces/toy-box --jq '
  .data | select(.attributes.permissions."can-read-run" == true
             and .attributes.permissions."can-update" == false
             and .attributes.permissions."can-queue-apply" == false
             and .attributes.permissions."can-queue-run" == false) | .id')
if [[ ! "$workspace" =~ ^ws-[[:alnum:]]+$ ]]; then
    echo "workspace の Read 権限を確認できませんでした。" >&2
    exit 1
fi
plans=$(tfctl api "/workspaces/$workspace/runs?search%5Bcommit%5D=$sha" \
    --jq '.data[] | .relationships.plan.data.id // empty')
if [[ -z "$plans" ]]; then
    echo "このコミットに対応する plan はありません。"
    exit 0
fi
while IFS= read -r plan; do
    if [[ ! "$plan" =~ ^plan-[[:alnum:]]+$ ]]; then
        echo "plan ID を確認できませんでした。" >&2
        exit 1
    fi
    tfctl api "/plans/$plan" --jq '.data | {id, status:.attributes.status, add:.attributes."resource-additions", change:.attributes."resource-changes", destroy:.attributes."resource-destructions"}'
done <<< "$plans"
