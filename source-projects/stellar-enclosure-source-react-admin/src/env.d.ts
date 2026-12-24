interface ViteTypeOptions {
  strictImportMetaEnv: unknown
}

interface ImportMetaEnv {
  readonly VITE_OAUTH_WEB_ORIGIN?: string
  readonly VITE_OAUTH_TENANT_ID?: string
  readonly VITE_OAUTH_ISSUER?: string
  readonly VITE_OAUTH_CLIENT_ID?: string
  readonly VITE_OAUTH_RESOURCE?: string
  readonly VITE_OAUTH_API_BASE_URL?: string
  readonly VITE_OAUTH_SCOPES?: string
  readonly VITE_OAUTH_AUTHORIZATION_ENDPOINT?: string
  readonly VITE_OAUTH_TOKEN_ENDPOINT?: string
  readonly VITE_OAUTH_JWKS_URI?: string
  readonly VITE_PERMISSION_NAMESPACE?: string
  readonly VITE_PERMISSION_ENVIRONMENT?: string
  readonly VITE_API_BASE_URL?: string
  readonly VITE_BASE_PATH?: string
}
