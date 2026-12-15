<script setup lang="ts">
import { defineAsyncComponent, nextTick, ref } from 'vue'

import type {
  ApiAutomationEnvironmentItem,
  ApiDefinitionCaseDetail,
  ApiDefinitionCaseItem,
  ApiDefinitionImportMode,
  ApiDefinitionItem,
  ApiKeyValueInput,
  ApiRequestBodyInput,
  ApiRunResult,
  SaveApiDefinitionCasePayload,
} from '@/entities/api-automation'
import type { MockApplicationItem, MockBusinessScenarioItem, ParamSetItem } from '@/entities/config'
import type { ApiBodyLanguage, ApiCaseDetailRequestTab, ApiImportInputMode, BodyType, RawBodyType } from './apiInterfaceTypes'
import type { FastExtractionConfig, FastExtractionMode } from './fastExtraction'
import type { DirectoryNode } from './lib/apiDirectoryTree'
import type { ApiDefinitionSaveDraft } from './lib/apiDefinitionSaveDialog'
import type { ApiSoftPromptInputType } from './lib/useApiSoftPrompt'
import type { EditorTab } from './lib/useApiRequestEditor'
const ApiBatchAddDialog = defineAsyncComponent(() => import('./ApiBatchAddDialog.vue'))
const ApiCaseCreateEditDialog = defineAsyncComponent(
  () => import('@/features/api-case-create-edit/ApiCaseCreateEditDialog.vue'),
)
const loadApiCaseDetailModule = () => import('./ApiCaseDetailModule.vue')
const ApiCaseDetailModule = defineAsyncComponent(loadApiCaseDetailModule)
const ApiDefinitionSaveDialog = defineAsyncComponent(() => import('./ApiDefinitionSaveDialog.vue'))
const ApiFastExtractionDrawer = defineAsyncComponent(() => import('./ApiFastExtractionDrawer.vue'))
const ApiImportDialog = defineAsyncComponent(() => import('./ApiImportDialog.vue'))
const ApiRunEnvironmentDrawer = defineAsyncComponent(() => import('./ApiRunEnvironmentDrawer.vue'))
const ApiSoftPromptDialog = defineAsyncComponent(() => import('./ApiSoftPromptDialog.vue'))

const softPromptVisible = defineModel<boolean>('softPromptVisible', { required: true })
const softPromptValue = defineModel<string>('softPromptValue', { required: true })
const importDialogVisible = defineModel<boolean>('importDialogVisible', { required: true })
const importMode = defineModel<ApiDefinitionImportMode>('importMode', { required: true })
const importInputMode = defineModel<ApiImportInputMode>('importInputMode', { required: true })
const importUrl = defineModel<string>('importUrl', { required: true })
const importDirectoryName = defineModel<string>('importDirectoryName', { required: true })
const definitionSaveDialogVisible = defineModel<boolean>('definitionSaveDialogVisible', { required: true })
const batchAddVisible = defineModel<boolean>('batchAddVisible', { required: true })
const batchAddText = defineModel<string>('batchAddText', { required: true })
const caseDialogVisible = defineModel<boolean>('caseDialogVisible', { required: true })
const fastExtractionVisible = defineModel<boolean>('fastExtractionVisible', { required: true })
const runEnvironmentDrawerVisible = defineModel<boolean>('runEnvironmentDrawerVisible', { required: true })
const selectedMockBusinessScenarioId = defineModel<number | null>('selectedMockBusinessScenarioId', { required: true })

interface ApiImportModuleOption {
  label: string
  value: string
  workspaceCode: string
}

interface ApiRunEnvironmentServiceItem {
  key: string
  name: string
  baseUrl: string
  isDefault?: boolean
}

interface ApiRunEnvironmentHeaderItem {
  key: string
  value: string
  enabled: boolean
}

