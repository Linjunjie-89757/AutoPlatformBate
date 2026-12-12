import { computed, onBeforeUnmount, ref } from 'vue'

import { getLocalRunnerRecordingStatus, type LocalRunnerRecordingResult } from '@/entities/web-ui-automation/lib/localRunnerClient'

export type RecordingStatus = 'IDLE' | 'RECORDING' | 'PAUSED' | 'STOPPED'

export interface RecordingAppendSummary {
  appendedCount: number
  fileUploadNeedsRepairCount: number
  matchedCount: number
  candidateCount: number
  matchFailed: boolean
}

interface UseWebUiRecordingStatusOptions {
  appendRecordingResultSteps: (result: LocalRunnerRecordingResult) => Promise<RecordingAppendSummary>
  getErrorMessage: (error: unknown) => string
  onPageUrlChange?: (url: string) => void
  notify: {
    error: (message: string) => void
    success: (message: string) => void
    warning: (message: string) => void
  }
}

export function useWebUiRecordingStatus(options: UseWebUiRecordingStatusOptions) {
  const recordingStatusRefreshing = ref(false)
  const recordingActive = ref(false)
  const recordingStatus = ref<RecordingStatus>('IDLE')
  const recordingEventCount = ref(0)
  const recordingStepCount = ref(0)
  const recordingStartedAt = ref<string | null>(null)
  const recordingRecoveryMessage = ref('')
  const recordingStatusErrorMessage = ref('')
  const recordingElapsedNow = ref(Date.now())
  let recordingElapsedTimer: ReturnType<typeof window.setInterval> | null = null
  let recordingStatusTimer: ReturnType<typeof window.setTimeout> | null = null

  const recordingInProgress = computed(() => recordingStatus.value === 'RECORDING' || recordingStatus.value === 'PAUSED')
  const recordingPaused = computed(() => recordingStatus.value === 'PAUSED')

  function normalizeRecordingStatus(result: LocalRunnerRecordingResult): RecordingStatus {
    const status = String(result.recording?.status || '').toUpperCase()
    if (status === 'RECORDING' || status === 'PAUSED' || status === 'STOPPED') {
      return status
    }
    return result.recording?.active ? 'RECORDING' : 'IDLE'
  }

  function ensureRecordingElapsedTimer() {
    recordingElapsedNow.value = Date.now()
    if (recordingElapsedTimer) {
      return
    }
    recordingElapsedTimer = window.setInterval(() => {
      recordingElapsedNow.value = Date.now()
    }, 1000)
  }

  function stopRecordingElapsedTimer() {
    if (!recordingElapsedTimer) {
      return
    }
    window.clearInterval(recordingElapsedTimer)
    recordingElapsedTimer = null
  }

  function syncRecordingState(result: LocalRunnerRecordingResult) {
    const status = normalizeRecordingStatus(result)
    recordingStatus.value = status
    recordingActive.value = status === 'RECORDING'
    recordingEventCount.value = Number(result.recording?.eventCount || 0)
    recordingStepCount.value = Number(result.recording?.stepCount ?? result.steps?.length ?? 0)
    recordingStartedAt.value = result.recording?.startedAt || null
    const pageUrl = result.page?.url || result.session?.currentUrl
    if (pageUrl) {
      options.onPageUrlChange?.(pageUrl)
    }

    if (status === 'RECORDING' || status === 'PAUSED') {
      ensureRecordingElapsedTimer()
    } else {
      stopRecordingElapsedTimer()
    }
  }

  function stopRecordingStatusRefresh() {
    if (recordingStatusTimer) {
      window.clearTimeout(recordingStatusTimer)
      recordingStatusTimer = null
    }
  }

  onBeforeUnmount(() => {
    stopRecordingStatusRefresh()
    stopRecordingElapsedTimer()
  })

  function clearRecordingMessages() {
    recordingRecoveryMessage.value = ''
    recordingStatusErrorMessage.value = ''
  }

  function scheduleRecordingStatusRefresh(delayMs = 2500) {
    stopRecordingStatusRefresh()
    if (!recordingInProgress.value) {
      return
    }
    recordingStatusTimer = window.setTimeout(() => {
      recordingStatusTimer = null
      void refreshRecordingStatus({ silent: true })
    }, delayMs)
  }

  async function refreshRecordingStatus(refreshOptions: { silent?: boolean; recoverStopped?: boolean } = {}) {
    if (recordingStatusRefreshing.value) {
      return
    }

    recordingStatusRefreshing.value = true
    try {
      const result = await getLocalRunnerRecordingStatus()
      syncRecordingState(result)
      recordingStatusErrorMessage.value = ''
      if (refreshOptions.recoverStopped !== false && normalizeRecordingStatus(result) === 'STOPPED' && result.steps?.length) {
        const summary = await options.appendRecordingResultSteps(result)
        if (summary.appendedCount > 0) {
          recordingRecoveryMessage.value = `已保护性恢复 ${summary.appendedCount} 个录制步骤，保存后生效`
          options.notify.success(recordingRecoveryMessage.value)
        }
        return
      }
      scheduleRecordingStatusRefresh()
    } catch (error) {
      const message = `录制状态同步异常：${options.getErrorMessage(error)}`
      if (!refreshOptions.silent || recordingInProgress.value) {
        recordingStatusErrorMessage.value = message
      }
      if (!refreshOptions.silent) {
        options.notify.warning(message)
      }
      scheduleRecordingStatusRefresh(5000)
    } finally {
      recordingStatusRefreshing.value = false
    }
  }

  async function recoverRecordingDraftFromStatus(reason: string) {
    try {
      const result = await getLocalRunnerRecordingStatus()
      syncRecordingState(result)
      const summary = await options.appendRecordingResultSteps(result)
      if (summary.appendedCount > 0) {
        recordingRecoveryMessage.value = `已从 Runner 状态恢复 ${summary.appendedCount} 个录制步骤，保存后生效`
        options.notify.warning(`${reason}，${recordingRecoveryMessage.value}`)
        return
      }
      options.notify.error(`${reason}，且未获取到可恢复的录制步骤`)
    } catch (statusError) {
      recordingStatusErrorMessage.value = `录制状态同步异常：${options.getErrorMessage(statusError)}`
      options.notify.error(`${reason}，状态同步也失败：${options.getErrorMessage(statusError)}`)
    }
  }

  return {
    recordingActive,
    recordingElapsedNow,
    recordingEventCount,
    recordingInProgress,
    recordingPaused,
    recordingRecoveryMessage,
    recordingStartedAt,
    recordingStatus,
    recordingStatusErrorMessage,
    recordingStatusRefreshing,
    recordingStepCount,
    clearRecordingMessages,
    recoverRecordingDraftFromStatus,
    refreshRecordingStatus,
    scheduleRecordingStatusRefresh,
    stopRecordingStatusRefresh,
    syncRecordingState,
  }
}
