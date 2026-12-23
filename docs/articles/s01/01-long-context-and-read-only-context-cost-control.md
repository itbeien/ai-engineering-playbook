# AI 写大项目狂烧 Token 还越聊越健忘？用外置宪法与白名单把上下文压降 96.41%

把一个 6 端微服务支付系统直接丢给 AI 编程助手，最直观的做法是开一个长窗口，让它自己全仓检索、边聊边改。我们在 S01 企业级支付生产系统上没有这么做。

这套系统包含 7 个后端微服务、3 端 Web 和 3 端小程序，共 204 个核心源码与规格文件。能让多款 AI 工具在上面连续迭代 14 个里程碑不跑偏，靠的是 `bainspec` 里定死的两条硬规矩：**把长期记忆外置到工程宪法与里程碑规格；每次改代码只喂 `READ_ONLY_CONTEXT` 最小文件白名单**。

**词元（token）**：大模型切分文本、计算上下文窗口和按量计费的最小单位。中英混合代码里，大约 3~4 个英文字符或 1.5 个汉字算 1 个 token。

**上下文退化**：同一个对话窗口聊得越长、塞进去的无关代码越多，模型对开头核心红线的注意力就越稀释，开始反复忘记既定规范、甚至写坏前面刚修好的逻辑。

## 上下文控本体系由哪几层组成？

```mermaid
flowchart TD
    L1["1. 外置工程宪法层\nbainspec/constitution.md (全局红线)"] --> L2["2. 多工具同步层\nbainspec.py sync-agents (13 款 AI 工具统一大脑)"]
    L2 --> L3["3. 里程碑切片层\nbainspec/milestones/M01~M14 (proposal / design / tasks)"]
    L3 --> L4["4. 最小白名单层\nREAD_ONLY_CONTEXT (仅喂 6 个直接相关文件)"]
    L4 --> L5["5. 机器门禁验收层\nharness 静态脚本 + ArchUnit + 契约单测"]
```

1. **外置工程宪法**：把包名锁定、BOM 版本锁、MyBatis SQL 物理分离、DDD 分层隔离、金融金额与异常红线全部写进 `bainspec/constitution.md`，不再靠聊天记录口头提醒。
2. **多工具同步**：运行 `python3 bainspec/bin/bainspec.py sync-agents`，一键生成并同步 `AGENTS.md`、`CLAUDE.md`、`.cursor/rules/bainspec.mdc`、`.windsurfrules` 等 13 套 AI 规则入口。
3. **里程碑切片**：把整个支付系统切成 M01~M14 共 14 个独立里程碑，每个里程碑目录下只有 4 个文件：`proposal.md`（做什么）、`design.md`（怎么拆）、`tasks.md`（改哪几处）、`acceptance.json`（验收命令）。
4. **最小白名单（`READ_ONLY_CONTEXT`）**：每次开启新任务时，明确限定 AI 只读当前任务必需的 5~8 个文件，绝不全仓乱扫。
5. **机器门禁验收**：改完代码不靠 AI 自夸“已修复”，直接跑 `harness/` 静态门禁与 `mvn test` 契约单测，失败直接打回。

## 真实跑一次，全仓读取和最小白名单差了多少 Token？

我们没有靠拍脑袋估算，而是在 S01 企业级支付系统真实代码库上直接跑了开源测算脚本 `benchmark/measure_context_tokens.py`，以「修改 M07 退款防超退边界」为例，对比 3 种喂入策略：

| 喂入策略 | 读取文件数 | 总字符数 | 单轮估算 Token | 10 轮连续对话累计 Token |
|---|---:|---:|---:|---:|
| **1. 全仓无约束扫描**（直接 `@codebase` / 全库读） | 204 | 341,786 | **95,421** | **954,210** |
| **2. 单微服务模块读取**（读整个 `pay-trading`） | 9 | 19,084 | 4,978 | 49,780 |
| **3. `READ_ONLY_CONTEXT` 最小白名单** | **6** | **11,669** | **3,424** | **34,240** |

实测结果：
- 读取文件数从 **204 个降到 6 个**；
- 单轮输入上下文从 **95,421 token 降到 3,424 token**，直接压降 **96.41%**；
- 10 轮连续调优累计节省超过 **91.9 万 token**，而且因为没有 198 个无关文件的噪音干扰，模型一次写对退款边界和 ArchUnit 约束的概率大幅提高。

这 6 个白名单文件分别是：
1. `bainspec/constitution.md`（工程宪法）
2. `bainspec/milestones/M07/proposal.md`（本次变更范围）
3. `bainspec/milestones/M07/design.md`（退款状态机与防超退设计）
4. `project/backend/pay-trading/.../domain/model/PayOrder.java`（核心订单聚合根）
5. `project/backend/pay-common/.../lock/LockKeyValidator.java`（分布式锁防空 Key 校验）
6. `project/backend/pay-trading/.../PayTradingDomainAndArchTest.java`（契约与架构门禁单测）

