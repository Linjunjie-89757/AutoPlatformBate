import { caseAiApi, type GeneratedAiCaseItem, type AiCaseCandidateItem, type AiGenerationTaskItem, type AiGenerationTaskEventItem } from '@/entities/case-ai'
import type { CaseDirectoryNode } from '@/entities/case'

export type DetailCaseRow = GeneratedAiCaseItem & {
  index: number
  adopted: boolean
  deleted: boolean
  candidate: AiCaseCandidateItem | null
}

export type DetailColumnKey =
  | 'title'
  | 'precondition'
  | 'steps'
  | 'expectedResult'
  | 'savedDirectoryName'
  | 'priority'
  | 'aiReview'
  | 'status'
  | 'manualEdited'
  | 'manualEditedByName'

export interface ColumnDefinition {
  key: DetailColumnKey
  label: string
  width?: number
  minWidth?: number
  required?: boolean
  defaultVisible?: boolean
}

export const detailColumns: ColumnDefinition[] = [
  { key: 'title', label: '用例标题', minWidth: 220, required: true, defaultVisible: true },
  { key: 'precondition', label: '前置条件', minWidth: 220, required: true, defaultVisible: true },
  { key: 'steps', label: '操作步骤', minWidth: 260, required: true, defaultVisible: true },
  { key: 'expectedResult', label: '预期结果', minWidth: 240, required: true, defaultVisible: true },
  { key: 'savedDirectoryName', label: '最终保存路径', minWidth: 180, defaultVisible: true },
  { key: 'priority', label: '优先级', width: 88, defaultVisible: true },
  { key: 'aiReview', label: 'AI评审', width: 132, defaultVisible: true },
  { key: 'status', label: '状态', width: 100, defaultVisible: true },
  { key: 'manualEdited', label: '人工修改', width: 88, defaultVisible: false },
  { key: 'manualEditedByName', label: '操作人', width: 120, defaultVisible: false },
]

export interface DirectoryOption {
  value: number | null
  label: string
}

export interface PathPickerNode {
  key: string
  id: number | null
  name: string
  fullPath: string
  selectable: boolean
  children: PathPickerNode[]
}

export function buildPathPickerChildren(nodes: CaseDirectoryNode[], prefix = ''): PathPickerNode[] {
  return nodes.map((node) => {
    const fullPath = prefix ? `${prefix} / ${node.name}` : node.name
    return {
      key: `dir:${node.id}`,
      id: node.id,
      name: node.name,
      fullPath,
      selectable: true,
      children: buildPathPickerChildren(node.children ?? [], fullPath),
    }
  })
}

export function filterPathPickerTree(nodes: PathPickerNode[], keyword: string): PathPickerNode[] {
  return nodes.reduce<PathPickerNode[]>((result, node) => {
    const children = filterPathPickerTree(node.children ?? [], keyword)
    const matched = !keyword || node.name.toLowerCase().includes(keyword) || node.fullPath.toLowerCase().includes(keyword)
    if (matched || children.length) {
      result.push({ ...node, children })
    }
    return result
  }, [])
}

export function getDefaultColumnOrder() {
  const required = detailColumns.filter(column => column.required).map(column => column.key)
  const optional = detailColumns.filter(column => !column.required).map(column => column.key)
  return [...required, ...optional]
}

export function normalizeColumnOrder(nextOrder?: DetailColumnKey[]) {
  const requiredKeys = detailColumns.filter(column => column.required).map(column => column.key)
  const optionalKeys = detailColumns.filter(column => !column.required).map(column => column.key)
  const preferredOptionalOrder = (nextOrder ?? []).filter(key => optionalKeys.includes(key))
  const remainingOptionalKeys = optionalKeys.filter(key => !preferredOptionalOrder.includes(key))
  return [...requiredKeys, ...preferredOptionalOrder, ...remainingOptionalKeys]
}

export function buildDefaultColumnVisibility() {
  return detailColumns.reduce<Partial<Record<DetailColumnKey, boolean>>>((result, column) => {
    result[column.key] = column.required ? true : Boolean(column.defaultVisible)
    return result
  }, {})
}

export function isColumnKey(key: string): key is DetailColumnKey {
  return detailColumns.some(column => column.key === key)
}

export function formatDateTime(value?: string | null) {
  if (!value) {
    return '-'
  }
  return new Date(value).toLocaleString('zh-CN', { hour12: false })
}

