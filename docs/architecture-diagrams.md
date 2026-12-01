# Stellar-Enclosure 脚手架架构图

更新：2026-12-01。准确的各产品直接 Maven 依赖见[架构总览](architecture-overview.md)；新增与修改代码遵循[编码规范](coding-standard.md)。下面箭头分别说明依赖或运行调用，不能混用。

## 业务层依赖（箭头为依赖方指向被依赖方）

```mermaid
flowchart TD
    Starter[starter / Light start] --> Adapter
    Starter --> Infrastructure
    Adapter --> Application
    Application --> Domain
    Infrastructure --> Domain
    Domain --> Common
    Adapter --> OwnFacade[本项目 Facade]
    Infrastructure --> PeerFacade[已发布对端 Facade]
```

这是 Service/Web 的业务边界示意，不是全部直接 POM 边。Light 是单模块，facade 为当前源码中的包责任；Agent 不创建 facade。各模板的外部依赖以自己的 POM 为准。Domain 不依赖 Infrastructure 的 PO/Mapper，也不继承技术 CRUD 服务。

## 持久化运行调用（箭头为调用方向）

```mermaid
sequenceDiagram
    participant A as Adapter
    participant U as Application Manage
    participant X as CommandExe / QueryExe
    participant I as Infrastructure端口实现
    participant R as EgonColaRepository具体实现
    participant M as EgonColaMapper / XML
    A->>U: 校验后的 Command / Query
    U->>X: 委托对应执行器
    X->>I: 通过 Domain 业务端口调用
    I->>R: 转换后的持久化调用
    R->>M: 受保护写入 / 显式查询SQL
```

PO、DAO、converter、repo 位于 Infrastructure 的对应业务域内并平级。业务端口由 Domain 持有。Light/Service/Web 的写事务收敛到 CmdExe 的单一用例边界；Light 中需要外部查询的创建用例先完成 HTTP/RPC 查询，再使用 TransactionOperations 执行写入。Manage 和 DomainService 实现不叠加事务，不能从示意图推导新增转发类。

## CQERS 事务事件

```mermaid
sequenceDiagram
    participant U as CmdExe
    participant DB as 业务数据库
    participant P as Infrastructure发布端口实现
    participant O as Egon事务Outbox
    participant W as 投递器
    participant Q as MQ或组件支持的传输
    participant C as 消费者
    participant E as EventExe
    U->>DB: 开始事务并写业务状态
    U->>P: 通过 Domain 端口请求发布
    P->>O: enqueue(OutboxMessage)
    O->>DB: 同事务持久化投递意图
    alt 写入和入队成功
        U->>DB: 一起提交业务行和 Outbox 行
        W->>DB: 领取已提交的记录
        W->>Q: RabbitMQ 投递并等待确认
        W->>DB: 标记成功、重试或终态
        Q->>C: 已投递的 Event
        C->>E: 校验后的业务事件
        E->>E: 幂等业务处理
    else 入队或命令事务失败
        U->>DB: 一起回滚
    end
```

此图对应 Light、Service、Web 启用 RabbitMQ 的出站路径。回滚不会留下可投递的 Outbox 行。数据库提交到 Broker 确认之间，组件保留持久投递状态。重复投递仍由消费端幂等处理，Query 无业务写入或事件副作用。

## 数据库生命周期

```mermaid
flowchart LR
    B[Light / Service / Web 启动装配] --> S[EgonColaShardingDataSourceBootstrapper]
    S --> R[Common managed DDL runner]
    D[项目 manifest 和组件固定 manifest] --> R
    L[DBA 在三个主库准备空 egon_outbox] --> R
    R --> P[物理 PRIMARY]
    P --> E[项目 manifest 升级 public 业务表]
    P --> C[组件 manifest 管理 Outbox 表和历史]
    P --> V[受管库校验]
    P --> F[非空未受管库 REBUILD_REQUIRED]
```

运行迁移入口是 `db/egon-mp` 中 manifest 登记的项目 SQL，以及 Outbox 组件自己的固定 manifest。Agent 源码中残留的 Flyway 配置仍待单独迁移。真实数据库与消息验收需要对应环境。
