<script setup lang="ts">
import { ChevronDown as AppSelectChevron } from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Camera,
  CheckCircle,
  ChevronDown,
  ChevronLeft,
  CirclePlus,
  Globe2,
  MousePointer,
  Play,
  Plus as LucidePlus,
  RotateCcw,
  Save,
  SkipForward,
  Sparkles,
  Timer,
  Type as LucideType,
  Variable,
} from '@lucide/vue'
import { ElMessage } from 'element-plus'

import { configApi, type ParamSetItem } from '@/entities/config'
import {
  findMatchingWebUiElementForRecordedStep,
  requiresInput,
  requiresLocator,
  listAllWebUiElements,
  toWebUiCaseStepFromRecordedStep,
  webUiAutomationApi,
  WEB_UI_BROWSER_OPTIONS,
  WEB_UI_SCREENSHOT_POLICY_OPTIONS,
  type SaveWebUiCasePayload,
  type WebUiBrowserType,
  type WebUiCaseDetail,
  type WebUiElementItem,
  type WebUiEnvironmentItem,
  type WebUiCaseStatus,
  type WebUiCaseStepItem,
  type LocalRunnerTaskDetailResponse,
  type WebUiLocatorContextPathItem,
  type WebUiLocatorType,
  type WebUiRunDetail,
  type WebUiRunRequest,
  type WebUiRunResponse,
  type WebUiRunSummary,
  type WebUiScreenshotPolicy,
  type WebUiStepType,
} from '@/entities/web-ui-automation'
import { confirmDelete } from '@/shared/ui'
import {
  buildRecordedCaseAutoRematchMessage,
  WEB_UI_RECORDED_CASE_AUTO_REMATCH_QUERY,
  WEB_UI_RECORDED_CASE_COLLECT_RETURN_ORIGIN,
} from '@/entities/web-ui-automation/lib/collectTask'
import {
  buildWebUiRecordingDraftStorageKey,
  createWebUiRecordingDraft,
  parseWebUiRecordingDraft,
  shouldRestoreWebUiRecordingDraft,
  type WebUiRecordingDraftPayload,
} from '@/entities/web-ui-automation/lib/recordingDraft'
import { createRecordingDraftPersistence } from '@/entities/web-ui-automation/lib/recordingDraftPersistence'
import {
  buildRecordingReplayDiagnostics,
} from '@/entities/web-ui-automation/lib/recordingReplayDiagnostics'
import { buildRecordingAssertionDraft } from '@/entities/web-ui-automation/lib/recordingAssertions'
import {
  artifactFileIdFromInputValue,
  bindRecordedWebUiFileUploadArtifact,
  buildWebUiFileUploadArtifactBindingsFromSteps,
  buildWebUiFileUploadArtifactRefs,
  cloneWebUiFileUploadArtifactBindings,
  findFirstWebUiFileUploadReplayIssue,
  getWebUiSavedFileUploadArtifactBinding,
  getWebUiFileUploadReplayIssue,
  hasUnsavedWebUiFileUploadArtifactChanges,
  normalizeWebUiFileUploadArtifactBindings,
  type RecordedWebUiFileUploadArtifactBindResult,
  type RecordedWebUiFileUploadArtifactBindStatus,
  type WebUiFileUploadArtifactBindingWithTimestamp,
  type WebUiFileUploadArtifactStep,
} from '@/entities/web-ui-automation/lib/fileUploadArtifacts'
import { useStepListSelection } from '@/entities/web-ui-automation/lib/useStepListSelection'
import { getRequestErrorMessage } from '@/shared/api/error'
import AppButton from '@/shared/ui/app-button/AppButton.vue'
import AppEmptyState from '@/shared/ui/app-empty-state/AppEmptyState.vue'
import AppLoadingState from '@/shared/ui/app-loading-state/AppLoadingState.vue'
import {
  openLocalRunnerPage,
  startLocalRunnerRecording,
  startLocalRunnerTaskPolling,
  type LocalRunnerRecordedStep,
  type LocalRunnerRecordingResult,
} from '@/entities/web-ui-automation/lib/localRunnerClient'
import WebUiCaseStepListPanel, { type WebUiCaseStepListItem } from './WebUiCaseStepListPanel.vue'
import WebUiElementPickerDialog from './WebUiElementPickerDialog.vue'
import { useWebUiRecordingStatus } from './useWebUiRecordingStatus'

type RecordingElementMatchStatus = 'MATCHED' | 'CANDIDATE'
type CollectTaskReturnSource = typeof WEB_UI_RECORDED_CASE_COLLECT_RETURN_ORIGIN | null
type UploadArtifactBinding = WebUiFileUploadArtifactBindingWithTimestamp
type WebUiCaseDetailTab = 'steps' | 'info' | 'settings'
type FigmaStepSuggestionKey = 'rename' | 'assert' | 'duplicate'

interface FigmaStepSuggestion {
  key: FigmaStepSuggestionKey
  tone: 'purple' | 'cyan' | 'warning'
  tag: string
  target: string
  message: string
  reason: string
}

interface EditableStep {
  id?: number | null
  name: string
  type: WebUiStepType
  elementId: number | null
  elementName: string | null
  locatorType: WebUiLocatorType | null
  locatorValue: string
  framePath: WebUiLocatorContextPathItem[] | null
  shadowPath: WebUiLocatorContextPathItem[] | null
  inputValue: string
  timeoutMs: number | null
  continueOnFailure: boolean
  screenshotPolicy: WebUiScreenshotPolicy
  enabled: boolean
  sortOrder: number
  recordingElementMatchStatus?: RecordingElementMatchStatus | null
  recordingElementCandidateName?: string | null
  recordedUploadArtifactStatus?: RecordedWebUiFileUploadArtifactBindStatus | null
  recordedUploadArtifactMessage?: string | null
}

interface CaseForm {
  name: string
  moduleName: string
  description: string
  baseUrl: string
  browserType: WebUiBrowserType
  headless: boolean
  defaultTimeoutMs: number
  status: WebUiCaseStatus
  steps: EditableStep[]
}

const props = withDefaults(
  defineProps<{
    workspaceCode: string
    workspaceReady?: boolean
    canEdit?: boolean
    canExecute?: boolean
  }>(),
  {
    workspaceReady: true,
    canEdit: true,
    canExecute: true,
  },
)

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const running = ref(false)
const localRunning = ref(false)
const recordingOpening = ref(false)
const recordingCapturing = ref(false)
const recordingCandidateRematching = ref(false)
const recordingStarting = ref(false)





const recordingReplayRepairDirty = ref(false)
const recordingDraftMessage = ref('')
const recordingDraftActive = ref(false)
const appliedRecordingRecorderId = ref<string | null>(null)
const appliedRecordingStepCount = ref(0)
const lastCollectTaskId = ref<number | null>(null)
const lastCollectTaskReturnSource = ref<CollectTaskReturnSource>(null)
const currentCaseUpdatedAt = ref<string | null>(null)
const savedCaseStepCount = ref(0)
const savedFileUploadSteps = ref<WebUiFileUploadArtifactStep[]>([])
const lastRecordingPageUrl = ref<string | null>(null)
const localRunnerTask = ref<LocalRunnerTaskDetailResponse | null>(null)
const localRunnerFormalRunId = ref<number | null>(null)
const localRunnerRunDetail = ref<WebUiRunDetail | null>(null)
const recordingReplayRunId = ref<string | null>(null)
const errorMessage = ref('')
const selectedStepIndex = ref(0)
const selectedStepIndexes = ref<number[]>([])
const detailActiveTab = ref<WebUiCaseDetailTab>('steps')
// Retry count and case-level screenshot policy are not exposed by the case API yet.
const caseRetryCount = ref(2)
const caseScreenshotPolicy = ref<WebUiScreenshotPolicy>('ON_FAILURE')
const caseVariableSetId = ref(0)
const quickRunEnvironmentId = ref(0)
const runEnvironments = ref<WebUiEnvironmentItem[]>([])
const runVariableSets = ref<ParamSetItem[]>([])
const loadingRunOptions = ref(false)
const latestRunSummary = ref<WebUiRunSummary | null>(null)
const latestRunResult = ref<WebUiRunResponse | null>(null)
const latestRunCompletedAt = ref<string | null>(null)
const figmaAiSuggestionsVisible = ref(true)
const figmaAiSuggestionsExpanded = ref(false)
const handledFigmaAiSuggestionKeys = ref<string[]>([])
const draggingStepIndex = ref<number | null>(null)
const form = ref<CaseForm>(createEmptyForm())
const uploadArtifactBindings = ref<Record<string, UploadArtifactBinding>>({})
const stepListSelection = useStepListSelection({
  getSteps: () => form.value.steps,
  selectedIndex: selectedStepIndex,
  selectedIndexes: selectedStepIndexes,
  draggingIndex: draggingStepIndex,
})
const uploadRepairPanelRef = ref<HTMLElement | null>(null)
const stepLocatorSectionRef = ref<HTMLElement | null>(null)
const stepActionSectionRef = ref<HTMLElement | null>(null)
const stepAdvancedSectionRef = ref<HTMLElement | null>(null)
const elementPickerVisible = ref(false)
let localRunnerTaskTimer: ReturnType<typeof window.setTimeout> | null = null
let uploadRepairFocusTimer: ReturnType<typeof window.setTimeout> | null = null
let recordingReplayRepairFocusTimer: ReturnType<typeof window.setTimeout> | null = null
let runOptionsRequestSeq = 0
let suppressRecordingDraftPersist = false
let autoRecordingLaunchKey = ''

const recordingDraftPersistence = createRecordingDraftPersistence({
  getKey: getRecordingDraftStorageKey,
  getStorage: () => typeof window === 'undefined' ? null : window.localStorage,
  readPreviousDraft: readRecordingDraft,
  createDraft: previousDraft => createWebUiRecordingDraft({
    workspaceCode: props.workspaceCode,
    caseId: caseId.value as number,
    caseUpdatedAt: currentCaseUpdatedAt.value,
    savedStepCount: savedCaseStepCount.value,
    draftStepCount: form.value.steps.length,
    recorderId: appliedRecordingRecorderId.value,
    recordedStepCount: appliedRecordingStepCount.value,
    form: cloneCaseFormForRecordingDraft(form.value),
    uploadArtifactBindings: cloneWebUiFileUploadArtifactBindings(uploadArtifactBindings.value),
    previousDraft,
  }),
  isActive: () => recordingDraftActive.value,
  isSuppressed: () => suppressRecordingDraftPersist,
  onPersisted: () => {
    recordingDraftActive.value = true
    recordingDraftMessage.value = `录制草稿已本地保存，${form.value.steps.length} 个步骤待保存`
  },
  onPersistFailed: () => {
    recordingDraftMessage.value = '录制草稿本地保存失败，请尽快保存用例'
  },
  scheduleTimer: (callback, delayMs) => window.setTimeout(callback, delayMs),
  clearTimer: timer => window.clearTimeout(timer as number),
})

const caseId = computed(() => {
  const raw = Array.isArray(route.params.caseId) ? route.params.caseId[0] : route.params.caseId
  const numeric = Number(raw)
  return Number.isFinite(numeric) && numeric > 0 ? numeric : null
})

const {
  recordingInProgress,
  refreshRecordingStatus,
  scheduleRecordingStatusRefresh,
  stopRecordingStatusRefresh,
  syncRecordingState,
} = useWebUiRecordingStatus({
  appendRecordingResultSteps,
  getErrorMessage: getRequestErrorMessage,
  onPageUrlChange: url => {
    lastRecordingPageUrl.value = url
  },
  notify: {
    error: message => ElMessage.error(message),
    success: message => ElMessage.success(message),
    warning: message => ElMessage.warning(message),
  },
})

function getRouteQueryString(name: string) {
  const value = route.query[name]
  return Array.isArray(value) ? value[0] || '' : value || ''
}

function getRouteQueryNumber(name: string) {
  const numeric = Number(getRouteQueryString(name))
  return Number.isFinite(numeric) && numeric > 0 ? numeric : null
}

const selectedStep = computed(() => form.value.steps[selectedStepIndex.value] || null)
const figmaEditorRunStatus = computed(() => {
  const status = String(
    localRunnerRunDetail.value?.summary.status
    || localRunnerTask.value?.status
    || latestRunResult.value?.status
    || latestRunSummary.value?.status
    || '',
  ).toUpperCase()
  if (status === 'SUCCESS' || status === 'PASSED' || status === 'PASS') return { label: '通过', tone: 'success' }
  if (status === 'FAILED' || status === 'FAIL') return { label: '失败', tone: 'danger' }
  if (status === 'RUNNING' || status === 'PENDING') return { label: '运行中', tone: 'running' }
  return { label: '待运行', tone: 'pending' }
})
const enabledRunEnvironments = computed(() => runEnvironments.value.filter(item => item.status !== 0))
const enabledRunVariableSets = computed(() => runVariableSets.value.filter(item => item.status !== 0))
const figmaRecentRunTime = computed(() => (
  localRunnerTask.value?.lastReportedAt
  || localRunnerTask.value?.startedAt
  || latestRunCompletedAt.value
  || latestRunSummary.value?.finishedAt
  || latestRunSummary.value?.startedAt
  || latestRunSummary.value?.createdAt
))

const webUiModuleTabs = [
  { key: 'cases', label: '用例管理', path: '/automation/web/cases' },
  { key: 'elements', label: '元素库', path: '/automation/web/elements' },
  { key: 'suites', label: '执行套件', path: '/automation/web/suites' },
  { key: 'runs', label: '执行记录', path: '/automation/web/runs' },
  { key: 'environments', label: '环境配置', path: '/automation/web/environments' },
] as const

