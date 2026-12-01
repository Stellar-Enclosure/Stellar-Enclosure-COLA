# Stellar-Enclosure React Admin 编码规范

适用于 `stellar-enclosure-source-react-admin` 和由它生成的管理端工程。构建环境以 `package.json` 的 Node.js 24 和 npm 11 为准。配套 OAuth、权限工具链和构建输入见[源工程 README](../source-projects/stellar-enclosure-source-react-admin/README.md)。

## 目录和边界

| 目录或文件 | 职责 |
| --- | --- |
| `src/main.tsx` | 注入主题、初始化 i18n，管理独立入口与 Wujie 挂载和卸载。 |
| `src/app/` | 应用装配、路由、OAuth/API 客户端、授权、激活角色。共享端点路径和资源键集中声明，调用方引用现有常量。 |
| `src/features/` | 按业务能力组织页面，就近维护页面组件和测试。复用共享 `EnterpriseLayout` 与 `PageTemplate`。 |
| `src/permissions/` | 手写权限资源键及文案定义，按现有静态声明形式供权限工具读取。 |
| `src/generated/` | 代码生成器负责的静态权限和文案注册表。用生成流程更新。 |
| `src/env.d.ts` | 声明 `.env.example` 中应用使用的 `VITE_*` 类型。Vite 客户端变量只存公开配置。 |

## TypeScript 和静态检查

在 `strict` 基础上启用 `noUnusedLocals`、`noUnusedParameters`、`noUncheckedIndexedAccess`、`verbatimModuleSyntax`。类型导入使用 `import type` 或内联 `type`。只在索引或查找结果可能缺失时显式处理 `undefined`。读取外部 `unknown` 的属性前先收窄。比如读取请求失败状态时，先检查 `typeof failure === 'object' && failure !== null` 再确认属性存在。按实际数据契约处理其余字段，简单响应无需单独增加运行时校验库。失败分支给出可见状态、重试入口或有用的错误记录。

ESLint 检查 TypeScript 和 React Hooks，包括 Hooks 调用顺序与依赖、无理由的空 `catch`、显式 `any` 和禁用类型检查的注释。Prettier 由 `.prettierrc.json` 配置。需要格式化时只传入本次修改的路径，例如 `npm run format -- src/features/home/HomePage.tsx`。

## i18n 和微前端生命周期

应用文案使用 `applicationMessages`，业务生成文案来自 `generatedMessages`。`src/app/i18n.ts` 按语言、`pageCode` 和文案键构造资源，交给共享 `initI18n`。组件通过 `useT(pageCode)` 读取。界面标题、按钮、空态和错误提示都采用本地化键。权限资源键和消息键是稳定标识，翻译变更只更新对应文案。

Wujie `mount` 创建 React 根节点，`unmount` 卸载并释放根引用。应用实例独占 `QueryClient`，重挂载从新缓存开始。异步授权请求在卸载、身份或请求纪元变化时取消，并在应用结果前核对当前请求身份，避免旧响应覆盖新会话。订阅在卸载时清理。在 `AuthorizationProvider` 中根据 `401` 和 `403` 分别处理登录过期与禁止访问。

## 测试基线

用 Vitest、Testing Library 和 jsdom 验证可观察行为。授权层覆盖请求中止、旧响应竞态、`401`/`403` 和卸载清理。角色激活覆盖选择去重、授权数据外部刷新和角色冲突。应用入口覆盖登录回调状态、卸载重挂载后的缓存隔离。测试直接断言页面状态、请求参数或回调，避免用快照代替行为断言。

在源工程或生成的前端工程中依次执行以下检查。CI 的 Node.js 安装使用 `actions/setup-node@v5`，生产构建需要已准备的权限工具链与契约输入。

```bash
npm ci
npm run lint
npm run typecheck
npm test
npm run build
```

本地检查覆盖静态规则、组件行为和构建产物。真实 OAuth 跳转、Wujie 宿主及部署权限由对应环境单独验收。
