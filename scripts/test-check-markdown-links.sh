#!/usr/bin/env bash
# Markdown リンク検査の回帰テスト（#829）。
# 正常系と意図的に壊したリンクを一時 git リポジトリで検査し、終了コードと診断を照合する。
# 実リポジトリには違反 fixture を置かない。追加ツール不要、macOS 標準の bash 3.2 互換。
set -euo pipefail

script_dir=$(cd "$(dirname "$0")" && pwd)
checker="${script_dir}/check-markdown-links.sh"
fixture_dir=$(mktemp -d "${TMPDIR:-/tmp}/toybox-markdown-links.XXXXXX")
trap 'rm -rf -- "${fixture_dir}"' EXIT

# 呼び出し元の git 環境が一時リポジトリの index / work tree に影響しないようにする。
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR GIT_OBJECT_DIRECTORY GIT_ALTERNATE_OBJECT_DIRECTORIES GIT_PREFIX
mkdir -p "${fixture_dir}/repo/docs/sub" "${fixture_dir}/repo/docs/adr"
cd "${fixture_dir}/repo"
git init -q --template=
git config core.quotePath true

# 実在する root / 相対リンク先、および偽陰性を再現する同名のサブディレクトリ内ファイル。
printf '# root\n' > root.md
printf '# target\n' > docs/target.md
printf '# colon path\n' > docs/sub/custom:existing.md
printf '# space path\n' > 'docs/sub/space path.md'
printf '# 同名ファイル\n' > docs/sub/shadow.md
printf '# directory\n' > docs/adr/index.md