function navigateWebUiModuleTab(tab: typeof webUiModuleTabs[number]) {
  void router.push({ path: tab.path, query: { workspace: props.workspaceCode } })
}
function findRenameSuggestionStepIndex() {
  return form.value.steps.findIndex((step) => {
    if (step.type !== 'FILL') return false
    const name = step.name.trim()
    return !name || /^步骤\s*\d+$/i.test(name) || name === '输入'
  })
}

function isSameStepTarget(left: EditableStep, right: EditableStep) {
  if (left.elementId && right.elementId) return left.elementId === right.elementId
  return Boolean(
    left.locatorType
    && left.locatorType === right.locatorType
    && left.locatorValue.trim()
    && left.locatorValue.trim() === right.locatorValue.trim(),
  )
}

function findDuplicateFocusClickIndex() {
  return form.value.steps.findIndex((step, index) => {
    const next = form.value.steps[index + 1]
    return step.type === 'CLICK'
      && Boolean(next)
      && ['FILL', 'CLEAR', 'SELECT', 'FILE_UPLOAD'].includes(next.type)
      && isSameStepTarget(step, next)
  })
}

function getFigmaSuggestionStorageKey() {
  return caseId.value ? `web-ui-case-ai-suggestions:${props.workspaceCode}:${caseId.value}` : ''
}

function readHandledFigmaAiSuggestionKeys() {
  const key = getFigmaSuggestionStorageKey()
  if (!key || typeof window === 'undefined') return []
  try {
    const value = JSON.parse(window.localStorage.getItem(key) || '[]')
    return Array.isArray(value)
      ? value.filter((item): item is FigmaStepSuggestionKey => ['rename', 'assert', 'duplicate'].includes(item))
      : []
  } catch {
    return []
  }
}

function markFigmaAiSuggestionHandled(key: FigmaStepSuggestionKey) {
  if (!handledFigmaAiSuggestionKeys.value.includes(key)) {
    handledFigmaAiSuggestionKeys.value = [...handledFigmaAiSuggestionKeys.value, key]
  }
  const storageKey = getFigmaSuggestionStorageKey()
  if (storageKey && typeof window !== 'undefined') {
    window.localStorage.setItem(storageKey, JSON.stringify(handledFigmaAiSuggestionKeys.value))
  }
}

const figmaStepSuggestions = computed<FigmaStepSuggestion[]>(() => {
  const firstInputIndex = findRenameSuggestionStepIndex()
  const duplicateClickIndex = findDuplicateFocusClickIndex()
  const firstAssertionIndex = form.value.steps.findIndex(step => step.type.startsWith('ASSERT'))
  const suggestions: FigmaStepSuggestion[] = []

  if (firstInputIndex >= 0) {
    suggestions.push({
      key: 'rename',
      tone: 'purple',
      tag: '优化名称',
      target: `步骤 ${firstInputIndex + 1}`,
      message: '建议使用业务语义补全步骤名称，便于维护和排查。',
      reason: '元素定位信息已提供明确的业务含义。',
    })
  }
  if (firstAssertionIndex < 0 && form.value.steps.length > 0) {
    suggestions.push({
      key: 'assert',
      tone: 'cyan',
      tag: '推荐断言',
      target: '流程末尾',
      message: '建议在关键操作后补充结果断言。',
      reason: '关键操作后的结果需要通过断言明确验证。',
    })
  }
  if (duplicateClickIndex >= 0) {
    suggestions.push({
      key: 'duplicate',
      tone: 'warning',
      tag: '冗余步骤',
      target: `步骤 ${duplicateClickIndex + 1}`,
      message: '该聚焦点击与后续输入使用相同元素，可以合并。',
      reason: '输入操作通常可以直接定位元素，无需额外聚焦。',
    })
  }
  return suggestions
})
const visibleFigmaStepSuggestions = computed(() => figmaStepSuggestions.value
  .filter(suggestion => !handledFigmaAiSuggestionKeys.value.includes(suggestion.key)))

async function adoptFigmaAiSuggestion(key: FigmaStepSuggestionKey) {
  if (saving.value) return

  let rollback: () => void
  if (key === 'rename') {
    const index = findRenameSuggestionStepIndex()
    const step = form.value.steps[index]
    if (!step) return
    const previousName = step.name
    const targetName = step.elementName?.trim() || step.locatorValue.trim() || '表单内容'
    step.name = `输入${targetName}`
    selectedStepIndex.value = index
    rollback = () => { step.name = previousName }
  } else if (key === 'assert') {
    const sourceIndex = Math.max(0, form.value.steps.length - 1)
    const draft = buildRecordingAssertionDraft({
      steps: form.value.steps,
      selectedIndex: sourceIndex,
      assertionType: 'ASSERT_VISIBLE',
    }) || buildRecordingAssertionDraft({
      steps: form.value.steps,
      selectedIndex: sourceIndex,
      assertionType: 'ASSERT_URL',
      expectedValue: getDefaultUrlAssertionValue(),
    })
    if (!draft) return
    form.value.steps.splice(draft.insertIndex, 0, draft.step)
    selectedStepIndex.value = draft.insertIndex
    reorderSteps()
    rollback = () => {
      const index = form.value.steps.indexOf(draft.step)
      if (index >= 0) form.value.steps.splice(index, 1)
      reorderSteps()
    }
  } else {
    const index = findDuplicateFocusClickIndex()
    if (index < 0) return
    const [removed] = form.value.steps.splice(index, 1)
    selectedStepIndex.value = Math.max(0, Math.min(index, form.value.steps.length - 1))
    reorderSteps()
    rollback = () => {
      form.value.steps.splice(index, 0, removed)
      reorderSteps()
    }
  }

  const saved = await saveCase({ successMessage: '已采纳并保存 AI 步骤建议' })
  if (!saved) {
    rollback()
    return
  }
  markFigmaAiSuggestionHandled(key)
}

function ignoreFigmaAiSuggestion(key: FigmaStepSuggestionKey) {
  markFigmaAiSuggestionHandled(key)
}

function ignoreAllFigmaAiSuggestions() {
  figmaStepSuggestions.value.forEach(suggestion => markFigmaAiSuggestionHandled(suggestion.key))
  figmaAiSuggestionsVisible.value = false
}

function toggleFigmaStepSelection(index: number) {
  selectedStepIndex.value = selectedStepIndex.value === index ? -1 : index
}

function formatFigmaQuickRunTime(value: string | null | undefined) {
  if (!value) return '-'
  return String(value).replace('T', ' ').replace(/:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:?\d{2})?$/, '').slice(0, 16)
}


const selectedStepUploadReplayIssue = computed(() => getWebUiFileUploadReplayIssue(selectedStep.value, uploadArtifactBindings.value))


const recordingReplayDiagnostics = computed(() => buildRecordingReplayDiagnostics({
  replayRunId: recordingReplayRunId.value,
  task: localRunnerTask.value,
  runDetail: localRunnerRunDetail.value,
}))
const focusedStepId = computed(() => {
  const raw = Array.isArray(route.query.stepId) ? route.query.stepId[0] : route.query.stepId
  const numeric = Number(raw)
  return Number.isFinite(numeric) && numeric > 0 ? numeric : null
})
const recordingElementUnboundLocatorSteps = computed(() => form.value.steps.filter(isUnboundLocatorStep))


const uploadRepairFocusActive = ref(false)
const recordingReplayRepairFocusSection = ref<'locator' | 'action' | 'advanced' | null>(null)
const recordingReplayTerminalNoticeKey = ref('')
const enabledStepCount = computed(() => form.value.steps.filter(step => step.enabled).length)
const figmaStepListItems = computed<WebUiCaseStepListItem[]>(() => form.value.steps.map((step, index) => {
  const typeMeta = getStepFigmaTypeMeta(step.type)
  return {
    key: `${step.id || 'new'}-figma-${index}`,
    index,
    order: index + 1,
    enabled: step.enabled,
    selected: selectedStepIndex.value === index,
    summary: getStepSummary(step),
    secondaryText: step.elementName ? `元素：${step.elementName}` : step.inputValue,
    typeLabel: getStepCardTypeLabel(step.type),
    typeIcon: typeMeta.icon,
    typeColor: typeMeta.color,
    typeBackground: typeMeta.background,
  }
}))

function createEmptyForm(): CaseForm {
  return {
    name: '',
    moduleName: '',
    description: '',
    baseUrl: '',
    browserType: 'CHROMIUM',
    headless: true,
    defaultTimeoutMs: 10000,
    status: 'ENABLED',
    steps: [],
  }
}

function createStep(sortOrder = form.value.steps.length + 1): EditableStep {
  return {
    id: null,
    name: '',
    type: 'OPEN',
    elementId: null,
    elementName: null,
    locatorType: null,
    locatorValue: '',
    framePath: null,
    shadowPath: null,
    inputValue: '',
    timeoutMs: null,
    continueOnFailure: false,
    screenshotPolicy: 'NONE',
    enabled: true,
    sortOrder,
  }
}

function toEditableStep(item: WebUiCaseStepItem, index: number): EditableStep {
  const step: EditableStep = {
    id: item.id ?? null,
    name: item.name || '',
    type: item.type || 'OPEN',
    elementId: item.elementId ?? null,
    elementName: item.elementName || null,
    locatorType: item.locatorType || null,
    locatorValue: item.locatorValue || '',
    framePath: item.framePath || null,
    shadowPath: item.shadowPath || null,
    inputValue: item.inputValue || '',
    timeoutMs: item.timeoutMs ?? null,
    continueOnFailure: Boolean(item.continueOnFailure),
    screenshotPolicy: item.screenshotPolicy || 'NONE',
    enabled: item.enabled !== false,
    sortOrder: Number(item.sortOrder || index + 1),
  }
  const raw = item as WebUiCaseStepItem & Partial<EditableStep>
  if (raw.recordingElementMatchStatus === 'MATCHED' || raw.recordingElementMatchStatus === 'CANDIDATE') {
    step.recordingElementMatchStatus = raw.recordingElementMatchStatus
  }
  if (raw.recordingElementCandidateName) {
    step.recordingElementCandidateName = raw.recordingElementCandidateName
  }
  if (isRecordedUploadArtifactStatus(raw.recordedUploadArtifactStatus)) {
    step.recordedUploadArtifactStatus = raw.recordedUploadArtifactStatus
  }
  if (typeof raw.recordedUploadArtifactMessage === 'string') {
    step.recordedUploadArtifactMessage = raw.recordedUploadArtifactMessage
  }
  return step
}

function cloneCaseFormForRecordingDraft(value: CaseForm): CaseForm {
  return {
    ...value,
    steps: value.steps.map((step, index) => ({
      ...step,
      framePath: step.framePath ? [...step.framePath] : null,
      shadowPath: step.shadowPath ? [...step.shadowPath] : null,
      sortOrder: index + 1,
    })),
  }
}

function toCaseFormFromRecordingDraft(value: unknown, fallback: CaseForm): CaseForm {
  const raw = value && typeof value === 'object' ? value as Partial<CaseForm> : {}
  return {
    name: typeof raw.name === 'string' ? raw.name : fallback.name,
    moduleName: typeof raw.moduleName === 'string' ? raw.moduleName : fallback.moduleName,
    description: typeof raw.description === 'string' ? raw.description : fallback.description,
    baseUrl: typeof raw.baseUrl === 'string' ? raw.baseUrl : fallback.baseUrl,
    browserType: raw.browserType || fallback.browserType,
    headless: typeof raw.headless === 'boolean' ? raw.headless : fallback.headless,
    defaultTimeoutMs: Number(raw.defaultTimeoutMs || fallback.defaultTimeoutMs || 10000),
    status: raw.status || fallback.status,
    steps: Array.isArray(raw.steps) ? raw.steps.map((step, index) => toEditableStep(step as WebUiCaseStepItem, index)) : fallback.steps,
  }
}

function fillForm(item: WebUiCaseDetail, options: { restoreRecordingDraft?: boolean } = {}) {
  resetLocalRunnerState()
  currentCaseUpdatedAt.value = item.updatedAt || null
  savedCaseStepCount.value = Array.isArray(item.steps) ? item.steps.length : 0
  savedFileUploadSteps.value = Array.isArray(item.steps)
    ? item.steps.map(step => ({
      type: step.type,
      inputValue: step.inputValue,
      enabled: step.enabled,
    }))
    : []
  recordingDraftActive.value = false
  recordingDraftMessage.value = ''
  recordingReplayRepairDirty.value = false
  appliedRecordingRecorderId.value = null
  appliedRecordingStepCount.value = 0
  selectedStepIndexes.value = []
  draggingStepIndex.value = null
  uploadArtifactBindings.value = buildWebUiFileUploadArtifactBindingsFromSteps(item.steps)
  suppressRecordingDraftPersist = true
  form.value = {
    name: item.name || '',
    moduleName: item.moduleName || '',
    description: item.description || '',
    baseUrl: item.baseUrl || '',
    browserType: item.browserType || 'CHROMIUM',
    headless: item.headless !== false,
    defaultTimeoutMs: Number(item.defaultTimeoutMs || 10000),
    status: item.status || 'ENABLED',
    steps: Array.isArray(item.steps) ? item.steps.map(toEditableStep) : [],
  }
  handledFigmaAiSuggestionKeys.value = readHandledFigmaAiSuggestionKeys()
  figmaAiSuggestionsVisible.value = true
  selectInitialStep()
  suppressRecordingDraftPersist = false
  if (options.restoreRecordingDraft !== false) {
    restoreRecordingDraft(item)
  }
}

