<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { ChevronDown as AppSelectChevron } from '@lucide/vue'
import { ElMessage } from 'element-plus'

import {
  WEB_UI_LOCATOR_OPTIONS,
  formatLocatorType,
  webUiAutomationApi,
  type WebUiElementItem,
  type WebUiLocatorType,
} from '@/entities/web-ui-automation'
import { getRequestErrorMessage } from '@/shared/api/error'
import AppButton from '@/shared/ui/app-button/AppButton.vue'
import AppEmptyState from '@/shared/ui/app-empty-state/AppEmptyState.vue'
import AppLoadingState from '@/shared/ui/app-loading-state/AppLoadingState.vue'

const props = defineProps<{
  modelValue: boolean
  workspaceCode: string
}>()

const emit = defineEmits<{
  (event: 'update:modelValue', value: boolean): void
  (event: 'select', item: WebUiElementItem): void
}>()

const dialogVisible = computed({
  get: () => props.modelValue,
  set: value => emit('update:modelValue', value),
})

const loading = ref(false)
const keyword = ref('')
const locatorType = ref<WebUiLocatorType | ''>('')
const items = ref<WebUiElementItem[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = 20
let searchTimer: ReturnType<typeof window.setTimeout> | null = null
let requestSeq = 0

async function loadItems(append: boolean) {
  const requestId = ++requestSeq
  const targetPageNo = append ? pageNo.value + 1 : 1
  loading.value = true
  try {
    const result = await webUiAutomationApi.getElements(props.workspaceCode, {
      keyword: keyword.value.trim() || undefined,
      status: 'ENABLED',
      pageNo: targetPageNo,
      pageSize,
      ...(locatorType.value ? { locatorType: locatorType.value } : {}),
    })
    if (requestId !== requestSeq) {
      return
    }
    pageNo.value = targetPageNo
    total.value = result.total
    items.value = append ? [...items.value, ...result.items] : result.items
  } catch (error) {
    if (requestId === requestSeq) {
      ElMessage.error(getRequestErrorMessage(error))
    }
  } finally {
    if (requestId === requestSeq) {
      loading.value = false
    }
  }
}

function refreshItems() {
  pageNo.value = 1
  void loadItems(false)
}

function getLocationText(item: WebUiElementItem) {
  return [item.pageName, item.groupName].filter(Boolean).join(' / ') || '未分组'
}

function formatValidation(item: WebUiElementItem) {
  if (item.lastValidateResult === 'PASSED') {
    return `通过 ${item.lastMatchCount ?? 0}`
  }
  if (item.lastValidateResult === 'FAILED') {
    return '失败'
  }
  return '未验证'
}

function getValidationTagType(item: WebUiElementItem) {
  if (item.lastValidateResult === 'PASSED') return 'success'
  if (item.lastValidateResult === 'FAILED') return 'danger'
  return 'info'
}

watch(
  () => props.modelValue,
  visible => {
    if (visible) {
      pageNo.value = 1
      void loadItems(false)
    }
  },
)

watch(keyword, () => {
  if (!props.modelValue) {
    return
  }
  if (searchTimer) {
    window.clearTimeout(searchTimer)
  }
  searchTimer = window.setTimeout(() => {
    if (props.modelValue) {
      refreshItems()
    }
  }, 300)
})

watch(locatorType, () => {
  if (props.modelValue) {
    refreshItems()
  }
})

onBeforeUnmount(() => {
  if (searchTimer) {
    window.clearTimeout(searchTimer)
  }
})
</script>

<template>
  <el-dialog
    v-model="dialogVisible"
    title="选择元素库元素"
    width="720px"
    destroy-on-close
  >
    <div class="web-ui-element-picker">
      <div class="web-ui-element-picker__toolbar">
        <el-input
          v-model="keyword"
          placeholder="搜索元素名称、页面、分组或定位值"
          clearable
        />
        <el-select v-model="locatorType" :suffix-icon="AppSelectChevron" placeholder="定位方式" clearable>
          <el-option v-for="item in WEB_UI_LOCATOR_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </div>

      <AppLoadingState v-if="loading && !items.length" title="正在加载元素" description="正在读取当前工作区的元素库。" />
      <AppEmptyState v-else-if="!items.length" title="暂无可选元素" description="可以调整搜索条件，或先到元素库维护页面新增元素。" />
      <div v-else class="web-ui-element-picker__list">
        <button
          v-for="item in items"
          :key="item.id"
          type="button"
          class="web-ui-element-picker__item"
          @click="emit('select', item)"
        >
          <span class="web-ui-element-picker__main">
            <strong>{{ item.elementName }}</strong>
            <small>{{ getLocationText(item) }}</small>
          </span>
          <span class="web-ui-element-picker__locator">
            <el-tag effect="light" size="small">{{ formatLocatorType(item.locatorType) }}</el-tag>
            <small>{{ item.locatorValue }}</small>
          </span>
          <el-tag :type="getValidationTagType(item)" effect="light" size="small">
            {{ formatValidation(item) }}
          </el-tag>
        </button>
      </div>
    </div>

    <template #footer>
      <div class="web-ui-element-picker__footer">
        <span>已显示 {{ items.length }} / {{ total }} 个元素</span>
        <div>
          <AppButton @click="dialogVisible = false">取消</AppButton>
          <AppButton
            :disabled="items.length >= total"
            :loading="loading && items.length > 0"
            @click="loadItems(true)"
          >
            加载更多
          </AppButton>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped>
.web-ui-element-picker {
  display: flex;
  flex-direction: column;
  gap: var(--app-space-3);
  min-height: 280px;
}

.web-ui-element-picker__toolbar {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 160px;
  gap: var(--app-space-3);
}

.web-ui-element-picker__list {
  display: grid;
  gap: var(--app-space-2);
  max-height: 420px;
  overflow: auto;
}

.web-ui-element-picker__item {
  display: grid;
  grid-template-columns: minmax(160px, 1fr) minmax(220px, 1.2fr) auto;
  align-items: center;
  gap: var(--app-space-3);
  width: 100%;
  padding: var(--app-space-3);
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius-md);
  background: var(--app-bg-panel);
  color: var(--app-text-main);
  cursor: pointer;
  text-align: left;
}

.web-ui-element-picker__item:hover,
.web-ui-element-picker__item:focus-visible {
  border-color: var(--app-primary);
  background: var(--app-primary-soft);
  outline: none;
}

.web-ui-element-picker__main,
.web-ui-element-picker__locator {
  display: grid;
  gap: 3px;
  min-width: 0;
}

.web-ui-element-picker__main strong,
.web-ui-element-picker__main small,
.web-ui-element-picker__locator small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.web-ui-element-picker__main strong {
  color: var(--app-text-primary);
  font-size: var(--app-font-size-sm);
}

.web-ui-element-picker__main small,
.web-ui-element-picker__locator small {
  color: var(--app-text-muted);
  font-size: var(--app-font-size-xs);
}

.web-ui-element-picker__locator {
  display: grid;
  gap: 3px;
  min-width: 0;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
}

.web-ui-element-picker__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--app-space-3);
  color: var(--app-text-muted);
  font-size: var(--app-font-size-sm);
}

.web-ui-element-picker__footer > div {
  display: flex;
  gap: var(--app-space-2);
}

@media (max-width: 900px) {
  .web-ui-element-picker__toolbar,
  .web-ui-element-picker__item {
    grid-template-columns: 1fr;
  }
}
</style>
