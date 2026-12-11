<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { Plus, RefreshRight } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { formatWebUiDateTime, webUiAutomationApi, type WebUiCiTokenCreated, type WebUiCiTokenSummary } from '@/entities/web-ui-automation'
import { getRequestErrorMessage } from '@/shared/api/error'
import { confirmAction, confirmDelete } from '@/shared/ui'
import AppButton from '@/shared/ui/app-button/AppButton.vue'

const props = withDefaults(
  defineProps<{
    workspaceCode: string
    workspaceReady?: boolean
    selectedCaseIds?: number[]
    environmentId?: number | null
    variableSetId?: number | null
    refreshKey?: number
  }>(),
  {
    workspaceReady: true,
    selectedCaseIds: () => [],
    environmentId: null,
    variableSetId: null,
    refreshKey: 0,
  },
)

const emit = defineEmits<{
  'loading-change': [loading: boolean]
  'copy-text': [text: string, message?: string]
}>()

const loading = ref(false)
const tokens = ref<WebUiCiTokenSummary[]>([])
const latestCreatedToken = ref<WebUiCiTokenCreated | null>(null)
const dialogVisible = ref(false)
const submitting = ref(false)
const tokenForm = reactive({ tokenName: '' })
let tokenRequestSeq = 0

const ciEndpoint = computed(() => '/api/automation/web/ci/batches/run')
const ciPayloadExample = computed(() =>
  JSON.stringify(
    {
      workspaceCode: props.workspaceCode === 'ALL' ? 'risk-ops' : props.workspaceCode,
      batchName: 'Jenkins Web UI',
      caseIds: props.selectedCaseIds.length ? props.selectedCaseIds : [101, 102],
      environmentId: props.environmentId,
      variableSetId: props.variableSetId,
      headless: true,
      stopOnFailure: false,
      externalBuildId: 'jenkins-${BUILD_NUMBER}',
    },
    null,
    2,
  ),
)
const ciCurlExample = computed(() => {
  const token = latestCreatedToken.value?.token || '<WEB_UI_CI_TOKEN>'
  return [
    `curl -X POST "http://localhost:8080${ciEndpoint.value}" \\`,
    `  -H "Authorization: Bearer ${token}" \\`,
    '  -H "Content-Type: application/json" \\',
    `  -d '${ciPayloadExample.value.replace(/\n/g, '')}'`,
  ].join('\n')
})

async function loadCiTokens() {
  if (!props.workspaceReady) {
    return
  }

  const requestId = ++tokenRequestSeq
  const workspaceCode = props.workspaceCode
  loading.value = true
  emit('loading-change', true)
  try {
    const page = await webUiAutomationApi.getCiTokens(workspaceCode, { pageNo: 1, pageSize: 50 })
    if (requestId === tokenRequestSeq && props.workspaceReady && props.workspaceCode === workspaceCode) {
      tokens.value = page.items
    }
  } catch (error) {
    if (requestId === tokenRequestSeq && props.workspaceReady && props.workspaceCode === workspaceCode) {
      ElMessage.error(getRequestErrorMessage(error))
    }
  } finally {
    if (requestId === tokenRequestSeq && props.workspaceReady && props.workspaceCode === workspaceCode) {
      loading.value = false
      emit('loading-change', false)
    }
  }
}

function openTokenDialog() {
  tokenForm.tokenName = `Jenkins ${new Date().toLocaleDateString()}`
  latestCreatedToken.value = null
  dialogVisible.value = true
}

async function createCiToken() {
  if (!tokenForm.tokenName.trim()) {
    ElMessage.warning('请输入 Token 名称')
    return
  }
  submitting.value = true
  try {
    const token = await webUiAutomationApi.createCiToken(props.workspaceCode, {
      workspaceCode: props.workspaceCode === 'ALL' ? undefined : props.workspaceCode,
      tokenName: tokenForm.tokenName.trim(),
    })
    latestCreatedToken.value = token
    ElMessage.success('CI Token 已创建，请立即复制保存')
    await loadCiTokens()
  } catch (error) {
    ElMessage.error(getRequestErrorMessage(error))
  } finally {
    submitting.value = false
  }
}

async function disableCiToken(token: WebUiCiTokenSummary) {
  try {
    await confirmAction({
      title: '禁用 CI Token',
      message: `确认禁用 Token "${token.tokenName}" 吗？`,
      confirmText: '禁用',
      cancelText: '取消',
    })
    await webUiAutomationApi.disableCiToken(props.workspaceCode, token.id)
    ElMessage.success('CI Token 已禁用')
    await loadCiTokens()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(getRequestErrorMessage(error))
    }
  }
}

async function rotateCiToken(token: WebUiCiTokenSummary) {
  try {
    await confirmAction({
      title: '重新生成 CI Token',
      message: `确认重新生成 Token "${token.tokenName}" 吗？旧 Token 会立即失效。`,
      confirmText: '重新生成',
      cancelText: '取消',
    })
    latestCreatedToken.value = await webUiAutomationApi.rotateCiToken(props.workspaceCode, token.id)
    dialogVisible.value = true
    ElMessage.success('CI Token 已重新生成，请立即复制保存')
    await loadCiTokens()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(getRequestErrorMessage(error))
    }
  }
}

