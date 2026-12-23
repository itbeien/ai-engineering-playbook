# AI Engineering Playbook — 《AI工程化企业级项目实战》开源工具箱与精选代码

<p align="center">
  <strong>告别“靠 Prompt 祈祷”！用 SDD 工程宪法 + 自动化质量门禁 + 实弹测评靶场，把 AI 编程管成真正的企业级工程团队。</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Series-S01%20支付系统%20%2B%20S02%20IOT共享充电宝-0969DA?style=flat-square" alt="Series" />
  <img src="https://img.shields.io/badge/Java-JDK%2025%20%7C%20Spring%20Boot%204-ED8B00?style=flat-square" alt="Java" />
  <img src="https://img.shields.io/badge/Frontend-Vue%203%20%7C%20Zero--Any%20TS-42B883?style=flat-square" alt="Frontend" />
  <img src="https://img.shields.io/badge/Multi--Agent-13%20AI%20Tools%20Sync-6F42C1?style=flat-square" alt="Multi-Agent" />
  <img src="https://img.shields.io/badge/License-Apache%202.0-blue?style=flat-square" alt="License" />
</p>

> **作者**：[@贝恩聊架构](https://github.com/itbeien)（`itbeien.cn`）  
> **仓库定位**：本仓库是《AI工程化企业级项目实战》系列（**S01 企业级支付生产系统** + **S02 IOT共享充电宝 SaaS 生产系统**）的**官方开源资料与免费引流代码库**。  
> **硬件协议适配**：**欢迎各大充电宝厂商在 S02 IOT共享充电宝 SaaS 系统中适配协议**（可通过 GitHub Issue 或官网联系作者对接）。  
> 如果这套工程化工具箱帮你在团队或独立开发中少踩了坑，欢迎点亮右上角 **⭐️ Star**，持续接收每期实战代码与 AI 工具实测榜单更新！

---

## 为什么建这个仓库？

在真实企业项目中落地 Claude Code / Codex / Cursor / Antigravity / Windsurf 等 AI 编程工具时，开发者最常踩 5 个致命深坑：
1. **多窗口互相覆盖代码**：没有统一“工程宪法”与禁改区，3 个 AI 窗口同时改代码直接撞车。
2. **AI 偷懒破坏架构**：擅自在子模块 `pom.xml` 乱加 `<version>`、在 Mapper 接口用 `@Select` 写 SQL、在 `domain` 领域层注入 Spring Bean。
3. **金融与边界逻辑漏写**：并发退款超退 1 分钱、复式记账借贷不平、分布式锁 Key 为空。
4. **越聊越健忘、Token 狂烧**：无约束全仓读代码，上下文污染导致后期输出质量断崖式下跌。
5. **不知道哪个模型/工具真能打**：网上全是玩具级算法跑分，缺少真实生产级企业代码测评靶场。

本仓库把我们在 **S01 支付系统** 与 **S02 IOT共享充电宝** 两个真实生产级项目中跑通的 **4 大开源武器** 完整开放出来，**克隆即可套用到你自己的任意项目**。

---

## 仓库全景目录

```text
ai-engineering-playbook/
├── bainspec/                      # 1. BainSpec SDD 多 Agent 统一规则脚手架
│   ├── bin/bainspec.py            #    一键同步 13 款主流 AI 编程工具 + init-project + new CHG
│   ├── constitution.template.md   #    企业级工程宪法模板（开箱即改）
│   ├── project.json               #    包名与安全红线配置模板
│   ├── rules-examples/AGENTS.md   #    多 Agent 最小上下文与禁改区规则示例
│   └── EXTENDING.md               #    跨项目复用与增量变更指南
├── harness/                       # 2. 自动化质量门禁脚本（CI / 本地毫秒级硬拦截）
│   ├── check_desensitize.py       #    包名越界 + 敏感词 + 硬编码中文异常拦截
│   ├── check_bom_baseline.py      #    子模块 pom.xml 擅自写 <version> 拦截
│   ├── check_sql_separation.py    #    Java 注解 SQL (@Select/@Update 等) 物理分离拦截
│   ├── check_ddd_arch.sh          #    ArchUnit DDD 四层隔离门禁
│   └── check_domain_contracts.sh  #    核心领域契约单测门禁
├── benchmark/                     # 3. 企业级 AI 编程实弹测评靶场
│   ├── BENCHMARK_SPEC.md          #    6 道支付生产级真题 + 5 项机器指标 + 防作弊只读目录规范
│   ├── eval_harness.py            #    自动化裁判脚本（一键跑静态门禁 + 契约单测 + 自动出榜）
│   ├── LEADERBOARD.md             #    持续更新的真实工具 & 模型实测榜单（零编造跑分）
│   └── results/                   #    每场测评的可复核 JSON 证据记录
├── examples/                      # 4. S01 & S02 精选可审阅核心源码与契约测试
│   ├── s01-payment-core/          #    PayOrder / ChannelRouter / LedgerVoucher / LockKeyValidator / ArchTest
│   └── s02-powerbank-saas/        #    AbstractDddArchitectureTest / BillingRule / BillingRuleContractTest / GatewaySecurityContractTest
└── docs/                          # 5. 双项目架构全景与界面预览
    ├── s01-payment-overview.md    #    S01 支付系统 6 端架构 + 免费实战视频总目录
    ├── s02-powerbank-overview.md  #    S02 共享充电宝 SaaS+IoT 架构全景
    └── assets/                    #    S01 运营/代理/商户 Web + 3 端小程序实景图
```

---

## 5 分钟快速上手

### 1. 给你的项目装上“多 Agent 统一大脑”（13 款 AI 工具一键同步）
```bash
git clone https://github.com/itbeien/ai-engineering-playbook.git
cd ai-engineering-playbook

# 查看 BainSpec 支持的所有命令（init-project / sync-agents / new）
python3 bainspec/bin/bainspec.py --help
```
修改 `bainspec/constitution.template.md` 与 `bainspec/project.json` 后，运行 `sync-agents` 即可自动生成并同步 `AGENTS.md`、`CLAUDE.md`、`.cursor/rules/`、`.windsurfrules`、`.clinerules`、`.trae/rules/`、`.lingma/rules/` 等 13 套 AI 规则文件，彻底消除多工具规则打架。

### 2. 一键接入 3 条毫秒级静态质量门禁
```bash
# 在你的 Java / Spring Boot 项目根目录运行：
python3 harness/check_desensitize.py /path/to/your-project
python3 harness/check_bom_baseline.py /path/to/your-project
python3 harness/check_sql_separation.py /path/to/your-project
```
详细接入与 CI 配置见 [harness/README.md](./harness/README.md)。

### 3. 查阅真实生产级代码与契约测试范例
- **S01 企业级支付核心**：[examples/s01-payment-core/](./examples/s01-payment-core/README.md)（订单状态机防超退、多通道 SPI 智能路由、复式借贷恒等记账、分布式锁防空 Key、ArchUnit 分层守卫）
- **S02 IOT共享充电宝 SaaS**：[examples/s02-powerbank-saas/](./examples/s02-powerbank-saas/README.md)（跨项目通用 `AbstractDddArchitectureTest` 基类、阶梯计费领域模型与契约测试、网关安全契约测试；**欢迎各大充电宝厂商在 SaaS 系统中适配协议**）

### 4. 运行企业级 AI 编程实弹测评靶场
查看 [benchmark/BENCHMARK_SPEC.md](./benchmark/BENCHMARK_SPEC.md) 与 [benchmark/LEADERBOARD.md](./benchmark/LEADERBOARD.md)，用统一 6 道生产真题与 `eval_harness.py` 自动裁判脚本对比不同 AI 模型和工具的真实工程交付能力。

---

## 双项目实景预览

| S01 支付运营中台大盘 | S01 多支付通道智能路由 |
| :---: | :---: |
| ![运营中台](./docs/assets/01-web-admin-dashboard.png) | ![支付通道](./docs/assets/03-web-admin-channels.png) |

| S01 C 端收银台小程序 | S01 代理商展业小程序 | S01 商户收款小程序 |
| :---: | :---: | :---: |
| ![C端收银台](./docs/assets/06-mini-cashier-ui.png) | ![代理商小程序](./docs/assets/07-mini-agent-ui.png) | ![商户小程序](./docs/assets/08-mini-merchant-ui.png) |

更多架构细节、开发排期与免费主线视频目录：
- 🗓️ [14 天双项目公开迭代与开源路线图（每日更新）](./docs/ROADMAP.md)
- 📘 [S01 企业级支付生产系统架构与实战目录](./docs/s01-payment-overview.md)
- 📗 [S02 IOT共享充电宝 SaaS 系统架构全景](./docs/s02-powerbank-overview.md)

---

## 开源与完整版边界说明

- **本开源仓库（永久免费）**：完整开放 **BainSpec SDD 脚手架**、**Harness 自动化质量门禁**、**企业级 AI 编程测评靶场与实测榜单**、以及 **S01/S02 核心领域代码与 ArchUnit/契约测试范例**。
- **完整版全栈源码（6 端支付系统 + 4 端共享充电宝全量 14 里程碑规格与源码）**：归档于作者私有工程仓，随《AI工程化实战》深度实战课程与会员计划同步维护。

---

## 交流与持续更新

- 每周持续更新 **AI 工程化实战视频**、**主流 AI 编程工具/模型实弹测评数据** 与 **新增门禁规则**。
- 欢迎提 Issue 讨论你在团队落地 AI 编程、多 Agent 协作、SDD 规格开发或 ArchUnit 门禁时遇到的真实问题！
