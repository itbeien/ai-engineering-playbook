# S01 企业级支付生产系统 — 架构全景与免费实战目录

> 本项目是《AI工程化实战》第一季（S01）的真实生产级实战载体：**从 0 到 1** 基于 **BainSpec SDD（规格驱动开发）+ 6 重自动化 Harness 门禁 + 多 Agent 协同** 落地的一套 **6 端微服务企业级支付生产系统**。

## 1. 技术基线（统一 BOM 锁定）
- **后端**：JDK 25 + Spring Boot `4.1.1` + Spring Cloud `2025.1.1` + Spring Cloud Alibaba `2025.1.0.0` + Spring Security `7.2.0` (OAuth 2.1 RS256)
- **数据与中间件**：MySQL 9.7 LTS（4 库物理隔离：`pay_iam` / `pay_trading` / `pay_settlement` / `pay_terminal`）、Redis 7.4、Nacos 3.0.1、RocketMQ 5.3.2 Proxy、原生 MyBatis XML（100% SQL 物理分离）
- **前端 6 端**：
  - 3 端 Web（运营中台 / 代理商平台 / 商户平台）：Vue 3 + 严格零 `any` TypeScript + Element Plus `2.14.9` + Tailwind v4 + Pinia + Vite
  - 3 端小程序（C 端聚合码牌收银台 / 代理商展业端 / 商户收款端）：Uni-app Vue 3 + 严格零 `any` TS + OpenAPI 3.1 契约生成

## 2. 界面实景预览

| 运营管理中台大盘 | 多支付通道与智能路由配置 |
| :---: | :---: |
| ![运营大盘](./assets/01-web-admin-dashboard.png) | ![支付通道](./assets/03-web-admin-channels.png) |

| 代理商 PC 展业平台 | 商户支付管理后台 |
| :---: | :---: |
| ![代理商平台](./assets/04-web-agent.png) | ![商户后台](./assets/05-web-merchant.png) |

| C 端收银台小程序 | 代理商展业小程序 | 商户收款小程序 |
| :---: | :---: | :---: |
| ![C端收银台](./assets/06-mini-cashier-ui.png) | ![代理商小程序](./assets/07-mini-agent-ui.png) | ![商户小程序](./assets/08-mini-merchant-ui.png) |

## 3. 免费主线视频目录（持续更新）

| 集数 | 主题 | 状态 |
|---|---| :---: |
| EP01 | 支付系统运营中台最难管的两件事：多级服务商层级树防倒贴 + 五大业务红字对比审批流 | ✅ 已发布 |
| EP02 | 支付系统三方对账为什么总对不平？长短款自动核销 + 复式手工调账中台实战 | ✅ 已发布 |
| EP03 | Claude Code/Codex 裸写支付风控翻车！商户 6 态电子围栏 + 反套现/反跑分实战 | ✅ 已发布 |
| EP04 | 多支付通道怎么统一收口不写屎山？多通道 SPI 智能路由 + 零密钥本地沙箱实战 | ✅ 已发布 |
| EP05 | 别再靠 Prompt 管 AI 了！手把手拆解企业级 AI 工程化工作流与自动化门禁源码 | ✅ 已发布 |
| EP06 | 多 Agent 协作失控？两层架构 + 独立质检对抗，把 AI 管成工程团队 | ✅ 已发布 |
| EP07 | 抛弃玩具跑分！手把手搭建企业级支付系统 AI 编程测评靶场（6 道真题 + 自动出榜） | ✅ 已发布 |
| EP08 | AI 写大项目狂烧 Token 还越聊越健忘？长上下文防退化与 `READ_ONLY_CONTEXT` 控本实战 | 🚧 筹备中 |
| EP09 | AI 写底层协议与硬件通信必漏的线上大雷怎么防？扫码盒 TCP 半包粘包 + 云喇叭秒播报契约守护 | 🚧 筹备中 |
| EP10 | 独立开发者与小团队如何用 AI 稳稳交付全栈 6 端生产系统？OpenAPI 契约 + 零 `any` TS 闭环实录 | 🚧 筹备中 |
