# TransactionalOutbox 迁移与封版验证记录

日期：2026-12-01。覆盖 Light、Service、Web 出站业务事件迁移，以及 React Admin 回归、文档/技能同步和 Archetype 生成验收。用户随后授权修复 Agent 校验、分批提交并推送到 COLA 的内网 GitLab 和 GitHub。发布范围仅为本仓库；未启动外部 PostgreSQL、RabbitMQ、Docker 或浏览器。

## 结论

三套 Java 母模板已将启用 RabbitMQ 时的出站业务事件改为业务事务内同步 `TransactionalOutbox.enqueue(...)`。修复前完整 reactor 被 Agent 的原始 POM 属性断言阻塞。用户随后授权修复，该验证器现在检查版本继承关系，并通过实际字节码和运行包验证 Java 25、Spring AI 2.0.2；原失败日志保留用于追溯。修复后的完整 reactor（含五个 Archetype）已 `BUILD SUCCESS`，生成工程的版本继承和实际运行库校验均通过。

前端生产构建通过的是本地 `LOCAL_UNCOMMITTED` 权限工具链模式；固定发布制品模式未验收。真实 PostgreSQL/RabbitMQ 端到端、升级与故障恢复仍需运行环境验收。

本报告接续 [第一轮规范和源码修复记录](core-templates-validation-2026-12-01.md)。该记录中的“Outbox 暂缓”是当时状态；本轮已完成迁移。实现约定见 [公共设计](outbox-migration-brief-2026-12-01.md)。

## 最终实现

| 范围 | 本轮结果 |
| --- | --- |
| 公共版本 | 根 `pom.xml` 仅增加 `stellar-enclosure.outbox.version=0.0.2-SNAPSHOT`；三套模板各自的 `dependencyManagement` 引用它。没有全局覆盖 Agent 的依赖管理。 |
| Light | 单模块声明组件；原领域事件端口进入 `OutboxMqMessageServiceImpl` 同步入队；复用原生 RabbitMQ DeliveryHandler；提交、回滚、入队失败和投递结果有进程内测试。 |
| Service | 仅 Infrastructure 声明组件；Course/Exam 事件仍通过原 `MqMessageService` 端口进入同步入队；保留 true/false 装配，统一技术表租户豁免。 |
| Web | 仅 Infrastructure 声明组件；移除应用层提交后包装及旧直发路径；保留原失败日志与指标，终态失败才增加原失败计数，暂态投递结果由组件度量。 |
| DDL/部署 | 三套各新增 `V20261201_002__prepare_transactional_outbox_schema.sql` 并登记 SHA-256。组件固定 manifest 管理原生消息表、协调表、索引及独立迁移历史；项目不复制组件 SQL。 |
| 文档/技能 | 同步规范、CQERS、架构、双语 README、部署前置条件和三套相关技能参考；清理将已退役 Open 当作现有架构的指引。 |

Domain/Application/Facade 没有引入 Outbox 框架依赖。现有 Topic/Exchange/RoutingKey、载荷序列化、消费者幂等约定保持稳定。Light/Web 保留原业务 eventId；Service 不新增外部载荷字段，由 Outbox/AMQP 信封提供稳定技术消息 ID。租户和有效 trace 在业务线程入队时捕获。

应用出站路径不再使用 `afterCommit` 直发；组件自身提交后唤醒只是持久化消息的投递优化。入队失败传播并回滚业务写入。没有新增本地扫表、重试框架或透传门面。关闭各模板的 RabbitMQ 开关后仍使用本地消息适配器，并关闭 Outbox/Broker 功能，该模式不提供持久投递。

## 源码验证

| 工程 | 命令 | 测试结果 |
| --- | --- | --- |
| Light | 工程根 `./mvnw -o … clean test` | 258 项，失败 0、错误 0、跳过 0 |
| Service | 工程根 `./mvnw -o … clean test` | 143 项，失败 0、错误 0、跳过 0 |
| Web | 工程根 `./mvnw -o … clean test` | 156 项，失败 0、错误 0、跳过 0 |
| React Admin | `npm run lint`、`npm run typecheck`、`npm test`、`npm run build` | 四项通过；5 个测试文件、18 个测试；构建条件见下文 |

