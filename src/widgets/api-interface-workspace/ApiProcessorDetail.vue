<script setup lang="ts">
import { ChevronDown as AppSelectChevron } from '@lucide/vue'
import { Delete } from '@element-plus/icons-vue'
import { computed, nextTick, ref, watch } from 'vue'
import { CodeXml, Database, Layers, MoreHorizontal, Plus, Sparkles } from '@lucide/vue'

import { AppSwitch } from '@/shared/ui'

import ApiCodeEditor from './ApiCodeEditor.vue'
import type {
  ApiProcessorExtractItemRow,
  ApiProcessorOption,
  ApiProcessorPanelRow,
  ApiProcessorSqlExtractParamRow,
} from './apiProcessorTypes'

const props = defineProps<{
  stage: 'pre' | 'post'
  activeProcessor: ApiProcessorPanelRow | null
  extractVariableTypeOptions: ApiProcessorOption[]
  extractTypeOptions: ApiProcessorOption[]
  hasLatestResponseBody: boolean
  fastExtractionTitle: string
  moreSettingsVisibleKey: string | null
  normalizeSqlExtractParams: (items: ApiProcessorSqlExtractParamRow[] | undefined) => ApiProcessorSqlExtractParamRow[]
  normalizeProcessorExtractItems: (items: ApiProcessorExtractItemRow[] | undefined, processor: ApiProcessorPanelRow) => ApiProcessorExtractItemRow[]
  processorExtractScopeOptions: (item: ApiProcessorExtractItemRow) => ApiProcessorOption[]
  processorExtractExpressionPlaceholder: (item: ApiProcessorExtractItemRow) => string
  showProcessorExtractSpecificIndex: (item: ApiProcessorExtractItemRow) => boolean
  showProcessorExtractRegexSettings: (item: ApiProcessorExtractItemRow) => boolean
  showProcessorExtractXpathSettings: (item: ApiProcessorExtractItemRow) => boolean
}>()

const emit = defineEmits<{
  copy: []
  remove: []
  syncScript: [processor: ApiProcessorPanelRow]
  updateProcessor: [processor: ApiProcessorPanelRow, patch: Partial<ApiProcessorPanelRow>]
  updateProcessorExtractItem: [processor: ApiProcessorPanelRow, index: number, patch: Partial<ApiProcessorExtractItemRow>]
  updateSqlExtractParam: [processor: ApiProcessorPanelRow, index: number, patch: Partial<ApiProcessorSqlExtractParamRow>]
  addSqlExtractParam: [processor: ApiProcessorPanelRow]
  removeSqlExtractParam: [processor: ApiProcessorPanelRow, index: number]
  addExtractItem: [processor: ApiProcessorPanelRow]
  copyExtractItem: [processor: ApiProcessorPanelRow, index: number]
  removeExtractItem: [processor: ApiProcessorPanelRow, index: number]
  extractTypeChange: [processor: ApiProcessorPanelRow, item: ApiProcessorExtractItemRow]
  extractScopeChange: [processor: ApiProcessorPanelRow, item: ApiProcessorExtractItemRow]
  setMoreSettingsVisible: [processorId: string | undefined, index: number, visible: boolean]
  openFastExtraction: [processor: ApiProcessorPanelRow, item: ApiProcessorExtractItemRow]
  dirty: []
}>()

const detailRef = ref<HTMLElement | null>(null)
const bodyRef = ref<HTMLElement | null>(null)

function toggleProcessor() {
  if (!props.activeProcessor) return
  emit('updateProcessor', props.activeProcessor, { enabled: !props.activeProcessor.enabled })
  emit('dirty')
}

function setMoreSettingsVisible(index: number, visible: boolean) {
  emit('setMoreSettingsVisible', props.activeProcessor?.id, index, visible)
}

const waitPresets = [500, 1000, 2000, 5000] as const

function setWaitDelay(delayMs: number) {
  if (!props.activeProcessor) return
  emit('updateProcessor', props.activeProcessor, { delayMs })
  emit('dirty')
}

