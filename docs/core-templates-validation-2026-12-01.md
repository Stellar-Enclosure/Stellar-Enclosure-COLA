# 四套核心母模板验证记录

日期：2026-12-01。覆盖 Light、Service、Web、React Admin 的本次规范和源码修复。所有结果均为本地源码、单元测试、进程内装配或构建验证；未启动外部数据库、RabbitMQ、Docker 容器或浏览器。

本页保留第一轮验证证据。后续已完成 TransactionalOutbox 迁移，使用当前工作区 POM 重新验证三套源码，并执行 Archetype 生成和集成校验；最新结果及未通过门禁见 [Outbox 迁移与封版验证记录](outbox-seal-validation-2026-12-01.md)。

## 最终结果

| 架构 | 最终命令 | 结果 |
| --- | --- | --- |
| Light | 隔离源工程 `./mvnw -o … clean test` | 255 项通过，失败/错误/跳过均为 0 |
| Service | 隔离 reactor `./mvnw -o … -pl :stellar-enclosure-source-service-starter -am test` | 139 项通过，失败/错误/跳过均为 0 |
| Web | 隔离 reactor `./mvnw -o … -pl :stellar-enclosure-source-web-starter -am clean test` | 151 项通过，失败/错误/跳过均为 0 |
| React Admin | `npm run lint`、`npm run typecheck`、`npm test`、`npm run build` | 四项通过；5 个测试文件、18 项测试；构建使用下述本地权限工具链模式 |

Java 合计 545 项。三套 Java 的生产源码、测试、资源和 `lombok.config` 与最终测试副本逐文件 SHA-256 一致；Service 修改后的 Domain POM 也保留在测试副本。前端 `src/` 与测试副本一致。

最终 Java 日志分别为 `/private/tmp/cola-final-light.log`、`/private/tmp/cola-final-service.log`、`/private/tmp/cola-final-web.log`。Coordinator 的前端构建日志为 `/private/tmp/cola-coordinator-react-build.log`。这些是本机临时验证证据，并非发布制品。

## Java 构建条件和实际命令

共享工作区同期存在用户确认的另一项 POM/依赖治理和 Open 产品清理。直接执行源工程 Maven 测试时，旧的本机 parent/Facade 缓存曾导致 Maven 建模失败。未改源码也复现了旧 Yuheng WebMVC JAR 与 Spring Security 7 的 `AuthorizationManager.authorize` ABI 不匹配。为区分本次源码回归与这些问题，验证采用以下条件：

- 临时目录使用任务开始时的 HEAD 构建元数据，叠加本次最终源码。源工程指向临时 root POM 的 `relativePath` 仅在临时副本调整，保留工作区并行任务的 POM。
- Service/Web 的临时 reactor 同时包含对端 Facade，避免从旧缓存解析未展开的父版本表达式。
- 依赖缓存覆盖目录仅选用本机已有的同坐标 Yuheng `0.0.1` 兼容 JAR。该 JAR 的 SHA-256 为 `d0ae1370269668c88349e6e020df22a4b0412f4eb702bc6788dc7c511d7deaa8`。未修改全局缓存或为此改写业务 POM。

实际最终命令：

```bash
# Light，在临时源工程目录执行
cd /private/tmp/cola-light-validation.w5NKaE/source-projects/stellar-enclosure-source-light
./mvnw -o \
  -Dmaven.repo.local=/private/tmp/cola-light-validation.w5NKaE/repository \
  -Dstellar-enclosure.version=0.0.1 clean test

# Service
/private/tmp/cola-service-verify-jottyr0z/mvnw -o \
  -f /private/tmp/cola-service-verify-jottyr0z/service-verify-pom.xml \
  -Dmaven.repo.local=/private/tmp/cola-service-local-m2.tthWGj \
  -Dstellar-enclosure.version=0.0.1 \
  -pl :stellar-enclosure-source-service-starter -am test

# Web
/private/tmp/stellar-cola-web-verification.eU5vAf/mvnw -o \
  -f /private/tmp/stellar-cola-web-verification.eU5vAf/web-verify-pom.xml \
  -Dmaven.repo.local=/private/tmp/cola-light-validation.w5NKaE/repository \
  -Dstellar-enclosure.version=0.0.1 \
  -pl :stellar-enclosure-source-web-starter -am clean test
```

这些结果验证本次源码，不能代替并行 POM 治理任务对其最终依赖树的验收。

