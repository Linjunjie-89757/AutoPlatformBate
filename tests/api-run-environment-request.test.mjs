import test from 'node:test'
import assert from 'node:assert/strict'

import { isCurrentRunEnvironmentRequest } from '../src/widgets/api-interface-workspace/lib/apiRunEnvironmentRequest.ts'

const environment = { id: 7, name: 'QA', workspaceCode: 'team-a' }

function requestState(overrides = {}) {
  return {
    requestVersion: 2,
    currentRequestVersion: 2,
    requestedEnvironment: environment,
    currentEnvironment: environment,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-a',
    ...overrides,
  }
}

test('current environment request remains valid for the selected environment', () => {
  assert.equal(isCurrentRunEnvironmentRequest(requestState()), true)
})

test('older request versions cannot update the current environment', () => {
  assert.equal(isCurrentRunEnvironmentRequest(requestState({ currentRequestVersion: 3 })), false)
})

test('same environment ids in different workspaces are isolated', () => {
  assert.equal(isCurrentRunEnvironmentRequest(requestState({
    requestedEnvironment: { ...environment, workspaceCode: 'team-a' },
    currentEnvironment: { ...environment, workspaceCode: 'team-b' },
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-b',
  })), false)
})

test('changed environment names cannot accept stale details', () => {
  assert.equal(isCurrentRunEnvironmentRequest(requestState({
    currentEnvironment: { ...environment, name: 'Production' },
  })), false)
})

test('cleared environment selection invalidates the request', () => {
  assert.equal(isCurrentRunEnvironmentRequest(requestState({ currentEnvironment: null })), false)
})
