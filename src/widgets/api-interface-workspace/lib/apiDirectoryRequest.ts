export function isCurrentApiDirectoryRequest(input: {
  requestSequence: number
  currentRequestSequence: number
  requestedWorkspaceCode: string
  currentWorkspaceCode: string
}) {
  return (
    input.requestSequence === input.currentRequestSequence
    && input.requestedWorkspaceCode === input.currentWorkspaceCode
  )
}

export function isApiDirectoryWorkspaceContextCurrent(input: {
  workspaceReady: boolean | undefined
  requestedWorkspaceCode: string
  currentWorkspaceCode: string
}) {
  return (
    Boolean(input.workspaceReady)
    && (input.currentWorkspaceCode === 'ALL' || input.currentWorkspaceCode === input.requestedWorkspaceCode)
  )
}

export function isSameApiWorkspaceContext(input: {
  workspaceReady: boolean | undefined
  requestedWorkspaceCode: string
  currentWorkspaceCode: string
}) {
  return Boolean(input.workspaceReady) && input.requestedWorkspaceCode === input.currentWorkspaceCode
}
