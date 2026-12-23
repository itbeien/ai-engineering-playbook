# 企业级 AI 工程化实战 — 工程宪法模板（Constitution Template）

> **适用范围**：本文件为团队与所有 AI 编程助手（Claude Code / Codex / Cursor / Windsurf / Antigravity / Trae / 通义灵码 / CodeBuddy / Kimi 等）必须 100% 遵守的硬性工程红线。
> 配合 `bainspec/bin/bainspec.py sync-agents` 一键同步至 13 款主流 AI 工具，并由 `harness/` 自动化脚本在本地与 CI 中硬拦截。

---

## 一、包名、署名与安全红线
1. **顶层包名锁定**：在 `bainspec/project.json` 中声明 `base_package`，严禁 AI 随意创建其他包路径。
2. **敏感信息零泄露**：严禁提交内网 IP、明文密钥、生产账号密码及禁止词清单中的任何标识（由 `harness/check_desensitize.py` 自动拦截）。

## 二、技术基线与依赖版本统一锁定
1. 锁定统一技术栈（示例：JDK 25 + Spring Boot 4.1.1 + Spring Cloud 2025.1.1 + Spring Security 7.2.0 OAuth 2.1）。
2. 所有依赖版本由父工程 `pom.xml` 的 `<dependencyManagement>` 统一锁定，**任意子模块 `pom.xml` 严禁自带 `<version>`**（由 `harness/check_bom_baseline.py` 自动拦截）。

## 三、数据隔离与 MyBatis SQL 物理分离
1. 微服务按业务域实施物理分库隔离，严禁跨库连表查询、跨库视图或跨服务直连对方数据库。
2. **原生 MyBatis SQL 物理分离**：SQL 语句 100% 写在 `src/main/resources/mapper/**/*.xml` 中；**严禁在 Java 代码中使用 `@Select` / `@Insert` / `@Update` / `@Delete` / `@*Provider` 注解写 SQL**（由 `harness/check_sql_separation.py` 自动拦截）。

## 四、DDD 四层隔离铁律
1. 依赖方向严格单向：`interfaces → application → domain ← infrastructure`。
2. `domain` 核心业务层必须保持纯粹，**严禁引入 Spring (`org.springframework.*`)、MyBatis (`org.apache.ibatis.*`) 或其他框架注解**（由 ArchUnit 架构约束测试自动守卫）。

## 五、资金、并发与异常规范
1. **金额严禁 `double` / `float`**：一律使用 `BigDecimal`，明确舍入方向（如向下舍入防超分、向上舍入防倒挂）。
2. **幂等与防并发**：分布式锁 Key 禁止解析为空；复式记账凭证必须绑定确定性业务幂等键（`bizTradeNo + bizType`），严禁每次 `UUID.randomUUID()`。
3. **统一业务异常**：严禁在业务代码中 `throw new RuntimeException("硬编码中文")`，一律通过统一 `ErrorCode` 枚举与业务异常类抛出，支持国际化与集中监控。

## 六、前端确定性红线
1. 统一采用 **Vue 3 + 严格零 `any` TypeScript + Element Plus + Tailwind CSS + Pinia + Vite**。
2. 前后端严格按 OpenAPI 契约生成类型定义，禁止随手写 `as any` 绕过类型检查。
