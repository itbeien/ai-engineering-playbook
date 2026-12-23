# Multi-Agent Engineering Rules Example (`AGENTS.md`)

> 本文件由 `python3 bainspec/bin/bainspec.py sync-agents` 自动生成并同步至 13 款主流 AI 编程工具（`CLAUDE.md` / `.cursor/rules/` / `.windsurfrules` / `.clinerules` / `.trae/rules/` / `.lingma/rules/` 等），保证不同 AI 窗口共享同一套工程宪法与当前里程碑任务。

## 1. 必读上下文（READ_ONLY_CONTEXT）
每次开始编码前，仅读取以下最小必要上下文，避免全仓库乱读导致 Token 飙升与上下文退化：
1. `bainspec/constitution.md`（不可违背的工程红线）
2. `bainspec/project.json`（包名与安全扫描配置）
3. 当前里程碑目录下的 `proposal.md` / `design.md` / `tasks.md` / `acceptance.json`

## 2. 强制修改边界（禁改区）
- 严禁修改 `bainspec/constitution.md` 与 `harness/` 门禁脚本来绕过失败校验。
- 严禁修改已有契约测试与 ArchUnit 架构测试断言以“凑绿”。
- 严禁跨里程碑擅自改动无关模块代码。

## 3. 提交前必须通过的本地门禁
```bash
python3 harness/check_desensitize.py .
python3 harness/check_bom_baseline.py .
python3 harness/check_sql_separation.py .
```
只有全部门禁返回退出码 `0`，才允许标记当前任务为完成。
