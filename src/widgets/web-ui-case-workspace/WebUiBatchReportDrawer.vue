<script setup lang="ts">
import { computed } from 'vue'
import { CopyDocument, Link, View } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

import {
  formatDurationMs,
  formatWebUiDateTime,
  WebUiRunStatusBadge,
  type WebUiRunBatchDetail,
  type WebUiRunSummary,
} from '@/entities/web-ui-automation'
import AppButton from '@/shared/ui/app-button/AppButton.vue'
import AppLoadingState from '@/shared/ui/app-loading-state/AppLoadingState.vue'

const props = defineProps<{
  modelValue: boolean
  detail: WebUiRunBatchDetail | null
  loading: boolean
  reportLink: string
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  'copy-summary': [summary: string]
  'copy-link': []
  share: [batchId: number]
  'open-run': [runId: number]
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value),
})

const orderedRuns = computed(() => {
  const runs = props.detail?.runs ?? []
  return [...runs].sort((first, second) => {
    if (first.status === second.status) {
      return (first.batchSortOrder ?? first.id) - (second.batchSortOrder ?? second.id)
    }
    if (first.status === 'FAILED') {
      return -1
    }
    if (second.status === 'FAILED') {
      return 1
    }
    return (first.batchSortOrder ?? first.id) - (second.batchSortOrder ?? second.id)
  })
})
const failedRuns = computed(() => orderedRuns.value.filter((run) => run.status === 'FAILED'))
const successRate = computed(() => {
  const summary = props.detail?.summary
  if (!summary || summary.totalCases <= 0) {
    return '0%'
  }
  return `${Math.round((summary.successCases / summary.totalCases) * 100)}%`
})

function buildReportSummary() {
  const detail = props.detail
  if (!detail) {
    return ''
  }
  const summary = detail.summary
  const failed = detail.runs.filter((run) => run.status === 'FAILED')
  const lines = [
    `# Web UI 批次报告：${summary.batchName}`,
    '',
    `- 结果：${summary.status}`,
    `- 成功率：${summary.successCases}/${summary.totalCases} (${successRate.value})`,
    `- 失败数：${summary.failedCases}`,
    `- 环境：${summary.environmentName || '-'}`,
    `- 外部构建：${summary.externalBuildId || '-'}`,
    `- 触发人：${summary.operatorName || '-'}`,
    `- 耗时：${formatDurationMs(summary.durationMs)}`,
    `- 开始时间：${formatWebUiDateTime(summary.startedAt)}`,
    `- 报告链接：${props.reportLink}`,
  ]

  if (summary.failureSummary) {
    lines.push(`- 首个失败：${summary.failureSummary}`)
  }
  if (failed.length) {
    lines.push('', '## 失败用例')
    failed.forEach((run) => {
      lines.push(`- ${run.caseName}：${run.failureSummary || '未记录失败摘要'}（Run #${run.id}）`)
    })
  }
  return lines.join('\n')
}

function copyReportSummary() {
  const summary = buildReportSummary()
  if (!summary) {
    ElMessage.warning('暂无可复制的批次报告')
    return
  }
  emit('copy-summary', summary)
}

function getRunRowClassName({ row }: { row: WebUiRunSummary }) {
  return row.status === 'FAILED' ? 'web-ui-batch-table__row--failed' : ''
}
</script>

