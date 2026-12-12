import type { WebUiElementCollectCandidate, WebUiElementCollectGroupStrategy, WebUiLocatorType } from '../model/types'

export const STANDARD_CANDIDATE_GROUPS = ['顶部导航区', '筛选表单区', '操作按钮区', '数据表格区', '弹窗区', '侧边栏区', '未分类'] as const

export type StandardCandidateGroup = (typeof STANDARD_CANDIDATE_GROUPS)[number]

export interface CandidateGroupContext {
  groupStrategy: WebUiElementCollectGroupStrategy
  customGroupName: string
}

export interface CandidateQualityScore {
  locatorScore: number
  semanticScore: number
  validationScore: number
  total: number
}

type CandidateNameInput = Pick<
  WebUiElementCollectCandidate,
  'elementName' | 'elementType' | 'tagName' | 'locatorValue' | 'labelText' | 'text' | 'ariaLabel' | 'placeholder' | 'businessMeaning'
> & { sourceIndex: number }

type CandidateGroupInput = Pick<
  WebUiElementCollectCandidate,
  | 'groupName'
  | 'nearbyHeading'
  | 'elementName'
  | 'elementType'
  | 'tagName'
  | 'locatorValue'
  | 'text'
  | 'placeholder'
  | 'ariaLabel'
  | 'labelText'
>

type CandidateSearchInput = CandidateGroupInput & Pick<WebUiElementCollectCandidate, 'locatorType'>

type CandidateQualityInput = Pick<
  WebUiElementCollectCandidate,
  'locatorType' | 'labelText' | 'text' | 'ariaLabel' | 'placeholder' | 'businessMeaning' | 'elementName' | 'validationStatus'
>

type CandidateElementKind = 'table' | 'dialog' | 'form' | 'select' | 'textarea' | 'input' | 'button' | 'link' | 'element'

export function getCandidateQualityScore(candidate: CandidateQualityInput): CandidateQualityScore {
  const locatorScore = getLocatorStabilityScore(candidate.locatorType)
  const semanticScore = getSemanticClarityScore(candidate)
  const validationScore = getValidationResultScore(candidate.validationStatus)
  return {
    locatorScore,
    semanticScore,
    validationScore,
    total: Math.min(100, locatorScore + semanticScore + validationScore),
  }
}

export function getCandidateBusinessGroupName(candidate: CandidateGroupInput, context: CandidateGroupContext): string {
  const groupName = candidate.groupName?.trim()
  if (context.groupStrategy === 'CUSTOM' && context.customGroupName.trim()) {
    return context.customGroupName.trim()
  }
  const normalizedGroup = normalizeStandardCandidateGroupName(groupName)
  if (normalizedGroup) {
    return normalizedGroup
  }
  const heading = candidate.nearbyHeading?.trim()
  if (heading) {
    return normalizeStandardCandidateGroupName(heading) || '未分类'
  }
  return inferCandidateRegionName(candidate)
}

export function normalizeStandardCandidateGroupName(value?: string | null): StandardCandidateGroup | '' {
  const text = (value || '').trim()
  if (!text || ['页面元素', '未分组', '默认分组'].includes(text)) {
    return ''
  }
  if (STANDARD_CANDIDATE_GROUPS.includes(text as StandardCandidateGroup)) {
    return text as StandardCandidateGroup
  }
  if (/顶部|导航|菜单|页头|header|nav|menu/i.test(text)) return '顶部导航区'
  if (/筛选|查询|搜索|检索|过滤|表单|输入|选择|filter|search|form/i.test(text)) return '筛选表单区'
  if (/操作|按钮|工具栏|新增|添加|编辑|删除|提交|保存|确定|取消|关闭|批量|action|button|toolbar/i.test(text)) return '操作按钮区'
  if (/表格|列表|清单|数据|table|list|grid/i.test(text)) return '数据表格区'
  if (/弹窗|抽屉|浮层|对话框|modal|dialog|drawer|popup/i.test(text)) return '弹窗区'
  if (/侧边|侧栏|边栏|aside|sidebar/i.test(text)) return '侧边栏区'
  return ''
}

