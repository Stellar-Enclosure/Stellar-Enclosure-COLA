# Stellar Enclosure React Admin

React administration console template built on the unified Stellar Enclosure `web-shared` (`0.1.25`) and `tianquan-jianshen-react-sdk` (`0.1.19`) baseline.

Requires Node 24 and npm 11. When generating a project from the archetype, use a lowercase npm-compatible `artifactId` and a semantic version such as `0.1.0-SNAPSHOT`. Configure `.env.local` from `.env.example`, review `public/config.js` for runtime non-secret configuration overrides, and set the real business and application codes in `permission-manifest.config.json`.

## Architecture and runtime modes

- `src/main.tsx` mounts the application via `mountStellarConsole`, creating an isolated React root per mount and tearing it down cleanly under Wujie micro-frontend lifecycles.
- `src/app/App.tsx` composes `<StellarConsoleApp />`, providing `TianquanSessionProvider`, `EmbeddedWorkbench` (`workbench-1` catalog registration, route presentation, and leave guards when embedded in Portal), `EnterpriseLayout` (standalone navigation, locale toggle, and tenant header), and a per-mount `QueryClient`.
- `src/i18n/index.ts` registers authored (`src/permissions/resources.ts`) and codegen-owned (`src/generated/permissions.ts`) dictionaries through `createStellarAppI18n`, synchronizing `zh-CN` / `en-US` across `stellar.portal.tianshu.locale`, `stellar:locale-change`, and `window.$wujie?.props?.tianshuLocaleHost` with Tianshu runtime overlay support (`useTianshuPageI18n`).
- `src/app/api.ts` provides `consoleApiClient` (`createStellarApiClient`) with automatic `Accept-Language`, Bearer token injection, and 401 refresh retry, while retaining `createApplicationAuthorization` (`createPublicOAuthClient` + `Rbac3ApiClient`) for direct Cilium Gateway Resource URL OAuth2 PKCE + RBAC3 active-role workflows (`AuthorizationProvider` and `RoleActivation`).
- `src/app/routes.tsx` discovers generated feature route modules from `src/features/**/*.routes.tsx` and validates declared resources with `FrontendResourceRegistry`. Do not manually edit `src/generated/permissions.ts`; its SHA-256 baseline is tracked in `.egon/codegen/state.json` for generated projects.
- `src/features/home/HomePage.tsx` demonstrates the zero-subtitle, zero-marketing-copy `PageTemplate` + `WorkspaceList` + `WorkspaceTable` pattern.

## Build, container delivery, and permissions

`tsconfig.json` splits typechecking into `tsconfig.app.json` (production sources without Node/test globals) and `tsconfig.test.json` (Vitest + Testing Library + Vite configuration), both enforcing `strict`, `noUnusedLocals`, `noUnusedParameters`, `noUncheckedIndexedAccess`, and `verbatimModuleSyntax`.

```sh
npm ci
npm run lint
npm run typecheck
npm test
npm run build
```

Format selected files with `npm run format -- src/path/to/file.tsx`.

- **Standard SPA & GitLab CI delivery**: `.gitlab-ci.yml` includes `stellar-enclosure/foundation/ci-templates` `/templates/spa-web.yml`, running `typecheck`, `lint`, `test`, `build`, and `VITE_BASE_PATH` asset/config prefix verification before packaging `dist/` and `nginx/default.conf` into the single-stage rootless `nginx-unprivileged` `Dockerfile`.
- **Sealed permission-manifest build**: When `PAC_SDK_DIR` points to the pinned `web-sdk` checkout (with `PAC_TOOLCHAIN_LOCK` and `PAC_CONTRACT_ARTIFACT` configured, or `STELLAR_REQUIRE_PERMISSION_BUILD=true`), `npm run build` invokes `build-consumer.mjs` and embeds `dist/permission-build.json` plus `.generated/permissions/` evidence for `.github/workflows/ci.yml` and controlled `permission-delivery.yml` registration/activation. Never place credentials or secrets in `public/config.js`, `VITE_*`, or this repository.