function getRecordingDraftStorageKey() {
  return caseId.value ? buildWebUiRecordingDraftStorageKey(props.workspaceCode, caseId.value) : ''
}

function readRecordingDraft() {
  const key = getRecordingDraftStorageKey()
  if (!key || typeof window === 'undefined') {
    return null
  }
  try {
    return parseWebUiRecordingDraft<CaseForm, Record<string, UploadArtifactBinding>>(window.localStorage.getItem(key))
  } catch {
    return null
  }
}

function schedulePersistRecordingDraft() {
  recordingDraftPersistence.schedule()
}

function flushRecordingDraftPersist() {
  recordingDraftPersistence.flush()
}

function activateRecordingDraftPersistence() {
  recordingDraftActive.value = true
  recordingDraftPersistence.persistNow()
}

function clearRecordingDraft() {
  recordingDraftPersistence.clearStorage()
  recordingDraftActive.value = false
  recordingDraftMessage.value = ''
}

function restoreRecordingDraft(item: WebUiCaseDetail) {
  const draft = readRecordingDraft()
  if (!shouldRestoreWebUiRecordingDraft(draft, {
    workspaceCode: props.workspaceCode,
    caseId: item.id,
    caseUpdatedAt: item.updatedAt || null,
  })) {
    return
  }

  const recordingDraft = draft as WebUiRecordingDraftPayload<CaseForm, Record<string, UploadArtifactBinding>>
  suppressRecordingDraftPersist = true
  form.value = toCaseFormFromRecordingDraft(recordingDraft.form, form.value)
  uploadArtifactBindings.value = normalizeWebUiFileUploadArtifactBindings(recordingDraft.uploadArtifactBindings)
  selectInitialStep()
  suppressRecordingDraftPersist = false
  recordingDraftActive.value = true
  selectedStepIndexes.value = []
  appliedRecordingRecorderId.value = recordingDraft.recorderId || null
  appliedRecordingStepCount.value = Math.max(
    0,
    Number(recordingDraft.recordedStepCount || (recordingDraft.recorderId ? recordingDraft.draftStepCount - recordingDraft.savedStepCount : 0)),
  )
  recordingDraftMessage.value = `已恢复本地录制草稿，${form.value.steps.length} 个步骤待保存`
  ElMessage.warning('已恢复未保存的录制草稿，保存用例后会自动清除')
}

function selectInitialStep() {
  const stepId = focusedStepId.value
  if (stepId) {
    const index = form.value.steps.findIndex(step => step.id === stepId)
    if (index >= 0) {
      selectedStepIndex.value = index
      return
    }
  }
  selectedStepIndex.value = form.value.steps.length ? Math.min(selectedStepIndex.value, form.value.steps.length - 1) : 0
}

async function loadRunContext() {
  if (!props.workspaceReady || !caseId.value) {
    return
  }

  const requestId = ++runOptionsRequestSeq
  const workspaceCode = props.workspaceCode
  const targetCaseId = caseId.value
  loadingRunOptions.value = true
  const [environmentResult, variableSetResult, runResult] = await Promise.allSettled([
    webUiAutomationApi.getEnvironments(workspaceCode),
    configApi.getSettingsParams(workspaceCode, {
      paramType: 'WEB_UI_VARIABLE_SET',
      status: 1,
    }),
    webUiAutomationApi.getRuns(workspaceCode, {
      caseId: targetCaseId,
      pageNo: 1,
      pageSize: 1,
    }),
  ])

  if (
    requestId !== runOptionsRequestSeq
    || props.workspaceCode !== workspaceCode
    || caseId.value !== targetCaseId
  ) {
    return
  }

  if (environmentResult.status === 'fulfilled') {
    runEnvironments.value = environmentResult.value.items || []
    const availableEnvironments = runEnvironments.value.filter(item => item.status !== 0)
    if (!availableEnvironments.some(item => item.id === quickRunEnvironmentId.value)) {
      quickRunEnvironmentId.value = availableEnvironments.find(item => item.baseUrl === form.value.baseUrl)?.id
        ?? availableEnvironments[0]?.id
        ?? 0
    }
  }
  if (variableSetResult.status === 'fulfilled') {
    runVariableSets.value = variableSetResult.value.items || []
    if (!runVariableSets.value.some(item => item.id === caseVariableSetId.value && item.status !== 0)) {
      caseVariableSetId.value = 0
    }
  }
  if (runResult.status === 'fulfilled') {
    latestRunSummary.value = runResult.value.items?.[0] || null
  }

  const failedCount = [environmentResult, variableSetResult, runResult]
    .filter(result => result.status === 'rejected').length
  if (failedCount > 0) {
    ElMessage.warning('部分运行配置加载失败，未加载的选项将使用用例默认配置')
  }
  loadingRunOptions.value = false
}

