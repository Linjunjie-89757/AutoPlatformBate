<script setup lang="ts">
import { AlertTriangle, ChevronRight, Filter, GripVertical, Layers, MoreHorizontal, Plus, Save, X } from '@lucide/vue'
import { computed, ref, watch } from 'vue'
import type { ApiScenarioStep } from '@/entities/api-automation'
import { AppDialog, AppDrawer, AppSwitch } from '@/shared/ui'

const props = withDefaults(defineProps<{ initialStep: ApiScenarioStep; isNew: boolean; depth?: number }>(), { depth: 0 })
const emit = defineEmits<{
  close: []
  save: [step: ApiScenarioStep]
  requestAddChild: []
  childrenChange: [children: ApiScenarioStep[]]
  editChild: [index: number]
}>()

const draft = ref(structuredClone(props.initialStep))
const error = ref('')
const confirmClose = ref(false)
const dirty = computed(() => props.isNew || JSON.stringify(draft.value) !== JSON.stringify(props.initialStep))
const conditionType = computed(() => draft.value.conditionType === 'SCRIPT' ? 'SCRIPT' : 'EXPRESSION')
const children = computed(() => draft.value.children || [])
const maxDepthReached = computed(() => (props.depth ?? 0) >= 2)
const dragChildIndex = ref<number | null>(null)
const childMenuIndex = ref<number | null>(null)
const childMenuStyle = ref<Record<string, string>>({})
const expressionPlaceholder = '{{status}} == READY'
const scriptPlaceholder = '// 执行成功表示条件成立；使用 fail(...) 表示不成立\nif (variables.get("status") !== "READY") fail("条件不成立");'

function cloneStep<T>(value: T): T {
  return JSON.parse(JSON.stringify(value)) as T
}

function cloneSteps(value: ApiScenarioStep[]) {
  return cloneStep(value)
}

