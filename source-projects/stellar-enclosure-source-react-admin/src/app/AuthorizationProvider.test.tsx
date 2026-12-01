import '@testing-library/jest-dom/vitest'
import {act, cleanup, fireEvent, render, screen, waitFor} from '@testing-library/react'
import {Rbac3ApiClient} from '@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk'
import {AuthRequestContext, createHttpClient, type PublicOAuthIdentity} from '@stellar-enclosure/stellar-enclosure-web-shared'
import type {PermissionSnapshot} from '@stellar-enclosure/stellar-enclosure-web-shared/permissions'
import type {PropsWithChildren} from 'react'
import {afterEach, beforeAll, beforeEach, describe, expect, it, vi} from 'vitest'
import manifest from '../../permission-manifest.config.json'
import {AuthorizationProvider} from './AuthorizationProvider'
import type {ApplicationAuthorization} from './api'
import {initApplicationI18n} from './i18n'

vi.mock('@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk', async importOriginal => ({
  ...await importOriginal<typeof import('@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk')>(),
  Rbac3Provider: ({children}: PropsWithChildren) => children,
}))

const identity: PublicOAuthIdentity = {
  issuer: 'https://identity.example/tenants/42', tenantId: '42', subject: 'current-user', clientId: 'admin',
  resource: 'https://resource.example/admin', accessExpiresAt: Date.now() + 60_000,
}
const snapshot: PermissionSnapshot = {
  issuer: identity.issuer, subject: identity.subject,
  catalogScope: {catalogScopeId: '101', tenantId: identity.tenantId, ...manifest.application, namespaceCode: 'default', environment: 'dev'},
  catalogVersion: '1', authVersion: '1', policyVersion: '1',
  activeRoleContext: {applicationCode: manifest.application.applicationCode, rootRoleIds: ['1'], effectiveRoleIds: ['1']},
  permissionCodes: [], snapshotExpiresAt: new Date(Date.now() + 60_000).toISOString(),
}

const deferredSnapshot = () => {
  let resolve!: (value: PermissionSnapshot) => void
  const promise = new Promise<PermissionSnapshot>(complete => { resolve = complete })
  return {promise, resolve}
}

const setup = () => {
  const api = createHttpClient({baseUrl: identity.resource, anonymous: true})
  const context = new AuthRequestContext()
  const authorizationClient = new Rbac3ApiClient({transport: api})
  const request = vi.spyOn(authorizationClient, 'getPermissionSnapshot')
  const listeners = new Set<(status: 401 | 403) => void>()
  const auth: ApplicationAuthorization = {
    api, context, authorizationClient, getFieldCatalog: vi.fn(), identity: () => identity,
    completeLogin: vi.fn(), login: vi.fn().mockResolvedValue(undefined), logout: vi.fn(),
    publicHomeUrl: 'https://admin.example/', standaloneUrl: undefined, requiresStandaloneLogin: false,
    subscribeAuthorizationFailure: listener => {
      listeners.add(listener)
      return () => { listeners.delete(listener) }
    },
  }
  const mount = () => render(<AuthorizationProvider auth={auth}><p>Protected content</p></AuthorizationProvider>)
  return {request, context, listeners, mount}
}

beforeAll(() => initApplicationI18n('zh-CN'))
beforeEach(() => {
  vi.stubEnv('VITE_PERMISSION_NAMESPACE', 'default')
  vi.stubEnv('VITE_PERMISSION_ENVIRONMENT', 'dev')
})
afterEach(() => {
  cleanup()
  vi.unstubAllEnvs()
})

describe('AuthorizationProvider', () => {
  it.each([
    [401, '请登录'],
    [403, '当前身份无权访问'],
    [null, '授权服务暂不可用'],
  ])('maps a rejected snapshot (%s) to an authorization state', async (status, title) => {
    const {request, mount} = setup()
    request.mockRejectedValue(status === null ? null : {status})
    mount()
    expect(await screen.findByText(title)).toBeVisible()
    expect(screen.queryByText('Protected content')).not.toBeInTheDocument()
  })

  it('invalidates an in-flight request and ignores a late stale snapshot after login', async () => {
    const {request, context, mount} = setup()
    const stale = deferredSnapshot()
    request.mockReturnValueOnce(stale.promise).mockResolvedValueOnce(snapshot)
    mount()
    await waitFor(() => expect(request).toHaveBeenCalledTimes(1))
    const firstSignal = request.mock.lastCall?.[0]

    act(() => context.invalidate())
    expect(firstSignal?.aborted).toBe(true)
    fireEvent.click(screen.getByRole('button', {name: '统一身份登录'}))
    expect(await screen.findByText('Protected content')).toBeVisible()

    await act(async () => stale.resolve({...snapshot, subject: 'stale-user'}))
    expect(screen.getByText('Protected content')).toBeVisible()
  })

  it('aborts work and unsubscribes from transport failures on unmount', async () => {
    const {request, listeners, mount} = setup()
    const inFlight = deferredSnapshot()
    request.mockReturnValue(inFlight.promise)
    const {unmount} = mount()
    await waitFor(() => expect(request).toHaveBeenCalledOnce())
    expect(listeners.size).toBe(1)
    unmount()
    expect(request.mock.lastCall?.[0]?.aborted).toBe(true)
    expect(listeners.size).toBe(0)
    await act(async () => inFlight.resolve(snapshot))
  })

  it('hides ready content when another request receives 403', async () => {
    const {request, listeners, mount} = setup()
    request.mockResolvedValue(snapshot)
    mount()
    expect(await screen.findByText('Protected content')).toBeVisible()
    act(() => listeners.forEach(listener => listener(403)))
    expect(screen.getByText('当前身份无权访问')).toBeVisible()
    expect(screen.queryByText('Protected content')).not.toBeInTheDocument()
  })
})
