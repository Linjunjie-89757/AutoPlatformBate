<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Copy, Edit2, Play, Plus, Search, Trash2 } from '@lucide/vue'

import { type ApiScenarioModuleItem } from '@/entities/api-automation'
import { type AppTableColumnDefinition, useTableColumnSettings } from '@/shared/lib/table'
import AppFigmaActionColumn from '@/shared/ui/app-figma-action-column/AppFigmaActionColumn.vue'
import AppFigmaTable from '@/shared/ui/app-figma-table/AppFigmaTable.vue'
import AppTableColumnSettingsDrawer from '@/shared/ui/app-table-column-settings-drawer/AppTableColumnSettingsDrawer.vue'
import AppTableSettingsTrigger from '@/shared/ui/app-table-settings-trigger/AppTableSettingsTrigger.vue'

import type { Scenario } from './lib/apiScenarioModel'
import type { ScenarioResult } from './lib/apiScenarioStepRequestUtils'

const props = withDefaults(
  defineProps<{
    scenarios: Scenario[]
    modules: ApiScenarioModuleItem[]
    loading?: boolean
    total: number
    pageNo: number
    pageSize: number
    workspaceCode: string
    currentUserId?: number | string | null
    scenarioRunning?: boolean
    scenarioCopyingId?: number | null
    canCreate?: boolean
    canEdit?: boolean
    canExecute?: boolean
    canDelete?: boolean
  }>(),
  {
    loading: false,
    currentUserId: null,
    scenarioRunning: false,
    scenarioCopyingId: null,
    canCreate: true,
    canEdit: true,
    canExecute: true,
    canDelete: true,
  },
)

const emit = defineEmits<{
  (event: 'create'): void
  (event: 'open', scenario: Scenario): void
  (event: 'execute', scenario: Scenario): void
  (event: 'copy', scenario: Scenario): void
  (event: 'delete', scenario: Scenario): void
  (event: 'page-change', pageNo: number): void
  (event: 'page-size-change', pageSize: number): void
}>()

const keyword = defineModel<string>('keyword', { required: true })
const moduleFilter = defineModel<string>('moduleFilter', { required: true })
const statusFilter = defineModel<string>('statusFilter', { required: true })

const scenarioTableColumns: AppTableColumnDefinition[] = [
  { key: 'id', label: 'ID', defaultVisible: true, required: true },
  { key: 'name', label: '场景名称', defaultVisible: true, required: true },
  { key: 'priority', label: '优先级', defaultVisible: true },
  { key: 'module', label: '所属模块', defaultVisible: true },
  { key: 'steps', label: '步骤数', defaultVisible: true },
  { key: 'result', label: '最近结果', defaultVisible: true },
  { key: 'status', label: '状态', defaultVisible: false, minWidth: 100 },
  { key: 'environment', label: '执行环境', defaultVisible: false, minWidth: 120 },
  { key: 'testData', label: '测试数据', defaultVisible: false, minWidth: 150 },
  { key: 'iterations', label: '循环次数', defaultVisible: false, minWidth: 100 },
  { key: 'threads', label: '线程数', defaultVisible: false, minWidth: 90 },
  { key: 'runLocation', label: '运行于', defaultVisible: false, minWidth: 120 },
  { key: 'runner', label: 'Runner', defaultVisible: false, minWidth: 150 },
  { key: 'variableSet', label: '变量集', defaultVisible: false, minWidth: 150 },
  { key: 'lastRun', label: '最近运行时间', defaultVisible: false, minWidth: 170 },
]

const columnSettings = useTableColumnSettings({
  columns: scenarioTableColumns,
  storageKey: computed(() => `app-figma-table:api-scenarios:${props.currentUserId || 'anonymous'}:${props.workspaceCode}`),
  immediate: true,
})

const tableFrameRef = ref<HTMLElement | null>(null)
const tableFrameWidth = ref(0)
let tableFrameObserver: ResizeObserver | null = null

const defaultColumnWeights: Record<string, number> = {
  id: 0.0657,
  name: 0.3184,
  priority: 0.0992,
  module: 0.1178,
  steps: 0.0992,
  result: 0.2317,
}

