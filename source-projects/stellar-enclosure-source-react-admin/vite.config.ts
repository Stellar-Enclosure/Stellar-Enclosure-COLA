import {resolve} from 'node:path'
import {pathToFileURL} from 'node:url'
import react from '@vitejs/plugin-react'
import {defineStellarViteConfig} from '@stellar-enclosure/stellar-enclosure-web-shared/vite-plugin'
import {defineConfig, mergeConfig} from 'vitest/config'

const baseConfig = defineStellarViteConfig({
  appCode: 'react-admin',
  defaultBasePath: '/',
  port: 18160,
  reactPlugin: react(),
  setupFiles: './src/test/setup.ts',
})

export default defineConfig(async env => {
  const permissionPlugins: import('vite').PluginOption[] = []
  if (
    env.command === 'build' &&
    (process.env.PAC_SDK_DIR || process.env.PAC_BUILD_EVIDENCE_FILE || process.env.STELLAR_REQUIRE_PERMISSION_BUILD === 'true')
  ) {
    if (!process.env.PAC_SDK_DIR) throw new Error('PAC_SDK_DIR_REQUIRED')
    const plugin = await import(pathToFileURL(resolve(process.env.PAC_SDK_DIR, 'scripts/permissions/consumer-vite-plugin.mjs')).href)
    permissionPlugins.push(plugin.permissionBuildPlugin())
  }
  return mergeConfig(baseConfig(env), {
    plugins: permissionPlugins,
    test: {
      testTimeout: 30_000,
      include: ['src/**/*.{test,spec}.{ts,tsx}'],
      server: {
        deps: {
          inline: [
            '@stellar-enclosure/stellar-enclosure-web-shared',
            '@stellar-enclosure/stellar-enclosure-tianquan-jianshen-react-sdk',
          ],
        },
      },
    },
  })
})
