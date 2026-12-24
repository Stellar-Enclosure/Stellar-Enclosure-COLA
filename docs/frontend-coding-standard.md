# Stellar-Enclosure React Admin 编码规范

适用于 `stellar-enclosure-source-react-admin`、由它生成的管理端工程，以及星垣（Stellar Enclosure）全平台所有管理端控制台（`portal` 与全部 `*-web` 应用）。构建环境以 `package.json` 的 Node.js 24+ 和 npm 11 为准，前端公共能力统一基于 `@stellar-enclosure/stellar-enclosure-web-shared`（`0.1.25+`）与 `@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk`（`0.1.19+`）。配套权限工具链与交付说明见[源工程 README](../source-projects/stellar-enclosure-source-react-admin/README.md)。

## 1. 目录结构与职责边界

所有管理端统一按 `src/{app, features, permissions, i18n}` 划分边界，禁止跨层耦合或把业务请求散落在视图树外：

| 目录或文件 | 职责与约束 |
| --- | --- |
| `src/main.tsx` | 唯一浏览器入口：加载 `antd/dist/reset.css`，通过 `mountStellarConsole(() => <App />, { beforeMount })` 统一接管独立运行与 Wujie 微前端挂载/卸载生命周期。 |
| `src/app/` | 应用装配（`<StellarConsoleApp />`）、页面目录（`StellarConsolePageDescriptor[]` / `FrontendResourceRegistry`）、API 客户端（`createStellarApiClient`）及可选直连 OAuth2 PKCE + RBAC3 角色激活层（`AuthorizationProvider`、`RoleActivation`）。 |
| `src/features/` | 按业务域组织页面、领域 API、表单/抽屉与就近单测。页面统一复用 `PageTemplate`、`WorkspaceList`、`WorkspaceTable` 与 Ant Design 标准组件。 |
| `src/permissions/` | 静态声明页面码、动作权限码及双语默认文案（如 `codes.ts` 或 `resources.ts`），供运行时鉴权和权限扫描器读取。 |
| `src/i18n/` | 调用 `createStellarAppI18n({ appCode, catalogs, runtimePageCodes })` 注册本地中英双语兜底词典并对接天枢 I18n v2 运行时。 |
| `src/generated/` | 代码生成器产出的静态权限与文案注册表（`src/generated/permissions.ts`）。仅由生成工具更新，禁止手工修改。 |
| `src/test/setup.ts` | Vitest 测试初始化：`@testing-library/jest-dom/vitest`、`configure({ asyncUtilTimeout: 10_000 })` 及 `ResizeObserver` / `matchMedia` / `localStorage` 兼容桩。 |
| `public/config.js` & `src/env.d.ts` | 运行时公开配置（`window.__STELLAR_CONFIG__`）与 `VITE_*` 类型声明。**严禁存放任何密钥、口令或私有凭据**。 |

## 2. TypeScript 工程拆分与静态检查

前端工程必须拆分生产与测试编译上下文，由根 `tsconfig.json` 通过 Project References（`tsc -b --pretty false`）统一驱动：

- **`tsconfig.app.json`（生产源码）**：仅包含 `src` 并排除 `**/*.test.{ts,tsx}`、`**/*.spec.{ts,tsx}` 与 `src/test`，`types` 只保留 `["vite/client"]`，防止生产代码误用 Node API 或 `vi`/`describe` 等测试全局变量。
- **`tsconfig.test.json`（测试与构建配置）**：覆盖测试文件、`src/test` 与 `vite.config.ts`，`types` 声明 `["vite/client", "node", "vitest/globals", "@testing-library/jest-dom"]`。
- **强制编译选项**：两套配置均须在 `strict: true` 基础上开启 `noUnusedLocals`、`noUnusedParameters`、`noUncheckedIndexedAccess`（或显式空值收窄）及 `verbatimModuleSyntax: true`。类型导入一律使用 `import type` 或内联 `type`。
- **ESLint 门禁**：强制启用 `@typescript-eslint/no-explicit-any: 'error'`、`@typescript-eslint/ban-ts-comment: 'error'`、`no-empty: 'error'`、`react-hooks/rules-of-hooks: 'error'` 与 `react-hooks/exhaustive-deps: 'error'`。读取外部 `unknown` 响应或异常对象前必须先收窄类型，禁止用 `as any` 或空 `catch` 吞掉异常。

## 3. `web-shared@0.1.25+` 统一控制台基元

各业务前端必须直接复用共享 SDK 基元，禁止自行拼装 Wujie 桥接、手写布局壳层、手写原生 HTML 表格/分页或自建 `fetch` 鉴权封装：

