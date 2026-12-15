export interface RunEnvironmentRequestTarget {
  id: number
  name: string
  workspaceCode: string | null
}

export function isCurrentRunEnvironmentRequest(input: {
  requestVersion: number
  currentRequestVersion: number
  requestedEnvironment: RunEnvironmentRequestTarget
  currentEnvironment: RunEnvironmentRequestTarget | null
  requestedWorkspaceCode: string
  currentWorkspaceCode: string
}) {
  return (
    input.requestVersion === input.currentRequestVersion
    && input.currentEnvironment?.id === input.requestedEnvironment.id
    && input.currentEnvironment.name === input.requestedEnvironment.name
    && input.currentEnvironment.workspaceCode === input.requestedEnvironment.workspaceCode
    && input.currentWorkspaceCode === input.requestedWorkspaceCode
  )
}
