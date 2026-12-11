<script setup lang="ts">
import { computed } from 'vue'
import { ArrowDown, ArrowUp, ChevronRight, Copy, GripVertical, Plus, Trash2 } from '@lucide/vue'

import { AppSwitch } from '@/shared/ui'

import {
  isScenarioControllerStep,
  MAX_SCENARIO_STEP_TREE_DEPTH,
  type ScenarioStepNode,
  type ScenarioStepType,
  type ScenarioStepVisualConfig,
} from './lib/apiScenarioStepTree'

defineOptions({ name: 'ApiScenarioStepNode' })

const props = withDefaults(defineProps<{
  step: ScenarioStepNode
  index: number
  depth?: number
  siblings: ScenarioStepNode[]
  canEdit: boolean
  isNewScenario: boolean
  stepTypeConfig: ScenarioStepVisualConfig
}>(), {
  depth: 0,
})

const emit = defineEmits<{
  (event: 'toggle-enabled', payload: { step: ScenarioStepNode; enabled: boolean }): void
  (event: 'configure', step: ScenarioStepNode): void
  (event: 'move', payload: { steps: ScenarioStepNode[]; index: number; direction: -1 | 1 }): void
  (event: 'duplicate', payload: { steps: ScenarioStepNode[]; index: number }): void
  (event: 'remove', payload: { steps: ScenarioStepNode[]; index: number }): void
  (event: 'add-child', step: ScenarioStepNode): void
}>()

const canOperate = computed(() => props.canEdit || props.isNewScenario)
const rowDepthClass = computed(() => {
  if (props.depth === 1) return 'figma-api-scenarios__step-row--child'
  if (props.depth === 2) return 'figma-api-scenarios__step-row--child figma-api-scenarios__step-row--grandchild'
  if (props.depth === 3) return 'figma-api-scenarios__step-row--child figma-api-scenarios__step-row--great-grandchild'
  return ''
})
const isController = computed(() => isScenarioControllerStep(props.step.type))
const stepConfig = computed(() => props.stepTypeConfig[props.step.type])

function stepTypeLabel(type: ScenarioStepType) {
  return props.stepTypeConfig[type].label
}

function move(direction: -1 | 1) {
  emit('move', { steps: props.siblings, index: props.index, direction })
}

function duplicate() {
  emit('duplicate', { steps: props.siblings, index: props.index })
}

function remove() {
  emit('remove', { steps: props.siblings, index: props.index })
}
</script>

