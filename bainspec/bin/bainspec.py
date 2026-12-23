#!/usr/bin/env python3
"""
BainSpec CLI - 零依赖、跨中美主流 AI Coding Agent 的通用 SDD 与 Harness 编排工具
支持：
  1. 本项目 0->1 里程碑推进与自动化验收 (status / next / verify / archive)
  2. 本项目增量新增或修改功能 (new)
  3. 一键克隆复用本套 SDD + Harness 模版从 0 到 1 开发任意其他新系统 (init-project)
  4. 一键同步中美 13 款主流 Coding Agent 原生规则入口 (sync-agents)

Author: 贝恩聊架构 (itbeien.cn)
"""

from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path

BAINSPEC_DIR = Path(__file__).resolve().parent.parent
WORKSPACE_ROOT = BAINSPEC_DIR.parent
PROJECT_CONFIG_PATH = BAINSPEC_DIR / "project.json"
REGISTRY_PATH = BAINSPEC_DIR / "milestones" / "registry.json"
HARNESS_DIR = BAINSPEC_DIR / "harness"

DEFAULT_PROJECT_CONFIG = {
    "project": "itbeien-pay-saas",
    "display_name": "企业级支付系统",
    "domain": "itbeien.cn",
    "base_package": "cn.itbeien.pay",
    "author": "贝恩聊架构",
    "forbidden_patterns": [],
    "scan_dirs": ["bainspec", "project"],
}

# 兼容中美 13 款主流 AI Coding Agent 的原生规则入口映射
AGENT_TARGETS = {
    "AGENTS.md": ("OpenAI Codex / Antigravity / Kimi Code / WorkBuddy / 通用标准", None),
    "CLAUDE.md": ("Anthropic Claude Code", None),
    ".cursor/rules/bainspec.mdc": (
        "Cursor",
        "---\ndescription: BainSpec SDD & Harness Rules\nglobs:\nalwaysApply: true\n---\n\n",
    ),
    ".windsurfrules": ("Windsurf", None),
    ".github/copilot-instructions.md": ("GitHub Copilot", None),
    ".clinerules": ("Cline / Roo Code", None),
    ".agents/rules/bainspec.md": ("Google Antigravity", None),
    ".trae/rules/project_rules.md": ("字节 Trae", None),
    ".lingma/rules/bainspec.md": ("阿里通义灵码 Lingma", None),
    ".codebuddy/rules/bainspec.md": ("腾讯 CodeBuddy", None),
    ".workbuddy/rules/bainspec.md": ("WorkBuddy", None),
    ".comate/rules/bainspec.md": ("百度文心快码 Comate", None),
    ".kimi/rules/bainspec.md": ("月之暗面 Kimi Code", None),
}

GATE_SCRIPTS = {
    "desensitize": ["python3", str(HARNESS_DIR / "check_desensitize.py")],
    "bom": ["python3", str(HARNESS_DIR / "check_bom_baseline.py")],
    "sql_separation": ["python3", str(HARNESS_DIR / "check_sql_separation.py")],
    "ddd_arch": ["bash", str(HARNESS_DIR / "check_ddd_arch.sh")],
    "domain_contracts": ["bash", str(HARNESS_DIR / "check_domain_contracts.sh")],
    "frontend_ui": ["bash", str(HARNESS_DIR / "check_frontend_ui.sh")],
}


def load_project_config(root: Path | None = None) -> dict:
    cfg_path = (root / "bainspec" / "project.json") if root else PROJECT_CONFIG_PATH
    if cfg_path.exists():
        data = json.loads(cfg_path.read_text(encoding="utf-8"))
        return {**DEFAULT_PROJECT_CONFIG, **data}
    return dict(DEFAULT_PROJECT_CONFIG)


