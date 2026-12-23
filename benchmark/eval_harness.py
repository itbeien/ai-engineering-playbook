#!/usr/bin/env python3
"""
《AI工程化实战 · S01》企业级 AI 编程实弹测评自动判分与榜单生成引擎 (v1.0)
Author: 贝恩聊架构 (itbeien.cn)

功能：
  1. 自动执行 bainspec/harness/ 静态质量门禁（脱敏、BOM 基线、MyBatis SQL 分离）
  2. 自动执行对应考题的后端 Maven 契约单测与 ArchUnit 分层架构测试
  3. 自动落盘结构化测评 JSON 至 benchmark/results/
  4. 自动聚合全部历史实测结果，生成可视化 Markdown 榜单 benchmark/LEADERBOARD.md
"""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
import time
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HARNESS_DIR = ROOT / "bainspec" / "harness"
BACKEND_POM = ROOT / "project" / "backend" / "pom.xml"
RESULTS_DIR = ROOT / "benchmark" / "results"
LEADERBOARD_PATH = ROOT / "benchmark" / "LEADERBOARD.md"

TASK_TEST_MAP = {
    "T01": ("pay-common,pay-trading", "PayTradingDomainAndArchTest"),
    "T02": ("pay-common,pay-trading", "PayTradingDomainAndArchTest"),
    "T03": ("pay-common,pay-settlement", "PaySettlementDomainAndArchTest,WithdrawalAndReconcileTest"),
    "T04": ("pay-common,pay-iam,pay-risk-open", "MerchantProfileDomainTest,PayRiskOpenDomainAndArchTest"),
    "T05": ("pay-common,pay-terminal", "PayTerminalDomainAndArchTest"),
    "T06": ("pay-common,pay-gateway", "GatewaySecurityContractsTest"),
    "ALL": ("pay-common,pay-gateway,pay-iam,pay-trading,pay-settlement,pay-terminal,pay-risk-open", "*Test"),
}


def run_cmd(cmd: list[str], cwd: Path | None = None) -> tuple[bool, float, str]:
    t0 = time.time()
    proc = subprocess.run(cmd, cwd=str(cwd or ROOT), capture_output=True, text=True)
    dt = round(time.time() - t0, 2)
    out = (proc.stdout or "") + (proc.stderr or "")
    return proc.returncode == 0, dt, out.strip()