cat > docs/sub/valid.md <<'EOF'
[root](/root.md)
[relative](../target.md)
[directory](/docs/adr/)
[root anchor](/root.md#heading)
[relative anchor](../target.md#heading)
[external](https://example.invalid/missing)
[http](http://example.invalid/missing)
[email](mailto:nobody@example.invalid)
[anchor](#heading)
`[inline](/missing-inline.md)`
```md
[fenced](/missing-fenced.md)
```
EOF
git add -f -- root.md docs
# 未追跡の .md は検査対象に入らない。
printf '[untracked](/missing-untracked.md)\n' > docs/sub/untracked.md

assert_check() {
  local label="$1" expected_status="$2" expected_output="$3"
  local actual_status=0 actual_output
  actual_output=$("${checker}" 2>&1) || actual_status=$?
  if [ "${actual_status}" -ne "${expected_status}" ] || [ "${actual_output}" != "${expected_output}" ]; then
    printf 'FAIL: %s (expected exit=%s, actual exit=%s)\n' "${label}" "${expected_status}" "${actual_status}" >&2
    printf 'expected output: %s\nactual output: %s\n' "${expected_output}" "${actual_output}" >&2
    exit 1
  fi
  printf 'PASS: %s\n' "${label}"
}

assert_check '実在リンク、除外対象、未追跡ファイル' 0 ''

# #828: root にないリンクを、リンク元ディレクトリの同名ファイルで成功扱いにしない。
printf '[missing](/shadow.md)\n' > docs/sub/valid.md
assert_check '壊れた root 基準リンク' 1 'NG: docs/sub/valid.md:1 リンク先がありません: /shadow.md'

printf '[missing](../missing.md)\n' > docs/sub/valid.md
assert_check '壊れた相対リンク' 1 'NG: docs/sub/valid.md:1 リンク先がありません: ../missing.md'

# #828: タイトル付きの実在リンク（ダブル/シングル引用符・括弧）とアンカー。
cat > docs/sub/valid.md <<'EOF'
[root](/root.md "root title")
[relative](../target.md 'relative title')
[anchor](/root.md#heading (anchor title))
[double](/root.md "title") [single](../target.md 'title') [paren](/root.md (title))
[spaces](/root.md "title"   )
[colon](./custom:existing.md "local")
[legacy space](space path.md)
[empty title](/root.md "")
[quoted parens](/root.md "title (example)") [following](/root.md)
EOF
assert_check 'タイトル付き実在リンク' 0 ''

cat > docs/sub/valid.md <<'EOF'
[missing](/missing-title.md "title")
[missing](../missing-single.md 'title')
[missing](/missing-paren.md (title)) [also missing](/missing-following.md)
EOF
assert_check 'タイトル付きリンク切れと後続リンク' 1 'NG: docs/sub/valid.md:1 リンク先がありません: /missing-title.md
NG: docs/sub/valid.md:2 リンク先がありません: ../missing-single.md
NG: docs/sub/valid.md:3 リンク先がありません: /missing-paren.md
NG: docs/sub/valid.md:3 リンク先がありません: /missing-following.md'

# タイトルに見える末尾が不正なら、既存のパスがあっても黙って除去しない。
printf '%s\n' '[malformed](/root.md "unclosed)' '[not title](/root.md extra)' '[malformed](/root.md "title" garbage)' > docs/sub/valid.md
assert_check '不正なタイトルを無条件に除去しない' 1 'NG: docs/sub/valid.md:1 リンク先がありません: /root.md "unclosed
NG: docs/sub/valid.md:2 リンク先がありません: /root.md extra
NG: docs/sub/valid.md:3 リンク先がありません: /root.md "title" garbage'

# #828: 明示した外部スキームだけ除外。外部への通信は一切行わない。
cat > docs/sub/valid.md <<'EOF'
[tel](tel:+81123456789)
[editor](vscode://file/example.invalid/missing)
[upper](TEL:+81123456789 "phone")
[editor](VSCode://file/example.invalid/missing)
EOF
assert_check '追加した外部スキーム' 0 ''
cat > docs/sub/valid.md <<'EOF'
[relative colon](custom:missing.md)
[explicit local](./tel:missing.md)
[windows style](C:/missing.md)
EOF
assert_check '任意スキームやローカルコロン名は除外しない' 1 'NG: docs/sub/valid.md:1 リンク先がありません: custom:missing.md
NG: docs/sub/valid.md:2 リンク先がありません: ./tel:missing.md
NG: docs/sub/valid.md:3 リンク先がありません: C:/missing.md'

# #828: チルダフェンス内のリンクと、異なる記号では閉じないこと。
cat > docs/sub/valid.md <<'EOF'
~~~~md
[tilde](/missing-tilde.md)
~~~
[short tilde](/missing-short-tilde.md)
```
[still tilde](/missing-tilde-after-backtick.md)
~~~~~
[outside](/root.md)
EOF
assert_check 'チルダフェンスの正常系' 0 ''
printf '[outside](/missing-after-tilde.md)\n' >> docs/sub/valid.md
assert_check 'チルダフェンス後のリンク切れ' 1 'NG: docs/sub/valid.md:9 リンク先がありません: /missing-after-tilde.md'

# 長さの足りない閉じ候補・異種記号・後続に文字がある行はフェンスの中身。
cat > docs/sub/valid.md <<'EOF'
````md
```
[short fence](/missing-short-fence.md)
~~~~
[other marker](/missing-other-marker.md)
```` example
[closing suffix](/missing-closing-suffix.md)
`````
[outside](/root.md)
EOF
assert_check '長いバッククォートフェンスの正常系' 0 ''
printf '[outside](/missing-after-long.md)\n' >> docs/sub/valid.md
assert_check '長いバッククォートフェンス後のリンク切れ' 1 'NG: docs/sub/valid.md:10 リンク先がありません: /missing-after-long.md'

# #828: 短い閉じ候補で開閉をトグルすると、本当の閉じの後ろを誤って捨てる（偽陰性）。
cat > docs/sub/valid.md <<'EOF'
````md
```
````
[outside](/missing-after-short.md)
EOF
assert_check '短いフェンスを閉じと誤認しない' 1 'NG: docs/sub/valid.md:4 リンク先がありません: /missing-after-short.md'

# バッククォートを含む info string を開きと誤認してリンクを捨てない。
cat > docs/sub/valid.md <<'EOF'
```inline```
[outside](/missing-after-inline.md)
EOF
assert_check '行頭のインラインコードはフェンスではない' 1 'NG: docs/sub/valid.md:2 リンク先がありません: /missing-after-inline.md'

printf '[root](/root.md)\n' > docs/sub/valid.md
printf '[root](/root.md)\n' > docs/sub/日本語.md
git add -f -- docs/sub/日本語.md
assert_check '日本語ファイル名の正常系' 0 ''
cd docs/sub
assert_check 'サブディレクトリを起点に実行' 0 ''
printf '[missing](/missing-japanese.md)\n' > 日本語.md
assert_check '日本語ファイル名も検査する' 1 'NG: docs/sub/日本語.md:1 リンク先がありません: /missing-japanese.md'
