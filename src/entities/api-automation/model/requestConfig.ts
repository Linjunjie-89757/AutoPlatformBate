import type { ApiAuthConfigInput, ApiRequestBodyInput, ApiRequestConfigInput } from './types'

export type ApiRequestConfigSeed = Partial<Omit<ApiRequestConfigInput, 'body' | 'authConfig'>> & {
  body?: Partial<ApiRequestBodyInput> | null
  authConfig?: Partial<ApiAuthConfigInput> | null
}

export function normalizeApiRequestConfig(
  config: ApiRequestConfigSeed | null | undefined,
  defaults: ApiRequestConfigInput,
): ApiRequestConfigInput {
  const source = config ?? {}
  const body = source.body ?? {}
  const authConfig = source.authConfig ?? {}

  return {
    ...defaults,
    ...source,
    method: String(source.method || defaults.method || 'GET').toUpperCase(),
    path: source.path ?? defaults.path,
    timeoutMs: Number(source.timeoutMs || defaults.timeoutMs),
    connectTimeoutMs: source.connectTimeoutMs ?? defaults.connectTimeoutMs ?? null,
    followRedirects: source.followRedirects ?? defaults.followRedirects ?? null,
    queryParams: Array.isArray(source.queryParams) ? source.queryParams : [...defaults.queryParams],
    headers: Array.isArray(source.headers) ? source.headers : [...defaults.headers],
    cookies: Array.isArray(source.cookies) ? source.cookies : [...defaults.cookies],
    body: {
      ...defaults.body,
      ...body,
      type: body.type || defaults.body.type,
      rawText: body.rawText ?? defaults.body.rawText ?? null,
      jsonText: body.jsonText ?? defaults.body.jsonText ?? null,
      xmlText: body.xmlText ?? defaults.body.xmlText ?? null,
      plainText: body.plainText ?? defaults.body.plainText ?? null,
      formItems: Array.isArray(body.formItems) ? body.formItems : [...defaults.body.formItems],
      contentType: body.contentType ?? defaults.body.contentType ?? null,
      fileName: body.fileName ?? defaults.body.fileName ?? null,
      fileSize: body.fileSize ?? defaults.body.fileSize ?? null,
      binaryBase64: body.binaryBase64 ?? defaults.body.binaryBase64 ?? null,
    },
    authConfig: {
      ...defaults.authConfig,
      ...authConfig,
      authType: authConfig.authType || defaults.authConfig.authType || 'NONE',
    },
    schemaFields: Array.isArray(source.schemaFields) ? source.schemaFields : [...(defaults.schemaFields ?? [])],
  }
}
