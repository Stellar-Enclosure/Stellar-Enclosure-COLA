import {
  bridgeOk,
  resetTianquanSessionForTest,
  TIANSHU_LOCALE_STORAGE_KEY,
  writePlatformLocale,
  type AppCatalogUpdate,
  type StellarTianquanAuthBridge,
  type TianshuLocaleHost,
  type WorkbenchHost,
  type WorkbenchPort,
} from '@stellar-enclosure/stellar-enclosure-web-shared'
import {act, cleanup, fireEvent, render, screen, waitFor} from '@testing-library/react'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import manifest from '../../permission-manifest.config.json'
import {appI18n} from '../i18n'
import {App} from './App'
import {CONSOLE_PAGES} from './routes'

interface TestWujieWindow extends Window {
  __STELLAR_TIANQUAN_AUTH__?: StellarTianquanAuthBridge
  $wujie?: {
    props?: {
      embedded?: boolean
      workbenchHost?: WorkbenchHost
      tianshuLocaleHost?: TianshuLocaleHost
    }
  }
}

interface RecordedCall {
  readonly url: string
  readonly method: string
  readonly acceptLanguage: string | null
}

const createFetchMock = (recorded: RecordedCall[], firstItemName = '订单网关策略') =>
  vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = typeof input === 'string' ? input : input.toString()
    const method = (init?.method ?? 'GET').toUpperCase()
    const headers = new Headers(init?.headers)
    const acceptLanguage = headers.get('Accept-Language')
    recorded.push({url, method, acceptLanguage})

    const jsonResponse = (data: unknown, status = 200) =>
      new Response(
        JSON.stringify({
          success: true,
          code: status,
          message: acceptLanguage === 'en-US' ? 'Success' : '操作成功',
          data,
        }),
        {status, headers: {'Content-Type': 'application/json'}},
      )

    if (url.startsWith('/tianquan/api/v1/tianquan/me/permissions')) {
      return jsonResponse({
        tenantId: 1,
        tenantCode: 'control',
        superAdmin: false,
        username: 'console-ops',
        realName: '控制台运营员',
        subscribedApps: [manifest.application.applicationCode],
        pageCodes: CONSOLE_PAGES.map(page => page.pageCode ?? page.pageId),
        actionCodes: [],
      })
    }

    if (url.startsWith('/tianshu/api/v1/tianshu/i18n/runtime/pages')) {
      const parsed = new URL(url, 'http://localhost')
      const reqLocale = parsed.searchParams.get('locale') || 'zh-CN'
      return jsonResponse({
        locale: reqLocale,
        defaultLocale: 'zh-CN',
        pages: {},
        elements: {},
      })
    }

    if (url.includes('/api/v1/resources')) {
      const parsed = new URL(url, 'http://localhost')
      const keyword = parsed.searchParams.get('keyword')
      const allItems = [
        {
          id: '1001',
          code: 'app.resource.gateway-policy',
          name: acceptLanguage === 'en-US' ? 'Order Gateway Policy' : firstItemName,
          status: 'ACTIVE',
          updatedAt: '2026-12-20T08:30:00Z',
        },
      ]
      const filtered = keyword ? allItems.filter(item => item.code.includes(keyword) || item.name.includes(keyword)) : allItems
      return jsonResponse({
        items: filtered,
        total: filtered.length,
        pageNo: 1,
        pageSize: 50,
      })
    }

    return jsonResponse({})
  })

