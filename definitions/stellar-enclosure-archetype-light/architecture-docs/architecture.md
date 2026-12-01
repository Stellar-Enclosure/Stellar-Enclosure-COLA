# light 脚手架架构

更新：2026-12-01。以 `stellar-enclosure-source-light` 的 POM、Java 和架构测试为事实来源。单模块业务工程，按现有 HTTP/GraphQL/MQ 入口和 start 装配。

## 项目与模块

一个 Maven 工程，使用 common、facade、domain、application、infrastructure、adapter、start 的现有包职责，不拆成七个模块。


## 当前源码定位

以下入口相对正常源工程 `stellar-enclosure-source-light`；生成工程替换项目/包名前缀。修改前重查源码，不按旧文档猜类名。

| 责任 | 源码入口 |
| --- | --- |
| Domain 业务端口 | `src/main/java/top/egon/cola/archetype/source/light/domain/teaching/service/CourseDomainService.java` |
| Domain 业务端口 | `src/main/java/top/egon/cola/archetype/source/light/domain/teaching/service/CourseIdempotencyService.java` |
| Domain 业务端口 | `src/main/java/top/egon/cola/archetype/source/light/domain/teaching/service/SchoolClassDomainService.java` |
| Application 用例 | `src/main/java/top/egon/cola/archetype/source/light/application/teaching/manage/CourseManage.java` |
| Application 用例 | `src/main/java/top/egon/cola/archetype/source/light/application/teaching/manage/SchoolClassManage.java` |
| Application 用例 | `src/main/java/top/egon/cola/archetype/source/light/application/user/manage/PermissionManage.java` |
| Infrastructure Repository | `src/main/java/top/egon/cola/archetype/source/light/infrastructure/teaching/repo/ClassCourseScheduleRepository.java` |
| Infrastructure Repository | `src/main/java/top/egon/cola/archetype/source/light/infrastructure/teaching/repo/CourseRepository.java` |
| Infrastructure Repository | `src/main/java/top/egon/cola/archetype/source/light/infrastructure/teaching/repo/SchoolClassRepository.java` |
| 架构校验 | `src/test/java/top/egon/cola/archetype/source/light/architecture/LightPersistenceArchitectureTest.java` |

此表是定位入口，不是全部用例清单；完整业务契约与运行配置见生成工程 README 和对应源码/测试。

## 分层与协议

Domain 持有业务对象、规则和服务端口；Application 编排用例和事务；Infrastructure 实现领域端口并拥有 PO、Mapper/XML、Repository、缓存、MQ 与外部 client；Adapter 处理协议、校验和转换；starter/start 只装配。业务代码按领域优先放置，如 `infrastructure/user/dao`、`infrastructure/user/po`、`infrastructure/user/converter`、`infrastructure/user/repo`，这些技术目录平级。

Domain service 不继承技术 CRUD 接口，Infrastructure 不反向依赖 Application。Facade 是当前项目自己的协议叶子；对端契约通过发布工件消费，不复制一份对端 Proto。Native/Open 保持各自当前 POM 中的平台或公共栈协议依赖，不因其他模板存在某项依赖就引入。

## 持久化与数据库

持久化模块必须使用 `stellar-enclosure-component-common-mybatis-plus-sharding-jdbc-ext-spring-boot-starter`。PO 继承 `EgonModel`，具体 Repository 继承 `EgonColaRepository`，DAO 继承 `EgonColaMapper`。Command 使用受守卫写入并检查版本/影响结果，Query 使用具名 Mapper XML。禁止 ActiveRecord、QueryChain 和通用 Wrapper 绕过。Domain 不暴露技术 PO 泛型。

组件统一管理数据源/拓扑与 `EgonColaPostgreDdlRunner` 受管 DDL，使用 `db/egon-mp` 与 `repository-manifest.json`，仅对物理 PRIMARY 执行初始化/检查。空库初始化；受管库核对 checksum、前缀和路由指纹；非空未受管库报 REBUILD_REQUIRED。旧 B/V/manual SQL 是档案，不是运行入口。`spring.sql.init.mode=never` 不会禁用该组件 runner。

保留当前 Snowflake Long ID、租户路由、version 和 `LocalDateTime deletedAt`；NULL 表示有效。业务唯一键必须组合业务列与 deleted_at，租户业务键还需 tenant_id。普通含 NULL 的联合唯一键无法单独保证有效行唯一，需验证数据库 NULLS NOT DISTINCT 能力或联合键 + 有效行部分唯一索引。检查旧业务列单独唯一约束、删除后重建、重复删除时间戳、恢复、并发和分片语义。本次通过下一版本 `V20261201_001` SQL 补齐租户/业务列/deleted_at 联合键，保留有效行部分唯一索引处理 NULL；旧 migration 和原有 checksum 不变。真实 PostgreSQL 升级及历史数据冲突仍需独立验收。

## Java 对象与校验

领域实体和可变业务对象使用 class；已有不可变 DTO/Command/Query/Result 的 record 不做批量改造，集合/元素必须保持不可变。class 通用注解为 @Data、@NoArgsConstructor、@AllArgsConstructor、@Accessors(chain = true)。普通构造目标用 @Builder；需要构建父类字段时用 @SuperBuilder 并检查整条父类链，两者不能混用。父类状态参与相等性时用 @EqualsAndHashCode(callSuper = true)，直接 Object 子类不能强用。核对全参目标和零字段重复构造器，不为注解添加无意义继承。