async function loadDetail() {
  if (!props.workspaceReady || !caseId.value) {
    return
  }

  loading.value = true
  errorMessage.value = ''
  try {
    const caseDetail = await webUiAutomationApi.getCaseDetail(props.workspaceCode, caseId.value)
    fillForm(caseDetail)
    void loadRunContext()
    await maybeAutoRematchRecordedElements()
    await maybeStartRecordingFromRoute()
  } catch (error) {
    errorMessage.value = getRequestErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function resetLocalRunnerState() {
  stopLocalRunnerTaskRefresh()
  localRunning.value = false
  localRunnerTask.value = null
  localRunnerFormalRunId.value = null
  localRunnerRunDetail.value = null
  recordingReplayRunId.value = null
  recordingReplayTerminalNoticeKey.value = ''
  recordingReplayRepairDirty.value = false
}

function isLocalRunnerTaskTerminal(status?: string | null) {
  return ['SUCCESS', 'FAILED', 'DEGRADED', 'CANCELED'].includes(String(status || '').toUpperCase())
}

function stopLocalRunnerTaskRefresh() {
  if (localRunnerTaskTimer) {
    window.clearTimeout(localRunnerTaskTimer)
    localRunnerTaskTimer = null
  }
}

function scheduleLocalRunnerTaskRefresh(runId: string) {
  stopLocalRunnerTaskRefresh()
  if (!runId || isLocalRunnerTaskTerminal(localRunnerTask.value?.status)) {
    localRunning.value = false
    return
  }
  localRunnerTaskTimer = window.setTimeout(async () => {
    localRunnerTaskTimer = null
    await refreshLocalRunnerTask(true)
    if (localRunnerTask.value?.runId === runId && !isLocalRunnerTaskTerminal(localRunnerTask.value.status)) {
      scheduleLocalRunnerTaskRefresh(runId)
    }
  }, 1500)
}

async function refreshLocalRunnerTask(silent = false) {
  const runId = localRunnerTask.value?.runId
  if (!runId) {
    return
  }

  try {
    const task = await webUiAutomationApi.getLocalRunnerDebugTask(runId)
    localRunnerTask.value = task
    if (isLocalRunnerTaskTerminal(task.status)) {
      localRunning.value = false
      await refreshLocalRunnerFormalRun()
      notifyRecordingReplayTaskTerminal(task)
    }
    if (!silent) {
      ElMessage.success('本地运行任务状态已刷新')
    }
  } catch (error) {
    if (!silent) {
      ElMessage.error(getRequestErrorMessage(error))
    }
  }
}

async function refreshLocalRunnerFormalRun() {
  if (!localRunnerFormalRunId.value) {
    return
  }
  localRunnerRunDetail.value = await webUiAutomationApi.getRunDetail(props.workspaceCode, localRunnerFormalRunId.value)
}





function readRecordingTargetUrl() {
  const baseUrl = form.value.baseUrl.trim()
  if (baseUrl) {
    return baseUrl
  }
  const openStep = form.value.steps.find(step => step.enabled !== false && step.type === 'OPEN' && step.inputValue.trim())
  return openStep?.inputValue.trim() || ''
}

function getRecordingRecorderId(result: LocalRunnerRecordingResult) {
  return result.recording?.recorderId || result.recording?.startedAt || null
}

function resetRecordingDraftProtection() {
  appliedRecordingRecorderId.value = null
  appliedRecordingStepCount.value = 0
}

async function appendRecordingResultSteps(result: LocalRunnerRecordingResult) {
  const steps = result.steps || []
  const recorderId = getRecordingRecorderId(result)
  const alreadyAppliedCount = recorderId && recorderId === appliedRecordingRecorderId.value
    ? appliedRecordingStepCount.value
    : 0
  const stepsToAppend = steps.slice(alreadyAppliedCount)
  if (!stepsToAppend.length) {
    return {
      appendedCount: 0,
      fileUploadNeedsRepairCount: 0,
      matchedCount: 0,
      candidateCount: 0,
      matchFailed: false,
    }
  }

  const summary = await appendRecordedSteps(stepsToAppend, { activateDraft: false })
  if (recorderId) {
    appliedRecordingRecorderId.value = recorderId
    appliedRecordingStepCount.value = steps.length
  }
  if (summary.appendedCount > 0) {
    activateRecordingDraftPersistence()
  }
  return summary
}

function buildPayload(): SaveWebUiCasePayload {
  return {
    workspaceCode: props.workspaceCode,
    name: form.value.name.trim(),
    moduleName: form.value.moduleName.trim() || null,
    description: form.value.description.trim() || null,
    baseUrl: form.value.baseUrl.trim() || null,
    browserType: form.value.browserType,
    headless: form.value.headless,
    defaultTimeoutMs: Number(form.value.defaultTimeoutMs || 10000),
    status: form.value.status,
    steps: form.value.steps.map((step, index) => ({
      id: step.id ?? null,
      name: step.name.trim() || null,
      type: step.type,
      elementId: step.elementId ?? null,
      elementName: step.elementName || null,
      locatorType: step.locatorType,
      locatorValue: step.locatorValue.trim() || null,
      framePath: step.framePath || null,
      shadowPath: step.shadowPath || null,
      inputValue: step.inputValue.trim() || null,
      uploadArtifactBinding: getWebUiSavedFileUploadArtifactBinding(step, uploadArtifactBindings.value),
      timeoutMs: step.timeoutMs ?? null,
      continueOnFailure: step.continueOnFailure,
      screenshotPolicy: step.screenshotPolicy,
      enabled: step.enabled,
      sortOrder: index + 1,
    })),
  }
}

function buildFileUploadArtifactId(step: EditableStep, index = selectedStepIndex.value) {
  const existingFileId = artifactFileIdFromInputValue(step.inputValue)
  if (existingFileId) {
    return existingFileId
  }
  const stepIdentity = step.id ? `step-${step.id}` : `draft-${index + 1}`
  return `web-ui-upload-${caseId.value || 'case'}-${stepIdentity}`
}

function notifyRecordingReplayTaskTerminal(task: LocalRunnerTaskDetailResponse) {
  if (!recordingReplayRunId.value || task.runId !== recordingReplayRunId.value) {
    return
  }
  const status = String(task.status || '').toUpperCase()
  const noticeKey = `${task.runId}:${status}`
  if (recordingReplayTerminalNoticeKey.value === noticeKey) {
    return
  }
  recordingReplayTerminalNoticeKey.value = noticeKey
  if (status === 'SUCCESS') {
    ElMessage.success('录制回放已通过，质量区与诊断区已同步更新')
    return
  }
  if (status === 'FAILED') {
    focusRecordingReplayTerminalFailure()
    ElMessage.warning('录制回放失败，质量区与诊断区已更新，可直接定位失败步骤继续修复')
    return
  }
  if (status === 'DEGRADED') {
    focusRecordingReplayTerminalFailure()
    ElMessage.warning('录制回放未完全通过，请查看质量区和诊断区中的修复建议')
    return
  }
  if (status === 'CANCELED') {
    ElMessage.warning('录制回放已取消')
  }
}

function buildSingleStepPayload(index: number): SaveWebUiCasePayload {
  const payload = buildPayload()
  const step = payload.steps[index]
  if (!step) {
    throw new Error('Step not found')
  }
  return { ...payload, steps: [{ ...step, sortOrder: 1 }] }
}

function buildRunRequest(
  extra: Omit<Partial<WebUiRunRequest>, 'headless'> = {},
): WebUiRunRequest & { headless: boolean } {
  return {
    environmentId: quickRunEnvironmentId.value || null,
    headless: form.value.headless,
    variableSetId: caseVariableSetId.value || null,
    ...extra,
  }
}

function recordCompletedRun(result: WebUiRunResponse) {
  latestRunResult.value = result
  latestRunCompletedAt.value = new Date().toISOString()
}

function focusRecordingReplayTerminalFailure() {
  if (!recordingReplayDiagnostics.value?.failedStepSortOrder) {
    return
  }
  focusRecordingReplayFailedStep()
}

function isRecordingReplayFailedEditableStep(step: EditableStep | null | undefined) {
  const sortOrder = recordingReplayDiagnostics.value?.failedStepSortOrder
  if (!step || !sortOrder) {
    return false
  }
  return Number(step.sortOrder || 0) === Number(sortOrder)
}

function markRecordingReplayRepairDirty(step?: EditableStep | null) {
  const diagnostics = recordingReplayDiagnostics.value
  if (!diagnostics || (diagnostics.tone !== 'danger' && diagnostics.tone !== 'warning')) {
    return
  }
  if (step && !isRecordingReplayFailedEditableStep(step)) {
    return
  }
  recordingReplayRepairDirty.value = true
}

function countUploadReplayIssues(
  steps: EditableStep[],
  bindings: Record<string, UploadArtifactBinding>,
) {
  return steps.filter(step => Boolean(getWebUiFileUploadReplayIssue(step, bindings))).length
}

function isRecordedUploadArtifactStatus(value: unknown): value is RecordedWebUiFileUploadArtifactBindStatus {
  return value === 'BOUND'
    || value === 'TOO_LARGE'
    || value === 'UNSUPPORTED_MULTIPLE'
    || value === 'EMPTY_CONTENT'
    || value === 'INVALID_ARTIFACT'
}

function applyRecordedUploadArtifactResult(step: EditableStep, result: RecordedWebUiFileUploadArtifactBindResult) {
  step.recordedUploadArtifactStatus = result.status
  step.recordedUploadArtifactMessage = getRecordedUploadArtifactMessage(result)
}

function getRecordedUploadArtifactMessage(result: RecordedWebUiFileUploadArtifactBindResult) {
  if (result.status === 'BOUND') {
    const fileName = result.binding?.fileName || '录制文件'
    const sizeText = typeof result.binding?.size === 'number' ? `（${formatFileSize(result.binding.size)}）` : ''
    return `${fileName}${sizeText} 已由录制自动绑定，可直接本地回放`
  }
  if (result.status === 'TOO_LARGE') {
    const sizeText = typeof result.size === 'number' ? formatFileSize(result.size) : '未知大小'
    const limitText = typeof result.limitBytes === 'number' ? formatFileSize(result.limitBytes) : '自动绑定上限'
    return `录制文件大小 ${sizeText}，超过 ${limitText}，请手动重新选择文件`
  }
  if (result.status === 'UNSUPPORTED_MULTIPLE') {
    const countText = typeof result.fileCount === 'number' ? `${result.fileCount} 个文件` : '多个文件'
    return `录制到了${countText}，当前本地回放暂不自动绑定多文件，请手动选择目标文件`
  }
  if (result.status === 'EMPTY_CONTENT') {
    return '录制时没有拿到可回放的文件内容，请手动重新选择文件'
  }
  return '录制文件信息不完整，请手动重新选择文件'
}



async function handleUploadFileSelected(event: Event) {
  const input = event.target as HTMLInputElement | null
  const file = input?.files?.[0]
  const step = selectedStep.value
  if (!file || !step || step.type !== 'FILE_UPLOAD') {
    return
  }

  try {
    const beforeIssue = getWebUiFileUploadReplayIssue(step, uploadArtifactBindings.value)
    const beforeIssueCount = countUploadReplayIssues(form.value.steps, uploadArtifactBindings.value)
    const fileId = buildFileUploadArtifactId(step)
    const contentBase64 = await readFileAsBase64(file)
    step.inputValue = `artifact:${fileId}`
    step.recordedUploadArtifactStatus = null
    step.recordedUploadArtifactMessage = null
    const nextBindings = {
      ...uploadArtifactBindings.value,
      [fileId]: {
        fileId,
        fileName: file.name || fileId,
        contentType: file.type || 'application/octet-stream',
        contentBase64,
        size: file.size,
        updatedAt: Date.now(),
      },
    }
    uploadArtifactBindings.value = nextBindings
    const afterIssue = getWebUiFileUploadReplayIssue(step, nextBindings)
    const afterIssueCount = countUploadReplayIssues(form.value.steps, nextBindings)
    if (beforeIssue && !afterIssue) {
      markRecordingReplayRepairDirty(step)
      if (afterIssueCount === 0) {
        ElMessage.success(`已绑定文件：${file.name || fileId}，所有文件上传问题已处理完成`)
      } else {
        ElMessage.success(`已绑定文件：${file.name || fileId}，当前步骤已可本地回放，剩余 ${afterIssueCount} 个上传问题`)
      }
    } else if (beforeIssueCount > 0 && afterIssueCount === 0) {
      markRecordingReplayRepairDirty(step)
      ElMessage.success(`已绑定文件：${file.name || fileId}，录制质量中的文件上传问题已清零`)
    } else {
      ElMessage.success(`已绑定文件：${file.name || fileId}`)
    }
  } catch (error) {
    ElMessage.error(getRequestErrorMessage(error))
  } finally {
    if (input) {
      input.value = ''
    }
  }
}



function buildLocalRunnerUploadArtifactRefs(): Record<string, unknown>[] | null {
  const result = buildWebUiFileUploadArtifactRefs(form.value.steps, uploadArtifactBindings.value)
  if (result.missingFileIds.length) {
    const missingFileId = result.missingFileIds[0]
    const missingStepIndex = form.value.steps.findIndex(step => artifactFileIdFromInputValue(step.inputValue) === missingFileId)
    if (missingStepIndex >= 0) {
      selectedStepIndex.value = missingStepIndex
    }
    ElMessage.warning(`第 ${missingStepIndex >= 0 ? missingStepIndex + 1 : '?'} 步文件内容未绑定，请重新选择文件`)
    return null
  }
  return result.artifactRefs.map(ref => ({ ...ref }))
}

function readFileAsBase64(file: File) {
  return new Promise<string>((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => {
      const result = typeof reader.result === 'string' ? reader.result : ''
      const commaIndex = result.indexOf(',')
      resolve(commaIndex >= 0 ? result.slice(commaIndex + 1) : result)
    }
    reader.onerror = () => reject(reader.error || new Error('读取文件失败'))
    reader.readAsDataURL(file)
  })
}

function formatFileSize(size: number | null | undefined) {
  const value = Number(size || 0)
  if (!Number.isFinite(value) || value <= 0) {
    return '0 B'
  }
  if (value < 1024) {
    return `${value} B`
  }
  if (value < 1024 * 1024) {
    return `${(value / 1024).toFixed(1)} KB`
  }
  return `${(value / 1024 / 1024).toFixed(1)} MB`
}

function validateBeforeSave() {
  if (!form.value.name.trim()) {
    ElMessage.warning('请填写用例名称')
    return false
  }
  if (!form.value.steps.length) {
    ElMessage.warning('请至少添加一个步骤')
    return false
  }

  const invalidStepIndex = form.value.steps.findIndex((step) => {
    if (requiresLocator(step.type) && (!step.locatorType || !step.locatorValue.trim())) {
      return true
    }
    if (requiresInput(step.type) && !step.inputValue.trim()) {
      return true
    }
    return false
  })
  if (invalidStepIndex >= 0) {
    selectedStepIndex.value = invalidStepIndex
    ElMessage.warning(`第 ${invalidStepIndex + 1} 步缺少必要配置`)
    return false
  }

  return true
}

async function saveCase(options: { successMessage?: string | null } = {}) {
  if (!props.canEdit) return null
  if (!caseId.value || !validateBeforeSave()) {
    return null
  }

  saving.value = true
  try {
    const saved = await webUiAutomationApi.updateCase(props.workspaceCode, caseId.value, buildPayload())
    clearRecordingDraft()
    fillForm(saved, { restoreRecordingDraft: false })
    if (options.successMessage !== null) {
      ElMessage.success(options.successMessage || 'Web UI 用例已保存')
    }
    return saved
  } catch (error) {
    ElMessage.error(getRequestErrorMessage(error))
    return null
  } finally {
    saving.value = false
  }
}



function validateStepBeforeDebug(index: number) {
  if (!form.value.name.trim()) {
    ElMessage.warning('请先填写用例名称')
    return false
  }
  const step = form.value.steps[index]
  if (!step) {
    ElMessage.warning('请先选择需要调试的步骤')
    return false
  }
  if (!step.enabled) {
    ElMessage.warning(`第 ${index + 1} 步已禁用，请先启用后再调试`)
    return false
  }
  if (requiresLocator(step.type) && (!step.locatorType || !step.locatorValue.trim())) {
    ElMessage.warning(`第 ${index + 1} 步缺少元素定位配置`)
    return false
  }
  if (requiresInput(step.type) && !step.inputValue.trim()) {
    ElMessage.warning(`第 ${index + 1} 步缺少输入内容`)
    return false
  }
  return true
}

async function debugSelectedStep() {
  if (!props.canExecute) return
  const index = selectedStepIndex.value
  if (running.value || !validateStepBeforeDebug(index)) {
    return
  }

  running.value = true
  try {
    const result = await webUiAutomationApi.debugRunCase(props.workspaceCode, {
      ...buildSingleStepPayload(index),
      caseId: caseId.value,
      ...buildRunRequest(),
    })
    recordCompletedRun(result)
    ElMessage.success(result.status === 'SUCCESS' ? '单步调试成功' : '单步调试完成，请查看执行记录')
  } catch (error) {
    ElMessage.error(getRequestErrorMessage(error))
  } finally {
    running.value = false
  }
}

async function debugCurrentDraft() {
  if (!props.canExecute) return
  if (running.value || !caseId.value || !validateBeforeSave()) {
    return
  }

  running.value = true
  try {
    const result = await webUiAutomationApi.debugRunCase(props.workspaceCode, {
      ...buildPayload(),
      caseId: caseId.value,
      ...buildRunRequest(),
    })
    recordCompletedRun(result)
    ElMessage.success(result.status === 'SUCCESS' ? '调试运行成功' : '调试运行完成，请查看执行记录')
  } catch (error) {
    ElMessage.error(getRequestErrorMessage(error))
  } finally {
    running.value = false
  }
}

async function ensureLocalRunnerUploadArtifactsSaved() {
  if (!hasUnsavedWebUiFileUploadArtifactChanges(form.value.steps, savedFileUploadSteps.value)) {
    return ensureLocalRunnerUploadReplayReady()
  }
  const saved = await saveCase({ successMessage: null })
  if (!saved) {
    return false
  }
  ElMessage.success('已先保存文件上传绑定，开始创建本地运行任务')
  return ensureLocalRunnerUploadReplayReady()
}

function ensureLocalRunnerUploadReplayReady() {
  const issue = findFirstWebUiFileUploadReplayIssue(form.value.steps, uploadArtifactBindings.value)
  if (!issue) {
    return true
  }
  selectedStepIndex.value = issue.index
  if (issue.issue === 'MISSING_BINDING') {
    ElMessage.warning('该文件上传步骤还没有绑定本地文件，请重新选择后再本地运行')
    return false
  }
  ElMessage.warning('录制得到的文件上传步骤不能直接回放，请重新选择文件，或改成本机绝对路径后再运行')
  return false
}

async function runCase(localRunner: boolean, options: { localSuccessMessage?: string; recordingReplay?: boolean } = {}) {
  if (!props.canExecute) return
  if (!caseId.value) {
    return
  }

  if (localRunner) {
    const saved = await ensureLocalRunnerUploadArtifactsSaved()
    if (!saved) {
      return
    }
  }

  const artifactRefs = localRunner ? buildLocalRunnerUploadArtifactRefs() : []
  if (artifactRefs === null) {
    return
  }

  const loadingRef = localRunner ? localRunning : running
  loadingRef.value = true
  try {
    if (localRunner) {
      stopLocalRunnerTaskRefresh()
      localRunnerTask.value = null
      localRunnerFormalRunId.value = null
      localRunnerRunDetail.value = null
      recordingReplayRunId.value = null
      await startLocalRunnerTaskPolling({
        installId: `web-ui-case-${props.workspaceCode}`,
        capabilities: ['WEB_CASE_RUN', 'WEB_ELEMENT_VALIDATE'],
        workspaceCodes: [props.workspaceCode],
        intervalMs: 1000,
      })
      const response = await webUiAutomationApi.createLocalRunnerRun(props.workspaceCode, caseId.value, {
        ...buildRunRequest({ artifactRefs }),
      })
      localRunnerFormalRunId.value = response.run.runId
      localRunnerTask.value = response.runnerTask
      if (options.recordingReplay) {
        recordingReplayRunId.value = response.runnerTask.runId
        recordingReplayRepairDirty.value = false
      }
      if (isLocalRunnerTaskTerminal(response.runnerTask.status)) {
        localRunning.value = false
        await refreshLocalRunnerFormalRun()
      } else {
        scheduleLocalRunnerTaskRefresh(response.runnerTask.runId)
      }
      ElMessage.success(`${options.localSuccessMessage || '本地运行任务已创建'}：${response.runnerTask.runId}`)
      return
    }

    const result = await webUiAutomationApi.runCase(
      props.workspaceCode,
      caseId.value,
      buildRunRequest(),
    )
    recordCompletedRun(result)
    ElMessage.success(result.status === 'SUCCESS' ? '用例运行成功' : '用例运行完成，请查看执行记录')
  } catch (error) {
    if (localRunner) {
      loadingRef.value = false
    }
    ElMessage.error(getRequestErrorMessage(error))
  } finally {
    if (!localRunner) {
      loadingRef.value = false
    }
  }
}

function focusRecordingReplayFailedStep() {
  const sortOrder = recordingReplayDiagnostics.value?.failedStepSortOrder
  if (!sortOrder) {
    return
  }
  const index = form.value.steps.findIndex(step => Number(step.sortOrder || 0) === Number(sortOrder))
  selectedStepIndex.value = index >= 0 ? index : Math.max(0, Math.min(sortOrder - 1, form.value.steps.length - 1))
  void focusRecordingReplayRepairArea()
}

function getRecordingReplayFailedEditableStep() {
  const sortOrder = recordingReplayDiagnostics.value?.failedStepSortOrder
  if (!sortOrder) {
    return null
  }
  return form.value.steps.find(step => Number(step.sortOrder || 0) === Number(sortOrder))
    || form.value.steps[sortOrder - 1]
    || null
}

function resolveRecordingReplayRepairSection() {
  const failedStep = getRecordingReplayFailedEditableStep()
  const issueType = recordingReplayDiagnostics.value?.issueType
  if (!failedStep || !issueType) {
    return null
  }
  if (issueType === 'LOCATOR' && requiresLocator(failedStep.type)) {
    return 'locator' as const
  }
  if (issueType === 'WAIT') {
    return 'advanced' as const
  }
  if (issueType === 'PAGE_STATE' && failedStep.type === 'FILE_UPLOAD') {
    return 'action' as const
  }
  if (issueType === 'ASSERTION' && requiresInput(failedStep.type)) {
    return 'action' as const
  }
  if (issueType === 'PAGE_STATE' && requiresInput(failedStep.type)) {
    return 'action' as const
  }
  return requiresLocator(failedStep.type) ? 'locator' as const : 'advanced' as const
}

async function focusRecordingReplayRepairArea() {
  if (recordingReplayRepairFocusTimer) {
    window.clearTimeout(recordingReplayRepairFocusTimer)
    recordingReplayRepairFocusTimer = null
  }
  await nextTick()
  const section = resolveRecordingReplayRepairSection()
  if (!section) {
    recordingReplayRepairFocusSection.value = null
    return
  }
  if (section === 'action' && selectedStep.value?.type === 'FILE_UPLOAD') {
    await focusSelectedUploadRepairAction()
    return
  }
  const target = section === 'locator'
    ? stepLocatorSectionRef.value
    : section === 'action'
      ? stepActionSectionRef.value
      : stepAdvancedSectionRef.value
  if (!target) {
    return
  }
  target.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  recordingReplayRepairFocusSection.value = section
  const focusable = target.querySelector('input, textarea, button, [role="radio"], [tabindex]')
  if (focusable instanceof HTMLElement) {
    focusable.focus()
  }
  recordingReplayRepairFocusTimer = window.setTimeout(() => {
    recordingReplayRepairFocusSection.value = null
    recordingReplayRepairFocusTimer = null
  }, 2200)
}







function getDefaultUrlAssertionValue() {
  const value = lastRecordingPageUrl.value || form.value.baseUrl
  if (!value) {
    return ''
  }
  try {
    const url = new URL(value)
    return `${url.pathname || '/'}${url.search || ''}`
  } catch {
    return value
  }
}

function backToList() {
  void router.push({ path: '/automation/web/cases', query: { workspace: props.workspaceCode } })
}

async function openRecordingPage() {
  if (!props.canEdit) return
  const url = readRecordingTargetUrl()
  if (!url) {
    ElMessage.warning('请先填写基础地址')
    return
  }

  recordingOpening.value = true
  try {
    const result = await openLocalRunnerPage({
      url,
      workspaceId: props.workspaceCode,
      environmentId: 'manual',
    })
    lastRecordingPageUrl.value = result.page?.url || result.session?.currentUrl || url
    if (result.page?.isProbablyLoginPage) {
      ElMessage.warning('本地浏览器已打开，当前页面疑似登录页')
    } else {
      ElMessage.success('本地浏览器已打开目标页')
    }
    return true
  } catch (error) {
    ElMessage.error(getRequestErrorMessage(error))
    return false
  } finally {
    recordingOpening.value = false
  }
}

async function maybeStartRecordingFromRoute() {
  if (getRouteQueryString('startRecording') !== '1' || !caseId.value) {
    return
  }
  const launchKey = `${props.workspaceCode}:${caseId.value}`
  const sessionKey = `web-ui-case-auto-recording:${launchKey}`
  if (
    autoRecordingLaunchKey === launchKey
    || (typeof window !== 'undefined' && window.sessionStorage.getItem(sessionKey) === '1')
  ) {
    return
  }
  autoRecordingLaunchKey = launchKey
  if (typeof window !== 'undefined') {
    window.sessionStorage.setItem(sessionKey, '1')
  }
  detailActiveTab.value = 'steps'

  const query = { ...route.query }
  delete query.startRecording
  await router.replace({ path: route.path, query, hash: route.hash })
  await nextTick()

  const opened = await openRecordingPage()
  if (opened) {
    await startRecordingSteps()
  }
}



async function rematchRecordingElementStepsWithFeedback(autoRematch: boolean) {
  const targetSteps = recordingElementUnboundLocatorSteps.value
  if (!targetSteps.length) {
    if (autoRematch) {
      ElMessage.info('录制候选已返回，当前用例暂无需要回填的未绑定步骤')
    } else {
      ElMessage.warning('暂无需要重新匹配的未绑定步骤')
    }
    return null
  }

  recordingCandidateRematching.value = true
  try {
    const summary = await enrichRecordedStepsWithElementMatches(targetSteps)
    if (summary.matchFailed) {
      ElMessage.warning(autoRematch ? '元素库自动匹配失败，可手动点击重新匹配' : '元素库匹配失败，可稍后重试或手动选择元素')
      return summary
    }
    if (summary.matchedCount > 0) {
      if (!autoRematch) {
        ElMessage.success(buildRecordedCaseAutoRematchMessage({
          matchedCount: summary.matchedCount,
          persisted: false,
        }))
      }
      return summary
    }
    ElMessage.warning(autoRematch ? `录制候选已入库，但暂未匹配到当前步骤，仍有 ${summary.candidateCount} 个候选待入库` : `暂未匹配到元素库，仍有 ${summary.candidateCount} 个候选待入库`)
    return summary
  } finally {
    recordingCandidateRematching.value = false
  }
}

async function maybeAutoRematchRecordedElements() {
  if (getRouteQueryString(WEB_UI_RECORDED_CASE_AUTO_REMATCH_QUERY) !== '1') {
    return
  }

  const collectTaskId = getRouteQueryNumber('collectTaskId')
  if (collectTaskId) {
    lastCollectTaskId.value = collectTaskId
    lastCollectTaskReturnSource.value = WEB_UI_RECORDED_CASE_COLLECT_RETURN_ORIGIN
  }

  try {
    const summary = await rematchRecordingElementStepsWithFeedback(true)
    if (summary?.matchedCount) {
      const saved = await saveCase({
        successMessage: buildRecordedCaseAutoRematchMessage({
          matchedCount: summary.matchedCount,
          collectTaskId,
          savedCount: Number(getRouteQueryString('saved') || 0),
          skippedCount: Number(getRouteQueryString('skipped') || 0),
          persisted: true,
        }),
      })
      if (!saved) {
        ElMessage.warning(buildRecordedCaseAutoRematchMessage({
          matchedCount: summary.matchedCount,
          collectTaskId,
          savedCount: Number(getRouteQueryString('saved') || 0),
          skippedCount: Number(getRouteQueryString('skipped') || 0),
          persisted: false,
        }))
      }
    }
  } finally {
    const query = { ...route.query }
    delete query[WEB_UI_RECORDED_CASE_AUTO_REMATCH_QUERY]
    void router.replace({
      path: route.path,
      query,
      hash: route.hash,
    })
  }
}

async function startRecordingSteps() {
  if (!props.canEdit) return
  recordingStarting.value = true
  try {
    resetRecordingDraftProtection()
    const result = await startLocalRunnerRecording({
      workspaceId: props.workspaceCode,
      environmentId: 'manual',
    })
    syncRecordingState(result)
    scheduleRecordingStatusRefresh()
    ElMessage.success('本地录制已开始')
  } catch (error) {
    ElMessage.error(getRequestErrorMessage(error))
  } finally {
    recordingStarting.value = false
  }
}









async function appendRecordedSteps(steps: LocalRunnerRecordedStep[], options: { activateDraft?: boolean } = {}) {
  const nextUploadArtifactBindings = { ...uploadArtifactBindings.value }
  let uploadArtifactBindingChanged = false
  const mappedSteps = steps
    .map((step, index) => {
      const sortOrder = form.value.steps.length + index + 1
      const mappedStep = toEditableRecordedStep(step, sortOrder)
      if (mappedStep?.type === 'FILE_UPLOAD') {
        const fileId = buildFileUploadArtifactId(mappedStep, sortOrder - 1)
        const autoBindResult = bindRecordedWebUiFileUploadArtifact(mappedStep, fileId, step.uploadArtifact)
        applyRecordedUploadArtifactResult(mappedStep, autoBindResult)
        if (autoBindResult.status === 'BOUND' && autoBindResult.binding) {
          nextUploadArtifactBindings[autoBindResult.binding.fileId] = autoBindResult.binding
          uploadArtifactBindingChanged = true
        }
      }
      return mappedStep
    })
    .filter((step): step is EditableStep => Boolean(step))
  if (!mappedSteps.length) {
    return {
      appendedCount: 0,
      fileUploadNeedsRepairCount: 0,
      matchedCount: 0,
      candidateCount: 0,
      matchFailed: false,
    }
  }
  const matchSummary = await enrichRecordedStepsWithElementMatches(mappedSteps)
  if (uploadArtifactBindingChanged) {
    uploadArtifactBindings.value = nextUploadArtifactBindings
  }
  const fileUploadNeedsRepairCount = mappedSteps.filter(step => Boolean(getWebUiFileUploadReplayIssue(step, uploadArtifactBindings.value))).length
  const insertIndex = form.value.steps.length
  form.value.steps.push(...mappedSteps)
  selectedStepIndex.value = insertIndex
  reorderSteps()
  if (options.activateDraft !== false) {
    activateRecordingDraftPersistence()
  }
  return {
    appendedCount: mappedSteps.length,
    fileUploadNeedsRepairCount,
    ...matchSummary,
  }
}

async function enrichRecordedStepsWithElementMatches(steps: EditableStep[]) {
  const summary = {
    matchedCount: 0,
    candidateCount: 0,
    matchFailed: false,
  }
  const stepsWithLocator = steps.filter(step => requiresLocator(step.type) && step.locatorType && step.locatorValue.trim())
  if (!stepsWithLocator.length) {
    return summary
  }

  let elements: WebUiElementItem[]
  try {
    elements = await loadEnabledElementsForRecordedStepMatching()
  } catch {
    summary.matchFailed = true
    return summary
  }

  stepsWithLocator.forEach((step) => {
    const match = findMatchingWebUiElementForRecordedStep(step, elements)
    if (match) {
      applyElementMatchToRecordedStep(step, match)
      summary.matchedCount += 1
      return
    }
    markRecordedStepAsElementCandidate(step)
    summary.candidateCount += 1
  })

  return summary
}

async function loadEnabledElementsForRecordedStepMatching() {
  return listAllWebUiElements(props.workspaceCode, { status: 'ENABLED' })
}

function applyElementMatchToRecordedStep(step: EditableStep, item: WebUiElementItem) {
  step.elementId = item.id
  step.elementName = item.elementName
  step.locatorType = item.locatorType
  step.locatorValue = item.locatorValue
  step.framePath = item.framePath || null
  step.shadowPath = item.shadowPath || null
  step.recordingElementMatchStatus = 'MATCHED'
  step.recordingElementCandidateName = null
}

function markRecordedStepAsElementCandidate(step: EditableStep) {
  step.recordingElementMatchStatus = 'CANDIDATE'
  step.recordingElementCandidateName = step.elementName || step.name || step.locatorValue || null
}

function isUnboundLocatorStep(step: EditableStep) {
  return requiresLocator(step.type) && !step.elementId && Boolean(step.locatorType) && Boolean(step.locatorValue.trim())
}

function toEditableRecordedStep(step: LocalRunnerRecordedStep, sortOrder: number): EditableStep | null {
  const draft = toWebUiCaseStepFromRecordedStep(step, sortOrder)
  if (!draft) {
    return null
  }

  return {
    id: draft.id ?? null,
    name: draft.name || '',
    type: draft.type,
    elementId: draft.elementId ?? null,
    elementName: draft.elementName || null,
    locatorType: draft.locatorType ?? null,
    locatorValue: draft.locatorValue || '',
    framePath: draft.framePath || null,
    shadowPath: draft.shadowPath || null,
    inputValue: draft.inputValue || '',
    timeoutMs: draft.timeoutMs ?? null,
    continueOnFailure: draft.continueOnFailure,
    screenshotPolicy: draft.screenshotPolicy,
    enabled: draft.enabled,
    sortOrder: draft.sortOrder,
  }
}





function addStep() {
  const insertIndex = form.value.steps.length ? Math.min(selectedStepIndex.value + 1, form.value.steps.length) : 0
  form.value.steps.splice(insertIndex, 0, createStep(insertIndex + 1))
  selectedStepIndex.value = insertIndex
  clearStepSelection()
  reorderSteps()
}



function copyStepAt(index: number) {
  const step = form.value.steps[index]
  if (!step) {
    return
  }
  form.value.steps.splice(index + 1, 0, {
    ...step,
    id: null,
    name: step.name ? `${step.name}副本` : '',
  })
  selectedStepIndex.value = index + 1
  clearStepSelection()
  reorderSteps()
}



async function removeStepAt(index: number) {
  if (!form.value.steps[index]) {
    return
  }
  try {
    await confirmDelete({
      title: '删除步骤',
      message: `删除第 ${index + 1} 步后需要保存才会生效，确认删除吗？`,
      confirmText: '确认删除',
    })
  } catch {
    return
  }
  const selectedRefs = getSelectedStepRefs()
  form.value.steps.splice(index, 1)
  selectedStepIndex.value = Math.max(0, Math.min(index, form.value.steps.length - 1))
  restoreStepSelectionByRefs(selectedRefs)
  reorderSteps()
}

function moveStep(index: number, direction: -1 | 1) {
  stepListSelection.move(index, direction)
}

function clearStepSelection() {
  stepListSelection.clear()
}

function normalizeStepSelection() {
  stepListSelection.normalize()
}

function getSelectedStepRefs() {
  return stepListSelection.selectedItems()
}

function restoreStepSelectionByRefs(steps: EditableStep[]) {
  stepListSelection.restore(steps)
}









function applyElementToSelectedStep(item: WebUiElementItem) {
  const step = selectedStep.value
  if (!step || !requiresLocator(step.type)) {
    ElMessage.warning('请先选择需要元素定位的步骤')
    return
  }
  step.elementId = item.id
  step.elementName = item.elementName
  step.locatorType = item.locatorType
  step.locatorValue = item.locatorValue
  step.framePath = item.framePath || null
  step.shadowPath = item.shadowPath || null
  if (step.recordingElementMatchStatus) {
    step.recordingElementMatchStatus = 'MATCHED'
    step.recordingElementCandidateName = null
  }
  markRecordingReplayRepairDirty(step)
  elementPickerVisible.value = false
  ElMessage.success(`已选用元素：${item.elementName}`)
}

function reorderSteps() {
  stepListSelection.reorder()
}

function setStepEnabled(index: number, enabled: boolean) {
  const step = form.value.steps[index]
  if (step) {
    step.enabled = enabled
  }
}











function truncateText(value: string, maxLength: number) {
  return value.length > maxLength ? `${value.slice(0, maxLength)}...` : value
}

function getStepTargetText(step: EditableStep, maxLength = 12) {
  const value = (step.elementName || step.locatorValue || '').trim()
  return value ? truncateText(value, maxLength) : ''
}

function getStepInputPreview(step: EditableStep, maxLength = 12) {
  const value = step.inputValue.trim()
  return value ? truncateText(value, maxLength) : ''
}

function getStepCardTypeLabel(type: WebUiStepType) {
  if (type === 'OPEN') return '打开页面'
  if (['CLICK', 'DOUBLE_CLICK', 'RIGHT_CLICK'].includes(type)) return '点击'
  if (type === 'FILL') return '输入'
  if (['ASSERT_VISIBLE', 'ASSERT_TEXT', 'ASSERT_URL', 'ASSERT_TITLE', 'ASSERT_ATTRIBUTE', 'ASSERT_COUNT'].includes(type)) return '断言'
  if (['WAIT_FOR'].includes(type)) return '等待'
  if (type === 'CLEAR') return '清空'
  if (type === 'HOVER') return '悬停'
  if (type === 'DRAG_TO') return '拖拽'
  if (type === 'DRAG_COORDINATES') return '坐标拖拽'
  if (type === 'PRESS_KEY') return '按键'
  if (type === 'SELECT') return '选择'
  if (type === 'FILE_UPLOAD') return '上传'
  if (type === 'FILE_PICKER') return '选择文件'
  if (type === 'SCREENSHOT') return '截图'
  return '步骤'
}

function getStepCardTypeTone(type: WebUiStepType) {
  if (['CLICK', 'DOUBLE_CLICK', 'RIGHT_CLICK', 'HOVER', 'DRAG_TO', 'DRAG_COORDINATES', 'CLEAR'].includes(type)) return 'success'
  if (['FILL', 'SELECT', 'FILE_UPLOAD', 'FILE_PICKER', 'PRESS_KEY'].includes(type)) return 'primary'
  if (['ASSERT_VISIBLE', 'ASSERT_TEXT', 'ASSERT_URL', 'ASSERT_TITLE', 'ASSERT_ATTRIBUTE', 'ASSERT_COUNT'].includes(type)) return 'warning'
  return 'default'
}

function getStepFigmaTypeMeta(type: WebUiStepType) {
  const tone = getStepCardTypeTone(type)
  if (type === 'OPEN') {
    return { color: '#165DFF', background: '#E8F3FF', icon: Globe2 }
  }
  if (tone === 'success') {
    return { color: '#00B42A', background: '#E8FFEA', icon: MousePointer }
  }
  if (tone === 'primary') {
    return { color: '#7816FF', background: '#F5E8FF', icon: LucideType }
  }
  if (tone === 'warning') {
    return { color: '#0FC6C2', background: '#E8FFFB', icon: CheckCircle }
  }
  if (type === 'WAIT_FOR') return { color: '#FF7D00', background: '#FFF3E8', icon: Timer }
  if (type === 'SCREENSHOT') return { color: '#4E5969', background: '#F2F3F5', icon: Camera }
  return { color: '#FAAD14', background: '#FFFBE8', icon: Variable }
}





































async function focusSelectedUploadRepairAction() {
  if (uploadRepairFocusTimer) {
    window.clearTimeout(uploadRepairFocusTimer)
    uploadRepairFocusTimer = null
  }
  await nextTick()
  const step = selectedStep.value
  if (!step || step.type !== 'FILE_UPLOAD' || !selectedStepUploadReplayIssue.value) {
    uploadRepairFocusActive.value = false
    return
  }
  const panel = uploadRepairPanelRef.value
  if (!panel) {
    return
  }
  panel.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  uploadRepairFocusActive.value = true
  const primaryAction = panel.querySelector('button')
  if (primaryAction instanceof HTMLButtonElement) {
    primaryAction.focus()
  }
  uploadRepairFocusTimer = window.setTimeout(() => {
    uploadRepairFocusActive.value = false
    uploadRepairFocusTimer = null
  }, 2200)
}

function getStepSummary(step: EditableStep) {
  const target = getStepTargetText(step)
  const input = getStepInputPreview(step)

  if (step.type === 'OPEN') return input ? `打开 ${input}` : '打开页面'
  if (step.type === 'CLICK') return `点击 ${target || '元素'}`
  if (step.type === 'DOUBLE_CLICK') return `双击 ${target || '元素'}`
  if (step.type === 'RIGHT_CLICK') return `右键 ${target || '元素'}`
  if (step.type === 'HOVER') return `悬停 ${target || '元素'}`
  if (step.type === 'DRAG_TO') return `拖拽 ${target || '元素'} 到 ${input || '目标'}`
  if (step.type === 'DRAG_COORDINATES') return `坐标拖拽 ${target || '区域'}：${input || '起点到终点'}`
  if (step.type === 'CLEAR') return `清空 ${target || '输入框'}`
  if (step.type === 'FILL') return `输入 ${input || '文本'}`
  if (step.type === 'SELECT') return `选择 ${input || '选项'}`
  if (step.type === 'FILE_UPLOAD') return `上传 ${input || '文件'}`
  if (step.type === 'FILE_PICKER') return `选择 ${input || '文件'}`
  if (step.type === 'PRESS_KEY') return `按下 ${input || '按键'}`
  if (step.type === 'WAIT_FOR') return `等待 ${target || '元素'} 出现`
  if (step.type === 'ASSERT_VISIBLE') return `断言 ${target || '元素'} 可见`
  if (step.type === 'ASSERT_TEXT') return `断言文本包含 ${input || '期望文本'}`
  if (step.type === 'ASSERT_URL') return `断言 URL 包含 ${input || '关键字'}`
  if (step.type === 'ASSERT_TITLE') return `断言标题包含 ${input || '关键字'}`
  if (step.type === 'ASSERT_ATTRIBUTE') return `断言属性 ${input || '期望值'}`
  if (step.type === 'ASSERT_COUNT') return `断言数量 ${input || '表达式'}`
  if (step.type === 'SCREENSHOT') return '保存当前页面截图'
  return '未配置步骤'
}



onMounted(() => {
  void loadDetail()
  void refreshRecordingStatus({ silent: true, recoverStopped: false })
})

onBeforeUnmount(() => {
  if (uploadRepairFocusTimer) {
    window.clearTimeout(uploadRepairFocusTimer)
  }
  if (recordingReplayRepairFocusTimer) {
    window.clearTimeout(recordingReplayRepairFocusTimer)
  }
  stopLocalRunnerTaskRefresh()
  stopRecordingStatusRefresh()
  flushRecordingDraftPersist()
})

watch(
  () => [props.workspaceCode, caseId.value] as const,
  () => {
    uploadArtifactBindings.value = {}
  },
)

watch(
  () => [props.workspaceReady, props.workspaceCode, caseId.value, route.query.stepId] as const,
  () => {
    void loadDetail()
  },
)

watch(
  form,
  () => {
    schedulePersistRecordingDraft()
  },
  { deep: true },
)

watch(
  () => form.value.steps.length,
  () => {
    selectedStepIndex.value = form.value.steps.length ? Math.min(selectedStepIndex.value, form.value.steps.length - 1) : 0
    normalizeStepSelection()
  },
)

</script>

<template>
  <div class="web-ui-case-detail">
    <input
      ref="uploadFileInputRef"
      class="web-ui-case-detail__hidden-file"
      type="file"
      @change="handleUploadFileSelected"
    />

    <nav class="web-ui-case-detail__module-tabs" aria-label="Web UI 自动化模块">
      <button
        v-for="tab in webUiModuleTabs"
        :key="tab.key"
        type="button"
        :class="{ 'is-active': tab.key === 'cases' }"
        @click="navigateWebUiModuleTab(tab)"
      >
        {{ tab.label }}
      </button>
    </nav>

    <aside v-if="!loading && !errorMessage && canExecute" class="web-ui-case-detail__figma-quick-run web-ui-case-detail__figma-quick-run--fixed" aria-label="快速运行">
      <p>快速运行</p>
      <el-select :suffix-icon="AppSelectChevron" v-model="quickRunEnvironmentId" :loading="loadingRunOptions" aria-label="执行环境">
        <el-option label="使用用例配置" :value="0" />
        <el-option v-for="item in enabledRunEnvironments" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-select :suffix-icon="AppSelectChevron" v-model="form.browserType" aria-label="浏览器">
        <el-option v-for="item in WEB_UI_BROWSER_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <button type="button" class="web-ui-case-detail__quick-run-button" :disabled="saving || running || localRunning" @click="runCase(false)"><Play />运行此用例</button>
      <span class="web-ui-case-detail__quick-run-divider" />
      <div class="web-ui-case-detail__quick-run-stats">
        <div><span>步骤数</span><strong>{{ form.steps.length }}</strong></div>
        <div><span>已启用</span><strong>{{ enabledStepCount }}</strong></div>
        <div><span>最近结果</span><strong :class="`is-${figmaEditorRunStatus.tone}`">{{ figmaEditorRunStatus.label }}</strong></div>
        <div><span>最近运行</span><strong>{{ formatFigmaQuickRunTime(figmaRecentRunTime) }}</strong></div>
      </div>
    </aside>

    <div class="web-ui-case-detail__toolbar">
      <div class="web-ui-case-detail__title">
        <button class="web-ui-case-detail__back" type="button" @click="backToList">
          <ChevronLeft />
          返回列表
        </button>
        <span class="web-ui-case-detail__divider" />
        <h2>{{ form.name || 'Web UI 用例详情' }}</h2>
        <span class="web-ui-case-detail__status" :class="`is-${figmaEditorRunStatus.tone}`">
          {{ figmaEditorRunStatus.label }}
        </span>
      </div>
      <div class="web-ui-case-detail__actions">
        <button
          v-if="canEdit"
          type="button"
          class="web-ui-case-detail__record-action"
          :disabled="saving || running || localRunning || recordingCapturing || recordingInProgress"
          @click="openRecordingPage"
        >
          <i />
          重新录制
        </button>
        <button v-if="canEdit" type="button" class="web-ui-case-detail__editor-button" :disabled="recordingOpening || recordingCapturing || recordingInProgress" @click="startRecordingSteps"><CirclePlus />追加录制</button>
        <span v-if="canEdit || canExecute" class="web-ui-case-detail__divider" />
        <button v-if="canExecute" type="button" class="web-ui-case-detail__editor-button" :disabled="!selectedStep || saving || running || localRunning" @click="debugSelectedStep"><SkipForward />单步调试</button>
        <button v-if="canExecute" type="button" class="web-ui-case-detail__editor-button" :disabled="saving || running" @click="runCase(true)"><Play />整体回放</button>
        <span class="web-ui-case-detail__divider" />
        <button v-if="canExecute" type="button" class="web-ui-case-detail__editor-button is-primary" :disabled="saving || running || localRunning" @click="debugCurrentDraft"><Play />调试运行</button>
        <button v-if="canEdit" type="button" class="web-ui-case-detail__editor-button" :disabled="loading || running || localRunning" @click="() => saveCase()"><Save />保存</button>
      </div>
    </div>

    <div class="web-ui-case-detail__tabs">
      <button
        type="button"
        :class="{ 'is-active': detailActiveTab === 'steps' }"
        @click="detailActiveTab = 'steps'"
      >
        测试步骤 ({{ form.steps.length }})
      </button>
      <button
        type="button"
        :class="{ 'is-active': detailActiveTab === 'info' }"
        @click="detailActiveTab = 'info'"
      >
        基本信息
      </button>
      <button
        type="button"
        :class="{ 'is-active': detailActiveTab === 'settings' }"
        @click="detailActiveTab = 'settings'"
      >
        运行设置
      </button>
    </div>

    <AppLoadingState v-if="loading" title="正在加载 Web UI 用例" description="正在读取基础信息、步骤和最近一次执行记录。" />
    <AppEmptyState v-else-if="errorMessage" title="用例加载失败" :description="errorMessage">
      <template #actions>
        <AppButton @click="loadDetail">重新加载</AppButton>
        <AppButton type="primary" @click="backToList">返回列表</AppButton>
      </template>
    </AppEmptyState>

    <template v-else>
      <div v-if="detailActiveTab === 'steps'" class="web-ui-case-detail__body web-ui-case-detail__body--figma">
        <section class="web-ui-case-detail__figma-main web-ui-case-detail__figma-main--steps">
          <section v-if="figmaAiSuggestionsVisible && visibleFigmaStepSuggestions.length" class="web-ui-case-detail__ai-suggestions">
            <header @click="figmaAiSuggestionsExpanded = !figmaAiSuggestionsExpanded">
              <Sparkles />
              <strong>AI 步骤优化建议 <span>· {{ visibleFigmaStepSuggestions.length }} 条</span></strong>
              <button type="button" @click.stop="ignoreAllFigmaAiSuggestions">忽略全部</button>
              <ChevronDown :class="{ 'is-expanded': figmaAiSuggestionsExpanded }" />
            </header>
            <div v-show="figmaAiSuggestionsExpanded">
              <article v-for="suggestion in visibleFigmaStepSuggestions" :key="suggestion.key">
                <em :class="`is-${suggestion.tone}`">{{ suggestion.tag }}</em>
                <div class="web-ui-case-detail__ai-suggestion-copy">
                  <p><code>{{ suggestion.target }}</code>{{ suggestion.message }}</p>
                  <small>理由：{{ suggestion.reason }}</small>
                </div>
                <span class="web-ui-case-detail__ai-suggestion-actions">
                  <button type="button" class="is-adopt" :disabled="saving" @click="adoptFigmaAiSuggestion(suggestion.key)">采纳</button>
                  <button type="button" class="is-ignore" :disabled="saving" @click="ignoreFigmaAiSuggestion(suggestion.key)">忽略</button>
                </span>
              </article>
            </div>
          </section>
          <div class="web-ui-case-detail__steps-toolbar">
            <p>拖拽调整步骤顺序，点击步骤行进入详细编辑</p>
            <div>
              <button type="button" class="web-ui-case-detail__secondary-action" @click="selectedStepIndex = 0"><RotateCcw />重置</button>
              <button type="button" class="web-ui-case-detail__primary-action" @click="addStep">
                <LucidePlus />
                添加步骤
              </button>
            </div>
          </div>

          <WebUiCaseStepListPanel
            :items="figmaStepListItems"
            @select="toggleFigmaStepSelection"
            @enabled-change="setStepEnabled($event.index, $event.enabled)"
            @move="moveStep($event.index, $event.direction)"
            @copy="copyStepAt"
            @delete="removeStepAt"
            @add="addStep"
          />
        </section>

        <aside class="web-ui-case-detail__figma-quick-run web-ui-case-detail__figma-quick-run--legacy" aria-label="快速运行">
          <p>快速运行</p>
          <el-select :suffix-icon="AppSelectChevron" v-model="quickRunEnvironmentId" :loading="loadingRunOptions" aria-label="执行环境">
            <el-option label="使用用例配置" :value="0" />
            <el-option v-for="item in enabledRunEnvironments" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
          <el-select :suffix-icon="AppSelectChevron" v-model="form.browserType" aria-label="浏览器">
            <el-option v-for="item in WEB_UI_BROWSER_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <button type="button" class="web-ui-case-detail__quick-run-button" :disabled="saving || running || localRunning" @click="runCase(false)"><Play />运行此用例</button>
          <span class="web-ui-case-detail__quick-run-divider" />
          <div class="web-ui-case-detail__quick-run-stats">
            <div><span>步骤数</span><strong>{{ form.steps.length }}</strong></div>
            <div><span>已启用</span><strong>{{ enabledStepCount }}</strong></div>
            <div><span>最近结果</span><strong :class="`is-${figmaEditorRunStatus.tone}`">{{ figmaEditorRunStatus.label }}</strong></div>
            <div><span>最近运行</span><strong>{{ formatFigmaQuickRunTime(figmaRecentRunTime) }}</strong></div>
          </div>
        </aside>
      </div>

      <div v-else class="web-ui-case-detail__body web-ui-case-detail__body--figma">
        <section v-if="detailActiveTab === 'info'" class="web-ui-case-detail__tab-panel">
          <div class="web-ui-case-detail__form-card">
            <label>
              <span>用例名称</span>
              <el-input v-model="form.name" maxlength="80" clearable />
            </label>
            <label>
              <span>所属目录</span>
              <el-input v-model="form.moduleName" maxlength="80" clearable />
            </label>
            <label>
              <span>优先级</span>
              <el-input :model-value="'P1'" readonly />
            </label>
            <label>
              <span>浏览器</span>
              <el-input :model-value="WEB_UI_BROWSER_OPTIONS.find(item => item.value === form.browserType)?.label || form.browserType" readonly />
            </label>
            <label>
              <span>创建人</span>
              <el-input :model-value="props.workspaceCode || '-'" readonly />
            </label>
            <label>
              <span>状态</span>
              <el-input :model-value="form.status === 'ENABLED' ? '已启用' : '已停用'" readonly />
            </label>
            <label class="is-full">
              <span>标签</span>
              <el-input v-model="form.description" maxlength="500" clearable />
            </label>
          </div>
        </section>

        <section v-else class="web-ui-case-detail__tab-panel">
          <div class="web-ui-case-detail__form-card">
            <label>
              <span>执行环境</span>
              <el-select :suffix-icon="AppSelectChevron" v-model="quickRunEnvironmentId" :loading="loadingRunOptions">
                <el-option label="使用用例配置" :value="0" />
                <el-option v-for="item in enabledRunEnvironments" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </label>
            <label>
              <span>浏览器</span>
              <el-select :suffix-icon="AppSelectChevron" v-model="form.browserType">
                <el-option v-for="item in WEB_UI_BROWSER_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </label>
            <label>
              <span>默认超时时长 (ms)</span>
              <el-input v-model.number="form.defaultTimeoutMs" type="number" />
            </label>
            <label>
              <span>失败重试次数</span>
              <el-input v-model.number="caseRetryCount" type="number" />
            </label>
            <label>
              <span>截图策略</span>
              <el-select :suffix-icon="AppSelectChevron" v-model="caseScreenshotPolicy">
                <el-option v-for="item in WEB_UI_SCREENSHOT_POLICY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </label>
            <label>
              <span>变量集</span>
              <el-select :suffix-icon="AppSelectChevron" v-model="caseVariableSetId" :loading="loadingRunOptions">
                <el-option label="默认变量集" :value="0" />
                <el-option v-for="item in enabledRunVariableSets" :key="item.id" :label="item.paramName" :value="item.id" />
              </el-select>
            </label>
          </div>
        </section>

        <aside class="web-ui-case-detail__figma-quick-run web-ui-case-detail__figma-quick-run--legacy" aria-label="快速运行">
          <p>快速运行</p>
          <el-select :suffix-icon="AppSelectChevron" v-model="quickRunEnvironmentId" :loading="loadingRunOptions" aria-label="执行环境">
            <el-option label="使用用例配置" :value="0" />
            <el-option v-for="item in enabledRunEnvironments" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
          <el-select :suffix-icon="AppSelectChevron" v-model="form.browserType" aria-label="浏览器">
            <el-option v-for="item in WEB_UI_BROWSER_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <button type="button" class="web-ui-case-detail__quick-run-button" :disabled="saving || running || localRunning" @click="runCase(false)"><Play />运行此用例</button>
          <span class="web-ui-case-detail__quick-run-divider" />
          <div class="web-ui-case-detail__quick-run-stats">
            <div><span>步骤数</span><strong>{{ form.steps.length }}</strong></div>
            <div><span>已启用</span><strong>{{ enabledStepCount }}</strong></div>
            <div><span>最近结果</span><strong :class="`is-${figmaEditorRunStatus.tone}`">{{ figmaEditorRunStatus.label }}</strong></div>
            <div><span>最近运行</span><strong>{{ formatFigmaQuickRunTime(figmaRecentRunTime) }}</strong></div>
          </div>
        </aside>
      </div>
    </template>

    <WebUiElementPickerDialog
      v-model="elementPickerVisible"
      :workspace-code="workspaceCode"
      @select="applyElementToSelectedStep"
    />
  </div>
</template>

<style scoped>
.web-ui-case-detail,
.web-ui-case-detail__body,
.web-ui-case-detail__editor,
.web-ui-case-detail__steps,
.web-ui-case-detail__inspector {
  min-width: 0;
  min-height: 0;
}

.web-ui-case-detail {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: var(--app-space-4);
}

.web-ui-case-detail__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--app-space-4);
}

