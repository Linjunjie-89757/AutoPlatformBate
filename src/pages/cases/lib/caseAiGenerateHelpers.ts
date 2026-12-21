import type { AiGenerationTaskEventItem, AiGenerationTaskItem } from '@/entities/case-ai'
import type { CaseDirectoryNode } from '@/entities/case'

export type OutputMode = 'STREAM' | 'COMPLETE'
export type DirectoryPickerMode = 'manual' | 'document'

export interface DirectoryOption {
  value: string
  label: string
  directoryId: number | null
}

export interface DirectoryPickerNode {
  key: string
  name: string
  fullPath: string
  selectable: boolean
  children: DirectoryPickerNode[]
}

export interface AiConfigSummary {
  providerConnectionId: number | null
  providerConnectionName: string | null
  model: string | null
  promptTemplate: string | null
  supportsImageInput: boolean
  status: number | null
}

export function getEventTone(event: AiGenerationTaskEventItem) {
  const level = String(event.level || '').toUpperCase()
  if (level === 'ERROR') return 'error'
  if (level === 'WARN' || level === 'WARNING') return 'warn'
  if (level === 'SUCCESS') return 'success'
  if (event.eventType === 'CASE_REVIEWED' && event.payloadJson) {
    try {
      const status = String(JSON.parse(event.payloadJson).status || '').toUpperCase()
      if (['APPROVED', 'SUPPLEMENTED'].includes(status)) return 'success'
      if (['OPTIMIZED', 'CONFIRM_REQUIRED'].includes(status)) return 'warn'
      if (['NOT_RECOMMENDED', 'REJECTED'].includes(status)) return 'error'
    } catch {
      // Fall back to the event type when historical payload is invalid.
    }
  }
  if (['CASE_GENERATED', 'CASE_SUPPLEMENTED', 'GENERATION_COMPLETED', 'REVIEW_COMPLETED', 'FINAL_CASES_READY', 'TASK_COMPLETED', 'IMAGE_ASSETS_ACCEPTED'].includes(event.eventType)) {
    return 'success'
  }
  if (['OPTIMIZED', 'CONFIRM_REQUIRED'].some(status => event.message.includes(status))) return 'warn'
  if (['NOT_RECOMMENDED', 'REJECTED'].some(status => event.message.includes(status))) return 'error'
  return 'info'
}

export function getReviewStatusLabel(status: string | null | undefined) {
  const labels: Record<string, string> = {
    APPROVED: '通过',
    OPTIMIZED: '已优化',
    SUPPLEMENTED: '已补充',
    CONFIRM_REQUIRED: '建议确认',
    NOT_RECOMMENDED: '不推荐',
    REJECTED: '需重生成',
  }
  return labels[String(status || '').toUpperCase()] || '建议优化'
}

export function formatProcessEventMessage(event: AiGenerationTaskEventItem) {
  const index = event.itemIndex == null ? null : event.itemIndex + 1
  if (event.eventType === 'CASE_GENERATED') {
    return `生成用例 #${index ?? '-'}：${event.itemTitle || '用例'}`
  }
  if (event.eventType === 'CASE_SUPPLEMENTED') {
    return `评审补充用例 #${index ?? '-'}：${event.itemTitle || '用例'}`
  }
  if (event.eventType === 'CASE_REVIEWED') {
    let status: string | null = null
    if (event.payloadJson) {
      try {
        status = JSON.parse(event.payloadJson).status || null
      } catch {
        // Keep the generic review label when historical payload is invalid.
      }
    }
    return `评审用例 #${index ?? '-'}：${event.itemTitle || '用例'} ${getReviewStatusLabel(status)}`
  }
  return event.message
}
export function getTaskSortTimestamp(task: AiGenerationTaskItem) {
  return new Date(task.updatedAt || task.createdAt || 0).getTime()
}

export function sortTasksByRecent(tasks: AiGenerationTaskItem[]) {
  return [...tasks].sort((left, right) => getTaskSortTimestamp(right) - getTaskSortTimestamp(left))
}

export function describeAiRoleConfigIssue(config: AiConfigSummary | null, roleLabel: string) {
  if (!config) return `${roleLabel}未配置`
  if (!config.providerConnectionId && !config.providerConnectionName?.trim()) return `${roleLabel}缺少连接`
  if (!config.model?.trim()) return `${roleLabel}缺少模型`
  if (!config.promptTemplate?.trim()) return `${roleLabel}缺少提示词`
  if (config.status !== 1) return `${roleLabel}未启用`
  return ''
}

