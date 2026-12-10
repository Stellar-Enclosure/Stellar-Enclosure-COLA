# 用户强制 Java 规则与 Spec 执行细则

Read `references/egon-java-cqe-contract.md` for the effective 2026-12-01 modeling, enum, MP, validation, uniqueness, CQE and architecture contract.

本参考是每份 Java Spec 的强制规范。下方源区块逐字保留用户指令，禁止翻译、重新编号、纠错、缩写、概括或改写成建议。

## 逐字规范源

以 `references/egon-java-cqe-contract.md` 为生效规则。下列历史编号与原文用于追溯，设计及审计继续使用编号。第 2、3、4、6、9 条与生效规则冲突时按生效规则执行。

```text
1 类名规范，必须以 java的pojo规范命名。以dao po bo vo dto query command event等结尾
2 每层之间必须被 springboot-validation 校验，复用对象使用分组校验；基于原生和自定义约束注解、@Valid、@Validated 及 ConstraintValidator 扩展实现。ValidationUtils 只承担通用手工校验，不承载全部业务校验；电话号码复用 libphonenumber。
3 Java POJO 默认使用 class，注解为 @Data @NoArgsConstructor @AllArgsConstructor @Accessors(chain = true)，按构造目标选择 @Builder 或 @SuperBuilder；父类状态参与相等性时使用 @EqualsAndHashCode(callSuper = true)。只有不可变 value object 可以使用 record，并豁免 class 的 Lombok 规范；普通实体不能因简单而使用 record。使用 MapStruct、MapStructPlus 和 stellar-enclosure-component-common-core 的 BaseConverter（双向）或 BaseForwardConverter（不可逆投影）进行转换。
4业务类必须使用@Slf4j注解注入log对象。如果业务类被spring管理，必须指定名称，如果是单例的情况下，参考@Service("userService")。如果需要依赖注入，必须@RequiredArgsConstructor进行修饰，不要代码中写。且属性必须被@qualify修饰。
5 工具类只允许使用jdk原生、Apache Commons(commons-lang3、commons-collections4、commons-io、commons-text、commons-codec、commons-beanutils)、Guava。针对Tika按需引入。
6 JSON 使用 Spring Boot Jackson；持久化枚举值使用 @EnumValue，向前端输出的枚举值使用 @JsonValue，禁止 ordinal 作为业务编码。
7 springboot 多环境配置文件，必须保持配置一致，但值不一定一致。
9 复杂业务必须引入设计模式，不允许硬编码
10 日期相关的必须使用java.time下的实体类，不允许使用java.util下的
11 只允许现有三层结构或当前 stellar-enclosure-archetypes 的 DDD 结构，三层结构保持现状。必须尽量复用 stellar-enclosure-components；持久化模块必须使用 Stellar-Enclosure COLA MP Starter，DDL 统一由 egon-mp-sdj-ext-starter 分布式管理。业务唯一键必须组合业务列与 deletedAt（数据库 deleted_at），并验证 NULL、租户及重复软删除语义。采用 CQE（Command Query Event）；Event 必须经 stellar-enclosure-component-transactional-outbox-starter 或 MQ 中间件投递。
```

原文拼写保持不动。执行时，`@qualify` 对应 Spring `@Qualifier`，`convertor` 对应 Egon 已有 `BaseConverter<S,T>` / `BaseForwardConverter<S,T>` 契约，`SpringBoot-JackSon` 对应 Spring Boot 管理的 Jackson 体系。这些是准确落地原文，不是放宽规则。

## 绝对解释规则

原文中的“必须”“只允许”“不允许”都是阻断要求。禁止替换成“优先”“建议”“视情况”“语义兼容时”或宽泛的“遵循仓库风格”。仓库证据只能决定强制规则内部的准确实现，不能取消强制规则。

由于编译冲突、框架限制、缺少已批准依赖、不可变公开契约或范围边界而无法满足时，Spec 必须：

1. 把对应 `MC-*` 标为 `BLOCKED`；
2. 引用准确路径、符号、依赖或生成代码证据；
3. 写出最小合规替代方案和影响；
4. 请求用户明确批准例外或设计决策；
5. 问题关闭前禁止 PASS。

## 规则 1——Java 类型强制语义命名

完整清单本 Spec 新增、重命名或实质修改的所有 Java 类型。