export function formatFigmaDateTime(value?: string | null) {
  if (!value) {
    return '-'
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  const pad = (part: number) => String(part).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function formatTime(value?: string | null) {
  if (!value) {
    return '--:--:--'
  }
  return new Date(value).toLocaleTimeString('zh-CN', { hour12: false })
}

export function formatCaseCellText(value?: string | null) {
  return value?.trim() || '-'
}

export function formatAiDisplayText(value?: string | null) {
  const normalized = value?.trim()
  if (!normalized) {
    return '-'
  }
  return normalized.replace(/\b(?:caseIndex|itemIndex|Index|Case)\s*[:#=]?\s*(\d+)\b/gi, (_matched, indexText) => {
    const parsed = Number.parseInt(indexText, 10)
    return `第 ${Number.isFinite(parsed) ? parsed + 1 : 1} 条`
  })
}

export function getStatusLabel(status: string) {
  const map: Record<string, string> = {
    PENDING: '需求解析中',
    GENERATING: '生成中',
    REVIEWING: '评审中',
    COMPLETED: '已完成',
    FAILED: '失败',
    CANCELED: '已取消',
  }
  return map[status] || status
}

export function getTaskStatusClass(status: string) {
  if (status === 'COMPLETED') {
    return 'is-completed'
  }
  if (status === 'FAILED' || status === 'CANCELED') {
    return 'is-failed'
  }
  return 'is-running'
}

export function getOutputModeLabel(outputMode?: string | null) {
  return outputMode === 'STREAM' ? '实时流式输出' : '完整输出'
}

export function formatModelDisplay(provider?: string | null, model?: string | null) {
  const parts = [provider, model].filter(Boolean)
  return parts.length ? parts.join(' / ') : '-'
}

export function shouldExpandOutputByDefault(status?: string | null) {
  return status !== 'COMPLETED'
}

export function getOutputEventClass(level?: string | null) {
  if (level === 'ERROR') {
    return 'is-error'
  }
  if (level === 'WARN') {
    return 'is-warn'
  }
  if (level === 'SUCCESS') {
    return 'is-success'
  }
  return 'is-info'
}

export function getFailureStageLabel(record: AiGenerationTaskItem | null | undefined) {
  if (!record) {
    return '当前阶段'
  }
  const labelMap: Record<number, string> = {
    1: '任务创建',
    2: 'AI 生成用例',
    3: 'AI 自动评审',
    4: '任务完成',
  }
  return labelMap[record.currentStep ?? 0] || '当前阶段'
}

export function getFailureSuggestions(record: AiGenerationTaskItem | null | undefined) {
  const list = [
    '先检查 AI 配置页里的生成模型和评审模型是否可用。',
    '如果需求过长，请返回 AI 用例生成页，精简需求描述后重新发起。',
    '如果是模型波动，可返回 AI 用例生成页重新发起。',
  ]
  if (record?.cancelRequested) {
    return ['当前任务已标记为取消，确认不需要继续生成后可关闭此记录。']
  }
  return list
}

export function formatOutputEventMessage(event: AiGenerationTaskEventItem) {
  const message = formatAiDisplayText(event.message)
  if (event.itemTitle && event.itemIndex !== null && !message.includes(event.itemTitle)) {
    return message.replace(/^第\s*(\d+)\s*条/, `第 $1 条：${event.itemTitle}`)
  }
  return message
}

export function getEffectiveReviewStatus(row: DetailCaseRow | null | undefined) {
  return row?.candidate ? (row.candidate.reviewStatus || 'PENDING') : (row?.aiReviewStatus || 'PENDING')
}

export function getFigmaReviewReason(row: DetailCaseRow) {
  return row.candidate?.reviewReason?.trim()
    || row.reviewComment?.trim()
    || row.aiReviewSummary?.trim()
    || ''
}

export function getDisplayCaseType(row: DetailCaseRow) {
  const map: Record<string, string> = {
    FUNCTION: '功能',
    REGRESSION: '回归',
    EXCEPTION: '异常',
    SECURITY: '安全',
    PERFORMANCE: '性能',
    BOUNDARY: '边界',
  }
  const type = row.caseType?.trim()
  return (type && (map[type] || type)) || '功能'
}

export function getCaseTypeClass(row: DetailCaseRow) {
  const type = getDisplayCaseType(row)
  if (/异常/.test(type)) {
    return 'type-warning'
  }
  if (/边界/.test(type)) {
    return 'type-cyan'
  }
  if (/安全/.test(type)) {
    return 'type-purple'
  }
  if (/性能|非功能/.test(type)) {
    return 'type-success'
  }
  if (/正常|功能|状态迁移/.test(type)) {
    return 'type-primary'
  }
  return 'type-neutral'
}

export function getFigmaCaseSteps(row: DetailCaseRow) {
  return splitCaseSteps(row.steps).slice(0, 4)
}

export function getFigmaOptimizationReason(row: DetailCaseRow) {
  const optimizationReason = row.optimizationReason?.trim()
    || row.candidate?.suggestedCase?.optimizationReason?.trim()
    || ''
  const reviewReason = getFigmaReviewReason(row)
  if (!optimizationReason || optimizationReason.replace(/\s+/g, ' ') === reviewReason.replace(/\s+/g, ' ')) {
    return ''
  }
  return optimizationReason
}

export function getDrawerSuggestedCase(row: DetailCaseRow | null | undefined): GeneratedAiCaseItem | null {
  return row?.candidate?.suggestedCase || null
}

export function getDrawerCurrentCase(row: DetailCaseRow | null | undefined): GeneratedAiCaseItem | null {
  if (!row) {
    return null
  }
  return row.candidate?.currentCase || row
}

export function getDrawerCaseSteps(caseItem: GeneratedAiCaseItem | null | undefined) {
  return splitCaseSteps(caseItem?.steps)
}

export function splitCaseSteps(value: string | null | undefined) {
  const normalized = value?.trim()
  if (!normalized) {
    return ['暂无步骤']
  }

  return normalized
    .split(/\r?\n|[；;]/)
    .flatMap(item => item.split(/\s+(?=\d+[.、)](?:\s|$))/))
    .map(item => item.replace(/^\s*\d+[.、)](?:\s+)?/, '').trim())
    .filter(Boolean)
}