export function normalizeDirectorySegments(path: string) {
  return path
    .split(/[\\/]+/)
    .map(segment => segment.trim())
    .filter(Boolean)
}

export function normalizeDirectoryPath(path: string) {
  return normalizeDirectorySegments(path).join('/')
}

export function formatDirectoryDisplayPath(path: string) {
  return normalizeDirectorySegments(path).join(' / ')
}

export function buildDirectoryPath(basePath: string, title: string) {
  const normalizedBasePath = normalizeDirectoryPath(basePath)
  const normalizedTitle = title.trim()
  if (!normalizedBasePath) {
    return normalizedTitle
  }
  return normalizedTitle ? `${normalizedBasePath}/${normalizedTitle}` : normalizedBasePath
}

export function flattenDirectories(nodes: CaseDirectoryNode[], prefix = ''): DirectoryOption[] {
  return nodes.flatMap((node) => {
    const label = prefix ? `${prefix}/${node.name}` : node.name
    return [
      { value: label, label, directoryId: node.id },
      ...flattenDirectories(node.children ?? [], label),
    ]
  })
}

export function formatFileSize(size: number) {
  if (size < 1024) {
    return `${size} B`
  }
  if (size < 1024 * 1024) {
    return `${(size / 1024).toFixed(2)} KB`
  }
  return `${(size / (1024 * 1024)).toFixed(2)} MB`
}

export function formatTaskTime(value?: string | null) {
  if (!value) {
    return '-'
  }
  const date = new Date(value)
  if (!Number.isFinite(date.getTime())) {
    return '-'
  }
  const pad = (part: number) => String(part).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function formatEventTime(value?: string | null) {
  if (!value) {
    return '--:--:--'
  }
  const date = new Date(value)
  if (!Number.isFinite(date.getTime())) {
    return '--:--:--'
  }
  return date.toLocaleTimeString('zh-CN', {
    hour12: false,
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  })
}

export function getTaskStatusTone(status: string) {
  const toneMap: Record<string, string> = {
    PENDING: 'status-info',
    GENERATING: 'status-info',
    REVIEWING: 'status-warning',
    COMPLETED: 'status-success',
    FAILED: 'status-danger',
    CANCELED: 'status-neutral',
  }
  return toneMap[status] ?? 'status-info'
}

export function getTaskDetailActionLabel(task: AiGenerationTaskItem) {
  if (task.status === 'COMPLETED') {
    return '查看结果'
  }
  if (task.status === 'FAILED') {
    return '重试'
  }
  if (isRunningTask(task)) {
    return '恢复查看'
  }
  return '查看详情'
}

export function isRunningTask(record: AiGenerationTaskItem | null | undefined) {
  return Boolean(record && ['PENDING', 'GENERATING', 'REVIEWING'].includes(record.status))
}

export function mergeTaskEvents(
  incomingEvents: AiGenerationTaskEventItem[] | null | undefined,
  existingEvents: AiGenerationTaskEventItem[] | null | undefined,
) {
  const eventMap = new Map<number, AiGenerationTaskEventItem>()
  for (const event of existingEvents ?? []) {
    eventMap.set(event.seq, event)
  }
  for (const event of incomingEvents ?? []) {
    eventMap.set(event.seq, event)
  }
  return [...eventMap.values()].sort((left, right) => (left.seq ?? 0) - (right.seq ?? 0))
}

export function mergeTaskRecord(incoming: AiGenerationTaskItem, existing?: AiGenerationTaskItem | null) {
  if (!existing || existing.taskId !== incoming.taskId) {
    return incoming
  }
  return {
    ...incoming,
    events: mergeTaskEvents(incoming.events, existing.events),
  }
}

export function shouldRefreshForEvent(event: AiGenerationTaskEventItem) {
  return [
    'CASE_GENERATED',
    'CASE_REVIEWED',
    'CASE_SUPPLEMENTED',
    'GENERATION_COMPLETED',
    'REVIEW_COMPLETED',
    'TASK_COMPLETED',
    'TASK_FAILED',
    'TASK_CANCELED',
  ].includes(event.eventType)
}