export function normalizeCandidateElementName(candidate: CandidateNameInput): string {
  const current = normalizeSemanticText(candidate.elementName)
  if (isReadableCandidateName(current)) {
    if (hasElementKindSuffix(current)) {
      return current
    }
    const suffix = getCandidateKindSuffix(getCandidateElementKind(candidate))
    return suffix === '元素' ? current : `${current}${suffix}`
  }
  return buildRuleCandidateName(candidate)
}

export function buildCandidateRecognitionDescription(
  candidate: CandidateNameInput & CandidateGroupInput,
  context: CandidateGroupContext,
): string {
  const regionName = getCandidateBusinessGroupName(candidate, context)
  const kindSuffix = getCandidateKindSuffix(getCandidateElementKind(candidate))
  const meaning = normalizeSemanticText(candidate.businessMeaning)
  let subject = meaning || normalizeCandidateElementName(candidate)

  if (meaning && kindSuffix !== '元素' && !hasElementKindSuffix(subject)) {
    subject = `${subject}${kindSuffix}`
  }

  if (!subject) {
    return '-'
  }
  if (!regionName || regionName === '未分类') {
    return subject
  }

  const compactRegionName = regionName.replace(/区$/u, '')
  if (subject.includes(regionName) || subject.includes(compactRegionName)) {
    return subject
  }
  return `${regionName} ${subject}`
}

export function matchesCandidateSearch(candidate: CandidateSearchInput, keyword: string, context: CandidateGroupContext): boolean {
  const value = keyword.trim().toLowerCase()
  if (!value) {
    return true
  }
  const searchText = [
    candidate.elementName,
    getCandidateBusinessGroupName(candidate, context),
    candidate.locatorType,
    candidate.locatorValue,
    candidate.text,
    candidate.placeholder,
    candidate.ariaLabel,
    candidate.labelText,
  ]
    .filter(Boolean)
    .join(' ')
    .toLowerCase()
  return searchText.includes(value)
}

function getLocatorStabilityScore(locatorType: WebUiLocatorType | null) {
  if (locatorType === 'TEST_ID') return 50
  if (locatorType === 'LABEL') return 45
  if (locatorType === 'ROLE') return 42
  if (locatorType === 'CSS') return 38
  if (locatorType === 'TEXT') return 35
  if (locatorType === 'PLACEHOLDER') return 34
  if (locatorType === 'XPATH') return 30
  return 25
}

function getSemanticClarityScore(candidate: CandidateQualityInput) {
  if (normalizeSemanticText(candidate.labelText || candidate.text || candidate.ariaLabel)) return 30
  if (normalizeSemanticText(candidate.placeholder)) return 25
  if (normalizeSemanticText(candidate.businessMeaning)) return 22
  if (isReadableCandidateName(candidate.elementName)) return 18
  return 10
}

function getValidationResultScore(status?: string | null) {
  if (status === 'PASSED') return 20
  if (status === 'MULTIPLE') return 10
  return 0
}

function normalizeSemanticText(value?: string | null) {
  return (value || '')
    .replace(/\s+/g, ' ')
    .replace(/^(请输入|请填写|请选择|输入|选择)\s*/u, '')
    .replace(/[：:，,。；;]+$/u, '')
    .trim()
}

