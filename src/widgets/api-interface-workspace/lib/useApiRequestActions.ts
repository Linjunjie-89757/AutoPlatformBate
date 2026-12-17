import { ref, type ComputedRef, type Ref } from 'vue'
import { ElMessage } from 'element-plus'

import {
  apiAutomationApi,
  type ApiDefinitionDetail,
  type ApiRunPayload,
  type SaveApiDefinitionPayload,
} from '@/entities/api-automation'
import { getRequestErrorMessage } from '@/shared/api/error'
import {
  resolveSavedDefinitionEditorState,
  shouldRefreshSavedDefinitionDirectory,
} from './apiRequestSaveState'
import {
  isCurrentApiDefinitionWorkspaceRequest,
  resolveApiDefinitionWorkspaceCode,
} from './apiDefinitionRequest'
import type { ApiDefinitionSaveDraft } from './apiDefinitionSaveDialog'
import type { EditorTab } from './useApiRequestEditor'

interface UseApiRequestActionsOptions {
  workspaceCode: ComputedRef<string>
  workspaceReady: ComputedRef<boolean | undefined>
  tabs: Ref<EditorTab[]>
  activeEditorKey: Ref<string>
  activeEditor: ComputedRef<EditorTab | null>
  buildPayload: (detail: ApiDefinitionDetail) => SaveApiDefinitionPayload
  cloneDetail: (detail: ApiDefinitionDetail) => ApiDefinitionDetail
  editorTitle: (detail: ApiDefinitionDetail) => string
  currentRunPayload: () => ApiRunPayload
  guardWorkspaceAction: (editor: EditorTab, actionText: string) => boolean
  guardRunEnvironmentForPath: (path: string) => boolean
  setSelectedDirectoryKey: (key: string) => void
  refreshWorkspaceDirectoryData: (workspaceCode: string) => Promise<void>
}

export function useApiRequestActions(options: UseApiRequestActionsOptions) {
  const saving = ref(false)
  const sending = ref(false)
  let sendRequestVersion = 0
  const definitionSaveDialogVisible = ref(false)
  const pendingCreateEditorKey = ref('')

  async function persistActiveEditor(editor = options.activeEditor.value) {
    if (!editor || saving.value) return
    const editorKeyAtSave = editor.key
    const submittedDetail = options.cloneDetail(editor.detail)
    const requestedWorkspaceCode = resolveApiDefinitionWorkspaceCode(
      submittedDetail.workspaceCode,
      options.workspaceCode.value,
    )
    saving.value = true
    try {
      const payload = options.buildPayload(submittedDetail)
      const saved = editor.definitionId
        ? await apiAutomationApi.updateDefinition(requestedWorkspaceCode, editor.definitionId, payload)
        : await apiAutomationApi.createDefinition(requestedWorkspaceCode, payload)

      if (!isCurrentApiDefinitionWorkspaceRequest({
        requestedWorkspaceCode,
        currentWorkspaceCode: options.workspaceCode.value,
      })) return

      const savedState = resolveSavedDefinitionEditorState(
        editor.detail,
        submittedDetail,
        saved,
        options.cloneDetail,
      )
      editor.definitionId = saved.id
      editor.key = `definition:${saved.id}`
      editor.detail = savedState.detail
      editor.title = options.editorTitle(editor.detail)
      editor.method = editor.detail.requestConfig.method || editor.detail.method
      editor.dirty = savedState.dirty
      if (options.tabs.value.includes(editor) && options.activeEditorKey.value === editorKeyAtSave) {
        options.activeEditorKey.value = editor.key
        options.setSelectedDirectoryKey(`request:${saved.id}`)
      }
      if (shouldRefreshSavedDefinitionDirectory({
        workspaceReady: options.workspaceReady.value,
        currentWorkspaceCode: options.workspaceCode.value,
        savedWorkspaceCode: saved.workspaceCode,
      })) {
        await options.refreshWorkspaceDirectoryData(saved.workspaceCode)
      }
      ElMessage.success('接口已保存')
    } catch (error) {
      ElMessage.error(getRequestErrorMessage(error))
    } finally {
      saving.value = false
    }
  }

  async function saveActiveEditor() {
    if (!options.activeEditor.value || saving.value) return
    const editor = options.activeEditor.value
    const detail = editor.detail
    if (!options.guardWorkspaceAction(editor, '保存接口')) return
    if (!detail.requestConfig.path.trim()) {
      ElMessage.warning('请输入请求 URL 或接口路径')
      return
    }

    if (!editor.definitionId) {
      pendingCreateEditorKey.value = editor.key
      definitionSaveDialogVisible.value = true
      return
    }

    await persistActiveEditor(editor)
  }

  async function confirmCreateDefinition(draft: ApiDefinitionSaveDraft) {
    if (saving.value) return
    const editor = options.tabs.value.find(item => item.key === pendingCreateEditorKey.value)
    if (!editor) {
      definitionSaveDialogVisible.value = false
      pendingCreateEditorKey.value = ''
      return
    }
    options.activeEditorKey.value = editor.key
    editor.detail.name = draft.name
    editor.detail.directoryName = draft.directoryName
    await persistActiveEditor(editor)
    definitionSaveDialogVisible.value = false
    pendingCreateEditorKey.value = ''
  }

  async function sendActiveEditor() {
    if (!options.activeEditor.value || sending.value) return
    const editor = options.activeEditor.value
    const detail = editor.detail
    if (!options.guardWorkspaceAction(editor, '发送请求')) return
    if (!detail.requestConfig.path.trim()) {
      ElMessage.warning('请输入请求 URL 或接口路径')
      return
    }
    if (!options.guardRunEnvironmentForPath(detail.requestConfig.path)) {
      return
    }

    const requestVersion = ++sendRequestVersion
    const requestedWorkspaceCode = resolveApiDefinitionWorkspaceCode(
      detail.workspaceCode,
      options.workspaceCode.value,
    )
    sending.value = true
    editor.runError = ''
    editor.runResult = null
    try {
      const runResult = editor.definitionId && !editor.dirty
        ? await apiAutomationApi.debugRunDefinition(requestedWorkspaceCode, editor.definitionId, options.currentRunPayload())
        : await apiAutomationApi.debugRunDefinitionDraft(requestedWorkspaceCode, {
          ...options.buildPayload(detail),
          ...options.currentRunPayload(),
        })
      if (requestVersion !== sendRequestVersion
        || !isCurrentApiDefinitionWorkspaceRequest({
          requestedWorkspaceCode,
          currentWorkspaceCode: options.workspaceCode.value,
        })) return
      editor.runResult = runResult
      editor.responseTab = 'body'
      ElMessage.success('请求已发送')
    } catch (error) {
      if (requestVersion !== sendRequestVersion
        || !isCurrentApiDefinitionWorkspaceRequest({
          requestedWorkspaceCode,
          currentWorkspaceCode: options.workspaceCode.value,
        })) return
      editor.runError = getRequestErrorMessage(error)
      editor.responseTab = 'console'
      ElMessage.error(editor.runError)
    } finally {
      sending.value = false
    }
  }

  return {
    saving,
    sending,
    definitionSaveDialogVisible,
    saveActiveEditor,
    persistActiveEditor,
    confirmCreateDefinition,
    sendActiveEditor,
  }
}