<template>
  <article
    class="figma-api-scenarios__step-row"
    :class="[rowDepthClass, { 'is-disabled': !step.enabled, 'is-controller': isController, 'has-actions': canOperate }]"
    :style="{ '--step-color': stepConfig.color }"
  >
    <div v-if="depth === 0" class="figma-api-scenarios__step-row-main">
      <GripVertical class="figma-api-scenarios__drag-handle" />
      <AppSwitch
        :model-value="step.enabled"
        label="启用场景步骤"
        :disabled="!canOperate"
        @update:model-value="emit('toggle-enabled', { step, enabled: $event })"
      />
      <span class="figma-api-scenarios__step-index">{{ index + 1 }}</span>
      <b class="figma-api-scenarios__step-type" :style="{ color: stepConfig.color, background: stepConfig.background }">{{ stepTypeLabel(step.type) }}</b>
      <b v-if="step.method" class="figma-api-scenarios__method" :class="`is-${step.method.toLowerCase()}`">{{ step.method }}</b>
      <p><strong>{{ step.label }}</strong></p>
      <small v-if="step.method && step.detail" class="figma-api-scenarios__step-path">{{ step.detail }}</small>
      <em v-if="isController" :style="{ color: stepConfig.color, background: stepConfig.background }">{{ step.children?.length || 0 }} 子步骤</em>
      <div v-if="canOperate" class="figma-api-scenarios__step-actions">
        <button type="button" title="配置" @click="emit('configure', step)"><ChevronRight /></button>
        <button type="button" title="上移" :disabled="index === 0" @click="move(-1)"><ArrowUp /></button>
        <button type="button" title="下移" :disabled="index === siblings.length - 1" @click="move(1)"><ArrowDown /></button>
        <button type="button" title="复制" @click="duplicate"><Copy /></button>
        <button type="button" title="删除" @click="remove"><Trash2 /></button>
      </div>
    </div>
    <template v-else>
      <GripVertical class="figma-api-scenarios__drag-handle" />
      <AppSwitch
        :model-value="step.enabled"
        label="启用子步骤"
        @update:model-value="emit('toggle-enabled', { step, enabled: $event })"
      />
      <span class="figma-api-scenarios__step-index">{{ index + 1 }}</span>
      <b class="figma-api-scenarios__step-type" :style="{ color: stepConfig.color, background: stepConfig.background }">{{ stepTypeLabel(step.type) }}</b>
      <b v-if="step.method" class="figma-api-scenarios__method" :class="`is-${step.method.toLowerCase()}`">{{ step.method }}</b>
      <p><strong>{{ step.label }}</strong></p>
      <small v-if="step.detail" class="figma-api-scenarios__step-path">{{ step.detail }}</small>
      <em v-if="isController" :style="{ color: stepConfig.color, background: stepConfig.background }">{{ step.children?.length || 0 }} 子步骤</em>
      <div v-if="canOperate" class="figma-api-scenarios__step-actions">
        <button type="button" title="配置" @click="emit('configure', step)"><ChevronRight /></button>
        <button type="button" title="上移" :disabled="index === 0" @click="move(-1)"><ArrowUp /></button>
        <button type="button" title="下移" :disabled="index === siblings.length - 1" @click="move(1)"><ArrowDown /></button>
        <button type="button" title="复制" @click="duplicate"><Copy /></button>
        <button type="button" title="删除" @click="remove"><Trash2 /></button>
      </div>
    </template>
  </article>
  <template v-if="isController">
    <button
      v-if="canOperate && depth === 1"
      class="figma-api-scenarios__add-child figma-api-scenarios__add-child--nested"
      type="button"
      :style="{ color: stepConfig.color }"
      @click="emit('add-child', step)"
    >
      <Plus />添加子步骤
    </button>
    <template v-if="depth < MAX_SCENARIO_STEP_TREE_DEPTH">
      <ApiScenarioStepNode
        v-for="(child, childIndex) in step.children"
        :key="child.id"
        :step="child"
        :index="childIndex"
        :depth="depth + 1"
        :siblings="step.children || []"
        :can-edit="canEdit"
        :is-new-scenario="isNewScenario"
        :step-type-config="stepTypeConfig"
        @toggle-enabled="emit('toggle-enabled', $event)"
        @configure="emit('configure', $event)"
        @move="emit('move', $event)"
        @duplicate="emit('duplicate', $event)"
        @remove="emit('remove', $event)"
        @add-child="emit('add-child', $event)"
      />
    </template>
  </template>
  <button
    v-if="isController && canOperate && (depth === 0 || depth === 2)"
    class="figma-api-scenarios__add-child"
    :class="{ 'figma-api-scenarios__add-child--deep': depth === 2 }"
    type="button"
    :style="{ color: stepConfig.color }"
    @click="emit('add-child', step)"
  >
    <Plus />添加子步骤
  </button>
</template>

