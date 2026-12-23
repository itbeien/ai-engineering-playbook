#!/usr/bin/env python3
"""
门禁 1：包名规范与禁词红线检查 (RULE-DESENSITIZE)
从 bainspec/project.json 动态读取 base_package、forbidden_patterns 与 scan_dirs，
支持任意新项目一键复用，无需修改脚本源码。
Author: 贝恩聊架构 (itbeien.cn)
"""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path

TEXT_EXTS = {
    ".java", ".xml", ".yml", ".yaml", ".properties", ".sql",
    ".ts", ".tsx", ".vue", ".js", ".mjs", ".cjs", ".json", ".css", ".scss",
    ".md", ".txt", ".sh", ".py", ".mdc", ".html",
}
SKIP_DIRS = {".git", "node_modules", "target", "dist", ".idea", ".vscode", "__pycache__"}


def load_config(root: Path) -> tuple[str, list[str], list[str]]:
    cfg_path = root / "bainspec" / "project.json"
    base_pkg = "cn.itbeien.pay"
    forbidden: list[str] = []
    scan_dirs = ["bainspec", "project"]
    if cfg_path.exists():
        data = json.loads(cfg_path.read_text(encoding="utf-8"))
        base_pkg = data.get("base_package", base_pkg)
        forbidden = data.get("forbidden_patterns", forbidden)
        scan_dirs = data.get("scan_dirs", scan_dirs)
    return base_pkg, forbidden, scan_dirs


def check_root(root: Path) -> int:
    base_pkg, forbidden, scan_dirs = load_config(root)
    forbidden_pattern = (
        re.compile("|".join(re.escape(w) for w in forbidden), re.IGNORECASE)
        if forbidden
        else None
    )

    violations = []
    java_checked = 0

    for rel in scan_dirs:
        base = root / rel
        if not base.exists():
            continue
        for path in base.rglob("*"):
            if not path.is_file():
                continue
            if any(part in SKIP_DIRS for part in path.parts):
                continue
            if path.name in {"check_desensitize.py", "project.json"}:
                continue
            if path.suffix.lower() not in TEXT_EXTS:
                continue
            try:
                content = path.read_text(encoding="utf-8", errors="ignore")
            except OSError:
                continue

            if forbidden_pattern is not None:
                for idx, line in enumerate(content.splitlines(), start=1):
                    if forbidden_pattern.search(line):
                        violations.append(
                            f"[RULE-DESENSITIZE] {path.relative_to(root)}:{idx} 命中 project.json 配置的禁止词"
                        )

            if path.suffix == ".java" and "project" in path.parts:
                java_checked += 1
                pkg_match = re.search(r"^\s*package\s+([a-zA-Z0-9_.]+)\s*;", content, re.MULTILINE)
                if not pkg_match or not pkg_match.group(1).startswith(base_pkg):
                    violations.append(
                        f"[RULE-DESENSITIZE] {path.relative_to(root)}:1 包名不合规 -> 必须以 {base_pkg} 开头"
                    )
                if "src" in path.parts and "main" in path.parts:
                    for idx, line in enumerate(content.splitlines(), start=1):
                        if re.search(r'throw\s+new\s+\w*Exception\s*\(\s*"', line):
                            violations.append(
                                f"[RULE-I18N-EXCEPTION] {path.relative_to(root)}:{idx} 禁止硬编码异常提示，请改用 PayBizException(ErrorCode.XXX, ...)"
                            )

    if violations:
        for v in violations[:50]:
            print(v)
        print(f"共发现 {len(violations)} 处包名/禁词违规。")
        return 1

    print(f"包名与红线检查通过（顶级包名: {base_pkg}，Java 文件校验数: {java_checked}）。")
    return 0


if __name__ == "__main__":
    target = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path.cwd()
    sys.exit(check_root(target))
