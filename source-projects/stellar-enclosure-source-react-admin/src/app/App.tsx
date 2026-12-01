import {useRbac3Authorization, type FrontendNavigationNode} from '@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk'
import {AppErrorBoundary, EnterpriseLayout, type EnterpriseNavigationItem, useT} from '@stellar-enclosure/stellar-enclosure-web-shared'
import {QueryClient, QueryClientProvider} from '@tanstack/react-query'
import {Alert, Button, Result, Spin} from 'antd'
import {useEffect, useState} from 'react'
import {BrowserRouter, Navigate, Route, Routes} from 'react-router-dom'
import {applicationPageCode} from '../permissions/resources'
import {AuthorizationProvider} from './AuthorizationProvider'
import {type ApplicationAuthorization, createApplicationAuthorization} from './api'
import {RoleActivation} from './RoleActivation'
import {routes} from './routes'

const navigationItem = (node: FrontendNavigationNode, t: ReturnType<typeof useT>): EnterpriseNavigationItem | null => {
  const children = node.children.map(child => navigationItem(child, t)).filter((value): value is EnterpriseNavigationItem => value !== null)
  const path = typeof node.target.route === 'string' ? node.target.route : undefined
  if (node.type === 'MENU' && !path && children.length === 0) return null
  const defaultValue = typeof node.target.label === 'string' ? node.target.label : node.key
  return {key: node.key, label: t(node.i18n.labelKey, {ns: node.i18n.pageCode, defaultValue}),
    path, children: children.length ? children : undefined}
}

const Console = ({embedded, auth}: {readonly embedded: boolean; readonly auth: ApplicationAuthorization}) => {
  const t = useT(applicationPageCode)
  const authorization = useRbac3Authorization()
  const [logoutFailed, setLogoutFailed] = useState(false)
  if (['UNINITIALIZED', 'LOADING_ABOUT'].includes(authorization.status)) return <Spin fullscreen description={t('authorization.loadingPermissions')} />
  if (['ACTIVATION_REQUIRED', 'REPLACING_ACTIVE_ROLES'].includes(authorization.status)) return <RoleActivation auth={auth} />
  if (authorization.status === 'AUTHENTICATION_REQUIRED') return <Result title={t('login.requiredAgain')} extra={<Button href={auth.publicHomeUrl}>{t('login.action')}</Button>} />
  if (authorization.status !== 'READY' || !authorization.about) return <Result status="warning" title={t('authorization.invalidState')}
    subTitle={authorization.errorCode} extra={<Button onClick={() => void authorization.retry()}>{t('action.retry')}</Button>} />
  const {resourceRegistry, snapshot, binding, about} = authorization
  const allowed = (key: string) => resourceRegistry.canAccessRoute(key, snapshot, binding)
  const landing = routes.find(route => allowed(route.resourceKey))?.path
  const navigation = resourceRegistry.navigation(snapshot, binding).map(node => navigationItem(node, t))
    .filter((value): value is EnterpriseNavigationItem => value !== null)
  return <EnterpriseLayout config={{platformName: t('app.title'), navigation, hideHeader: embedded, hideFooter: embedded,
    user: {name: about.user.subject, menu: [{key: 'logout', label: t('logout.action'), onClick: () => {
      setLogoutFailed(false)
      try { auth.logout() } catch { setLogoutFailed(true) }
    }}]}}}>
    {logoutFailed && <Alert type="warning" showIcon title={t('logout.failed')} />}
    <Routes>
      {routes.map(route => <Route key={route.resourceKey} path={route.path} element={allowed(route.resourceKey)
        ? <route.component /> : <Result status="403" title={t('authorization.routeForbidden')} />} />)}
      <Route path="*" element={landing ? <Navigate to={landing} replace /> : <Result status="403" title={t('authorization.noAccessibleRoute')} />} />
    </Routes>
  </EnterpriseLayout>
}

export const App = ({embedded = false}: {readonly embedded?: boolean}) => {
  const t = useT(applicationPageCode)
  const [queryClient] = useState(() => new QueryClient({
    defaultOptions: {queries: {retry: false, refetchOnWindowFocus: false}, mutations: {retry: false}},
  }))
  const [auth] = useState(() => {
    try { return createApplicationAuthorization(import.meta.env, embedded) } catch { return null }
  })
  const [phase, setPhase] = useState<'LOADING' | 'READY' | 'POPUP' | 'FAILED'>('LOADING')
  useEffect(() => {
    if (!auth) return
    let active = true
    void auth.completeLogin().then(result => { if (active) setPhase(result) })
      .catch(() => { if (active) setPhase('FAILED') })
    return () => { active = false }
  }, [auth])

  if (!auth) return <Result status="error" title={t('login.configurationInvalid')} />
  if (phase === 'FAILED') return <Result status="error" title={t('login.incomplete')}
    extra={<Button href={auth.publicHomeUrl}>{t('login.returnToApp')}</Button>} />
  if (phase === 'POPUP') return <Result title={t('login.popupComplete')} />
  if (phase === 'LOADING') return <Spin fullscreen description={t('login.initializing')} />

  return <QueryClientProvider client={queryClient}>
    <BrowserRouter basename={import.meta.env.BASE_URL}>
      <AppErrorBoundary><AuthorizationProvider auth={auth}><Console embedded={embedded} auth={auth} /></AuthorizationProvider></AppErrorBoundary>
    </BrowserRouter>
  </QueryClientProvider>
}