function assignNewStepIds(step: ApiScenarioStep): ApiScenarioStep {
  step.id = crypto.randomUUID?.() ?? `step-copy-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
  if (step.children?.length) step.children = step.children.map(assignNewStepIds)
  return step
}

watch(() => props.initialStep.children, value => {
  draft.value.children = cloneSteps(value || [])
}, { deep: true })

function close() {
  if (dirty.value) confirmClose.value = true
  else emit('close')
}

function setConditionType(value: 'EXPRESSION' | 'SCRIPT') {
  draft.value.conditionType = value
  error.value = ''
}

watch(() => draft.value.conditionExpression, () => {
  if (error.value) error.value = ''
})

function emitChildrenChange() {
  emit('childrenChange', cloneSteps(draft.value.children || []))
}

function toggleChild(index: number, enabled: boolean) {
  const child = draft.value.children?.[index]
  if (!child) return
  child.enabled = enabled
  emitChildrenChange()
}

function reorderChild(from: number, to: number) {
  const next = [...(draft.value.children || [])]
  const [moved] = next.splice(from, 1)
  if (!moved) return
  next.splice(to, 0, moved)
  draft.value.children = next
  emitChildrenChange()
}

function duplicateChild(index: number) {
  const child = draft.value.children?.[index]
  if (!child) return
  const copy = assignNewStepIds(cloneStep(child))
  copy.stepName = `${child.stepName || childLabel(child)} 副本`
  const next = [...(draft.value.children || [])]
  next.splice(index + 1, 0, copy)
  draft.value.children = next
  childMenuIndex.value = null
  emitChildrenChange()
}

function moveChild(index: number, to: 'top' | 'bottom') {
  const next = [...(draft.value.children || [])]
  const [moved] = next.splice(index, 1)
  if (!moved) return
  next.splice(to === 'top' ? 0 : next.length, 0, moved)
  draft.value.children = next
  childMenuIndex.value = null
  emitChildrenChange()
}

function removeChild(index: number) {
  draft.value.children = (draft.value.children || []).filter((_, childIndex) => childIndex !== index)
  childMenuIndex.value = null
  emitChildrenChange()
}

function toggleChildMenu(index: number, event: MouseEvent) {
  if (childMenuIndex.value === index) {
    childMenuIndex.value = null
    return
  }
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  const menuHeight = 142
  childMenuStyle.value = {
    top: `${Math.max(8, Math.min(rect.bottom, window.innerHeight - menuHeight - 8))}px`,
    right: `${Math.max(8, window.innerWidth - rect.right)}px`,
  }
  childMenuIndex.value = index
}

function onChildDragOver(index: number, event: DragEvent) {
  event.preventDefault()
  if (dragChildIndex.value === null || dragChildIndex.value === index) return
  reorderChild(dragChildIndex.value, index)
  dragChildIndex.value = index
}

function syncChildren(value: ApiScenarioStep[]) {
  draft.value.children = cloneSteps(value)
}

defineExpose({ syncChildren })

function childLabel(step: ApiScenarioStep) {
  const labels: Record<string, string> = {
    API: '引用接口', API_CASE: '引用接口用例', API_SCENARIO: '引用场景', CUSTOM_REQUEST: '自定义请求',
    SCRIPT: '脚本', CONSTANT_TIMER: '等待', LOOP_CONTROLLER: '循环', IF_CONTROLLER: '条件', ONCE_ONLY_CONTROLLER: '仅一次',
  }
  return labels[step.stepType || ''] || '步骤'
}

function childSummary(step: ApiScenarioStep) {
  if (step.stepType === 'CUSTOM_REQUEST') return `${step.requestConfig?.method || 'POST'} ${step.requestConfig?.path || '未填写请求地址'}`
  if (step.stepType === 'SCRIPT') return `JavaScript · ${(step.script || '').split('\n').filter(Boolean).length} 行`
  if (step.stepType === 'CONSTANT_TIMER') return `${step.delayMs ?? 1000}ms`
  if (step.stepType === 'IF_CONTROLLER') return `${step.conditionExpression || '未填写条件'} · ${step.children?.length || 0} 个子步骤`
  if (step.stepType === 'LOOP_CONTROLLER') return `${step.loopType === 'FIXED' ? `固定 ${step.loopCount ?? 1} 次` : step.loopType === 'WHILE' ? '条件循环' : '遍历列表'} · ${step.children?.length || 0} 个子步骤`
  return step.stepType === 'ONCE_ONLY_CONTROLLER' ? `单次执行 · ${step.children?.length || 0} 个子步骤` : '跟随源配置'
}

function childStyle(step: ApiScenarioStep) {
  const styles: Record<string, { color: string; background: string }> = {
    API: { color: '#7816ff', background: '#f5e8ff' }, API_CASE: { color: '#0891b2', background: '#e0f7fa' },
    API_SCENARIO: { color: '#00b42a', background: '#e8ffea' }, CUSTOM_REQUEST: { color: '#165dff', background: '#e8f3ff' },
    SCRIPT: { color: '#f59e0b', background: '#fffbeb' }, CONSTANT_TIMER: { color: '#64748b', background: '#f8fafc' },
    LOOP_CONTROLLER: { color: '#4e5ac8', background: '#eeeeff' }, IF_CONTROLLER: { color: '#e91e8c', background: '#ffe8f5' },
    ONCE_ONLY_CONTROLLER: { color: '#6b7280', background: '#f2f3f5' },
  }
  return styles[step.stepType || ''] || styles.CUSTOM_REQUEST
}

function save() {
  const name = draft.value.stepName.trim()
  if (!name) { error.value = '请输入步骤名称。'; return }
  if (!draft.value.conditionExpression?.trim()) {
    error.value = conditionType.value === 'SCRIPT' ? '条件脚本不能为空。' : '请输入条件表达式。'
    return
  }
  error.value = ''
  emit('save', {
    ...cloneStep(draft.value),
    stepName: name,
    conditionType: conditionType.value,
    conditionExpression: draft.value.conditionExpression,
    children: cloneSteps(draft.value.children || []),
  })
}
</script>

<template>
  <AppDrawer :model-value="true" size="720px" variant="standard" :with-header="true" :show-close="false" drawer-class="scenario-condition-step-drawer" modal-class="scenario-condition-step-overlay" :close-on-click-modal="false" @update:model-value="value => !value && close()">
    <template #header>
      <header class="condition-step__header">
        <span class="condition-step__icon"><Filter :size="18" /></span>
        <div><h3>{{ props.isNew ? '新建条件' : '配置条件' }}</h3><p>按条件分支执行</p></div>
        <button type="button" aria-label="关闭" @click="close"><X :size="17" /></button>
      </header>
    </template>

    <div class="condition-step__body">
      <section class="condition-step__card condition-step__name-card">
        <label>步骤名称 <em>*</em><input v-model="draft.stepName" /></label>
      </section>

      <section class="condition-step__card condition-step__mode-card">
        <label>条件方式 <em>*</em></label>
        <div class="condition-step__modes">
          <button type="button" :class="{ 'is-active': conditionType === 'EXPRESSION' }" @click="setConditionType('EXPRESSION')">表达式</button>
          <button type="button" :class="{ 'is-active': conditionType === 'SCRIPT' }" @click="setConditionType('SCRIPT')">脚本</button>
        </div>
        <label class="condition-step__field">{{ conditionType === 'SCRIPT' ? '条件脚本' : '条件表达式' }} <em>*</em>
          <textarea v-model="draft.conditionExpression" :class="{ 'is-script': conditionType === 'SCRIPT' }" :rows="conditionType === 'SCRIPT' ? 9 : 5" :placeholder="conditionType === 'SCRIPT' ? scriptPlaceholder : expressionPlaceholder" spellcheck="false" />
          <small v-if="conditionType === 'EXPRESSION'">支持 ==、!=、&gt;、&gt;=、&lt;、&lt;=、contains；当前仅支持单条比较。</small>
          <small v-else>脚本执行成功表示条件成立，使用 fail(...) 表示条件不成立。</small>
        </label>
        <p class="condition-step__model-hint">当前模型只执行条件成立分支，不支持 else 或 else if。</p>
      </section>

      <section class="condition-step__card condition-step__children-card">
        <header class="condition-step__children-header">
          <div><strong>条件成立时执行</strong><small>按照列表顺序执行 · {{ children.length }} 个步骤 · 当前层级 {{ props.depth + 1 }} / 3</small></div>
          <button v-if="children.length" type="button" @click="emit('requestAddChild')"><Plus :size="13" />添加子步骤</button>
        </header>
        <div v-if="maxDepthReached" class="condition-step__depth-hint">已达到控制步骤最大嵌套层级，仍可添加请求、脚本、等待或资源引用。</div>
        <div v-if="children.length" class="condition-step__children-list">
          <article v-for="(child, index) in children" :key="child.id || index" draggable="true" class="condition-step__child-row" :class="{ 'is-disabled': child.enabled === false, 'is-dragging': dragChildIndex === index }"
            @dragstart="dragChildIndex = index" @dragend="dragChildIndex = null" @dragover="onChildDragOver(index, $event)">
            <GripVertical class="condition-step__drag" :size="14" />
            <span class="condition-step__index">{{ String(index + 1).padStart(2, '0') }}</span>
            <AppSwitch :model-value="child.enabled !== false" label="启用子步骤" @update:model-value="toggleChild(index, $event)" />
            <b class="condition-step__badge" :style="{ color: childStyle(child).color, background: childStyle(child).background }">{{ childLabel(child) }}</b>
            <div class="condition-step__child-copy"><strong>{{ child.stepName || childLabel(child) }}</strong><small>{{ childSummary(child) }}</small></div>
            <button class="condition-step__child-action" type="button" title="配置" @click="emit('editChild', index)"><ChevronRight :size="14" /></button>
            <button class="condition-step__child-action" type="button" title="更多操作" @click="toggleChildMenu(index, $event)"><MoreHorizontal :size="14" /></button>
            <template v-if="childMenuIndex === index">
              <Teleport to="body">
                <div class="condition-step__menu-backdrop" @click="childMenuIndex = null" />
                <div class="condition-step__child-menu" :style="childMenuStyle">
                  <button type="button" @click="duplicateChild(index)">复制步骤</button>
                  <button type="button" :disabled="index === 0" @click="moveChild(index, 'top')">移到顶部</button>
                  <button type="button" :disabled="index === children.length - 1" @click="moveChild(index, 'bottom')">移到底部</button>
                  <i />
                  <button type="button" class="is-danger" @click="removeChild(index)">删除步骤{{ child.children?.length ? `（含 ${child.children.length} 项）` : '' }}</button>
                </div>
              </Teleport>
            </template>
          </article>
        </div>
        <div v-else class="condition-step__children-empty"><Layers :size="24" /><p>暂无子步骤，添加后将按顺序执行</p><button type="button" @click="emit('requestAddChild')"><Plus :size="13" />添加子步骤</button></div>
      </section>
      <p v-if="error" class="condition-step__error" role="alert">{{ error }}</p>
    </div>

    <template #footer><span class="condition-step__status">{{ dirty ? '存在未保存的修改' : '所有修改已保存' }}</span><button type="button" class="condition-step__cancel condition-step__footer-cancel" @click="close">取消</button><button type="button" class="condition-step__save" @click="save"><Save :size="13" />{{ props.isNew ? '保存并添加' : '保存修改' }}</button></template>
  </AppDrawer>

  <AppDialog v-model="confirmClose" title="放弃未保存的修改？" width="400px" variant="standard" dialog-class="scenario-condition-discard-dialog" modal-class="scenario-condition-discard-overlay" align-center :show-close="false">
    <div class="condition-step__discard"><span><AlertTriangle :size="17" /></span><div><h4>放弃未保存的修改？</h4><p>关闭后，本次填写的配置将不会保留。</p></div></div>
    <div class="condition-step__discard-actions"><button type="button" class="condition-step__cancel" @click="confirmClose = false">继续编辑</button><button type="button" class="condition-step__save is-danger" @click="emit('close')">放弃修改</button></div>
  </AppDialog>
</template>

<style scoped>
:global(.el-overlay.scenario-condition-step-overlay){background:rgb(29 33 41 / 38%)}
:global(.el-drawer.scenario-condition-step-drawer){font-family:Inter,"Noto Sans SC",sans-serif}
:global(.scenario-condition-step-drawer .el-drawer__header){box-sizing:border-box;height:75px;min-height:75px;margin:0;padding:0;border-bottom:1px solid #e5e6eb}
:global(.scenario-condition-step-drawer .el-drawer__body){display:flex;min-height:0;padding:0;overflow:hidden}
:global(.scenario-condition-step-drawer .el-drawer__footer){box-sizing:border-box;height:61px;min-height:61px;padding:0}
:global(.scenario-condition-step-drawer .app-drawer__footer){box-sizing:border-box;height:61px;min-height:61px;align-items:center;padding:14px 20px;border-top-color:#e5e6eb}
.condition-step__header{display:flex;width:100%;height:75px;box-sizing:border-box;align-items:center;gap:12px;padding:0 20px}
.condition-step__icon{display:grid;width:36px;height:36px;place-items:center;border-radius:10px;background:#ffe8f5;color:#e91e8c}
.condition-step__header h3{margin:0;color:#1d2129;font-size:15px;font-weight:600;line-height:22.5px}
.condition-step__header p{margin:1px 0 0;color:#86909c;font-size:11px;line-height:16.5px}
.condition-step__header button{display:grid;width:32px;height:32px;place-items:center;margin-left:auto;border:0;border-radius:8px;background:transparent;color:#86909c}
.condition-step__header button:hover{background:#f2f3f5}
.condition-step__body{flex:1;overflow:auto;padding:20px 6px 20px 20px;background:#fafbfe}
.condition-step__card{padding:16px;border:1px solid #e5e6eb;border-radius:14px;background:#fff}
.condition-step__mode-card{padding:20px}
.condition-step__card+.condition-step__card{margin-top:16px}
.condition-step__card label{display:block;color:#4e5969;font-size:12px;font-weight:500;line-height:18px}
.condition-step__card em{color:#f53f3f;font-style:normal}
.condition-step__card input,.condition-step__card textarea{box-sizing:border-box;width:100%;margin-top:6px;border:1px solid #e5e6eb;border-radius:8px;background:#fff;color:#1d2129;font:400 12px/18px Inter,"Noto Sans SC",sans-serif;outline:none}
.condition-step__card input{height:34px;padding:0 10px}
.condition-step__card textarea{min-height:98px;padding:10px;resize:vertical}
.condition-step__card input:focus,.condition-step__card textarea:focus{border-color:#165dff}
.condition-step__modes{display:flex;gap:8px;margin-top:10px}
.condition-step__modes button{height:32px;padding:0 12px;border:1px solid #e5e6eb;border-radius:8px;background:#fff;color:#4e5969;font:400 11px/16.5px Inter,"Noto Sans SC",sans-serif}
.condition-step__modes button.is-active{border-color:#165dff;background:#e8f3ff;color:#165dff}
.condition-step__field{margin-top:18px}
.condition-step__field textarea.is-script{min-height:194px;background:#101827;color:#dde7f4;border-color:#243047;font-family:ui-monospace,SFMono-Regular,Menlo,Monaco,Consolas,monospace}
.condition-step__field textarea.is-script::placeholder{color:#86909c}
.condition-step__field small{display:block;margin-top:8px;color:#c9cdd4;font-size:11px;line-height:16.5px}
.condition-step__model-hint{margin:16px 0 0;padding:12px;border-radius:10px;background:#e8f3ff;color:#165dff;font-size:11px;line-height:16.5px}
.condition-step__children-card{padding:0;overflow:hidden}
.condition-step__children-header{display:flex;min-height:64px;align-items:center;justify-content:space-between;padding:0 16px;border-bottom:1px solid #e5e6eb}
.condition-step__children-header strong{display:block;color:#1d2129;font-size:13px;font-weight:600;line-height:19.5px}
.condition-step__children-header small{display:block;margin-top:2px;color:#c9cdd4;font-size:11px;line-height:16.5px}
.condition-step__children-header button,.condition-step__children-empty button{display:inline-flex;align-items:center;justify-content:center;gap:5px;padding:0 12px;border:0;border-radius:8px;background:#165dff;color:#fff;font:500 11px/16.5px Inter,"Noto Sans SC",sans-serif;white-space:nowrap}
.condition-step__children-header button{height:28px}
.condition-step__children-empty button{width:92px;height:26px;padding:0 8px}
.condition-step__depth-hint{padding:8px 16px;border-bottom:1px solid #e5e6eb;background:#fff7e8;color:#ff7d00;font-size:10px;line-height:15px}
.condition-step__children-list{max-height:360px;overflow-y:auto;padding:12px}
.condition-step__child-row{position:relative;display:flex;min-height:56px;align-items:center;gap:8px;padding:0 10px;border:1px solid #e5e6eb;border-radius:10px;background:#fff;transition:opacity .15s,box-shadow .15s}
.condition-step__child-row+.condition-step__child-row{margin-top:8px}
.condition-step__child-row.is-disabled{opacity:.6}
.condition-step__child-row.is-dragging{opacity:.55;box-shadow:0 3px 10px rgb(29 33 41 / 10%)}
.condition-step__drag{flex:none;color:#c9cdd4;cursor:grab}
.condition-step__index{width:20px;color:#c9cdd4;font-size:11px;text-align:center}
.condition-step__badge{padding:2px 6px;border-radius:4px;font-size:10px;font-weight:600;white-space:nowrap}
.condition-step__child-copy{min-width:0;flex:1}
.condition-step__child-copy strong,.condition-step__child-copy small{display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.condition-step__child-copy strong{color:#1d2129;font-size:12px;font-weight:500;line-height:18px}
.condition-step__child-copy small{margin-top:2px;color:#c9cdd4;font-size:10px;line-height:15px}
.condition-step__child-action{display:grid;width:24px;height:24px;flex:none;place-items:center;border:0;border-radius:5px;background:transparent;color:#86909c}
.condition-step__child-action:hover{background:#f2f3f5;color:#4e5969}
.condition-step__menu-backdrop{position:fixed;inset:0;z-index:2999}
.condition-step__child-menu{position:fixed;z-index:3000;width:128px;padding:4px;border:1px solid #e5e6eb;border-radius:8px;background:#fff;box-shadow:0 10px 24px rgb(29 33 41 / 14%)}
.condition-step__child-menu button{display:block;width:100%;padding:8px 10px;border:0;border-radius:5px;background:transparent;color:#4e5969;font:400 11px/16px Inter,"Noto Sans SC",sans-serif;text-align:left}
.condition-step__child-menu button:hover{background:#f2f3f5}
.condition-step__child-menu button:disabled{cursor:not-allowed;opacity:.4}
.condition-step__child-menu button.is-danger{color:#f53f3f}
.condition-step__child-menu button.is-danger:hover{background:#fff0f0}
.condition-step__child-menu i{display:block;height:1px;margin:2px 0;background:#e5e6eb}
.condition-step__children-empty{display:flex;min-height:194px;flex-direction:column;align-items:center;justify-content:center;color:#c9cdd4}
.condition-step__children-empty p{margin:10px 0 12px;font-size:12px;line-height:18px}
.condition-step__status{margin-right:auto;color:#c9cdd4;font-size:11px}
.condition-step__cancel,.condition-step__save{display:inline-flex;height:32px;align-items:center;justify-content:center;gap:6px;padding:0 14px;border-radius:8px;font:500 12px/18px Inter,"Noto Sans SC",sans-serif}
.condition-step__footer-cancel{height:28px;padding:0 12px}
.condition-step__cancel{border:1px solid #e5e6eb;background:#fff;color:#4e5969}
.condition-step__save{border:0;background:#165dff;color:#fff}
.condition-step__save.is-danger{background:#f53f3f}
.condition-step__error{margin:16px 0 0;color:#f53f3f;font-size:12px}
:global(.el-overlay.scenario-condition-discard-overlay){background:rgb(29 33 41 / 48%)}
:global(.el-dialog.scenario-condition-discard-dialog){max-width:calc(100% - 32px);border-radius:16px;box-shadow:0 25px 50px -12px rgb(0 0 0 / 25%)}
:global(.el-dialog.scenario-condition-discard-dialog > .el-dialog__header){display:none}
:global(.el-dialog.scenario-condition-discard-dialog > .el-dialog__body){padding:20px}
.condition-step__discard{display:flex;align-items:flex-start;gap:12px}
.condition-step__discard>span{display:grid;width:36px;height:36px;flex:none;place-items:center;border-radius:50%;background:#fff3e8;color:#ff7d00}
.condition-step__discard h4{margin:0;color:#1d2129;font-size:14px;font-weight:600}
.condition-step__discard p{margin:4px 0 0;color:#86909c;font-size:12px;line-height:20px}
.condition-step__discard-actions{display:flex;justify-content:flex-end;gap:8px;margin-top:20px}
</style>
