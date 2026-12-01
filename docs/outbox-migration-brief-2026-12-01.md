# 三套核心母模板 Outbox 迁移公共设计

本次授权以 2026-12-01 用户给定的 Phase 0–2、文件范围、不可变 SQL 和确认前不提交要求为准。保持现有未提交改动，不恢复 Open 产品，不改 Agent 源工程或定义。本文是在并行实施前由 Coordinator 读取真实源码后锁定的公共约定。

## 已核对的组件事实

- 仓库根 POM 统一定义 `stellar-enclosure.outbox.version=0.0.2-SNAPSHOT`。Light、Service、Web 各自在模板根 POM 的 `dependencyManagement` 显式引用该属性管理 `top.egon:stellar-enclosure-component-transactional-outbox-starter`，以取得多主库组路由和队列协调 API。Light 在单模块声明直接依赖，Service/Web 仅由 Infrastructure 声明，直接依赖均继承模板管理的版本。Domain、Application、Facade 通过业务端口保持独立。
- 原生入口：`top.egon.cola.component.outbox.api.TransactionalOutbox.enqueue(OutboxMessage)`。`DefaultTransactionalOutbox` 先检查所选事务，再同步持久化，失败标记回滚。组件内部提交后唤醒只加速领取，不是应用的 DB/MQ 双写。
- 原生投递：`DeliveryHandler`、`RabbitDeliveryHandler`、`RabbitTemplateMessagePublisher`。后者使用 correlated confirms、returns 和 mandatory publishing；ACK/NACK/超时/不可路由按组件结果机制处理。不复制重试循环或扫表任务。
- MP 存储使用 `OutboxMybatisPlusAutoConfiguration`、`OutboxLogicalDataSourceFactory`、`OutboxManagedDdlInitializer`，绑定业务 `DataSource`、事务管理器、`SqlSessionFactory`。`OutboxShardRouting` 根据事务已固定的物理写入组落库，跨组写入拒绝并回滚。
- `OutboxStorageTopology` 支持单主库 `SHARDING`，以及有主从组的 `SHARDING_READWRITE`。启用三套模板的多库组 Outbox 使用 `<env>,readwrite,outbox`。事务原子性限定在同一物理写入组。
- Agent 继续由组件 BOM 解析 Outbox `0.0.1`，它的 `KnowledgeIngestOutboxPublisher` 和 Handler 提供 API 用法参考。三套模板使用的 `0.0.2-SNAPSHOT` 以固定 manifest `db/egon-outbox-mp/manifest.json` 管理技术表和迁移历史，包含 `20260924_001`、`20261027_001`、`20261122_001`。

## 统一落地约定

1. CmdExe 在业务写入后、原事务返回前调用现有 Domain 事件端口；Infrastructure 的现有 MQ 边界改成同步 `enqueue`。移除应用侧 `afterCommit` 直发包装和仅服务于该包装的旧代码，不动 Redis 幂等回滚释放等不同职责的事务回调。
2. Rabbit 模式沿用各模板已有 enabled 配置键、Exchange、RoutingKey 和载荷。使用组件原生 `rabbitmq` channel 和 DeliveryHandler，通过现有路由表接入 `RabbitDestinationResolver`。Web 的原有失败日志/指标可在真正投递边界保留，不能增加新重试层。
3. 保留 Light/Web 载荷中的业务 `eventId`、已有字段及 schema 语义。Service 当前载荷没有独立 eventId 字段，保持载荷不变，由持久化 Outbox/AMQP envelope 提供稳定消息 ID 和 schemaVersion。组件生成技术 messageId，保留其分片前缀机制，不把未加分片标识的业务 ID 强塞到技术主键。入队时从既有可信上下文捕获业务租户和 trace 元数据，不能依赖异步线程的 MDC，也不能把技术租户 0 当业务租户。
4. 沿用各模板的 Rabbit 开关及默认值。enabled=false 关闭 Outbox 自动装配及 Broker 消费、投递。已有迁移库关闭 Broker 时继续保留 `readwrite,outbox` profile、技术表路由和 DDL 目标。enabled=true 的发布统一进入 Outbox，首次启用使用 `<env>,readwrite,outbox`。启用态装配使用进程内测试替身验证。
5. `application-outbox.yml` 中，消息表和两张协调表均使用 `TECHNICAL_GROUP`，schema=`egon_outbox`，默认/legacy 组为 `master_data`，覆盖 `[master_data, shard_0, shard_1]`。技术 `ddl_history` 的逻辑路由为 `SINGLE/master_data/egon_outbox`。保留业务表规则及原租户策略，只增加组件需要的技术表豁免、mapper 路径和四张技术表的精确旧路由排除。
6. DBA 在三个物理主库预建空 `egon_outbox` schema。Outbox profile 登记六个 DDL 目标，三个 `public` 目标使用项目 manifest，三个 `egon_outbox` 目标使用组件固定 manifest。Common runner 按物理别名和 schema 排序，每个主库先处理 `egon_outbox`，再处理 `public`。组件 manifest 管理原生表、索引、技术租户字段和独立历史。项目 `V20261201_002__prepare_transactional_outbox_schema.sql` 以 SHA-256 登记，在验证组件消息表已就绪后承接新路由指纹。缺表时报 `OUTBOX_COMPONENT_SCHEMA_REQUIRED`，该版本事务连同其中任何 schema 创建一并回滚。旧指纹排除只适用于业务路由与当前配置一致的 `readwrite` 拓扑。纯三主库 `SHARDING` 等其他拓扑的业务数据和路由迁移独立验收。
7. 测试必须覆盖业务写入和真实组件 enqueue 同一事务提交/回滚、入队失败回滚业务行、无事务拒绝、投递 ACK/失败传播或组件 retryable 结果，以及 true/false 装配。可以使用 H2/进程内 store fixture，必须标明没有验证真实 PostgreSQL 的分片、锁、复制或 RabbitMQ 端到端。禁止用纯 mock 验证 enqueue 被调用就声称原子性。

## 分工与门禁

- Light Agent：Light 源工程与对应 definitions。
- Service Agent：Service 源工程与对应 definitions。
- Web Agent：Web 源工程与对应 definitions。
- 文档 Agent：docs（保留本 brief 的公共设计，调整须回报）、README、scripts/checks、.agents/skills。
- Coordinator：跨 Agent 审查、最终源码与前端验证、边界脚本、仅通过生成脚本重建 `.generated/`、生成器回归和 Maven archetype 验证、最终报告与建议提交拆分。

现有两个边界脚本不禁止该 Outbox 工件；需补依赖归属、禁止 Domain/Application 泄漏、迁移版本及出站调用结构的实际约束，而不是宽泛放开依赖。旧 SQL、Agent 和 React 源文件已按本轮起点保存哈希基线，收尾按本轮变化核对，不能把上轮未提交工作误认为本轮越界。

Phase 0 时约定不暂存、不提交，等待用户确认。用户随后已明确授权修复 Agent definitions 校验、分批提交并将 COLA 推送至内网 GitLab 和 GitHub；其他仓库不发布。外部 PostgreSQL、RabbitMQ、Docker、浏览器仍不启动。
