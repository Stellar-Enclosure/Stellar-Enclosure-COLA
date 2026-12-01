import {PageTemplate, useT} from '@stellar-enclosure/stellar-enclosure-web-shared'
import {Typography} from 'antd'
import {applicationPageCode, homeResource} from '../../permissions/resources'

export const HomePage = () => {
  const t = useT(applicationPageCode)
  return <PageTemplate title={t(homeResource.i18n.labelKey)} pageState={{loading: false, error: null, empty: false}}>
    <Typography.Paragraph>{t('home.welcome')}</Typography.Paragraph>
  </PageTemplate>
}
