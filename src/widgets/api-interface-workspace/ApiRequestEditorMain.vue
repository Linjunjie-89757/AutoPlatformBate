<script setup lang="ts">
import ApiAssertionPanel from './ApiAssertionPanel.vue'
import ApiCaseListPanel from './ApiCaseListPanel.vue'
import ApiDefinitionPanel from './ApiDefinitionPanel.vue'
import ApiExtractorPanel from './ApiExtractorPanel.vue'
import ApiProcessorPanel from './ApiProcessorPanel.vue'
import ApiRequestConfigurationPanel from './ApiRequestConfigurationPanel.vue'
import ApiRequestContentTabs from './ApiRequestContentTabs.vue'
import ApiRequestToolbar from './ApiRequestToolbar.vue'
import ApiRequestSettingsPanel from './ApiRequestSettingsPanel.vue'
import ApiResponsePanel from './ApiResponsePanel.vue'
import type {
  ApiAssertionResult,
  ApiAutomationEnvironmentItem,
  ApiDefinitionCaseItem,
  ApiDefinitionDetail,
  ApiKeyValueInput,
  ApiRequestBodyInput,
  ApiRequestProcessorExtractItem,
  ApiRequestProcessorSqlExtractParam,
  ApiSchemaFieldInput,
} from '@/entities/api-automation'
import type {
  ApiBodyLanguage,
  ApiRequestContentTabItem,
  ApiRequestSettingsPatch,
  ApiRequestAuthConfig,
  ApiServiceOption,
  BodyJsonViewMode,
  BodyType,
  DefinitionSchemaViewMode,
  RequestContentTab,
  ResponseTab,
} from './apiInterfaceTypes'
import type { ApiAssertionConfig, ApiAssertionGroupConfig, ApiAssertionItemConfig } from './lib/useApiAssertionWorkspace'
import type { ApiExtractorConfig } from './lib/useApiExtractorWorkspace'
import type { DefinitionResponseSchemaGroup, DefinitionSchemaGroup } from './lib/useApiBodySchemaWorkspace'
import type { ApiProcessorOption, ApiProcessorPanelRow } from './apiProcessorTypes'
import type { EditorTab } from './lib/useApiRequestEditor'
import type { AssertionRunResultPresentation } from './lib/apiRunPreview'
import type { BatchAddTarget } from './lib/apiBatchAdd'

type Action = () => void | Promise<void>
type RequestProcessorStage = 'pre' | 'post'

const emit = defineEmits<{
  'update:activeTab': [tab: RequestContentTab]
  'update:responseTab': [tab: ResponseTab]
  'update:responseCollapsed': [collapsed: boolean]
  'update:method': [method: string]
  'update:path': [path: string]
  'update-request-settings': [settings: ApiRequestSettingsPatch]
  'update-request-auth': [authConfig: ApiRequestAuthConfig]
}>()

