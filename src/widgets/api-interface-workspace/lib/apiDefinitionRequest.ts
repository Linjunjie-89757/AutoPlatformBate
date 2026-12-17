export function resolveApiDefinitionWorkspaceCode(
  definitionWorkspaceCode: string | null | undefined,
  currentWorkspaceCode: string,
) {
  return definitionWorkspaceCode || currentWorkspaceCode
}

export function isCurrentApiDefinitionWorkspaceRequest(input: {
  requestedWorkspaceCode: string
  currentWorkspaceCode: string
}) {
  return (
    input.currentWorkspaceCode === 'ALL'
    || input.requestedWorkspaceCode === input.currentWorkspaceCode
  )
}
