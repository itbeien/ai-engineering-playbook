# S01 支付系统 — 核心领域模型与架构守卫示例

本目录精选了《AI工程化实战 · S01（六端微服务企业级支付生产系统）》中**可直接独立审阅的核心 Java 源码与契约测试**，用于展示如何通过 **DDD 分层隔离 + 强领域不变量 + ArchUnit 自动化门禁** 约束 AI 写出生产级金融代码。

## 文件清单

| 文件 | 核心设计亮点 | 对应视频专题 |
|---|---|---|
| [`PayOrder.java`](./PayOrder.java) | 支付订单聚合根：5 态严格状态机 + `0.02` 元最低交易额校验 + 累计退款金额硬校验（防并发超退） | EP04 / EP06 / EP07 |
| [`ChannelRouter.java`](./ChannelRouter.java) | 企业级多支付通道 SPI 智能路由器：按权重选路 + 故障通道熔断自动切流 | EP04 |
| [`LedgerVoucher.java`](./LedgerVoucher.java) | 复式记账凭证领域模型：强制借贷分录 ≥ 2 条、`sum(debit) == sum(credit)` 借贷恒等 + 确定性幂等键防重 | EP02 |
| [`LockKeyValidator.java`](./LockKeyValidator.java) | 分布式锁防空 Key 校验器：杜绝锁 Key 解析为空导致全表串锁 | EP07 |
| [`ErrorCode.java`](./ErrorCode.java) & [`PayBizException.java`](./PayBizException.java) | 统一业务错误码与异常体系：配合 `check_desensitize.py` 彻底消灭硬编码中文异常 | EP02 / EP05 |
| [`PayTradingDomainAndArchTest.java`](./PayTradingDomainAndArchTest.java) | 交易域契约单测 + ArchUnit 架构测试：强守 `domain` 层零 Spring / MyBatis 注解污染 | EP06 / EP07 |

> 说明：本目录为公开精选示例。完整 6 端（7 大微服务 + 3 端 Web + 3 端小程序）与 14 个里程碑全套工程源码见《AI工程化实战》会员完整版。
