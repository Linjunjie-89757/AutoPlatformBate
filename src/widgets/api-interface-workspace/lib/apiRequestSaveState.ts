export function resolveSavedDefinitionEditorState<T extends { id: number }>(
  currentDetail: T,
  submittedDetail: T,
  savedDetail: T,
  cloneDetail: (detail: T) => T,
) {
  const hasUnsavedChanges = JSON.stringify(currentDetail) !== JSON.stringify(submittedDetail)

  return {
    detail: hasUnsavedChanges
      ? { ...currentDetail, id: savedDetail.id } as T
      : cloneDetail(savedDetail),
    dirty: hasUnsavedChanges,
  }
}

export function shouldRefreshSavedDefinitionDirectory(input: {
  workspaceReady: boolean | undefined
  currentWorkspaceCode: string
  savedWorkspaceCode: string
}) {
  return (
    Boolean(input.workspaceReady)
    && (input.currentWorkspaceCode === 'ALL' || input.currentWorkspaceCode === input.savedWorkspaceCode)
  )
}
