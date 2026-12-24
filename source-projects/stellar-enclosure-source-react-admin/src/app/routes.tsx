import {AppstoreOutlined} from '@ant-design/icons'
import {FrontendResourceRegistry} from '@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk'
import type {StellarConsolePageDescriptor} from '@stellar-enclosure/stellar-enclosure-web-shared'
import type {ComponentType} from 'react'
import {HomePage} from '../features/home/HomePage'
import {generatedMessages, generatedReferences, generatedResources} from '../generated/permissions'
import {applicationMessages, applicationResources, homeResource} from '../permissions/resources'

export interface FeatureRoute {
  readonly path: string
  readonly resourceKey: string
  readonly component: ComponentType
}

const featureModules = import.meta.glob<{routes: readonly FeatureRoute[]}>('../features/**/*.routes.tsx', {eager: true})

export const routes: readonly FeatureRoute[] = [
  {path: homeResource.target.route, resourceKey: homeResource.key, component: HomePage},
  ...Object.entries(featureModules)
    .sort(([left], [right]) => left.localeCompare(right, 'en'))
    .flatMap(([, feature]) => feature.routes),
]

export const frontendResourceRegistry = new FrontendResourceRegistry(
  [...applicationResources, ...generatedResources],
  generatedReferences,
)

const messageLookup = new Map<string, Readonly<Record<string, string>>>()
for (const entry of [...applicationMessages, ...generatedMessages]) {
  messageLookup.set(`${entry.pageCode}:${entry.key}`, entry.defaults)
}

export const CONSOLE_PAGES: readonly StellarConsolePageDescriptor[] = routes.map(route => {
  const definition = frontendResourceRegistry.definitions.find(item => item.key === route.resourceKey)
  const fallbackLabel = typeof definition?.target.label === 'string' ? definition.target.label : route.resourceKey
  const localized = definition ? messageLookup.get(`${definition.i18n.pageCode}:${definition.i18n.labelKey}`) : undefined
  const Component = route.component
  return {
    pageId: route.resourceKey,
    pageCode: route.resourceKey,
    path: route.path,
    navKey: route.resourceKey,
    labelZh: localized?.['zh-CN'] ?? fallbackLabel,
    labelEn: localized?.['en-US'] ?? localized?.['zh-CN'] ?? fallbackLabel,
    icon: <AppstoreOutlined />,
    element: <Component />,
  }
})