const props = defineProps<{
  workspaceCode: string
  activeEditor: EditorTab | null
  softPromptTitle: string
  softPromptMessage: string
  softPromptPlaceholder: string
  softPromptInputType: ApiSoftPromptInputType
  softPromptError: string
  softPromptConfirmText: string
  softPromptCancelText: string
  importFileName: string
  importSubmitting: boolean
  importModuleOptions: ApiImportModuleOption[]
  directoryTree: DirectoryNode[]
  saving: boolean
  definitionSaveModuleCreating: boolean
  batchAddDialogTitle: string
  batchAddDialogHint: string
  batchAddDialogExamples: string[]
  batchAddDialogPlaceholder: string
  assertionConditionLabel: (condition?: string | null) => string
  assertionResultClass: (success?: boolean | null) => string
  assertionResultLabel: (success?: boolean | null) => string
  assertionTypeLabel: (type?: string | null) => string
  bodyLanguage: (type?: string | null) => ApiBodyLanguage
  bodyModes: Array<{ label: string; value: BodyType }>
  enabledRows: (rows?: ApiKeyValueInput[]) => ApiKeyValueInput[]
  formatCaseTags: (tags?: string[] | null) => string
  formatDateTime: (value?: string | null) => string
  formatDuration: (value?: number | null) => string
  formatFileSize: (size?: number | null) => string
  formatResponseSize: (size?: number | null) => string
  getModeBodyText: (body: ApiRequestBodyInput) => string
  isRawBodyType: (type?: string | null) => type is RawBodyType
  paramTypeOptions: string[]
  pickCaseDetailDefaultRequestTab: (detail: ApiDefinitionCaseDetail) => ApiCaseDetailRequestTab
  runResultClass: (result?: string | null) => string
  runResultLabel: (result?: string | null) => string
  statusTone: (status: number | null) => string
  toPrettyJson: (value: unknown) => string
  caseDialogMode: 'create' | 'edit'
  currentDefinitionSummary: () => ApiDefinitionItem | null
  editingCaseItem: ApiDefinitionCaseItem | null
  editingCaseDetail: ApiDefinitionCaseDetail | null
  currentCaseDraftDetail: () => ApiDefinitionCaseDetail | null
  caseDialogSaving: boolean
  caseDialogDebugRunning: boolean
  caseDialogDebugResult: ApiRunResult | null
  caseDialogDebugError: string
  caseDetailLoading: boolean
  caseDetailErrorMessage: string
  currentDefinitionWorkspaceLabel: string
  currentEnvironmentName: string
  currentVariableSetName: string
  latestResponseBody: string
  fastExtractionMode: FastExtractionMode
  fastExtractionConfig: FastExtractionConfig
  fastExtractionSource: 'assertion' | 'extractor'
  runEnvironmentDetailLoading: boolean
  runEnvironmentDetailErrorMessage: string
  selectedEnvironment: ApiAutomationEnvironmentItem | null
  runEnvironmentWorkspaceLabel: string
  runEnvironmentStatusLabel: string
  runEnvironmentServices: ApiRunEnvironmentServiceItem[]
  runEnvironmentDefaultParamSet: ParamSetItem | null
  runEnvironmentDefaultParamSetValueText: string
  runEnvironmentDefaultParamSetDescriptionText: string
  runEnvironmentMockApplication: MockApplicationItem | null
  runEnvironmentMockBusinessScenarios: MockBusinessScenarioItem[]
  selectedMockBusinessScenarioDescription: string
  runEnvironmentHeaders: ApiRunEnvironmentHeaderItem[]
  runEnvironmentTimeoutLabel: string
  runEnvironmentSslLabel: string
}>()

const emit = defineEmits<{
  confirmSoftPrompt: []
  cancelSoftPrompt: []
  importFileChange: [file: File | null]
  closeImport: []
  submitImport: []
  confirmDefinitionCreate: [payload: ApiDefinitionSaveDraft]
  createModuleFromSaveDialog: [payload: { name: string; parentId: number | null }]
  applyBatchAdd: []
  submitCaseDialog: [payload: SaveApiDefinitionCasePayload]
  debugCaseDialog: [payload: SaveApiDefinitionCasePayload]
  retryCaseDetail: []
  applyFastExtraction: [config: FastExtractionConfig, matchResult: string[]]
  configRunEnvironment: []
}>()

type ApiCaseDetailModuleRef = {
  open: (item: ApiDefinitionCaseItem) => Promise<void>
  refreshHistoriesIfViewing: (item: ApiDefinitionCaseItem, workspaceCode?: string) => Promise<void>
}

const caseDetailModuleRef = ref<ApiCaseDetailModuleRef | null>(null)
const caseDetailModuleVisible = ref(false)

async function open(item: ApiDefinitionCaseItem) {
  caseDetailModuleVisible.value = true
  await loadApiCaseDetailModule()
  await nextTick()
  await caseDetailModuleRef.value?.open(item)
}

function refreshHistoriesIfViewing(item: ApiDefinitionCaseItem, workspaceCode?: string) {
  return caseDetailModuleRef.value?.refreshHistoriesIfViewing(item, workspaceCode)
}

defineExpose({
  open,
  refreshHistoriesIfViewing,
})
</script>

