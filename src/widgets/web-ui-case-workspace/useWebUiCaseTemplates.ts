import { computed, onScopeDispose, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import {
  buildWebUiDraftFromTemplate,
  buildWebUiDraftFromTemplateDetail,
  listAllWebUiTemplates,
  webUiAutomationApi,
  WEB_UI_CASE_TEMPLATES,
  type SaveWebUiCaseTemplatePayload,
  type WebUiCaseDetail,
  type WebUiCaseItem,
  type WebUiCaseStatus,
  type WebUiCaseTemplate,
  type WebUiCaseTemplateDetail,
  type WebUiCaseTemplateItem,
} from '@/entities/web-ui-automation'
import { getRequestErrorMessage } from '@/shared/api/error'
import { confirmDelete } from '@/shared/ui'

type Template = WebUiCaseTemplate | WebUiCaseTemplateItem

interface WebUiTemplateForm {
  id: number | null
  name: string
  moduleName: string
  description: string
  baseUrl: string
  browserType: WebUiCaseTemplateDetail['browserType']
  headless: boolean
  defaultTimeoutMs: number
  status: WebUiCaseStatus
  steps: WebUiCaseTemplateDetail['steps']
}

interface UseWebUiCaseTemplatesOptions {
  getWorkspaceCode: () => string
  isWorkspaceReady: () => boolean
  canCreate: () => boolean
  openDraftCase: (detail: WebUiCaseDetail) => void
}

function createTemplateForm(): WebUiTemplateForm {
  return {
    id: null,
    name: '',
    moduleName: '',
    description: '',
    baseUrl: '',
    browserType: 'CHROMIUM',
    headless: true,
    defaultTimeoutMs: 10000,
    status: 'ENABLED',
    steps: [],
  }
}

function applyTemplateDetail(form: WebUiTemplateForm, detail: WebUiCaseTemplateDetail) {
  Object.assign(form, {
    id: detail.id,
    name: detail.name,
    moduleName: detail.moduleName || '',
    description: detail.description || '',
    baseUrl: detail.baseUrl || '',
    browserType: detail.browserType,
    headless: detail.headless,
    defaultTimeoutMs: detail.defaultTimeoutMs,
    status: detail.status,
    steps: detail.steps,
  })
}

export function useWebUiCaseTemplates(options: UseWebUiCaseTemplatesOptions) {
  const loadingTemplates = ref(false)
  const templates = ref<WebUiCaseTemplateItem[]>([])
  const templateDialogVisible = ref(false)
  const templateFormDialogVisible = ref(false)
  const savingTemplate = ref(false)
  const deletingTemplateId = ref<number | null>(null)
  const applyingTemplateId = ref<number | string | null>(null)
  const focusedTemplateStepId = ref<number | null>(null)
  const initializingTemplates = ref(false)
  const templateForm = reactive(createTemplateForm())
  const visibleTemplates = computed(() => templates.value.length ? templates.value : WEB_UI_CASE_TEMPLATES)
  const usingBuiltinTemplates = computed(() => templates.value.length === 0)
  let templateRequestSeq = 0

  watch(templateFormDialogVisible, visible => {
    if (!visible) {
      focusedTemplateStepId.value = null
    }
  })

  async function loadTemplates() {
    if (!options.isWorkspaceReady()) {
      return
    }

    const requestId = ++templateRequestSeq
    const workspaceCode = options.getWorkspaceCode()
    loadingTemplates.value = true
    try {
      const items = await listAllWebUiTemplates(workspaceCode)
      if (requestId === templateRequestSeq && options.isWorkspaceReady() && options.getWorkspaceCode() === workspaceCode) {
        templates.value = items
      }
    } catch (error) {
      if (requestId === templateRequestSeq && options.isWorkspaceReady() && options.getWorkspaceCode() === workspaceCode) {
        templates.value = []
        ElMessage.warning(`模板库暂不可用，已显示内置模板：${getRequestErrorMessage(error)}`)
      }
    } finally {
      if (requestId === templateRequestSeq && options.isWorkspaceReady() && options.getWorkspaceCode() === workspaceCode) {
        loadingTemplates.value = false
      }
    }
  }

  function invalidatePendingRequests() {
    templateRequestSeq += 1
    loadingTemplates.value = false
  }

  onScopeDispose(invalidatePendingRequests)

  function openTemplateDialog() {
    if (!options.canCreate()) return
    templateDialogVisible.value = true
    void loadTemplates()
  }

  async function createCaseFromTemplate(template: Template) {
    applyingTemplateId.value = template.id
    try {
      if ('steps' in template) {
        templateDialogVisible.value = false
        options.openDraftCase(buildWebUiDraftFromTemplate(template, options.getWorkspaceCode()))
        return
      }

      const detail = await webUiAutomationApi.getTemplateDetail(options.getWorkspaceCode(), template.id)
      templateDialogVisible.value = false
      options.openDraftCase(buildWebUiDraftFromTemplateDetail(detail, options.getWorkspaceCode()))
    } catch (error) {
      ElMessage.error(getRequestErrorMessage(error))
    } finally {
      applyingTemplateId.value = null
    }
  }

  function openCreateTemplateDialog() {
    focusedTemplateStepId.value = null
    Object.assign(templateForm, createTemplateForm())
    templateFormDialogVisible.value = true
  }

  async function openEditTemplateDialog(template: WebUiCaseTemplateItem) {
    applyingTemplateId.value = template.id
    try {
      const detail = await webUiAutomationApi.getTemplateDetail(options.getWorkspaceCode(), template.id)
      applyTemplateDetail(templateForm, detail)
      templateFormDialogVisible.value = true
    } catch (error) {
      ElMessage.error(getRequestErrorMessage(error))
    } finally {
      applyingTemplateId.value = null
    }
  }

  async function openTemplateDeepLink(templateId: number, stepId: number | null) {
    focusedTemplateStepId.value = stepId
    const template = templates.value.find(item => item.id === templateId)
    if (template) {
      await openEditTemplateDialog(template)
      return
    }

    applyingTemplateId.value = templateId
    try {
      const detail = await webUiAutomationApi.getTemplateDetail(options.getWorkspaceCode(), templateId)
      applyTemplateDetail(templateForm, detail)
      templateFormDialogVisible.value = true
    } catch (error) {
      ElMessage.error(getRequestErrorMessage(error))
    } finally {
      applyingTemplateId.value = null
    }
  }

  async function saveTemplateForm() {
    if (!templateForm.name.trim()) {
      ElMessage.warning('请输入模板名称')
      return
    }
    if (!templateForm.steps.length) {
      ElMessage.warning('模板至少需要 1 个步骤；建议先从已有用例保存为模板')
      return
    }

    savingTemplate.value = true
    try {
      const workspaceCode = options.getWorkspaceCode()
      const payload: SaveWebUiCaseTemplatePayload = {
        workspaceCode,
        name: templateForm.name.trim(),
        moduleName: templateForm.moduleName.trim() || null,
        description: templateForm.description.trim() || null,
        baseUrl: templateForm.baseUrl.trim() || null,
        browserType: templateForm.browserType,
        headless: templateForm.headless,
        defaultTimeoutMs: templateForm.defaultTimeoutMs,
        status: templateForm.status,
        steps: templateForm.steps,
      }
      if (templateForm.id) {
        await webUiAutomationApi.updateTemplate(workspaceCode, templateForm.id, payload)
        ElMessage.success('模板已更新')
      } else {
        await webUiAutomationApi.createTemplate(workspaceCode, payload)
        ElMessage.success('模板已创建')
      }
      templateFormDialogVisible.value = false
      await loadTemplates()
    } catch (error) {
      ElMessage.error(getRequestErrorMessage(error))
    } finally {
      savingTemplate.value = false
    }
  }

  async function saveCaseAsTemplate(caseItem: WebUiCaseItem) {
    const input = await ElMessageBox.prompt('请输入模板名称', '保存为模板', {
      inputValue: `${caseItem.name} 模板`,
      inputPattern: /\S+/,
      inputErrorMessage: '模板名称不能为空',
      confirmButtonText: '保存',
      cancelButtonText: '取消',
    }).catch(() => null)
    if (!input) {
      return
    }

    try {
      const workspaceCode = options.getWorkspaceCode()
      await webUiAutomationApi.saveCaseAsTemplate(workspaceCode, caseItem.id, {
        workspaceCode,
        templateName: input.value.trim(),
        description: caseItem.description || null,
      })
      ElMessage.success('已保存为模板')
      await loadTemplates()
    } catch (error) {
      ElMessage.error(getRequestErrorMessage(error))
    }
  }

  async function deleteTemplate(template: WebUiCaseTemplateItem) {
    try {
      await confirmDelete({
        title: '删除模板',
        message: `确认删除模板「${template.name}」吗？删除后不可恢复。`,
        confirmText: '确认删除',
      })
    } catch {
      return
    }

    deletingTemplateId.value = template.id
    try {
      await webUiAutomationApi.deleteTemplate(options.getWorkspaceCode(), template.id)
      ElMessage.success('模板已删除')
      await loadTemplates()
    } catch (error) {
      ElMessage.error(getRequestErrorMessage(error))
    } finally {
      deletingTemplateId.value = null
    }
  }

  async function initializeBuiltinTemplates() {
    initializingTemplates.value = true
    try {
      const workspaceCode = options.getWorkspaceCode()
      await Promise.all(WEB_UI_CASE_TEMPLATES.map(template => webUiAutomationApi.createTemplate(workspaceCode, {
        workspaceCode,
        name: template.name,
        moduleName: template.moduleName,
        description: template.description,
        baseUrl: template.baseUrl,
        browserType: template.browserType,
        headless: template.headless,
        defaultTimeoutMs: template.defaultTimeoutMs,
        status: template.status,
        steps: template.steps,
      })))
      ElMessage.success('内置模板已导入当前工作空间')
      await loadTemplates()
    } catch (error) {
      ElMessage.error(getRequestErrorMessage(error))
    } finally {
      initializingTemplates.value = false
    }
  }

  function getTemplateStepCount(template: Template) {
    return 'steps' in template ? template.steps.length : template.stepCount
  }

  function getTemplateModuleName(template: Template) {
    return template.moduleName || '-'
  }

  function getTemplateDescription(template: Template) {
    return template.description || '暂无描述'
  }

  function isMaintainedTemplate(template: Template): template is WebUiCaseTemplateItem {
    return !('steps' in template)
  }

  function getTemplateKey(template: Template) {
    return isMaintainedTemplate(template) ? `remote-${template.id}` : `builtin-${template.id}`
  }

  function getTemplateName(template: Template) {
    return template.name
  }

  function isFocusedTemplateStep(step: WebUiCaseTemplateDetail['steps'][number]) {
    return Boolean(focusedTemplateStepId.value && step.id === focusedTemplateStepId.value)
  }

  function getTemplateStepRowClassName({ row }: { row: WebUiCaseTemplateDetail['steps'][number] }) {
    return isFocusedTemplateStep(row) ? 'web-ui-template-step-table__row--focused' : ''
  }

  return {
    applyingTemplateId,
    deletingTemplateId,
    focusedTemplateStepId,
    initializingTemplates,
    loadingTemplates,
    savingTemplate,
    templateDialogVisible,
    templateForm,
    templateFormDialogVisible,
    templates,
    usingBuiltinTemplates,
    visibleTemplates,
    createCaseFromTemplate,
    deleteTemplate,
    getTemplateDescription,
    getTemplateKey,
    getTemplateModuleName,
    getTemplateName,
    getTemplateStepCount,
    getTemplateStepRowClassName,
    initializeBuiltinTemplates,
    invalidatePendingRequests,
    isMaintainedTemplate,
    loadTemplates,
    openCreateTemplateDialog,
    openEditTemplateDialog,
    openTemplateDeepLink,
    openTemplateDialog,
    saveCaseAsTemplate,
    saveTemplateForm,
  }
}
