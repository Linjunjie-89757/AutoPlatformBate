export function isCurrentApiRunOptionsRequest(input: {
  requestVersion: number
  currentRequestVersion: number
  requestedWorkspaceCode: string
  currentWorkspaceCode: string
}) {
  return (
    input.requestVersion === input.currentRequestVersion
    && input.requestedWorkspaceCode === input.currentWorkspaceCode
  )
}
