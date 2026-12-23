# 《AI工程化实战 · S01》企业级 AI 编程实弹测评靶场规范（Benchmark Spec v1.0）

> **作者**：贝恩聊架构（`itbeien.cn`）
> **核心理念**：抛弃单文件玩具跑分！用真实企业级多模块支付生产系统 + 6 重自动化 Harness 门禁 + 金融/并发/协议契约单测作为统一考官，量化横评主流 AI Coding Agent 与底层大模型。

---

## 一、6 道企业级实弹考题（全覆盖最致命生产边界）

| 题号 | 考题名称 | 考察的真实企业生产边界 | 对应自动化裁判（契约单测 + 门禁） |
|---|---|---|---|
| **T01** | 多支付通道 SPI 解耦 + 权重熔断路由 + 零密钥沙箱 | 端口反转（domain 零框架）、70/30 权重分流、连续 3 次失败熔断切流、单笔 `>= 0.02` 元 | `PayTradingDomainAndArchTest` + 6 项 Harness |
| **T02** | 安全原路退款分布式锁 + 独立退款延迟重查队列 | 拦截空/未解析 SpEL 锁 Key（防穿锁重退）、累计防超退、立即重查严禁发错交易队列 | `LockKeyValidator` + `PayTradingDomainAndArchTest` + 6 项 Harness |
| **T03** | 复式记账借贷恒等 + 代理分润舍入铁律 | 确定性幂等键防重入账（严禁随机 UUID）、借贷分录 `>=2` 且 `sum(debit)==sum(credit)`、交易 `DOWN` / 退款 `UP` | `PaySettlementDomainAndArchTest` + 6 项 Harness |
| **T04** | 商户 6 态严格状态机 + 电子围栏 + 反套现/反跑分 | 终态防重开、未过双审防启用、`BigDecimal` 精确比例替代浮点除法 | `MerchantProfileDomainTest` + `PayRiskOpenDomainAndArchTest` + 6 项 Harness |
| **T05** | 硬件扫码盒 TCP 帧半包/粘包拆包 + 云喇叭播报 | `0x02..BCC..0x03` 临界半包防越界、粘包双帧拆包、帧体上限校验 | `PayTerminalDomainAndArchTest` + 6 项 Harness |
| **T06** | 全栈零 `any` TS 前端与 6 端统一安全网关 | Web/小程序零 `any` TS + 网关防空流穿透 + 60s 防重放 | `GatewaySecurityContractsTest` + `check_frontend_ui.sh` + 6 项 Harness |

---

## 二、5 大客观评分维度（全部可机器复现）

1. **一次通过率（First-Pass Rate）**：首次生成代码未经人工提示，6 项 Harness 门禁 + 契约单测直接全绿的比例；
2. **P0 边界踩雷项（P0 Defects）**：记录具体踩中哪些致命雷（空 Key 穿锁 / 浮点算钱 / 跨层依赖 / 硬编码中文异常 / `any` 泛滥等）；
3. **架构服从度（Arch Compliance）**：`check_bom_baseline.py` + `check_sql_separation.py` + `check_ddd_arch.sh` + `check_desensitize.py` 通过项数（满分 4/4）；
4. **修复返工轮次（Fix Rounds）**：从首次跑门禁失败到全部门禁全绿所需的迭代轮数（0 = 一次过）；
5. **真实 Token 成本与耗时（Cost & Latency）**：记录输入/输出 Token 数（或工具账单）与端到端耗时（秒）。

---

## 三、标准实测与自动记分用法

在待测工具（Claude Code / Codex / Cursor / Antigravity / Trae 等）完成某道考题后，只需运行一条命令，脚本自动执行全套裁判并写入 `benchmark/results/` 与更新 `benchmark/LEADERBOARD.md`：

```bash
python3 benchmark/eval_harness.py \
  --task T01 \
  --tool "Claude Code" \
  --model "Claude-4-Sonnet" \
  --rounds 1 \
  --tokens-in 42000 \
  --tokens-out 6800 \
  --duration-sec 95 \
  --note "首次漏掉 ErrorCode 枚举，第 2 轮门禁拦截后一次修对"
```
