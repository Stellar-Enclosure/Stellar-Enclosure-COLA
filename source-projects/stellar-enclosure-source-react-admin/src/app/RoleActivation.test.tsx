import '@testing-library/jest-dom/vitest'
import {cleanup, fireEvent, render, screen} from '@testing-library/react'
import {
  FrontendResourceRegistry, initialRbac3MachineState, useRbac3Authorization,
  type ActiveRoleSetView, type RoleActivationCandidate,
} from '@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk'
import {afterEach, beforeAll, beforeEach, describe, expect, it, vi} from 'vitest'
import {createApplicationAuthorization} from './api'
import {initApplicationI18n} from './i18n'
import {RoleActivation} from './RoleActivation'

vi.mock('@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk', async importOriginal => ({
  ...await importOriginal<typeof import('@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk')>(),
  useRbac3Authorization: vi.fn(),
}))

const auth = createApplicationAuthorization({
  BASE_URL: '/', VITE_OAUTH_WEB_ORIGIN: 'https://admin.example.test', VITE_OAUTH_TENANT_ID: '42',
  VITE_OAUTH_ISSUER: 'https://identity.example.test/tenants/42', VITE_OAUTH_CLIENT_ID: 'admin',
  VITE_OAUTH_RESOURCE: 'https://api.example.test/admin', VITE_OAUTH_API_BASE_URL: 'https://api.example.test/admin/',
  VITE_OAUTH_SCOPES: 'openid admin.read', VITE_OAUTH_AUTHORIZATION_ENDPOINT: 'https://identity.example.test/tenants/42/oauth2/authorize',
  VITE_OAUTH_TOKEN_ENDPOINT: 'https://identity.example.test/tenants/42/oauth2/token',
  VITE_OAUTH_JWKS_URI: 'https://identity.example.test/tenants/42/oauth2/jwks',
}, true)

const active = (authVersion: number, rootRoleIds: string[]): ActiveRoleSetView => ({
  authVersion, activeRoles: [{applicationCode: 'admin', rootRoleIds}], activationRequired: true,
  policyVersion: 1, snapshotChecksum: String(authVersion),
})
const candidate = (rootRoleId: string, displayName: string): RoleActivationCandidate => ({
  rootRoleId, rootRoleCode: displayName.toUpperCase(), displayName, mutexSetIds: ['3'],
  sourceRoleIds: [], eligibleAssignmentIds: [], effectiveFamilyRisk: 'LOW',
  requiredAuthStrength: 'PASSWORD', landingRouteCode: null,
})
const replaceActiveRoles = vi.fn().mockResolvedValue(null)
const state: ReturnType<typeof useRbac3Authorization> = {
  ...initialRbac3MachineState,
  status: 'ACTIVATION_REQUIRED', activeRoles: active(1, ['1', '1']), fieldCatalog: null,
  candidates: {
    applications: [{applicationId: '1', applicationCode: 'admin',
      candidates: [candidate('1', 'Reader'), candidate('2', 'Editor'), {...candidate('3', 'Reporter'), mutexSetIds: []}]}],
    basedOnAuthVersion: 1, basedOnPolicyVersion: 1, basedOnDirectorySnapshotVersion: '1',
    configurationErrors: [], calculatedAt: '2026-11-01T00:00:00Z',
  },
  resourceRegistry: new FrontendResourceRegistry([]), replaceActiveRoles, retry: vi.fn(),
}

beforeAll(() => initApplicationI18n('zh-CN'))
beforeEach(() => {
  replaceActiveRoles.mockClear()
  vi.mocked(useRbac3Authorization).mockReturnValue(state)
})
afterEach(cleanup)

describe('RoleActivation', () => {
  it('submits the complete deduplicated selection and version', () => {
    render(<RoleActivation auth={auth} />)
    const reporter = screen.getByRole('checkbox', {name: 'Reporter'})
    fireEvent.click(reporter)
    fireEvent.click(reporter)
    fireEvent.click(reporter)
    fireEvent.click(screen.getByRole('button', {name: '激活所选角色'}))
    expect(replaceActiveRoles).toHaveBeenCalledWith({roleIds: ['1', '3'], expectedAuthVersion: 1})
  })

  it('discards stale edits when the authorization view is refreshed', () => {
    const {rerender} = render(<RoleActivation auth={auth} />)
    fireEvent.click(screen.getByRole('checkbox', {name: 'Reporter'}))
    expect(screen.getByRole('checkbox', {name: 'Reporter'})).toBeChecked()

    vi.mocked(useRbac3Authorization).mockReturnValue({...state, activeRoles: active(2, ['2'])})
    rerender(<RoleActivation auth={auth} />)
    expect(screen.getByRole('checkbox', {name: 'Reporter'})).not.toBeChecked()
    expect(screen.getByRole('checkbox', {name: 'Editor'})).toBeChecked()
    fireEvent.click(screen.getByRole('button', {name: '激活所选角色'}))
    expect(replaceActiveRoles).toHaveBeenCalledWith({roleIds: ['2'], expectedAuthVersion: 2})
  })

  it('blocks conflicting candidates in the same application', () => {
    render(<RoleActivation auth={auth} />)
    fireEvent.click(screen.getByRole('checkbox', {name: 'Editor'}))
    expect(screen.getByRole('alert')).toHaveTextContent('所选角色在同一应用内互斥')
    expect(screen.getByRole('button', {name: '激活所选角色'})).toBeDisabled()
    expect(replaceActiveRoles).not.toHaveBeenCalled()
  })
})
