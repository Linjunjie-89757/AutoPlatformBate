import type { ApiScenarioDetail, ApiScenarioItem } from '@/entities/api-automation'

import type { ScenarioResult } from './apiScenarioStepRequestUtils'
import type { ScenarioStepNode } from './apiScenarioStepTree'

export type ScenarioPriority = 'P0' | 'P1' | 'P2' | 'P3'

export type Scenario = {
  id: number
  persistedId: number | null
  workspaceCode: string
  name: string
  priority: ScenarioPriority
  status: '进行中' | '未激活'
  rawStatus: string
  result: ScenarioResult
  module: string
  moduleId: number | null
  tags: string[]
  steps: ScenarioStepNode[]
  stepCount: number
  environment: string
  environmentId: number | null
  testData: string
  iterations: number
  threads: number
  runLocation: 'server' | 'runner'
  runner: string
  variableSet: string
  variableSetId: number | null
  lastRun?: string
  lastResult?: ScenarioResult
  description: string
  source?: ApiScenarioDetail | ApiScenarioItem
}