## 为什么把记忆外置到文件，比把对话聊长更稳？

因为大模型的注意力不是无限均匀分布的。当你在一个窗口里聊到第 20 轮，中间夹杂了大量报错堆栈、废弃方案和临时试错代码，模型在第 21 轮生成代码时，很容易把“废弃草稿里的旧写法”当成当前上下文参考，这就是典型的**上下文污染**。

把稳定规矩外置到 `constitution.md`，把阶段设计外置到 `milestones/M07/design.md` 之后，每个里程碑或每张变更单（`CHG`）都可以**开一个全新干净的会话窗口**，只加载这 6 个确定性文件，从零噪音起点开工。

**取舍**：开新窗口会丢掉上一轮聊天的“隐性默契”，代价是每次做完一个阶段，必须把真正拍板的决策写回 `design.md` 或 `acceptance.json`。换来的是任意换模型、换工具（Claude Code 切 Cursor 或 Codex）、甚至一周后回来接着干，上下文质量永远保持在第 1 轮的最佳状态。

## 规矩写在文档里，谁来保证 AI 不偷懒越界？

光在 `AGENTS.md` 里写“禁止跨模块乱改、禁止在 Mapper 写 `@Select`、禁止硬编码中文异常”是不够的，模型在上下文紧张时依然会偷懒。真正兜底的是 `harness/` 里的自动化门禁脚本：

- `harness/check_desensitize.py`：校验顶层包名、禁词清单，并拦截业务代码里的 `throw new ...Exception("硬编码中文")`。
- `harness/check_bom_baseline.py`：拦截 AI 擅自在子模块 `pom.xml` 中写入 `<version>` 破坏父工程 BOM 统一版本锁。
- `harness/check_sql_separation.py`：拦截 AI 在 Java Mapper 接口中偷懒写 `@Select` / `@Update` 注解 SQL。
- `PayTradingDomainAndArchTest.java`：用 ArchUnit 从字节码层面拦截 `domain` 核心业务层引入 Spring / MyBatis 框架注解。

只要其中任何一条失败，进程返回非 `0` 退出码，任务直接打回，不给 AI “口头糊弄过关”的机会。

## 最小白名单模式，放到你自己的业务代码里怎么用？

不需要为了控本去重写整套工程，最快落地的三步：

1. **先写一份 1 页纸的 `constitution.md`**：只写你们团队最不能忍的 5~8 条红线（包名、金额类型、SQL 位置、禁止改动的公共模块）。
2. **每次派活给 AI 时，显式贴出「只读清单 + 禁改区」**：告诉它“本次只读这 5 个文件，只允许改这 2 个文件，严禁修改测试断言”。
3. **把最容易被 AI 写坏的 3 条规矩写成 Python/Shell 静态检查脚本**，挂到 `pre-commit` 或 CI 里。

## 在自己电脑上跑一遍（100% 可复现）

本篇使用的控本测算脚本与门禁脚本均已开源：

```bash
git clone https://github.com/itbeien/ai-engineering-playbook.git
cd ai-engineering-playbook

# 对你自己的任意 Java / 全栈项目跑一次上下文 Token 对比测算
python3 benchmark/measure_context_tokens.py /path/to/your-project

# 跑 3 条毫秒级静态质量门禁
python3 harness/check_desensitize.py /path/to/your-project
python3 harness/check_bom_baseline.py /path/to/your-project
python3 harness/check_sql_separation.py /path/to/your-project
```

| 核查位置 | 停下来看什么 |
|---|---|
| `benchmark/measure_context_tokens.py` 的 `estimate_tokens` | 中英混合文本的 ASCII/非 ASCII 估算口径 |
| `benchmark/measure_context_tokens.py` 的 `whitelist_rel` | 你的项目每次任务最少需要喂给 AI 哪几个文件 |
| `bainspec/bin/bainspec.py` 的 `sync-agents` | 13 款主流 AI 编程工具的规则文件是如何一次同步生成的 |
| `harness/check_sql_separation.py` | 静态门禁如何在 0.04 秒内拦截注解 SQL 污染 |

容易出错的地方：

1. **不要把 `target/`、`node_modules/`、`dist/` 算进上下文**：脚本已内置 `SKIP_DIRS` 过滤；如果你自己在 IDE 里手动 `@folder`，忘记排除编译产物会导致上下文瞬间爆表。
2. **白名单不是越少越好**：漏掉 `constitution.md` 或关键领域契约单测，AI 虽省了 Token，但会因为不知道既有不变量而写坏边界逻辑，返工 3 轮反而更贵。
3. **跨任务一定要开新会话**：修完退款再去改对账，千万别在同一个 50 轮的老窗口里继续聊，直接开新窗口并切换对应的 `READ_ONLY_CONTEXT` 白名单。

---

开源仓库地址：https://github.com/itbeien/ai-engineering-playbook