function extractLocatorSemanticText(candidate: CandidateNameInput) {
  const value = candidate.locatorValue || ''
  const match = value.match(/(?:#|data-testid=['"]?|id=['"]?|name=['"]?)([A-Za-z0-9_-]{3,})/i)
  const raw = match?.[1] || ''
  if (!raw) {
    return ''
  }
  const text = raw
    .replace(/([a-z])([A-Z])/g, '$1 $2')
    .replace(/[-_]+/g, ' ')
    .trim()
  return normalizeSemanticText(text)
}

function getCandidateElementKind(candidate: Pick<CandidateNameInput, 'elementType' | 'tagName' | 'locatorValue'>): CandidateElementKind {
  const type = String(candidate.elementType || '').toUpperCase()
  const tagName = String(candidate.tagName || '').toLowerCase()
  const locatorValue = String(candidate.locatorValue || '').toLowerCase()
  if (type.includes('TABLE') || tagName === 'table') return 'table'
  if (type.includes('DIALOG') || /dialog|modal|drawer/.test(locatorValue)) return 'dialog'
  if (type.includes('FORM') || tagName === 'form') return 'form'
  if (type.includes('SELECT') || tagName === 'select') return 'select'
  if (type.includes('TEXTAREA') || tagName === 'textarea') return 'textarea'
  if (type.includes('INPUT') || tagName === 'input') return 'input'
  if (type.includes('BUTTON') || tagName === 'button' || /role=['"]?button/.test(locatorValue)) return 'button'
  if (type.includes('LINK') || tagName === 'a') return 'link'
  return 'element'
}

function getCandidateKindSuffix(kind: CandidateElementKind) {
  if (kind === 'button') return '按钮'
  if (kind === 'select') return '下拉框'
  if (kind === 'input' || kind === 'textarea') return '输入框'
  if (kind === 'table') return '表格'
  if (kind === 'dialog') return '弹窗'
  if (kind === 'form') return '表单'
  if (kind === 'link') return '链接'
  return '元素'
}

function isReadableCandidateName(name?: string | null) {
  const value = (name || '').trim()
  if (!value || /^(未命名|页面元素)/.test(value)) {
    return false
  }
  if (/^(button|input|select|textarea|link|element|div|span)[\s_-]*\d*$/i.test(value)) {
    return false
  }
  if (/^[#.]/.test(value) || /\/\/|\[|>|:has|nth-child/.test(value)) {
    return false
  }
  return value.length >= 2
}

function hasElementKindSuffix(value: string) {
  return /按钮|输入框|下拉框|表格|弹窗|表单|链接|元素(?:\s*\d+)?$/u.test(value)
}

function buildRuleCandidateName(candidate: CandidateNameInput) {
  const suffix = getCandidateKindSuffix(getCandidateElementKind(candidate))
  const semantic = [
    candidate.labelText,
    candidate.text,
    candidate.ariaLabel,
    candidate.placeholder,
    candidate.businessMeaning,
    extractLocatorSemanticText(candidate),
  ]
    .map((value) => normalizeSemanticText(value))
    .find(Boolean)
  if (!semantic) {
    return `${suffix} ${candidate.sourceIndex + 1}`
  }
  const base = semantic || suffix
  if (base.endsWith(suffix)) {
    return base
  }
  if (suffix !== '元素' && /按钮|输入框|下拉框|表格|弹窗|表单|链接$/.test(base)) {
    return base
  }
  return `${base}${suffix}`
}

function inferCandidateRegionName(candidate: CandidateGroupInput): StandardCandidateGroup {
  const text = [
    candidate.elementName,
    candidate.text,
    candidate.placeholder,
    candidate.ariaLabel,
    candidate.labelText,
    candidate.locatorValue,
  ]
    .filter(Boolean)
    .join(' ')
  const normalizedGroup = normalizeStandardCandidateGroupName(text)
  if (normalizedGroup) {
    return normalizedGroup
  }
  const type = String(candidate.elementType || '').toUpperCase()
  const tagName = String(candidate.tagName || '').toLowerCase()
  if (type.includes('TABLE') || tagName === 'table') return '数据表格区'
  if (type.includes('DIALOG')) return '弹窗区'
  if (type.includes('INPUT') || type.includes('SELECT') || tagName === 'input' || tagName === 'textarea' || tagName === 'select') {
    return '筛选表单区'
  }
  if (type.includes('BUTTON') || tagName === 'button') return '操作按钮区'
  if (type.includes('LINK') || tagName === 'a') return '顶部导航区'
  return '未分类'
}
