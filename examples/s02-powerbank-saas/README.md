# S02 共享充电宝 SaaS+IoT 系统 — 核心领域与架构守卫示例

本目录精选了《AI工程化实战 · S02（多端共享充电宝 SaaS+IoT 生产系统）》中的高复用架构与契约单测示例：

## 文件清单

| 文件 | 核心设计亮点 |
|---|---|
| [`CabinetProtocolSpi.java`](./CabinetProtocolSpi.java) & [`CabinetProtocolRegistry.java`](./CabinetProtocolRegistry.java) | **开放式充电宝厂商协议适配 SPI 与多厂商注册中心**：零侵入支持多厂商协议共存、帧头自动识别与校验和强拦截（**欢迎各大充电宝厂商在 SaaS 系统中适配协议**） |
| [`CabinetFrame.java`](./CabinetFrame.java) & [`CabinetCommandType.java`](./CabinetCommandType.java) | 跨厂商统一通信标准帧与 10 类标准指令语义层 |
| [`SandboxCabinetProtocolAdapter.java`](./SandboxCabinetProtocolAdapter.java) | 标准沙箱协议参考实现（含 CRC32 完整性校验与防篡改拦截） |
| [`CabinetDevice.java`](./CabinetDevice.java) & [`CabinetSlot.java`](./CabinetSlot.java) | IoT 机柜资产聚合根：最高电量仓位优选、离线拒弹、归还防冲突与心跳超时检测 |
| [`CabinetProtocolAndAssetContractTest.java`](./CabinetProtocolAndAssetContractTest.java) | M06-上 协议编解码、CRC32 防篡改、多厂商路由与机柜状态机契约单测（0.009s 全绿） |
| [`AbstractDddArchitectureTest.java`](./AbstractDddArchitectureTest.java) | **全项目通用 ArchUnit 抽象基类**：只需继承并传入根包名，即可在任意 Spring Boot / DDD 项目中自动拦截 `domain` 层引入 Spring/MyBatis/Jakarta 持久化框架、拦截 `interfaces` 越权直连 `infrastructure` |
| [`BillingRule.java`](./BillingRule.java) | 共享充电宝多阶梯计费领域模型：免费时长、分段单价、24 小时封顶价、押金扣款上限全部收口在纯 Java 领域对象内 |
| [`BillingRuleContractTest.java`](./BillingRuleContractTest.java) | 计费规则高覆盖契约单测：用确定性边界用例守住跨天计费、封顶价、0 元免单边界 |
| [`GatewaySecurityContractTest.java`](./GatewaySecurityContractTest.java) | 统一网关安全契约测试：校验多端 JWT 隔离、白名单放行与非法令牌拦截 |

> 说明：本目录为公开精选示例。完整 4 端（微服务后端 + 运营/代理/商户 Web + C 端小程序 + IoT 机柜通信协议）工程源码见《AI工程化实战》会员完整版。
