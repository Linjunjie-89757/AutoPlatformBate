import test from 'node:test'
import assert from 'node:assert/strict'

import { isCurrentApiAiCaseGenerationRequest } from '../src/widgets/api-interface-workspace/lib/apiAiCaseGenerationRequest.ts'

test('current AI case generation can update shared state', () => {
  assert.equal(isCurrentApiAiCaseGenerationRequest({ requestVersion: 8, currentRequestVersion: 8 }), true)
})

test('older AI case generation cannot update shared state', () => {
  assert.equal(isCurrentApiAiCaseGenerationRequest({ requestVersion: 8, currentRequestVersion: 9 }), false)
})
