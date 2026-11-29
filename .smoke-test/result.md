# routines 試し打ち結果（#951）

## 1. 環境
- `java -version`: OK（openjdk 25.0.5.1 Temurin。JAVA_TOOL_OPTIONS / _JAVA_OPTIONS の Picked up 行あり）
- `mise --version`: OK（2026.11.14 linux-x64）
- `docker info --format '{{.ServerVersion}}'`: OK（29.9.3）
- `gh auth status`: NG（exit=1。GH_TOKEN が無効扱い。GraphQL が 403「GitHub GraphQL is not available from Claude Code sessions; use the REST API」。REST は `gh api repos/...` を使う旨の案内）
- `git log -1 --oneline`: OK（90c81a0 Merge pull request #1110 from ptiringo/chore/1052-node-major）

## 2. Docker デーモン
- 最初から応答あり。SessionStart フックが起動済みのため、手動での `sudo dockerd` 起動は不要だった（起動していない）。

## 3. `./gradlew check`
- 終了コード: 0（BUILD SUCCESSFUL in 3m 51s）
- 所要時間: 約 231 秒
- FAILED タスクなし

## 4. PR 作成手段
- `gh api repos/ptiringo/toy-box/pulls`（REST, draft=true）で作成成功（gh CLI の REST 呼び出し。GraphQL 系は不可）。PR: #1112
