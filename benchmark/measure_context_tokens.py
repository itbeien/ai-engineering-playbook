#!/usr/bin/env python3
"""
S01 企业级支付系统 — 长上下文防退化与 READ_ONLY_CONTEXT 控本实测脚本
真实统计 3 种上下文喂入策略的文件数、字符数与估算 Token 数（中英混合保守换算：1 token ≈ 3.2 字符 / UTF-8 字节加权），
用于量化验证「全仓读取 vs 模块级读取 vs READ_ONLY_CONTEXT 最小白名单」的真实成本差异。

Author: 贝恩聊架构 (itbeien.cn)
"""

from __future__ import annotations

import json
import sys
from pathlib import Path

TEXT_EXTS = {
    ".java", ".xml", ".yml", ".yaml", ".properties", ".sql",
    ".ts", ".tsx", ".vue", ".js", ".mjs", ".json", ".md", ".py", ".sh",
}
SKIP_DIRS = {".git", "target", "node_modules", "dist", "__pycache__", "05-video-materials", "07-articles"}


def estimate_tokens(text: str) -> int:
    """估算中英混合代码/文档的 Token 数量（ASCII 按 ~4 chars/token，非 ASCII 中文按 ~1.5 chars/token）"""
    ascii_chars = sum(1 for c in text if ord(c) < 128)
    non_ascii_chars = len(text) - ascii_chars
    return int(ascii_chars / 4.0 + non_ascii_chars / 1.5)


def measure_files(root: Path, files: list[Path]) -> dict:
    total_chars = 0
    total_bytes = 0
    total_tokens = 0
    valid_files = []
    for p in files:
        if not p.is_file():
            continue
        if p.suffix.lower() not in TEXT_EXTS:
            continue
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        try:
            text = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        total_chars += len(text)
        total_bytes += p.stat().st_size
        total_tokens += estimate_tokens(text)
        valid_files.append(p.relative_to(root).as_posix())
    return {
        "file_count": len(valid_files),
        "total_bytes": total_bytes,
        "total_chars": total_chars,
        "estimated_tokens": total_tokens,
        "sample_files": valid_files[:8],
    }


def main() -> int:
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path.cwd()

    # 策略 1：全仓库无约束扫描（常见 AI 窗口直接 @codebase / 全仓检索）
    all_files = [p for p in root.rglob("*") if p.is_file()]
    full_repo = measure_files(root, all_files)

    # 策略 2：按单个微服务模块扫描（例如修改 pay-trading 退款边界时读取整个 pay-trading）
    trading_dir = root / "project" / "backend" / "pay-trading"
    module_files = [p for p in trading_dir.rglob("*") if p.is_file()] if trading_dir.exists() else []
    single_module = measure_files(root, module_files)

    # 策略 3：BainSpec READ_ONLY_CONTEXT 最小文件白名单（仅读宪法 + 当前里程碑设计 + 3 个直接相关源码文件）
    whitelist_rel = [
        "bainspec/constitution.md",
        "bainspec/milestones/M07/proposal.md",
        "bainspec/milestones/M07/design.md",
        "project/backend/pay-trading/src/main/java/cn/itbeien/pay/trading/domain/model/PayOrder.java",
        "project/backend/pay-common/src/main/java/cn/itbeien/pay/common/lock/LockKeyValidator.java",
        "project/backend/pay-trading/src/test/java/cn/itbeien/pay/trading/PayTradingDomainAndArchTest.java",
    ]
    whitelist_files = [root / rel for rel in whitelist_rel if (root / rel).exists()]
    read_only_whitelist = measure_files(root, whitelist_files)

    # 估算 10 轮连续对话（假设每轮输入上下文）对比
    full_tok = max(full_repo["estimated_tokens"], 1)
    wl_tok = read_only_whitelist["estimated_tokens"]
    reduction_pct = round((1.0 - wl_tok / full_tok) * 100.0, 2)

    report = {
        "target_root": str(root),
        "strategies": {
            "1_full_repo_scan": full_repo,
            "2_single_module_pay_trading": single_module,
            "3_read_only_context_whitelist": read_only_whitelist,
        },
        "summary": {
            "token_reduction_vs_full_repo_pct": reduction_pct,
            "file_reduction_ratio": f"{full_repo['file_count']} -> {read_only_whitelist['file_count']}",
            "ten_turns_full_repo_tokens": full_repo["estimated_tokens"] * 10,
            "ten_turns_whitelist_tokens": wl_tok * 10,
        },
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
