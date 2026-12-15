export function isCurrentApiCaseRun(input: {
  runVersion: number
  currentRunVersion: number
  requestEpoch: number
  currentRequestEpoch: number
}) {
  return (
    input.runVersion === input.currentRunVersion
    && input.requestEpoch === input.currentRequestEpoch
  )
}
