<script setup lang="ts">
import { Database, ChevronDown, Copy, Edit2, FileText, MoreHorizontal, Plus, Save, Search, Trash2, Upload, X } from '@lucide/vue'

import { AppSwitch } from '@/shared/ui'

import type { ScenarioTestDataset, ScenarioTestDatasetVisibleRow } from './lib/apiScenarioTestDataset'

defineProps<{
  datasets: ScenarioTestDataset[]
  selectedDataset: string | number | null
  activeDataset?: ScenarioTestDataset
  datasetColumns: string[]
  visibleDatasetRows: ScenarioTestDatasetVisibleRow[]
  datasetSearch: string
  datasetImportOpen: boolean
  datasetMenuId: string | number | null
  scenarioSaving: boolean
  isCellInvalid: (rowIndex: number, columnIndex: number) => boolean
  columnWidth: (columnIndex: number) => string
}>()

const emit = defineEmits<{
  (event: 'select-dataset', id: string | number): void
  (event: 'toggle-dataset', dataset: ScenarioTestDataset, enabled: boolean): void
  (event: 'toggle-menu', id: string | number): void
  (event: 'create-dataset'): void
  (event: 'rename-dataset', dataset: ScenarioTestDataset): void
  (event: 'duplicate-dataset', dataset: ScenarioTestDataset): void
  (event: 'export-dataset', dataset: ScenarioTestDataset): void
  (event: 'delete-dataset', dataset: ScenarioTestDataset): void
  (event: 'toggle-import'): void
  (event: 'select-csv'): void
  (event: 'select-json'): void
  (event: 'add-column'): void
  (event: 'add-row'): void
  (event: 'save'): void
  (event: 'update:datasetSearch', value: string): void
  (event: 'clear-search'): void
  (event: 'remove-column', index: number): void
  (event: 'toggle-row', index: number): void
  (event: 'remove-row', index: number): void
  (event: 'update-cell', rowIndex: number, columnIndex: number, value: string): void
  (event: 'add-first-row'): void
}>()

function updateCell(rowIndex: number, columnIndex: number, event: Event) {
  emit('update-cell', rowIndex, columnIndex, (event.target as HTMLInputElement).value)
}
</script>

