import type { ApiScenarioStep } from '@/entities/api-automation'

export type ScenarioStepType =
  | 'custom'
  | 'ref-api'
  | 'ref-case'
  | 'ref-scene'
  | 'loop'
  | 'condition'
  | 'once'
  | 'script'
  | 'wait'

export type ScenarioStepNode = {
  id: string
  type: ScenarioStepType
  label: string
  detail: string
  method?: string
  enabled: boolean
  children?: ScenarioStepNode[]
  source?: ApiScenarioStep
}

export type ScenarioStepVisual = {
  label: string
  color: string
  background: string
  icon: unknown
}

export type ScenarioStepVisualConfig = Record<ScenarioStepType, ScenarioStepVisual>

export const MAX_SCENARIO_STEP_TREE_DEPTH = 3

export function isScenarioControllerStep(type: ScenarioStepType) {
  return type === 'loop' || type === 'condition' || type === 'once'
}