| 类型        | 强制后缀示例                                                                                                      | 准确含义                               |
|-----------|-------------------------------------------------------------------------------------------------------------|------------------------------------|
| 持久化载体     | `*PO`                                                                                                       | 表/持久化字段映射                          |
| 业务载体      | `*BO`                                                                                                       | Service 内业务计算状态                    |
| 展示载体      | `*VO`                                                                                                       | 展示/输出状态                            |
| 传输载体      | `*DTO`                                                                                                      | 跨层、服务或集成传输                         |
| 查询输入      | `*Query`、`*PageQuery`                                                                                       | 存在独立读取对象时的读取条件                     |
| 修改输入      | `*Command`                                                                                                  | 存在独立写入对象时的状态修改意图                   |
| 已发生事实     | `*Event`                                                                                                    | 已发生事件                              |
| 协议/输出结果   | `*Result`、`*PageResult`                                                                                     | HTTP/RPC/服务输出；分页输出使用 `*PageResult` |
| 持久化身份对象   | `*Entity`                                                                                                   | 只有既有 ORM 身份/生命周期明确时使用              |
| Mapper 访问 | `*DAO`、`*Mapper`                                                                                            | 数据库 SQL 访问，不是载体                    |
| 防腐访问      | `*Repository`                                                                                               | Service 面对的持久化/防腐层；替代原 Gateway 位置  |
| 行为类型      | `*Controller`、`*Service`、`*Converter`、`*Validator`、`*Component`、`*Factory`、`*Strategy`、`*Exception`、`*Enum` | 准确行为职责                             |

入参没有额外后缀要求：不要增加 `*Request`。出参使用 `*Result`，不使用 `*Response`。持久化和出站隔离使用 `*Repository`，不使用
`*Gateway`。`UserData`、`UserInfo`、`UserParam`、`UserBean`
和无后缀含糊载体不合格。范围外旧命名不授权大重构，但新增或实质修改类型不能继承这种含糊。防止类爆炸仍是强制要求：没有真实边界/生命周期差异时，换一个后缀不能成为重复建类理由。

Spec 必须记录准确路径、类型、职责、后缀、来源/目标层、可变性、Converter、Validation Group 和复用/新增决策。

Archetype 与 code-gen 使用同一命名契约：纯协议入参使用 `*DTO`，读写意图使用 `*Query`/`*Command`，应用/协议输出保留 `*Result`/`*PageResult`（展示输出保留 `*VO`）。不新增项目自有 `*Request`/`*Response` 载体，不因后缀重复建类；保留框架/第三方契约、生成的协议类型（包括 Protobuf 消息）及范围外存量 API。生成 Java 路径必须匹配声明包与公开类型，编译、模板哈希和 `CLEAN` 不能替代该契约。

## 规则 2——每组输入约束只校验一次

为每个外部输入确定负责的 Controller、Facade、Consumer、Job 或共享 Application 入口。在该边界记录约束、级联、分组、规范化、错误映射和正反测试。内部调用遵循已校验的契约，缺少代理的真实入口可显式调用共享校验器一次。领域规则继续负责状态不变量，持久化层负责数据库形状。受影响的电话号码使用现有 libphonenumber 路径。

## 规则 3——对象构造与转换

- 普通 POJO/实体使用 `class`，默认 `@Data`、`@NoArgsConstructor`、`@AllArgsConstructor`、`@Accessors(chain = true)`，按构造目标选择 `@Builder` 或 `@SuperBuilder`；父类状态参与相等性时使用 `@EqualsAndHashCode(callSuper = true)`。仅不可变值对象可以用 `record`；无父类等编译边界见 `references/egon-java-cqe-contract.md`。
- 不可变值对象可用 `record`，不套用可变 class 注解；仅字段少不能证明值对象语义。


Spec 必须核对构造目标、父类 Builder 及实际生成签名；使用约定的无父类/零字段适配，不向 POJO 添加依赖注入用的 @RequiredArgsConstructor。

所有跨层转换使用 MapStruct/MapStructPlus。每个新增受影响 Converter 必须继承/实现 `stellar-enclosure-component-common-core` 的 `BaseConverter<S,T>` / `BaseForwardConverter<S,T>` 体系，写清泛型源/目标、Mapper 注解、生成实现、Bean 名、空值/默认/枚举/时间/敏感字段和测试。不可逆投影使用现有 Common BaseForwardConverter，两种共享契约都不能表达时才报告缺口；禁止用 Setter、`BeanUtils.copyProperties`、反射、JSON 往返或另造 Converter 抽象绕过。

## 规则 4——业务日志与 Spring 注入

清单所有受影响业务行为类，包括 Service、ServiceImpl、Component、Domain/Application Service、Handler、Strategy、Factory、Orchestrator、Schedule/Message Processor。

