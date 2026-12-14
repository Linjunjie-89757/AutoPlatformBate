import type { Component } from 'vue'
import { Camera, CheckCircle, Globe2, MousePointer, Timer, Type as LucideType, Variable } from '@lucide/vue'

import type { WebUiStepType } from '@/entities/web-ui-automation'

export interface WebUiCaseStepPresentationInput {
  type: WebUiStepType
  elementName: string | null
  locatorValue: string
  inputValue: string
}

export interface WebUiCaseStepTypeMeta {
  color: string
  background: string
  icon: Component
}

function truncateText(value: string, maxLength: number) {
  return value.length > maxLength ? `${value.slice(0, maxLength)}...` : value
}

function getStepTargetText(step: WebUiCaseStepPresentationInput, maxLength = 12) {
  const value = (step.elementName || step.locatorValue || '').trim()
  return value ? truncateText(value, maxLength) : ''
}

function getStepInputPreview(step: WebUiCaseStepPresentationInput, maxLength = 12) {
  const value = step.inputValue.trim()
  return value ? truncateText(value, maxLength) : ''
}

export function getWebUiStepCardTypeLabel(type: WebUiStepType) {
  if (type === 'OPEN') return '打开页面'
  if (['CLICK', 'DOUBLE_CLICK', 'RIGHT_CLICK'].includes(type)) return '点击'
  if (type === 'FILL') return '输入'
  if (['ASSERT_VISIBLE', 'ASSERT_TEXT', 'ASSERT_URL', 'ASSERT_TITLE', 'ASSERT_ATTRIBUTE', 'ASSERT_COUNT'].includes(type)) return '断言'
  if (type === 'WAIT_FOR') return '等待'
  if (type === 'CLEAR') return '清空'
  if (type === 'HOVER') return '悬停'
  if (type === 'DRAG_TO') return '拖拽'
  if (type === 'DRAG_COORDINATES') return '坐标拖拽'
  if (type === 'PRESS_KEY') return '按键'
  if (type === 'SELECT') return '选择'
  if (type === 'FILE_UPLOAD') return '上传'
  if (type === 'FILE_PICKER') return '选择文件'
  if (type === 'SCREENSHOT') return '截图'
  return '步骤'
}

function getStepCardTypeTone(type: WebUiStepType) {
  if (['CLICK', 'DOUBLE_CLICK', 'RIGHT_CLICK', 'HOVER', 'DRAG_TO', 'DRAG_COORDINATES', 'CLEAR'].includes(type)) return 'success'
  if (['FILL', 'SELECT', 'FILE_UPLOAD', 'FILE_PICKER', 'PRESS_KEY'].includes(type)) return 'primary'
  if (['ASSERT_VISIBLE', 'ASSERT_TEXT', 'ASSERT_URL', 'ASSERT_TITLE', 'ASSERT_ATTRIBUTE', 'ASSERT_COUNT'].includes(type)) return 'warning'
  return 'default'
}

export function getWebUiStepFigmaTypeMeta(type: WebUiStepType): WebUiCaseStepTypeMeta {
  const tone = getStepCardTypeTone(type)
  if (type === 'OPEN') {
    return { color: '#165DFF', background: '#E8F3FF', icon: Globe2 }
  }
  if (tone === 'success') {
    return { color: '#00B42A', background: '#E8FFEA', icon: MousePointer }
  }
  if (tone === 'primary') {
    return { color: '#7816FF', background: '#F5E8FF', icon: LucideType }
  }
  if (tone === 'warning') {
    return { color: '#0FC6C2', background: '#E8FFFB', icon: CheckCircle }
  }
  if (type === 'WAIT_FOR') return { color: '#FF7D00', background: '#FFF3E8', icon: Timer }
  if (type === 'SCREENSHOT') return { color: '#4E5969', background: '#F2F3F5', icon: Camera }
  return { color: '#FAAD14', background: '#FFFBE8', icon: Variable }
}

export function getWebUiStepSummary(step: WebUiCaseStepPresentationInput) {
  const target = getStepTargetText(step)
  const input = getStepInputPreview(step)

  if (step.type === 'OPEN') return input ? `打开 ${input}` : '打开页面'
  if (step.type === 'CLICK') return `点击 ${target || '元素'}`
  if (step.type === 'DOUBLE_CLICK') return `双击 ${target || '元素'}`
  if (step.type === 'RIGHT_CLICK') return `右键 ${target || '元素'}`
  if (step.type === 'HOVER') return `悬停 ${target || '元素'}`
  if (step.type === 'DRAG_TO') return `拖拽 ${target || '元素'} 到 ${input || '目标'}`
  if (step.type === 'DRAG_COORDINATES') return `坐标拖拽 ${target || '区域'}：${input || '起点到终点'}`
  if (step.type === 'CLEAR') return `清空 ${target || '输入框'}`
  if (step.type === 'FILL') return `输入 ${input || '文本'}`
  if (step.type === 'SELECT') return `选择 ${input || '选项'}`
  if (step.type === 'FILE_UPLOAD') return `上传 ${input || '文件'}`
  if (step.type === 'FILE_PICKER') return `选择 ${input || '文件'}`
  if (step.type === 'PRESS_KEY') return `按下 ${input || '按键'}`
  if (step.type === 'WAIT_FOR') return `等待 ${target || '元素'} 出现`
  if (step.type === 'ASSERT_VISIBLE') return `断言 ${target || '元素'} 可见`
  if (step.type === 'ASSERT_TEXT') return `断言文本包含 ${input || '期望文本'}`
  if (step.type === 'ASSERT_URL') return `断言 URL 包含 ${input || '关键字'}`
  if (step.type === 'ASSERT_TITLE') return `断言标题包含 ${input || '关键字'}`
  if (step.type === 'ASSERT_ATTRIBUTE') return `断言属性 ${input || '期望值'}`
  if (step.type === 'ASSERT_COUNT') return `断言数量 ${input || '表达式'}`
  if (step.type === 'SCREENSHOT') return '保存当前页面截图'
  return '未配置步骤'
}
