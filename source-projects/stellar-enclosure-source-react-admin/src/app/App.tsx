import {
  StellarConsoleApp,
  type StellarConsoleConfig,
  type TianquanLocalDevFallbackProfile,
  type WorkbenchHost,
} from '@stellar-enclosure/stellar-enclosure-web-shared'
import type {QueryClient} from '@tanstack/react-query'
import {useMemo} from 'react'
import manifest from '../../permission-manifest.config.json'
import {appI18n} from '../i18n'
import {homeResource} from '../permissions/resources'
import {CONSOLE_PAGES} from './routes'

export const LOCAL_DEV_FALLBACK_PROFILE: TianquanLocalDevFallbackProfile = {
  tenantId: '1',
  tenantCode: 'control',
  superAdmin: true,
  username: 'local-ops',
  displayName: '本地运营管理员',
  subscribedApps: [manifest.application.applicationCode],
  pageCodes: CONSOLE_PAGES.map(page => page.pageCode ?? page.pageId),
}

export interface ConsoleAppProps {
  readonly workbenchHost?: WorkbenchHost
  readonly queryClient?: QueryClient
  readonly queryRetry?: number | boolean
}

export const App = ({workbenchHost, queryClient, queryRetry}: ConsoleAppProps = {}) => {
  const appCode = manifest.application.applicationCode
  const config = useMemo<StellarConsoleConfig>(
    () => ({
      appCode,
      basePath: import.meta.env.VITE_BASE_PATH ?? import.meta.env.BASE_URL ?? '/',
      defaultPath: homeResource.target.route,
      titleZh: 'Stellar Enclosure 管理控制台',
      titleEn: 'Stellar Enclosure Console',
      shortNameZh: '管理端',
      shortNameEn: 'Console',
      version: manifest.artifact.version,
      langToggleTestId: `${appCode}-lang-toggle`,
      pages: CONSOLE_PAGES,
      i18n: appI18n,
      i18nNamespace: 'common',
      localDevFallbackProfile: LOCAL_DEV_FALLBACK_PROFILE,
      ...(workbenchHost ? {workbenchHost} : {}),
      ...(queryClient ? {queryClient} : {}),
      ...(queryRetry !== undefined ? {queryRetry} : {}),
    }),
    [appCode, queryClient, queryRetry, workbenchHost],
  )

  return <StellarConsoleApp config={config} />
}

export default App
