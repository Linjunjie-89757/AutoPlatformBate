import type { ReportDetail, ReportShareSummary, ReportSummaryItem } from '@/entities/report'
import type { ApiAutomationReportItem, ApiRunStepResult } from '@/entities/api-automation'
import type { WebUiRunBatchSummary, WebUiRunSummary, WebUiRunStepResult } from '@/entities/web-ui-automation'

export type PageMode = 'list' | 'detail'
export type ReportTab = 'list' | 'share'
export type ReportStatus = 'success' | 'failed' | 'interrupted'

export interface SummaryCard {
  label: string
  value: string
  tone: 'default' | 'success' | 'danger' | 'warning'
}

export interface ReportRow extends Record<string, unknown> {
  id: string
  reportId: number
  taskId: number
  name: string
  trigger: string
  type: string
  typeTone: 'blue' | 'cyan' | 'purple'
  status: ReportStatus
  passRate: number | null
  steps: {
    success: number
    failed?: number
    skipped?: number
  } | null
  duration: string
  executor: string
  env: string
  workspaceCode: string
  workspaceName: string
  logSource: string
  failureSummary: string
  source: 'generic' | 'api' | 'web' | 'web-batch'
  reportKey: string | null
  webRunId: number | null
  webBatchId: number | null
  createdAt: string | null
}

export interface ReportStepView {
  id: string
  seq: number
  name: string
  status: 'pass' | 'fail' | 'skip' | 'error'
  duration: string
  method?: string | null
  url?: string | null
  requestBody?: string | null
  responseStatus?: number | null
  responseBody?: string | null
  responseDuration?: string | null
  assertions: Array<{ label: string; actual: string; success: boolean; message?: string | null }>
  errorMessage?: string | null
  locator?: string | null
  inputValue?: string | null
  screenshotUrl?: string | null
}

export interface ReportDetailView {
  id: string
  taskId: number | null
  taskName: string
  reportName: string
  result: string
  logSource: string
  workspaceCode: string
  workspaceName: string
  failureSummary: string | null
  logText: string | null
  attachments: ReportDetail['attachments']
  createdAt: string | null
  updatedAt: string | null
  passRate: number | null
  totalSteps: number | null
  successSteps: number | null
  failedSteps: number | null
  skippedSteps: number | null
  duration: string
  environment: string
  executor: string
  steps: ReportStepView[]
}

export interface ReportShareRow extends ReportShareSummary, Record<string, unknown> {}


export function formatLogSource(value: string) {
  const labels: Record<string, string> = {
    MANUAL: '手动',
    API: '接口',
    API_LOCAL_RUNNER: '本地 Runner',
    WEB: 'Web UI',
    APP: 'App',
    SYSTEM: '系统',
  }
  return labels[String(value || '').toUpperCase()] || '未知来源'
}

export function mapReportItem(item: ReportSummaryItem): ReportRow {
  const result = String(item.result || '').toUpperCase()
  return {
    id: String(item.id),
    reportId: item.id,
    taskId: item.taskId,
    name: item.reportName || '-',
    trigger: formatLogSource(item.logSource),
    type: '—',
    typeTone: 'blue',
    status: result === 'SUCCESS' ? 'success' : result === 'FAILED' ? 'failed' : 'interrupted',
    passRate: null,
    steps: null,
    duration: '—',
    executor: '—',
    env: '—',
    workspaceCode: item.workspaceCode || 'ALL',
    workspaceName: item.workspaceName || '—',
    logSource: item.logSource || 'MANUAL',
    failureSummary: item.failureSummary || '—',
    source: 'generic',
    reportKey: null,
    webRunId: null,
    webBatchId: null,
    createdAt: null,
  }
}

export function formatDurationMs(value?: number | null) {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) return '—'
  const ms = Math.max(0, Number(value))
  if (ms < 1000) return `${Math.round(ms)}ms`
  const seconds = ms / 1000
  if (seconds < 60) return `${seconds.toFixed(seconds >= 10 ? 0 : 1)}s`
  return `${Math.floor(seconds / 60)}m ${Math.round(seconds % 60)}s`
}