<template>
  <ApiSoftPromptDialog
    v-if="softPromptVisible"
    v-model="softPromptVisible"
    v-model:value="softPromptValue"
    :title="props.softPromptTitle"
    :message="props.softPromptMessage"
    :placeholder="props.softPromptPlaceholder"
    :input-type="props.softPromptInputType"
    :error="props.softPromptError"
    :confirm-text="props.softPromptConfirmText"
    :cancel-text="props.softPromptCancelText"
    @confirm="emit('confirmSoftPrompt')"
    @cancel="emit('cancelSoftPrompt')"
  />

  <ApiImportDialog
    v-if="importDialogVisible"
    v-model="importDialogVisible"
    v-model:mode="importMode"
    v-model:input-mode="importInputMode"
    v-model:url="importUrl"
    v-model:directory-name="importDirectoryName"
    :file-name="props.importFileName"
    :submitting="props.importSubmitting"
    :module-options="props.importModuleOptions"
    @file-change="file => emit('importFileChange', file)"
    @close="emit('closeImport')"
    @submit="emit('submitImport')"
  />

  <ApiDefinitionSaveDialog
    v-if="definitionSaveDialogVisible"
    v-model="definitionSaveDialogVisible"
    :current-name="props.activeEditor?.detail.name"
    :request-path="props.activeEditor?.detail.requestConfig.path"
    :current-directory-name="props.activeEditor?.detail.directoryName"
    :selected-directory-name="''"
    :directory-tree="props.directoryTree"
    :submitting="props.saving"
    :module-creating="props.definitionSaveModuleCreating"
    @confirm="payload => emit('confirmDefinitionCreate', payload)"
    @create-module="payload => emit('createModuleFromSaveDialog', payload)"
  />

  <ApiBatchAddDialog
    v-if="batchAddVisible"
    v-model="batchAddVisible"
    v-model:text="batchAddText"
    :title="props.batchAddDialogTitle"
    :hint="props.batchAddDialogHint"
    :examples="props.batchAddDialogExamples"
    :placeholder="props.batchAddDialogPlaceholder"
    @submit="emit('applyBatchAdd')"
  />

  <ApiCaseDetailModule
    v-if="caseDetailModuleVisible"
    ref="caseDetailModuleRef"
    :workspace-code="props.workspaceCode"
    :active-editor-name="props.activeEditor?.detail.name || ''"
    :assertion-condition-label="props.assertionConditionLabel"
    :assertion-result-class="props.assertionResultClass"
    :assertion-result-label="props.assertionResultLabel"
    :assertion-type-label="props.assertionTypeLabel"
    :body-language="props.bodyLanguage"
    :body-modes="props.bodyModes"
    :enabled-rows="props.enabledRows"
    :format-case-tags="props.formatCaseTags"
    :format-date-time="props.formatDateTime"
    :format-duration="props.formatDuration"
    :format-file-size="props.formatFileSize"
    :format-response-size="props.formatResponseSize"
    :get-mode-body-text="props.getModeBodyText"
    :is-raw-body-type="props.isRawBodyType"
    :param-type-options="props.paramTypeOptions"
    :pick-case-detail-default-request-tab="props.pickCaseDetailDefaultRequestTab"
    :run-result-class="props.runResultClass"
    :run-result-label="props.runResultLabel"
    :status-tone="props.statusTone"
    :to-pretty-json="props.toPrettyJson"
  />

  <ApiCaseCreateEditDialog
    v-if="caseDialogVisible"
    v-model="caseDialogVisible"
    :mode="props.caseDialogMode"
    :definition="props.currentDefinitionSummary()"
    :case-item="props.editingCaseItem"
    :case-detail="props.editingCaseDetail"
    :case-draft-detail="props.caseDialogMode === 'create' ? props.currentCaseDraftDetail() : null"
    :saving="props.caseDialogSaving"
    :debug-running="props.caseDialogDebugRunning"
    :debug-result="props.caseDialogDebugResult"
    :debug-error="props.caseDialogDebugError"
    :loading-detail="props.caseDetailLoading"
    :detail-error-message="props.caseDetailErrorMessage"
    :default-workspace-code="props.workspaceCode"
    :workspace-display-name="props.currentDefinitionWorkspaceLabel"
    :environment-name="props.currentEnvironmentName"
    :variable-set-name="props.currentVariableSetName"
    @submit="payload => emit('submitCaseDialog', payload)"
    @debug="payload => emit('debugCaseDialog', payload)"
    @retry-detail="emit('retryCaseDetail')"
  />

  <ApiFastExtractionDrawer
    v-if="fastExtractionVisible"
    v-model:visible="fastExtractionVisible"
    :response="props.latestResponseBody"
    :mode="props.fastExtractionMode"
    :config="props.fastExtractionConfig"
    :source="props.fastExtractionSource"
    @apply="(config, matchResult) => emit('applyFastExtraction', config, matchResult)"
  />

  <ApiRunEnvironmentDrawer
    v-if="runEnvironmentDrawerVisible"
    v-model="runEnvironmentDrawerVisible"
    v-model:selected-mock-business-scenario-id="selectedMockBusinessScenarioId"
    :loading="props.runEnvironmentDetailLoading"
    :error-message="props.runEnvironmentDetailErrorMessage"
    :environment="props.selectedEnvironment"
    :workspace-label="props.runEnvironmentWorkspaceLabel"
    :status-label="props.runEnvironmentStatusLabel"
    :services="props.runEnvironmentServices"
    :default-param-set="props.runEnvironmentDefaultParamSet"
    :default-param-set-value-text="props.runEnvironmentDefaultParamSetValueText"
    :default-param-set-description-text="props.runEnvironmentDefaultParamSetDescriptionText"
    :mock-application="props.runEnvironmentMockApplication"
    :mock-business-scenarios="props.runEnvironmentMockBusinessScenarios"
    :selected-mock-business-scenario-description="props.selectedMockBusinessScenarioDescription"
    :headers="props.runEnvironmentHeaders"
    :timeout-label="props.runEnvironmentTimeoutLabel"
    :ssl-label="props.runEnvironmentSslLabel"
    @config="emit('configRunEnvironment')"
  />
</template>
