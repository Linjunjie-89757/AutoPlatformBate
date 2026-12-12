import type { ApiAssertionResult, ApiRunStepResult } from '@/entities/api-automation'

export type ApiCaseResponseBodyLanguage = 'json' | 'xml' | 'text'

export type ApiCaseAssertionResult = ApiAssertionResult & {
  assertionName?: string | null
}

export function pickPreferredRunStep(steps: ApiRunStepResult[]) {
  if (!steps.length) return null
  return steps.find((step) => step.response || step.errorMessage || step.assertionResults?.length) || steps[0]
}

export function toPrettyJson(value: unknown) {
  if (value === null || value === undefined || value === '') return ''
  if (typeof value !== 'string') {
    return JSON.stringify(value, null, 2)
  }
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch {
    return value
  }
}

export function formatResponseSize(value: unknown) {
  if (value === null || value === undefined || value === '') return '0 B'
  const text = typeof value === 'string' ? value : JSON.stringify(value)
  const bytes = new Blob([text]).size
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

export function responseAssertionName(row: ApiCaseAssertionResult) {
  return String(row.name || row.assertionName || row.type || '-')
}

export function responseAssertionSubject(row: ApiCaseAssertionResult) {
  return String(row.subject || row.type || '-')
}

export function responseAssertionCondition(row: ApiCaseAssertionResult) {
  return String(row.condition || '-')
}

export function responseAssertionResultLabel(row: ApiCaseAssertionResult) {
  if (row.success === true) return '通过'
  if (row.success === false) return '失败'
  return '未执行'
}

export function responseAssertionResultTone(row: ApiCaseAssertionResult) {
  if (row.success === true) return 'passed'
  if (row.success === false) return 'failed'
  return 'no-assertion'
}

export function isAssertionResultEmpty(row: ApiCaseAssertionResult) {
  return ![row.name, row.assertionName, row.type, row.subject, row.condition, row.expectedValue, row.actualValue, row.message].some(
    (value) => String(value ?? '').trim(),
  )
}

export function inferResponseBodyLanguage(contentType: string | null | undefined, bodyText: string): ApiCaseResponseBodyLanguage {
  if (contentType?.includes('json') || bodyText.trim().startsWith('{') || bodyText.trim().startsWith('[')) return 'json'
  if (contentType?.includes('xml') || bodyText.trim().startsWith('<')) return 'xml'
  return 'text'
}