export function reportTypeLabel(objectType?: string | null) {
  return ({ API_CASE: '接口用例', SCENARIO: '接口场景', SUITE: '接口套件' } as Record<string, string>)[String(objectType || '').toUpperCase()] || '接口报告'
}

export async function loadEveryReportPage<T>(
  loadPage: (pageNo: number, pageSize: number) => Promise<{ items: T[]; totalPages?: number }>,
  pageSize = 100,
) {
  const first = await loadPage(1, pageSize)
  const totalPages = Math.max(1, Number(first.totalPages || 1))
  if (totalPages === 1) return first.items || []
  const remaining = await Promise.all(Array.from({ length: totalPages - 1 }, (_, index) => loadPage(index + 2, pageSize)))
  return [ ...(first.items || []), ...remaining.flatMap(page => page.items || []) ]
}

export function mapApiReportItem(item: ApiAutomationReportItem): ReportRow {
  const total = Number(item.totalCount || 0)
  const success = Number(item.successCount || 0)
  const failed = Number(item.failedCount || 0)
  const skipped = Number(item.skippedCount || 0)
  const result = String(item.result || '').toUpperCase()
  return {
    id: item.reportKey,
    reportId: item.reportId || 0,
    taskId: item.reportId || 0,
    name: item.reportName || item.objectName || '-',
    trigger: item.triggerSource || item.runOn || '接口自动化',
    type: reportTypeLabel(item.objectType),
    typeTone: item.objectType === 'SUITE' ? 'purple' : 'blue',
    status: result.includes('SUCCESS') || result.includes('PASS') ? 'success' : result.includes('FAIL') ? 'failed' : 'interrupted',
    passRate: total > 0 ? Math.round(success * 1000 / total) / 10 : null,
    steps: total > 0 ? { success, failed, skipped } : null,
    duration: formatDurationMs(item.durationMs),
    executor: item.operatorName || '—',
    env: item.environmentName || '—',
    workspaceCode: item.workspaceCode || 'ALL',
    workspaceName: item.workspaceName || item.workspaceCode || '—',
    logSource: 'API',
    failureSummary: item.failureSummary || '—',
    source: 'api',
    reportKey: item.reportKey,
    webRunId: null,
    webBatchId: null,
    createdAt: item.createdAt || null,
  }
}

export function mapWebReportItem(item: WebUiRunSummary): ReportRow {
  const total = Number(item.totalSteps || 0)
  const success = Number(item.passedSteps || 0)
  const failed = Number(item.failedSteps || 0)
  const skipped = Number(item.skippedSteps || 0)
  const result = String(item.status || '').toUpperCase()
  return {
    id: `WEB_UI_RUN:${item.id}`,
    reportId: 0,
    taskId: 0,
    name: item.caseName || `Web UI 运行 #${item.id}`,
    trigger: item.executionLocation || 'Web UI',
    type: item.batchId ? 'Web UI 套件' : 'Web UI 用例',
    typeTone: item.batchId ? 'purple' : 'cyan',
    status: result.includes('PASS') || result.includes('SUCCESS') ? 'success' : result.includes('FAIL') ? 'failed' : 'interrupted',
    passRate: total > 0 ? Math.round(success * 1000 / total) / 10 : null,
    steps: total > 0 ? { success, failed, skipped } : null,
    duration: formatDurationMs(item.durationMs),
    executor: item.operatorName || '—',
    env: item.environmentName || '—',
    workspaceCode: item.workspaceCode || 'ALL',
    workspaceName: item.workspaceName || item.workspaceCode || '—',
    logSource: 'WEB',
    failureSummary: item.failureSummary || '—',
    source: 'web',
    reportKey: null,
    webRunId: item.id,
    webBatchId: null,
    createdAt: item.createdAt || item.startedAt || null,
  }
}