<template>
  <el-drawer v-model="visible" title="批次报告详情" size="760px">
    <AppLoadingState v-if="loading" text="正在加载批次报告..." />
    <template v-else-if="detail">
      <div class="web-ui-batch-detail-actions">
        <AppButton size="small" :icon="CopyDocument" @click="copyReportSummary">复制报告摘要</AppButton>
        <AppButton size="small" :icon="CopyDocument" @click="emit('copy-link')">复制报告链接</AppButton>
        <AppButton size="small" :icon="Link" @click="emit('share', detail.summary.id)">公开分享</AppButton>
      </div>

      <div class="web-ui-batch-summary">
        <div>
          <span>批次名称</span>
          <strong>{{ detail.summary.batchName }}</strong>
        </div>
        <div>
          <span>结果</span>
          <WebUiRunStatusBadge :status="detail.summary.status" />
        </div>
        <div>
          <span>用例结果</span>
          <strong
            >{{ detail.summary.successCases }} 成功 / {{ detail.summary.failedCases }} 失败 / {{ detail.summary.totalCases }} 总数</strong
          >
        </div>
        <div>
          <span>成功率</span>
          <strong>{{ successRate }}</strong>
        </div>
        <div>
          <span>环境</span>
          <strong>{{ detail.summary.environmentName || '-' }}</strong>
        </div>
        <div>
          <span>外部构建</span>
          <strong>{{ detail.summary.externalBuildId || '-' }}</strong>
        </div>
        <div>
          <span>触发人</span>
          <strong>{{ detail.summary.operatorName || '-' }}</strong>
        </div>
        <div>
          <span>耗时</span>
          <strong>{{ formatDurationMs(detail.summary.durationMs) }}</strong>
        </div>
        <div>
          <span>开始 / 结束</span>
          <strong>{{ formatWebUiDateTime(detail.summary.startedAt) }} / {{ formatWebUiDateTime(detail.summary.finishedAt) }}</strong>
        </div>
      </div>

      <el-alert
        v-if="detail.summary.failureSummary"
        class="web-ui-batch-failure"
        type="error"
        show-icon
        :closable="false"
        :title="detail.summary.failureSummary"
      />

      <section v-if="failedRuns.length" class="web-ui-batch-failed-runs">
        <header>
          <span>失败用例</span>
          <strong>{{ failedRuns.length }} 条需要处理</strong>
        </header>
        <article v-for="run in failedRuns" :key="run.id">
          <div>
            <strong>{{ run.caseName }}</strong>
            <p>{{ run.failureSummary || '未记录失败摘要，请打开运行报告查看步骤证据。' }}</p>
          </div>
          <AppButton size="small" type="primary" :icon="View" @click="emit('open-run', run.id)">查看报告</AppButton>
        </article>
      </section>

      <el-table :data="orderedRuns" row-key="id" border empty-text="暂无运行记录" :row-class-name="getRunRowClassName">
        <el-table-column prop="caseName" label="用例名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="结果" width="96">
          <template #default="{ row }">
            <WebUiRunStatusBadge :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="104">
          <template #default="{ row }">
            {{ formatDurationMs(row.durationMs) }}
          </template>
        </el-table-column>
        <el-table-column label="步骤" width="132">
          <template #default="{ row }"> {{ row.passedSteps }} / {{ row.failedSteps }} / {{ row.skippedSteps }} </template>
        </el-table-column>
        <el-table-column prop="failureSummary" label="失败摘要" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.failureSummary || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="96" fixed="right">
          <template #default="{ row }">
            <el-button :icon="View" link type="primary" @click="emit('open-run', row.id)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </template>
  </el-drawer>
</template>

<style scoped>
.web-ui-batch-detail-actions {
  display: flex;
  justify-content: flex-end;
  margin-bottom: var(--app-space-3);
}

.web-ui-batch-summary {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--app-space-3);
  margin-bottom: var(--app-space-4);
}

.web-ui-batch-summary > div {
  display: grid;
  gap: var(--app-space-1);
  padding: var(--app-space-3);
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius-md);
  background: var(--app-bg-panel);
}

.web-ui-batch-summary strong {
  min-width: 0;
  overflow-wrap: anywhere;
  color: var(--app-text-primary);
  font-size: var(--app-font-size-sm);
}

.web-ui-batch-failure {
  margin-bottom: var(--app-space-3);
}

.web-ui-batch-failed-runs {
  display: grid;
  gap: var(--app-space-2);
  margin-bottom: var(--app-space-3);
  padding: var(--app-space-3);
  border: 1px solid #fecaca;
  border-radius: var(--app-radius-md);
  background: #fff7f7;
}

.web-ui-batch-failed-runs header,
.web-ui-batch-failed-runs article {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--app-space-3);
}

.web-ui-batch-failed-runs header span {
  color: var(--app-text-muted);
  font-size: var(--app-font-size-xs);
}

.web-ui-batch-failed-runs header strong,
.web-ui-batch-failed-runs article strong {
  color: var(--app-danger);
  font-size: var(--app-font-size-sm);
  font-weight: 600;
}

.web-ui-batch-failed-runs article {
  padding: var(--app-space-2) 0 0;
  border-top: 1px solid #fecaca;
}

.web-ui-batch-failed-runs article > div {
  min-width: 0;
}

.web-ui-batch-failed-runs p {
  margin: var(--app-space-1) 0 0;
  overflow-wrap: anywhere;
  color: var(--app-text-secondary);
  font-size: var(--app-font-size-xs);
  line-height: var(--app-line-height-md);
}

@media (max-width: 960px) {
  .web-ui-batch-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