export function hasDrawerSuggestion(row: DetailCaseRow | null | undefined) {
  return Boolean(getDrawerSuggestedCase(row))
}

export function isCandidateSuggestionApplied(row: DetailCaseRow | null | undefined) {
  return row?.candidate?.humanDecision === 'APPLIED_SUGGESTION'
}

export function isCandidateOriginalKept(row: DetailCaseRow | null | undefined) {
  return row?.candidate?.humanDecision === 'KEEP_ORIGINAL'
}

export function getAiSourceLabel(row: DetailCaseRow | null | undefined) {
  const source = row?.aiSource || 'INITIAL'
  const map: Record<string, string> = {
    INITIAL: '初始生成',
    REVIEW_OPTIMIZED: '评审优化',
    REVIEW_SUPPLEMENTED: '评审补充',
  }
  return map[source] || source
}

export function isReviewSupplement(row: DetailCaseRow | null | undefined) {
  return row?.aiSource === 'REVIEW_SUPPLEMENTED' || row?.candidate?.origin === 'REVIEW_SUPPLEMENTED'
}

export function getDefaultDirectoryPath(record: AiGenerationTaskItem | null | undefined) {
  if (!record?.directoryName) {
    return '未设置默认路径'
  }
  const workspaceLabel = record.workspaceName || record.workspaceCode
  return workspaceLabel ? `${workspaceLabel} / ${record.directoryName}` : record.directoryName
}

export function escapeHtml(value: string) {
  return value
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

export function isRunningRecord(record: AiGenerationTaskItem | null | undefined) {
  return Boolean(record && ['PENDING', 'GENERATING', 'REVIEWING'].includes(record.status))
}

export function shouldRefreshForEvent(event: AiGenerationTaskEventItem) {
  return [
    'CASE_GENERATED',
    'CASE_REVIEWED',
    'REVIEW_RETRY_STARTED',
    'GENERATION_COMPLETED',
    'TASK_COMPLETED',
    'TASK_FAILED',
    'TASK_CANCELED',
  ].includes(event.eventType)
}

export function isOutputLogAtBottom(element: HTMLElement) {
  return element.scrollHeight - element.scrollTop - element.clientHeight <= 24
}

export function flattenDirectories(nodes: CaseDirectoryNode[], prefix = ''): DirectoryOption[] {
  return nodes.flatMap((node) => {
    const label = prefix ? `${prefix} / ${node.name}` : node.name
    return [
      { value: node.id, label },
      ...flattenDirectories(node.children ?? [], label),
    ]
  })
}

export function adoptCaseRow(record: AiGenerationTaskItem, row: DetailCaseRow, directoryId: number) {
  return row.candidate
    ? caseAiApi.adoptCandidate(record.workspaceCode, record.taskId, row.candidate.candidateCaseId, directoryId)
    : caseAiApi.adoptCase(record.workspaceCode, record.taskId, row.index, directoryId)
}

export function getRestoreActionLabel(row: DetailCaseRow) {
  return row.adopted ? '恢复为已采纳' : '恢复为待采纳'
}
