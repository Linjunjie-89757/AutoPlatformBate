export function isCurrentApiAiCaseGenerationRequest(input: {
  requestVersion: number
  currentRequestVersion: number
}) {
  return input.requestVersion === input.currentRequestVersion
}
