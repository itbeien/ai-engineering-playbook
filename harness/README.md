# Harness 自动化质量门禁（Automated Quality Gates）

在企业级 AI 工程化实践中，**绝不能只靠口头 Prompt 约束大模型**。本目录沉淀了我们在《AI工程化实战》S01（支付系统）与 S02（共享充电宝 SaaS+IoT）两个真实生产级项目中提炼出的可复用自动化质量门禁脚本。

## 门禁清单

| 脚本 | 拦截问题 | 执行方式 |
|---|---|---|
| [`check_desensitize.py`](./check_desensitize.py) | 顶层包名越界、敏感词/内网 IP 泄露、`throw new Exception("硬编码中文")` | `python3 harness/check_desensitize.py <project_root>` |
| [`check_bom_baseline.py`](./check_bom_baseline.py) | AI 擅自在子模块 `pom.xml` 中写入 `<version>` 破坏父工程 BOM 统一版本锁 | `python3 harness/check_bom_baseline.py <project_root>` |
| [`check_sql_separation.py`](./check_sql_separation.py) | AI 偷懒在 Java Mapper 接口中使用 `@Select`/`@Update` 注解写 SQL | `python3 harness/check_sql_separation.py <project_root>` |
| [`check_ddd_arch.sh`](./check_ddd_arch.sh) | 调用 Maven 运行 ArchUnit 架构测试，拦截 `domain` 层引入 Spring/MyBatis 框架依赖 | `bash harness/check_ddd_arch.sh` |
| [`check_domain_contracts.sh`](./check_domain_contracts.sh) | 运行核心领域契约单测，守住金额精度、防超退、状态机流转、复式借贷恒等边界 | `bash harness/check_domain_contracts.sh` |

## 接入你的项目（3 步落地）
1. 将 `harness/` 与 `bainspec/project.json` 复制到你的项目根目录。
2. 在 `bainspec/project.json` 中修改 `base_package`、`forbidden_patterns` 与 `scan_dirs`。
3. 将三条 Python 静态门禁接入 Git `pre-commit` 或 GitHub Actions CI，毫秒级拦截 AI 违规改动。