def save_project_config(data: dict, root: Path | None = None) -> None:
    cfg_path = (root / "bainspec" / "project.json") if root else PROJECT_CONFIG_PATH
    cfg_path.parent.mkdir(parents=True, exist_ok=True)
    cfg_path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def build_agent_bootstrap_body(cfg: dict) -> str:
    return f"""# {cfg['display_name']}（{cfg['domain']}）— AI Coding Agent 通用工作协议

> 作者：{cfg['author']} | 框架：BainSpec SDD（兼容中美主流 Coding Agent）

## 启动任务必做 3 步（零自由发挥）
1. 先阅读工程宪法：`bainspec/constitution.md`（不可违背红线）与 `bainspec/project.json`（项目包名/作者/配置真理源）。
2. 运行 `python3 bainspec/bin/bainspec.py next` 查看当前里程碑或变更单（`Mxx` / `CHG-xx`）的目标、只读上下文白名单、任务清单与禁改区。
3. 编码完成后，必须运行 `python3 bainspec/bin/bainspec.py verify <ID>`，全部门禁变绿后方可汇报完成或归档。

## 增量扩展与跨项目复用协议
- **在本系统新增/修改功能**：严禁直接口头改代码。先运行 `python3 bainspec/bin/bainspec.py new CHG-01 --name "功能名" --scope "模块范围"` 生成四件套规格，补齐 `proposal/design/tasks` 后再按原子任务编码并通过 `verify`。详见 `bainspec/EXTENDING.md`。
- **复用本模版开发全新系统**：运行 `python3 bainspec/bin/bainspec.py init-project --name "新系统名" --domain "example.com" --package "com.example.app" --author "你的名字"`，即可一键切换包名、规则与门禁。

## 核心硬红线速查（违规会被 Harness 直接拦截）
- **规范与包名**：严禁硬编码敏感内网 IP 或违规标识，作者统一 `{cfg['author']}`，Java 顶级包名唯一锁定 `{cfg['base_package']}`。
- **版本同代**：JDK 25 + Spring Boot 4.1.x + Spring Cloud 2025.1.x + Spring Cloud Alibaba 2025.1.0.0 + Spring Security 7.2.0（OAuth 2.1）；子模块禁止自带 `<version>`。
- **SQL 物理分离**：原生 MyBatis，SQL 100% 写在 `resources/mapper/**/*.xml`，严禁 `@Select/@Insert/@Update/@Delete/@*Provider` 注解 SQL。
- **DDD 分层隔离**：`domain` 层零 Spring/MyBatis/Jakarta 持久化注解；依赖单向 `interfaces -> application -> domain <- infrastructure`。
- **前端确定性**：Web 端锁定 Vue 3 + TS + `element-plus 2.14.9` + Pinia + Vite + Tailwind CSS；全前端统一 `pnpm`，禁止 TS `any`。
"""


def load_registry() -> dict:
    return json.loads(REGISTRY_PATH.read_text(encoding="utf-8"))


