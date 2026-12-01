# CQERS 架构与执行规范

CQERS 是本项目对 **Command–Query–Event Responsibility Segregation** 的命名：在 CQRS 的读写责任分离之外，明确本服务收到的业务事件由独立执行器处理。这是项目约定，不假设存在行业统一的 CQERS 标准，也不要求事件溯源、独立读写数据库或新的消息中间件。

## 分层与命名

| 输入或角色 | 应用层位置 | 执行责任 |
|---|---|---|
| `XxxCommand` | `application/<业务域>/pojo/command/` | 表达一次写入或其他有副作用的用例。 |
| `XxxCmdExe` | `application/<业务域>/executor/command/` | 执行对应 Command，如 `CreateUserCommand` 对应 `CreateUserCmdExe`。 |
| `XxxQuery` | `application/<业务域>/pojo/query/` | 表达一次查询，包括分页、过滤和必要的租户范围。 |
| `XxxQueryExe` | `application/<业务域>/executor/query/` | 执行对应 Query，如 `UserDetailQuery` 对应 `UserDetailQueryExe`；不写入业务状态或发布业务事件。 |
| 接收侧 `XxxEvent` | `application/<业务域>/pojo/event/` | 保存已收到的业务事实，协议 DTO 与应用事件按边界转换。 |
| `XxxEventExe` | `application/<业务域>/executor/event/` | 处理对应的接收侧 Event，如 `UserImportedEvent` 对应 `UserImportedEventExe`。 |
| `XxxEventHandler` | `adapter/<业务域>/event/` | 显式配置事件时由 code generator 生成的传输无关入口，委托对应 EventExe；具体消费者需要自行接线。 |
| `XxxManage` / `XxxManageImpl` | `application/<业务域>/manage/` / `manage/impl/` | 保留稳定的命令和查询入口并委托 Exe。在此选定输入校验时，Exe 信任已校验的契约。 |

具体执行器由 Spring 显式命名并注入，直接组合已有 Domain 端口和组件；不增加统一的反射注册表、消息总线或只转发回 Manage 的执行器。多个用例确实共享的复杂规则可以放入现有 Application service，例如 Agent 的 `KnowledgeRetrievalService`。已有直接构造 Manage 实现的调用仍可使用原构造参数；正常 Spring 注入使用对应 Exe。

Light 系列是单 Maven 模块，路径为该模块的包；Service/Web 和 Agent 使用各自的 Application 模块。原来以标量参数表达的 Agent 读写入口在内部转换成对应 Query/Command，再交给 Exe，原 Manage 方法签名保持不变。Agent 现有的 `RetrieveKnowledgeCommand` 名称保留以兼容调用方，但其执行器仍是只读检索。

## 事件方向和事务

- **接收。** Adapter 反序列化并转换消息。Light 的两条链路为 `UserImportedConsumer → UserImportedEventExe → CreateUserCmdExe` 和 `CourseImportedConsumer → CourseImportedEventExe → CreateCourseCmdExe`。EventExe 将应用事件转换为 Command，直接调用对应 CmdExe。Light 创建入口的 HTTP body 由 MVC `@Valid` 校验，RPC 与 MQ 载荷各在其适配入口校验一次；CmdExe 信任已校验输入，领域仍负责状态不变量。消费的幂等键、重试和死信遵循消息契约。
- **发布。** Light、Service、Web 的 Command 完成业务写入后，在原事务内通过 Domain 事件端口同步调用 Infrastructure 的 Outbox。事件体和路由沿用既有业务契约，保存业务租户、trace 与 schema 版本。组件处理出站 RabbitMQ 投递。EventExe 负责接收侧业务处理。
- **事务。** 写事务只在 CmdExe 或明确指定的单一用例入口开启，Manage 和 DomainService 实现不叠加事务。Light 的 `CreateUserCmdExe` 与 `CreateCourseCmdExe` 先查外部用户或课程，再通过 `TransactionOperations` 执行幂等占位和持久化。文件、模型与其他慢速网络调用也放在数据库事务外。Agent 的 `KnowledgeIngestQueueService` 通过 `KnowledgeIngestPublisher` 在当前线程请求 Infrastructure 写入 Outbox，文档行与 Outbox 行需要兼容的数据源和事务管理器。
- **投递保证。** 业务行与 Outbox 意图在同一物理主库组内共同提交或回滚。组件投递以 Broker 确认为依据，重投仍可能发生，下游按既有规则幂等消费。RabbitMQ 发送失败由组件记录和重试，已提交的业务数据不会因此回滚。真实 PostgreSQL/RabbitMQ 端到端验收仍需独立环境。见[编码规范](coding-standard.md#当前实现与验收边界)。
- **事件分类：** Agent 的研究/问答 SSE 是流输出，不因类名包含 Event 就作为消息消费；出站 Event、传输 envelope 和消费者收到的业务事件也不能混为一谈。Agent 现有 `rag-ingest` 是由 Infrastructure `KnowledgeIngestDeliveryHandler` 处理的摄取工作项，不作为接收侧业务 Event 建立空的 EventExe；若后续将其作为独立应用 Command 建模，应补充相应 CmdExe 并保留现有重试、租户与审计语义。

Light 先查外部数据再进入幂等占位。重放会再次查询外部系统，外部对象不存在或查询超时时可能先返回外部调用错误。外部查询成功后，写事务中的幂等占位仍会拒绝重复写入。

## 兼容与验证

保持 HTTP、GraphQL、RPC、MQ 的现有契约、Bean 名、租户及审计上下文。执行器拆分需要覆盖原用例行为、异常、幂等、事务回滚和事件边界；生成验证还应检查每个应用 Command/Query/接收侧 Event 对应的 Exe 是否存在并实际接入。源工程测试与 H2 不等于真实 PostgreSQL、MQ、Outbox 投递或集群运行验收。

独立的 Components code generator 支持 native Light、Web 和 Service 的 CQERS Command/Query 执行器；领域端口方法名须由业务显式提供，生成的持久化实现仍需要业务规则审阅。生成 Light/Web HTTP 入口时，每表路径、操作 scope／权限／资源及字段资源均须显式配置，Controller 使用 Permission-as-Code 契约，并生成或复用接入 `PermissionJsonMapperFactory` 的 MVC JSON 配置；需要目标工程的权限清单、目录激活及可信身份上下文。登记资源不授予角色。结果包含乐观锁版本，部分更新保留未提交字段。

显式事件定义可以映射已有 CRUD Command，也可以委托已有的 Application 业务处理端口。独立事件可以不依赖 DDL。生成 Event、EventExe 和传输无关的 Adapter Handler，CRUD 映射额外生成转换器。事件消费仍需接入已有的事务幂等 Bean 和具体传输。幂等 Bean 同步执行操作，按可信租户、消费方、事件类型、事件 ID 与内容指纹处理重复，并与业务写入使用兼容的事务。该生成器支持 Light、Web、Service。

旧版平铺路径、业务端口方法变更或被移除的已生成事件会触发冲突：审阅调用方并自行保留或迁移源码后，可使用 `check` 输出的 `retirementReview` 和 `retire-legacy` 解除相应归属记录并重新规划；命令会备份状态，不移动或删除源码。不能删除状态或重置哈希来绕过保护。具体配置和兼容步骤以 Components 生成器 README 为准。
