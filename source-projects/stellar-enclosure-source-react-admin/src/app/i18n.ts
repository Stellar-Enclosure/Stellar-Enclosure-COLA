import {initI18n} from '@stellar-enclosure/stellar-enclosure-web-shared'
import {generatedMessages} from '../generated/permissions'
import {applicationMessages} from '../permissions/resources'

export const initApplicationI18n = (lng?: string) => {
  const resources: Record<string, Record<string, Record<string, string>>> = {}
  for (const {pageCode, key, defaults} of [...applicationMessages, ...generatedMessages]) {
    for (const [locale, text] of Object.entries(defaults)) {
      const namespaces = resources[locale] ??= {}
      const translations = namespaces[pageCode] ??= {}
      translations[key] = text
    }
  }
  return initI18n({defaultNS: 'common', resources, lng})
}
