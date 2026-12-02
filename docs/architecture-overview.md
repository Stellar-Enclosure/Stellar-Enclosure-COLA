# Stellar-Enclosure Archetype Architecture

Updated 2026-12-01. This overview describes the maintained Java templates and React Admin. Resolve Java dependencies from the effective POM and React Admin dependencies from its npm lockfile.

## Source of truth

- `source-projects/stellar-enclosure-source-*`: source, resources, tests, and the build configuration for each template.
- `definitions/stellar-enclosure-archetype-*`: packaging descriptors, `verify.groovy` integration tests and curated `architecture-docs/architecture.md` (read by the tests, not shipped to generated projects).
- `.generated`: derived ignored packaging inputs; never hand-edit them.
- See the [Java coding standard](coding-standard.md) and the [frontend coding standard](frontend-coding-standard.md) for implementation rules and known gaps.

## Product selection

| Product | Shape | Integration boundary |
| --- | --- | --- |
| light | One Maven module; domain-first packages; `start` | HTTP/GraphQL/MQ as declared in the selected source; no extra facade module |
| service | Seven modules, including own facade | Evaluation RPC/MQ; no business HTTP Controller |
| web | Seven modules, including own facade | Organization HTTP/GraphQL/RPC/MQ and Evaluation client |
| agent | Six modules, no facade | Deep Research SSE and Knowledge APIs; Agent Flow/RAG/outbox |
| react-admin | Standalone React/Vite npm project distributed as a Maven archetype | Public OAuth with PKCE, Jianshen authorization, Wujie or standalone mount |

Light, Service and Web use their Egon platform integrations. Agent has its own source profile. Do not inject protocol dependencies into another product just because they exist in the BOM.

## Direct Java module dependencies

Arrows below mean consumer depends on provider. These are direct, non-test sibling Maven edges; external component and peer-facade dependencies remain in each POM.

### agent

Source: [stellar-enclosure-source-agent](../source-projects/stellar-enclosure-source-agent/pom.xml).

| Module | Direct sibling dependencies |
| --- | --- |
| common | None |
| domain | common |
| application | domain |
| infrastructure | domain |
| adapter | application |
| starter | adapter, infrastructure |

### light

Source: [stellar-enclosure-source-light](../source-projects/stellar-enclosure-source-light/pom.xml).

Single Maven module; package direction is enforced by its architecture configuration/tests.

### service

Source: [stellar-enclosure-source-service](../source-projects/stellar-enclosure-source-service/pom.xml).

| Module | Direct sibling dependencies |
| --- | --- |
| common | None |
| facade | None |
| domain | common |
| application | domain |
| infrastructure | domain |
| adapter | application, facade |
| starter | adapter, infrastructure |

### web

Source: [stellar-enclosure-source-web](../source-projects/stellar-enclosure-source-web/pom.xml).

| Module | Direct sibling dependencies |
| --- | --- |
| common | None |
| facade | None |
| domain | common |
| application | domain |
| infrastructure | domain |
| adapter | application, facade |
| starter | adapter, infrastructure |

## React Admin composition

`src/main.tsx` owns standalone and Wujie lifecycle hooks. It initializes the shared theme and i18n, then mounts `src/app/App.tsx`. Each `App` instance owns its React Query client. `src/app/` owns routes, OAuth and authorization, while `src/features/` owns feature pages. `src/permissions/` contains authored resource and message definitions, and `src/generated/` contains the codegen-owned static registry. The backend and frontend publish separate permission manifests.

Shared `EnterpriseLayout`, `PageTemplate`, the public OAuth client and the Jianshen SDK provide the UI and authorization building blocks. `AuthorizationProvider` checks the verified OIDC identity, request epoch and configured deployment scope before displaying protected routes. Request abort and stale-response handling are part of the authorization boundary. See the [frontend coding standard](frontend-coding-standard.md) for the Node/npm gates and test baseline.

## Responsibilities

Domain owns business entities, value objects, rules and service ports. Application keeps Manage as the stable Command and Query entry. Inbound events with dedicated executors can go directly from the Adapter to `EventExe`. Light's import executors reuse the corresponding `CmdExe`. Place the write transaction at the command use case and keep external HTTP/RPC outside it. Infrastructure implements Domain ports and owns persistence adapters, external clients, cache and MQ/Outbox publication. Adapter owns transport binding, protocol mapping and providers/consumers. Validate each input contract once at the selected Adapter or Application entry. Starter/start owns composition. Common carries shared contracts and each facade owns its project's protocol contract.

Use domain-first placement such as `application/user/pojo/command`, `application/user/executor/{command,query,event}`, `domain/teaching/service`, `infrastructure/user/{dao,po,converter,repo}`, `adapter/user/facade/impl`. Root-level shared concerns and explicit cross-project client packages follow current source. Do not introduce a generic Gateway layer or technical CRUD domain service. Executor naming, event direction and the existing CRUD generator boundary are described in [CQERS architecture](cqers-architecture.md).

The three-layer skill profile stays unchanged; this DDD map is not a migration instruction for existing `biz.*` projects.

## Persistence, schema and events

The Light, Service and Web products use the Common MP repository starter, explicit Mapper XML, Common ID and managed PostgreSQL DDL through `EgonColaShardingDataSourceBootstrapper`. A null `deleted_at` means the row is active. The schema requires a non-null `version` for optimistic locking. The runner reads `db/egon-mp` and `repository-manifest.json`. Older manual/B/V SQL outside that managed directory is archival. The required DDL standard also applies to Agent. Its remaining Flyway dependency and vector-store schema ownership need a separate migration.

Light, Service and Web enqueue outbound business events synchronously in the write command transaction. The Domain port carries the business event to Infrastructure, where the component persists the intent in the same physical write group. The repository root POM defines the shared `stellar-enclosure.outbox.version` property. Light, Service and Web each opt in to Outbox `0.0.2-SNAPSHOT` through their template root dependency management. Light declares the starter in its single module. Service and Web declare it in Infrastructure. After commit, the component delivers over RabbitMQ and handles confirms, returns and retries. Agent Knowledge resolves the same Outbox version, `0.0.2-SNAPSHOT`, through the Components BOM for its separate ingestion channel.

For broker-enabled multi-group deployments, activate the environment, `readwrite` and `outbox` profiles together. Prepare an empty `egon_outbox` schema on each primary before the first migration. The Outbox profile registers three business targets and three technical targets. The runner orders them by physical alias and schema. It applies the component manifest before the project migration checks the message table and records the new route fingerprint. Keep the `readwrite` and `outbox` profiles if RabbitMQ is later disabled on a migrated deployment. For an existing database, the route-fingerprint transition covers only `readwrite` deployments whose business routes already match. Other topologies require separate data and routing acceptance. See the [Java coding standard](coding-standard.md#当前实现与验收边界).

## Verification and runtime ownership

Use source module architecture tests/plugin configuration and the packaging verifier for the selected template. React Admin uses lint, TypeScript checks, Vitest with Testing Library, and a production build. Reserve live PostgreSQL replication/routing, Tianshu registration, broker delivery, remote RPC/TLS, Wujie hosting and container deployment for separate environment acceptance. Source tests, H2, in-process RPC and generator checks cover source behavior and packaging.

## Distributed DDL management

The managed DDL rules are specified once, in the [coding standard](coding-standard.md#分布式-ddl-管理约束): the `egon-mp-sdj-ext-starter` runner, explicit physical targets, versioned SQL with a SHA-256 manifest, no Flyway, and no rewriting of applied SQL or history. They apply to Light, Service, Web and Agent; Agent's remaining Flyway configuration is the migration gap described above, not an allowed alternative.
