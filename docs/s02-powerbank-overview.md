# S02 IOT共享充电宝 SaaS 生产系统 — 架构全景

> 本项目是《AI工程化实战》第二季（S02）的真实生产级实战载体：**从 0 到 1** 基于 **BainSpec SDD + 自动化质量门禁** 落地的一套 **多端 IOT共享充电宝 SaaS 生产系统**，重点攻克 **SaaS 多租户分润计费 + IoT 机柜长连接通信 + 硬件异常兜底** 三大工程难题。

## 1. 技术基线
- **后端**：JDK 25 + Spring Boot 4 + Spring Cloud Alibaba + 原生 MyBatis（SQL 与 Java 100% 物理分离）+ MySQL + PostgreSQL + Redis + MinIO + RocketMQ + Nacos
- **Web 端**：Vue 3 + 严格零 `any` TypeScript + Element Plus `2.14.9` + Pinia + Vite + Vue Router + Tailwind CSS
- **小程序端**：Uni-app Vue 3 + TypeScript + Tailwind CSS

## 2. 核心业务域与工程痛点
1. **统一网关与多端隔离（`power-gateway` / `power-iam`）**：运营、代理、商户、C 端租借四端鉴权严格隔离，配合 [`GatewaySecurityContractTest.java`](../examples/s02-powerbank-saas/GatewaySecurityContractTest.java) 守住安全边界。
2. **多阶梯租借计费与分润（`power-rental`）**：支持免费时长、按半小时/小时阶梯计费、24 小时封顶价、多级分润比例，全部封装在纯 Java 领域模型 [`BillingRule.java`](../examples/s02-powerbank-saas/BillingRule.java) 中。
3. **通用 DDD 架构约束（`power-common`）**：沉淀出可直接复用于任意 Java 项目的 [`AbstractDddArchitectureTest.java`](../examples/s02-powerbank-saas/AbstractDddArchitectureTest.java)，从编译测试阶段自动阻断架构腐化。

---

> 🤝 **硬件协议开放适配**：本系统 IoT 机柜通信层采用可扩展协议适配设计，**欢迎各大充电宝厂商在 SaaS 系统中适配协议**（可通过 GitHub Issue 或联系作者对接）。
