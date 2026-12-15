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
