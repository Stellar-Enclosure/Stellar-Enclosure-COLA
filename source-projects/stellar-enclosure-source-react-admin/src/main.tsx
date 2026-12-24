import {mountStellarConsole} from '@stellar-enclosure/stellar-enclosure-web-shared'
import 'antd/dist/reset.css'
import {App} from './app/App'
import {appI18n} from './i18n'

mountStellarConsole(() => <App />, {
  beforeMount: () => {
    void appI18n.ensureInitialized()
  },
})
