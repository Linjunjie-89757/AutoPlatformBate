import { onScopeDispose, ref } from 'vue'
import { ElMessage } from 'element-plus'

import { webUiAutomationApi, type WebUiRunBatchDetail, type WebUiRunBatchSummary, type WebUiRunSummary } from '@/entities/web-ui-automation'
import { getRequestErrorMessage } from '@/shared/api/error'

interface UseWebUiExecutionReportsOptions {
  getWorkspaceCode: () => string
  isWorkspaceReady: () => boolean
}

export function useWebUiExecutionReports(options: UseWebUiExecutionReportsOptions) {
  const loadingRuns = ref(false)
  const loadingBatches = ref(false)
  const runs = ref<WebUiRunSummary[]>([])
  const batches = ref<WebUiRunBatchSummary[]>([])
  const runPageNo = ref(1)
  const runPageSize = ref(10)
  const runListTotal = ref(0)
  const batchPageNo = ref(1)
  const batchPageSize = ref(10)
  const batchListTotal = ref(0)
  const runDetailVisible = ref(false)
  const selectedRunId = ref<number | null>(null)
  const batchDetailVisible = ref(false)
  const selectedBatchId = ref<number | null>(null)
  const batchDetail = ref<WebUiRunBatchDetail | null>(null)
  const loadingBatchDetail = ref(false)

  let runListRequestSeq = 0
  let batchListRequestSeq = 0
  let batchDetailRequestSeq = 0

  function invalidatePendingRequests() {
    runListRequestSeq += 1
    batchListRequestSeq += 1
    batchDetailRequestSeq += 1
    loadingRuns.value = false
    loadingBatches.value = false
    loadingBatchDetail.value = false
  }

  onScopeDispose(invalidatePendingRequests)

  async function loadRuns() {
    if (!options.isWorkspaceReady()) {
      return
    }

    const requestId = ++runListRequestSeq
    const workspaceCode = options.getWorkspaceCode()
    const currentPageNo = runPageNo.value
    const currentPageSize = runPageSize.value

    loadingRuns.value = true
    try {
      const page = await webUiAutomationApi.getRuns(workspaceCode, {
        pageNo: currentPageNo,
        pageSize: currentPageSize,
      })
      if (
        requestId === runListRequestSeq &&
        options.isWorkspaceReady() &&
        options.getWorkspaceCode() === workspaceCode &&
        runPageNo.value === currentPageNo &&
        runPageSize.value === currentPageSize
      ) {
        runs.value = page.items
        runListTotal.value = page.total
      }
    } catch (error) {
      if (requestId === runListRequestSeq && options.isWorkspaceReady() && options.getWorkspaceCode() === workspaceCode) {
        ElMessage.error(getRequestErrorMessage(error))
      }
    } finally {
      if (requestId === runListRequestSeq && options.isWorkspaceReady() && options.getWorkspaceCode() === workspaceCode) {
        loadingRuns.value = false
      }
    }
  }

  async function loadBatches() {
    if (!options.isWorkspaceReady()) {
      return
    }

    const requestId = ++batchListRequestSeq
    const workspaceCode = options.getWorkspaceCode()
    const currentPageNo = batchPageNo.value
    const currentPageSize = batchPageSize.value

    loadingBatches.value = true
    try {
      const page = await webUiAutomationApi.getBatches(workspaceCode, {
        pageNo: currentPageNo,
        pageSize: currentPageSize,
      })
      if (
        requestId === batchListRequestSeq &&
        options.isWorkspaceReady() &&
        options.getWorkspaceCode() === workspaceCode &&
        batchPageNo.value === currentPageNo &&
        batchPageSize.value === currentPageSize
      ) {
        batches.value = page.items
        batchListTotal.value = page.total
      }
    } catch (error) {
      if (requestId === batchListRequestSeq && options.isWorkspaceReady() && options.getWorkspaceCode() === workspaceCode) {
        ElMessage.error(getRequestErrorMessage(error))
      }
    } finally {
      if (requestId === batchListRequestSeq && options.isWorkspaceReady() && options.getWorkspaceCode() === workspaceCode) {
        loadingBatches.value = false
      }
    }
  }

  function openRunDetail(runId: number) {
    selectedRunId.value = runId
    runDetailVisible.value = true
  }

  async function openBatchDetail(batchId: number) {
    const requestId = ++batchDetailRequestSeq
    selectedBatchId.value = batchId
    batchDetailVisible.value = true
    loadingBatchDetail.value = true
    try {
      const detail = await webUiAutomationApi.getBatchDetail(options.getWorkspaceCode(), batchId)
      if (requestId === batchDetailRequestSeq && selectedBatchId.value === batchId) {
        batchDetail.value = detail
      }
    } catch (error) {
      if (requestId === batchDetailRequestSeq && selectedBatchId.value === batchId) {
        ElMessage.error(getRequestErrorMessage(error))
      }
    } finally {
      if (requestId === batchDetailRequestSeq && selectedBatchId.value === batchId) {
        loadingBatchDetail.value = false
      }
    }
  }

  function handleRunPageChange(value: number) {
    runPageNo.value = value
    void loadRuns()
  }

  function handleRunPageSizeChange(value: number) {
    runPageSize.value = value
    runPageNo.value = 1
    void loadRuns()
  }

  function handleBatchPageChange(value: number) {
    batchPageNo.value = value
    void loadBatches()
  }

  function handleBatchPageSizeChange(value: number) {
    batchPageSize.value = value
    batchPageNo.value = 1
    void loadBatches()
  }

  return {
    loadingRuns,
    loadingBatches,
    runs,
    batches,
    runPageNo,
    runPageSize,
    runListTotal,
    batchPageNo,
    batchPageSize,
    batchListTotal,
    runDetailVisible,
    selectedRunId,
    batchDetailVisible,
    selectedBatchId,
    batchDetail,
    loadingBatchDetail,
    invalidatePendingRequests,
    loadRuns,
    loadBatches,
    openRunDetail,
    openBatchDetail,
    handleRunPageChange,
    handleRunPageSizeChange,
    handleBatchPageChange,
    handleBatchPageSizeChange,
  }
}