Java 共 557 项。使用实际工作区 POM/源码，未再用第一轮的旧 HEAD POM 替代验证。Service 在技术表豁免修正后重新完整执行 `clean test`，结果仍为 143/0/0/0。其现有 profile 绑定测试同时断言 Outbox 四表豁免和其他 profile 不豁免。

Maven 公共参数与工作目录如下；这些路径是本机验证缓存，不是项目必须采用的配置：

```bash
# 分别在 source-projects/stellar-enclosure-source-{light,service,web} 执行
./mvnw -o \
  -s /private/tmp/stellar-dependency-inventory.7nmMBL/cached-settings.xml \
  -Dmaven.repo.local=/private/tmp/cola-outbox-seal.hHu6oz/repository \
  clean test
```

隔离 Maven 仓库复用本机已存在制品，安装当前 Parent/Components/COLA 父级元数据，并用 `publish-resolved-facade` 发布当前 Service/Web Facade 供生成项目消费。未修改全局 Maven 缓存。本次使用 Outbox JAR 的 SHA-256 为 `6c02259238a4e8a17deed1c514a3b0bb5e72450f8a440cce7c5758ab66dbfbc3`；这是本机制品证据，不代表公开仓库已经发布该快照。

原子性测试使用真实 `DefaultTransactionalOutbox`、同一 DataSource/事务管理器及测试用 H2 JDBC store，覆盖提交保存、回滚撤销、入队失败回滚业务行和无事务拒绝。原生 RabbitMQ 投递处理器以进程内 publisher/AMQP 替身验证 ACK、失败结果及异常传播；这些测试不证明生产 MP 分片或 Broker 故障恢复。

## Archetype 与边界门禁

| 门禁 | 结果 |
| --- | --- |
| `python3 scripts/checks/check-archetype-family-boundaries.py` | 通过 |
| `python3 scripts/checks/check-native-archetype-boundaries.py` | 通过 |
| `bash scripts/regression/test-generate-archetypes.sh` | unit 安全回归通过，包括边界 fixture、确定性、原子替换失败和锁清理 |
| `bash .agents/skills/scripts/validate-skills.sh` | 四套资源校验、122 项测试、链接分发和共享参考一致性通过 |
| `bash scripts/generate_archetypes.sh generate` | 通过；五个产品由脚本原子发布 |
| `bash scripts/generate_archetypes.sh check` | 通过；重建结果与当前工作区一致，退出 0 |
| 根 reactor `-Pgenerated-archetypes -Darchetype.test.skip=true -DskipTests package` | 通过；五个 Archetype 均成功打包，未把跳过 IT 的打包冒充 verify |
| 根 reactor `-fae -Pgenerated-archetypes verify` | 五个 Archetype 的打包和集成校验均通过，完整命令退出 0；原失败日志保留 |

最终生成校验结果：

| Archetype | 用例 | Java 测试数 / 失败 / 错误 / 跳过 | `verify.groovy` |
| --- | --- | --- | --- |
| Light | basic | 258 / 0 / 0 / 0 | 通过 |
| Service | basic | 143 / 0 / 0 / 1 | 通过 |
| Service | no-peer | 131 / 0 / 0 / 1 | 通过 |
| Web | basic | 156 / 0 / 0 / 1 | 通过 |
| Web | no-peer | 144 / 0 / 0 / 1 | 通过 |
| React Admin | basic | Maven 生成结构校验；前端 18 项另行执行 | 通过 |
| Agent | basic | 191 / 0 / 0 / 1；生成工程构建成功 | 通过；父版本继承、Java 25 字节码及 Spring AI 2.0.2 实际运行库均符合 |

生成的多模块工程中，`ArchetypeContractConvergenceTest.definitionResourcesFollowTheMovedTree` 因目标项目不包含母仓 definitions 而跳过；对应源码工程没有跳过。表中的测试数包含跳过项，不把它们计为已执行通过。

