#!/usr/bin/env python3
"""
门禁 2：版本基线与三 BOM 同代审计 (RULE-BOM)
Author: 贝恩聊架构 (itbeien.cn)
"""

import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def find_text(elem, path: str) -> str:
    node = elem.find(path, NS)
    if node is None:
        node = elem.find(path.replace("m:", ""))
    return (node.text or "").strip() if node is not None else ""


def check_maven(backend_dir: Path, root: Path, errors: list[str]) -> None:
    parent_pom = backend_dir / "pom.xml"
    if not parent_pom.exists():
        print("  (跳过 Maven 校验：project/backend/pom.xml 尚未创建)")
        return

    tree = ET.parse(parent_pom)
    proj = tree.getroot()
    props = proj.find("m:properties", NS) or proj.find("properties")
    if props is None:
        errors.append(f"[RULE-BOM] {parent_pom.relative_to(root)} 缺少 <properties> 版本锁定义")
        return

    prop_map = {child.tag.split("}")[-1]: (child.text or "").strip() for child in props}

    if prop_map.get("java.version") != "25":
        errors.append(f"[RULE-BOM] {parent_pom.relative_to(root)} java.version 必须锁定为 25")
    if not prop_map.get("spring-boot.version", "").startswith("4.1."):
        errors.append(f"[RULE-BOM] {parent_pom.relative_to(root)} spring-boot.version 必须锁定为 4.1.x")
    if not prop_map.get("spring-cloud.version", "").startswith("2025.1."):
        errors.append(f"[RULE-BOM] {parent_pom.relative_to(root)} spring-cloud.version 必须锁定为 2025.1.x")
    if not prop_map.get("spring-cloud-alibaba.version", "").startswith("2025.1."):
        errors.append(f"[RULE-BOM] {parent_pom.relative_to(root)} spring-cloud-alibaba.version 必须锁定为 2025.1.x")
    if not prop_map.get("spring-security.version", "").startswith("7.2."):
        errors.append(f"[RULE-BOM] {parent_pom.relative_to(root)} spring-security.version 必须锁定为 7.2.0+")

    # 检查子模块严禁在 <dependencies> 中写死 <version>
    for pom in backend_dir.rglob("pom.xml"):
        if pom == parent_pom:
            continue
        sub_root = ET.parse(pom).getroot()
        deps = sub_root.find("m:dependencies", NS) or sub_root.find("dependencies")
        if deps is None:
            continue
        for dep in deps:
            ver = find_text(dep, "m:version")
            if ver:
                art = find_text(dep, "m:artifactId")
                errors.append(
                    f"[RULE-BOM] {pom.relative_to(root)} 子模块依赖 {art} 不允许自带版本号 ({ver}) -> 请上移至父 POM dependencyManagement"
                )


def check_frontend(frontend_dir: Path, root: Path, errors: list[str]) -> None:
    if not frontend_dir.exists():
        print("  (跳过前端校验：project/frontend 尚未创建)")
        return

    for bad_lock in ("package-lock.json", "yarn.lock"):
        for f in frontend_dir.rglob(bad_lock):
            errors.append(f"[RULE-BOM] {f.relative_to(root)} 禁止混用包管理器锁文件 -> 仅允许 pnpm-lock.yaml")

    web_pkg = frontend_dir / "apps" / "web-admin" / "package.json"
    if web_pkg.exists():
        pkg = json.loads(web_pkg.read_text(encoding="utf-8"))
        ep_ver = pkg.get("dependencies", {}).get("element-plus", "")
        if ep_ver.lstrip("^~") != "2.14.9":
            errors.append(
                f"[RULE-BOM] {web_pkg.relative_to(root)} element-plus 必须精确锁定为 2.14.9（当前: {ep_ver}）"
            )


def main() -> int:
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path.cwd()
    errors: list[str] = []
    check_maven(root / "project" / "backend", root, errors)
    check_frontend(root / "project" / "frontend", root, errors)
    if errors:
        for e in errors:
            print(e)
        return 1
    print("版本基线与 BOM 同代审计通过。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
