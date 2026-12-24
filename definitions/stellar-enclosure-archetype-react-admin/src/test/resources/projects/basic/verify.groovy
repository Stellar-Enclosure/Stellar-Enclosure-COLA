import groovy.json.JsonSlurper
import java.security.MessageDigest

def root = new File(basedir, 'project/example-admin')
assert root.isDirectory()
def json = { path -> new JsonSlurper().parse(new File(root, path)) }
def pkg = json('package.json')
def lock = json('package-lock.json')
def manifest = json('permission-manifest.config.json')
assert pkg.name == 'example-admin' && pkg.version == '0.1.0-SNAPSHOT'
assert lock.name == pkg.name && lock.version == pkg.version
assert lock.packages[''].name == pkg.name && lock.packages[''].version == pkg.version
assert pkg.scripts.lint && pkg.scripts.typecheck && pkg.scripts.test && pkg.scripts.build
assert pkg.engines.node && pkg.engines.npm
[
    'eslint.config.mjs',
    '.prettierrc.json',
    'src/env.d.ts',
    'tsconfig.app.json',
    'tsconfig.test.json',
    'Dockerfile',
    'nginx/default.conf',
    'public/config.js',
    '.gitlab-ci.yml',
    'src/test/setup.ts',
    'src/i18n/index.ts',
].each { path ->
    assert new File(root, path).isFile(): "Missing required configuration or delivery file: ${path}"
}
['tsconfig.json', 'tsconfig.app.json', 'tsconfig.test.json'].each { cfgPath ->
    def tsconfig = json(cfgPath)
    ['strict', 'noUnusedLocals', 'noUnusedParameters', 'noUncheckedIndexedAccess', 'verbatimModuleSyntax'].each { option ->
        assert tsconfig.compilerOptions[option] == true: "Required TypeScript option in ${cfgPath}: ${option}"
    }
}
assert new File(root, '.github/workflows/ci.yml').text.contains('npm run lint')
assert new File(root, '.github/workflows/ci.yml').text.contains('actions/setup-node@v5')

def expectedSdks = [
    'stellar-enclosure-web-shared'                 : '0.1.25',
    'stellar-enclosure-tianquan-jianshen-react-sdk': '0.1.19',
]
expectedSdks.each { module, expectedVersion ->
    def name = '@stellar-enclosure/' + module
    def lockEntry = lock.packages['node_modules/' + name]
    assert pkg.dependencies[name] == expectedVersion
    assert lock.packages[''].dependencies[name] == expectedVersion
    assert lockEntry.version == expectedVersion
    assert lockEntry.resolved == "https://nexus.svc.internal.egon.top/repository/npm-public/${name}/-/${module}-${expectedVersion}.tgz"
    assert lockEntry.integrity.startsWith('sha512-')
}

def dockerfile = new File(root, 'Dockerfile').getText('UTF-8')
assert dockerfile.contains('harbor.k8s.internal.egon.top/stage11-platform/nginx-unprivileged@sha256:1e31c2253d7f0ff6f02ebc801a2c9d9b7dc5ecb8046816d59e25dc822e9cf0f7')
def nginxConf = new File(root, 'nginx/default.conf').getText('UTF-8')
assert nginxConf.contains('location = /healthz') && nginxConf.contains('location = /config.js') && nginxConf.contains('location /assets/')
def runtimeConfig = new File(root, 'public/config.js').getText('UTF-8')
assert runtimeConfig.contains('window.__STELLAR_CONFIG__ = Object.freeze({})')
def indexHtml = new File(root, 'index.html').getText('UTF-8')
assert indexHtml.contains('<script src="%BASE_URL%config.js"></script>')
def gitlabCi = new File(root, '.gitlab-ci.yml').getText('UTF-8')
assert gitlabCi.contains('/templates/spa-web.yml')
assert gitlabCi.contains('7776867bc8c834f70bb431ee766c9f168995b425')
assert gitlabCi.contains('STELLAR_IMAGE: "example-admin"')
assert gitlabCi.contains('VITE_BASE_PATH: "/example-admin/"')

def mainSource = new File(root, 'src/main.tsx').getText('UTF-8')
def viteSource = new File(root, 'vite.config.ts').getText('UTF-8')
def appSource = new File(root, 'src/app/App.tsx').getText('UTF-8')
def i18nSource = new File(root, 'src/i18n/index.ts').getText('UTF-8')
def homeSource = new File(root, 'src/features/home/HomePage.tsx').getText('UTF-8')
def authSource = new File(root, 'src/app/api.ts').getText('UTF-8')
def publicEnv = new File(root, '.env.example').getText('UTF-8')
assert mainSource.contains('mountStellarConsole')
assert viteSource.contains('defineStellarViteConfig')
assert viteSource.contains('30_000') || viteSource.contains('30000')
assert appSource.contains('StellarConsoleApp')
assert i18nSource.contains('createStellarAppI18n')
assert homeSource.contains('WorkspaceList') && homeSource.contains('WorkspaceTable')
assert !homeSource.contains('home.welcome') && !homeSource.contains('subtitle=')
assert authSource.contains('createStellarApiClient')
assert authSource.contains('createPublicOAuthClient')
assert authSource.contains('oauth/callback')
assert authSource.contains('oauth/popup-callback')
assert !authSource.contains('createGatewayAuthClient')
assert publicEnv.contains('VITE_OAUTH_API_BASE_URL=https://')
assert !publicEnv.contains('VITE_OAUTH_APP_ALIAS')
assert new File(root, 'src/app/api.test.ts').isFile()
assert manifest.application.applicationCode == pkg.name && manifest.producerId == 'example-admin-web'
assert new File(root, 'src/permissions/resources.ts').text.contains("applicationCode: 'example-admin'")
assert !new File(root, 'src/permissions/resources.ts').text.contains('home.welcome')
assert new File(root, '.gitignore').isFile()
assert json('permission-toolchain.lock.json').mode == 'PINNED_COMMIT'
assert new File(root, '.github/workflows/permission-delivery.yml').getText('UTF-8').contains('${{ inputs.phase }}')
def registry = new File(root, 'src/generated/permissions.ts')
def hash = MessageDigest.getInstance('SHA-256').digest(registry.bytes).collect { String.format('%02x', it & 0xff) }.join()
assert json('.egon/codegen/state.json').artifacts[0].previousGeneratedHash == hash