defineProps<{
  activeEditor: EditorTab
  environments: ApiAutomationEnvironmentItem[]
  serviceKey: string | null
  services: ApiServiceOption[]
  selectedEnvironment: ApiAutomationEnvironmentItem | null
  runOptionsLoading: boolean
  sending: boolean
  saving: boolean
  canCreate?: boolean
  canEdit?: boolean
  canDelete?: boolean
  canExecute?: boolean
  canExport?: boolean
  contentTabs: ApiRequestContentTabItem[]
  paramTypeOptions: string[]
  bodyModes: Array<{ label: string; value: BodyType }>
  activeBodyLanguage: ApiBodyLanguage
  bodySchemaFields: ApiSchemaFieldInput[]
  currentDefinitionWorkspaceLabel: string
  currentEnvironmentName: string
  currentVariableSetName: string
  activeDefinitionCases: ApiDefinitionCaseItem[]
  pagedDefinitionCases: ApiDefinitionCaseItem[]
  caseListTotalPages: number
  caseListLoading: boolean
  caseListError: string
  refreshDefinitionCases: () => Promise<void>
  caseRunningId: number | null
  definitionRequestSchemaGroups: DefinitionSchemaGroup[]
  responseSchemaFields: ApiSchemaFieldInput[]
  responseSchemaGroups: DefinitionResponseSchemaGroup[]
  activeResponseSchemaGroup: DefinitionResponseSchemaGroup | null
  activeResponseSchemaFields: ApiSchemaFieldInput[]
  definitionRequestExampleJson: string
  definitionResponseExampleJson: string
  extractorSourceOptions: ApiProcessorOption[]
  extractorExpressionTypeOptions: ApiProcessorOption[]
  activeAssertion: ApiAssertionConfig | null
  assertionTypeOptions: ApiProcessorOption[]
  assertionConditionOptions: ApiProcessorOption[]
  hasLatestResponseBody: boolean
  fastExtractionTitle: string
  activeAssertionBodyGroup: (assertion: ApiAssertionConfig) => ApiAssertionGroupConfig
  defaultAssertionExpression: (type?: string | null) => string
  activeProcessor: ApiProcessorPanelRow | null
  processorExtractVariableTypeOptions: ApiProcessorOption[]
  processorExtractTypeOptions: ApiProcessorOption[]
  processorExtractMoreSettingsVisibleKey: string | null
  processorExtractScopeOptions: (item: ApiRequestProcessorExtractItem) => ApiProcessorOption[]
  shouldShowResponsePanel: boolean
  responsePanelHeight: number
  showResponseEmpty: boolean
  responseAssertionPresentation: AssertionRunResultPresentation
  responseStatus: number | null
  responseDuration: number | null
  responseSize: string
  responseBodyPretty: string
  responseBodyLanguage: ApiBodyLanguage
  responseHeaders: string
  responseConsole: string
  actualRequest: string
  assertionRows: ApiAssertionResult[]
  requestMethodClass: (method?: string) => string
  schemaFieldDepth: (field: ApiSchemaFieldInput) => number
  schemaFieldName: (field: ApiSchemaFieldInput) => string
  schemaFieldDisplayName: (field: ApiSchemaFieldInput) => string
  schemaFieldTypeClass: (field: ApiSchemaFieldInput) => string
  schemaFieldType: (field: ApiSchemaFieldInput) => string
  schemaEditableValue: (value: unknown) => string
  schemaFieldEnum: (field: ApiSchemaFieldInput) => string
  schemaFieldLimit: (field: ApiSchemaFieldInput) => string
  schemaFieldDescription: (field: ApiSchemaFieldInput) => string
  schemaFieldExampleText: (field: ApiSchemaFieldInput) => string
  schemaFieldRuleText: (field: ApiSchemaFieldInput) => string
  formatFileSize: (size?: number | null) => string
  statusTone: (status: number | null) => string
  caseProtocolLabel: () => string
  casePriorityLabel: (row?: ApiDefinitionCaseItem) => string
  caseStatusLabel: (row?: ApiDefinitionCaseItem) => string
  formatCaseTags: (tags?: string[] | null) => string
  extractorRowsFor: (detail: ApiDefinitionDetail) => ApiExtractorConfig[]
  assertionRowsFor: (detail: ApiDefinitionDetail) => ApiAssertionConfig[]
  assertionTypeLabel: (type?: string | null) => string
  assertionConditionLabel: (condition?: string | null) => string
  assertionResultClass: (success?: boolean | null) => string
  assertionResultLabel: (success?: boolean | null) => string
  activeProcessorStage: () => RequestProcessorStage
  activeProcessorRows: () => ApiProcessorPanelRow[]
  processorTypeOptionsFor: (stage: RequestProcessorStage) => ApiProcessorOption[]
  processorDefaultName: (stage: RequestProcessorStage, type?: string) => string
  processorTypeLabel: (type?: string | null) => string
  normalizeSqlExtractParams: (items?: ApiRequestProcessorSqlExtractParam[]) => ApiRequestProcessorSqlExtractParam[]
  normalizeProcessorExtractItems: (items: ApiRequestProcessorExtractItem[] | undefined, processor: ApiProcessorPanelRow) => ApiRequestProcessorExtractItem[]
  processorExtractExpressionPlaceholder: (item: ApiRequestProcessorExtractItem) => string
  showProcessorExtractSpecificIndex: (item: ApiRequestProcessorExtractItem) => boolean
  showProcessorExtractRegexSettings: (item: ApiRequestProcessorExtractItem) => boolean
  showProcessorExtractXPathSettings: (item: ApiRequestProcessorExtractItem) => boolean
  markDirty: () => void
  promptImportCurl: Action
  openRunEnvironmentDrawer: Action
  persistRunOptions: () => void
  setSelectedServiceKey: (key: string | null) => void
  sendActiveEditor: Action
  saveActiveEditor: Action
  saveAsCase: Action
  duplicateActiveEditor: () => void
  deleteActiveEditor: Action
  addRow: (rows: ApiKeyValueInput[]) => void
  removeRow: (rows: ApiKeyValueInput[], index: number) => void
  setRowsEnabled: (rows: ApiKeyValueInput[], checked: unknown) => void
  openBatchAdd: (target: BatchAddTarget) => void
  setBodyMode: (mode: ApiRequestBodyInput['type']) => void
  generateBodySchemaFromJson: Action
  generateJsonFromBodySchema: Action
  updateSchemaRequired: (field: ApiSchemaFieldInput, required: unknown) => void
  updateSchemaFieldValue: (field: ApiSchemaFieldInput, key: 'description' | 'example' | 'defaultValue', value: string) => void
  handleFormFileChange: (row: ApiKeyValueInput, event: Event) => void
  clearFormFile: (row: ApiKeyValueInput) => void
  handleBinaryFileChange: (event: Event) => void
  clearBinaryFile: () => void
  openCreateCaseDialog: () => void
  openAiCaseDrawer: () => void
  openEditCaseDialog: (item: ApiDefinitionCaseItem) => void | Promise<void>
  runCase: (item: ApiDefinitionCaseItem) => void | Promise<void>
  openCaseDetailDrawer: (item: ApiDefinitionCaseItem) => void
  duplicateCase: (item: ApiDefinitionCaseItem) => void | Promise<void>
  deleteCase: (item: ApiDefinitionCaseItem) => void | Promise<void>
  addExtractor: () => void
  removeExtractor: (index: number) => void
  addAssertionFromCommand: (command: string | number | object) => void
  selectAssertion: (assertion: ApiAssertionConfig) => void
  moveAssertion: (index: number, direction: -1 | 1) => void
  copyAssertion: (index: number) => void
  removeAssertion: (index: number) => void
  addAssertionItem: (items: ApiAssertionItemConfig[], fallback?: ApiAssertionItemConfig) => void
  copyAssertionItem: (items: ApiAssertionItemConfig[], index: number) => void
  removeAssertionItem: (items: ApiAssertionItemConfig[], index: number, fallback: ApiAssertionItemConfig) => void
  updateAssertionResponseTime: (assertion: ApiAssertionConfig | null, value: number | undefined) => void
  testAssertionExpression: (assertion: ApiAssertionConfig, item?: ApiAssertionItemConfig) => void
  openAssertionFastExtraction: (assertion: ApiAssertionConfig, item: ApiAssertionItemConfig) => void
  addProcessorFromCommand: (stage: RequestProcessorStage, command: string | number | object) => void
  selectProcessor: (processor: ApiProcessorPanelRow) => void
  moveProcessor: (stage: RequestProcessorStage, index: number, direction: -1 | 1) => void
  copyProcessor: (stage: RequestProcessorStage, index: number) => void
  removeProcessor: (stage: RequestProcessorStage, index: number) => void
  syncProcessorScript: (processor: ApiProcessorPanelRow) => void
  updateProcessor: (processor: ApiProcessorPanelRow, patch: Partial<ApiProcessorPanelRow>) => void
  updateProcessorExtractItem: (processor: ApiProcessorPanelRow, index: number, patch: Partial<ApiRequestProcessorExtractItem>) => void
  updateSqlExtractParam: (processor: ApiProcessorPanelRow, index: number, patch: Partial<ApiRequestProcessorSqlExtractParam>) => void
  addSqlExtractParam: (processor: ApiProcessorPanelRow) => void
  removeSqlExtractParam: (processor: ApiProcessorPanelRow, index: number) => void
  addProcessorExtractItem: (processor: ApiProcessorPanelRow) => void
  copyProcessorExtractItem: (processor: ApiProcessorPanelRow, index: number) => void
  removeProcessorExtractItem: (processor: ApiProcessorPanelRow, index: number) => void
  handleProcessorExtractTypeChange: (processor: ApiProcessorPanelRow, item: ApiRequestProcessorExtractItem) => void
  handleProcessorExtractScopeChange: (processor: ApiProcessorPanelRow, item: ApiRequestProcessorExtractItem) => void
  setProcessorExtractMoreSettingsVisible: (processorId: string | undefined, index: number, visible: boolean) => void
  openProcessorFastExtraction: (processor: ApiProcessorPanelRow, item: ApiRequestProcessorExtractItem) => void
  startResponseResize: (event: PointerEvent) => void
}>()