async function deleteCiToken(token: WebUiCiTokenSummary) {
  try {
    await confirmDelete({
      title: '删除 CI Token',
      message: `确认删除 Token "${token.tokenName}" 吗？删除后不可恢复。`,
      confirmText: '确认删除',
    })
    await webUiAutomationApi.deleteCiToken(props.workspaceCode, token.id)
    ElMessage.success('CI Token 已删除')
    await loadCiTokens()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(getRequestErrorMessage(error))
    }
  }
}

watch(
  () => [props.workspaceCode, props.workspaceReady, props.refreshKey] as const,
  (current, previous) => {
    if (previous && (current[0] !== previous[0] || current[1] !== previous[1])) {
      latestCreatedToken.value = null
    }
    if (!props.workspaceReady) {
      tokenRequestSeq += 1
      loading.value = false
      emit('loading-change', false)
      return
    }
    void loadCiTokens()
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  tokenRequestSeq += 1
  emit('loading-change', false)
})
</script>

<template>
  <div class="web-ui-ci-panel">
    <div class="web-ui-ci-panel__header">
      <div>
        <strong>CI 触发入口</strong>
        <p>Jenkins 或流水线可使用 Bearer Token 调用接口触发 Web UI 批量运行。</p>
      </div>
      <div class="web-ui-ci-panel__actions">
        <AppButton :icon="RefreshRight" :loading="loading" @click="loadCiTokens">刷新 Token</AppButton>
        <AppButton type="primary" :icon="Plus" @click="openTokenDialog">创建 Token</AppButton>
      </div>
    </div>
    <code>{{ ciEndpoint }}</code>
    <pre>{{ ciPayloadExample }}</pre>
    <pre>{{ ciCurlExample }}</pre>

    <div v-if="latestCreatedToken" class="web-ui-token-once">
      <strong>新 Token 只显示一次</strong>
      <code>{{ latestCreatedToken.token }}</code>
      <AppButton size="small" @click="emit('copy-text', latestCreatedToken.token, 'Token 已复制')">复制 Token</AppButton>
    </div>

    <el-table v-loading="loading" :data="tokens" row-key="id" border empty-text="暂无 CI Token">
      <el-table-column prop="tokenName" label="Token 名称" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="88">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdBy" label="创建人" min-width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ row.createdBy || '-' }}</template>
      </el-table-column>
      <el-table-column label="最后使用" width="160">
        <template #default="{ row }">{{ formatWebUiDateTime(row.lastUsedAt) }}</template>
      </el-table-column>
      <el-table-column label="更新时间" width="160">
        <template #default="{ row }">{{ formatWebUiDateTime(row.updatedAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" :disabled="row.status === 0" @click="disableCiToken(row)">禁用</el-button>
          <el-button link type="primary" @click="rotateCiToken(row)">重新生成</el-button>
          <el-button link type="danger" @click="deleteCiToken(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <el-dialog v-model="dialogVisible" title="创建 CI Token" width="560px">
    <el-form label-width="96px">
      <el-form-item label="Token 名称">
        <el-input v-model="tokenForm.tokenName" maxlength="80" placeholder="例如 Jenkins 主流水线" />
      </el-form-item>
      <el-alert
        v-if="latestCreatedToken"
        type="warning"
        show-icon
        title="明文 Token 只显示一次，请立即复制到 Jenkins 凭据或安全配置中。"
        :closable="false"
      />
      <div v-if="latestCreatedToken" class="web-ui-token-dialog-value">
        <code>{{ latestCreatedToken.token }}</code>
        <AppButton size="small" @click="emit('copy-text', latestCreatedToken.token, 'Token 已复制')">复制</AppButton>
      </div>
    </el-form>
    <template #footer>
      <AppButton @click="dialogVisible = false">关闭</AppButton>
      <AppButton type="primary" :loading="submitting" @click="createCiToken">创建 Token</AppButton>
    </template>
  </el-dialog>
</template>

<style scoped>
.web-ui-ci-panel {
  display: grid;
  gap: var(--app-space-3);
  margin-bottom: var(--app-space-4);
  padding: var(--app-space-4);
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius-lg);
  background: var(--app-bg-panel);
}

.web-ui-ci-panel__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--app-space-3);
}

.web-ui-ci-panel__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: var(--app-space-2);
}

.web-ui-ci-panel p {
  margin: var(--app-space-1) 0 0;
  color: var(--app-text-muted);
  font-size: var(--app-font-size-sm);
}

.web-ui-ci-panel code,
.web-ui-ci-panel pre,
.web-ui-token-dialog-value code,
.web-ui-token-once code {
  overflow: auto;
  margin: 0;
  padding: var(--app-space-3);
  border-radius: var(--app-radius-md);
  background: var(--app-bg-muted);
  color: var(--app-text-primary);
  font-size: 12px;
}

.web-ui-token-once,
.web-ui-token-dialog-value {
  display: grid;
  gap: var(--app-space-2);
  padding: var(--app-space-3);
  border: 1px solid #fde68a;
  border-radius: var(--app-radius-md);
  background: #fffbeb;
}

@media (max-width: 960px) {
  .web-ui-ci-panel__header {
    flex-direction: column;
  }

  .web-ui-ci-panel__actions {
    width: 100%;
  }
}
</style>