const actionCount = computed(() => [props.canEdit, props.canExecute, props.canCreate, props.canDelete].filter(Boolean).length)
const tableBaselineWidth = computed(() => Math.max(960, tableFrameWidth.value || 960))
const actionWidth = computed(() => Math.max(96, Math.round(tableBaselineWidth.value * 0.068)))
const hasAdditionalColumns = computed(() => columnSettings.visibleColumns.value.some((column) => column.defaultVisible === false))
const defaultColumnWidths = computed<Record<string, number>>(() => {
  const keys = Object.keys(defaultColumnWeights)
  const targetWidth = tableBaselineWidth.value - actionWidth.value
  let allocatedWidth = 0

  return keys.reduce<Record<string, number>>((widths, key, index) => {
    const width =
      index === keys.length - 1 ? targetWidth - allocatedWidth : Math.round(tableBaselineWidth.value * defaultColumnWeights[key])
    widths[key] = width
    allocatedWidth += width
    return widths
  }, {})
})

watch(
  tableFrameRef,
  (element) => {
    tableFrameObserver?.disconnect()
    tableFrameObserver = null
    if (!element) return

    const syncWidth = () => {
      tableFrameWidth.value = element.clientWidth
    }
    syncWidth()
    tableFrameObserver = new ResizeObserver(syncWidth)
    tableFrameObserver.observe(element)
  },
  { flush: 'post' },
)

onBeforeUnmount(() => {
  tableFrameObserver?.disconnect()
})

function getColumnWidth(column: AppTableColumnDefinition) {
  return defaultColumnWidths.value[column.key] || column.width || column.minWidth || 140
}

function formatScenarioColumn(item: Scenario, key: string) {
  if (key === 'runLocation') return item.runLocation === 'server' ? '服务端执行' : '本地执行器'
  return item[key as keyof Scenario] ?? '—'
}

function scenarioRowClassName({ row }: { row: Scenario }) {
  return row.id % 2 === 0 ? 'is-alt' : ''
}

function resultLabel(result: ScenarioResult) {
  return result === 'pass' ? '通过' : result === 'fail' ? '失败' : '未运行'
}
</script>

