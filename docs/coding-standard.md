# Stellar-Enclosure Java、组件与 CQE 编码规范

更新于 2026-12-01。本文规定新增和修改的 Java 代码应遵循的约定。模块结构与 API 以源码为准。React Admin 另见[前端编码规范](frontend-coding-standard.md)。

## 对象与 Lombok

普通 POJO、持久化实体和可变业务对象使用 `class`，不按字段多少改成 record。通用注解为 `@Data`、`@NoArgsConstructor`、`@AllArgsConstructor`、`@Accessors(chain = true)`；Builder 与相等性按场景选择：

| 场景 | 规范 |
| --- | --- |
| 无继承字段参与构建的普通类 | 使用 `@Builder`，核对全参构造目标 |
| 需要保持已有构造器或工厂逻辑 | 在对应构造器或方法上使用 `@Builder` |
| Builder 需要包含父类字段，如继承 `EgonModel` 的 PO | 使用 `@SuperBuilder`，实际父类链必须配套支持，不与 `@Builder` 混用 |
| 父类状态参与相等性 | `@EqualsAndHashCode(callSuper = true)` |
| 直接继承 Object | 不使用 `callSuper = true`；不能为注解虚构父类 |
| 不可变值对象或不可变载体 | 可用 `record`，豁免可变 POJO 注解，集合和元素仍需不可变 |

类级 `@Builder` 必须有匹配构造目标；存在显式构造器时优先标注该构造器。与 Lombok 无参/全参构造器组合时，按项目实际版本检查生成结果。零字段类不能重复生成相同签名。`@RequiredArgsConstructor` 用于业务 Bean 注入，不作为 POJO 构造器堆叠要求。SuperBuilder 的 `toBuilder=true` 也要求父类链配套支持。版本与 import 以受管依赖为准。

