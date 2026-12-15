import test from 'node:test'
import assert from 'node:assert/strict'

import { isCurrentApiDirectoryRequest } from '../src/widgets/api-interface-workspace/lib/apiDirectoryRequest.ts'

function requestState(overrides = {}) {
  return {
    requestSequence: 4,
    currentRequestSequence: 4,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-a',
    ...overrides,
  }
}

test('current directory request stays scoped to its workspace', () => {
  assert.equal(isCurrentApiDirectoryRequest(requestState()), true)
})

test('older directory request sequence cannot update current state', () => {
  assert.equal(isCurrentApiDirectoryRequest(requestState({ currentRequestSequence: 5 })), false)
})

test('directory requests from a previous workspace cannot update current state', () => {
  assert.equal(isCurrentApiDirectoryRequest(requestState({ currentWorkspaceCode: 'team-b' })), false)
})
