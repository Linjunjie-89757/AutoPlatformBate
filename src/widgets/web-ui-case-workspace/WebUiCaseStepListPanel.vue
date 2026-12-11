<script setup lang="ts">
import type { Component } from 'vue'
import { ArrowDown, ArrowUp, Copy, GripVertical, Plus, Trash2 } from '@lucide/vue'

import AppButton from '@/shared/ui/app-button/AppButton.vue'
import AppEmptyState from '@/shared/ui/app-empty-state/AppEmptyState.vue'

export interface WebUiCaseStepListItem {
  key: string
  index: number
  order: number
  enabled: boolean
  selected: boolean
  summary: string
  secondaryText: string
  typeLabel: string
  typeIcon: Component
  typeColor: string
  typeBackground: string
}

defineProps<{
  items: WebUiCaseStepListItem[]
}>()

const emit = defineEmits<{
  (event: 'select', index: number): void
  (event: 'enabled-change', payload: { index: number; enabled: boolean }): void
  (event: 'move', payload: { index: number; direction: -1 | 1 }): void
  (event: 'copy', index: number): void
  (event: 'delete', index: number): void
  (event: 'add'): void
}>()
</script>

<template>
  <div v-if="items.length" class="web-ui-case-detail__figma-step-list">
    <div
      v-for="item in items"
      :key="item.key"
      class="web-ui-case-detail__figma-step-row"
      :class="{ 'is-selected': item.selected, 'is-disabled': !item.enabled }"
      :style="{ '--step-accent': item.enabled ? item.typeColor : '#c9cdd4' }"
      role="button"
      tabindex="0"
      @click="emit('select', item.index)"
      @keydown.enter.prevent="emit('select', item.index)"
      @keydown.space.prevent="emit('select', item.index)"
    >
      <GripVertical class="web-ui-case-detail__drag-handle" aria-hidden="true" />
      <el-switch
        class="web-ui-case-detail__figma-step-switch"
        :model-value="item.enabled"
        @click.stop
        @change="emit('enabled-change', { index: item.index, enabled: Boolean($event) })"
      />
      <span class="web-ui-case-detail__figma-step-order">{{ item.order }}</span>
      <span class="web-ui-case-detail__figma-step-type" :style="{ color: item.typeColor, backgroundColor: item.typeBackground }">
        <component :is="item.typeIcon" />
        {{ item.typeLabel }}
      </span>
      <div class="web-ui-case-detail__figma-step-copy">
        <strong>{{ item.summary }}</strong>
        <small v-if="item.secondaryText">{{ item.secondaryText }}</small>
      </div>
      <div class="web-ui-case-detail__figma-step-actions" aria-label="步骤操作">
        <button
          type="button"
          title="上移"
          aria-label="上移"
          :disabled="item.index === 0"
          @click.stop="emit('move', { index: item.index, direction: -1 })"
        >
          <ArrowUp />
        </button>
        <button
          type="button"
          title="下移"
          aria-label="下移"
          :disabled="item.order === items.length"
          @click.stop="emit('move', { index: item.index, direction: 1 })"
        >
          <ArrowDown />
        </button>
        <button type="button" title="复制" aria-label="复制" @click.stop="emit('copy', item.index)"><Copy /></button>
        <button type="button" class="is-danger" title="删除" aria-label="删除" @click.stop="emit('delete', item.index)"><Trash2 /></button>
      </div>
    </div>
    <button type="button" class="web-ui-case-detail__figma-add-step" @click="emit('add')"><Plus />添加测试步骤</button>
  </div>
  <AppEmptyState v-else title="还没有步骤" description="新增第一步后即可继续配置。">
    <template #actions><AppButton type="primary" @click="emit('add')">添加步骤</AppButton></template>
  </AppEmptyState>
</template>

<style scoped>
.web-ui-case-detail__figma-step-list {
  overflow: hidden;
  border: 1px solid #e5e6eb;
  border-radius: 12px;
  background: #ffffff;
}