## 前端构建条件

使用 Node.js `24.22.3`、npm `11.20.0`，在 `/private/tmp/stellar-react-admin-validation/app` 执行四项命令。两个 SDK `0.1.0` 包来自本机缓存，SHA-512 与仓库锁完全一致；临时副本的 lock 只将这两个包的 `resolved` 改成本地文件位置，仓库原有依赖版本、下载地址和完整性摘要未变。

生产构建的权限 SDK 使用原固定提交 `27b69d96`。本机契约 JAR 的五个契约资源摘要均符合仓库锁，但整包摘要 `57b2e69d04e4f73680e0cb39f1cbb5626a49eac651ef982209aedb58f1e9eb65` 与固定发布摘要不同。因此仅在临时副本使用 `LOCAL_UNCOMMITTED` 工具链锁，未放宽仓库锁。

构建所用额外输入：

```bash
export PATH=/Users/mario/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/bin:$PATH
export PAC_SDK_DIR=/private/tmp/stellar-react-admin-validation/sdk-pac
export PAC_TOOLCHAIN_LOCK=/private/tmp/stellar-react-admin-validation/app/pac-local.lock.json
export PAC_CONTRACT_ARTIFACT=/Users/mario/.m2/repository/top/egon/stellar-enclosure-tianquan-jianshen-contract/0.0.1/stellar-enclosure-tianquan-jianshen-contract-0.0.1.jar
export GIT_DIR=/Users/mario/SelfProject/Stellar-Enclosure/Stellar-Enclosure-COLA/.git
export GIT_WORK_TREE=/private/tmp/stellar-react-admin-validation/app
export GIT_OPTIONAL_LOCKS=0
cd /private/tmp/stellar-react-admin-validation/app
npm run build
```

固定制品模式尚未验收。Vite 的约 874 kB 主包体积提示仍在，本次未做无关的打包拆分。

## 审查和范围核对

- 已修正独立审查发现的重复输入校验、Web 消息的修剪顺序兼容、重复邮箱规范化、发布失败吞异常，以及 Service 成绩内容冲突和永久无效消息重投问题。
- Light/Service/Web 共 21 个 PO 的 `@SuperBuilder`、父类相等性已对齐；ManageImpl/DomainServiceImpl 无残留事务注解。Domain 枚举无 MP/Jackson 依赖，测试包声明与路径一致。
- 三套模板分别新增 `V20261201_001`，manifest SHA-256 已核验。任务开始时的 62 份旧 SQL 全部字节不变，未修改历史记录。
- `check-native-archetype-boundaries.py light service web`、三套持久化/CQERS 边界检查、archetype XML 和文档链接检查、`git diff --check` 通过。生成验证器已同步 Builder、Lombok、迁移版本和前端检查文件，不运行会写入仓库 `.generated/` 的生成流程。
- 用户另行授权 `scripts/checks/check-archetype-family-boundaries.py` 的 7 行迁移清单例外。该文件及其他共享文件的额外并发修改予以保留。
- 已查看完整 `git status` 和 `git diff --stat`。工作区还包含另一任务的 Open 删除、POM 及文档联动，不能把全工作区差异都归为本任务。根 `.generated/` 的 2,875 个基线文件在中途哈希核验时未变，最终复核时该目录已被本组之外的并发操作移除；本组未手改或重建它。最终 Maven clean 日志只删除临时副本的 target。

## 暂缓和未验收项

- 本轮记录时，Light、Service、Web 全面迁移到 `TransactionalOutbox` 尚未实施，存在数据库提交后、消息送达前的丢失窗口。后续迁移已完成，最新实现与真实环境验收边界见 [封版记录](outbox-seal-validation-2026-12-01.md)。
- 真实 PostgreSQL 升级、历史数据冲突、分片及并发唯一性、RabbitMQ 投递和死信未做运行验收。Service/Web 消费入口的生产环境可信租户上下文仍需接线；本次未从消息体推定可信租户，也未增加默认租户。
- Light 创建用户/课程先查外部系统再占幂等位。重复请求在外部对象不存在或查询失败时，可能先返回外部错误；外部查询成功后仍由事务内幂等占位防止重复写入。
- 前端固定制品构建、真实 OAuth 跳转、Wujie 宿主联调未验收。组件测试证明了本次状态、竞态和缓存生命周期行为。