function updateProcessorField<K extends keyof ApiProcessorPanelRow>(field: K, value: ApiProcessorPanelRow[K], markDirty = true) {
  if (!props.activeProcessor) return
  emit('updateProcessor', props.activeProcessor, { [field]: value } as Partial<ApiProcessorPanelRow>)
  if (markDirty) emit('dirty')
}

function updateExtractItem<K extends keyof ApiProcessorExtractItemRow>(index: number, field: K, value: ApiProcessorExtractItemRow[K], syncScript = true) {
  if (!props.activeProcessor) return
  emit('updateProcessorExtractItem', props.activeProcessor, index, { [field]: value } as Partial<ApiProcessorExtractItemRow>)
  if (syncScript) emit('syncScript', props.activeProcessor)
}

function updateSqlExtractParam<K extends keyof ApiProcessorSqlExtractParamRow>(index: number, field: K, value: ApiProcessorSqlExtractParamRow[K]) {
  if (!props.activeProcessor) return
  emit('updateSqlExtractParam', props.activeProcessor, index, { [field]: value } as Partial<ApiProcessorSqlExtractParamRow>)
  emit('dirty')
}

function clearScript() {
  updateProcessorField('script', '')
}

function formatScript() {
  updateProcessorField('script', (props.activeProcessor?.script || '').trim())
}

function updateWaitDelay(event: Event) {
  const input = event.target as HTMLInputElement
  const parsedDelay = Number(input.value)
  const delayMs = Number.isFinite(parsedDelay)
    ? Math.min(600000, Math.max(1, parsedDelay))
    : 1
  setWaitDelay(delayMs)
}

function waitPresetLabel(delayMs: number) {
  return delayMs >= 1000 ? `${delayMs / 1000}s` : `${delayMs}ms`
}

const scriptApis = computed(() => props.stage === 'pre'
  ? [
      ['setVar(name,val)', '写入变量'],
      ['getVar(name)', '读取变量'],
      ['log(msg)', '输出日志'],
      ['fail(msg)', '主动失败'],
      ['request.headers', '修改请求头'],
      ['request.query', '修改 Query'],
      ['request.body', '修改 Body'],
    ]
  : [
      ['response.status', '响应状态码'],
      ['response.body', '响应体对象'],
      ['response.headers', '响应头'],
      ['setVar(name,val)', '写入变量'],
      ['getVar(name)', '读取变量'],
      ['log(msg)', '输出日志'],
      ['fail(msg)', '主动失败'],
    ])

const descriptionPlaceholder = computed(() => {
  if (props.activeProcessor?.processorType !== 'TIME_WAITING') return '描述此处理器的用途'
  return props.stage === 'pre' ? '描述等待原因，如：等待任务队列初始化' : '描述等待原因'
})

const detailClasses = computed(() => {
  const processorType = props.activeProcessor?.processorType
    ?.toLowerCase()
    .replaceAll('_', '-')

  return [
    'api-processor-detail',
    `is-${props.stage}`,
    processorType ? `is-${processorType}` : 'is-empty',
  ]
})

watch(
  () => props.activeProcessor?.id,
  async () => {
    await nextTick()
    detailRef.value?.scrollTo({ top: 0 })
    bodyRef.value?.scrollTo({ top: 0 })
  },
)
</script>