依据：[Lombok Builder](https://projectlombok.org/features/Builder)、[SuperBuilder](https://projectlombok.org/features/experimental/SuperBuilder)、[EqualsAndHashCode](https://projectlombok.org/features/EqualsAndHashCode)。

领域实体、持久化实体、持有可变集合或暴露原地修改方法的对象均使用 `class`。`record` 用于具有不可变值语义的对象，已有不可变 DTO/Command/Query/Result 保留。值对象可用紧凑构造器规范化、检查不变量，并将传入集合复制为不可变集合。PO、BO、DTO、VO、Query、Command、Event、Result 按实际职责命名，映射只为确实存在的边界引入。DAO/Mapper 是访问组件。Light、Service、Web 的 `lombok.config` 允许按上述约定使用 `@Data`。

## 包、注释与业务实现

DDD 使用当前产品的领域优先目录，不自建第三套架构；准确模块依赖与端口位置见[架构总览](architecture-overview.md)。简单三层结构保持现状。注释沿用相邻代码风格，解释业务含义、约束、事务/并发或兼容原因，不机械复述字段和方法。

业务类使用 `@Slf4j` 和稳定的显式 Spring Bean 名。依赖注入使用 `final` 字段和 `@RequiredArgsConstructor`。只有存在多实现歧义或需要显式锁定 Bean 时使用 `@Qualifier`，并核对 `lombok.config` 是否会把注解传到构造器参数。单一且无歧义的依赖按类型注入，包括配置属性 Bean。日志保留业务标识与失败阶段，避免输出秘密或不必要的个人信息。

复用现有组件和 JDK/已管理 Commons/Guava 工具，禁止重复基础工具。多环境配置保持 Key 结构一致，新增配置应明确约束、默认值和秘密来源。只有确实需要隔离职责或变化时才引入接口、工厂或额外层次。仅在能够映射为明确的业务或协议错误，或能执行真实恢复时捕获异常，其余交给全局异常处理器。若在局部记录发送失败等必要诊断，记录后继续传播异常。

## 枚举与转换

- Domain 枚举保持零框架依赖。持久化和协议映射层显式转换稳定的业务码，例如使用 `code`、`externalCode()` 及对应的反向映射。已入库或已发布的码值应保持兼容。禁止用 `.name()`、ordinal 或默认序列化形成存储或协议契约。
- 只有持久化或协议专用的边界枚举可以分别使用 MyBatis-Plus `@EnumValue` 或 Jackson `@JsonValue`。在相关边界明确定义未知值、`null` 和反序列化错误的处理方式。
- 转换复用 MapStruct/MapStructPlus 和 Common `BaseConverter<S,T>`（双向）或 `BaseForwardConverter<S,T>`（不可逆投影）。保留现有 `convertor`、`converter` 包名和代码生成器契约，Java `package` 声明与源码路径一致。业务映射应显式表达，不以 JSON、反射或 BeanUtils 代替。
- 外部 JSON 使用 Spring Boot Jackson，日期使用 `java.time`；明确 Long ID 在 HTTP/GraphQL 前端边界的字符串表示与内部数值表示。

## 组件复用与 MP Starter

必须尽量使用 `stellar-enclosure-components`：先检查 Common、校验/转换、ID、MP、缓存、RPC、安全、线程池、观测、事务消息等已有能力。记录候选模块/API、匹配点、缺口和选择；已有组件满足时不自建替代基础设施，也不为“全部使用”向纯协议模块引入无关依赖。

持久化实现必须使用准确 Maven 工件 `top.egon:stellar-enclosure-component-common-mybatis-plus-sharding-jdbc-ext-spring-boot-starter`，版本由父 POM/BOM 管理。“Egon-Cola-MP-starter”只是简称。

- PO 继承 `EgonModel<T>`；复用 id、tenantId、审计字段、`LocalDateTime deletedAt` 和 version。
- Infrastructure 的具体 Repository 继承 `EgonColaRepository`，DAO/Mapper 继承 `EgonColaMapper`。Domain service 端口只声明业务语义，不继承技术 CRUD 接口。
- `dao`、`po`、`converter`、`repo` 按当前领域目录平级放置；禁止照搬旧 `repo/dao`、`repo/po` 布局。
- Command 使用受保护的 save、带版本的 update/delete 与批处理，检查影响结果。更新必须传入读取实体时得到的原始版本，禁止更新前重查后用数据库最新版本覆盖。Query 使用具名 Mapper XML，明确有效行与路由条件。复用 MP 租户拦截时，核对对应表受拦截器覆盖、租户来自可信上下文，并检查最终 SQL 的租户谓词。集合为空时查询应返回空结果。
- 禁止 ActiveRecord、QueryChain 和通用 Wrapper 绕过。自定义写 SQL 核对乐观锁、业务前态与路由键。
- 具体 Repository 声明缓存读写注解和一致的 Key/TTL；普通 CRUD 不隐式负责缓存失效。

## 注解驱动校验

基于 Jakarta 原生约束、组合/自定义 `@Constraint` 注解与 `ConstraintValidator` 扩展，配合 `@Valid` 级联、`@Validated` 方法激活、分组及必要的分组转换。

同一组输入约束只在一个实际入口校验一次。入口可以是 Controller、Facade、MQ Consumer，或统一承接多种调用方式的 Application 用例入口。内部方法依赖上游契约，避免逐层重复 `@Valid`、判空、`Objects.requireNonNull` 或调用 `ValidationUtils`。只有需要手工触发校验的入口才调用 `ValidationUtils`，并为拒绝路径测试实际的错误映射。跨字段输入规则使用类级约束，依赖数据库状态的业务不变量交给所属领域和用例事务。

## 软删除唯一键

业务唯一键必须由业务列（有租户范围时包含 tenant_id）与 `deleted_at` 共同组成。用户简称 deleteAt 对应现有 Java `deletedAt`，不能另加同义字段。主键身份及明确永久去重的技术键单独说明语义。

当前 MP 有效行使用 NULL：普通 `UNIQUE (tenant_id, code, deleted_at)` 不能单独保证有效行唯一。必须保留联合键，并按数据库能力选择 NULLS NOT DISTINCT，或增加 `UNIQUE (tenant_id, code) WHERE deleted_at IS NULL` 有效行约束。只有部分索引不能静默替代用户要求的联合键；只在业务列上的旧唯一约束也不能保留并继续阻止删除后重建。

验证并发新建、删除后重建、多次软删除时间戳碰撞、恢复冲突、跨租户、业务列 NULL 和跨分片唯一性。升级前核查历史重复数据。DDL 统一使用 MP-SDJ Starter 分布式管理，修正约束时新增下一版本 SQL，并在 `repository-manifest.json` 登记其 SHA-256。已应用 SQL 与历史记录禁止改写。

## 分布式 DDL 管理约束

统一复用 `egon-mp-sdj-ext-starter` 对应的 `stellar-enclosure-component-common-mybatis-plus-sharding-jdbc-ext-spring-boot-starter`，不再选用 Flyway。使用组件 `EgonColaPostgreDdlRunner`、显式物理 PRIMARY/schema/role 目标、SQL 版本与 SHA-256 Manifest；数据源与拓扑由 Starter 管理，业务项目不得复制本地 Bootstrapper 或并行使用 MP 默认 IDdl/DdlApplicationRunner。

schema advisory transaction lock 协调多实例；每份 SQL 与 ddl_history 同连接同事务提交。跨物理目标不是全局原子事务，后续目标失败不撤销前面已提交目标；必须设计续跑与幂等。未知提交结果先用新连接核实再决定重试。检查锁/语句/拓扑超时、脚本前缀、checksum 与路由指纹；非空未受管库或漂移不能自动 DROP、repair 或接管历史。

一个逻辑变更新增一个下一版本 SQL 和 Manifest 条目，不改写已应用 SQL/history。配置基于 `egon.cola.component.mybatis-plus.ddl` 与现有 profile；实际接线及真实 PostgreSQL 并发/失败恢复需要独立验证，文档不声称已完成运行时迁移。

## CQE：Command、Query、Event

| 角色 | 责任 |
| --- | --- |
| Command | 状态变更意图、权限、约束、幂等、事务和失败语义 |
| Query | 只读检索，不隐藏业务写入或业务事件发布 |
| Event | 已发生事实，经事务 Outbox 或 MQ 中间件实际投递 |

Light、Service、Web 的出站业务事件统一使用 `top.egon:stellar-enclosure-component-transactional-outbox-starter`。仓库根 POM 将 `stellar-enclosure.outbox.version` 统一设为支持多库组的 `0.0.2-SNAPSHOT`。三个模板各自在模板根 POM 的 `dependencyManagement` 显式引用该属性。Agent 通过 Components BOM 同样解析到 `0.0.2-SNAPSHOT`。写命令通过 Domain 事件端口调用 Infrastructure，由后者在同一业务事务内同步执行 `TransactionalOutbox.enqueue(OutboxMessage)`。业务写入和入队共用 DataSource、事务管理器、SqlSessionFactory 和物理写入组。入队失败向上抛出并回滚事务。

升级已有 Agent 受管数据库时，先核对 `egon_outbox.ddl_history` 记录的旧路由指纹，再通过外部配置 `egon.cola.component.transactional-outbox.storage.mp.previous-route-fingerprints` 明确允许经核实的旧指纹，由组件现有 manifest 执行增量迁移。配置校验不能代替既有库迁移验收。

组件领取已提交的 Outbox 记录，调用 RabbitMQ DeliveryHandler 处理发布确认、退回和失败。组件负责有界重试和终态标记，消费端仍须幂等。应用不得把入队放入 `afterCommit`、另建发送重试或本地扫表任务。其他工程采用直接 MQ 时，须说明发布确认、事务顺序和双写失败后的恢复策略。

事件契约必须包含事件 ID、业务标识、schema version、目标 topic/exchange/routing key、载荷、消费校验与幂等、重试/死信及观测。SSE 响应流与进程内生命周期回调不自动等于 CQE 业务事件；需明确分类，业务事实不能借此规避投递。

CQE 不要求新建 Event 模块、Event Sourcing 或独立读库。无事件的操作明确记为无事件，三层项目保持原结构。

## CQERS 用例执行规范

本项目在 CQRS 的读写责任分离上，将已接收的业务事件处理作为独立责任，称为 CQERS。每个 Application `XxxCommand`、`XxxQuery` 和待消费的 `XxxEvent` 分别由同一业务域下的 `XxxCmdExe`、`XxxQueryExe`、`XxxEventExe` 执行；目录为 `application/<业务域>/executor/{command,query,event}`。Manage 保留稳定入口，委托 Exe；不要用只转发回 Manage 的空壳执行器。

写用例在 `CmdExe` 或明确的单一用例入口开启事务。`ManageImpl` 与 `DomainServiceImpl` 不叠加 `@Transactional`。写事务只覆盖必须原子完成的读写，外部 HTTP/RPC 在写事务前执行。Query 只读。EventExe 处理本服务收到的业务事件，复用已有写用例时直接调用对应 CmdExe。出站事件通过 Domain 端口和 Infrastructure 的 MQ/Outbox 实现发布。Agent 的 SSE 事件是响应流。详见 [CQERS 架构](cqers-architecture.md)。

## 当前实现与验收边界

- Light、Service、Web 本次涉及的持久化 PO 已统一使用 `@SuperBuilder` 与 `@EqualsAndHashCode(callSuper = true)`。列出的领域实体已改用 `class`。三者各以 `V20261201_001` 向前补齐本次涉及的 `tenant_id`、业务列与 `deleted_at` 联合键，并登记 SHA-256。旧 SQL 继续作为先前迁移使用，有效行的部分唯一索引继续约束 `deleted_at IS NULL`。真实 PostgreSQL 环境的迁移与冲突处理仍需验证。
- 多组部署组合 `<env>,readwrite,outbox`，在 `SHARDING_READWRITE` 拓扑中随业务命令已固定的主库组入队。DBA 在首次启用前为三个物理主库预建空 `egon_outbox` schema。Outbox profile 登记三个业务和三个技术 DDL 目标。Runner 按物理别名和 schema 排序，由组件固定 manifest 先管理每个主库的技术表、索引和独立历史。项目随后执行以 SHA-256 登记的 `V20261201_002`，验证组件消息表就绪并承接新路由指纹。缺表时该版本整体回滚。
- Light 和 Service 沿用 `app.integrations.rabbitmq.enabled`，Web 沿用 `organization.integrations.rabbit.enabled`。关闭该开关时停止持久入队和 Broker 消费、投递。已迁移环境继续启用 `readwrite,outbox`，保留新路由及 DDL 目标。开启时使用原 Exchange、RoutingKey 和消息体，出站确认、退回和重试由组件接管。
- 真实 PostgreSQL 迁移、分片路由和主从复制，以及真实 RabbitMQ 确认、失败恢复与消费端可信租户接线，仍需环境验收。源码检查、内存数据库和无 Broker 装配测试只覆盖各自的验证范围。
- Service 与 Web 的 RabbitMQ 入站消费仍需部署环境接入并验收可信租户上下文。业务库按可信租户隔离，缺少上下文时不可回退到消息体中的租户或默认租户。

对业务路由与新配置一致的既有 `readwrite` 部署，`egon.cola.component.mybatis-plus.ddl.previous-route-exclusions` 仅排除新增的四张技术路由以核对旧指纹。纯三主库 `SHARDING` 等其他拓扑的业务数据迁移和路由过渡需单独验收。首次迁移让六个目标在新拓扑下通过既有受管 DDL 流程。关闭启动迁移时，先在授权的部署环境完成受管 DDL。遇到缺表、摘要或指纹错误时，先核对目标、已安装版本和路由，保留原历史记录。

## 验证与交付

检查模型/枚举、注解校验、组件与依赖边界、唯一键生命周期、CQE 真实投递及失败行为。先运行最小相关编译/测试，再运行适用架构与生成检查。源码、H2 或进程内测试不证明真实 PostgreSQL/ShardingSphere/MQ 验收；不自动启动应用、数据库、浏览器或容器。
