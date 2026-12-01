import {Rbac3Provider} from '@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk'
import {useT} from '@stellar-enclosure/stellar-enclosure-web-shared'
import {loadFieldCatalog, snapshotContext, type BackendFieldCatalog, type PermissionSnapshotContext, type ResourceReference} from '@stellar-enclosure/stellar-enclosure-web-shared/permissions'
import {Alert, Button, Result, Spin} from 'antd'
import {type PropsWithChildren, useCallback, useEffect, useRef, useState} from 'react'
import manifest from '../../permission-manifest.config.json'
import {generatedReferences, generatedResources} from '../generated/permissions'
import {applicationPageCode, applicationResources} from '../permissions/resources'
import type {ApplicationAuthorization} from './api'
import {matchesCurrentScope} from './scope'

const resources = [...applicationResources, ...generatedResources]
const references: readonly ResourceReference[] = generatedReferences
const fieldKeys = [...new Set(references.filter(value =>
  ['FORM_FIELD', 'TABLE_FIELD', 'DETAIL_FIELD'].includes(value.usage)).map(value => value.key))]

export const AuthorizationProvider = ({children, auth}: PropsWithChildren<{readonly auth: ApplicationAuthorization}>) => {
  const t = useT(applicationPageCode)
  const {getFieldCatalog, authorizationClient, context} = auth
  const [binding, setBinding] = useState<PermissionSnapshotContext | null>(null)
  const [catalog, setCatalog] = useState<BackendFieldCatalog | null>(null)
  const [catalogError, setCatalogError] = useState(false)
  const [phase, setPhase] = useState<'LOADING' | 'READY' | 'LOGIN' | 'FORBIDDEN' | 'FAILED'>('LOADING')
  const [error, setError] = useState<'authorization.scopeMismatch' | 'login.retry'>()
  const pending = useRef<AbortController | null>(null)
  const serial = useRef(0)
  const activeEpoch = useRef<number | null>(null)

  const clear = useCallback((next: 'LOGIN' | 'FORBIDDEN') => {
    serial.current += 1
    pending.current?.abort()
    activeEpoch.current = null
    setBinding(null)
    setCatalog(null)
    setError(undefined)
    setPhase(next)
  }, [])

  const load = useCallback(async () => {
    pending.current?.abort()
    const controller = new AbortController()
    pending.current = controller
    const attempt = ++serial.current
    activeEpoch.current = null
    setBinding(null)
    setCatalog(null)
    setError(undefined)
    setPhase('LOADING')
    try {
      const identity = auth.identity()
      if (!identity) {
        setPhase('LOGIN')
        return
      }
      const capture = context.capture(controller.signal)
      activeEpoch.current = capture.epoch
      const snapshot = await authorizationClient.getPermissionSnapshot(capture.signal)
      capture.assertCurrent()
      if (attempt !== serial.current) return
      if (!matchesCurrentScope(identity, snapshot, {
        ...manifest.application,
        namespaceCode: import.meta.env.VITE_PERMISSION_NAMESPACE ?? '',
        environment: import.meta.env.VITE_PERMISSION_ENVIRONMENT ?? '',
      })) {
        setError('authorization.scopeMismatch')
        setPhase('FAILED')
        return
      }
      setBinding(snapshotContext(snapshot, capture.epoch))
      setPhase('READY')
    } catch (failure) {
      if (attempt !== serial.current) return
      const status = typeof failure === 'object' && failure !== null && 'status' in failure ? failure.status : undefined
      setPhase(status === 401 ? 'LOGIN' : status === 403 ? 'FORBIDDEN' : 'FAILED')
    }
  }, [auth, authorizationClient, context])

  useEffect(() => {
    const unsubscribeFailure = auth.subscribeAuthorizationFailure(status => clear(status === 401 ? 'LOGIN' : 'FORBIDDEN'))
    const unsubscribeEpoch = context.subscribe(() => {
      if (activeEpoch.current !== null && activeEpoch.current !== context.epoch) clear('LOGIN')
    })
    let active = true
    queueMicrotask(() => { if (active) void load() })
    return () => {
      active = false
      pending.current?.abort()
      serial.current += 1
      unsubscribeFailure()
      unsubscribeEpoch()
    }
  }, [auth, clear, context, load])

  useEffect(() => {
    if (!binding || fieldKeys.length === 0) return
    const controller = new AbortController()
    const capture = context.capture(controller.signal)
    setCatalog(null)
    setCatalogError(false)
    void loadFieldCatalog(fieldKeys, query => getFieldCatalog(query, capture.signal))
      .then(value => { capture.assertCurrent(); setCatalog(value) })
      .catch(() => { if (!capture.signal.aborted) setCatalogError(true) })
    return () => controller.abort()
  }, [binding, context, getFieldCatalog])

  if (phase === 'LOADING') return <Spin fullscreen description={t('authorization.loading')} />
  if (phase === 'LOGIN') return <Result title={t('login.required')} subTitle={error && t(error)}
    extra={auth.requiresStandaloneLogin
      ? <Button type="primary" href={auth.standaloneUrl} target="_blank" rel="noopener noreferrer">{t('login.standalone')}</Button>
      : <Button type="primary" onClick={() => {
        setError(undefined)
        void auth.login().then(load).catch(() => setError('login.retry'))
      }}>{t('login.singleSignOn')}</Button>} />
  if (phase !== 'READY') return <Result status={phase === 'FORBIDDEN' ? '403' : 'warning'}
    title={t(phase === 'FORBIDDEN' ? 'authorization.forbidden' : 'authorization.unavailable')} subTitle={error && t(error)}
    extra={<Button onClick={() => void load()}>{t('action.reload')}</Button>} />

  return <Rbac3Provider client={authorizationClient} binding={binding} requestContext={context}
    resources={resources} resourceReferences={references} fieldCatalog={catalog}
    onContextChange={setBinding}>
    {catalogError && <Alert type="warning" showIcon title={t('authorization.fieldsUnavailable')} />}
    {children}
  </Rbac3Provider>
}
