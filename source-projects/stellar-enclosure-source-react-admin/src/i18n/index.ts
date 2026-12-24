import {
  createStellarAppI18n,
  type StellarI18nCatalogs,
  type TianshuFallbackCatalog,
} from '@stellar-enclosure/stellar-enclosure-web-shared'
import manifest from '../../permission-manifest.config.json'
import {generatedMessages} from '../generated/permissions'
import {applicationMessages, applicationPageCode} from '../permissions/resources'

const allMessages = [...applicationMessages, ...generatedMessages]

const buildCatalogs = (): {
  readonly catalogs: StellarI18nCatalogs
  readonly runtimePageCodes: readonly string[]
  readonly pageFallbacks: Readonly<Record<string, TianshuFallbackCatalog>>
} => {
  const catalogs: Record<string, Record<string, Record<string, string>>> = {
    'zh-CN': {common: {}},
    'en-US': {common: {}},
  }
  const pageFallbacks: Record<string, Record<string, Record<string, string>>> = {}
  const pageCodeSet = new Set<string>(['common', applicationPageCode])

  for (const entry of allMessages) {
    pageCodeSet.add(entry.pageCode)
    const fallbackByLocale = (pageFallbacks[entry.pageCode] ??= {})
    for (const [locale, text] of Object.entries(entry.defaults)) {
      if (typeof text !== 'string') continue
      const localeBundle = (catalogs[locale] ??= {})
      const pageBundle = (localeBundle[entry.pageCode] ??= {})
      pageBundle[entry.key] = text
      const fallbackEntries = (fallbackByLocale[locale] ??= {})
      fallbackEntries[entry.key] = text
    }
  }

  return {
    catalogs,
    runtimePageCodes: [...pageCodeSet],
    pageFallbacks,
  }
}

const {catalogs, runtimePageCodes, pageFallbacks} = buildCatalogs()

export const applicationCatalogs: StellarI18nCatalogs = catalogs
export const RUNTIME_PAGE_CODES: readonly string[] = runtimePageCodes
export const PAGE_FALLBACK_CATALOGS: Readonly<Record<string, TianshuFallbackCatalog>> = pageFallbacks

export const appI18n = createStellarAppI18n({
  appCode: manifest.application.applicationCode,
  catalogs: applicationCatalogs,
  runtimePageCodes: RUNTIME_PAGE_CODES,
  defaultNS: 'common',
  autoInit: false,
})

export const initApplicationI18n = async (lng?: string): Promise<void> => {
  await appI18n.ensureInitialized()
  if (lng) {
    await appI18n.setLocale(lng)
  }
}
