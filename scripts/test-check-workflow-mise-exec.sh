#!/usr/bin/env bash
# CI ワークフローの mise 呼び出し検査の回帰テスト（#929）。
# 一時 YAML の字面だけを検査し、fixture 内のコマンドは実行しない。追加ツール不要。
set -euo pipefail

script_dir=$(cd "$(dirname "$0")" && pwd)
checker="${script_dir}/check-workflow-mise-exec.sh"
fixture_dir=$(mktemp -d "${TMPDIR:-/tmp}/toybox-workflow-mise.XXXXXX")
trap 'rm -rf -- "${fixture_dir}"' EXIT
mkdir -p "${fixture_dir}/.github/workflows"
cd "${fixture_dir}"
fixture=.github/workflows/test.yml

assert_clean() {
  local label="$1"
  shift
  local actual_status=0 actual_output
  actual_output=$("${checker}" "$@" 2>&1) || actual_status=$?
  if [ "${actual_status}" -ne 0 ] || [ -n "${actual_output}" ]; then
    printf 'FAIL: %s (expected exit=0, actual exit=%s)\n%s\n' "${label}" "${actual_status}" "${actual_output}" >&2
    exit 1
  fi
  printf 'PASS: %s\n' "${label}"
}

assert_violation() {
  local label="$1" expected_line="$2"
  local actual_status=0 actual_output
  actual_output=$("${checker}" "${fixture}" 2>&1) || actual_status=$?
  if [ "${actual_status}" -ne 1 ] || ! printf '%s\n' "${actual_output}" | grep -Fq -- "${expected_line}"; then
    printf 'FAIL: %s (expected exit=1, actual exit=%s)\nexpected line: %s\nactual output: %s\n' \
      "${label}" "${actual_status}" "${expected_line}" "${actual_output}" >&2
    exit 1
  fi
  printf 'PASS: %s\n' "${label}"
}

# ジョブ名・行頭コメント・ブロックを抜けた env は実行コマンドではない。
cat > "${fixture}" <<'EOF'
name: mise exec / mise run
jobs:
  lint:
    steps:
      - name: mise tasks run
        run: ec
      - run: |
          # mise run は使わない
          shellcheck script.sh
        env:
          NOTE: mise r lint
      - run: mise tasks ls
      - run: mise runner
      - run: not-mise run
EOF
printf 'run: mise exec -- ec\n' > lefthook.yml
assert_clean '直接呼び出し、名前、コメント、run外、類似語' "${fixture}"
assert_clean '引数なしの全ワークフロー検査では lefthook を見ない'

# 直書きの各形式。exec / x の既存挙動も維持する。
for command in 'mise exec -- ec' 'mise x -- ec' 'mise run lint' 'mise r lint' 'mise tasks run lint'; do
  printf 'steps:\n  - run: %s\n' "${command}" > "${fixture}"
  assert_violation "${command}" "2:  - run: ${command}"
done

# YAML で囲んだデフォルトタスク呼び出しも検出する。
printf '%s\n' 'steps:' '  - run: "mise run"' > "${fixture}"
assert_violation '引用符内のデフォルトタスク' '2:  - run: "mise run"'

cat > "${fixture}" <<'EOF'
steps:
  - run: |
      echo start

      mise r lint
EOF
assert_violation 'ブロック内の空行をまたぐ mise r' '5:      mise r lint'

cat > "${fixture}" <<'EOF'
steps:
  - run: >-
      mise tasks run lint
EOF
assert_violation '折り返しブロック内の mise tasks run' '3:      mise tasks run lint'