const selectedEnvironmentId = defineModel<number | null>('selectedEnvironmentId', { default: null })
const activeBodyRawText = defineModel<string>('activeBodyRawText', { default: '' })
const bodyJsonViewMode = defineModel<BodyJsonViewMode>('bodyJsonViewMode', { default: 'json' })
const caseListCurrentPage = defineModel<number>('caseListCurrentPage', { default: 1 })
const caseListPageSize = defineModel<number>('caseListPageSize', { default: 10 })
const definitionBodyViewMode = defineModel<DefinitionSchemaViewMode>('definitionBodyViewMode', { default: 'schema' })
const definitionResponseViewMode = defineModel<DefinitionSchemaViewMode>('definitionResponseViewMode', { default: 'schema' })
const activeDefinitionResponseCode = defineModel<string>('activeDefinitionResponseCode')
</script>

<template>
<ApiRequestToolbar
  :method="activeEditor.detail.requestConfig.method"
  :path="activeEditor.detail.requestConfig.path"
  :definition-id="activeEditor.definitionId"
  :environment-id="selectedEnvironmentId"
  :environments="environments"
  :service-key="serviceKey"
  :services="services"
  :environment-selected="Boolean(selectedEnvironment)"
  :run-options-loading="runOptionsLoading"
  :sending="sending"
  :saving="saving"
  :can-create="canCreate"
  :can-edit="canEdit"
  :can-delete="canDelete"
  :can-execute="canExecute"
  @update:method="emit('update:method', $event)"
  @update:path="emit('update:path', $event)"
  @update:environment-id="selectedEnvironmentId = $event"
  @update:service-key="setSelectedServiceKey($event)"
  @dirty="markDirty"
  @import-curl="promptImportCurl"
  @open-environment="openRunEnvironmentDrawer"
  @persist-run-options="persistRunOptions"
  @send="sendActiveEditor"
  @save="saveActiveEditor"
  @save-as-case="saveAsCase"
  @duplicate="duplicateActiveEditor"
  @delete="deleteActiveEditor"
