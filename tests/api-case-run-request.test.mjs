import test from 'node:test'
import assert from 'node:assert/strict'

import { isCurrentApiCaseRun } from '../src/widgets/api-interface-workspace/lib/apiCaseRunRequest.ts'

function requestState(overrides = {}) {
  return {
    runVersion: 3,
    currentRunVersion: 3,
    requestEpoch: 6,
    currentRequestEpoch: 6,
    ...overrides,
  }
}

test('current case run remains valid within its workspace epoch', () => {
  assert.equal(isCurrentApiCaseRun(requestState()), true)
})

test('superseded case run cannot update current state', () => {
  assert.equal(isCurrentApiCaseRun(requestState({ currentRunVersion: 4 })), false)
})

test('workspace cleanup invalidates a pending case run', () => {
  assert.equal(isCurrentApiCaseRun(requestState({ currentRequestEpoch: 7 })), false)
})
