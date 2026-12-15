import test from 'node:test'
import assert from 'node:assert/strict'

import { isCurrentApiRunOptionsRequest } from '../src/widgets/api-interface-workspace/lib/apiRunOptionsRequest.ts'

function requestState(overrides = {}) {
  return {
    requestVersion: 5,
    currentRequestVersion: 5,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-a',
    ...overrides,
  }
}

test('current run options request remains scoped to its workspace', () => {
  assert.equal(isCurrentApiRunOptionsRequest(requestState()), true)
})

test('superseded run options request cannot update current state', () => {
  assert.equal(isCurrentApiRunOptionsRequest(requestState({ currentRequestVersion: 6 })), false)
})

test('run options from a previous workspace cannot update current state', () => {
  assert.equal(isCurrentApiRunOptionsRequest(requestState({ currentWorkspaceCode: 'team-b' })), false)
})