<style scoped>
.figma-api-scenarios__step-row { position: relative; display: flex; box-sizing: border-box; height: 44px; min-height: 44px; align-items: center; gap: 8px; margin: 0; padding: 0 12px; border: 0; border-radius: 0; background: #fff; box-shadow: none; transition: border-color .15s ease, box-shadow .15s ease; }
.figma-api-scenarios__step-row-main { display: flex; min-width: 0; width: 100%; height: 100%; align-items: center; gap: 7px; }
.figma-api-scenarios__step-row.is-controller { border-left: 3px solid var(--step-color); }
.figma-api-scenarios__step-row--child { height: 40px; min-height: 40px; padding-left: 32px; background: #fafbff; }
.figma-api-scenarios__step-row--grandchild { padding-left: 52px; }
.figma-api-scenarios__step-row--great-grandchild { padding-left: 72px; }
.figma-api-scenarios__step-row--child.is-controller { height: 40px; min-height: 40px; padding-left: 32px; border-left-width: 2px; }
.figma-api-scenarios__step-row--grandchild.is-controller { padding-left: 52px; }
.figma-api-scenarios__step-row--great-grandchild.is-controller { padding-left: 72px; }
.figma-api-scenarios__step-row:hover { background: rgb(245 248 255 / 72%); box-shadow: inset 0 0 0 1px #bfd4ff; }
.figma-api-scenarios__step-row.is-disabled { background: #fafafa; opacity: .5; }
.figma-api-scenarios__drag-handle { width: 14px; height: 14px; flex: 0 0 14px; color: #c9cdd4; cursor: grab; }
.figma-api-scenarios__step-row:hover .figma-api-scenarios__drag-handle { color: #86909c; }
.figma-api-scenarios__step-index { width: 20px; flex: 0 0 20px; color: #c9cdd4; font: 400 11px/16.5px Inter, 'Noto Sans SC', sans-serif; text-align: center; }
.figma-api-scenarios__step-type, .figma-api-scenarios__method { display: inline-flex; box-sizing: border-box; height: 18.5px; flex: 0 0 auto; align-items: center; padding: 0 6px; border-radius: 4px; font: 700 10px/15px Inter, 'Noto Sans SC', sans-serif; white-space: nowrap; }
.figma-api-scenarios__method { width: 56px; justify-content: center; padding: 0; }
.figma-api-scenarios__method.is-get { background: #e8ffea; color: #00b42a; }
.figma-api-scenarios__method.is-post { background: #e8f3ff; color: #165dff; }
.figma-api-scenarios__method.is-put { background: #fff3e8; color: #ff7d00; }
.figma-api-scenarios__method.is-delete { background: #ffeeee; color: #f53f3f; }
.figma-api-scenarios__method.is-patch { background: #f5e8ff; color: #7816ff; }
.figma-api-scenarios__step-row p { display: flex; min-width: 0; align-items: baseline; flex: 1; gap: 7px; margin: 0; }
.figma-api-scenarios__step-row p strong { overflow: hidden; color: #1d2129; font: 400 13px/19.5px Inter, 'Noto Sans SC', sans-serif; text-overflow: ellipsis; white-space: nowrap; }
.figma-api-scenarios__step-path { max-width: 200px; overflow: hidden; margin-left: auto; color: #86909c; font: 400 11px/16px 'JetBrains Mono', Consolas, monospace; text-align: right; text-overflow: ellipsis; white-space: nowrap; }
.figma-api-scenarios__step-row em { display: inline-flex; box-sizing: border-box; height: 18px; align-items: center; padding: 0 5px; border-radius: 3px; font: 400 10px/15px Inter, 'Noto Sans SC', sans-serif; font-style: normal; white-space: nowrap; }
.figma-api-scenarios__step-actions { position: absolute; z-index: 1; top: 10px; right: 12px; display: flex; gap: 1px; margin-left: auto; background: inherit; opacity: 0; transition: opacity .15s ease; }
.figma-api-scenarios__step-row:hover .figma-api-scenarios__step-actions { opacity: 1; }
.figma-api-scenarios__step-actions button { display: inline-flex; width: 24px; height: 24px; align-items: center; justify-content: center; padding: 0; border: 0; border-radius: 4px; background: transparent; color: #86909c; cursor: pointer; }
.figma-api-scenarios__step-actions button:hover:not(:disabled) { background: #f2f3f5; color: #4e5969; }
.figma-api-scenarios__step-actions button:last-child:hover:not(:disabled) { background: #ffeeee; color: #f53f3f; }
.figma-api-scenarios__step-actions button:disabled { cursor: not-allowed; opacity: .35; }
.figma-api-scenarios__step-actions svg { width: 12px; height: 12px; }
.figma-api-scenarios__add-child { display: flex; box-sizing: border-box; width: 103.25px; height: 27px; align-items: center; justify-content: center; gap: 5.25px; margin: 0 0 0 32px; padding: 0; border: 0; background: transparent; cursor: pointer; font: 400 11px/16.5px Inter, 'Noto Sans SC', sans-serif; }
.figma-api-scenarios__add-child--nested { margin-left: 52px; }
.figma-api-scenarios__add-child--deep { margin-left: 72px; }
.figma-api-scenarios__add-child svg { width: 11px; height: 11px; }
</style>