def save_registry(data: dict) -> None:
    REGISTRY_PATH.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def scaffold_milestone_files(m_dir: Path, m_id: str, name: str, scope: str, gates: list[str], cfg: dict) -> None:
    m_dir.mkdir(parents=True, exist_ok=True)
    proposal = f"""# {m_id}：{name} — 变更提案（Proposal）

- **项目**：{cfg['display_name']}（`{cfg['base_package']}`）
- **作者**：{cfg['author']}
- **作用范围**：`{scope}`

## 1. 背景与业务目标
- 描述本次新增或修改功能要解决的核心业务问题。

## 2. 本次边界（In Scope / Out of Scope）
- **In Scope**：列明本次必须交付的接口、表字段、页面或领域规则。
- **Out of Scope**：明确本次**不改动**的模块，防止 AI Coding Agent 越界修改既有稳定代码。

## 3. 验收标准
- 全部通过门禁：`{', '.join(gates)}`
"""
    design = f"""# {m_id}：{name} — 技术方案设计（Design）

## 1. 数据模型 / DDL 变更
- 如涉及数据库变更，先在 `bainspec/specs/database/` 追加或更新 DDL，再编写纯 XML Mapper。

## 2. API 契约（OpenAPI）
- 如涉及接口新增/修改，先在 `bainspec/specs/openapi/` 更新契约，再同步前端 `packages/shared-types`。

## 3. DDD 分层落位
- `domain`：新增/修改的聚合根、值对象、领域服务、仓储接口（零框架注解）。
- `application`：应用服务编排与事务边界。
- `infrastructure`：MyBatis Mapper 接口 + `resources/mapper/**/*.xml` + 仓储实现。
- `interfaces`：REST Controller 与 DTO 校验。
"""
    tasks = f"""# {m_id}：{name} — 原子任务清单（Tasks）

- [ ] **T1（规格先行）**：更新对应的 DDL / OpenAPI / UI 蓝图规格文件。
- [ ] **T2（领域与契约测试）**：在 `domain` 层实现业务规则，并补齐 `*ContractTest` 契约单测。
- [ ] **T3（持久层与接口）**：实现原生 MyBatis XML（禁止注解 SQL）及 Controller / 前端页面。
- [ ] **T4（门禁验收）**：运行 `python3 bainspec/bin/bainspec.py archive {m_id}`，全部门禁变绿后归档。
"""
    acceptance = {
        "milestone": m_id,
        "name": name,
        "scope": scope,
        "gates": gates,
        "checks": [
            "所有新增代码严格遵循 bainspec/constitution.md 与 bainspec/project.json",
            "新增业务逻辑具备自动化契约单测或类型校验",
            f"python3 bainspec/bin/bainspec.py verify {m_id} 退出码为 0",
        ],
    }
    (m_dir / "proposal.md").write_text(proposal, encoding="utf-8")
    (m_dir / "design.md").write_text(design, encoding="utf-8")
    (m_dir / "tasks.md").write_text(tasks, encoding="utf-8")
    (m_dir / "acceptance.json").write_text(json.dumps(acceptance, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def cmd_status(_args) -> int:
    reg = load_registry()
    print(f"=== BainSpec SDD 状态看板 ({reg['project']} | {reg['base_package']} | {reg['author']}) ===")
    done = sum(1 for m in reg["milestones"] if m["status"] == "done")
    print(f"总体进度: {done}/{len(reg['milestones'])}\n")
    for m in reg["milestones"]:
        icon = {"done": "[DONE]", "in_progress": "[WIP ]", "pending": "[TODO]"}.get(m["status"], "[????]")
        print(f"  {icon} {m['id']} | {m['name']} ({m['scope']})")
    return 0


def cmd_next(_args) -> int:
    reg = load_registry()
    current = next((m for m in reg["milestones"] if m["status"] != "done"), None)
    if not current:
        print("当前注册表中的里程碑已全部完成！如需新增/修改功能，请运行: python3 bainspec/bin/bainspec.py new CHG-01 --name \"功能名\"")
        return 0
    print(f"当前待推进任务: {current['id']} - {current['name']}")
    print(f"作用范围: {current['scope']}")
    print(f"必过门禁: {', '.join(current['gates'])}")
    m_dir = BAINSPEC_DIR / "milestones" / current["id"]
    if m_dir.exists():
        for fname in ("proposal.md", "design.md", "tasks.md", "acceptance.json"):
            fpath = m_dir / fname
            if fpath.exists():
                print(f"  - 规格文件: {fpath.relative_to(WORKSPACE_ROOT)}")
    else:
        print(f"  (提示: 切片规格目录 {m_dir.relative_to(WORKSPACE_ROOT)} 尚未初始化)")
    return 0


def cmd_new(args) -> int:
    cfg = load_project_config()
    reg = load_registry()
    m_id = args.id.upper()
    if any(m["id"].upper() == m_id for m in reg["milestones"]):
        print(f"[ERROR] 任务编号 {m_id} 已存在于 registry.json，请换一个编号（如 CHG-01 / M14）。", file=sys.stderr)
        return 1

    gates = [g.strip() for g in args.gates.split(",") if g.strip()]
    invalid = [g for g in gates if g not in GATE_SCRIPTS]
    if invalid:
        print(f"[ERROR] 未知门禁: {', '.join(invalid)}。可选: {', '.join(GATE_SCRIPTS.keys())}", file=sys.stderr)
        return 2

    m_dir = BAINSPEC_DIR / "milestones" / m_id
    scaffold_milestone_files(m_dir, m_id, args.name, args.scope, gates, cfg)

    reg["milestones"].append({
        "id": m_id,
        "name": args.name,
        "status": "pending",
        "scope": args.scope,
        "gates": gates,
    })
    save_registry(reg)
    print(f"[OK] 已创建增量规格四件套: {m_dir.relative_to(WORKSPACE_ROOT)}/")
    print("下一步：让你的任意 Coding Agent 先补全 proposal.md / design.md / tasks.md，确认后再按任务实现并运行 verify。")
    return 0


def cmd_init_project(args) -> int:
    cfg = {
        "project": args.slug or args.package.replace(".", "-"),
        "display_name": args.name,
        "domain": args.domain,
        "base_package": args.package,
        "author": args.author,
        "forbidden_patterns": [],
        "scan_dirs": ["bainspec", "project"],
    }
    save_project_config(cfg)

    new_reg = {
        "project": cfg["project"],
        "base_package": cfg["base_package"],
        "author": cfg["author"],
        "version": "1.0.0",
        "milestones": [
            {
                "id": "M01",
                "name": f"{args.name} 基础设施与 DDD 父工程初始化",
                "status": "pending",
                "scope": "docker + parent-pom + common",
                "gates": ["desensitize", "bom", "ddd_arch"],
            }
        ],
    }
    save_registry(new_reg)

    m01_dir = BAINSPEC_DIR / "milestones" / "M01"
    scaffold_milestone_files(
        m01_dir,
        "M01",
        f"{args.name} 基础设施与 DDD 父工程初始化",
        "docker + parent-pom + common",
        ["desensitize", "bom", "ddd_arch"],
        cfg,
    )

    sync_args = argparse.Namespace(target=str(WORKSPACE_ROOT))
    cmd_sync_agents(sync_args)
    print(f"\n[OK] 已将 BainSpec 模版切换为全新项目: {args.name} ({args.package} | {args.author})")
    print("提示：已自动重写 bainspec/project.json、重置 registry.json 并同步 13 款 Coding Agent 规则入口。")
    return 0


def cmd_verify(args) -> int:
    reg = load_registry()
    target_root = Path(args.target).resolve() if args.target else WORKSPACE_ROOT
    if args.milestone:
        m = next((x for x in reg["milestones"] if x["id"].upper() == args.milestone.upper()), None)
        if not m:
            print(f"[ERROR] 未找到里程碑或变更单: {args.milestone}", file=sys.stderr)
            return 2
        gates = m["gates"]
        label = f"{m['id']} ({m['name']})"
    else:
        gates = ["desensitize", "bom", "sql_separation"]
        label = "全局基础静态门禁"

    print(f"=== BainSpec Harness 门禁校验: {label} ===")
    print(f"扫描目录: {target_root}\n")
    failed = []
    for gate in gates:
        cmd = GATE_SCRIPTS[gate] + [str(target_root)]
        print(f"---> 运行门禁 [{gate}] ...")
        res = subprocess.run(cmd, cwd=str(WORKSPACE_ROOT))
        if res.returncode != 0:
            failed.append(gate)
            print(f"[FAIL] 门禁 [{gate}] 未通过 (exit={res.returncode})\n")
        else:
            print(f"[PASS] 门禁 [{gate}] 通过\n")

    if failed:
        print(f"=== 门禁汇总: 失败 ({len(failed)}/{len(gates)}): {', '.join(failed)} ===")
        return 1
    print(f"=== 门禁汇总: 全部通过 ({len(gates)}/{len(gates)}) ===")
    return 0


def cmd_sync_agents(args) -> int:
    target_root = Path(args.target).resolve() if args.target else WORKSPACE_ROOT
    cfg = load_project_config(target_root if (target_root / "bainspec" / "project.json").exists() else None)
    body = build_agent_bootstrap_body(cfg)
    print(f"=== 同步中美 {len(AGENT_TARGETS)} 款主流 Coding Agent 规则入口 -> {target_root} ===")
    for rel_path, (agent_name, frontmatter) in AGENT_TARGETS.items():
        dest = target_root / rel_path
        dest.parent.mkdir(parents=True, exist_ok=True)
        content = (frontmatter or "") + body
        dest.write_text(content, encoding="utf-8")
        print(f"  [SYNC] {rel_path:<36} ({agent_name})")
    print("同步完成。所有规则均由 bainspec/project.json + bainspec.py 单一真理源生成。")
    return 0


def cmd_archive(args) -> int:
    verify_args = argparse.Namespace(milestone=args.milestone, target=args.target)
    if cmd_verify(verify_args) != 0:
        print("[ABORT] 门禁未通过，禁止归档！请先修复报错后重试。", file=sys.stderr)
        return 1
    reg = load_registry()
    for m in reg["milestones"]:
        if m["id"].upper() == args.milestone.upper():
            m["status"] = "done"
            save_registry(reg)
            print(f"[ARCHIVED] 里程碑/变更单 {m['id']} 已通过全部门禁并锁定归档。")
            return 0
    return 2


def main() -> int:
    parser = argparse.ArgumentParser(prog="bainspec", description="BainSpec 通用 SDD & Harness CLI (贝恩聊架构)")
    sub = parser.add_subparsers(dest="command", required=True)

    sub.add_parser("status", help="查看里程碑与变更单状态看板").set_defaults(func=cmd_status)
    sub.add_parser("next", help="查看当前待推进里程碑与白名单规格").set_defaults(func=cmd_next)

    p_new = sub.add_parser("new", help="在本系统中新增/修改功能（自动生成 SDD 四件套规格并注册）")
    p_new.add_argument("id", help="任务编号，如 CHG-01 或 M14")
    p_new.add_argument("--name", required=True, help="功能或变更名称，如 '租户到期时间与自动停用'")
    p_new.add_argument("--scope", default="backend + web-admin", help="影响范围说明")
    p_new.add_argument(
        "--gates",
        default="desensitize,bom,sql_separation,ddd_arch,domain_contracts",
        help="逗号分隔的门禁列表",
    )
    p_new.set_defaults(func=cmd_new)

    p_init = sub.add_parser("init-project", help="将本套 SDD + Harness 模版一键切换为任意全新系统")
    p_init.add_argument("--name", required=True, help="新系统中文/英文名称，如 '企业级 WMS 仓储平台'")
    p_init.add_argument("--domain", required=True, help="顶级域名，如 'myteam.com'")
    p_init.add_argument("--package", required=True, help="Java 顶级包名，如 'com.myteam.wms'")
    p_init.add_argument("--author", required=True, help="统一作者署名")
    p_init.add_argument("--slug", help="项目英文标识（可选，默认按包名生成）")
    p_init.set_defaults(func=cmd_init_project)

    p_ver = sub.add_parser("verify", help="执行 Harness 自动化验收门禁")
    p_ver.add_argument("milestone", nargs="?", help="里程碑或变更单编号，如 M01 / CHG-01；省略则运行基础静态门禁")
    p_ver.add_argument("--target", help="指定扫描根目录，默认为工作区根目录")
    p_ver.set_defaults(func=cmd_verify)

    p_sync = sub.add_parser("sync-agents", help="一键同步中美 13 款主流 Coding Agent 规则入口")
    p_sync.add_argument("--target", help="目标仓库根目录，默认为工作区根目录")
    p_sync.set_defaults(func=cmd_sync_agents)

    p_arc = sub.add_parser("archive", help="门禁通过后归档指定里程碑或变更单")
    p_arc.add_argument("milestone", help="里程碑或变更单编号，如 M01 / CHG-01")
    p_arc.add_argument("--target", help="指定扫描根目录")
    p_arc.set_defaults(func=cmd_archive)

    args = parser.parse_args()
    return args.func(args)


if __name__ == "__main__":
    sys.exit(main())
