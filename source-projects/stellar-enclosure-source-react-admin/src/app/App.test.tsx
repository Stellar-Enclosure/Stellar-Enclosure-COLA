import '@testing-library/jest-dom/vitest'
import {cleanup, fireEvent, render, screen} from '@testing-library/react'
import {Rbac3ApiClient} from '@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk'
import {AuthRequestContext, createHttpClient} from '@stellar-enclosure/stellar-enclosure-web-shared'
import {useQuery, useQueryClient} from '@tanstack/react-query'
import {afterEach, beforeAll, beforeEach, describe, expect, it, vi} from 'vitest'
import {App} from './App'
import {createApplicationAuthorization} from './api'
import {initApplicationI18n} from './i18n'

vi.mock('./api', () => ({createApplicationAuthorization: vi.fn()}))
vi.mock('./AuthorizationProvider', () => ({
  AuthorizationProvider: () => {
    const queryClient = useQueryClient()
    const queryKey = ['active-user']
    const {data} = useQuery({queryKey, queryFn: async () => 'prior session', enabled: false})
    return <>
      <p>{data ?? 'No cached session'}</p>
      <button onClick={() => queryClient.setQueryData(queryKey, 'prior session')}>Set session data</button>
    </>
  },
}))

const api = createHttpClient({baseUrl: 'https://api.example.test/admin/', anonymous: true})
const completeLogin = vi.fn<ReturnType<typeof createApplicationAuthorization>['completeLogin']>()

beforeAll(() => initApplicationI18n('zh-CN'))
beforeEach(() => {
  completeLogin.mockReset()
  vi.mocked(createApplicationAuthorization).mockReturnValue({
    api, completeLogin, context: new AuthRequestContext(), authorizationClient: new Rbac3ApiClient({transport: api}),
    getFieldCatalog: vi.fn(), identity: vi.fn(), login: vi.fn(), logout: vi.fn(),
    publicHomeUrl: 'https://admin.example.test/', standaloneUrl: undefined, requiresStandaloneLogin: false,
    subscribeAuthorizationFailure: () => vi.fn(),
  })
})
afterEach(cleanup)

describe('App', () => {
  it('isolates cached query data across embedded mounts', async () => {
    completeLogin.mockResolvedValue('READY')
    const first = render(<App embedded />)
    expect(await screen.findByText('No cached session')).toBeVisible()
    fireEvent.click(screen.getByRole('button', {name: 'Set session data'}))
    expect(await screen.findByText('prior session')).toBeVisible()
    first.unmount()

    render(<App embedded />)
    expect(await screen.findByText('No cached session')).toBeVisible()
    expect(screen.queryByText('prior session')).not.toBeInTheDocument()
  })

  it('renders popup completion without mounting the console', async () => {
    completeLogin.mockResolvedValue('POPUP')
    render(<App />)
    expect(await screen.findByText('已返回授权结果，请关闭此窗口')).toBeVisible()
    expect(screen.queryByText('No cached session')).not.toBeInTheDocument()
  })

  it('offers a return link after a callback failure', async () => {
    completeLogin.mockRejectedValue(new Error('Callback rejected'))
    render(<App />)
    expect(await screen.findByText('登录未完成')).toBeVisible()
    expect(screen.getByRole('link', {name: '返回应用'})).toHaveAttribute('href', 'https://admin.example.test/')
    expect(screen.queryByText('No cached session')).not.toBeInTheDocument()
  })
})
