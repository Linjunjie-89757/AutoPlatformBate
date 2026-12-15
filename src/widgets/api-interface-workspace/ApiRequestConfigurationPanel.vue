<script setup lang="ts">
import ApiKeyValueTable from './ApiKeyValueTable.vue'
import ApiRequestAuthPanel from './ApiRequestAuthPanel.vue'
import ApiRequestBodyPanel from './ApiRequestBodyPanel.vue'
import ApiRequestSettingsPanel from './ApiRequestSettingsPanel.vue'
import type { ApiKeyValueInput, ApiRequestBodyInput, ApiSchemaFieldInput } from '@/entities/api-automation'
import type { ApiBodyLanguage, ApiRequestAuthConfig, ApiRequestSettingsPatch, BodyJsonViewMode, BodyType } from './apiInterfaceTypes'
import type { EditorTab } from './lib/useApiRequestEditor'
import type { BatchAddTarget } from './lib/apiBatchAdd'

defineProps<{
  activeEditor: EditorTab
  saving?: boolean
  canEdit?: boolean
  activeBodyLanguage: ApiBodyLanguage
  bodyModes: Array<{ label: string; value: BodyType }>
  bodySchemaFields: ApiSchemaFieldInput[]
  paramTypeOptions: string[]
  currentDefinitionWorkspaceLabel: string
  currentEnvironmentName: string
  currentVariableSetName: string
  schemaFieldDepth: (field: ApiSchemaFieldInput) => number
  schemaFieldName: (field: ApiSchemaFieldInput) => string
  schemaFieldTypeClass: (field: ApiSchemaFieldInput) => string
  schemaFieldType: (field: ApiSchemaFieldInput) => string
  schemaEditableValue: (value: unknown) => string
  schemaFieldEnum: (field: ApiSchemaFieldInput) => string
  schemaFieldLimit: (field: ApiSchemaFieldInput) => string
  formatFileSize: (size?: number | null) => string
  markDirty: () => void
  addRow: (rows: ApiKeyValueInput[]) => void
  removeRow: (rows: ApiKeyValueInput[], index: number) => void
  setRowsEnabled: (rows: ApiKeyValueInput[], checked: unknown) => void
  openBatchAdd: (target: BatchAddTarget) => void
  setBodyMode: (mode: ApiRequestBodyInput['type']) => void
  generateBodySchemaFromJson: () => void | Promise<void>
  generateJsonFromBodySchema: () => void | Promise<void>
  updateSchemaRequired: (field: ApiSchemaFieldInput, required: unknown) => void
  updateSchemaFieldValue: (field: ApiSchemaFieldInput, key: 'description' | 'example' | 'defaultValue', value: string) => void
  handleFormFileChange: (row: ApiKeyValueInput, event: Event) => void | Promise<void>
  clearFormFile: (row: ApiKeyValueInput) => void
  handleBinaryFileChange: (event: Event) => void | Promise<void>
  clearBinaryFile: () => void
}>()

const emit = defineEmits<{
  'update-request-settings': [settings: ApiRequestSettingsPatch]
  'update-request-auth': [authConfig: ApiRequestAuthConfig]
}>()

const activeBodyRawText = defineModel<string>('activeBodyRawText', { default: '' })
const bodyJsonViewMode = defineModel<BodyJsonViewMode>('bodyJsonViewMode', { default: 'json' })
</script>

<template>
  <ApiKeyValueTable
    v-if="activeEditor.activeTab === 'params'"
    title="参数名"
    variant="query"
    batch-target="query"
    :rows="activeEditor.detail.requestConfig.queryParams"
    :param-type-options="paramTypeOptions"
    @dirty="markDirty"
    @add-row="addRow(activeEditor.detail.requestConfig.queryParams)"
    @remove-row="removeRow(activeEditor.detail.requestConfig.queryParams, $event)"
    @set-rows-enabled="setRowsEnabled(activeEditor.detail.requestConfig.queryParams, $event)"
    @open-batch-add="openBatchAdd"
  />

  <ApiKeyValueTable
    v-else-if="activeEditor.activeTab === 'headers'"
    title="参数名称"
    variant="header"
    batch-target="header"
    :rows="activeEditor.detail.requestConfig.headers"
    @dirty="markDirty"
    @add-row="addRow(activeEditor.detail.requestConfig.headers)"
    @remove-row="removeRow(activeEditor.detail.requestConfig.headers, $event)"
    @set-rows-enabled="setRowsEnabled(activeEditor.detail.requestConfig.headers, $event)"
    @open-batch-add="openBatchAdd"
  />

  <ApiKeyValueTable
    v-else-if="activeEditor.activeTab === 'cookies'"
    title="Cookie 名"
    variant="query"
    batch-target="cookie"
    :rows="activeEditor.detail.requestConfig.cookies"
    :param-type-options="paramTypeOptions"
    @dirty="markDirty"
    @add-row="addRow(activeEditor.detail.requestConfig.cookies)"
    @remove-row="removeRow(activeEditor.detail.requestConfig.cookies, $event)"
    @set-rows-enabled="setRowsEnabled(activeEditor.detail.requestConfig.cookies, $event)"
    @open-batch-add="openBatchAdd"
  />

  <ApiRequestBodyPanel
    v-else-if="activeEditor.activeTab === 'body'"
    v-model:raw-text="activeBodyRawText"
    v-model:body-json-view-mode="bodyJsonViewMode"
    :body="activeEditor.detail.requestConfig.body"
    :body-modes="bodyModes"
    :raw-language="activeBodyLanguage"
    :body-schema-fields="bodySchemaFields"
    :param-type-options="paramTypeOptions"
    :schema-field-depth="schemaFieldDepth"
    :schema-field-name="schemaFieldName"
    :schema-field-type-class="schemaFieldTypeClass"
    :schema-field-type="schemaFieldType"
    :schema-editable-value="schemaEditableValue"
    :schema-field-enum="schemaFieldEnum"
    :schema-field-limit="schemaFieldLimit"
    :format-file-size="formatFileSize"
    @dirty="markDirty"
    @set-body-mode="setBodyMode"
    @generate-body-schema-from-json="generateBodySchemaFromJson"
    @generate-json-from-body-schema="generateJsonFromBodySchema"
    @update-schema-required="updateSchemaRequired"
    @update-schema-field-value="updateSchemaFieldValue"
    @set-rows-enabled="setRowsEnabled(activeEditor.detail.requestConfig.body.formItems, $event)"
    @open-batch-add="openBatchAdd"
    @handle-form-file-change="handleFormFileChange"
    @clear-form-file="clearFormFile"
    @remove-row="removeRow(activeEditor.detail.requestConfig.body.formItems, $event)"
    @add-row="addRow(activeEditor.detail.requestConfig.body.formItems)"
    @handle-binary-file-change="handleBinaryFileChange"
    @clear-binary-file="clearBinaryFile"
  />

  <ApiRequestAuthPanel
    v-else-if="activeEditor.activeTab === 'auth'"
    :detail="activeEditor.detail"
    @update-request-auth="emit('update-request-auth', $event)"
  />

  <ApiRequestSettingsPanel
    v-else-if="activeEditor.activeTab === 'settings'"
    :detail="activeEditor.detail"
    :loading="activeEditor.loading"
    :saving="saving"
    :can-edit="canEdit"
    @update-request-settings="emit('update-request-settings', $event)"
  />
</template>