<template>
  <section ref="detailRef" :class="detailClasses">
    <template v-if="activeProcessor">
      <div class="api-processor-name-row">
        <label class="api-figma-field api-figma-field--fluid">
          <span>处理器名称</span>
          <el-input :model-value="activeProcessor.name" placeholder="处理器名称" @update:model-value="updateProcessorField('name', $event)" />
        </label>
        <div class="api-processor-name-actions">
          <button type="button" @click="emit('copy')">复制</button>
          <button type="button" class="api-row-remove" @click="emit('remove')">删除</button>
        </div>
        <label class="api-figma-enable">
          <AppSwitch
            :model-value="activeProcessor.enabled !== false"
            :label="activeProcessor.enabled === false ? '启用处理器' : '停用处理器'"
            @update:model-value="toggleProcessor"
          />
          <em>启用</em>
        </label>
      </div>

      <div ref="bodyRef" class="api-processor-detail-body">
      <template v-if="activeProcessor.processorType === 'SCRIPT'">
        <div class="api-processor-code-block">
        <div class="api-processor-script-head">
          <span>脚本内容</span>
          <div class="api-processor-script-actions">
            <button type="button" @click="clearScript">清空</button>
            <button type="button" @click="formatScript">格式化</button>
          </div>
        </div>
        <ApiCodeEditor
          :model-value="activeProcessor.script || ''"
          height="258px"
          language="javascript"
          placeholder="请输入 JavaScript 脚本"
          :show-format-button="false"
          theme-variant="dark"
          :font-size="12"
          :line-height="19.5"
          :padding-top="12"
          :padding-bottom="12"
          @change="emit('dirty')"
          @update:model-value="updateProcessorField('script', $event, false)"
        >
          <template #toolbar>
            <CodeXml class="api-processor-script-toolbar-icon" :size="11" aria-hidden="true" />
            <span class="api-processor-language-tag">JavaScript</span>
            <span class="api-processor-api-chip">setVar / getVar / request / response / log / fail</span>
          </template>
        </ApiCodeEditor>
        </div>
        <div class="api-processor-api-card">
          <div class="api-processor-api-card__title">可用 API</div>
          <div class="api-processor-api-card__items">
            <span v-for="([api, description], index) in scriptApis" :key="`${api}-${index}`" class="api-processor-api-card__item">
              <code>{{ api }}</code>
              <small>{{ description }}</small>
            </span>
          </div>
        </div>
      </template>

      <template v-else-if="activeProcessor.processorType === 'SQL'">
        <div class="api-processor-form-grid">
          <label><span>数据源</span><div class="api-processor-datasource"><Database :size="13" aria-hidden="true" /><el-select :suffix-icon="AppSelectChevron" :model-value="activeProcessor.dataSourceName" filterable clearable allow-create default-first-option placeholder="选择数据库连接" @update:model-value="updateProcessorField('dataSourceName', $event)" /></div></label>
          <label><span>查询超时 (ms)</span><input :value="activeProcessor.queryTimeout" class="api-processor-sql-timeout" type="number" min="100" max="60000" step="100" @input="updateProcessorField('queryTimeout', ($event.target as HTMLInputElement).value === '' ? null : Number(($event.target as HTMLInputElement).value), false)" @change="emit('dirty')" /></label>
        </div>
        <div class="api-processor-code-block">
        <div class="api-processor-sql-label"><span>查询语句</span><small>仅支持 SELECT</small></div>
        <ApiCodeEditor
          :model-value="activeProcessor.sql || ''"
          height="158px"
          language="sql"
          placeholder="请输入 SQL 语句"
          :show-format-button="false"
          theme-variant="sql-dark"
          :font-size="12"
          :line-height="19.5"
          :padding-top="12"
          :padding-bottom="12"
          @change="emit('syncScript', activeProcessor)"
          @update:model-value="updateProcessorField('sql', $event, false)"
        >
          <template #toolbar>
            <Database class="api-processor-sql-toolbar-icon" :size="11" aria-hidden="true" />
            <span class="api-processor-language-tag">SQL</span>
          </template>
        </ApiCodeEditor>
        </div>
        <div class="api-processor-mapping-block">
        <div class="api-sql-extract-heading">
          <span>列 → 变量映射</span>
        </div>
        <div class="api-sql-extract-table">
          <div class="api-sql-extract-table__header">
            <span>列名</span>
            <span>写入变量名</span>
            <span>操作</span>
          </div>
          <div v-for="(param, sqlParamIndex) in normalizeSqlExtractParams(activeProcessor.extractParams)" :key="`${activeProcessor.id}-sql-${sqlParamIndex}`" class="api-sql-extract-table__row">
            <input :value="param.value" class="api-sql-extract-native-input api-sql-extract-input--column" placeholder="e.g. token" @input="updateSqlExtractParam(sqlParamIndex, 'value', ($event.target as HTMLInputElement).value)" />
            <input :value="param.key" class="api-sql-extract-native-input api-sql-extract-input--variable" placeholder="变量名" @input="updateSqlExtractParam(sqlParamIndex, 'key', ($event.target as HTMLInputElement).value)" />
            <button type="button" class="api-row-remove api-sql-extract-table__delete" aria-label="删除" title="删除" @click="emit('removeSqlExtractParam', activeProcessor, sqlParamIndex)"><el-icon><Delete /></el-icon></button>
          </div>
          <button type="button" class="api-processor-table-add" @click="emit('addSqlExtractParam', activeProcessor)">
            <Plus :size="12" aria-hidden="true" /><span>添加列</span>
          </button>
        </div>
        </div>
        <label class="api-figma-field api-processor-sql-result">
          <span>完整结果变量（选填）</span>
          <el-input :model-value="activeProcessor.resultVariable" placeholder="将查询结果数组整体存入此变量" @update:model-value="updateProcessorField('resultVariable', $event)" />
        </label>
      </template>

      <template v-else-if="activeProcessor.processorType === 'EXTRACT'">
        <div class="api-processor-extract-panel">
          <div class="api-processor-extract-toolbar">
            <span>提取参数</span>
          </div>
          <div class="api-processor-extract-scroll">
            <div class="api-processor-extract-grid">
              <div class="api-processor-extract-header"><span>变量名</span><span>描述</span><span>变量类型</span><span>提取方式</span><span>提取范围</span><span>表达式</span><span>操作</span></div>
              <div v-if="activeProcessor.extractors?.length === 0" class="api-processor-extract-empty">
                <Layers :size="22" aria-hidden="true" /><span>暂无提取项</span>
              </div>
              <div v-for="(item, extractIndex) in normalizeProcessorExtractItems(activeProcessor.extractors, activeProcessor)" :key="item.id || extractIndex" class="api-processor-extract-row">
                <el-input :model-value="item.variableName" placeholder="例如 token" @update:model-value="updateExtractItem(extractIndex, 'variableName', $event)" />
                <el-input :model-value="item.description" placeholder="可选" @update:model-value="updateExtractItem(extractIndex, 'description', $event)" />
                <el-select :suffix-icon="AppSelectChevron" :model-value="item.variableType" @update:model-value="updateExtractItem(extractIndex, 'variableType', $event)"><el-option v-for="option in extractVariableTypeOptions" :key="option.value" :label="option.label" :value="option.value" /></el-select>
                <el-select :suffix-icon="AppSelectChevron" :model-value="item.extractType" @update:model-value="updateExtractItem(extractIndex, 'extractType', $event, false)" @change="emit('extractTypeChange', activeProcessor, item)"><el-option v-for="option in extractTypeOptions" :key="option.value" :label="option.label" :value="option.value" /></el-select>
                <el-select :suffix-icon="AppSelectChevron" :model-value="item.extractScope" :disabled="item.extractType !== 'REGEX'" @update:model-value="updateExtractItem(extractIndex, 'extractScope', $event, false)" @change="emit('extractScopeChange', activeProcessor, item)"><el-option v-for="option in processorExtractScopeOptions(item)" :key="option.value" :label="option.label" :value="option.value" /></el-select>
                <el-input :model-value="item.expression" :placeholder="processorExtractExpressionPlaceholder(item)" @update:model-value="updateExtractItem(extractIndex, 'expression', $event)">
                  <template #suffix>
                    <button type="button" :class="['api-fast-extraction-suffix-button', { 'is-disabled': !hasLatestResponseBody }]" :disabled="!hasLatestResponseBody" :title="fastExtractionTitle" @click.stop="emit('openFastExtraction', activeProcessor, item)">
                      <Sparkles :size="11" aria-hidden="true" />
                    </button>
                  </template>
                </el-input>
                <span class="api-processor-extract-actions">
                  <el-popover placement="bottom-end" :width="220" trigger="click" popper-class="api-processor-extract-more-popper" :visible="moreSettingsVisibleKey === `${activeProcessor?.id || ''}-${extractIndex}`" @update:visible="setMoreSettingsVisible(extractIndex, $event)">
                    <template #reference>
                      <button
                        type="button"
                        class="api-processor-extract-more"
                        :class="{ 'is-active': moreSettingsVisibleKey === `${activeProcessor?.id || ''}-${extractIndex}` }"
                        aria-label="更多设置"
                      ><MoreHorizontal :size="14" aria-hidden="true" /></button>
                    </template>
                    <div class="api-processor-extract-more-panel">
                      <button type="button" class="api-processor-extract-copy" @click="emit('copyExtractItem', activeProcessor, extractIndex)">复制当前提取项</button>
                      <div class="api-processor-extract-more-divider"></div>
                      <div class="api-processor-extract-more-title">高级设置</div>
                      <div class="api-processor-extract-more-group">
                        <div class="api-processor-extract-more-label">结果匹配规则</div>
                        <el-radio-group :model-value="item.resultMatchingRule" size="small" @update:model-value="updateExtractItem(extractIndex, 'resultMatchingRule', $event)">
                          <el-radio value="RANDOM">随机</el-radio>
                          <el-radio value="SPECIFIC">指定</el-radio>
                          <el-radio value="ALL">全部</el-radio>
                        </el-radio-group>
                        <div v-if="showProcessorExtractSpecificIndex(item)" class="api-processor-extract-more-index">
                          <input :value="item.resultMatchingRuleNum" type="number" min="1" @input="updateExtractItem(extractIndex, 'resultMatchingRuleNum', ($event.target as HTMLInputElement).value === '' ? null : Number(($event.target as HTMLInputElement).value), false)" @change="emit('syncScript', activeProcessor)" />
                        </div>
                      </div>
                      <label v-if="showProcessorExtractRegexSettings(item)" class="api-processor-extract-more-select">
                        <span>Regex 分组</span>
                        <select class="app-native-select" :value="item.expressionMatchingRule" @change="updateExtractItem(extractIndex, 'expressionMatchingRule', ($event.target as HTMLSelectElement).value)">
                          <option value="EXPRESSION">整段匹配</option>
                          <option value="GROUP">分组 1</option>
                        </select>
                      </label>
                      <label v-if="showProcessorExtractXpathSettings(item)" class="api-processor-extract-more-select">
                        <span>内容格式</span>
                        <select class="app-native-select" :value="item.responseFormat" @change="updateExtractItem(extractIndex, 'responseFormat', ($event.target as HTMLSelectElement).value)">
                          <option value="XML">XML</option>
                          <option value="HTML">HTML</option>
                        </select>
                      </label>
                    </div>
                  </el-popover>
                  <button type="button" class="api-row-remove api-processor-extract-delete" aria-label="删除提取项" title="删除" @click="emit('removeExtractItem', activeProcessor, extractIndex)"><el-icon><Delete /></el-icon></button>
                </span>
              </div>
              <button type="button" class="api-processor-table-add" @click="emit('addExtractItem', activeProcessor)">
                <Plus :size="12" aria-hidden="true" /><span>添加提取项</span>
              </button>
            </div>
          </div>
        </div>
      </template>

      <template v-else-if="activeProcessor.processorType === 'TIME_WAITING'">
        <div class="api-processor-wait">
          <span class="api-processor-wait__label">等待时长</span>
          <div class="api-processor-wait__input-row">
            <input
              class="api-processor-wait__input"
              type="number"
              :value="activeProcessor.delayMs"
              min="1"
              max="600000"
              @input="updateWaitDelay"
            />
            <span class="api-processor-wait__unit">毫秒 (ms)</span>
          </div>
          <div class="api-processor-wait__presets">
            <button
              v-for="delayMs in waitPresets"
              :key="delayMs"
              type="button"
              :class="{ 'is-active': activeProcessor.delayMs === delayMs }"
              @click="setWaitDelay(delayMs)"
            >
              {{ waitPresetLabel(delayMs) }}
            </button>
          </div>
          <p class="api-processor-wait__hint">最长 600,000 ms（10 分钟）</p>
        </div>
      </template>

      <label class="api-figma-field">
        <span>说明（选填）</span>
        <el-input :model-value="activeProcessor.description" :placeholder="descriptionPlaceholder" @update:model-value="updateProcessorField('description', $event)" />
      </label>
      </div>
    </template>
    <div v-else class="api-processor-empty api-processor-empty--inline">
      <Layers class="api-processor-empty-icon" :size="28" aria-hidden="true" />
      <span>选择左侧处理器进行编辑</span>
    </div>
  </section>
</template>

<style scoped src="./styles/api-processor-detail.css"></style>