<template>
  <section class="figma-api-scenarios__scene-list" aria-label="接口场景列表">
    <div class="figma-api-scenarios__scene-filters">
      <label class="figma-api-scenarios__scene-search"><Search /><input v-model="keyword" placeholder="搜索场景名称" /></label>
      <select v-model="moduleFilter" class="app-native-select" aria-label="所属模块筛选">
        <option>全部</option>
        <option v-for="module in modules" :key="module.id" :value="module.name">{{ module.name }}</option>
      </select>
      <select v-model="statusFilter" class="app-native-select" aria-label="场景状态筛选">
        <option>全部</option>
        <option>进行中</option>
        <option>未激活</option>
      </select>
      <span /><button v-if="canCreate" class="figma-api-scenarios__primary" type="button" @click="emit('create')"><Plus />新建场景</button>
    </div>
    <div ref="tableFrameRef" class="figma-api-scenarios__scene-table">
      <AppFigmaTable
        class="figma-api-scenarios__scene-data-table"
        :data="scenarios"
        :loading="loading"
        :page-no="pageNo"
        :page-size="pageSize"
        :total="total"
        show-page-size
        show-jumper
        :header-height="36"
        :row-height="65"
        :row-class-name="scenarioRowClassName"
        row-key="id"
        empty-text="暂无符合条件的场景"
        @page-change="emit('page-change', $event)"
        @page-size-change="emit('page-size-change', $event)"
      >
        <el-table-column
          v-for="column in columnSettings.visibleColumns.value"
          :key="column.key"
          :label="column.label"
          :width="getColumnWidth(column)"
          show-overflow-tooltip
        >
          <template #default="{ row: item }">
            <span v-if="column.key === 'id'" class="figma-api-scenarios__scene-id">s{{ item.id }}</span>
            <div v-else-if="column.key === 'name'" class="figma-api-scenarios__scene-name">
              <button type="button" @click.stop="emit('open', item)">{{ item.name }}</button>
              <div>
                <em v-for="tag in item.tags" :key="tag">{{ tag }}</em>
              </div>
            </div>
            <b
              v-else-if="column.key === 'priority'"
              class="figma-api-scenarios__scene-priority"
              :class="`is-${item.priority.toLowerCase()}`"
              >{{ item.priority }}</b
            >
            <span v-else-if="column.key === 'module'" class="figma-api-scenarios__scene-module">{{ item.module }}</span>
            <span v-else-if="column.key === 'steps'" class="figma-api-scenarios__scene-step-count">{{ item.stepCount }} 个</span>
            <span v-else-if="column.key === 'result'" class="figma-api-scenarios__scene-result" :class="`is-${item.result}`"
              ><i v-if="item.result !== 'idle'" />{{ resultLabel(item.result) }}</span
            >
            <span v-else class="figma-api-scenarios__scene-extra">{{ formatScenarioColumn(item, column.key) }}</span>
          </template>
        </el-table-column>

        <AppFigmaActionColumn
          :action-count="actionCount"
          :width="actionWidth"
          :button-size="21"
          :action-gap="1.75"
          :scroll-shadow="hasAdditionalColumns"
        >
          <template #settings>
            <AppTableSettingsTrigger variant="figma" :size="13" label="字段展示" @click.stop="columnSettings.open()" />
          </template>
          <template #default="{ row: item }">
            <button v-if="canEdit" type="button" title="编辑" aria-label="编辑" @click.stop="emit('open', item)"><Edit2 /></button>
            <button
              v-if="canExecute"
              type="button"
              title="执行"
              aria-label="执行"
              :disabled="scenarioRunning"
              @click.stop="emit('execute', item)"
            >
              <Play />
            </button>
            <button
              v-if="canCreate"
              type="button"
              title="复制"
              aria-label="复制"
              :disabled="scenarioCopyingId === item.id"
              @click.stop="emit('copy', item)"
            >
              <Copy />
            </button>
            <button v-if="canDelete" type="button" data-danger="true" title="删除" aria-label="删除" @click.stop="emit('delete', item)">
              <Trash2 />
            </button>
          </template>
        </AppFigmaActionColumn>
      </AppFigmaTable>
    </div>
  </section>
  <AppTableColumnSettingsDrawer
    :model-value="columnSettings.drawerVisible.value"
    title="字段展示"
    visual-variant="figma"
    :columns="columnSettings.drawerColumns.value"
    :dragging-key="columnSettings.draggingKey.value"
    @update:model-value="
      (value) => {
        if (!value) columnSettings.cancel()
      }
    "
    @toggle-column="columnSettings.toggleColumn"
    @drag-start="columnSettings.dragStart"
    @drag-end="columnSettings.dragEnd"
    @drop-column="columnSettings.dropColumn"
    @reset="columnSettings.resetDraft"
  />
</template>