| 领域 | 标准基元 | 规范要求 |
| --- | --- | --- |
| 入口与生命周期 | `mountStellarConsole` | 自动注入设计 Token，在独立模式与 Wujie `__WUJIE_MOUNT` / `__WUJIE_UNMOUNT` 下每次挂载创建独立 React Root，卸载时彻底销毁。 |
| 控制台壳层与工作台桥接 | `<StellarConsoleApp />`、`EmbeddedWorkbench` | 统一封装 `AppErrorBoundary`、`AdminThemeProvider`、每次挂载隔离的 `QueryClient`（卸载时 `cancelQueries` + `clear`）、Ant Design 中英 `ConfigProvider`、`EnterpriseLayout` 与 Portal `workbench-1` 协议（页面目录上报、路由呈现、离开草稿拦截）。 |
| 会话与权限 | `TianquanSessionProvider`、`useTianquanSession`、`FrontendResourceRegistry` | 自动衔接 Portal 宿主 `__STELLAR_TIANQUAN_AUTH__` 令牌桥、`/tianquan/api/v1/tianquan/me/permissions` 权限档案、独立 OIDC PKCE 回跳及页面/按钮级权限裁剪（`allowsPage`、`allowsAction`）；需要直连网关 Resource URL 与 RBAC3 互斥角色激活的应用配合 `Rbac3Provider` 使用。 |
| 国际化（天枢 I18n v2） | `createStellarAppI18n`、`useTianshuPageI18n`、`usePlatformLocale` | 自动同步 `stellar.portal.tianshu.locale`、`stellar:locale-change` 事件与 `window.$wujie?.props?.tianshuLocaleHost`；按 `pageCodes` 批量拉取天枢运行时文案并以本地双语词典零闪烁兜底。 |
| API 客户端 | `createStellarApiClient` | 自动拼接应用路径前缀、注入 `Accept-Language` 与 Bearer 令牌、遇到 `401` 自动强制刷新令牌重试一次，并将业务错误 envelope 与 `X-Trace-Id` / `X-Permission-Decision-Id` 统一映射为 `StellarApiError`。 |
| 标准列表与数据表 | `PageTemplate`、`WorkspaceList`、`WorkspaceTable` | 统一组合筛选栏（超出自动折叠）、刷新与顶部分页条、跨页序号、省略号悬浮提示（`WorkspaceEllipsisText`）、多标签折叠（`WorkspaceOverflowTags`）、列类型规则筛选与单表滚动位置记忆。 |
| 构建与 Vite 配置 | `defineStellarViteConfig` | 统一校验 `VITE_BASE_PATH`、注入平台 Favicon、锁定 `react` / `antd` / `@tanstack/react-query` / `react-router-dom` / `i18next` 去重列表；在 `vite.config.ts` 中通过 `test.server.deps.inline` 内联 `@stellar-enclosure/stellar-enclosure-web-shared` 以保证 Vitest ESM 解析一致。 |

## 4. 页面文案与视觉规范（零副标题、零宣传语）

- **严禁添加页面介绍文案与副标题**：业务页面必须直接展示数据、筛选项与可执行操作。`PageTemplate` 与 `PageHeader` 不提供 `subtitle`，严禁改用 `Alert`、横幅、顶部说明卡片或欢迎段落罗列页面功能、写产品宣传语或技术实现说明（如“在这里统一管理套餐与配额”）。
- **保留高价值交互反馈**：仅保留字段格式/范围约束、不可逆操作后果提示、无障碍 `aria-label` / `htmlFor` 以及清晰的空状态与错误重试引导（`PageState`）。
- **禁止仿制基础控件**：`web-shared` 未覆盖的通用控件统一使用 `antd`（`Button`、`Form`、`Input`、`Select`、`Modal`、`Drawer`、`Tag` 等），禁止手写原生 `<button>`/`<table>` 或可点击 `<div>` 仿制交互控件。

## 5. 测试基线与 GitLab CI 自动化质量门禁

- **Vitest 超时与并发基线**：K8s GitLab Runner 多任务并发下 CPU 存在抖动，所有前端仓库须在 `src/test/setup.ts` 配置 Testing Library `configure({ asyncUtilTimeout: 10_000 })`，并在 `vite.config.ts` 配置 `testTimeout: 30_000` 与 `fileParallelism: false`，消除异步渲染与双语切换用例的偶发超时。
- **行为级测试覆盖**：使用 Vitest + Testing Library + jsdom 直接断言可观察行为：独立壳层渲染、`createStellarApiClient` 请求参数与 `Accept-Language` 联动、`zh-CN` ↔ `en-US` 即时切换、Wujie `EmbeddedWorkbench` 目录注册与 `present` / `checkLeave` 生命周期、`401`/`403` 错误态以及卸载重挂载后的 `QueryClient` 缓存隔离。禁止用快照测试替代行为断言。
- **本地与 CI 统一门禁**：所有前端 SPA 仓库的 `.gitlab-ci.yml` 统一接入 `ci-templates` 的 `/templates/spa-web.yml`（调用 `ci/npm.sh spa` 与 `ci/build-push-image.sh spa`）。每次受保护分支流水线都会自动执行：
  1. 锁文件依赖源白名单校验（仅允许 `nexus.svc.internal.egon.top/repository/npm-public/` 与 `registry.npmjs.org`）及 `npm ci --ignore-scripts`；
  2. `npm run typecheck`、`npm run lint`、`npm test`（自动隔离 `VITE_BASE_PATH` 环境变量以免干扰默认路由单测）与 `npm run build`；
  3. 构建产物 `dist/index.html` 中的 `${VITE_BASE_PATH}config.js` 与 `${VITE_BASE_PATH}assets/` 路径前缀校验（开启 `STELLAR_REQUIRE_PERMISSION_BUILD=true` 时同步校验 `dist/permission-build.json`）；
  4. 单阶段 rootless `nginx-unprivileged` Dockerfile 指令审计，并自动注入 `org.opencontainers.image.revision` 与 `io.stellar-enclosure.web.base-path` OCI 镜像标签。

提交或推送前在本地依次执行：

```bash
npm ci
npm run lint
npm run typecheck
npm test
npm run build
```