.web-ui-case-detail__figma-step-row {
  display: grid;
  grid-template-columns: 14px 32px 20px auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  padding: 12px 16px 12px 13px;
  border-bottom: 1px solid #e5e6eb;
  border-left: 3px solid var(--step-accent);
  background: #ffffff;
  cursor: pointer;
  transition: background-color 0.16s ease;
}

.web-ui-case-detail__figma-step-row:hover {
  background: #ffffff;
}

.web-ui-case-detail__figma-step-row.is-selected {
  background: color-mix(in srgb, var(--step-accent) 2.35%, #ffffff);
}

.web-ui-case-detail__figma-step-row.is-disabled {
  opacity: 0.5;
}

.web-ui-case-detail__drag-handle {
  display: block;
  width: 14px;
  height: 14px;
  color: #c9cdd4;
  cursor: grab;
}

.web-ui-case-detail__figma-step-switch :deep(.el-switch__core) {
  width: 28px;
  min-width: 28px;
  height: 14px;
  border: 0;
}

.web-ui-case-detail__figma-step-switch :deep(.el-switch__action) {
  width: 12px;
  height: 12px;
}

.web-ui-case-detail__figma-step-order {
  color: #c9cdd4;
  font-family: var(--app-font-family-mono);
  font-size: 12px;
  line-height: 18px;
  text-align: right;
}

.web-ui-case-detail__figma-step-type {
  display: inline-flex;
  min-width: 0;
  height: 20px;
  align-items: center;
  gap: 4px;
  padding: 0 6px;
  border-radius: 4px;
  font-size: 11px;
  font-weight: 600;
  line-height: 16px;
  white-space: nowrap;
}

.web-ui-case-detail__figma-step-type svg {
  width: 10px;
  height: 10px;
}

.web-ui-case-detail__figma-step-copy {
  display: grid;
  min-width: 0;
  gap: 2px;
}

.web-ui-case-detail__figma-step-copy strong,
.web-ui-case-detail__figma-step-copy small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.web-ui-case-detail__figma-step-copy strong {
  color: #1d2129;
  font-size: 13px;
  font-weight: 500;
  line-height: 18px;
}

.web-ui-case-detail__figma-step-copy small {
  color: #86909c;
  font-size: 11px;
  line-height: 16px;
}

.web-ui-case-detail__figma-step-actions {
  display: flex;
  align-items: center;
  gap: 2px;
}

.web-ui-case-detail__figma-step-actions button {
  display: inline-flex;
  width: 24px;
  height: 24px;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: #86909c;
  cursor: pointer;
}

.web-ui-case-detail__figma-step-actions button:nth-child(-n + 2) {
  width: 24px;
  height: 24px;
}

.web-ui-case-detail__figma-step-actions button:nth-child(n + 3) {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  color: #c9cdd4;
}

.web-ui-case-detail__figma-step-actions button:nth-child(-n + 2) svg {
  width: 12px;
  height: 12px;
}

.web-ui-case-detail__figma-step-actions button:nth-child(n + 3) svg {
  width: 13px;
  height: 13px;
}

.web-ui-case-detail__figma-step-actions button:hover:not(:disabled) {
  background: #f2f3f5;
  color: #1d2129;
}

.web-ui-case-detail__figma-step-actions button:nth-child(-n + 2):hover:not(:disabled) {
  color: #86909c;
}

.web-ui-case-detail__figma-step-actions button.is-danger:hover:not(:disabled) {
  background: #fff0f0;
  color: #f53f3f;
}

.web-ui-case-detail__figma-step-actions button:disabled {
  color: #c9cdd4;
  cursor: not-allowed;
}

.web-ui-case-detail__figma-add-step {
  display: flex;
  width: 100%;
  height: 44px;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border: 0;
  background: #ffffff;
  color: #86909c;
  cursor: pointer;
  font-size: 13px;
  line-height: 20px;
}

.web-ui-case-detail__figma-add-step:hover {
  background: #f4f6fa;
  color: #0fc6c2;
}

.web-ui-case-detail__figma-add-step svg {
  width: 14px;
  height: 14px;
}
</style>