生成验证器同时检查迁移清单、配置及运行包实际依赖。实际 `BOOT-INF/lib` 确认 Light/Service/Web 为 Outbox `0.0.2-SNAPSHOT`，Agent 仍为 `0.0.1`。

```bash
export MAVEN_ARGS='-o -s /private/tmp/stellar-dependency-inventory.7nmMBL/cached-settings.xml -Dmaven.repo.local=/private/tmp/cola-outbox-seal.hHu6oz/repository'
bash scripts/generate_archetypes.sh generate
bash scripts/generate_archetypes.sh check
./mvnw -fae -Pgenerated-archetypes verify
```

一次中间 `check` 因交叉审查修正了源文件而按设计拒绝混合快照；修正完成后重新生成和检查，以上仅记录最后稳定工作区的结果。`.generated/` 均由生成脚本重建，未手改。

## 前端构建范围

使用 Node.js `24.22.3`、npm `11.20.0`，在 `/private/tmp/stellar-react-admin-validation/app` 执行四项命令。其源码与当前 React 母模板一致。本轮未修改 React 源码。

两个 SDK 包与仓库锁 SHA-512 相符；临时 npm 锁仅将这两个包的 `resolved` 指向本地缓存，仓库锁保持原样。权限 SDK 使用固定提交 `27b69d96`。本机 contract JAR 的五个契约资源摘要符合锁，但整包 SHA-256 不同，因此仅在临时副本使用 `pac-local.lock.json` 的 `LOCAL_UNCOMMITTED` 模式。仓库原固定制品锁未放宽，固定制品构建、真实 OAuth 与 Wujie 宿主联调尚未验收。构建所需变量沿用 [第一轮构建条件](core-templates-validation-2026-12-01.md#前端构建条件)。

## 数据库与运行边界

- 首次启用多库组 Outbox 使用 `<env>,readwrite,outbox`。三个业务主库分别预建空 `egon_outbox` schema，配置三个对应副本和迁移权限；生产示例已同步该组合，普通无 Broker 开发示例显式关闭 RabbitMQ。
- Outbox 三张表使用 `TECHNICAL_GROUP`，覆盖 `master_data`、`shard_0`、`shard_1`；技术 `ddl_history` 使用 `SINGLE/master_data/egon_outbox`。三套 profile 均豁免四张技术表的业务租户拦截。
- 六个 DDL 目标分别使用项目 manifest 与组件固定 manifest。Common runner 按别名/schema 排序，先运行各主库 `egon_outbox` 的组件迁移，再运行 `public` 项目迁移。`EGON_MP_AUTO_MIGRATE` 默认关闭；首次批准的升级开启后，项目 V002 在组件消息表存在时承接新路由指纹。缺表时以 `OUTBOX_COMPONENT_SCHEMA_REQUIRED` 中止并回滚该版本。
- 旧路由排除仅覆盖四张技术表，不允许任意路由变化。已迁移环境临时关闭 RabbitMQ 仍保留 `readwrite,outbox`；从纯三主库 SHARDING 或其他不同业务路由迁移数据需要独立方案和验收。
- 原子性限定在同一物理写入组的本地事务。投递为至少一次，仍需消费者幂等；不承诺跨主库事务或恰好一次。
- 真实 PG 升级、租户/分片落点、协调锁、复制等待，以及 Broker confirm、重启恢复、重试和死信未做端到端验收。消费入口的可信租户上下文接线仍是前一轮已记录的部署边界。

## 文件边界与提交准备

Outbox 轮次起点的 364 项保护基线包括 34 份 SQL、294 份 Agent 文件和 36 份 React 源模板路径（含忽略的 `tsconfig.tsbuildinfo`）。后续仅将获准修改的 Agent definitions 验证器列为例外，其余 363 项继续按 SHA-256 复验。三套项目 manifest 的每条 SHA-256 均匹配对应 SQL，V002 负责 schema 准备、组件消息表就绪校验并承接路由指纹，原生表 DDL 由组件固定 manifest 执行，未复制或改写。没有恢复 `*-open` 目录，没有新增生成垃圾文件；标准 `target/`、前端缓存和 `.generated/` 是忽略的构建产物。

共享工作区原本包含用户确认的 POM/依赖治理、Open 清理和第一轮规范修复。当前完整 Git diff 包含这些改动，不能都归为本轮 Outbox。Agent POM 的既有继承治理变更予以保留，后续只新增获准的 Agent definitions 验证器修复；React definition 的三项既有修改也保留；它们仅核对起点 Git 状态，不纳入上述 364 项字节基线。提交前已检查 `git status`、`git diff --stat` 与 `git diff --check`。发布起点为 `0dd2f6f`。

按六批明确路径提交；每批提交前对实际暂存树执行两个边界检查：

1. **构建继承与 Open 退役**：根/聚合 POM、Agent 继承治理与验证器修复、Open 删除和生成回归检查。
2. **Light**：领域、校验和事务修复，V001/V002、Outbox 实现与配置、对应 tests/definitions。
3. **Service**：校验、乐观锁和事务修复，V001/V002、Outbox 实现与配置、对应 tests/definitions。
4. **Web**：实体、持久化和事务修复，V001/V002、Outbox 实现与配置、对应 tests/definitions。
5. **React Admin**：静态门禁、权限状态和缓存生命周期、测试、CI 与 definitions。
6. **文档与技能**：规范、架构、技能同步、Outbox 框架边界检查和验证记录。

共享边界脚本按批次推进：第一批清理 Open 结构，随后每套 Java 提交同步加入对应 V001/V002 清单。以实际暂存树验证每批边界，再核对提交路径。Agent 修复由用户本轮明确授权；其他仓库不提交、不推送。Git 发布不代表 Outbox Maven 快照或其他依赖制品已发布。

## 本机验证证据

| 证据 | 日志 |
| --- | --- |
| 三套源码 | `/private/tmp/cola-outbox-light-final.log`、`/private/tmp/cola-outbox-service-sealed-source.log`、`/private/tmp/cola-outbox-web-final.log` |
| 前端 | `/private/tmp/cola-outbox-react-tests.log`、`/private/tmp/cola-outbox-react-build.log` |
| 生成器安全回归 | `/private/tmp/cola-publish-generator-unit.log` |
| 最终生成/确定性 | `/private/tmp/cola-publish-generate.log`、`/private/tmp/cola-publish-determinism.log` |
| 最终根构建/生成验证 | `/private/tmp/cola-outbox-sealed-reactor-package.log`、`/private/tmp/cola-publish-reactor-verify.log` |
| Agent 原断言独立复现（修复前） | `/private/tmp/cola-outbox-agent-verifier-baseline.log`、`/private/tmp/cola-outbox-sealed-reactor-verify.log` |
| Agent 修复后直接校验 | `/private/tmp/cola-agent-inheritance-verify.log` |

临时日志只作为本次本机证据，不是发布制品；后续应在可复现依赖环境执行同样门禁。

## 分批提交记录

发布范围仅为 `Stellar-Enclosure-COLA` 的 `main`，目标为已配置的 `pve-gitlab` 与 `origin`。发布前两个远程的起点均为 `0dd2f6f`。以下五个实现提交已逐批完成，最后的文档提交包含本报告；每批实际暂存树均通过两个边界脚本，推送结果另以远程 SHA 回读确认。

| 批次 | 提交 | 内容 |
| --- | --- | --- |
| 1 | `40d9ef8` | build(archetypes): retire Open families and verify inherited Agent versions |
| 2 | `8c753fa` | fix(light): align domain contracts and persist outbound events with Outbox |
| 3 | `56c4f8f` | fix(service): enforce validation and optimistic locking with atomic Outbox events |
| 4 | `c2a6e2c` | fix(web): align persistence and transactional event delivery |
| 5 | `3590a4e` | fix(react-admin): enforce static checks and isolate authorization state |
| 6 | 本报告所在提交 | 文档、技能、出站边界检查与最终验证记录 |
