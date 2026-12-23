# BainSpec 通用复用与扩展指南（二开加功能 / 复用开发任意全新系统）

> 作者：贝恩聊架构（`itbeien.cn`）  
> 核心理念：**资料包不是“一次性教程”，而是一套可长期复用的企业级 AI 工程化（SDD + Harness）底座。**

---

## 场景一：在本系统中新增或修改功能（增量迭代，不改坏既有代码）

无论你要加一个新业务模块（例如：优惠券、积分商城、消息通知），还是修改已有字段（例如：给租户表增加“套餐到期时间”），**严禁直接口头让 AI 改代码**，严格走以下 3 步：

### 第 1 步：一键生成变更单四件套规格
```bash
python3 bainspec/bin/bainspec.py new CHG-01 \
  --name "租户新增套餐到期时间与自动停用" \
  --scope "power-iam + apps/web-admin" \
  --gates "desensitize,bom,sql_separation,ddd_arch,domain_contracts,frontend_ui"
```
命令会自动创建 `bainspec/milestones/CHG-01/` 下的 `proposal.md`、`design.md`、`tasks.md`、`acceptance.json`，并自动登记到 `registry.json`。

### 第 2 步：让任意 Coding Agent 先补规格，确认后再写代码
把下面这段话直接发给你的 Coding Agent（Claude Code / Cursor / Codex / Trae / Antigravity / Kimi Code / Lingma 等任意工具）：

> 请先阅读 `bainspec/constitution.md` 和 `bainspec/milestones/CHG-01/`。
> 1. 先帮我补全 `CHG-01` 的 `proposal.md`、`design.md`、`tasks.md`，并同步更新 `bainspec/specs/` 下的 DDL / OpenAPI 契约，**先不要改业务代码**，等我确认。
> 2. 我确认后，严格按 `tasks.md` 逐项实现，禁止越界修改 `Out of Scope` 模块。
> 3. 完成后运行 `python3 bainspec/bin/bainspec.py archive CHG-01`，全部门禁通过后再汇报。

### 第 3 步：自动化门禁验收归档
```bash
python3 bainspec/bin/bainspec.py archive CHG-01
```
6 重 Harness 门禁会自动校验：包名规范、BOM 同代、SQL 100% XML 分离、ArchUnit DDD 分层、领域契约单测、前端零 `any` 类型与构建。

---

## 场景二：拿这套模版从 0 到 1 开发其他全新系统（ERP / CRM / WMS / 电商 / AI 平台）

只需要复制本资料包的 `bainspec/` 和 `docker/` 到你的新空仓库，执行以下 3 步即可完全脱胎换骨为你的新系统：

### 第 1 步：一键初始化新项目元信息
```bash
python3 bainspec/bin/bainspec.py init-project \
  --name "企业级 WMS 智能仓储平台" \
  --domain "myteam.com" \
  --package "com.myteam.wms" \
  --author "你的名字"
```
这条命令会自动完成 4 件事：
1. 重写 `bainspec/project.json`（包名、域名、作者唯一真理源）；
2. 重置 `bainspec/milestones/registry.json` 并生成新项目的 `M01` 初始骨架；
3. 自动将门禁 1（`check_desensitize.py`）的包名校验切换为 `com.myteam.wms`；
4. 重新生成中美 13 款主流 Coding Agent 的规则入口（`AGENTS.md`、`CLAUDE.md`、`.cursor/rules/bainspec.mdc`、`.trae/rules/project_rules.md` 等）。

### 第 2 步：按新业务规划里程碑并生成规格
清理 `bainspec/specs/` 下原示例的业务 DDL/OpenAPI，然后用 `new` 命令按垂直切片依次规划你的 `M02`、`M03`、`M04`…：
```bash
python3 bainspec/bin/bainspec.py new M02 --name "认证与权限中心" --scope "wms-iam"
python3 bainspec/bin/bainspec.py new M03 --name "库存与入库出库核心域" --scope "wms-inventory"
python3 bainspec/bin/bainspec.py new M04 --name "Web 仓储工作台" --scope "apps/web-wms" --gates "desensitize,bom,frontend_ui"
```

### 第 3 步：用任意 Coding Agent 按 `next -> 编码 -> archive` 闭环推进
```bash
python3 bainspec/bin/bainspec.py next
# 交由任意 Coding Agent 实现当前里程碑
python3 bainspec/bin/bainspec.py archive M01
```

---

## 附：配置真理源 `bainspec/project.json` 字段说明

| 字段 | 作用 |
| :--- | :--- |
| `project` | 项目英文标识（用于状态看板） |
| `display_name` | 项目展示名（自动写入 13 款 Agent 规则头部） |
| `domain` | 顶级域名（如 `itbeien.cn` / `myteam.com`） |
| `base_package` | Java 顶级包名红线（门禁 1 动态读取校验） |
| `author` | 统一作者署名 |
| `forbidden_patterns` | 可选自定义禁词数组（例如禁止写入内网 IP、测试密钥等） |
| `scan_dirs` | 门禁扫描目录（默认 `["bainspec", "project"]`） |
