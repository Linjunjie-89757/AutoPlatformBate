export type WebUiWorkspaceMode = 'cases' | 'templates' | 'runs' | 'batches'

export type WebUiWorkspaceDataResource =
  | 'cases'
  | 'caseStats'
  | 'environments'
  | 'variableSets'
  | 'runs'
  | 'batches'
  | 'templates'

const workspaceDataLoadPlan: Record<WebUiWorkspaceMode, readonly WebUiWorkspaceDataResource[]> = {
  cases: ['cases', 'caseStats', 'environments', 'variableSets'],
  templates: ['templates'],
  runs: ['runs'],
  batches: ['environments', 'variableSets', 'batches'],
}

export function getWorkspaceDataLoadPlan(mode: WebUiWorkspaceMode): readonly WebUiWorkspaceDataResource[] {
  return workspaceDataLoadPlan[mode]
}
