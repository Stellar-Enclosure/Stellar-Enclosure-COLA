import type {ComponentType} from 'react'
import {HomePage} from '../features/home/HomePage'
import {homeResource} from '../permissions/resources'

export interface FeatureRoute {
  readonly path: string
  readonly resourceKey: string
  readonly component: ComponentType
}

const featureModules = import.meta.glob<{routes: readonly FeatureRoute[]}>('../features/**/*.routes.tsx', {eager: true})
export const routes: readonly FeatureRoute[] = [
  {path: homeResource.target.route, resourceKey: homeResource.key, component: HomePage},
  ...Object.entries(featureModules).sort(([left], [right]) => left.localeCompare(right, 'en'))
    .flatMap(([, feature]) => feature.routes),
]