.web-ui-case-detail__title,
.web-ui-case-detail__actions,
.web-ui-case-detail__section-title,
.web-ui-case-detail__step-actions {
  display: flex;
  align-items: center;
  gap: var(--app-space-3);
}

.web-ui-case-detail__title {
  min-width: 0;
}

.web-ui-case-detail__title h2,
.web-ui-case-detail__section h3 {
  margin: 0;
  color: var(--app-text-primary);
  font-size: var(--app-font-size-lg);
  line-height: var(--app-line-height-lg);
}

.web-ui-case-detail__title h2 {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.web-ui-case-detail__title p,
.web-ui-case-detail__section-title p,
.web-ui-case-detail__panel-header p {
  margin: var(--app-space-1) 0 0;
  color: var(--app-text-muted);
  font-size: var(--app-font-size-sm);
}

.web-ui-case-detail__actions {
  flex-wrap: wrap;
  justify-content: flex-end;
}

.web-ui-case-detail__hidden-file {
  display: none;
}

.web-ui-case-detail__body {
  display: grid;
  flex: 1;
  grid-template-columns: minmax(280px, 300px) minmax(360px, 1fr) minmax(240px, 280px);
  gap: var(--app-space-4);
}




.web-ui-step-list-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--app-space-2);
  padding: var(--app-space-2);
  border: 1px solid var(--app-border-soft);
  border-radius: var(--app-radius-sm);
  background: var(--app-bg-muted);
}