describe('Unified StellarConsoleApp', () => {
  let recordedCalls: RecordedCall[]

  beforeEach(async () => {
    recordedCalls = []
    window.localStorage.clear()
    window.localStorage.setItem(TIANSHU_LOCALE_STORAGE_KEY, 'zh-CN')
    delete (window as TestWujieWindow).$wujie
    delete (window as TestWujieWindow).__STELLAR_TIANQUAN_AUTH__
    resetTianquanSessionForTest()
    appI18n.resetForTest()
    vi.stubGlobal('fetch', createFetchMock(recordedCalls))
    await appI18n.ensureInitialized()
  })

  afterEach(() => {
    cleanup()
    delete (window as TestWujieWindow).$wujie
    delete (window as TestWujieWindow).__STELLAR_TIANQUAN_AUTH__
    vi.unstubAllGlobals()
  })

  it('renders standalone WorkspaceList and WorkspaceTable and switches zh-CN / en-US locale via tianshuLocaleHost', async () => {
    let currentHostLocale = 'zh-CN'
    let connectedChangeLocale: ((locale: string) => Promise<boolean>) | undefined
    const localeHost: TianshuLocaleHost = {
      getPreferredLocale: () => currentHostLocale,
      connect: ({changeLocale}) => {
        connectedChangeLocale = async (next: string) => {
          currentHostLocale = next
          return changeLocale(next)
        }
        return () => undefined
      },
    }
    ;(window as TestWujieWindow).$wujie = {props: {tianshuLocaleHost: localeHost}}
    window.history.pushState({}, '', '/home')

    render(<App queryRetry={false} />)

    await waitFor(() => {
      expect(screen.getByText('订单网关策略')).toBeInTheDocument()
      expect(screen.getByText('app.resource.gateway-policy')).toBeInTheDocument()
    })
    expect(screen.queryByText(/欢迎使用/)).not.toBeInTheDocument()

    expect(
      recordedCalls.some(call => call.url.includes('/api/v1/resources') && call.acceptLanguage === 'zh-CN'),
    ).toBe(true)

    expect(connectedChangeLocale).toBeTypeOf('function')
    await act(async () => {
      await connectedChangeLocale?.('en-US')
    })

    await waitFor(() => {
      expect(screen.getByText('Order Gateway Policy')).toBeInTheDocument()
      expect(screen.getAllByText('Resource Directory').length).toBeGreaterThan(0)
    })
    expect(
      recordedCalls.some(call => call.url.includes('/api/v1/resources') && call.acceptLanguage === 'en-US'),
    ).toBe(true)

    currentHostLocale = 'zh-CN'
    await act(async () => {
      writePlatformLocale('zh-CN')
    })
    await waitFor(() => {
      expect(screen.getByText('订单网关策略')).toBeInTheDocument()
    })
  })

  it('registers page catalog and handles show, NOT_FOUND, checkLeave, and close in Wujie EmbeddedWorkbench mode', async () => {
    let attachedPort: WorkbenchPort | undefined
    const catalogUpdates: AppCatalogUpdate[] = []

    const workbenchHost: WorkbenchHost = {
      attach: port => {
        attachedPort = port
        return bridgeOk()
      },
      reportCatalog: update => {
        catalogUpdates.push(update)
        return bridgeOk()
      },
      requestNavigation: () => bridgeOk(),
    }

    ;(window as TestWujieWindow).__STELLAR_TIANQUAN_AUTH__ = {
      getAccessToken: () => 'portal-bridge-jwt',
      ensureFreshAccessToken: async () => 'portal-bridge-jwt',
      getTenantCode: () => 'control',
    }
    ;(window as TestWujieWindow).$wujie = {
      props: {embedded: true, workbenchHost},
    }
    window.history.pushState({}, '', '/')

    render(<App workbenchHost={workbenchHost} queryRetry={false} />)

    await waitFor(() => {
      const readyCatalog = catalogUpdates.find(update => update.status === 'ready')
      expect(readyCatalog).toBeDefined()
      expect(readyCatalog?.pages.map(page => page.pattern)).toContain('/home')
    })

    expect(attachedPort).toBeDefined()
    expect(screen.queryByTestId(`${manifest.application.applicationCode}-lang-toggle`)).toBeNull()

    await act(async () => {
      const result = await attachedPort!.present({
        mode: 'show',
        navigationId: 1,
        tabKey: 'tab-home',
        target: {path: '/home', search: ''},
        signal: new AbortController().signal,
      })
      expect(result).toEqual({ok: true})
    })

    await waitFor(() => {
      expect(screen.getByText('订单网关策略')).toBeInTheDocument()
    })

    const keywordInput = screen.getByLabelText(/关键字/)
    fireEvent.change(keywordInput, {target: {value: 'missing-key'}})
    fireEvent.keyDown(keywordInput, {key: 'Enter', code: 'Enter', charCode: 13})
    await waitFor(() => {
      expect(screen.getByText('暂无资源记录')).toBeInTheDocument()
    })

    const missingResult = await attachedPort!.present({
      mode: 'show',
      navigationId: 2,
      tabKey: 'tab-unknown',
      target: {path: '/unknown-route', search: ''},
      signal: new AbortController().signal,
    })
    expect(missingResult).toEqual({ok: false, code: 'NOT_FOUND'})

    const leaveCheck = attachedPort!.checkLeave({reason: 'close', tabKey: 'tab-home'})
    expect(leaveCheck.ok).toBe(true)
    if (leaveCheck.ok) {
      await act(async () => {
        const closed = await attachedPort!.present({
          mode: 'close',
          navigationId: 3,
          tabKey: 'tab-home',
          guardRevision: leaveCheck.guardRevision,
          signal: new AbortController().signal,
        })
        expect(closed).toEqual({ok: true})
      })
    }
  })

  it('isolates QueryClient cache across unmount and remount', async () => {
    window.history.pushState({}, '', '/home')
    const first = render(<App queryRetry={false} />)
    await waitFor(() => {
      expect(screen.getByText('订单网关策略')).toBeInTheDocument()
    })
    first.unmount()

    vi.stubGlobal('fetch', createFetchMock(recordedCalls, '新会话网关策略'))
    render(<App queryRetry={false} />)
    await waitFor(() => {
      expect(screen.getByText('新会话网关策略')).toBeInTheDocument()
    })
    expect(screen.queryByText('订单网关策略')).not.toBeInTheDocument()
  })
})
