# React Admin

The archetype packages a React/Vite application with Node.js 24 and npm 11. It uses the shared `EnterpriseLayout` and `PageTemplate`, the shared PUBLIC OAuth client with PKCE and a direct Cilium Gateway Resource URL, and the Jianshen authorization SDK.

`src/app/` owns application composition, routes, API access and authorization. Feature pages live in `src/features/`. Authored resource keys and messages live in `src/permissions/`. The code generator owns the static registry in `src/generated/`. Backend and frontend permission manifests remain separate producers. `AuthorizationProvider` binds access to the verified OIDC identity, request epoch and deployment scope. `src/app/i18n.ts` passes authored and generated messages to the shared `initI18n`.

`src/main.tsx` owns standalone and Wujie mounting. Each `App` instance creates its own `QueryClient`. Unmount releases the React root and runs effect cleanup for pending authorization requests and subscriptions. Tests cover stale requests, `401`/`403`, role activation and cache isolation on remount.

The generated project ships `eslint.config.mjs`, `.prettierrc.json` and `src/env.d.ts`. TypeScript enables `strict`, `noUnusedLocals`, `noUnusedParameters`, `noUncheckedIndexedAccess` and `verbatimModuleSyntax`. CI runs `npm run lint`, `npm run typecheck`, `npm test` and `npm run build`. See the generated project's README for preparing the pinned permission toolchain and build inputs.