Domain 枚举保持零框架依赖，显式稳定业务码由持久化/协议边界转换，禁止以 .name() 或 ordinal 充当存储契约。@EnumValue 和 @JsonValue 仅可用于边界专属类型，不能加到 Domain 枚举。转换复用 MapStruct/MapStructPlus 和 BaseConverter，保留现有 convertor/converter 包名。Bean Validation 仅在选定入口执行一次，内部方法信任已验证契约；领域状态不变量由领域规则负责。@Qualifier 仅用于多实现消歧或显式锁定 Bean，不强制无歧义依赖硬编码 Bean 名。

## CQERS 执行层

Application 保留 Manage 作为入口，每个 Command、Query 和本服务消费的业务 Event 分别交给
`application/<业务域>/executor/command` 下的 `XxxCmdExe`、`executor/query` 下的 `XxxQueryExe`、
`executor/event` 下的 `XxxEventExe`。Query 保持只读；EventExe 负责消费后的业务处理，出站发布通过
Domain 端口进入 Infrastructure 的 MQ/Outbox 实现。写事务收敛到 CmdExe，不在 ManageImpl/DomainServiceImpl 叠加；外部 HTTP/RPC 调用必须在数据库事务外。幂等和失败处理沿用用例及传输契约；
仅发布的事件和 SSE 流不需要空的消费执行器。

## CQE 与组件复用

Command 是状态变更意图，Query 是无业务副作用读取，Event 是已经发生的事实。Light 写用例通过 Domain 端口，在原事务内同步调用 Infrastructure 的 `TransactionalOutbox.enqueue(OutboxMessage)`。业务行与出站意图经同一 DataSource、事务管理器和物理写组提交或回滚。组件的 `RabbitDeliveryHandler` 按既有路由表投递已提交记录，处理发布确认、重试和永久失败。投递至少一次，消费方的幂等机制保持独立。

中央 archetypes 父 POM 定义 `stellar-enclosure.outbox.version`，Light POM 在自己的 `dependencyManagement` 中显式引用该属性，选用支持多组路由和队列协调的 Starter。`dev` 和 `prod` 默认启用 RabbitMQ，启用时选择 `<env>,readwrite,outbox` profile，通过 `launch.args` 启动时以 `-Pprod -Drun.profile=prod,readwrite,outbox` 打包。按源工程 README 配置三个主库及对应副本，并在三个主库预建空的 `egon_outbox` schema。关闭 RabbitMQ 时使用本地适配器，跳过出站投递。数据库已迁移时保留 `readwrite,outbox`。

事件契约明确 eventId、业务标识、schema version、路由、消费校验/幂等及重试/死信。复用 stellar-enclosure-components 现有 Common、ID、MP、缓存、线程池、协议和观测能力；先列候选 API 与缺口，再决定是否新增实现。纯领域/协议模块不引入无关运行依赖。

## 验证边界

当前模块 POM、架构测试与 packaging verifier 共同限定结构。本次已对齐继承 EgonModel 的 PO 构建与相等性、可变领域实体及向前唯一键迁移；未修改的历史载体不做机械迁移。源码、H2 和进程内 RPC 测试不证明真实 PostgreSQL/ShardingSphere、MQ、注册中心、TLS 或跨进程验收。生成检查只证明包装确定性，不自动启动项目、数据库或容器。

## 分布式 DDL 管理约束

统一复用 `egon-mp-sdj-ext-starter` 对应的 `stellar-enclosure-component-common-mybatis-plus-sharding-jdbc-ext-spring-boot-starter`，不再选用 Flyway。使用组件 `EgonColaPostgreDdlRunner`、显式物理 PRIMARY/schema/role 目标、SQL 版本与 SHA-256 Manifest；数据源与拓扑由 Starter 管理，业务项目不得复制本地 Bootstrapper 或并行使用 MP 默认 IDdl/DdlApplicationRunner。

schema advisory transaction lock 协调多实例；每份 SQL 与 ddl_history 同连接同事务提交。跨物理目标不是全局原子事务，后续目标失败不撤销前面已提交目标；必须设计续跑与幂等。未知提交结果先用新连接核实再决定重试。检查锁/语句/拓扑超时、脚本前缀、checksum 与路由指纹；非空未受管库或漂移不能自动 DROP、repair 或接管历史。

一个逻辑变更新增一个下一版本 SQL 和 Manifest 条目，不改写已应用 SQL/history。执行包括 `V20261201_002` 的完整项目 manifest 时，在 `<env>,readwrite,outbox` 下设置 `EGON_MP_AUTO_MIGRATE=true`。每个主库先在 `egon_outbox` 应用 Starter 的 `db/egon-outbox-mp/manifest.json`，再在 `public` 应用项目 manifest。`V20261201_002` 登记新的路由指纹，组件消息表缺失时中止。实际接线及真实 PostgreSQL 并发和失败恢复需要独立验证。
