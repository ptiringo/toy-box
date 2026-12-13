#!/usr/bin/env python3
"""Codex の patch と shell の編集を、既存のファイル別検査に渡す。"""

import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile


def git_paths(*args):
    # 秘密ファイルは Git の差分取得時点から除外する。
    excludes = [":(exclude,glob)**/" + name for name in (".env", ".env.local", ".env.*.local")]
    output = subprocess.check_output(["git", *args, "-z", "--", ".", *excludes])
    return {Path(os.fsdecode(name)) for name in output.split(b"\0") if name}


def file_snapshot():
    paths = git_paths("diff", "HEAD", "--name-only", "--diff-filter=ACMRT")
    paths.update(git_paths("ls-files", "--others", "--exclude-standard"))
    files = {}
    for path in paths:
        if path.is_symlink() or not path.is_file():
            continue
        stat = path.stat()
        files[str(path)] = [stat.st_mtime_ns, stat.st_ctime_ns, stat.st_size]
    return files


def checks(path):
    yield "editorconfig"
    if path.suffix in {".toml", ".json", ".jsonc", ".yml", ".yaml"}:
        yield "dprint"
    if path.parts[:2] == (".github", "workflows") and path.suffix in {".yml", ".yaml"}:
        yield "workflow-lint"
    if path.parts[0] == "infra" and path.suffix == ".tf":
        yield "terraform-fmt"


def main():
    root = Path(subprocess.check_output(["git", "rev-parse", "--show-toplevel"], text=True).strip())
    os.chdir(root)
    cache = root / ".gradle" / "toy-box-hooks" / "post-edit.json"
    try:
        previous = json.loads(cache.read_text())
    except (FileNotFoundError, ValueError):
        previous = {}

    files = file_snapshot()
    if files == previous:
        return 0

    # 共有フックは jq が無いと何も検査せず成功する。
    if not shutil.which("jq"):
        print("編集後の検査に必要な jq が見つかりません。", file=sys.stderr)
        return 2

    failed = False
    for name, signature in files.items():
        if previous.get(name) == signature:
            continue
        path = Path(name)
        payload = json.dumps({"tool_input": {"file_path": str(root / path)}})
        for check in checks(path):
            script = root / ".claude" / "hooks" / f"post-edit-{check}.sh"
            result = subprocess.run([script], input=payload, text=True)
            failed |= result.returncode != 0

    # 読み取りだけの次の Bash 呼び出しに、同じエラーを繰り返し返さない。
    cache.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(mode="w", dir=cache.parent, delete=False) as tmp:
        json.dump(files, tmp)
    os.replace(tmp.name, cache)
    return 2 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
