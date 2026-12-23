#!/usr/bin/env python3
"""
门禁 3：MyBatis SQL 与 Java 物理分离检查 (RULE-SQL-XML)
Author: 贝恩聊架构 (itbeien.cn)
"""

import re
import sys
from pathlib import Path

FORBIDDEN_SQL_ANNOTATIONS = re.compile(
    r"@(Select|Insert|Update|Delete|SelectProvider|InsertProvider|UpdateProvider|DeleteProvider)\b"
)


def main() -> int:
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path.cwd()
    backend_dir = root / "project" / "backend"
    if not backend_dir.exists():
        print("  (跳过 SQL 分离校验：project/backend 尚未创建)")
        return 0

    errors = []
    mapper_interfaces = []

    for java_file in backend_dir.rglob("*.java"):
        if "target" in java_file.parts:
            continue
        content = java_file.read_text(encoding="utf-8", errors="ignore")
        for idx, line in enumerate(content.splitlines(), start=1):
            m = FORBIDDEN_SQL_ANNOTATIONS.search(line)
            if m:
                errors.append(
                    f"[RULE-SQL-XML] {java_file.relative_to(root)}:{idx} 禁止在 Java 中使用 @{m.group(1)} 写 SQL -> 必须移至 resources/mapper/*.xml"
                )

        if java_file.name.endswith("Mapper.java") and "src/main/java" in str(java_file):
            pkg_m = re.search(r"^\s*package\s+([a-zA-Z0-9_.]+)\s*;", content, re.MULTILINE)
            if pkg_m:
                fqcn = f"{pkg_m.group(1)}.{java_file.stem}"
                mapper_interfaces.append((java_file, fqcn))

    # 收集全部 XML namespace
    xml_namespaces = set()
    for xml_file in backend_dir.rglob("mapper/**/*.xml"):
        if "target" in xml_file.parts:
            continue
        text = xml_file.read_text(encoding="utf-8", errors="ignore")
        ns_m = re.search(r'<mapper\s+[^>]*namespace\s*=\s*"([^"]+)"', text)
        if ns_m:
            xml_namespaces.add(ns_m.group(1))

    for java_file, fqcn in mapper_interfaces:
        if fqcn not in xml_namespaces:
            errors.append(
                f"[RULE-SQL-XML] {java_file.relative_to(root)} 缺少对应的 XML 映射文件 (namespace=\"{fqcn}\")"
            )

    if errors:
        for e in errors:
            print(e)
        return 1

    print(f"MyBatis SQL 物理分离检查通过（已校验 Mapper 接口数: {len(mapper_interfaces)}）。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