<style scoped>
.figma-api-scenarios__primary {
  display: inline-flex;
  box-sizing: border-box;
  width: 98.25px;
  height: 32px;
  align-items: center;
  justify-content: center;
  gap: 5.25px;
  padding: 0;
  border: 0;
  border-radius: 7px;
  background: #165dff;
  color: #fff;
  cursor: pointer;
  font:
    500 13px/20px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__primary svg {
  width: 13px;
  height: 13px;
}
.figma-api-scenarios__primary:hover {
  background: #0e4fd8;
}
.figma-api-scenarios__scene-list {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  overflow: auto;
  background: #f4f6fa;
}
.figma-api-scenarios__scene-filters {
  display: flex;
  box-sizing: border-box;
  height: 54px;
  flex: 0 0 54px;
  align-items: center;
  gap: 7px;
  padding: 11px 14px;
  border-bottom: 1px solid #e5e6eb;
  background: #f4f6fa;
}
.figma-api-scenarios__scene-search {
  display: flex;
  box-sizing: border-box;
  width: 220px;
  height: 28px;
  align-items: center;
  border: 1px solid #e5e6eb;
  border-radius: 7px;
  background: #fff;
}
.figma-api-scenarios__scene-search svg {
  width: 13px;
  height: 13px;
  flex: 0 0 auto;
  margin-left: 8.75px;
  color: #86909c;
}
.figma-api-scenarios__scene-search input {
  min-width: 0;
  width: 100%;
  height: 100%;
  padding: 0 8px;
  border: 0;
  outline: 0;
  background: transparent;
  color: #1d2129;
  font:
    400 12px/normal Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__scene-search input::placeholder {
  color: rgba(29, 33, 41, 0.5);
}
.figma-api-scenarios__scene-filters > select {
  box-sizing: border-box;
  width: 120px;
  height: 24.5px;
  padding: 0 24px 0 8px;
  border: 1px solid #e5e6eb;
  border-radius: 7px;
  outline: 0;
  appearance: auto;
  background: #fff;
  color: #4e5969;
  font:
    400 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__scene-filters > select:nth-of-type(2) {
  width: 100px;
}
.figma-api-scenarios__scene-filters > span {
  flex: 1;
}
.figma-api-scenarios__scene-list > .figma-api-scenarios__scene-filters .figma-api-scenarios__primary {
  flex: 0 0 98.25px;
}
.figma-api-scenarios__scene-table {
  min-width: 0;
  flex: 0 0 auto;
}
.figma-api-scenarios__scene-table > header,
.figma-api-scenarios__scene-table > article {
  display: grid;
  grid-template-columns: 6.57% 31.84% 9.92% 11.78% 9.92% 23.17% 6.8%;
  min-width: 960px;
  align-items: center;
}
.figma-api-scenarios__scene-table > header {
  box-sizing: border-box;
  height: 36px;
  border-bottom: 1px solid #e5e6eb;
  background: #f4f6fa;
  color: #86909c;
  font:
    500 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__scene-table > header span {
  padding: 0 14px;
}
.figma-api-scenarios__scene-table > header span:last-child {
  padding-right: 14px;
  text-align: right;
}
.figma-api-scenarios__scene-table > article {
  box-sizing: border-box;
  min-height: 65px;
  border-bottom: 1px solid #e5e6eb;
  background: #fff;
}
.figma-api-scenarios__scene-table > article.is-alt {
  background: #fafbfe;
}
.figma-api-scenarios__scene-table > article:hover {
  background: #f5f8ff;
}
.figma-api-scenarios__scene-table > article > span {
  min-width: 0;
  padding: 0 14px;
}
.figma-api-scenarios__scene-id {
  color: #86909c;
  font:
    400 12px/18px 'JetBrains Mono',
    Consolas,
    monospace;
}
.figma-api-scenarios__scene-name {
  min-width: 0;
  padding: 9px 0 8px 14px;
}
.figma-api-scenarios__scene-name > button {
  display: block;
  max-width: 100%;
  overflow: hidden;
  padding: 0;
  border: 0;
  background: transparent;
  color: #165dff;
  cursor: pointer;
  font:
    500 14px/21px Inter,
    'Noto Sans SC',
    sans-serif;
  text-align: left;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.figma-api-scenarios__scene-name > button:hover {
  text-decoration: underline;
}
.figma-api-scenarios__scene-name > div {
  display: flex;
  gap: 3.5px;
  min-height: 18.5px;
  margin-top: 3.5px;
  overflow: hidden;
}
.figma-api-scenarios__scene-name em {
  display: inline-flex;
  box-sizing: border-box;
  height: 18.5px;
  align-items: center;
  padding: 0 5.25px;
  border-radius: 3.5px;
  background: #f2f3f5;
  color: #86909c;
  font:
    400 10px/15px Inter,
    'Noto Sans SC',
    sans-serif;
  font-style: normal;
  white-space: nowrap;
}
.figma-api-scenarios__scene-priority {
  display: inline-flex;
  box-sizing: border-box;
  height: 17.5px;
  align-items: center;
  padding: 0 5.25px;
  border-radius: 3.5px;
  font:
    700 11px/16.5px Inter,
    sans-serif;
}
.figma-api-scenarios__scene-priority.is-p0 {
  background: #fee;
  color: #f53f3f;
}
.figma-api-scenarios__scene-priority.is-p1 {
  background: #fff3e8;
  color: #ff7d00;
}
.figma-api-scenarios__scene-priority.is-p2 {
  background: #e8f3ff;
  color: #165dff;
}
.figma-api-scenarios__scene-module,
.figma-api-scenarios__scene-step-count {
  color: #4e5969;
  font:
    400 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__scene-result {
  display: inline-flex;
  align-items: center;
  gap: 5.25px;
  color: #00b42a;
  font:
    500 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__scene-result i {
  width: 5.25px;
  height: 5.25px;
  border-radius: 50%;
  background: currentColor;
}
.figma-api-scenarios__scene-result.is-fail {
  color: #f53f3f;
}
.figma-api-scenarios__scene-result.is-idle {
  color: #c9cdd4;
  font-size: 11px;
  font-weight: 400;
  line-height: 16.5px;
}
.figma-api-scenarios__scene-actions {
  display: inline-flex;
  justify-content: flex-end;
  gap: 1.75px;
  padding-right: 14px !important;
  opacity: 1;
}
.figma-api-scenarios__scene-actions button {
  display: inline-flex;
  width: 21px;
  height: 21px;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 0;
  border-radius: 5px;
  background: transparent;
  color: #86909c;
  cursor: pointer;
}
.figma-api-scenarios__scene-actions button:hover {
  background: #f2f3f5;
  color: #4e5969;
}
.figma-api-scenarios__scene-actions button:last-child:hover {
  background: #fff0f0;
  color: #f53f3f;
}
.figma-api-scenarios__scene-actions svg {
  width: 13px;
  height: 13px;
}
.figma-api-scenarios__scene-empty {
  margin: 0;
  padding: 60px 0;
  color: #86909c;
  font-size: 13px;
  text-align: center;
}
.figma-api-scenarios__scene-table {
  width: 100%;
  min-width: 960px;
}
.figma-api-scenarios__scene-table :deep(.app-figma-table) {
  border: 0;
  border-radius: 0;
  box-shadow: none;
}
.figma-api-scenarios__scene-list :deep(.figma-api-scenarios__scene-data-table) {
  --app-figma-table-border: 0;
  --app-figma-table-radius: 0;
  --app-figma-table-shadow: none;
  --app-figma-table-header-background: #f4f6fa;
  --app-figma-table-header-color: #86909c;
  --app-figma-table-header-font-size: 12px;
  --app-figma-table-header-font-weight: 500;
  --app-figma-table-header-letter-spacing: 0;
  --app-figma-table-header-line-height: 18px;
  --app-figma-table-text-color: #4e5969;
  --app-figma-table-font-size: 12px;
  --app-figma-table-line-height: 18px;
  --app-figma-table-cell-padding: 14px;
  --app-figma-table-row-hover-background: #f5f8ff;
  --app-figma-table-muted-color: #86909c;
  --app-figma-table-primary-color: #165dff;
  font-family: Inter, 'Noto Sans SC', sans-serif;
}
.figma-api-scenarios__scene-list :deep(.figma-api-scenarios__scene-data-table .el-table__fixed-right-patch) {
  background: #f4f6fa;
}
.figma-api-scenarios__scene-list :deep(.figma-api-scenarios__scene-data-table .el-table__body tr.is-alt > td.el-table__cell) {
  background: #fafbfe;
}
.figma-api-scenarios__scene-list :deep(.figma-api-scenarios__scene-data-table .el-table__body tr:hover > td.el-table__cell) {
  background: #f5f8ff;
}
.figma-api-scenarios__scene-list :deep(.figma-api-scenarios__scene-data-table .app-figma-action-column__actions button) {
  color: #86909c;
}
.figma-api-scenarios__scene-name {
  padding-left: 0;
}
.figma-api-scenarios__scene-extra {
  display: block;
  overflow: hidden;
  color: #4e5969;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
