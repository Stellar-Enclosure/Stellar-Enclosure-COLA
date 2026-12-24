import {
  DEFAULT_WORKSPACE_PAGE_SIZE,
  DEFAULT_WORKSPACE_PAGE_SIZE_OPTIONS,
  PageTemplate,
  WorkspaceEllipsisText,
  WorkspaceList,
  WorkspaceTable,
  useTianquanSession,
  type StellarPageResult,
  type WorkspaceTableColumn,
} from '@stellar-enclosure/stellar-enclosure-web-shared'
import {useQuery} from '@tanstack/react-query'
import {Input, Select, Tag} from 'antd'
import {useMemo, useState} from 'react'
import {consoleApiClient} from '../../app/api'
import {appI18n, PAGE_FALLBACK_CATALOGS} from '../../i18n'
import {applicationPageCode} from '../../permissions/resources'

export interface ResourceCatalogRecord {
  readonly id: string
  readonly code: string
  readonly name: string
  readonly status: 'ACTIVE' | 'DISABLED'
  readonly updatedAt: string
}

export const HomePage = () => {
  const {authenticated} = useTianquanSession()
  const {t, locale} = appI18n.usePageI18n([applicationPageCode], {
    fallback: PAGE_FALLBACK_CATALOGS[applicationPageCode],
  })

  const [draftKeyword, setDraftKeyword] = useState('')
  const [draftStatus, setDraftStatus] = useState<string | undefined>(undefined)
  const [appliedKeyword, setAppliedKeyword] = useState('')
  const [appliedStatus, setAppliedStatus] = useState<string | undefined>(undefined)
  const [pageNo, setPageNo] = useState(1)
  const [pageSize, setPageSize] = useState<number>(DEFAULT_WORKSPACE_PAGE_SIZE)

  const query = useQuery({
    queryKey: ['resource-directory', locale, pageNo, pageSize, appliedKeyword, appliedStatus],
    enabled: authenticated,
    queryFn: ({signal}) =>
      consoleApiClient.get<StellarPageResult<ResourceCatalogRecord>>(
        '/resources',
        {
          pageNo,
          pageSize,
          keyword: appliedKeyword || undefined,
          status: appliedStatus,
        },
        signal,
      ),
  })

  const items = query.data?.items ?? []
  const total = query.data?.total ?? 0

  const statusLabel = useMemo(
    () => ({
      ACTIVE: t('home.statusActive', '启用'),
      DISABLED: t('home.statusDisabled', '停用'),
    }),
    [t],
  )

  const columns = useMemo<readonly WorkspaceTableColumn<ResourceCatalogRecord>[]>(
    () => [
      {
        key: 'code',
        dataIndex: 'code',
        title: t('home.columnCode', '资源编码'),
        width: 220,
        mono: true,
        sortable: true,
        sortValue: record => record.code,
      },
      {
        key: 'name',
        dataIndex: 'name',
        title: t('home.columnName', '资源名称'),
        render: (_value: unknown, record) => <WorkspaceEllipsisText value={record.name} />,
        sortable: true,
        sortValue: record => record.name,
      },
      {
        key: 'status',
        dataIndex: 'status',
        title: t('home.columnStatus', '状态'),
        width: 140,
        fieldType: 'enum',
        columnFilter: 'select',
        filterOptions: [
          {label: statusLabel.ACTIVE, value: 'ACTIVE'},
          {label: statusLabel.DISABLED, value: 'DISABLED'},
        ],
        filterValue: record => record.status,
        render: (_value: unknown, record) => (
          <Tag color={record.status === 'ACTIVE' ? 'success' : 'default'}>
            {statusLabel[record.status] ?? record.status}
          </Tag>
        ),
      },
      {
        key: 'updatedAt',
        dataIndex: 'updatedAt',
        title: t('home.columnUpdatedAt', '更新时间 (UTC)'),
        width: 220,
        mono: true,
        fieldType: 'datetime',
        sortable: true,
        sortValue: record => record.updatedAt,
      },
    ],
    [statusLabel, t],
  )

  const handleSearch = () => {
    setPageNo(1)
    setAppliedKeyword(draftKeyword.trim())
    setAppliedStatus(draftStatus)
  }

  const handleReset = () => {
    setDraftKeyword('')
    setDraftStatus(undefined)
    setAppliedKeyword('')
    setAppliedStatus(undefined)
    setPageNo(1)
  }

  return (
    <PageTemplate title={t('home.title', '资源目录')} pageState={{loading: false, error: null, empty: false}}>
      <WorkspaceList
        ariaLabel={t('home.title', '资源目录')}
        search={{
          fields: [
            {
              key: 'keyword',
              label: t('home.searchKeyword', '关键字'),
              htmlFor: 'resource-keyword-input',
              control: (
                <Input
                  id="resource-keyword-input"
                  allowClear
                  value={draftKeyword}
                  placeholder={t('home.searchKeywordPlaceholder', '输入编码或名称')}
                  onChange={event => setDraftKeyword(event.target.value)}
                  onPressEnter={handleSearch}
                />
              ),
            },
            {
              key: 'status',
              label: t('home.statusFilter', '状态'),
              htmlFor: 'resource-status-select',
              control: (
                <Select
                  id="resource-status-select"
                  allowClear
                  value={draftStatus}
                  options={[
                    {label: statusLabel.ACTIVE, value: 'ACTIVE'},
                    {label: statusLabel.DISABLED, value: 'DISABLED'},
                  ]}
                  onChange={value => setDraftStatus(value)}
                  style={{minWidth: 140}}
                />
              ),
            },
          ],
          loading: query.isFetching,
          onSearch: handleSearch,
          onReset: handleReset,
        }}
        onRefresh={() => query.refetch()}
        pageState={{
          loading: query.isLoading,
          error: query.error ?? null,
          empty: !query.isLoading && !query.error && items.length === 0,
          emptyDescription: t('home.empty', '暂无资源记录'),
          onRetry: () => {
            void query.refetch()
          },
        }}
        pagination={{
          mode: 'page',
          current: pageNo,
          pageSize,
          total,
          pageSizeOptions: DEFAULT_WORKSPACE_PAGE_SIZE_OPTIONS,
          onChange: (nextPage, nextPageSize) => {
            setPageNo(nextPage)
            setPageSize(nextPageSize)
          },
        }}
        table={<WorkspaceTable<ResourceCatalogRecord> rowKey="id" columns={columns} dataSource={items} scrollCacheKey="home-resources" />}
      />
    </PageTemplate>
  )
}