export function mapWebBatchReportItem(item: WebUiRunBatchSummary): ReportRow {
  const total = Number(item.totalCases || 0)
  const success = Number(item.successCases || 0)
  const failed = Number(item.failedCases || 0)
  return {
    id: `WEB_UI_BATCH:${item.id}`,
    reportId: 0,
    taskId: 0,
    name: item.batchName || `Web UI 套件 #${item.id}`,
    trigger: item.source || 'Web UI',
    type: 'Web UI 套件',
    typeTone: 'purple',
    status: String(item.status).toUpperCase().includes('SUCCESS') ? 'success' : String(item.status).toUpperCase().includes('FAIL') ? 'failed' : 'interrupted',
    passRate: total > 0 ? Math.round(success * 1000 / total) / 10 : null,
    steps: total > 0 ? { success, failed } : null,
    duration: formatDurationMs(item.durationMs),
    executor: item.operatorName || '—',
    env: item.environmentName || '—',
    workspaceCode: item.workspaceCode || 'ALL',
    workspaceName: item.workspaceName || item.workspaceCode || '—',
    logSource: 'WEB',
    failureSummary: item.failureSummary || '—',
    source: 'web-batch',
    reportKey: null,
    webRunId: null,
    webBatchId: item.id,
    createdAt: item.createdAt || item.startedAt || null,
  }
}

export function statusLabel(status: ReportStatus) {
  if (status === 'success') return '成功'
  if (status === 'failed') return '失败'
  return '已中断'
}

export function passTone(row: ReportRow) {
  if (row.passRate === null) return 'muted'
  if (row.status === 'success') return 'success'
  if (row.status === 'failed') return row.passRate >= 80 ? 'warning' : 'danger'
  return 'danger'
}

export function reportTypeBadgeWidth(type: string) {
  if (type === 'Web UI 套件') return '76.75px'
  if (type === 'Web UI 用例') return '70.5px'
  return '58px'
}

export function reportEnvBadgeWidth(env: string) {
  return env === '预发布' ? '40.5px' : '50.5px'
}

export function formatReportColumnValue(item: ReportRow, key: string) {
  switch (key) {
    case 'taskId':
      return item.taskId
    case 'workspaceName':
      return item.workspaceName
    case 'workspaceCode':
      return item.workspaceCode
    case 'logSource':
      return item.logSource
    case 'failureSummary':
      return item.failureSummary
    default:
      return '—'
  }
}

export function reportStatusFromResult(result?: string | null): ReportStatus {
  const normalized = String(result || '').toUpperCase()
  if (normalized === 'SUCCESS') return 'success'
  if (normalized === 'FAILED') return 'failed'
  return 'interrupted'
}

export function mapApiStep(step: ApiRunStepResult): ReportStepView {
  return {
    id: String(step.id ?? step.stepOrder),
    seq: Number(step.stepOrder || 0),
    name: step.stepName || `步骤 ${step.stepOrder}`,
    status: step.success ? 'pass' : 'fail',
    duration: formatDurationMs(step.durationMs),
    method: step.request?.method,
    url: step.request?.url,
    requestBody: step.request?.body,
    responseStatus: step.response?.statusCode,
    responseBody: step.response?.body,
    responseDuration: formatDurationMs(step.durationMs),
    assertions: (step.assertionResults || []).map(assertion => ({
      label: assertion.subject || assertion.name || assertion.type || '断言',
      actual: assertion.actualValue || assertion.expectedValue || '—',
      success: Boolean(assertion.success),
      message: assertion.message,
    })),
    errorMessage: step.errorMessage,
  }
}

export function mapWebStep(step: WebUiRunStepResult): ReportStepView {
  return {
    id: String(step.id),
    seq: Number(step.sortOrder || 0),
    name: step.stepName || `步骤 ${step.sortOrder}`,
    status: step.status === 'PASSED' ? 'pass' : step.status === 'SKIPPED' ? 'skip' : step.status === 'FAILED' ? 'fail' : 'error',
    duration: formatDurationMs(step.durationMs),
    locator: step.locatorType && step.locatorValue ? `${step.locatorType}: ${step.locatorValue}` : null,
    inputValue: step.inputValueSnapshot,
    screenshotUrl: step.screenshotUrl,
    assertions: [],
    errorMessage: step.errorMessage,
  }
}

export function formatDetailDate(value?: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (part: number) => String(part).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function formatShareDate(value?: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (part: number) => String(part).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function shareExpiryLabel(value?: string | null) {
  return value ? formatShareDate(value) : '永久有效'
}

export function formatAttachmentSize(value?: number | null) {
  if (!Number.isFinite(value) || Number(value) < 0) return '—'
  const bytes = Number(value)
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}
