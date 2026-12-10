# Egon Java / CQE effective contract · Java 与 CQE 生效规范

Dependency introduction and DDL/CRUD templates must also follow `references/backend-code-generation.md`: no autonomous dependencies; an unmet capability requires a user-approved introduction plan.

Updated: 2026-12-01. Apply this reference to each Java Spec, Plan and execution audit within the requested change surface. These effective rules supersede the historical numbered source where it requires per-layer input validation, qualifiers on all injected fields, framework annotations on Domain enums, a blanket record migration, or a pattern without a functional need.

## POJO, value object and enums · 对象与枚举

Ordinary POJOs, persistence entities and mutable business carriers use `class`, regardless of field count. The common class annotations and an inheritance example are shown below; select the builder using the table, not by field count:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
```

| Construction target | Selection | Required check |
| --- | --- | --- |
| Ordinary class without inherited builder state | `@Builder` | Verify the targeted constructor/factory and its parameters |
| Existing constructor or factory method | `@Builder` on that constructor/method | Preserve initialization/invariant logic and visibility |
| Class hierarchy whose builder includes superclass fields, e.g. `EgonModel` PO | `@SuperBuilder` | All participating superclasses use compatible `@SuperBuilder`; no mixed `@Builder` chain |
| Immutable value object or carrier record | Record construction | No mutable POJO annotation requirement |

Class-level `@Builder` relies on an all-arguments construction target; with explicit constructors prefer annotating the intended constructor. With Lombok-generated no/all-args constructors, verify the generated target using the project's Lombok version. `toBuilder=true` on a SuperBuilder hierarchy requires the parent chain to support it. Do not change dependencies/import packages merely because current online docs differ from the pinned version.

Sources: [Lombok Builder](https://projectlombok.org/features/Builder), [Lombok SuperBuilder](https://projectlombok.org/features/experimental/SuperBuilder), [Lombok EqualsAndHashCode](https://projectlombok.org/features/EqualsAndHashCode).

- Use `callSuper = true` for a meaningful superclass such as `EgonModel`. A class extending only `Object` must omit it (or use `callSuper = false`); do not invent a parent solely to satisfy an annotation. `@SuperBuilder` must be compatible through the actual inheritance chain. Do not mix it with `@Builder`.
- Do not apply data-class `@RequiredArgsConstructor`; retain it for business Bean dependency injection. For a zero-field class where no/all-args constructors collide, retain only the nonduplicating constructor and record the reason. Framework or public-API conflicts beyond these mechanical exceptions need an explicit design decision.
- Domain entities, persistence entities and carriers exposing mutable collections or in-place operations use `class`. Immutable value objects and immutable carriers can use `record`. Preserve existing immutable DTO/Command/Query/Result records. Copy input collections into immutable values when needed.
- Domain enums stay framework-free. Infrastructure and protocol mappings use explicit stable business codes, preserve existing wire/storage values and define handling for unknown or null input. Reserve `@EnumValue` and `@JsonValue` for types owned by the corresponding technical boundary. Never persist `ordinal()` or use `.name()` as a wire or storage contract. Preserve existing `convertor` and `converter` package names.

领域实体、PO 和可变载体使用 `class`，已有不可变 DTO/Command/Query/Result 可保留 `record`。按实际继承链选择 Builder 和相等性策略。Domain 枚举保持零框架依赖，由持久化和协议边界显式转换兼容的业务码值。

## Component reuse and MP · 组件与持久化

Mandatory capability discovery starts in `stellar-enclosure-components`: common contracts/validation/conversion, ID, MP, cache, RPC, observability, security, thread pools and transactional outbox. Record exact module/API, fit, chosen reuse and any concrete gap. Reuse a matching Egon component before recreating its capability or wiring a parallel generic starter. Reuse does not mean importing every component or adding infrastructure to a pure contract module.

“Stellar-Enclosure-COLA-MP-starter” resolves to the current Maven artifact `top.egon:stellar-enclosure-component-common-mybatis-plus-sharding-jdbc-ext-spring-boot-starter`. Persistence implementations must consume this starter; domain/facade contracts must not gain technical CRUD inheritance just to make every POM list it. Use the repository/BOM version; do not invent an alias artifact or pin a second MP version.

- `EgonModel<T>` owns ID, tenant, audit, nullable `LocalDateTime deletedAt` and optimistic `version`.
- Infrastructure repositories extend `EgonColaRepository<M,T>`; Mapper/DAO extends `EgonColaMapper<T>`. Domain service ports expose business semantics, not PO-generic CRUD.
- Commands use guarded/versioned writes and check results. Queries use named explicit Mapper XML with tenant, active-row and routing predicates. No ActiveRecord, QueryChain or generic wrapper bypass.
- Reuse MapStruct/MapStructPlus and common `BaseConverter<S,T>` / `BaseForwardConverter<S,T>`. Cache annotations belong to concrete repository methods; ordinary CRUD does not imply cache invalidation.

项目必须尽量复用 stellar-enclosure-components 的已有能力；持久化实现必须用上述准确 MP Starter。保持模块边界，不能把 MP 依赖和 PO 泛型扩散到纯领域端口或 facade。

## Validation · 注解驱动校验

Validate each set of input constraints once at the owning Controller, Facade, Consumer, Job, or shared Application use-case entry. Internal handoffs trust that contract. Define validation through Jakarta constraints, composed/custom annotations with `@Constraint` and `ConstraintValidator`, `@Valid` cascades, Spring `@Validated`, validation groups and group conversion where needed. Reuse native constraints for generic rules; express domain-specific reusable constraints as custom annotations/extensions. Verify proxy entry, self-invocation, nested objects, group selection, error mapping and non-HTTP entry paths.

`ValidationUtils` is a generic explicit-validation helper for paths without automatic interception. It may invoke the same constraint metadata; it is not the business-rule registry, a replacement for annotations, or a requirement to call it at every proxy-validated boundary. Cross-field rules belong in class-level constraints; stateful business invariants remain in the owning domain/service and transaction. Telephone constraints may delegate to libphonenumber; do not reimplement parsing in a utility.

Repository → DAO validation checks database-shape constraints only: DDL `NOT NULL` as `@NotNull` (do not infer `@NotBlank`), length, numeric bounds and permitted values when the DDL declares them. Put Jakarta constraints on the PO or DAO input and select the existing `EgonColaModelValidationGroups` for CRUD (`Insert` means Create, then Update/Delete/Query; Persisted checks loaded rows). Use `@Valid` and `@Validated` on applicable entry methods; MP's mapper interceptor invokes the assembled Jakarta Validator directly after fill for inherited mapper calls. Do not repeat domain/stateful business validation in DAO or make `ValidationUtils` the DAO rule source. A simple CREATE CHECK may be generated; complex CHECK and later ALTER impacts are agent-owned.

同一组输入约束只在选定的系统入口校验一次。内部调用遵循上游契约。选定入口明确 Jakarta 注解、分组和错误映射，手工调用 `ValidationUtils` 仅用于缺少代理的真实入口。
Repository → DAO 只按数据库表约束校验 `NOT NULL`→`@NotNull`（不擅自推断 `@NotBlank`）、长度、数值范围和 DDL 声明的枚举取值，不承担业务状态规则。复用现有 Insert（即 Create）、Update、Delete、Query、Persisted 分组；DAO 入参优先注解驱动，MP Mapper 拦截器对继承方法在填充后直接调用 Jakarta Validator，不经过 ValidationUtils。复杂 CHECK 和后续 ALTER 由 agent 实现。

## Write transactions and injection · 写事务与构造注入

Open the write transaction in CmdExe or the single selected use-case entry. Perform external HTTP/RPC before that transaction. Use `@Qualifier` to disambiguate candidates or deliberately pin a Bean and verify Lombok propagation when used. Keep simple flows direct and introduce an interface or pattern only for a concrete behavior, boundary or variation. Catch failures where the code can restore service, map them at a boundary or add useful context before propagating them.

写事务由 CmdExe 或指定的单一用例入口开启，外部 HTTP/RPC 放在事务外。`@Qualifier` 仅在消除歧义或锁定 Bean 时使用。抽象需要具体的边界、行为或变化点。异常只在恢复、映射或补充诊断后传播时捕获。

## Soft-delete business uniqueness · 软删除业务唯一键

The user's `deleteAt` means the existing Java `deletedAt` / SQL `deleted_at`; do not add or rename a column to the misspelling. Every soft-deletable business unique key must combine the business columns (and tenant scope where applicable) with `deleted_at`. Primary identity and deliberately permanent technical deduplication keys are separate semantics and must be identified explicitly.

Because current MP uses NULL for active rows, plain `UNIQUE (tenant_id, business_code, deleted_at)` does not by itself enforce active-row uniqueness on PostgreSQL's ordinary NULL semantics. The design must specify both the composite lifecycle key and the effective active-row guard. Preserve the composite requirement; a partial index alone must not silently replace it.

For example, after verifying the deployed PostgreSQL capability, use either NULLS NOT DISTINCT composite uniqueness, or a composite unique key plus `UNIQUE (tenant_id, business_code) WHERE deleted_at IS NULL`. Do not retain an old unique constraint on the business columns alone that still prevents recreate-after-delete. Verify repeated deletes with equal timestamp precision, undelete conflicts, tenant isolation, concurrent creates, nullable business fields and shard-local versus global enforcement. If repeated historical timestamps can collide, resolve the lifecycle-key design explicitly rather than claiming the extra column prevents every error.

Use the distributed managed-DDL contract below for corrective schema work. Existing SQL/history stays immutable; legacy db/manual and B/V files are archival.

联合唯一键必须包含业务列与 deleted_at，并验证 NULL；仅加可空列无法证明有效行唯一。检查旧业务列单独唯一约束、重复删除、恢复、租户及分片语义。文档更新不等于已修正现有 DDL。

## Distributed managed DDL · 分布式受管 DDL

All project database design uses the existing MP-SDJ extension starter; Flyway is no longer a supported project option. The user shorthand `egon-mp-sdj-ext-starter` resolves to `top.egon:stellar-enclosure-component-common-mybatis-plus-sharding-jdbc-ext-spring-boot-starter` in the current repository. Do not introduce an alias dependency or a second migration framework.

- Reuse `EgonColaPostgreDdlRunner` and the starter's datasource/topology lifecycle; applications must not copy a local `ShardingDataSourceBootstrapper`. Inspect `EgonColaShardingDataSourceBootstrapper` and the actual auto-configuration wiring before claiming startup execution.
- Inputs are explicit physical PRIMARY/schema/role targets and ordered scripts with SHA-256 manifests. Current Light/Service/Web resources are `db/egon-mp` and `repository-manifest.json`; derive the actual configured resource path for the affected module.
- PostgreSQL schema advisory transaction locks serialize competing instances. Each SQL version and its `ddl_history` row commit on the same connection/transaction. Multiple physical targets do not form one global transaction; a later target failure does not undo earlier committed targets.
- Unknown commit outcomes are verified on a new connection before retry. Check lock/statement/topology-ready timeouts, target identity, script prefix, checksum and route fingerprint. Nonempty unmanaged schemas or drift require explicit recovery; never auto-DROP, repair, adopt history or blindly replay.
- One logical schema change adds one next SQL version and its manifest checksum entry. Never edit, reorder, rename or rehash already-applied SQL/history to force a pass. Test partial-target progress, rerun/idempotency, contention and commit-unknown recovery.
- Do not combine the runner with MP default `IDdl` beans/`DdlApplicationRunner`. Configuration lives under `egon.cola.component.mybatis-plus.ddl`; match existing profile key structure and deployment permissions.

统一采用该组件分布式 DDL，不再规划 Flyway。锁与 SQL/history 原子性按物理目标和脚本版本保证，不是跨库全局原子事务。新增版本与 Manifest，保留已应用历史，失败必须可判定、可续跑，不能自动重建或修 checksum。

Source drift must be reported honestly: the checked-in Agent POM/config still contains old migration dependencies and disables Common DDL. This is a legacy implementation gap against the current user requirement, not a retained architecture option; documentation work alone does not complete its runtime migration.

## CQE · Command / Query / Event

- **Command** expresses state-changing intent, owns authorization, validation, idempotency, transaction and failure behavior.
- **Query** is read-only business retrieval; no hidden writes or business event publication.
- **Event** is an occurred fact, delivered through `stellar-enclosure-component-transactional-outbox-starter` or an actual MQ middleware producer. Local `ApplicationEventPublisher`, `@Async`, in-memory listeners or after-commit logging alone do not satisfy delivery.
- Light, Service and Web use Infrastructure to call `TransactionalOutbox.enqueue(OutboxMessage)` synchronously in the CmdExe write transaction. Verify the matching DataSource, transaction manager, physical write group and transport. The component delivers after commit using the existing broker routes. The user shorthand `stellar-enclosure-cola-transcational-box` refers to this existing artifact, not a new dependency.
- Direct MQ is allowed, but must document publish confirmation, rollback/publish ordering, retry/recovery and the DB/MQ dual-write failure window. When atomic DB-plus-event intent is required, use the outbox or a verified broker transaction design. Do not call after-commit RabbitMQ publication atomic or exactly once.
- Every event contract records event ID, business identity, schema version, destination/channel, payload, consumer validation/idempotency, retry/backoff, dead-letter handling and observability. A test-local publisher is only a test double.

For the current Outbox + Spring Statemachine integration, conditionally read `references/outbox-statemachine-integration.md` (Chinese mirror: `references/outbox-statemachine-integration.zh-CN.md`). Design follows its section 1; Plan and execution use section 2. The Starter already owns technical lifecycle transitions; business Event state transitions are an opt-in application SPI with durable state/receipt transactions. Do not substitute a local listener for delivery, use a shared Machine as persistence, or require the optional adapter for every CQE operation.

涉及Outbox/状态机时，按该参考的“设计方案”和“实施细节”分别落实状态所有权、消息封装、可信租户、消费凭据、事务/CAS、MP/DDL与验证；技术生命周期必需、业务适配可选，查询保持只读。纯文档任务不授权修改组件实现或运行生产迁移。

CQE replaces the project's CQRS naming while preserving command/query separation. It does not require a third Maven module, event sourcing, independent databases or an event for every query/CRUD operation. If an operation publishes no event, record that explicitly. Existing API/validator filenames and symbols are not proof of messaging guarantees.

## Architecture and phase gates · 架构与分阶段检查

Ground DDD in the Stellar-Enclosure-COLA checkout's `source-projects` POMs, Java and architecture tests plus `definitions` packaging contracts. Light is one module with domain-first packages and `start`; Service/Web have common, facade, domain, application, infrastructure, adapter, starter; Agent has six modules without facade. Preserve the selected template, actual protocol dependencies and port ownership. Domain owns business ports; Infrastructure implements them. Service has RPC/MQ entrypoints; Web/Light have HTTP/GraphQL as present in source. Do not copy a generic DDD tree.

Traditional three-layer architecture retains its current package tree and Controller -> Service -> Repository -> Mapper boundaries. CQE and annotation rules do not authorize adding DDD layers.

In Spec design, Plan file blocks, and execution/final review, record these six checks separately under the existing Manual Check IDs:

| Concern | Existing gate | Required evidence |
| --- | --- | --- |
| POJO / record / enum | MC-MODEL-001, MC-JSON-001 | Type semantics, annotation set, inheritance, immutable components, DB/JSON code mapping |
| Component / MP reuse | MC-REUSE-001, MC-DEP-001 | Actual artifacts/APIs, module owner, fit or gap |
| Validation | MC-VALID-001 | Custom/native constraint metadata, cascade/group/proxy and negative tests |
| Business uniqueness / DDL | MC-MODEL-001, MC-TEST-001 | Business + deleted_at key, active-row enforcement, one SQL version + manifest, per-target transaction/lock/recovery |
| CQE delivery | MC-ARCH-001, MC-TEST-001 | C/Q/E ownership, real outbox/MQ route and failure/idempotency proof |
| Exact architecture | MC-ARCH-001 | Source tree, POM edges, ports and selected variant; unchanged three-layer structure |

Each applicable concern requires a decision and evidence; prose claims or passing unrelated tests are insufficient. Source inspection and isolated tests do not prove live PostgreSQL, broker or cross-process delivery.
