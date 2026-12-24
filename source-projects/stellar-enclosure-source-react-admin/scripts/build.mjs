import {execFileSync} from 'node:child_process'
import {createRequire} from 'node:module'
import {dirname, resolve} from 'node:path'
import {pathToFileURL} from 'node:url'

if (process.env.PAC_SDK_DIR) {
  const tool = await import(pathToFileURL(resolve(process.env.PAC_SDK_DIR, 'scripts/permissions/build-consumer.mjs')).href)
  const result = await tool.buildConsumer()
  process.stdout.write(
    JSON.stringify({status: result.status, manifestDigest: result.manifestDigest, artifactDigest: result.artifactDigest}) + '\n',
  )
} else if (process.env.STELLAR_REQUIRE_PERMISSION_BUILD === 'true') {
  throw new Error('PAC_SDK_DIR_REQUIRED')
} else {
  const require = createRequire(resolve(process.cwd(), 'package.json'))
  execFileSync(process.execPath, [require.resolve('typescript/bin/tsc'), '-b', '--pretty', 'false'], {stdio: 'inherit'})
  execFileSync(process.execPath, [resolve(dirname(require.resolve('vite/package.json')), 'bin/vite.js'), 'build'], {stdio: 'inherit'})
}