<template>
  <div class="figma-api-scenarios__test-data">
    <aside class="figma-api-scenarios__dataset-list">
      <div class="figma-api-scenarios__dataset-list-head">
        <div><b>数据集</b><small>单次运行仅使用一个数据集</small></div>
        <button type="button" title="新建数据集" aria-label="新建数据集" @click="emit('create-dataset')"><Plus /></button>
      </div>
      <div
        v-for="dataset in datasets"
        :key="dataset.id"
        :class="{ 'is-active': selectedDataset === dataset.id }"
        class="figma-api-scenarios__dataset-item"
      >
        <button type="button" @click="emit('select-dataset', dataset.id)">
          <AppSwitch
            :model-value="dataset.enabled"
            label="启用数据集"
            size="compact"
            @click.stop
            @update:model-value="emit('toggle-dataset', dataset, $event)"
          />
          <span class="figma-api-scenarios__dataset-name"
            ><b>{{ dataset.name }}</b
            ><small>{{ dataset.rows.length }} 行 · {{ dataset.columns.length }} 个变量</small></span
          >
        </button>
        <button
          class="figma-api-scenarios__dataset-more"
          type="button"
          title="操作"
          aria-label="数据集操作"
          :aria-expanded="datasetMenuId === dataset.id"
          @click.stop="emit('toggle-menu', dataset.id)"
        >
          <MoreHorizontal />
        </button>
        <div v-if="datasetMenuId === dataset.id" class="figma-api-scenarios__dataset-menu" @click.stop>
          <button type="button" @click="emit('rename-dataset', dataset)"><Edit2 />编辑信息</button>
          <button type="button" @click="emit('duplicate-dataset', dataset)"><Copy />复制数据集</button>
          <button type="button" @click="emit('export-dataset', dataset)"><Database />导出 CSV</button>
          <i />
          <button class="is-danger" type="button" @click="emit('delete-dataset', dataset)"><Trash2 />删除数据集</button>
        </div>
      </div>
    </aside>
    <section class="figma-api-scenarios__dataset-editor">
      <header>
        <div class="figma-api-scenarios__dataset-title">
          <b>{{ activeDataset?.name || '请选择或新建数据集' }}</b>
          <small v-if="activeDataset"
            >{{ activeDataset.rows.length }} 行 · {{ activeDataset.columns.length }} 个变量 · 启用
            {{ activeDataset.rowEnabled.filter(Boolean).length }} 行 · 更新于刚刚</small
          >
        </div>
        <div>
          <div class="figma-api-scenarios__dataset-import-wrap">
            <button type="button" @click="emit('toggle-import')"><Upload />导入数据<ChevronDown /></button>
            <div v-if="datasetImportOpen" class="figma-api-scenarios__dataset-import-menu">
              <button type="button" @click="emit('select-csv')">
                <Upload /><span><b>从 CSV 导入</b><small>支持字段映射与预览</small></span>
              </button>
              <button type="button" @click="emit('select-json')">
                <FileText /><span><b>从 JSON 导入</b><small>支持对象数组结构</small></span>
              </button>
            </div>
          </div>
          <button type="button" :disabled="!activeDataset" @click="emit('add-column')"><Plus />添加变量列</button>
          <button type="button" :disabled="!activeDataset" @click="emit('add-row')"><Plus />添加数据行</button>
          <button class="is-primary" type="button" :disabled="!activeDataset || scenarioSaving" @click="emit('save')">
            <Save />{{ scenarioSaving ? '保存中' : '保存数据集' }}
          </button>
        </div>
      </header>
      <div class="figma-api-scenarios__dataset-table-scroll">
        <div v-if="activeDataset && activeDataset.rows.length > 20" class="figma-api-scenarios__dataset-search">
          <Search /><input
            :value="datasetSearch"
            placeholder="搜索数据"
            @input="emit('update:datasetSearch', ($event.target as HTMLInputElement).value)"
          /><X v-if="datasetSearch" @click="emit('clear-search')" />
        </div>
        <table v-if="activeDataset">
          <colgroup>
            <col class="figma-api-scenarios__dataset-index-column" />
            <col class="figma-api-scenarios__dataset-enabled-column" />
            <col
              v-for="(column, columnIndex) in datasetColumns"
              :key="column"
              class="figma-api-scenarios__dataset-value-column"
              :style="{ width: columnWidth(columnIndex) }"
            />
            <col class="figma-api-scenarios__dataset-action-column" />
          </colgroup>
          <thead>
            <tr>
              <th>序号</th>
              <th>启用</th>
              <th
                v-for="(column, columnIndex) in datasetColumns"
                :key="`${activeDataset.id}-${columnIndex}`"
                class="figma-api-scenarios__dataset-column-header"
              >
                {{ column
                }}<span v-if="activeDataset.columnDefinitions?.[columnIndex]?.required" class="figma-api-scenarios__required-mark">*</span
                ><button
                  class="figma-api-scenarios__dataset-column-remove"
                  type="button"
                  title="删除列"
                  @click="emit('remove-column', columnIndex)"
                >
                  <Trash2 />
                </button>
              </th>
              <th />
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in visibleDatasetRows" :key="`${activeDataset.id}-${row.index}`" :class="{ 'is-disabled': !row.enabled }">
              <td>{{ row.index + 1 }}</td>
              <td>
                <AppSwitch
                  :model-value="row.enabled"
                  :label="`启用第 ${row.index + 1} 行`"
                  size="compact"
                  @update:model-value="emit('toggle-row', row.index)"
                />
              </td>
              <td v-for="(_, columnIndex) in row.values" :key="columnIndex">
                <input
                  :value="activeDataset.rows[row.index][columnIndex]"
                  :placeholder="isCellInvalid(row.index, columnIndex) ? '必填' : ''"
                  :aria-invalid="isCellInvalid(row.index, columnIndex)"
                  :class="{ 'is-invalid': isCellInvalid(row.index, columnIndex) }"
                  @input="updateCell(row.index, columnIndex, $event)"
                />
              </td>
              <td>
                <button type="button" title="删除行" @click="emit('remove-row', row.index)"><Trash2 /></button>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="activeDataset && !visibleDatasetRows.length" class="figma-api-scenarios__dataset-empty">
          <Database />
          <p>{{ datasetSearch ? '没有匹配的数据' : '当前数据集还没有数据' }}</p>
          <button v-if="!datasetSearch" type="button" @click="emit('add-first-row')">添加第一行数据</button>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.figma-api-scenarios__test-data {
  display: flex;
  min-height: 0;
  flex: 1;
  overflow: hidden;
}
.figma-api-scenarios__dataset-list {
  box-sizing: border-box;
  width: 238px;
  flex: 0 0 238px;
  overflow-y: auto;
  padding: 12px 8px;
  border-right: 1px solid #e5e6eb;
  background: #fbfcfe;
}
.figma-api-scenarios__dataset-list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 0 4px 10px;
}
.figma-api-scenarios__dataset-list-head > div {
  min-width: 0;
}
.figma-api-scenarios__dataset-list-head b {
  display: block;
  color: #1d2129;
  font:
    600 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-list-head small {
  display: block;
  margin-top: 1px;
  color: #c9cdd4;
  font:
    400 10px/15px Inter,
    'Noto Sans SC',
    sans-serif;
  white-space: nowrap;
}
.figma-api-scenarios__dataset-list-head button {
  display: inline-flex;
  width: 28px;
  height: 28px;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: #165dff;
  cursor: pointer;
}
.figma-api-scenarios__dataset-list-head svg {
  width: 13px;
  height: 13px;
}
.figma-api-scenarios__dataset-item {
  position: relative;
  display: flex;
  min-height: 55px;
  align-items: center;
  margin: 0 0 4px;
  border-radius: 12px;
}
.figma-api-scenarios__dataset-item.is-active {
  background: #e8f3ff;
  box-shadow: inset -2px 0 #165dff;
}
.figma-api-scenarios__dataset-item > button:first-child {
  display: flex;
  min-width: 0;
  flex: 1;
  align-items: center;
  gap: 8px;
  padding: 10px;
  border: 0;
  border-radius: 12px;
  background: transparent;
  color: #1d2129;
  cursor: pointer;
  text-align: left;
}
.figma-api-scenarios__dataset-item > button:first-child > .figma-api-scenarios__dataset-name {
  min-width: 0;
  flex: 1;
}
.figma-api-scenarios__dataset-item > button:first-child b,
.figma-api-scenarios__dataset-item > button:first-child small {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.figma-api-scenarios__dataset-item > button:first-child b {
  color: #1d2129;
  font:
    500 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-item.is-active > button:first-child b {
  color: #165dff;
}
.figma-api-scenarios__dataset-item > button:first-child small {
  margin-top: 1px;
  color: #86909c;
  font:
    400 10px/15px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-more {
  display: inline-flex;
  width: 24px;
  height: 24px;
  align-items: center;
  justify-content: center;
  margin: 0 4px 0 0;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #86909c;
  cursor: pointer;
  opacity: 0;
}
.figma-api-scenarios__dataset-item:hover .figma-api-scenarios__dataset-more,
.figma-api-scenarios__dataset-more:focus-visible {
  opacity: 1;
}
.figma-api-scenarios__dataset-more:hover {
  background: #f2f3f5;
  color: #1d2129;
}
.figma-api-scenarios__dataset-more svg {
  width: 13px;
  height: 13px;
}
.figma-api-scenarios__dataset-menu {
  position: absolute;
  z-index: 20;
  top: 42px;
  right: 8px;
  width: 132px;
  padding: 4px;
  border: 1px solid #e5e6eb;
  border-radius: 9px;
  background: #fff;
  box-shadow: 0 8px 24px rgb(29 33 41 / 14%);
}
.figma-api-scenarios__dataset-menu button {
  display: flex;
  width: 100%;
  height: 30px;
  align-items: center;
  gap: 7px;
  padding: 0 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #4e5969;
  cursor: pointer;
  font:
    400 11px/16px Inter,
    'Noto Sans SC',
    sans-serif;
  text-align: left;
}
.figma-api-scenarios__dataset-menu button:hover {
  background: #f2f3f5;
  color: #1d2129;
}
.figma-api-scenarios__dataset-menu button.is-danger {
  color: #f53f3f;
}
.figma-api-scenarios__dataset-menu button.is-danger:hover {
  background: #fff0f0;
}
.figma-api-scenarios__dataset-menu i {
  display: block;
  height: 1px;
  margin: 4px 0;
  background: #e5e6eb;
}
.figma-api-scenarios__dataset-menu svg {
  width: 13px;
  height: 13px;
}
.figma-api-scenarios__dataset-editor {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  overflow: hidden;
  background: #f4f6fa;
}
.figma-api-scenarios__dataset-editor > header {
  display: flex;
  box-sizing: border-box;
  height: 58px;
  min-height: 58px;
  align-items: center;
  gap: 12px;
  padding: 0 16px;
  border-bottom: 1px solid #edeef3;
  background: #fff;
  box-shadow: inset 0 -1px 0 #f2f3f5;
}
.figma-api-scenarios__dataset-title {
  display: block;
  min-width: 0;
  flex: 1;
}
.figma-api-scenarios__dataset-title b {
  display: block;
  overflow: hidden;
  color: #1d2129;
  font:
    600 13px/19px Inter,
    'Noto Sans SC',
    sans-serif;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.figma-api-scenarios__dataset-title small {
  display: block;
  overflow: hidden;
  margin-top: 1px;
  color: #86909c;
  font:
    400 10px/15px Inter,
    'Noto Sans SC',
    sans-serif;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.figma-api-scenarios__dataset-editor > header > div:last-child {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 8px;
}
.figma-api-scenarios__dataset-editor > header button {
  box-sizing: border-box;
  display: inline-flex;
  flex-shrink: 0;
  height: 28px;
  align-items: center;
  gap: 5px;
  padding: 0 11px;
  border: 1px solid #e5e6eb;
  border-radius: 9px;
  background: #fff;
  color: #4e5969;
  cursor: pointer;
  font:
    500 11px/16px Inter,
    'Noto Sans SC',
    sans-serif;
  white-space: nowrap;
}
.figma-api-scenarios__dataset-editor > header button:hover:not(:disabled):not(.is-primary) {
  border-color: #bfd4ff;
  background: #f7faff;
  color: #165dff;
}
.figma-api-scenarios__dataset-editor > header button.is-primary {
  height: 28px;
  gap: 4px;
  padding-right: 6px;
  padding-left: 6px;
  border-color: #165dff;
  background: #165dff;
  color: #fff;
}
.figma-api-scenarios__dataset-editor > header button.is-primary:hover:not(:disabled) {
  border-color: #165dff;
  background: #165dff;
  color: #fff;
}
.figma-api-scenarios__dataset-editor > header button:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}
.figma-api-scenarios__dataset-editor > header button svg {
  width: 12px;
  height: 12px;
}
.figma-api-scenarios__dataset-import-wrap {
  position: relative;
}
.figma-api-scenarios__dataset-import-menu {
  position: absolute;
  z-index: 10;
  top: 34px;
  left: 0;
  width: 176px;
  padding: 4px;
  border: 1px solid #e5e6eb;
  border-radius: 9px;
  background: #fff;
  box-shadow: 0 8px 24px rgb(29 33 41 / 14%);
}
.figma-api-scenarios__dataset-import-menu button {
  display: flex !important;
  width: 100% !important;
  height: 49px !important;
  min-height: 49px;
  align-items: center;
  gap: 8px;
  padding: 5px 12px !important;
  border: 0 !important;
  border-radius: 6px !important;
  background: transparent !important;
  color: #1d2129 !important;
  font:
    400 11px/16px Inter,
    'Noto Sans SC',
    sans-serif !important;
  text-align: left;
}
.figma-api-scenarios__dataset-import-menu button:hover {
  background: #f2f3f5 !important;
}
.figma-api-scenarios__dataset-import-menu button > svg {
  width: 13px;
  height: 13px;
  flex: 0 0 13px;
  color: #165dff;
}
.figma-api-scenarios__dataset-import-menu button:nth-child(2) > svg {
  color: #7816ff;
}
.figma-api-scenarios__dataset-import-menu button span {
  display: flex;
  min-width: 0;
  flex-direction: column;
}
.figma-api-scenarios__dataset-import-menu button b {
  font:
    500 11px/16px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-import-menu button small {
  color: #86909c;
  font:
    400 9px/13px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-table-scroll {
  position: relative;
  min-height: 0;
  flex: 1;
  overflow: auto;
  background: #fff;
}
.figma-api-scenarios__dataset-table-scroll table {
  width: 100%;
  min-width: 100%;
  table-layout: fixed;
  border-collapse: collapse;
}
.figma-api-scenarios__dataset-index-column {
  width: 48px;
}
.figma-api-scenarios__dataset-enabled-column {
  width: 68px;
}
.figma-api-scenarios__dataset-value-column {
  width: 200px;
  min-width: 160px;
}
.figma-api-scenarios__dataset-action-column {
  width: 40px;
}
.figma-api-scenarios__dataset-table-scroll th {
  box-sizing: border-box;
  height: 42px;
  padding: 0 12px;
  border-bottom: 1px solid #e5e6eb;
  background: #f4f6fa;
  color: #4e5969;
  font:
    500 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
  text-align: left;
  white-space: nowrap;
}
.figma-api-scenarios__dataset-table-scroll th:first-child {
  width: 48px;
  min-width: 48px;
  padding: 0 8px;
}
.figma-api-scenarios__dataset-table-scroll th:nth-child(2) {
  width: 68px;
  min-width: 68px;
}
.figma-api-scenarios__dataset-table-scroll td {
  box-sizing: border-box;
  height: 41px;
  padding: 6px 12px;
  border-bottom: 1px solid #e5e6eb;
  background: #fff;
  color: #1d2129;
  font:
    400 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-table-scroll td:first-child {
  width: 48px;
  min-width: 48px;
  padding: 0 8px;
  color: #c9cdd4;
}
.figma-api-scenarios__dataset-table-scroll td:nth-child(2) {
  width: 68px;
  min-width: 68px;
  padding: 0 8px;
}
.figma-api-scenarios__dataset-table-scroll tr.is-disabled td {
  color: #c9cdd4;
}
.figma-api-scenarios__dataset-table-scroll tbody tr:hover td {
  background: #f7faff;
}
.figma-api-scenarios__dataset-table-scroll th:last-child,
.figma-api-scenarios__dataset-table-scroll td:last-child {
  width: 40px;
  padding: 0;
  text-align: center;
}
.figma-api-scenarios__dataset-table-scroll th button,
.figma-api-scenarios__dataset-table-scroll td:last-child button {
  width: 24px;
  height: 24px;
  padding: 0;
  border: 0;
  background: transparent;
  color: #f53f3f;
}
.figma-api-scenarios__dataset-column-header {
  position: relative;
}
.figma-api-scenarios__dataset-column-remove {
  visibility: hidden;
}
.figma-api-scenarios__dataset-column-header:hover .figma-api-scenarios__dataset-column-remove,
.figma-api-scenarios__dataset-column-remove:focus-visible {
  visibility: visible;
}
.figma-api-scenarios__dataset-table-scroll svg {
  width: 13px;
  height: 13px;
}
.figma-api-scenarios__dataset-editor td input {
  box-sizing: border-box;
  width: 100%;
  height: 28px;
  padding: 0 8px;
  border: 1px solid transparent;
  border-radius: 6px;
  background: transparent;
  color: #1d2129;
  font:
    400 11px/16px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-editor td input:focus {
  border-color: #8db5ff;
  background: #fff;
  outline: 0;
}
.figma-api-scenarios__dataset-editor td input.is-invalid,
.figma-api-scenarios__dataset-editor td input.is-invalid:focus {
  border-color: #ffb3b3;
  background: transparent;
}
.figma-api-scenarios__required-mark {
  margin-left: 3px;
  color: #f53f3f;
}
.figma-api-scenarios__dataset-search {
  position: absolute;
  z-index: 5;
  top: 8px;
  right: 16px;
  display: flex;
  width: 180px;
  height: 28px;
  align-items: center;
  gap: 6px;
  padding: 0 8px;
  border: 1px solid #e5e6eb;
  border-radius: 7px;
  background: #fff;
  color: #86909c;
}
.figma-api-scenarios__dataset-search input {
  min-width: 0;
  flex: 1;
  border: 0;
  outline: 0;
  font:
    400 11px/16px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-search svg {
  width: 12px;
  height: 12px;
}
.figma-api-scenarios__dataset-empty {
  display: flex;
  min-height: 220px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #86909c;
  font:
    400 12px/18px Inter,
    'Noto Sans SC',
    sans-serif;
}
.figma-api-scenarios__dataset-empty svg {
  width: 28px;
  height: 28px;
  margin-bottom: 8px;
  color: #c9cdd4;
}
.figma-api-scenarios__dataset-empty p {
  margin: 0;
}
.figma-api-scenarios__dataset-empty button {
  margin-top: 8px;
  border: 0;
  background: transparent;
  color: #165dff;
  cursor: pointer;
  font:
    400 11px/16px Inter,
    'Noto Sans SC',
    sans-serif;
}
</style>
