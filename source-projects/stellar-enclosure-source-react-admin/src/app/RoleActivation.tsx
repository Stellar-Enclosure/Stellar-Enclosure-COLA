import {useRbac3Authorization} from '@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk'
import {useT} from '@stellar-enclosure/stellar-enclosure-web-shared'
import {Alert, Button, Card, Checkbox, Space, Typography} from 'antd'
import {useState} from 'react'
import {applicationPageCode} from '../permissions/resources'
import type {ApplicationAuthorization} from './api'

type RoleSelection = {
  readonly source: NonNullable<ReturnType<typeof useRbac3Authorization>['activeRoles']>
  readonly ids: ReadonlySet<string>
}

export const RoleActivation = ({auth}: {readonly auth: ApplicationAuthorization}) => {
  const t = useT(applicationPageCode)
  const authorization = useRbac3Authorization()
  const activeRoles = authorization.activeRoles
  const [selection, setSelection] = useState<RoleSelection | null>(null)
  const [error, setError] = useState<'role.activationFailed' | 'role.reauthenticationFailed'>()
  const selectedIds = (draft: RoleSelection | null) => draft?.source === activeRoles
    ? draft.ids : new Set(activeRoles?.activeRoles.flatMap(value => value.rootRoleIds))
  const selected = selectedIds(selection)
  const configurationError = (authorization.candidates?.configurationErrors.length ?? 0) > 0
  const hasConflict = authorization.candidates?.applications.some(application => {
    const sets = new Set<string>()
    return application.candidates.filter(candidate => selected.has(candidate.rootRoleId)).some(candidate =>
      candidate.mutexSetIds.some(id => { if (sets.has(id)) return true; sets.add(id); return false }))
  }) ?? false
  const submit = async () => {
    if (!activeRoles) return
    setError(undefined)
    try {
      await authorization.replaceActiveRoles({roleIds: [...selected], expectedAuthVersion: activeRoles.authVersion})
    } catch {
      setError('role.activationFailed')
    }
  }
  return <Card title={t('role.title')}>
    <Typography.Paragraph type="secondary">{t('role.instructions')}</Typography.Paragraph>
    {configurationError && <Alert type="error" showIcon title={t('role.configurationError')} />}
    {hasConflict && <Alert type="error" showIcon title={t('role.conflict')} />}
    {authorization.candidates?.applications.map(application => <Card size="small" key={application.applicationId} title={application.applicationCode}>
      <Space orientation="vertical">{application.candidates.map(candidate => <Checkbox key={candidate.rootRoleId}
        disabled={!activeRoles} checked={selected.has(candidate.rootRoleId)} onChange={event => {
          const checked = event.target.checked
          if (!activeRoles) return
          setSelection(draft => {
            const ids = new Set(selectedIds(draft))
            if (checked) ids.add(candidate.rootRoleId)
            else ids.delete(candidate.rootRoleId)
            return {source: activeRoles, ids}
          })
        }}>
        {candidate.displayName}
      </Checkbox>)}</Space>
    </Card>)}
    {error && <Alert type="error" showIcon title={t(error)} />}
    {authorization.errorCode === 'STEP_UP_REQUIRED' && (auth.standaloneUrl
      ? <Button href={auth.standaloneUrl} target="_blank" rel="noopener noreferrer">{t('role.reauthenticateStandalone')}</Button>
      : <Button onClick={() => {
        void auth.login(true).catch(() => setError('role.reauthenticationFailed'))
      }}>{t('role.reauthentication')}</Button>)}
    <Button type="primary" disabled={!activeRoles || hasConflict || configurationError}
      loading={authorization.status === 'REPLACING_ACTIVE_ROLES'} onClick={() => void submit()}>{t('role.submit')}</Button>
  </Card>
}
