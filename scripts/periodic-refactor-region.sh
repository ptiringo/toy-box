#!/usr/bin/env bash
# 定期リファクタリング（#951 / ADR-0095）で、その週に読む領域を決める。
#
# 領域は JST の ISO 週番号を 11 で割った余り r で決め、r+1 番の領域を選ぶ（状態ファイルを持たない）。
# 週番号を JST で数えるのは、実行時刻の月曜 03:00 JST が UTC ではまだ日曜で、UTC で数えると 1 週ずれるため。
# 判断を伴わない計算なのでスキル（.claude/skills/periodic-refactor/SKILL.md）から切り出し、
# 日付を指定して手元で確かめられるようにしている。領域の中身と直してよい範囲はスキルの表が出所。
#
# 使い方:
#   scripts/periodic-refactor-region.sh [--date YYYY-MM-DD]
#   - --date を省くと JST の今日を使う。
# 出力（標準出力に 1 行、タブ区切り）:
#   <番号>\t<スラッグ>\t<名前>      例: 6	test-foundation	検査とテストの土台
#   スラッグは自動 PR のブランチ名 claude/refactor-<スラッグ>-<YYYY-MM-DD> に使う。
# 終了コード: 0 = 成功、2 = 引数が不正。
#
# 互換: GNU date（クラウド）と BSD date（macOS）の両方で動く。bash 3.2 で動くよう配列は添字配列だけを使う。
set -euo pipefail

usage() {
  echo "usage: $0 [--date YYYY-MM-DD]" >&2
  exit 2
}

date_arg=""
while [ $# -gt 0 ]; do
  case "$1" in
    --date)
      [ $# -ge 2 ] || usage
      date_arg="$2"
      shift 2
      ;;
    *) usage ;;
  esac
done

if [ -z "$date_arg" ]; then
  week="$(TZ=Asia/Tokyo date +%V)"
else
  if ! printf '%s' "$date_arg" | grep -Eq '^[0-9]{4}-[0-9]{2}-[0-9]{2}$'; then
    echo "NG: --date は YYYY-MM-DD で指定してください: $date_arg" >&2
    exit 2
  fi
  # GNU は -d、BSD は -j -f。BSD は 2026-02-30 を 03-02 へ繰り越して受け付けるので、
  # 解釈した日付を書き戻して入力と一致するかで存在しない日付を弾く。
  if ! parsed="$(date -d "$date_arg" '+%Y-%m-%d %V' 2>/dev/null)" \
    && ! parsed="$(date -j -f %Y-%m-%d "$date_arg" '+%Y-%m-%d %V' 2>/dev/null)"; then
    parsed=""
  fi
  if [ "${parsed% *}" != "$date_arg" ]; then
    echo "NG: 日付として解釈できません: $date_arg" >&2
    exit 2
  fi
  week="${parsed#* }"
fi

# %V はゼロ埋め（08 / 09）なので、10# を付けないと 8 進数として読まれて失敗する。
index=$((10#$week % 11))

slugs=(studbook racing iam sakamichi-tennis shared test-foundation instructions scripts-hooks ci build-config infra-frontend)
names=(studbook racing iam "sakamichi + tennis" 共通部分 検査とテストの土台 指示ファイル スクリプトとフック CI ビルドとツール設定 インフラとフロント)

printf '%d\t%s\t%s\n' "$((index + 1))" "${slugs[$index]}" "${names[$index]}"