.web-ui-step-list-toolbar :deep(.el-checkbox) {
  height: 28px;
  margin-right: var(--app-space-1);
}

.web-ui-step-list__group {
  display: grid;
  gap: var(--app-space-2);
}

.web-ui-step-list__group-header {
  display: grid;
  grid-template-columns: 18px auto minmax(0, 1fr);
  align-items: center;
  gap: var(--app-space-2);
  width: 100%;
  padding: var(--app-space-2);
  border: 1px solid var(--app-border-soft);
  border-radius: var(--app-radius-sm);
  background: var(--app-bg-muted);
  color: var(--app-text-secondary);
  cursor: pointer;
  text-align: left;
}

.web-ui-step-list__group-header:hover,
.web-ui-step-list__group-header:focus-visible {
  border-color: var(--app-primary);
  color: var(--app-primary);
  outline: none;
}

.web-ui-step-list__group-header strong {
  color: var(--app-text-primary);
  font-size: var(--app-font-size-sm);
}

.web-ui-step-list__group-header small {
  overflow: hidden;
  font-size: var(--app-font-size-xs);
  text-align: right;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.web-ui-step-list__group-body {
  display: grid;
  gap: var(--app-space-2);
}


.web-ui-step-list__select {
  display: inline-flex;
  width: 22px;
  height: 24px;
  align-items: center;
  justify-content: center;
}

.web-ui-step-list__select :deep(.el-checkbox__label) {
  display: none;
}


.web-ui-case-detail {
  gap: 0;
  overflow: hidden;
  position: relative;
  background: #ffffff;
}

.web-ui-case-detail__toolbar {
  min-height: 54px;
  flex: 0 0 auto;
  margin-right: 210px;
  padding: 11px 20px;
  border-bottom: 1px solid #e5e6eb;
  background: #ffffff;
}

.web-ui-case-detail__title {
  gap: 10px;
}

.web-ui-case-detail__back {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 0;
  border: 0;
  background: transparent;
  color: #86909c;
  cursor: pointer;
  font-size: 13px;
  line-height: 20px;
  transition: color .16s ease;
}

.web-ui-case-detail__back:hover {
  color: #0fc6c2;
}

.web-ui-case-detail__back svg {
  width: 14px;
  height: 14px;
}

.web-ui-case-detail__divider {
  width: 1px;
  height: 20px;
  background: #e5e6eb;
}

.web-ui-case-detail__title h2 {
  max-width: 420px;
  color: #1d2129;
  font-size: 14px;
  font-weight: 600;
  line-height: 20px;
}

.web-ui-case-detail__status {
  display: inline-flex;
  height: 20px;
  align-items: center;
  padding: 0 8px;
  border-radius: 4px;
  background: #e8ffea;
  color: #00b42a;
  font-size: 11px;
  font-weight: 600;
}

.web-ui-case-detail__status.is-disabled {
  background: #f2f3f5;
  color: #86909c;
}

.web-ui-case-detail__status.is-danger {
  background: #ffe8e8;
  color: #f53f3f;
}

.web-ui-case-detail__status.is-running {
  background: #e8f3ff;
  color: #165dff;
}

.web-ui-case-detail__status.is-pending {
  background: #f2f3f5;
  color: #86909c;
}

.web-ui-case-detail__actions {
  flex-wrap: nowrap;
  gap: 8px;
}

.web-ui-case-detail__actions :deep(.app-button) {
  height: 28px;
  min-height: 28px;
  padding: 0 10px;
  border-radius: 8px;
  font-size: 12px;
  font-weight: 500;
}

.web-ui-case-detail__actions :deep(.app-button.el-button--primary) {
  border-color: #0fc6c2;
  background: #0fc6c2;
}

.web-ui-case-detail__record-action {
  display: inline-flex;
  height: 28px;
  align-items: center;
  gap: 6px;
  padding: 0 10px;
  border: 1px solid rgba(245, 63, 63, .25);
  border-radius: 8px;
  background: rgba(245, 63, 63, .06);
  color: #f53f3f;
  cursor: pointer;
  font-size: 12px;
  font-weight: 500;
  line-height: 18px;
}

.web-ui-case-detail__record-action:hover:not(:disabled) {
  background: rgba(245, 63, 63, .1);
}

.web-ui-case-detail__record-action:disabled {
  cursor: not-allowed;
  opacity: .55;
}

.web-ui-case-detail__record-action i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.web-ui-case-detail__tabs {
  display: flex;
  height: 36px;
  flex: 0 0 auto;
  margin-right: 210px;
  align-items: center;
  padding: 0 20px;
  border-bottom: 1px solid #e5e6eb;
  background: #ffffff;
}

.web-ui-case-detail__tabs button {
  height: 36px;
  padding: 0 14px;
  border: 0;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: #86909c;
  cursor: pointer;
  font-size: 13px;
  font-weight: 500;
  line-height: 20px;
}

.web-ui-case-detail__tabs button.is-active {
  border-bottom-color: #0fc6c2;
  color: #0fc6c2;
}

.web-ui-case-detail__body {
  display: flex;
  gap: 0;
  overflow: hidden;
  background: #f4f6fa;
}



.web-ui-case-detail__tab-panel {
  flex: 1;
  overflow: auto;
  padding: 17.5px;
  background: #f4f6fa;
}

.web-ui-case-detail__form-card {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  padding: 18.5px;
  border: 1px solid #e5e6eb;
  border-radius: 8px;
  background: #ffffff;
}

.web-ui-case-detail__form-card label {
  display: grid;
  gap: 6px;
}

.web-ui-case-detail__form-card label.is-full {
  grid-column: 1 / -1;
}

.web-ui-case-detail__form-card label > span {
  color: #4e5969;
  font-size: 12px;
  font-weight: 500;
  line-height: 18px;
}

.web-ui-case-detail__form-card :deep(.el-input__wrapper),
.web-ui-case-detail__form-card :deep(.el-select__wrapper),
.web-ui-case-detail__form-card :deep(.el-input-number) {
  min-height: 31.5px;
  border-radius: 7px;
}

.web-ui-case-detail__body--tab {
  display: flex;
  gap: 0;
  background: #f4f6fa;
}

.web-ui-case-detail__body--tab .web-ui-case-detail__tab-panel {
  min-width: 0;
}

.web-ui-case-detail__inspector--quick {
  padding: 14px 15px;
}


.web-ui-case-detail__inspector--quick :deep(.el-select__wrapper),
.web-ui-case-detail__inspector--quick :deep(.el-input__wrapper) {
  min-height: 28px;
  border-radius: 7px;
}

.web-ui-case-detail__inspector--quick :deep(.app-button) {
  width: 100%;
  min-height: 28px;
  border-radius: 7px;
  font-size: 12px;
  font-weight: 600;
}

.web-ui-quick-run-stat {
  display: flex;
  min-height: 16.5px;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.web-ui-quick-run-stat + .web-ui-quick-run-stat {
  margin-top: 7px;
}

.web-ui-quick-run-stat span {
  color: #86909c;
  font-size: 11px;
  line-height: 16.5px;
}

.web-ui-quick-run-stat strong {
  min-width: 0;
  overflow: hidden;
  color: #1d2129;
  font-size: 11px;
  font-weight: 500;
  line-height: 16.5px;
  text-align: right;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Figma UICaseEditor: one scrollable editor column plus a fixed 210px quick-run rail. */
.web-ui-case-detail__body--figma {
  display: flex;
  min-height: 0;
  padding-right: 210px;
  gap: 0;
  overflow: hidden;
  background: #f4f6fa;
}

.web-ui-case-detail__module-tabs {
  display: flex;
  height: 44px;
  flex: 0 0 auto;
  align-items: center;
  padding: 0 17.5px;
  border-bottom: 1px solid #e5e6eb;
  background: #ffffff;
}

.web-ui-case-detail__module-tabs button {
  height: 44px;
  padding: 0 14px;
  border: 0;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: #86909c;
  cursor: pointer;
  font-size: 13px;
  font-weight: 500;
  line-height: 19.5px;
}

.web-ui-case-detail__module-tabs button.is-active {
  border-bottom-color: #0fc6c2;
  color: #0fc6c2;
}

.web-ui-case-detail__figma-main {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  overflow: auto;
  padding: 20px;
}

.web-ui-case-detail__figma-main--steps {
  gap: 16px;
}

.web-ui-case-detail__steps-toolbar {
  display: flex;
  min-height: 28px;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.web-ui-case-detail__ai-suggestions {
  overflow: hidden;
  border: 1px solid rgba(15, 198, 194, .31);
  border-radius: 8px;
  background: #ffffff;
}

.web-ui-case-detail__ai-suggestions header {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 38px;
  padding: 0 16px;
  border-bottom: 1px solid rgba(15, 198, 194, .18);
  background: rgba(15, 198, 194, .05);
}

.web-ui-case-detail__ai-suggestions header svg {
  width: 13px;
  height: 13px;
  color: #0fc6c2;
}

.web-ui-case-detail__ai-suggestions header strong {
  flex: 1;
  color: #1d2129;
  font-size: 12px;
  font-weight: 600;
  line-height: 18px;
}

.web-ui-case-detail__ai-suggestions header strong span {
  color: #86909c;
  font-weight: 400;
}

.web-ui-case-detail__ai-suggestions header button {
  padding: 2px 8px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: #86909c;
  cursor: pointer;
  font-size: 11px;
}

.web-ui-case-detail__ai-suggestions > div {
  display: grid;
  background: #fafffe;
}

.web-ui-case-detail__ai-suggestions article {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 12px 16px;
  border-bottom: 1px solid #f2f3f5;
}

.web-ui-case-detail__ai-suggestions article:last-child {
  border-bottom: 0;
}

.web-ui-case-detail__ai-suggestions article em {
  flex: 0 0 auto;
  margin-top: 2px;
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 10px;
  font-style: normal;
  font-weight: 600;
  line-height: 14px;
}

.web-ui-case-detail__ai-suggestions article em.is-purple {
  background: #f5e8ff;
  color: #7816ff;
}

.web-ui-case-detail__ai-suggestions article em.is-cyan {
  background: #e8fffb;
  color: #0fc6c2;
}

.web-ui-case-detail__ai-suggestions article em.is-warning {
  background: #fff3e8;
  color: #ff7d00;
}

.web-ui-case-detail__ai-suggestion-copy {
  flex: 1;
  min-width: 0;
}

.web-ui-case-detail__ai-suggestions article p {
  margin: 0;
  color: #1d2129;
  font-size: 12px;
  line-height: 18px;
}

.web-ui-case-detail__ai-suggestion-copy small {
  display: block;
  margin-top: 4px;
  color: #86909c;
  font-size: 11px;
  line-height: 16px;
}

.web-ui-case-detail__ai-suggestions article code {
  margin-right: 6px;
  padding: 1px 5px;
  border-radius: 4px;
  background: #f2f3f5;
  color: #4e5969;
  font-family: var(--app-font-family-mono);
  font-size: 10px;
}

.web-ui-case-detail__ai-suggestions article button {
  height: 24px;
  flex: 0 0 auto;
  padding: 0 10px;
  border: 0;
  border-radius: 6px;
  background: rgba(15, 198, 194, .09);
  color: #0fc6c2;
  cursor: pointer;
  font-size: 11px;
  font-weight: 500;
}

.web-ui-case-detail__steps-toolbar p {
  margin: 0;
  color: #86909c;
  font-size: 13px;
  line-height: 20px;
}

.web-ui-case-detail__steps-toolbar > div {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 8px;
}

.web-ui-case-detail__secondary-action,
.web-ui-case-detail__primary-action,
.web-ui-case-detail__quick-run-button {
  display: inline-flex;
  height: 28px;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 0 10px;
  border-radius: 8px;
  cursor: pointer;
  font-size: 12px;
  font-weight: 500;
  line-height: 18px;
  transition: background-color .16s ease, border-color .16s ease, color .16s ease;
}

.web-ui-case-detail__secondary-action {
  border: 1px solid #e5e6eb;
  background: #ffffff;
  color: #4e5969;
}

.web-ui-case-detail__secondary-action:hover {
  background: #f4f6fa;
}

.web-ui-case-detail__primary-action {
  border: 1px solid #0fc6c2;
  background: #0fc6c2;
  color: #ffffff;
}

.web-ui-case-detail__primary-action:hover,
.web-ui-case-detail__quick-run-button:hover:not(:disabled) {
  border-color: #0bb8b4;
  background: #0bb8b4;
}

.web-ui-case-detail__primary-action svg {
  width: 14px;
  height: 14px;
}

.web-ui-case-detail__body--figma .web-ui-case-detail__tab-panel {
  min-width: 0;
  flex: 1;
  overflow: auto;
  padding: 17.5px;
  background: #f4f6fa;
}

.web-ui-case-detail__body--figma .web-ui-case-detail__form-card {
  gap: 14px;
  padding: 18.5px;
  border-radius: 8px;
}

.web-ui-case-detail__body--figma .web-ui-case-detail__form-card label {
  gap: 5.25px;
}

.web-ui-case-detail__figma-quick-run {
  position: absolute;
  z-index: 2;
  top: 44px;
  right: 0;
  bottom: 0;
  display: flex;
  width: 210px;
  min-width: 210px;
  flex-direction: column;
  gap: 10.5px;
  overflow: auto;
  padding: 14px 15px;
  border-left: 1px solid #e5e6eb;
  background: #ffffff;
}

.web-ui-case-detail__figma-quick-run--legacy {
  display: none;
}

.web-ui-case-detail__figma-quick-run > p {
  margin: 0;
  color: #4e5969;
  font-size: 12px;
  font-weight: 600;
  line-height: 18px;
}

.web-ui-case-detail__figma-quick-run :deep(.el-select__wrapper) {
  min-height: 28px;
  border-radius: 7px;
}

.web-ui-case-detail__figma-quick-run :deep(.el-select__selected-item) {
  font-size: 12px;
}

.web-ui-case-detail__quick-run-button {
  width: 100%;
  border: 1px solid #0fc6c2;
  background: #0fc6c2;
  color: #ffffff;
  font-weight: 600;
}

.web-ui-case-detail__quick-run-button svg {
  width: 12px;
  height: 12px;
}

.web-ui-case-detail__quick-run-button:disabled {
  border-color: #c9cdd4;
  background: #c9cdd4;
  cursor: not-allowed;
}

.web-ui-case-detail__quick-run-divider {
  display: block;
  height: 1px;
  margin: 0;
  background: #e5e6eb;
}

.web-ui-case-detail__quick-run-stats {
  display: grid;
  gap: 7px;
}

.web-ui-case-detail__quick-run-stats div {
  display: flex;
  min-width: 0;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  min-height: 16.5px;
}

.web-ui-case-detail__quick-run-stats span {
  color: #86909c;
  font-size: 11px;
  line-height: 16px;
}

.web-ui-case-detail__quick-run-stats strong {
  overflow: hidden;
  color: #1d2129;
  font-size: 11px;
  font-weight: 500;
  line-height: 16px;
  text-align: right;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.web-ui-case-detail__quick-run-stats strong.is-success {
  color: #00b42a;
}

.web-ui-case-detail__quick-run-stats strong.is-danger {
  color: #f53f3f;
}

.web-ui-case-detail__quick-run-stats strong.is-running {
  color: #165dff;
}

.web-ui-case-detail__editor-button {
  display: inline-flex;
  height: 28px;
  align-items: center;
  gap: 6px;
  padding: 0 10px;
  border: 1px solid #e5e6eb;
  border-radius: 8px;
  background: #ffffff;
  color: #4e5969;
  cursor: pointer;
  font-size: 12px;
  font-weight: 500;
  line-height: 18px;
}

.web-ui-case-detail__editor-button:hover:not(:disabled) {
  background: #f4f6fa;
}

.web-ui-case-detail__editor-button:disabled {
  cursor: not-allowed;
  opacity: .55;
}

.web-ui-case-detail__editor-button.is-primary {
  border-color: #0fc6c2;
  background: #0fc6c2;
  color: #ffffff;
}

.web-ui-case-detail__editor-button.is-primary:hover:not(:disabled) {
  background: #0bb8b4;
}

.web-ui-case-detail__editor-button svg {
  width: 11px;
  height: 11px;
}

.web-ui-case-detail__secondary-action svg {
  width: 11px;
  height: 11px;
}

.web-ui-case-detail__ai-suggestions header {
  cursor: pointer;
}

.web-ui-case-detail__ai-suggestions header > svg:last-child {
  color: #86909c;
  transition: transform .2s ease;
}

.web-ui-case-detail__ai-suggestions header > svg.is-expanded {
  transform: rotate(180deg);
}

.web-ui-case-detail__ai-suggestion-actions {
  display: flex;
  flex: 0 0 auto;
  gap: 4px;
}

.web-ui-case-detail__ai-suggestion-actions button {
  height: 24px;
  padding: 0 8px;
  border: 0;
  border-radius: 6px;
  cursor: pointer;
  font-size: 11px;
  font-weight: 500;
}

.web-ui-case-detail__ai-suggestion-actions .is-adopt {
  background: rgba(15, 198, 194, .09);
  color: #0fc6c2;
}

.web-ui-case-detail__ai-suggestion-actions .is-ignore {
  background: transparent;
  color: #86909c;
}

@media (max-width: 1240px) {
  .web-ui-case-detail__body {
    grid-template-columns: 300px minmax(0, 1fr);
  }

}

@media (max-width: 900px) {
  .web-ui-case-detail__toolbar,
  .web-ui-case-detail__title {
    align-items: stretch;
    flex-direction: column;
  }

  .web-ui-case-detail__actions {
    justify-content: flex-start;
  }

  .web-ui-case-detail__body,
  .web-ui-step-config__grid,
  .web-ui-upload-artifact {
    grid-template-columns: 1fr;
  }

}
</style>
