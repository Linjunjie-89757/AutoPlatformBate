import type {
  ApiAiCaseGenerationOptionPayload,
  ApiAiGeneratedCaseDraft,
  ApiAuthConfigInput,
  ApiRequestAssertionConfig,
  ApiRequestConfigInput,
  ApiRequestProcessorConfig,
} from '@/entities/api-automation'

export type RequestContentTab = 'headers' | 'body' | 'params' | 'cookies' | 'auth' | 'pre' | 'post' | 'extractors' | 'tests' | 'settings' | 'cases' | 'definition'
export type BodyType = 'NONE' | 'FORM_DATA' | 'FORM_URLENCODED' | 'RAW_JSON' | 'RAW_XML' | 'RAW_TEXT' | 'BINARY'
export type RawBodyType = Extract<BodyType, 'RAW_JSON' | 'RAW_XML' | 'RAW_TEXT'>
export type ApiBodyLanguage = 'json' | 'xml' | 'text'
export type ApiCaseDrawerTab = 'detail' | 'history' | 'changes'
export type ApiCaseDetailRequestTab = 'headers' | 'body' | 'params' | 'auth' | 'pre' | 'post' | 'tests' | 'settings'
export type ApiCaseDetailResponseTab = 'body' | 'header' | 'console' | 'actualRequest' | 'assertions'
export type ApiCaseHistoryView = 'list' | 'detail'
export type ApiCaseHistoryRequestTab = 'header' | 'body'
export type ApiCaseHistoryResponseTab = 'body' | 'header' | 'console' | 'assertions'
export type BodyJsonViewMode = 'json' | 'schema'
export type DefinitionSchemaViewMode = 'schema' | 'json'
export type ApiImportInputMode = 'url' | 'file'
export type ResponseTab = 'body' | 'header' | 'cookies' | 'assertions' | 'console' | 'actualRequest'
export type ApiAiGeneratedCaseStatus = 'generating' | 'pending' | 'accepted' | 'discarded' | 'failed'
export type ApiAiCaseResultFilter = 'all' | 'pending' | 'accepted' | 'discarded'
export type ApiRequestSettingsPatch = Partial<
  Pick<ApiRequestConfigInput, 'connectTimeoutMs' | 'timeoutMs' | 'followRedirects'>
>
export type ApiRequestAuthConfig = ApiAuthConfigInput

export interface ApiRequestContentTabItem {
  label: string
  value: RequestContentTab
  count?: number
}

export interface ApiServiceOption {
  key: string
  name: string
  baseUrl: string
  isDefault?: boolean
}

export interface ApiAiCaseGenerationGroup {
  key: string
  label: string
  options: ApiAiCaseGenerationOptionPayload[]
}

export interface ApiAiGeneratedCaseResult {
  id: string
  status: ApiAiGeneratedCaseStatus
  draft: ApiAiGeneratedCaseDraft
  message?: string | null
  runResult?: string | null
  runMessage?: string | null
}

export interface AiCaseGenerationTabState {
  definitionId: number
  workspaceCode: string
  definitionName: string
  method: string
  path: string
  description: string | null
  requestConfig: ApiRequestConfigInput
  assertions: ApiRequestAssertionConfig[]
  preProcessors: ApiRequestProcessorConfig[]
  postProcessors: ApiRequestProcessorConfig[]
  results: ApiAiGeneratedCaseResult[]
  generating: boolean
  message: string
  logs: string[]
  abortController?: AbortController | null
}