每个具体业务类必须 `@Slf4j`。每个 Spring Bean 必须在组件注解或 `@Bean` 中声明稳定显式名称。每个依赖字段必须 Final，类必须 `@RequiredArgsConstructor`，在消歧或明确绑定时使用 `@Qualifier("exactBeanName")`。禁止字段 `@Autowired`，禁止手写注入构造器。

Spec 必须核对适用 `lombok.config` 会把 `org.springframework.beans.factory.annotation.Qualifier` 复制到生成构造参数；同时设计日志事件、级别、稳定标识、失败上下文和敏感字段排除。

## 规则 5——封闭工具白名单

新增/触达代码只能使用：JDK 原生；`commons-lang3`、`commons-collections4`、`commons-io`、`commons-text`、`commons-codec`、`commons-beanutils`；Guava；有真实文档/内容识别需求时的 Apache Tika。其他工具依赖或重复 `*Utils` 阻断。允许 Commons BeanUtils 不代表允许其承担规则 3 的对象转换。

## 规则 6——外部 JSON 只用 Jackson

使用 Spring Boot 管理的 Jackson。每个受影响外部 DTO/VO/Result/Command/Query/Event 都要逐项决定字段名、Include/Ignore、Unknown
Field、枚举、日期时间、多态、敏感字段和兼容注解。“不需要注解”只有在逐字段证明 Jackson 默认行为与有效接口契约完全相同时才成立。禁止
Gson、Fastjson、混合 Mapper 和序列化对象转换。

## 规则 7——多环境配置结构一致

清单 Spring Boot Base 和全部环境配置文件。每个新增、重命名、删除 Key 都要提供 Profile Key 对齐矩阵。Value 可以不同，Key 层级和核心 Key 集合不能不同。优先带校验 `@ConfigurationProperties`，包含默认值、Metadata、秘密处理、兼容和 Profile 对齐测试/静态检查。只更新一个环境文件禁止 PASS。

## 规则 9——为实际变化选择模式

模式或接口须解决可证的业务变化、可替换边界或状态转换。采用时说明职责、选择条件、失败和测试。直接流程保持直接。

## 规则 10——只用 java.time

所有新增/实质修改日期时间字段、参数、持久化映射、JSON 字段、计算、Duration、Timeout 和 Clock 都使用 `java.time`。写清具体类型、时区、精度、Clock 来源、持久化表示、JSON 表达和转换边界。新增 `java.util.Date`、`Calendar`、`SimpleDateFormat` 不合格。

读取 `references/time-semantics.zh-CN.md`，落实 UTC/语义分类、显式业务及展示时区、历史 UTC 兼容和 `MC-TIME-001` 证据契约。新 Spec 写 §6.3，新 Plan 写 §4.9，Execute 验证有效决策及实际检查。

## 规则 11——只允许两种代码结构

分包/文件设计前必须证明项目准确属于：传统分层；或准确已选 `stellar-enclosure-archetype` 与 Verifier。Spec 必须给出当前 Tree、所选形态、证据路径、允许依赖方向、目标 Tree，以及“不引入第三种/混合/改名/自创层模块”的明确结论。不符合两者就停止找用户，不能静默规范化。后续 Plan 必须在文件排序前再次确认。

## Spec 强制证据矩阵

每份 Java Spec 必须逐行包含规则 1、2、3、4、5、6、7、9、10、11，不能合并：

| 原文规则 | 是否受影响 | 仓库证据 | 准确设计决策 | 文件/类型/接口 | 验证/测试证据 | 状态/阻断 |
| --- | --- | --- | --- | --- | --- | --- |
| Rule 1 | Yes / No | `<路径与符号>` | `<强制命名决策>` | `<准确目标>` | `<搜索/编译/审核门禁>` | PASS / N/A / BLOCKED |

`No`/`N/A` 必须有正向仓库证据证明该关注点不在受影响面。


## 构造器注入补充规则（2026-10-13）

Spring 依赖注入构造器即使只有一个，也统一显式声明 `@Autowired`。保留 final 依赖字段，采用
`@RequiredArgsConstructor(onConstructor_ = @Autowired)`；保留稳定 Bean 名。需要消歧或明确绑定时，使用 `@Qualifier` 并验证其传播到构造参数。
多个构造器时，仅标注实际用于依赖注入的构造器。字段注入仍禁止。
DTO、PO、异常、纯 Domain 值对象构造和 `@ConfigurationProperties` 构造绑定不适用本规则；给绑定构造器
添加 `@Autowired` 会改变绑定语义。验证实际生成构造器的注解和参数 Qualifier，不能只检查 Lombok 文本。
以 source-projects 和 CRUD 模板为生产来源，不手改生成 Java。本补充落实 Rule 4，保留历史用户原文。