/>

<ApiRequestContentTabs
  :tabs="contentTabs"
  :active-tab="activeEditor.activeTab"
  @update:active-tab="emit('update:activeTab', $event)"
/>

<div class="api-editor-scroll">
  <ApiRequestSettingsPanel
    v-if="activeEditor.loading && activeEditor.activeTab === 'settings'"
    :detail="activeEditor.detail"
    loading
    @update-request-settings="emit('update-request-settings', $event)"
  />
  <div v-else-if="activeEditor.loading && activeEditor.activeTab !== 'cases'" class="api-editor-loading">
    <div class="api-editor-loading__title">正在加载接口详情</div>
    <div class="api-editor-loading__line is-long"></div>
    <div class="api-editor-loading__line"></div>
    <div class="api-editor-loading__block"></div>
  </div>
  <template v-else>
  <div :class="[
    ['pre', 'post'].includes(activeEditor.activeTab) ? 'api-processor-tab-content' : 'api-request-body',
    `is-${activeEditor.activeTab}`,
    { 'is-assertion-tab': activeEditor.activeTab === 'tests' },
  ]">
    <ApiRequestConfigurationPanel
      v-if="['params', 'headers', 'cookies', 'body', 'auth', 'settings'].includes(activeEditor.activeTab)"
      v-model:active-body-raw-text="activeBodyRawText"
      v-model:body-json-view-mode="bodyJsonViewMode"
      :active-editor="activeEditor"
      :saving="saving"
      :can-edit="activeEditor.definitionId ? canEdit : canCreate"
      :active-body-language="activeBodyLanguage"
      :body-modes="bodyModes"
      :body-schema-fields="bodySchemaFields"
      :param-type-options="paramTypeOptions"
      :current-definition-workspace-label="currentDefinitionWorkspaceLabel"
      :current-environment-name="currentEnvironmentName"
      :current-variable-set-name="currentVariableSetName"
      :schema-field-depth="schemaFieldDepth"
      :schema-field-name="schemaFieldName"
      :schema-field-type-class="schemaFieldTypeClass"
      :schema-field-type="schemaFieldType"
      :schema-editable-value="schemaEditableValue"
      :schema-field-enum="schemaFieldEnum"
      :schema-field-limit="schemaFieldLimit"
      :format-file-size="formatFileSize"
      :mark-dirty="markDirty"
      :add-row="addRow"
      :remove-row="removeRow"
      :set-rows-enabled="setRowsEnabled"
      :open-batch-add="openBatchAdd"
      :set-body-mode="setBodyMode"
      :generate-body-schema-from-json="generateBodySchemaFromJson"
      :generate-json-from-body-schema="generateJsonFromBodySchema"
      :update-schema-required="updateSchemaRequired"
      :update-schema-field-value="updateSchemaFieldValue"
      :handle-form-file-change="handleFormFileChange"
      :clear-form-file="clearFormFile"
      :handle-binary-file-change="handleBinaryFileChange"
      :clear-binary-file="clearBinaryFile"
      @update-request-settings="emit('update-request-settings', $event)"
      @update-request-auth="emit('update-request-auth', $event)"
    />

    <template v-else-if="activeEditor.activeTab === 'cases'">
      <ApiCaseListPanel
        v-model:current-page="caseListCurrentPage"
        v-model:page-size="caseListPageSize"
        :definition-id="activeEditor.definitionId"
        :endpoint-name="activeEditor.detail.name"
        :method="activeEditor.detail.requestConfig.method || activeEditor.detail.method"
        :path="activeEditor.detail.requestConfig.path"
        :loading="activeEditor.loading || caseListLoading"
        :error="caseListError"
        @refresh="refreshDefinitionCases"
        :cases="activeDefinitionCases"
        :paged-cases="pagedDefinitionCases"
        :total-pages="caseListTotalPages"
        :page-sizes="[10, 20, 30, 40, 50]"
        :running-id="caseRunningId"
        :can-create="canCreate"
        :can-edit="canEdit"
        :can-delete="canDelete"
        :can-execute="canExecute"
        :case-protocol-label="caseProtocolLabel"
        :case-priority-label="casePriorityLabel"
        :case-status-label="caseStatusLabel"
        :format-case-tags="formatCaseTags"
        @create="openCreateCaseDialog"
        @ai-generate="openAiCaseDrawer"
        @edit="openEditCaseDialog"
        @run="runCase"
        @detail="openCaseDetailDrawer"
        @duplicate="duplicateCase"
        @delete="deleteCase"
      />
    </template>

    <template v-else-if="activeEditor.activeTab === 'definition'">
      <ApiDefinitionPanel
        v-model:definition-body-view-mode="definitionBodyViewMode"
        v-model:definition-response-view-mode="definitionResponseViewMode"
        :detail="activeEditor.detail"
        :request-schema-groups="definitionRequestSchemaGroups"
        :body-schema-fields="bodySchemaFields"
        :response-schema-fields="responseSchemaFields"
        :response-schema-groups="responseSchemaGroups"
        :active-response-schema-group="activeResponseSchemaGroup"
        :active-response-schema-fields="activeResponseSchemaFields"
        :definition-request-example-json="definitionRequestExampleJson"
        :definition-response-example-json="definitionResponseExampleJson"
        :request-method-class="requestMethodClass"
        :schema-field-depth="schemaFieldDepth"
        :schema-field-name="schemaFieldName"
        :schema-field-display-name="schemaFieldDisplayName"
        :schema-field-type-class="schemaFieldTypeClass"
        :schema-field-type="schemaFieldType"
        :schema-field-description="schemaFieldDescription"
        :schema-field-example-text="schemaFieldExampleText"
        :schema-field-rule-text="schemaFieldRuleText"
        @update:active-definition-response-code="activeDefinitionResponseCode = $event"
      />
    </template>

    <template v-else>
      <ApiExtractorPanel
        v-if="activeEditor.activeTab === 'extractors'"
        :rows="extractorRowsFor(activeEditor.detail)"
        :source-options="extractorSourceOptions"
        :expression-type-options="extractorExpressionTypeOptions"
        @batch-add="openBatchAdd('extractor')"
        @add="addExtractor"
        @remove="removeExtractor"
        @dirty="markDirty"
      />

      <ApiAssertionPanel
        v-else-if="activeEditor.activeTab === 'tests'"
        :rows="assertionRowsFor(activeEditor.detail)"
        :active-assertion="activeAssertion"
        :assertion-type-options="assertionTypeOptions"
        :assertion-condition-options="assertionConditionOptions"
        :assertion-results="assertionRows"
        :has-latest-response-body="hasLatestResponseBody"
        :fast-extraction-title="fastExtractionTitle"
        :assertion-type-label="assertionTypeLabel"
        :active-assertion-body-group="activeAssertionBodyGroup"
        :default-assertion-expression="defaultAssertionExpression"
        @batch-add="openBatchAdd('assertion')"
        @add-from-command="addAssertionFromCommand"
        @select="selectAssertion"
        @move="moveAssertion"
        @copy="copyAssertion"
        @remove="removeAssertion"
        @add-item="addAssertionItem"
        @copy-item="copyAssertionItem"
        @remove-item="removeAssertionItem"
        @update-response-time="updateAssertionResponseTime"
        @test-expression="testAssertionExpression"
        @open-fast-extraction="openAssertionFastExtraction"
        @dirty="markDirty"
      />

      <ApiProcessorPanel
        v-else
        :stage="activeProcessorStage()"
        :rows="activeProcessorRows()"
        :active-processor="activeProcessor"
        :type-options="processorTypeOptionsFor(activeProcessorStage())"
        :extract-variable-type-options="processorExtractVariableTypeOptions"
        :extract-type-options="processorExtractTypeOptions"
        :has-latest-response-body="hasLatestResponseBody"
        :fast-extraction-title="fastExtractionTitle"
        :more-settings-visible-key="processorExtractMoreSettingsVisibleKey"
        :processor-default-name="processorDefaultName"
        :processor-type-label="processorTypeLabel"
        :normalize-sql-extract-params="normalizeSqlExtractParams"
        :normalize-processor-extract-items="normalizeProcessorExtractItems"
        :processor-extract-scope-options="processorExtractScopeOptions"
        :processor-extract-expression-placeholder="processorExtractExpressionPlaceholder"
        :show-processor-extract-specific-index="showProcessorExtractSpecificIndex"
        :show-processor-extract-regex-settings="showProcessorExtractRegexSettings"
        :show-processor-extract-xpath-settings="showProcessorExtractXPathSettings"
        @add-from-command="addProcessorFromCommand"
        @select="selectProcessor"
        @move="moveProcessor"
        @copy="copyProcessor"
        @remove="removeProcessor"
        @sync-script="syncProcessorScript"
        @update-processor="updateProcessor"
        @update-processor-extract-item="updateProcessorExtractItem"
        @update-sql-extract-param="updateSqlExtractParam"
        @add-sql-extract-param="addSqlExtractParam"
        @remove-sql-extract-param="removeSqlExtractParam"
        @add-extract-item="addProcessorExtractItem"
        @copy-extract-item="copyProcessorExtractItem"
        @remove-extract-item="removeProcessorExtractItem"
        @extract-type-change="handleProcessorExtractTypeChange"
        @extract-scope-change="handleProcessorExtractScopeChange"
        @set-more-settings-visible="setProcessorExtractMoreSettingsVisible"
        @open-fast-extraction="openProcessorFastExtraction"
        @dirty="markDirty"
      />
    </template>
  </div>

  </template>
  <ApiResponsePanel
    v-if="shouldShowResponsePanel && (!activeEditor.loading || activeEditor.activeTab === 'settings')"
    :min-height="responsePanelHeight"
    :show-empty="showResponseEmpty"
    :collapsed="Boolean(activeEditor.responseCollapsed)"
    :active-tab="activeEditor.responseTab"
    :assertion-presentation="responseAssertionPresentation"
    :status="responseStatus"
    :status-tone="statusTone(responseStatus)"
    :duration="responseDuration"
    :size="responseSize"
    :body="responseBodyPretty"
    :body-language="responseBodyLanguage"
    :headers="responseHeaders"
    :console-text="responseConsole"
    :actual-request="actualRequest"
    :assertion-rows="assertionRows"
    :assertion-type-label="assertionTypeLabel"
    :assertion-condition-label="assertionConditionLabel"
    :assertion-result-class="assertionResultClass"
    :assertion-result-label="assertionResultLabel"
    @resize-start="startResponseResize"
    @toggle-collapsed="emit('update:responseCollapsed', !activeEditor.responseCollapsed)"
    @update:active-tab="emit('update:responseTab', $event)"
  />
</div>
</template>

<style scoped src="./styles/api-request-editor-main.css"></style>