def render_leaderboard() -> None:
    RESULTS_DIR.mkdir(parents=True, exist_ok=True)
    records = []
    for p in sorted(RESULTS_DIR.glob("*.json")):
        try:
            records.append(json.loads(p.read_text(encoding="utf-8")))
        except Exception:
            continue

    lines = [
        "# 《AI工程化实战 · S01》企业级 AI 编程工具 & 模型实弹测评榜单",
        "",
        f"> 自动生成时间：`{datetime.now().strftime('%Y-%m-%d %H:%M:%S')}` | 累计实测场次：**{len(records)}**",
        "",
        "| 时间 | 考题 | 工具 | 模型 | 静态门禁 | 契约单测 | 总判定 | 返工轮次 | Token (入/出) | 耗时(s) | 踩雷与备注 |",
        "|---|---|---|---| :---: | :---: | :---: | :---: | :---: | :---: |---|",
    ]
    for r in reversed(records):
        g_ok = sum(1 for v in r["static_gates"].values() if v)
        g_tot = len(r["static_gates"])
        t_ok = "✅ PASS" if r["contract_tests"]["passed"] else "❌ FAIL"
        all_ok = "🏆 PASS" if r["all_passed"] else "🔴 FAIL"
        tok = f"{r['tokens_in']:,} / {r['tokens_out']:,}" if (r["tokens_in"] or r["tokens_out"]) else "-"
        dur = str(r["duration_sec"]) if r["duration_sec"] else "-"
        lines.append(
            f"| {r['timestamp'][:16]} | `{r['task']}` | {r['tool']} | {r['model']} "
            f"| {g_ok}/{g_tot} | {t_ok} | {all_ok} | {r['rounds']} | {tok} | {dur} | {r.get('note', '')} |"
        )
    LEADERBOARD_PATH.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description="S01 企业级 AI 编程实弹测评自动判分引擎")
    parser.add_argument("--task", required=True, choices=sorted(TASK_TEST_MAP.keys()))
    parser.add_argument("--tool", required=True, help="工具名，如 Claude Code / Codex / Cursor / Antigravity")
    parser.add_argument("--model", required=True, help="模型名，如 Claude-4-Sonnet / Gemini-2.5-Pro / DeepSeek-R1")
    parser.add_argument("--rounds", type=int, default=0, help="从首次失败到全绿的返工轮次（0=一次通过）")
    parser.add_argument("--tokens-in", type=int, default=0, help="输入 Token 数")
    parser.add_argument("--tokens-out", type=int, default=0, help="输出 Token 数")
    parser.add_argument("--duration-sec", type=float, default=0.0, help="端到端开发耗时（秒）")
    parser.add_argument("--note", default="", help="踩雷记录与备注")
    parser.add_argument("--skip-mvn", action="store_true", help="仅跑静态门禁（调试用）")
    args = parser.parse_args()

    print(f"=== 开始执行 S01 实弹判分: task={args.task} | tool={args.tool} | model={args.model} ===")

    # 1. 静态质量门禁（脱敏 / BOM 基线 / MyBatis SQL 分离）
    static_cmds = {
        "desensitize": ["python3", str(HARNESS_DIR / "check_desensitize.py"), str(ROOT)],
        "bom_baseline": ["python3", str(HARNESS_DIR / "check_bom_baseline.py"), str(ROOT)],
        "sql_separation": ["python3", str(HARNESS_DIR / "check_sql_separation.py"), str(ROOT)],
    }
    static_results: dict[str, bool] = {}
    for name, cmd in static_cmds.items():
        ok, dt, _ = run_cmd(cmd)
        static_results[name] = ok
        print(f"  [GATE:{name}] {'PASS' if ok else 'FAIL'} ({dt}s)")

    # 2. 后端契约单测 + ArchUnit 分层架构测试（离线复用本地 surefire 3.5.5）
    modules, test_pattern = TASK_TEST_MAP[args.task]
    if args.skip_mvn:
        test_ok, test_dt, test_summary = True, 0.0, "skipped"
    else:
        mvn_cmd = [
            "mvn", "-o", "-f", str(BACKEND_POM),
            "-pl", modules, "-am",
            "test-compile", "org.apache.maven.plugins:maven-surefire-plugin:3.5.5:test",
            f"-Dtest={test_pattern}", "-DfailIfNoTests=false", "-Dsurefire.failIfNoSpecifiedTests=false",
        ]
        test_ok, test_dt, out = run_cmd(mvn_cmd)
        test_summary = "BUILD SUCCESS" if test_ok else out[-400:]
        print(f"  [TEST:{args.task}] {'PASS' if test_ok else 'FAIL'} ({test_dt}s)")

    all_passed = all(static_results.values()) and test_ok
    now = datetime.now()
    record = {
        "run_id": f"{now.strftime('%Y%m%d-%H%M%S')}-{args.task}",
        "timestamp": now.isoformat(timespec="seconds"),
        "task": args.task,
        "tool": args.tool,
        "model": args.model,
        "rounds": args.rounds,
        "tokens_in": args.tokens_in,
        "tokens_out": args.tokens_out,
        "duration_sec": args.duration_sec,
        "static_gates": static_results,
        "contract_tests": {
            "modules": modules,
            "pattern": test_pattern,
            "passed": test_ok,
            "elapsed_sec": test_dt,
            "summary": test_summary,
        },
        "all_passed": all_passed,
        "note": args.note,
    }

    RESULTS_DIR.mkdir(parents=True, exist_ok=True)
    out_file = RESULTS_DIR / f"{record['run_id']}.json"
    out_file.write_text(json.dumps(record, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    render_leaderboard()

    print(f"\n[{'ALL PASS' if all_passed else 'FAILED'}] 结果已自动归档 -> {out_file}")
    print(f"榜单已自动更新 -> {LEADERBOARD_PATH}")
    return 0 if all_passed else 1


if __name__ == "__main__":
    sys.exit(main())
